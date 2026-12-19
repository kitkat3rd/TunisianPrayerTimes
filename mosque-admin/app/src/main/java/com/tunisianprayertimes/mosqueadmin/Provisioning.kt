package com.tunisianprayertimes.mosqueadmin

import android.annotation.SuppressLint
import android.os.Build
import android.util.Log
import com.tunisianprayertimes.tv.remote.CompanionProtocol
import io.github.muntashirakon.adb.AbsAdbConnectionManager
import io.github.muntashirakon.adb.AdbStream
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.net.ConnectException
import java.net.InetSocketAddress
import java.net.Socket
import java.math.BigInteger
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.interfaces.RSAPublicKey
import java.security.cert.X509Certificate
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.security.auth.x500.X500Principal
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder

internal enum class TelevisionApp(val id: String, val github: Boolean) {
    PLAY("com.tunisianprayertimes.tv", false),
    GITHUB("com.tunisianprayertimes.tv.github", true),
    PLAY_DEBUG("com.tunisianprayertimes.tv.dev", false),
    GITHUB_DEBUG("com.tunisianprayertimes.tv.github.dev", true);

    companion object {
        fun forPackage(value: String): TelevisionApp? = entries.firstOrNull {
            it.id == value && (BuildConfig.DEBUG || !it.name.endsWith("_DEBUG"))
        }
    }
}

internal data class Television(
    val model: String,
    val sdk: Int,
    val fire: Boolean,
    val installed: TelevisionApp?,
    val serial: String,
    val versionCode: Long?,
    val hasPlayStore: Boolean,
) {
    val allowsPlay: Boolean get() = hasPlayStore && (installed == null || installed == TelevisionApp.PLAY)
}

internal class SetupFailure(val visible: String, cause: Throwable? = null) : IOException(visible, cause)

/** One local, OS-authorized setup session. The private key is regenerated for each new session. */
internal class AdbSetup : Closeable {
    private val keys = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
    private val clientCertificate: X509Certificate = X500Principal("CN=Mosque Screen").let { name ->
        val now = System.currentTimeMillis()
        val unsigned = JcaX509v3CertificateBuilder(name, BigInteger.valueOf(now), Date(now - 60_000),
            Date(now + 86_400_000), name, keys.public)
        JcaX509CertificateConverter().getCertificate(unsigned.build(JcaContentSignerBuilder("SHA256withRSA").build(keys.private)))
    }
    private val connection = object : AbsAdbConnectionManager() {
        override fun getPrivateKey() = keys.private
        override fun getCertificate() = clientCertificate
        override fun getDeviceName() = "Mosque Screen"
    }.apply {
        setApi(Build.VERSION.SDK_INT)
        setTimeout(60, TimeUnit.SECONDS)
    }
    private var endpoint: Endpoint? = null
    private var pairedWireless = false

    val fingerprint: String get() = adbFingerprint(keys.public as RSAPublicKey)
    val connected: Boolean get() = endpoint != null && connection.adbConnection?.isConnectionEstablished == true

    fun pair(endpoint: Endpoint, code: String) {
        require(code.matches(Regex("[0-9]{6}")))
        connection.pair(endpoint.host, endpoint.port, code)
        pairedWireless = true
    }

