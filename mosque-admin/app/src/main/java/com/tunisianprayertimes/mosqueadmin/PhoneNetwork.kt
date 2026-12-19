package com.tunisianprayertimes.mosqueadmin

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiConfiguration
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSpecifier
import android.os.Build
import android.provider.Settings
import com.tunisianprayertimes.tv.remote.CompanionProtocol
import java.net.Inet4Address
import java.net.NetworkInterface
import java.nio.ByteBuffer
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/** One local IPv4 network of the phone: its Wi-Fi, or the hotspot it shares. */
internal data class Subnet(
    val local: Inet4Address,
    val prefix: Int,
    /** The Wi-Fi network, which sockets must use when the phone's default network is mobile data. */
    val network: Network?,
    val networkInterface: NetworkInterface?,
) {
    private fun bits(address: Inet4Address) = ByteBuffer.wrap(address.address).int

    fun contains(host: String): Boolean {
        val address = runCatching { java.net.InetAddress.getByName(host) as? Inet4Address }.getOrNull() ?: return false
        if (!CompanionProtocol.isPrivateIpv4(host)) return false
        return bits(local) ushr (32 - prefix) == bits(address) ushr (32 - prefix)
    }

    /** Every other address of the subnet, for subnets small enough to knock on (a home or hotspot /24). */
    fun neighbours(): List<String> {
        if (prefix !in MIN_KNOCK_PREFIX..30) return emptyList()
        val base = bits(local) and (-1 shl (32 - prefix))
        val count = 1 shl (32 - prefix)
        val own = bits(local)
        return (1 until count - 1).map { base + it }.filter { it != own }.map { value ->
            ByteBuffer.allocate(4).putInt(value).array().joinToString(".") { (it.toInt() and 255).toString() }
        }
    }

    private companion object {
        const val MIN_KNOCK_PREFIX = 22
    }
}

/** What the phone is connected to right now. */
internal data class PhoneLink(
    val wifi: Subnet?,
    /** The Wi-Fi network's name, when Android lets the app read it (location permission and location on). */
    val wifiName: String?,
    /** A hotspot the person turned on in the phone's settings. */
    val hotspot: Subnet?,
    /** The network this app made itself for the TV ([OwnNetwork]). */
    val own: Subnet? = null,
) {
    val subnets: List<Subnet> get() = listOfNotNull(wifi, hotspot, own)
}

@Suppress("DEPRECATION")
@SuppressLint("MissingPermission")
internal fun readPhoneLink(context: Context): PhoneLink {
    val connectivity = context.getSystemService(ConnectivityManager::class.java)
    val networks = connectivity.allNetworks.toList()
    val wifi = networks.firstNotNullOfOrNull { network ->
        val capabilities = connectivity.getNetworkCapabilities(network) ?: return@firstNotNullOfOrNull null
        if (!capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) ||
            connectivity.isLocalWifiNetwork(network)
        ) return@firstNotNullOfOrNull null
        val links = connectivity.getLinkProperties(network) ?: return@firstNotNullOfOrNull null
        links.linkAddresses.firstNotNullOfOrNull { link ->
            val address = link.address as? Inet4Address ?: return@firstNotNullOfOrNull null
            if (!CompanionProtocol.isPrivateIpv4(address.hostAddress.orEmpty())) return@firstNotNullOfOrNull null
            Subnet(address, link.prefixLength, network, links.interfaceName?.let { runCatching { NetworkInterface.getByName(it) }.getOrNull() })
        }
    }
    val name = if (wifi == null) null else runCatching {
        context.applicationContext.getSystemService(WifiManager::class.java)?.connectionInfo?.ssid
    }.getOrNull()?.removeSurrounding("\"")?.takeUnless { it.isBlank() || it == WifiManager.UNKNOWN_SSID.removeSurrounding("\"") || it == "<unknown ssid>" }
    val shared = hotspotSubnets(context)
    // A Wi-Fi Direct group runs on a "p2p" interface; a hotspot from the settings on ap0, swlan0, wlan1 and the like.
    return PhoneLink(
        wifi, name,
        hotspot = shared.firstOrNull { it.networkInterface?.name?.startsWith("p2p") != true },
        own = shared.firstOrNull { it.networkInterface?.name?.startsWith("p2p") == true },
    )
}

/**
 * The phone's own hotspot: an interface that is up, has a private IPv4 address and belongs to no network that
 * Android tracks (Wi-Fi, mobile data and VPNs are networks; a tethering interface is not).
 */
