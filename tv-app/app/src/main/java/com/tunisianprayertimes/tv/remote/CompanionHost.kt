package com.tunisianprayertimes.tv.remote

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.SystemClock
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.net.Socket
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.Principal
import java.security.PrivateKey
import java.security.cert.X509Certificate
import java.security.spec.ECGenParameterSpec
import java.util.Date
import java.util.concurrent.atomic.AtomicLong
import javax.net.ssl.SSLContext
import javax.net.ssl.X509ExtendedKeyManager
import javax.security.auth.x500.X500Principal
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

/** Kept alive while a TV with approved administrators is displaying or accepting a new phone. */
internal class CompanionHost(private val context: Context) {
    val pairings = CompanionPairings(
        context.getSharedPreferences("mosque-admin-phones", Context.MODE_PRIVATE),
        SystemClock::elapsedRealtime,
    )
    private var listener: NsdManager.RegistrationListener? = null
    private var server: DashboardServer? = null
    private var closed = false
    private val nsd = context.getSystemService(NsdManager::class.java)
    private val lastAdminUse = AtomicLong(-1)

    fun recentlyUsed(): Boolean = lastAdminUse.get().let { it >= 0 && SystemClock.elapsedRealtime() - it < 5 * 60_000L }

    data class Endpoint(val port: Int, val pin: String) {
        fun invitation(host: String?, secret: String?): String? =
            if (host != null && secret != null && CompanionProtocol.isPrivateIpv4(host)) {
                CompanionProtocol.Invitation(host, port, pin, secret).encode()
            } else null
    }

    @Synchronized fun start(backend: DashboardBackend, installUpdateFile: ((File) -> String)? = null, status: () -> String): Endpoint {
        check(!closed)
        stop()
        val identity = synchronized(identityLock) { Identity.load() }
        val routes = CompanionRoutes(pairings, backend, status, context.cacheDir, installUpdateFile) {
            lastAdminUse.set(SystemClock.elapsedRealtime())
        }
        val server = DashboardServer(routes::admit, routes::handle, identity.tls.serverSocketFactory)
        val port = try {
            server.start(CompanionProtocol.PORT)
        } catch (e: Exception) {
            server.stop()
            throw e
        }
        this.server = server
        advertise(identity.pin, port)
        return Endpoint(port, identity.pin)
    }

    @Synchronized fun stop() {
        val registration = listener
        listener = null
        if (registration != null) runCatching { nsd?.unregisterService(registration) }
        server?.stop()
        server = null
    }

    @Synchronized fun close() {
        closed = true
        stop()
    }

    private fun advertise(pin: String, port: Int) {
        val info = NsdServiceInfo().apply {
            serviceName = CompanionProtocol.serviceName(pin)
            serviceType = CompanionProtocol.SERVICE_TYPE
            setPort(port)
        }
        val registration = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) {
                synchronized(this@CompanionHost) {
                    if (listener !== this) runCatching { nsd?.unregisterService(this) }
                }
            }
            override fun onRegistrationFailed(info: NsdServiceInfo, error: Int) = Unit
            override fun onServiceUnregistered(info: NsdServiceInfo) = Unit
            override fun onUnregistrationFailed(info: NsdServiceInfo, error: Int) = Unit
        }
        listener = registration
        runCatching { nsd?.registerService(info, NsdManager.PROTOCOL_DNS_SD, registration) }
    }

    private class Identity(val certificate: X509Certificate, val key: PrivateKey) {
        val pin = CompanionProtocol.hash(certificate.encoded)
        val tls: SSLContext = SSLContext.getInstance("TLS").apply {
            init(arrayOf(object : X509ExtendedKeyManager() {
                override fun getClientAliases(type: String?, issuers: Array<out Principal>?) = null
                override fun chooseClientAlias(types: Array<out String>?, issuers: Array<out Principal>?, socket: Socket?) = null
                override fun getServerAliases(type: String?, issuers: Array<out Principal>?) =
                    if (type == "EC") arrayOf(ALIAS) else null
                override fun chooseServerAlias(type: String?, issuers: Array<out Principal>?, socket: Socket?) =
                    if (type == "EC") ALIAS else null
                override fun getCertificateChain(alias: String?) = if (alias == ALIAS) arrayOf(certificate) else null
                override fun getPrivateKey(alias: String?) = if (alias == ALIAS) key else null
            }), null, null)
        }

        companion object {
            private const val ALIAS = "mosque-admin-tv-identity"

            fun load(): Identity {
                val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
                if (!store.containsAlias(ALIAS)) {
                    KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, "AndroidKeyStore").apply {
                        initialize(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_SIGN)
                            .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                            // Conscrypt can supply a prehashed TLS transcript to the platform signer.
                            .setDigests(KeyProperties.DIGEST_NONE, KeyProperties.DIGEST_SHA256,
                                KeyProperties.DIGEST_SHA384, KeyProperties.DIGEST_SHA512)
                            .setCertificateSubject(X500Principal("CN=Mosque Screen"))
                            .setCertificateNotBefore(Date(0))
                            .setCertificateNotAfter(Date(4_102_444_800_000L))
                            .build())
                        generateKeyPair()
                    }
                }
                return Identity(store.getCertificate(ALIAS) as X509Certificate, store.getKey(ALIAS, null) as PrivateKey)
            }
        }
    }

    private companion object {
        val identityLock = Any()
    }
}

