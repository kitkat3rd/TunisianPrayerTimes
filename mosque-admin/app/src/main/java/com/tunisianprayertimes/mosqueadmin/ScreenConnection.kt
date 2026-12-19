package com.tunisianprayertimes.mosqueadmin

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import com.tunisianprayertimes.tv.remote.CompanionProtocol
import com.tunisianprayertimes.tv.remote.HttpResponse
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.Proxy
import java.net.URI
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.X509TrustManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

internal data class Endpoint(val host: String, val port: Int) {
    init {
        require(CompanionProtocol.isPrivateIpv4(host) && port in 1024..65535)
    }

    companion object {
        fun parse(text: String): Endpoint? {
            val parts = text.trim().split(':')
            val port = parts.getOrNull(1)?.toIntOrNull() ?: return null
            return if (parts.size == 2) runCatching { Endpoint(parts[0], port) }.getOrNull() else null
        }
    }
}

internal data class SavedScreen(
    val pin: String,
    val key: String,
    val endpoint: Endpoint,
    val name: String,
    val bootBeforeTest: String? = null,
    /** The network this TV joins when the phone makes it (a mosque without a router). */
    val network: WifiCode? = null,
    /** The mosque this TV belongs to (one id for all its TVs; "" for a TV not grouped yet), and its own label. */
    val mosque: String = "",
    val label: String = "",
    /** The mosque's name ("" when none) and its place, as the TV last said: the home lists mosques without a connection. */
    val mosqueName: String = "",
    val place: String = "",
) {
    /** The group this TV is listed under: its mosque, or itself alone before it has one. */
    val mosqueKey: String get() = mosque.ifBlank { "tv:$pin" }

    fun withStatus(info: ScreenStatus) =
        copy(name = info.name, mosque = info.mosque, label = info.label, mosqueName = info.mosqueName, place = info.place)
}

internal data class ScreenStatus(
    val name: String,
    val configured: Boolean,
    val canStart: Boolean,
    val boot: String?,
    val automaticStartup: Boolean,
    val mosque: String = "",
    val label: String = "",
    val mosqueName: String = "",
    val place: String = "",
) {
    fun passedRestart(previous: String?): Boolean = configured && canStart && previous != null &&
        boot != null && previous != boot && automaticStartup
}

internal class AccessRevoked : IOException()
internal class InstallerApprovalDeclined : IOException()

/** [network] is the Wi‑Fi the TV is on, so requests do not leave on mobile data when that Wi‑Fi has no internet. */
internal class ScreenConnection(private val endpoint: Endpoint, private val pin: String, private val network: Network? = null) {
    private val trust = object : X509TrustManager {
        override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {
            throw CertificateException("Client certificates aren't used")
        }
        override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
            if (chain?.firstOrNull()?.let { CompanionProtocol.hash(it.encoded) } != pin) {
                throw CertificateException("The TV certificate differs from its QR code")
            }
        }
    }
    private val tls = SSLContext.getInstance("TLS").apply { init(null, arrayOf(trust), null) }

    fun request(
        key: String,
        method: String,
        path: String,
        query: String? = null,
        body: ByteArray = ByteArray(0),
        type: String? = null,
        file: java.io.File? = null,
    ): HttpResponse {
        require(path.startsWith('/') && !path.startsWith("//"))
        require(file == null || method == "POST" && body.isEmpty())
        val route = URI("https", null, endpoint.host, endpoint.port, path, null, null).toASCIIString()
        val uri = URI(if (query == null) route else "$route?$query")
        val url = uri.toURL()
        val opened = network?.openConnection(url, Proxy.NO_PROXY) ?: url.openConnection(Proxy.NO_PROXY)
        val connection = (opened as HttpsURLConnection).apply {
            sslSocketFactory = tls.socketFactory
            hostnameVerifier = javax.net.ssl.HostnameVerifier { _, session ->
                // The fingerprint is the TV's identity even when its LAN address changes.
                runCatching { CompanionProtocol.hash(session.peerCertificates.first().encoded) == pin }.getOrDefault(false)
            }
            instanceFollowRedirects = false
            connectTimeout = 2_500
            readTimeout = if (file == null) 28_000 else 60_000
            requestMethod = method
            setRequestProperty("Authorization", "Bearer $key")
            if (method == "POST") {
                doOutput = true
                setFixedLengthStreamingMode(file?.length() ?: body.size.toLong())
                setRequestProperty("Content-Type", type ?: "text/plain; charset=utf-8")
            }
        }
        try {
            if (method == "POST") connection.outputStream.use { output ->
                if (file == null) output.write(body) else file.inputStream().use { it.copyTo(output, 64 * 1024) }
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val data = stream?.use { it.readBoundedBytes(15 * 1024 * 1024) } ?: ByteArray(0)
            val contentType = connection.contentType?.takeIf { it.length <= 100 && !it.any(Char::isISOControl) }
                ?: "application/octet-stream"
            return HttpResponse(status, contentType, data)
        } finally {
            connection.disconnect()
        }
    }

    fun status(key: String): ScreenStatus {
        val response = request(key, "GET", CompanionProtocol.STATUS)
        if (response.status == 403) throw AccessRevoked()
        if (response.status == 409) throw InstallerApprovalDeclined()
        if (response.status != 200) throw IOException("status")
        val fields = JSONObject(response.text)
        return ScreenStatus(fields.getString("name"), fields.getBoolean("configured"), fields.getBoolean("canStart"),
            fields.optString("boot", "").takeIf { it.isNotBlank() && it != "null" }, fields.getBoolean("automaticStartup"),
            fields.optString("mosque"), fields.optString("label"), fields.optString("mosqueName"), fields.optString("place"))
    }
}