@Suppress("DEPRECATION") // Older Android versions do not register the hotspot downstream as a Network.
internal fun hotspotSubnets(context: Context): List<Subnet> {
    val connectivity = context.getSystemService(ConnectivityManager::class.java)
    val tracked = connectivity.allNetworks.filterNot(connectivity::isLocalWifiNetwork)
        .mapNotNull { connectivity.getLinkProperties(it)?.interfaceName }.toSet()
    return runCatching { NetworkInterface.getNetworkInterfaces()?.toList().orEmpty() }.getOrDefault(emptyList()).flatMap { iface ->
        if (!iface.isUp || iface.isLoopback || iface.name in tracked || iface.name.startsWith("tun")) return@flatMap emptyList()
        iface.interfaceAddresses.mapNotNull { link ->
            val ip = link.address as? Inet4Address ?: return@mapNotNull null
            val prefix = link.networkPrefixLength.toInt()
            if (prefix !in 1..32 || !CompanionProtocol.isPrivateIpv4(ip.hostAddress.orEmpty())) return@mapNotNull null
            Subnet(ip, prefix, null, iface)
        }
    }
}

internal fun ConnectivityManager.isLocalWifiNetwork(network: Network): Boolean =
    Build.VERSION.SDK_INT >= 35 && getNetworkCapabilities(network)?.let { capabilities ->
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_LOCAL_NETWORK)
    } == true

/** The Wi-Fi network a TV address belongs to, so traffic to it does not leave on mobile data. */
internal fun networkFor(context: Context, host: String): Network? =
    readPhoneLink(context).wifi?.takeIf { it.contains(host) }?.network

/** Opens the page where the phone's hotspot is turned on, with the closest page the phone has. */
internal fun Context.openHotspotSettings() {
    val pages = listOf(
        Intent("android.settings.TETHER_SETTINGS"),
        Intent().setComponent(ComponentName("com.android.settings", "com.android.settings.TetherSettings")),
        Intent().setComponent(ComponentName("com.android.settings", "com.android.settings.Settings\$TetherSettingsActivity")),
        Intent(Settings.ACTION_WIRELESS_SETTINGS),
        Intent(Settings.ACTION_SETTINGS),
    )
    for (page in pages) {
        try {
            startActivity(page.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        } catch (_: ActivityNotFoundException) {
        } catch (_: SecurityException) {
        }
    }
}

internal fun Context.openWifiSettings() {
    try {
        startActivity(Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        openHotspotSettings()
    }
}

/** A Wi-Fi code as phones show it for their hotspot: `WIFI:T:WPA;S:name;P:password;;`. */
internal data class WifiCode(val ssid: String, val password: String) {
    companion object {
        fun parse(text: String): WifiCode? {
            if (!text.startsWith("WIFI:", ignoreCase = true) || text.length > 300) return null
            val fields = mutableMapOf<String, String>()
            var index = 5
            while (index < text.length) {
                val colon = text.indexOf(':', index).takeIf { it > index } ?: break
                val key = text.substring(index, colon).uppercase()
                val value = StringBuilder()
                index = colon + 1
                while (index < text.length && text[index] != ';') {
                    if (text[index] == '\\' && index + 1 < text.length) index++
                    value.append(text[index])
                    index++
                }
                fields[key] = value.toString()
                index++
            }
            val ssid = fields["S"]?.takeIf { it.isNotEmpty() && it.toByteArray().size <= 32 } ?: return null
            val password = fields["P"].orEmpty()
            if (fields["T"]?.uppercase()?.startsWith("WPA") != true || password.length !in 8..63) return null
            return WifiCode(ssid, password)
        }
    }
}

/**
 * Joins another admin's hotspot from its code. Android 10+ asks the person once and keeps the link while the app
 * holds it; [onLost] tells when the network goes away.
 */
@Suppress("DEPRECATION")
@SuppressLint("MissingPermission")
internal suspend fun joinWifi(context: Context, code: WifiCode, onLost: () -> Unit): JoinedWifi? {
    if (Build.VERSION.SDK_INT < 29) {
        val wifi = context.applicationContext.getSystemService(WifiManager::class.java) ?: return null
        if (!wifi.isWifiEnabled) wifi.isWifiEnabled = true
        val id = wifi.addNetwork(WifiConfiguration().apply {
            SSID = "\"${code.ssid}\""
            preSharedKey = "\"${code.password}\""
        })
        if (id < 0 || !wifi.enableNetwork(id, true)) return null
        return JoinedWifi(null) {}
    }
    val connectivity = context.getSystemService(ConnectivityManager::class.java)
    val request = NetworkRequest.Builder()
        .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
        .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        .setNetworkSpecifier(WifiNetworkSpecifier.Builder().setSsid(code.ssid).setWpa2Passphrase(code.password).build())
        .build()
    var callback: ConnectivityManager.NetworkCallback? = null
    val network = withTimeoutOrNull(60_000) {
        suspendCancellableCoroutine { continuation ->
            val listener = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    if (continuation.isActive) continuation.resume(network)
                }

                override fun onUnavailable() {
                    if (continuation.isActive) continuation.resume(null)
                }

                override fun onLost(network: Network) = onLost()
            }
            callback = listener
            connectivity.requestNetwork(request, listener)
        }
    }
    val registered = callback
    if (network == null) {
        registered?.let { runCatching { connectivity.unregisterNetworkCallback(it) } }
        return null
    }
    return JoinedWifi(network) { registered?.let { runCatching { connectivity.unregisterNetworkCallback(it) } } }
}

