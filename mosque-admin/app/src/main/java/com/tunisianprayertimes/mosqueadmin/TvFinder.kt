package com.tunisianprayertimes.mosqueadmin

import android.content.Context
import android.os.SystemClock
import android.util.Xml
import java.io.IOException
import java.io.StringReader
import java.net.DatagramPacket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.URI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.xmlpull.v1.XmlPullParser

/** Which drawings of the TV's settings menus fit this TV. Only the drawings differ; the setup is the same. */
internal enum class TvMenus { ANDROID_TV, GOOGLE_TV, FIRE_OS }

/** A device on the phone's network that may be the mosque's TV. */
internal data class FoundTv(
    val host: String,
    val name: String? = null,
    val maker: String? = null,
    val menus: TvMenus? = null,
    /** It announced itself the way Android TVs do (Cast with a screen, the TV remote service, an Amazon device). */
    val android: Boolean = false,
    /** Its developer connection already answers: nothing to unlock. */
    val debugOpen: Boolean = false,
    /** "Pair device with pairing code" is open on its screen. */
    val pairing: Endpoint? = null,
) {
    val label: String get() = name ?: maker ?: host
}

/**
 * Watches the phone's networks for TVs, in every way an Android TV can show itself, and, when [knock] is on, by
 * trying the developer connection's port on each address of the phone's own small networks (a /24 at home or on a
 * hotspot). Knocking finds boxes that announce nothing but allow debugging from the factory. It only runs while
 * someone is installing a TV.
 */
internal fun watchTvs(context: Context, knock: Boolean): Flow<List<FoundTv>> = callbackFlow {
    val app = context.applicationContext
    val sources = mutableMapOf<String, Map<String, FoundTv>>()
    fun publish(source: String, found: Map<String, FoundTv>) {
        synchronized(sources) {
            sources[source] = found
            // The phone itself answers on its own networks (its wireless debugging, its DIAL): never a TV.
            val own = ownAddresses()
            trySend(merge(sources.values).filterNot { it.host in own })
        }
    }
    trySend(emptyList())
    val announcements = listOf(
        "_googlecast._tcp." to { seen: SeenService ->
            val video = seen.attributes["ca"]?.toIntOrNull()?.let { it and 1 == 1 } ?: true
            val model = seen.attributes["md"]
            if (!video || model?.contains("Nest", ignoreCase = true) == true || model?.contains("Home", ignoreCase = true) == true) null
            else FoundTv(seen.endpoint.host, name = seen.attributes["fn"], maker = model, android = true)
        },
        "_androidtvremote2._tcp." to { seen: SeenService -> FoundTv(seen.endpoint.host, name = seen.name, android = true) },
        "_adb-tls-pairing._tcp." to { seen: SeenService -> FoundTv(seen.endpoint.host, android = true, pairing = seen.endpoint) },
    )
    for ((type, read) in announcements) {
        launch {
            watchServices(app, type).collect { seen ->
                publish(type, seen.mapNotNull(read).associateBy { it.host })
            }
        }
    }
    launch(Dispatchers.IO) {
        while (isActive) {
            val subnets = readPhoneLink(app).subnets
            publish("dial", subnets.flatMap { subnet -> runCatching { dialSearch(subnet) }.getOrDefault(emptyList()) }.associateBy { it.host })
            delay(4_000)
        }
    }
    if (knock) launch(Dispatchers.IO) {
        while (isActive) {
            val subnets = readPhoneLink(app).subnets
            val open = knockAll(subnets, ADB_PORT)
            publish("knock", open.associateWith { FoundTv(it, debugOpen = true) })
            delay(2_500)
        }
    }
    awaitClose()
}.flowOn(Dispatchers.Default)

private fun merge(sources: Collection<Map<String, FoundTv>>): List<FoundTv> =
    sources.flatMap { it.values }.groupBy { it.host }.map { (host, parts) ->
        FoundTv(
            host = host,
            name = parts.firstNotNullOfOrNull { it.name?.takeIf(String::isNotBlank) },
            maker = parts.firstNotNullOfOrNull { it.maker?.takeIf(String::isNotBlank) },
            menus = parts.firstNotNullOfOrNull { it.menus },
            android = parts.any { it.android },
            debugOpen = parts.any { it.debugOpen },
            pairing = parts.firstNotNullOfOrNull { it.pairing },
        )
    }.sortedWith(compareByDescending<FoundTv> { it.debugOpen || it.pairing != null }.thenByDescending { it.android }.thenBy { it.label })

internal const val ADB_PORT = 5555

/** The addresses among the subnets' hosts where [port] accepts a connection. */
internal suspend fun knockAll(subnets: List<Subnet>, port: Int, timeoutMillis: Int = 350): List<String> = coroutineScope {
    val gate = Semaphore(64)
    subnets.flatMap { subnet -> subnet.neighbours().map { it to subnet } }.map { (host, subnet) ->
        async(Dispatchers.IO) { gate.withPermit { host.takeIf { portOpen(subnet, host, port, timeoutMillis) } } }
    }.awaitAll().filterNotNull()
}

internal fun portOpen(subnet: Subnet, host: String, port: Int, timeoutMillis: Int): Boolean = try {
    openSocket(subnet).use { socket ->
        socket.connect(InetSocketAddress(host, port), timeoutMillis)
        true
    }
} catch (_: IOException) {
    false
}

private fun openSocket(subnet: Subnet): Socket =
    subnet.network?.socketFactory?.createSocket() ?: Socket().apply { bind(InetSocketAddress(subnet.local, 0)) }

