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
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject

/** Kept alive while a TV with approved administrators is displaying or accepting a new phone. */
internal class CompanionHost(private val context: Context) {
    val pairings = CompanionPairings.open(context, SystemClock::elapsedRealtime)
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

    @Synchronized fun start(
        backend: DashboardBackend,
        actions: CompanionActions,
        installUpdateFile: ((File) -> String)? = null,
        status: () -> String,
    ): Endpoint {
        check(!closed)
        stop()
        val identity = synchronized(identityLock) { Identity.load() }
        val routes = CompanionRoutes(pairings, backend, status, context.cacheDir, installUpdateFile, actions) {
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
        return Endpoint(port, identity.pin).also { InstallerPairing.endpoint = it }
    }

    @Synchronized fun stop() {
        val registration = listener
        listener = null
        if (registration != null) runCatching { nsd?.unregisterService(registration) }
        server?.stop()
        server = null
        InstallerPairing.endpoint = null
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

/** What an approved phone can ask of the TV beyond its settings. */
internal interface CompanionActions {
    /** Turns developer options off. False when this build has no permission for it. */
    fun closeDebugging(): Boolean

    /** Saves the mosque this TV belongs to and its label; null leaves a value as it is. */
    fun saveScreen(mosque: String?, label: String?)

    /** Shows the TV's label on its screen for a few seconds. */
    fun identify()
}

internal class CompanionRoutes(
    private val pairings: CompanionPairings,
    backend: DashboardBackend,
    private val status: () -> String,
    private val cacheDir: File,
    private val installUpdateFile: ((File) -> String)?,
    private val actions: CompanionActions,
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
            CompanionProtocol.STATUS, CompanionProtocol.FORGET, CompanionProtocol.INVITE,
            CompanionProtocol.ADMINS, CompanionProtocol.CLOSE_DEBUGGING, CompanionProtocol.IDENTIFY -> Admission.Accept(0)
            CompanionProtocol.ADMINS_REMOVE -> Admission.Accept(256)
            CompanionProtocol.SCREEN -> Admission.Accept(512)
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
            return when (pairings.request(credential, body.field("key"), body.field("name"), body.field("device"))) {
                CompanionPairings.Request.APPROVED -> HttpResponse.json(200, """{"waiting":false}""")
                CompanionPairings.Request.WAITING -> HttpResponse.json(200, """{"waiting":true}""")
                CompanionPairings.Request.FORBIDDEN -> denied
                CompanionPairings.Request.BANNED -> HttpResponse.json(403, """{"banned":true,"error":"$BANNED"}""")
                CompanionPairings.Request.FULL -> HttpResponse.json(409, """{"error":"ألغِ ربط هاتف من إعدادات التلفاز أولًا"}""")
                CompanionPairings.Request.BUSY -> HttpResponse.json(409, """{"error":"هناك طلب ربط آخر على التلفاز"}""")
                CompanionPairings.Request.FAILED -> HttpResponse.json(500, """{"error":"تعذّر حفظ ربط الهاتف"}""")
            }
        }
        if (!pairings.allows(credential)) return denied
        if (request.path.startsWith("/api/") || request.path in adminPaths) onAdminRequest()
        return when (request.method to request.path) {
            "GET" to CompanionProtocol.STATUS -> HttpResponse.json(200, status())
            "POST" to CompanionProtocol.FORGET -> HttpResponse.json(
                if (pairings.revoke(CompanionProtocol.tokenHash(credential))) 200 else 500, "{}",
            )
            "POST" to CompanionProtocol.INVITE -> pairings.createAdminInvite(credential)?.let { secret ->
                HttpResponse.json(200, buildJsonObject {
                    put("secret", JsonPrimitive(secret))
                    put("minutes", JsonPrimitive(CompanionProtocol.ADMIN_INVITE_MILLIS / 60_000))
                }.toString())
            } ?: denied
            "GET" to CompanionProtocol.ADMINS -> admins(CompanionProtocol.tokenHash(credential))
            "POST" to CompanionProtocol.ADMINS_REMOVE -> {
                val id = body(request)?.field("id").orEmpty()
                when {
                    pairings.phones().none { it.hash == id } -> HttpResponse.json(404, """{"error":"لم يعد هذا الهاتف مرتبطًا"}""")
                    pairings.revoke(id) -> HttpResponse.json(200, "{}")
                    else -> HttpResponse.json(500, """{"error":"تعذّرت إزالة الهاتف"}""")
                }
            }
            "POST" to CompanionProtocol.CLOSE_DEBUGGING -> HttpResponse.json(200, buildJsonObject {
                put("closed", JsonPrimitive(actions.closeDebugging()))
            }.toString())
            "POST" to CompanionProtocol.SCREEN -> saveScreen(body(request))
            "POST" to CompanionProtocol.IDENTIFY -> {
                actions.identify()
                HttpResponse.json(200, "{}")
            }
            else -> dashboard.handleTrusted(request)
        }
    }

    private fun admins(own: String) = HttpResponse.json(200, buildJsonObject {
        put("phones", buildJsonArray {
            pairings.phones().forEach { phone ->
                add(buildJsonObject {
                    put("id", JsonPrimitive(phone.hash))
                    put("name", JsonPrimitive(phone.name))
                    put("via", JsonPrimitive(phone.via.name.lowercase()))
                    phone.addedBy?.let { put("by", JsonPrimitive(it)) }
                    phone.since?.let { put("since", JsonPrimitive(it)) }
                    put("you", JsonPrimitive(phone.hash == own))
                })
            }
        })
    }.toString())

    private fun saveScreen(body: JsonObject?): HttpResponse {
        val mosque = body?.field("mosque")?.takeIf { it.isNotEmpty() }
        val label = body?.field("label")?.trim()?.replace(Regex("""\s+"""), " ")?.takeIf { it.isNotEmpty() }
        if (body == null || (mosque == null && label == null) ||
            mosque?.let { !CompanionProtocol.validSecret(it) } == true ||
            label?.let { it.length > MAX_LABEL || it.any(Char::isISOControl) } == true
        ) return HttpResponse.json(400, """{"error":"اسم التلفاز ${MAX_LABEL} حرفًا على الأكثر"}""")
        actions.saveScreen(mosque, label)
        return HttpResponse.json(200, "{}")
    }

    private fun body(request: HttpRequest): JsonObject? =
        runCatching { Json.parseToJsonElement(request.text) as? JsonObject }.getOrNull()

    private val adminPaths = setOf(
        CompanionProtocol.INVITE, CompanionProtocol.ADMINS, CompanionProtocol.ADMINS_REMOVE,
        CompanionProtocol.CLOSE_DEBUGGING, CompanionProtocol.SCREEN, CompanionProtocol.IDENTIFY,
    )

    private fun JsonObject.field(name: String): String = (this[name] as? JsonPrimitive)?.takeIf { it.isString }?.content.orEmpty()
    private fun bearer(headers: Map<String, String>): String = headers["authorization"]?.removePrefix("Bearer ").orEmpty()
    private val denied = HttpResponse.json(403, """{"error":"ربط الهاتف غير صالح. اربطه من إعدادات التلفاز."}""")

    private companion object {
        const val BANNED = "منع مسؤولُ المسجد هذا الهاتف من التحكم في التلفاز."
        const val MAX_LABEL = 40
    }
}