internal class JoinedWifi(val network: Network?, private val release: () -> Unit) {
    fun close() = release()
}

/** The code other phones scan to join a network: `WIFI:T:WPA;S:name;P:password;;`. */
internal fun WifiCode.encode(): String {
    fun escape(value: String) = value.replace(Regex("([\\\\;,:\"])"), "\\\\$1")
    return "WIFI:T:WPA;S:${escape(ssid)};P:${escape(password)};;"
}

/** A name and password for a mosque's network that the phone makes itself: digits only, easy to type with a remote. */
internal fun newMosqueNetwork(): WifiCode {
    val random = java.security.SecureRandom()
    val tag = 100 + random.nextInt(900)
    return WifiCode("DIRECT-ms-Masjid-$tag", List(8) { random.nextInt(10) }.joinToString(""))
}

/** The permission Android asks before an app makes a network: "nearby devices", or location before Android 13. */
internal fun ownNetworkPermission(): String =
    if (Build.VERSION.SDK_INT >= 33) android.Manifest.permission.NEARBY_WIFI_DEVICES
    else android.Manifest.permission.ACCESS_FINE_LOCATION

internal fun Context.hasOwnNetworkPermission(): Boolean =
    checkSelfPermission(ownNetworkPermission()) == android.content.pm.PackageManager.PERMISSION_GRANTED