    fun connect(endpoint: Endpoint): Television {
        if (!connection.connect(endpoint.host, endpoint.port)) {
            throw SetupFailure("تعذّر الاتصال. تأكّد من العنوان ووافق على الهاتف في التلفاز.")
        }
        this.endpoint = endpoint
        val model = shell("getprop ro.product.model").take(80)
        val sdk = shell("getprop ro.build.version.sdk").toIntOrNull() ?: 0
        val features = shell("pm list features").lines().toSet()
        val fire = model.startsWith("AFT") || "feature:amazon.hardware.fire_tv" in features
        val isTv = fire || "feature:android.software.leanback" in features || "feature:android.hardware.type.television" in features ||
            "tv" in shell("getprop ro.build.characteristics").split(',')
        val testEmulator = BuildConfig.DEBUG && shell("getprop ro.kernel.qemu") == "1"
        val installed = installedApps()
        if ((!isTv && !testEmulator && installed.isEmpty()) || sdk < 26) {
            throw SetupFailure("هذا الجهاز غير مدعوم. اختر تلفازًا متوافقًا.")
        }
        if (installed.size > 1) {
            throw SetupFailure("على التلفاز نسختان من تطبيق الأوقات. أبقِ النسخة التي تحتوي على إعدادات المسجد ثم أعد الاتصال.")
        }
        if (fire && installed.any { !it.github }) {
            throw SetupFailure("هذا التلفاز يحتاج النسخة التي تُثبّت من ملف. احفظ إعدادات التلفاز قبل تبديل النسخة.")
        }
        val serial = shell("getprop ro.serialno").take(80)
        val app = installed.singleOrNull()
        val hasPlayStore = !fire && (app == null || app == TelevisionApp.PLAY) && playIntent() != null
        return Television(model.ifBlank { "Android TV" }, sdk, fire, app, serial, app?.let(::versionCode), hasPlayStore)
    }

    private fun ensureConnection(tv: Television, progress: (String) -> Unit) {
        // Android can close a cached app's sockets while its document picker is in front.
        if (connection.adbConnection?.isConnectionEstablished == true) return
        progress(RECONNECTING)
        val address = checkNotNull(endpoint)
        connection.disconnect()
        val found = connect(address)
        if (found.serial != tv.serial || found.model != tv.model || found.sdk != tv.sdk || found.fire != tv.fire) {
            throw SetupFailure("تغيّر التلفاز. أعد الاتصال بالتلفاز المقصود.")
        }
    }

    fun currentInstallation(tv: Television, progress: (String) -> Unit): Television {
        ensureConnection(tv, progress)
        val installed = installedApps()
        if (installed.size > 1) throw SetupFailure("على التلفاز نسختان من تطبيق الأوقات. أبقِ النسخة التي تحتوي على إعدادات المسجد.")
        val app = installed.singleOrNull()
        return tv.copy(installed = app, versionCode = app?.let(::versionCode))
    }

    fun openPlay(tv: Television, progress: (String) -> Unit) {
        val current = currentInstallation(tv, progress)
        if (!current.allowsPlay) throw SetupFailure("يتعذّر فتح Google Play لهذا الإصدار على التلفاز.")
        verified("تعذّر فتح Google Play على التلفاز.") {
            val intent = checkNotNull(playIntent())
            val result = shell("am start -W $intent")
            check(result.lineSequence().any { it.trim() == "Status: ok" } && result.contains(CompanionProtocol.PLAY_PACKAGE))
        }
    }

    private fun playIntent(): String? = listOf(CompanionProtocol.PLAY_LISTING, CompanionProtocol.PLAY_MARKET_LINK)
        .map { "-a android.intent.action.VIEW -d '$it' -p ${CompanionProtocol.PLAY_PACKAGE}" }
        .firstOrNull { intent ->
            runCatching {
                shell("cmd package resolve-activity --brief $intent").lineSequence().any { it.startsWith("${CompanionProtocol.PLAY_PACKAGE}/") }
            }.getOrDefault(false)
        }