internal class CompanionRoutes(
    private val pairings: CompanionPairings,
    backend: DashboardBackend,
    private val status: () -> String,
    private val cacheDir: File,
    private val installUpdateFile: ((File) -> String)?,
    private val onAdminRequest: () -> Unit,
) {
    private val dashboard = DashboardRoutes("", backend)

    fun admit(head: RequestHead): Admission {
        if (!CompanionProtocol.isPrivateIpv4(head.remote)) return Admission.Reject(denied)
        val credential = bearer(head.headers)
        if (head.path == CompanionProtocol.PAIR && head.method == "POST") {
            return if (pairings.invites(credential)) Admission.Accept(512) else Admission.Reject(denied)
        }
        if (!pairings.allows(credential)) return Admission.Reject(denied)
        return when (head.path) {
            CompanionProtocol.STATUS, CompanionProtocol.FORGET -> Admission.Accept(0)
            CompanionProtocol.UPDATE_APK -> admitUpdate(head, credential)
            else -> dashboard.admitTrusted(head)
        }
    }

    private fun admitUpdate(head: RequestHead, credential: String): Admission {
        val install = installUpdateFile
        if (head.method != "POST" || install == null || head.headers["content-type"] != CompanionProtocol.APK_TYPE) {
            return Admission.Reject(HttpResponse.json(404, """{"error":"التحديث من ملف غير متاح لهذا الإصدار"}"""))
        }
        return Admission.ReceiveFile(CompanionProtocol.MAX_APK_BYTES, cacheDir) { file ->
            if (!pairings.allows(credential)) denied
            else {
                onAdminRequest()
                HttpResponse.json(200, buildJsonObject {
                    put("message", JsonPrimitive(install(file)))
                }.toString())
            }
        }
    }

    fun handle(request: HttpRequest): HttpResponse {
        val credential = bearer(request.headers)
        if (request.path == CompanionProtocol.PAIR && request.method == "POST") {
            val body = runCatching { Json.parseToJsonElement(request.text) as? JsonObject }.getOrNull()
                ?: return HttpResponse.json(400, """{"error":"طلب ربط غير صالح"}""")
            return when (pairings.request(credential, body.field("key"), body.field("name"))) {
                CompanionPairings.Request.WAITING -> HttpResponse.json(200, """{"waiting":true}""")
                CompanionPairings.Request.FORBIDDEN -> denied
                CompanionPairings.Request.FULL -> HttpResponse.json(409, """{"error":"ألغِ ربط هاتف من إعدادات التلفاز أولًا"}""")
                CompanionPairings.Request.BUSY -> HttpResponse.json(409, """{"error":"هناك طلب ربط آخر على التلفاز"}""")
            }
        }
        if (!pairings.allows(credential)) return denied
        if (request.path.startsWith("/api/")) onAdminRequest()
        return when (request.method to request.path) {
            "GET" to CompanionProtocol.STATUS -> HttpResponse.json(200, status())
            "POST" to CompanionProtocol.FORGET -> HttpResponse.json(
                if (pairings.revoke(CompanionProtocol.tokenHash(credential))) 200 else 500, "{}",
            )
            else -> dashboard.handleTrusted(request)
        }
    }

    private fun JsonObject.field(name: String): String = (this[name] as? JsonPrimitive)?.takeIf { it.isString }?.content.orEmpty()
    private fun bearer(headers: Map<String, String>): String = headers["authorization"]?.removePrefix("Bearer ").orEmpty()
    private val denied = HttpResponse.json(403, """{"error":"ربط الهاتف غير صالح. اربطه من إعدادات التلفاز."}""")
}
