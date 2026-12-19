package com.tunisianprayertimes.tv.remote

import android.content.SharedPreferences
import java.security.MessageDigest

/** Persistent administrator approvals and one short-lived invitation. Only credential hashes are saved. */
internal class CompanionPairings(
    private val preferences: SharedPreferences,
    private val elapsed: () -> Long,
) {
    data class Pending(val hash: String, val name: String) {
        val code: String get() = CompanionProtocol.confirmationCode(hash)
    }

    data class Phone(val hash: String, val name: String)
    enum class Request { WAITING, FORBIDDEN, BUSY, FULL }

    private var invite: String? = null
    private var expiresAt = 0L
    private var pending: Pending? = null

    @Synchronized fun begin(): String = CompanionProtocol.newSecret().also {
        invite = it
        expiresAt = elapsed() + INVITATION_MILLIS
        pending = null
    }

    @Synchronized fun cancel() {
        invite = null
        pending = null
    }

    @Synchronized fun invitation(): String? = invite?.takeIf { elapsed() < expiresAt }
    @Synchronized fun pending(): Pending? = pending?.takeIf { invitation() != null }

    @Synchronized fun request(secret: String, credential: String, name: String): Request {
        if (!invites(secret) || !CompanionProtocol.validSecret(credential)) return Request.FORBIDDEN
        if (phones().size >= MAX_PHONES) return Request.FULL
        val hash = CompanionProtocol.tokenHash(credential)
        if (pending?.hash?.let { it != hash } == true) return Request.BUSY
        val displayName = name.filterNot { it.isISOControl() || Character.getType(it) == Character.FORMAT.toInt() }
            .trim().take(45).ifBlank { "هاتف" }
        pending = Pending(hash, displayName)
        return Request.WAITING
    }

    @Synchronized fun invites(secret: String): Boolean =
        invitation()?.let { MessageDigest.isEqual(it.toByteArray(), secret.toByteArray()) } == true

    @Synchronized fun approve(hash: String): Boolean {
        val phone = pending()?.takeIf { it.hash == hash } ?: return false
        if (phones().size >= MAX_PHONES || !preferences.edit().putString(phone.hash, phone.name).commit()) return false
        cancel()
        return true
    }

    @Synchronized fun allows(credential: String): Boolean =
        CompanionProtocol.validSecret(credential) && preferences.contains(CompanionProtocol.tokenHash(credential))

    @Synchronized fun phones(): List<Phone> = preferences.all.mapNotNull { (hash, name) ->
        (name as? String)?.let { Phone(hash, it) }
    }.sortedBy { it.name }

    @Synchronized fun revoke(hash: String): Boolean = preferences.edit().remove(hash).commit()
    @Synchronized fun revokeAll(): Boolean = preferences.edit().clear().commit().also { cancel() }

    companion object {
        const val INVITATION_MILLIS = 3 * 60_000L
        private const val MAX_PHONES = 12
    }
}