internal fun InputStream.readBoundedBytes(maximum: Int): ByteArray = ByteArrayOutputStream().let { output ->
    val buffer = ByteArray(32 * 1024)
    while (true) {
        val size = read(buffer)
        if (size == -1) break
        if (output.size() + size > maximum) throw IOException("Response too large")
        output.write(buffer, 0, size)
    }
    output.toByteArray()
}

/** Resolves one advertised service. The caller still verifies the address or the pinned certificate. */
internal suspend fun findService(
    context: Context,
    type: String,
    name: String? = null,
    host: String? = null,
    timeoutMillis: Long = 5_000,
): Endpoint? = withTimeoutOrNull(timeoutMillis) {
    watchServiceEndpoints(context, type, name, host).firstOrNull { it.isNotEmpty() }?.first()
}

private data class ServiceKey(val name: String, val network: Network?)

private fun NsdServiceInfo.key() = ServiceKey(serviceName, if (Build.VERSION.SDK_INT >= 33) network else null)

/** A resolved service: where it answers, its name and its text attributes (a Cast device's name and model). */
internal data class SeenService(val endpoint: Endpoint, val name: String, val attributes: Map<String, String>)

internal fun watchServiceEndpoints(
    context: Context,
    type: String,
    name: String? = null,
    host: String? = null,
    hotspotOnly: Boolean = false,
): Flow<List<Endpoint>> = watchServices(context, type, name, host, hotspotOnly).map { seen -> seen.map(SeenService::endpoint).distinct() }

/** Watches active IPv4 services. Legacy NSD can resolve only one service at a time. */
@Suppress("DEPRECATION")
internal fun watchServices(
    context: Context,
    type: String,
    name: String? = null,
    host: String? = null,
    hotspotOnly: Boolean = false,
): Flow<List<SeenService>> = callbackFlow {
    val nsd = context.getSystemService(NsdManager::class.java)
    val connectivity = context.getSystemService(ConnectivityManager::class.java)
    val multicastLock = if (Build.VERSION.SDK_INT <= 33) {
        context.applicationContext.getSystemService(WifiManager::class.java)
            ?.createMulticastLock("mosque-service-discovery")?.apply { acquire() }
    } else null
    val announced = mutableMapOf<ServiceKey, NsdServiceInfo>()
    val pending = ArrayDeque<NsdServiceInfo>()
    val resolved = mutableMapOf<ServiceKey, SeenService>()
    var resolving = false

    fun publish() {
        trySend(resolved.values.toList())
    }

    fun resolveNext() {
        while (isActive && !resolving && pending.isNotEmpty()) {
            val service = pending.removeFirst()
            val key = service.key()
            if (announced[key] !== service) continue
            resolving = true
            try {
                nsd.resolveService(service, object : NsdManager.ResolveListener {
                    override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                        resolving = false
                        resolveNext()
                    }

                    override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                        if (announced[key] === service) {
                            val addresses = if (Build.VERSION.SDK_INT >= 34) serviceInfo.hostAddresses
                                else listOfNotNull(serviceInfo.host)
                            val endpoint = addresses.firstNotNullOfOrNull { address ->
                                address.hostAddress?.takeIf { host == null || it == host }
                                    ?.let { Endpoint.parse("$it:${serviceInfo.port}") }
                            }
                            if (endpoint != null) {
                                val attributes = runCatching {
                                    serviceInfo.attributes.mapValues { (_, value) -> value?.decodeToString().orEmpty().take(120) }
                                }.getOrDefault(emptyMap())
                                resolved[key] = SeenService(endpoint, serviceInfo.serviceName.orEmpty().take(60), attributes)
                                publish()
                            }
                        }
                        resolving = false
                        resolveNext()
                    }
                })
            } catch (_: RuntimeException) {
                resolving = false
            }
        }
    }

    val listener = object : NsdManager.DiscoveryListener {
        override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
            trySend(emptyList())
            close()
        }
        override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
        override fun onDiscoveryStarted(serviceType: String) = Unit
        override fun onDiscoveryStopped(serviceType: String) {
            trySend(emptyList())
            close()
        }

        override fun onServiceFound(service: NsdServiceInfo) {
            val key = service.key()
            if (!isActive || (hotspotOnly && key.network != null && !connectivity.isLocalWifiNetwork(key.network)) ||
                (name != null && key.name != name && !key.name.startsWith("$name (")) ||
                announced.putIfAbsent(key, service) != null
            ) return
            pending.addLast(service)
            resolveNext()
        }

        override fun onServiceLost(service: NsdServiceInfo) {
            val key = service.key()
            announced.remove(key)
            if (resolved.remove(key) != null) publish()
        }
    }
    publish()
    try {
        nsd.discoverServices(type, NsdManager.PROTOCOL_DNS_SD, listener)
    } catch (_: RuntimeException) {
        close()
    }
    awaitClose {
        runCatching { nsd.stopServiceDiscovery(listener) }
        multicastLock?.release()
    }
}