private const val DIAL_GROUP = "239.255.255.250"
private const val DIAL_PORT = 1900
private const val DIAL_SERVICE = "urn:dial-multiscreen-org:service:dial:1"
private const val REPLY_WINDOW_MS = 2_000L
private const val MAX_DESCRIPTION_BYTES = 64 * 1024

/** DIAL is how most smart TVs and TV sticks answer "who can show a screen here?". */
private fun dialSearch(subnet: Subnet): List<FoundTv> {
    val replies = linkedMapOf<String, URI>()
    val request = listOf(
        "M-SEARCH * HTTP/1.1", "HOST: $DIAL_GROUP:$DIAL_PORT", "MAN: \"ssdp:discover\"",
        "MX: 2", "ST: $DIAL_SERVICE", "USER-AGENT: Android MosqueAdmin/1", "", "",
    ).joinToString("\r\n").toByteArray(Charsets.US_ASCII)
    MulticastSocket(null as InetSocketAddress?).use { socket ->
        subnet.network?.bindSocket(socket)
        socket.reuseAddress = true
        socket.bind(InetSocketAddress(subnet.local, 0))
        subnet.networkInterface?.let { socket.networkInterface = it }
        socket.timeToLive = 1
        socket.send(DatagramPacket(request, request.size, InetAddress.getByName(DIAL_GROUP), DIAL_PORT))
        val deadline = SystemClock.elapsedRealtime() + REPLY_WINDOW_MS
        val buffer = ByteArray(4_096)
        while (replies.size < 16) {
            val remaining = deadline - SystemClock.elapsedRealtime()
            if (remaining <= 0) break
            socket.soTimeout = remaining.toInt()
            val packet = DatagramPacket(buffer, buffer.size)
            try {
                socket.receive(packet)
            } catch (_: SocketTimeoutException) {
                break
            }
            val peer = packet.address?.hostAddress ?: continue
            if (!subnet.contains(peer) || peer in replies) continue
            val response = String(packet.data, packet.offset, packet.length, Charsets.US_ASCII)
            dialLocation(response, peer)?.let { replies[peer] = it }
        }
    }
    return replies.mapNotNull { (peer, location) ->
        val description = runCatching { readDescription(subnet, peer, location) }.getOrNull() ?: return@mapNotNull null
        describe(peer, description)
    }
}

private fun dialLocation(response: String, peer: String): URI? {
    val lines = response.lineSequence().iterator()
    if (!lines.hasNext() || lines.next().split(' ').getOrNull(1) != "200") return null
    val headers = lines.asSequence().mapNotNull { line ->
        val separator = line.indexOf(':')
        if (separator <= 0) null else line.substring(0, separator).trim().lowercase() to line.substring(separator + 1).trim()
    }.toMap()
    if (headers["st"]?.equals(DIAL_SERVICE, ignoreCase = true) != true) return null
    val location = headers["location"]?.let { runCatching { URI(it) }.getOrNull() } ?: return null
    return location.takeIf { it.scheme == "http" && it.host == peer && it.userInfo == null && (it.port == -1 || it.port in 1..65535) }
}

/** The description is plain HTTP from the device that answered, read once with no redirect. */
private fun readDescription(subnet: Subnet, peer: String, location: URI): String? {
    val port = if (location.port == -1) 80 else location.port
    val path = URI(location.toASCIIString()).let { it.rawPath.ifEmpty { "/" } + it.rawQuery?.let { query -> "?$query" }.orEmpty() }
    return openSocket(subnet).use { socket ->
        socket.connect(InetSocketAddress(peer, port), 1_000)
        socket.soTimeout = 1_000
        val request = "GET $path HTTP/1.0\r\nHost: ${location.host}:$port\r\nConnection: close\r\n\r\n"
        socket.getOutputStream().write(request.toByteArray(Charsets.US_ASCII))
        val response = socket.getInputStream().readBoundedBytes(MAX_DESCRIPTION_BYTES).decodeToString()
        if (response.lineSequence().first().split(' ').getOrNull(1) != "200") null
        else response.substringAfter("\r\n\r\n", "").takeIf { it.isNotBlank() }
    }
}

private fun describe(host: String, description: String): FoundTv? = runCatching {
    val parser = Xml.newPullParser()
    parser.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
    parser.setInput(StringReader(description))
    var friendly = ""
    var manufacturer = ""
    var model = ""
    while (parser.next() != XmlPullParser.END_DOCUMENT) {
        if (parser.eventType != XmlPullParser.START_TAG) continue
        when (parser.name) {
            "friendlyName" -> friendly = parser.nextText().trim()
            "manufacturer" -> manufacturer = parser.nextText().trim()
            "modelName" -> model = parser.nextText().trim()
        }
    }
    // Amazon's sticks and TVs use their own settings menus; the setup itself is the same.
    val amazon = manufacturer.startsWith("Amazon", ignoreCase = true) || model.startsWith("AFT", ignoreCase = true)
    FoundTv(
        host = host,
        name = friendly.take(60).ifBlank { null },
        maker = listOf(manufacturer, model).filter { it.isNotBlank() }.distinct().joinToString(" ").take(60).ifBlank { null },
        menus = if (amazon) TvMenus.FIRE_OS else null,
        android = amazon,
    )
}.getOrNull()

/** Every IPv4 address of this phone, on all its networks. */
private fun ownAddresses(): Set<String> = runCatching {
    java.net.NetworkInterface.getNetworkInterfaces()?.toList().orEmpty().flatMap { iface ->
        iface.inetAddresses.toList().filterIsInstance<java.net.Inet4Address>().mapNotNull { it.hostAddress }
    }.toSet()
}.getOrDefault(emptySet())