    fun installApk(tv: Television, apk: VerifiedTvApk, progress: (String) -> Unit): Television {
        val current = currentInstallation(tv, progress)
        if (current.installed != tv.installed || current.versionCode != tv.versionCode) throw SetupFailure(APP_CHANGED)
        if (current.installed != null && current.installed != apk.app) {
            throw SetupFailure("اختر ملف تحديث للنسخة المثبّتة على التلفاز.")
        }
        if (apk.minSdk > tv.sdk) throw SetupFailure("يتطلّب هذا التطبيق إصدار أندرويد أحدث على التلفاز.")
        // The same or an older version is allowed: the way back from a faulty update (owner, 19 Dec).
        val older = current.versionCode?.let { it > apk.versionCode } == true
        progress(if (current.installed == null) "جارٍ تثبيت تطبيق التلفاز…" else "جارٍ تحديث تطبيق التلفاز…")
        install(apk.file, replacing = current.installed != null, older = older)
        val installed = currentInstallation(tv, progress)
        if (installed.installed != apk.app || installed.versionCode != apk.versionCode) {
            throw SetupFailure("تعذّر التحقّق من إصدار تطبيق التلفاز.")
        }
        return installed
    }

    fun provision(tv: Television, update: (String) -> Unit): String? {
        val target = tv.installed ?: throw SetupFailure("ثبّت التطبيق على التلفاز أولًا.")
        if (currentInstallation(tv, update) != tv) throw SetupFailure(APP_CHANGED)
        val pkg = target.id
        update("جارٍ ضبط التشغيل التلقائي…")
        val overlayRequired = tv.sdk >= 29 || tv.fire
        if (overlayRequired) {
            setAppOp(pkg, "SYSTEM_ALERT_WINDOW", "تعذّر السماح بعودة التطبيق تلقائيًا.")
        }
        if (target.github) {
            verified("تعذّر تفعيل البدء السريع لهذا الجهاز.") {
                shell("pm grant $pkg android.permission.WRITE_SECURE_SETTINGS")
                val dump = shell("dumpsys package $pkg")
                check(Regex("android\\.permission\\.WRITE_SECURE_SETTINGS: granted=true\\b").containsMatchIn(dump))
                val service = "$pkg/com.tunisianprayertimes.tv.kiosk.KioskAccessibilityService"
                val old = secureSetting("enabled_accessibility_services").takeUnless { it == "null" }.orEmpty()
                val services = old.split(':').filter { it.isNotBlank() }
                check(services.all { COMPONENT.matches(it) })
                // Keep services the owner had enabled before setup.
                val short = "$pkg/.kiosk.KioskAccessibilityService"
                if (service !in services && short !in services) {
                    shell("settings put secure enabled_accessibility_services '${(services + service).joinToString(":")}'")
                }
                shell("settings put secure accessibility_enabled 1")
                check(secureSetting("accessibility_enabled") == "1")
                check(secureSetting("enabled_accessibility_services").split(':').any { it == service || it == short })
            }
        }
        update("جارٍ ضبط سكون الجهاز…")
        val keepAwake = (shell("settings get global stay_on_while_plugged_in").toIntOrNull() ?: 0) or 7
        setSetting("global", "stay_on_while_plugged_in", keepAwake, "تعذّر منع سكون الجهاز وهو موصول بالكهرباء.")
        if (tv.fire) {
            setSetting("secure", "sleep_timeout", 0, "تعذّر إيقاف السكون التلقائي.")
            setSetting("system", "screen_off_timeout", 2_147_460_000, "تعذّر ضبط مهلة إيقاف العرض.")
        } else if (tv.sdk >= 30) {
            setSetting("secure", "attentive_timeout", -1, "تعذّر إيقاف مؤقّت توفير الطاقة.")
        }
        val updateWarning = if (target.github) {
            update("جارٍ تفعيل تحديثات التطبيق…")
            try {
                setAppOp(pkg, "REQUEST_INSTALL_PACKAGES", "ثبّت تحديثات تطبيق الأوقات يدويًا على هذا التلفاز.")
                null
            } catch (e: SetupFailure) {
                e.visible
            }
        } else null
        update("جارٍ فتح تطبيق التلفاز…")
        launch(target)
        return updateWarning
    }

    fun launch(target: TelevisionApp) {
        verified("تعذّر فتح تطبيق الأوقات بعد التجهيز.") {
            val result = shell("am start -n ${target.id}/com.tunisianprayertimes.tv.MainActivity")
            check(!result.contains("Error", ignoreCase = true))
        }
    }