internal fun Context.openWifiSwitch() {
    val panel = if (Build.VERSION.SDK_INT >= 29) Intent(Settings.Panel.ACTION_WIFI) else Intent(Settings.ACTION_WIFI_SETTINGS)
    try {
        startActivity(panel.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        openWifiSettings()
    }
}

internal fun Context.openLocationSettings() {
    try {
        startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        openWifiSettings()
    }
}

/**
 * The network the phone makes by itself where the mosque has no router, with no step in the phone's settings.
 *
 * First choice: a Wi-Fi Direct group, which Android documents for devices without Wi-Fi Direct as an ordinary WPA2
 * access point. The app chooses its name and password, so they stay the same at every visit and on every admin's
 * phone: the TV types the password once and joins by itself afterwards. Android 10+.
 *
 * Second choice: Android's local-only hotspot. Android starts it and chooses a new name and password each time
 * (Android 8 to 15), so the TV must type the password again at each visit.
 */
internal class OwnNetwork(context: Context) {
    private val app = context.applicationContext
    private val p2p = app.getSystemService(android.net.wifi.p2p.WifiP2pManager::class.java)
    private var channel: android.net.wifi.p2p.WifiP2pManager.Channel? = null
    private var hotspot: WifiManager.LocalOnlyHotspotReservation? = null

    enum class Problem { PERMISSION, WIFI_OFF, LOCATION_OFF, FAILED }
    class Failure(val problem: Problem) : java.io.IOException(problem.name)

    /** What runs now: the fixed network, or the local-only hotspot with the name and password Android chose. */
    @Volatile var running: WifiCode? = null
        private set
    @Volatile var fixed = false
        private set

    /** Starts [wanted], or the local-only hotspot when this phone cannot make it. Throws [Failure]. */
    suspend fun start(wanted: WifiCode, onStopped: () -> Unit) {
        if (running == wanted) return
        if (!app.hasOwnNetworkPermission()) throw Failure(Problem.PERMISSION)
        val wifi = app.getSystemService(WifiManager::class.java)
        if (Build.VERSION.SDK_INT < 33 && app.getSystemService(android.location.LocationManager::class.java)?.let {
                Build.VERSION.SDK_INT >= 28 && !it.isLocationEnabled
            } == true
        ) throw Failure(Problem.LOCATION_OFF)
        stop()
        if (Build.VERSION.SDK_INT >= 29 && p2p != null) {
            if (runCatching { wifi?.isWifiEnabled }.getOrNull() != true) throw Failure(Problem.WIFI_OFF)
            if (startGroup(wanted)) {
                running = wanted
                fixed = true
                return
            }
        }
        val reservation = withTimeoutOrNull(20_000) { startLocalHotspot(onStopped) } ?: throw Failure(Problem.FAILED)
        val code = reservation.credentials() ?: run {
            reservation.close()
            throw Failure(Problem.FAILED)
        }
        hotspot = reservation
        running = code
        fixed = false
    }

    @SuppressLint("MissingPermission")
    private suspend fun startGroup(wanted: WifiCode): Boolean {
        val manager = p2p ?: return false
        if (Build.VERSION.SDK_INT < 29) return false
        val config = try {
            android.net.wifi.p2p.WifiP2pConfig.Builder().setNetworkName(wanted.ssid).setPassphrase(wanted.password)
                // 2.4 GHz: many TV boxes have no 5 GHz radio.
                .setGroupOperatingBand(android.net.wifi.p2p.WifiP2pConfig.GROUP_OWNER_BAND_2GHZ).build()
        } catch (_: IllegalArgumentException) {
            return false
        }
        val link = channel ?: manager.initialize(app, android.os.Looper.getMainLooper(), null)?.also { channel = it } ?: return false
        return try {
            p2pCall { manager.removeGroup(link, it) }
            p2pCall { manager.createGroup(link, config, it) } || run {
                kotlinx.coroutines.delay(1_500)
                p2pCall { manager.createGroup(link, config, it) }
            }
        } catch (_: SecurityException) {
            throw Failure(Problem.PERMISSION)
        }
    }

    /** How many devices joined the network the phone made, when Android tells it. */
    @SuppressLint("MissingPermission")
    suspend fun joinedDevices(): Int {
        val manager = p2p ?: return 0
        val link = channel ?: return 0
        if (!fixed) return 0
        return try {
            suspendCancellableCoroutine { result ->
                manager.requestGroupInfo(link) { group -> if (result.isActive) result.resume(group?.clientList?.size ?: 0) }
            }
        } catch (_: SecurityException) {
            0
        }
    }

    fun stop() {
        hotspot?.close()
        hotspot = null
        channel?.let { link -> runCatching { p2p?.removeGroup(link, null) } }
        running = null
        fixed = false
    }

    @SuppressLint("MissingPermission")
    private suspend fun startLocalHotspot(onStopped: () -> Unit): WifiManager.LocalOnlyHotspotReservation? =
        suspendCancellableCoroutine { result ->
            val wifi = app.getSystemService(WifiManager::class.java)
            if (wifi == null) {
                result.resume(null)
                return@suspendCancellableCoroutine
            }
            val callback = object : WifiManager.LocalOnlyHotspotCallback() {
                override fun onStarted(reservation: WifiManager.LocalOnlyHotspotReservation) {
                    if (result.isActive) result.resume(reservation) else reservation.close()
                }

                override fun onStopped() = onStopped()

                override fun onFailed(reason: Int) {
                    if (result.isActive) result.resume(null)
                }
            }
            try {
                wifi.startLocalOnlyHotspot(callback, android.os.Handler(android.os.Looper.getMainLooper()))
            } catch (_: SecurityException) {
                if (result.isActive) result.resume(null)
            } catch (_: IllegalStateException) {
                if (result.isActive) result.resume(null)
            }
        }

    @Suppress("DEPRECATION")
    private fun WifiManager.LocalOnlyHotspotReservation.credentials(): WifiCode? {
        val (name, password) = if (Build.VERSION.SDK_INT >= 30) {
            softApConfiguration.let { it.ssid to it.passphrase }
        } else {
            wifiConfiguration?.let { it.SSID to it.preSharedKey } ?: return null
        }
        if (name.isNullOrBlank() || password.isNullOrBlank()) return null
        return WifiCode(name.removeSurrounding("\""), password.removeSurrounding("\""))
    }
}

private suspend fun p2pCall(action: (android.net.wifi.p2p.WifiP2pManager.ActionListener) -> Unit): Boolean =
    suspendCancellableCoroutine { result ->
        action(object : android.net.wifi.p2p.WifiP2pManager.ActionListener {
            override fun onSuccess() {
                if (result.isActive) result.resume(true)
            }

            override fun onFailure(reason: Int) {
                if (result.isActive) result.resume(false)
            }
        })
    }
