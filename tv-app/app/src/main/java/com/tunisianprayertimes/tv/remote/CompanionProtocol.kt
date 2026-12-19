package com.tunisianprayertimes.tv.remote

import java.net.URI
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.Locale

/** Transport shared by the TV and the standalone mosque administrator app. */
object CompanionProtocol {
    const val SERVICE_TYPE = "_mosque-screen._tcp."
    const val PORT = 8764
    const val PAIR = "/companion/pair"
    const val STATUS = "/companion/status"
    const val FORGET = "/companion/forget"
    const val UPDATE_APK = "/companion/update-apk"
    /** An approved phone asks for a one-time invitation that it shows to another admin as a QR code. */
    const val INVITE = "/companion/invite"
    const val ADMINS = "/companion/admins"
    const val ADMINS_REMOVE = "/companion/admins/remove"
    /** The installing phone closes developer options through the app at the end of the setup. */
    const val CLOSE_DEBUGGING = "/companion/close-debugging"
    /** The mosque this TV belongs to (one id shared by its TVs) and the TV's own label, set by an admin's phone. */
    const val SCREEN = "/companion/screen"
    /** The TV shows its label for a few seconds: the admin who opens its page sees which screen it is. */
    const val IDENTIFY = "/companion/identify"
    const val ADMIN_INVITE_MILLIS = 10 * 60_000L
    const val MAX_APK_BYTES = 150 * 1024 * 1024
    const val APK_TYPE = "application/vnd.android.package-archive"
    const val PLAY_PACKAGE = "com.android.vending"
    const val PLAY_LISTING = "https://play.google.com/store/apps/details?id=com.tunisianprayertimes.tv"
    const val PLAY_MARKET_LINK = "market://details?id=com.tunisianprayertimes.tv"
    private val random = SecureRandom()
    private val encoder = Base64.getUrlEncoder().withoutPadding()
    private val decoder = Base64.getUrlDecoder()
    private val secretPattern = Regex("[A-Za-z0-9_-]{43}")

    fun hash(bytes: ByteArray): String = encoder.encodeToString(MessageDigest.getInstance("SHA-256").digest(bytes))
    fun newSecret(): String = encoder.encodeToString(ByteArray(32).also(random::nextBytes))
    fun validSecret(value: String): Boolean =
        secretPattern.matches(value) && encoder.encodeToString(decoder.decode(value)) == value

    fun tokenHash(key: String) = hash(decoder.decode(key))

    /**
     * The phone's identifier for the TV's ban list, from Android's per-app device id (Settings.Secure.ANDROID_ID).
     * It stays the same when the app is reinstalled and changes on a factory reset. Only a hash leaves the phone.
     */
    fun deviceId(androidId: String): String = hash("mosque-tv-device:$androidId".toByteArray())
    fun serviceName(pin: String): String = "mosque-" + pin.take(16).lowercase(Locale.ROOT).replace('_', '-')
    fun confirmationCode(hash: String): String {
        val bytes = decoder.decode(hash)
        val prefix = ((bytes[0].toInt() and 255) shl 16) or ((bytes[1].toInt() and 255) shl 8) or (bytes[2].toInt() and 255)
        return (prefix % 1_000_000).toString().padStart(6, '0')
    }

    // The setup QR describes one LAN endpoint. Never resolve a supplied hostname or scan a subnet.
    fun isPrivateIpv4(host: String): Boolean {
        val octets = host.split('.').map { part ->
            part.toIntOrNull()?.takeIf { it in 0..255 && it.toString() == part } ?: return false
        }
        if (octets.size != 4) return false
        val (a, b) = octets
        return a == 10 || (a == 172 && b in 16..31) || (a == 192 && b == 168)
    }

    data class Invitation(val host: String, val port: Int, val pin: String, val secret: String) {
        fun encode(): String = "mosque-screen://$host:$port/v1/$pin/$secret"

        companion object {
            fun parse(text: String): Invitation? = runCatching {
                require(text.length <= 180)
                val uri = URI(text)
                val host = uri.host ?: error("address")
                require(uri.scheme == "mosque-screen" && isPrivateIpv4(host) && uri.port in 1024..65535)
                require(uri.rawAuthority == "$host:${uri.port}" && uri.rawQuery == null && uri.rawFragment == null)
                val parts = uri.rawPath.split('/')
                require(parts.size == 4 && parts[0].isEmpty() && parts[1] == "v1")
                val (_, _, pin, secret) = parts
                require(validSecret(pin) && validSecret(secret))
                Invitation(host, uri.port, pin, secret)
            }.getOrNull()
        }
    }
}