    /** Links this phone as an admin. The person at the TV already allowed this connection, so the TV asks nothing more. */
    fun linkPhone(target: TelevisionApp, hash: String, phone: String, device: String): LinkResult {
        require(CompanionProtocol.validSecret(hash) && CompanionProtocol.validSecret(device))
        val name = phone.filter { it.isLetterOrDigit() || it in " ._-" }.take(45)
        val reply = installerCall(target, "link", " --arg $hash --extra 'phone:s:$name' --extra 'device:s:$device'")
        return when {
            reply.contains("result=linked") -> LinkResult.LINKED
            reply.contains("result=banned") -> LinkResult.BANNED
            else -> LinkResult.FAILED
        }
    }

    /** The TV app's listener for approved phones, once its display has started it. */
    fun companionEndpoint(target: TelevisionApp): Pair<Endpoint, String>? {
        val match = READY_ENDPOINT.find(installerCall(target, "endpoint")) ?: return null
        val port = match.groupValues[1].toIntOrNull()?.takeIf { it in 1024..65535 } ?: return null
        val pin = match.groupValues[2].takeIf(CompanionProtocol::validSecret) ?: return null
        return Endpoint(checkNotNull(endpoint).host, port) to pin
    }

    private fun installerCall(target: TelevisionApp, method: String, arguments: String = ""): String =
        shell("content call --uri content://${target.id}.installer-pairing --method $method$arguments")

    fun requestDebuggingShutdown() {
        val setting = if (pairedWireless) "adb_wifi_enabled" else "adb_enabled"
        shell("settings put global $setting 0")
    }

    fun debuggingPortClosed(): Boolean {
        val address = checkNotNull(endpoint)
        return try {
            Socket().use { it.connect(InetSocketAddress(address.host, address.port), 400) }
            false
        } catch (_: ConnectException) {
            true
        } catch (_: IOException) {
            false
        }
    }

    private fun setAppOp(pkg: String, operation: String, message: String) = verified(message) {
        shell("appops set $pkg $operation allow")
        check(Regex("(?m)^$operation: allow(?:[;\\s]|$)").containsMatchIn(shell("appops get $pkg $operation")))
    }

    private fun setSetting(scope: String, key: String, value: Int, message: String) = verified(message) {
        shell("settings put $scope $key $value")
        check(shell("settings get $scope $key") == value.toString())
    }

    private fun installedApps(): List<TelevisionApp> =
        shell("pm list packages com.tunisianprayertimes.tv").lineSequence()
            .mapNotNull { TelevisionApp.forPackage(it.removePrefix("package:").trim()) }.distinct().toList()

    private fun versionCode(app: TelevisionApp): Long = verified("تعذّر قراءة الإصدار المثبّت على التلفاز.") {
        val dump = shell("dumpsys package ${app.id}")
        checkNotNull(VERSION_CODE.find(dump)?.groupValues?.get(1)?.toLongOrNull()?.takeIf { it > 0 })
    }

    private fun secureSetting(name: String) = shell("settings get secure $name")

    private fun install(file: File, replacing: Boolean, older: Boolean = false) = verified(
        if (older) "لم يقبل التلفاز الإصدار الأقدم فوق الإصدار المثبّت." else "تعذّر تثبيت التطبيق على التلفاز. تحقّق من المساحة ومن إعدادات الجهاز.",
    ) {
        val options = when {
            older -> "-r -d -S"
            replacing -> "-r -S"
            else -> "-S"
        }
        connection.openStream("exec:${withExitStatus("pm install $options ${file.length()}")}").use { stream ->
            file.inputStream().use { fileInput ->
                val sink = stream.openOutputStream()
                fileInput.copyTo(sink, 32 * 1024)
                sink.flush() // pm reads exactly -S bytes and replies before closing the stream.
            }
            val result = checkExit(stream.readReply(8 * 1024), "install")
            check(result.lineSequence().any { it.trim() == "Success" })
        }
    }

