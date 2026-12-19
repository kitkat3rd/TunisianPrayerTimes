package com.tunisianprayertimes.mosqueadmin

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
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
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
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
)

internal data class ScreenStatus(
    val name: String,
    val configured: Boolean,
    val canStart: Boolean,
    val boot: String?,
    val automaticStartup: Boolean,
) {
    fun passedRestart(previous: String?): Boolean = configured && canStart && previous != null &&
        boot != null && previous != boot && automaticStartup
}

internal class AccessRevoked : IOException()

internal class ScreenConnection(private val endpoint: Endpoint, private val pin: String) {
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
        val connection = (uri.toURL().openConnection(Proxy.NO_PROXY) as HttpsURLConnection).apply {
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
        if (response.status != 200) throw IOException("status")
        val fields = JSONObject(response.text)
        return ScreenStatus(fields.getString("name"), fields.getBoolean("configured"), fields.getBoolean("canStart"),
            fields.optString("boot", "").takeIf { it.isNotBlank() && it != "null" }, fields.getBoolean("automaticStartup"))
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
@Suppress("DEPRECATION")
internal suspend fun findService(
    context: Context,
    type: String,
    name: String? = null,
    host: String? = null,
    timeoutMillis: Long = 5_000,
): Endpoint? = withTimeoutOrNull(timeoutMillis) {
    suspendCancellableCoroutine { result ->
        val nsd = context.getSystemService(NsdManager::class.java)
        val listener = object : NsdManager.DiscoveryListener {
            override fun onStartDiscoveryFailed(type: String, error: Int) {
                if (result.isActive) result.resume(null)
                runCatching { nsd.stopServiceDiscovery(this) }
            }
            override fun onStopDiscoveryFailed(type: String, error: Int) = Unit
            override fun onDiscoveryStarted(type: String) = Unit
            override fun onDiscoveryStopped(type: String) = Unit
            override fun onServiceLost(service: NsdServiceInfo) = Unit

            override fun onServiceFound(service: NsdServiceInfo) {
                if (!result.isActive || (name != null && service.serviceName != name &&
                        !service.serviceName.startsWith("$name ("))) return
                val discovery = this
                runCatching {
                    nsd.resolveService(service, object : NsdManager.ResolveListener {
                        override fun onResolveFailed(service: NsdServiceInfo, error: Int) = Unit
                        override fun onServiceResolved(resolved: NsdServiceInfo) {
                            val address = resolved.host?.hostAddress ?: return
                            if (host != null && address != host) return
                            val endpoint = runCatching { Endpoint(address, resolved.port) }.getOrNull()
                            if (endpoint != null && result.isActive) {
                                runCatching { nsd.stopServiceDiscovery(discovery) }
                                result.resume(endpoint)
                            }
                        }
                    })
                }
            }
        }
        result.invokeOnCancellation { runCatching { nsd.stopServiceDiscovery(listener) } }
        try {
            nsd.discoverServices(type, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (_: RuntimeException) {
            if (result.isActive) result.resume(null)
        }
    }
}