    private fun shell(command: String): String {
        // The shell service combines stdout and stderr. The sentinel also catches failed commands
        // on older daemons without the shell v2 exit-status packet.
        val checked = withExitStatus(command)
        val output = connection.openStream("shell:$checked").use { it.readReply(128 * 1024) }
        return checkExit(output, command.substringBefore(' '))
    }

    private fun withExitStatus(command: String) = "$command; printf '\\n__mosque_exit=%s\\n' \"\$?\""

    private fun checkExit(output: String, operation: String): String {
        if (EXIT_STATUS.find(output)?.groupValues?.get(1) != "0") throw IOException("ADB $operation failed")
        return output.substringBeforeLast("\n__mosque_exit=").trim()
    }

    private fun AdbStream.readReply(limit: Int): String {
        val buffer = ByteArray(32 * 1024)
        val reply = ByteArrayOutputStream()
        while (true) {
            val count = try {
                read(buffer, 0, buffer.size)
            } catch (e: IOException) {
                // LibADB can report the peer's final CLSE as an exception instead of EOF.
                if (!isClosed || e.message != "Stream closed.") throw e
                break
            }
            if (count < 0) break
            if (reply.size() + count > limit) throw IOException("ADB reply too large")
            reply.write(buffer, 0, count)
            val output = reply.toString(Charsets.UTF_8.name())
            // End at the sentinel. Some daemons send CLSE while the library still has buffered output.
            if (EXIT_STATUS.containsMatchIn(output)) return output
        }
        return reply.toByteArray().decodeToString()
    }

    private inline fun <T> verified(message: String, operation: () -> T): T = try {
        operation()
    } catch (e: Exception) {
        if (e is InterruptedException || Thread.currentThread().isInterrupted) throw e
        throw SetupFailure(message, e)
    }

    override fun close() {
        runCatching { connection.disconnect() }.onFailure { Log.w("MosqueSetup", "close", it) }
    }

    companion object {
        const val RECONNECTING = "جارٍ إعادة الاتصال بالتلفاز…"
        private const val APP_CHANGED = "تغيّر التطبيق المثبّت. أعد الاتصال بالتلفاز."
        private val VERSION_CODE = Regex("\\bversionCode=(\\d+)\\b")
        private val COMPONENT = Regex("[A-Za-z0-9_.]+/[A-Za-z0-9_.$]+")
        private val READY_ENDPOINT = Regex("\\bendpoint=(\\d{1,5}):([A-Za-z0-9_-]{43})(?=[},])")
        private val EXIT_STATUS = Regex("\\n__mosque_exit=(\\d+)\\r?\\n")
    }
}

/** ADB's approval dialog uses the MD5 of its binary RSA public-key format as a visual fingerprint. */
@SuppressLint("WeakCrypto")
private fun adbFingerprint(key: RSAPublicKey): String {
    val modulus = key.modulus
    val words = 64
    val wordBase = BigInteger.ONE.shiftLeft(32)
    val inverse = modulus.mod(wordBase).modInverse(wordBase).negate().toInt()
    fun littleEndian(value: BigInteger) = value.toByteArray().reversedArray().copyOf(256)
    val encoded = ByteBuffer.allocate(524).order(ByteOrder.LITTLE_ENDIAN).putInt(words).putInt(inverse)
        .put(littleEndian(modulus)).put(littleEndian(BigInteger.ONE.shiftLeft(4096).mod(modulus)))
        .putInt(key.publicExponent.toInt()).array()
    return MessageDigest.getInstance("MD5").digest(encoded).joinToString(":") { "%02X".format(Locale.ROOT, it.toInt() and 255) }
}

/** What the TV answered when the setup connection linked this phone. */
internal enum class LinkResult { LINKED, BANNED, FAILED }
