package com.tunisianprayertimes.tv.remote

import android.content.Context
import android.content.SharedPreferences
import java.security.MessageDigest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull

/**
 * Persistent administrator approvals. Only credential hashes are saved.
 *
 * A phone becomes an admin in one of three ways:
 * - the installer phone, linked over the authorized setup connection (adb) by [link];
 * - a phone that scans the TV screen's short-lived code, approved with the remote ([begin], [approve]);
 * - a phone that scans the one-time code another admin shows on their phone ([createAdminInvite]). The TV accepts
 *   it at once: an admin it already trusts made the invitation.
 *
 * An admin at the TV can ban a phone ([ban]). A phone makes a new key each time it links, so the ban is kept on
 * the phone's own identifier ([CompanionProtocol.deviceId]), which stays the same when the app is reinstalled.
 * Bans live in the same store under [BAN_PREFIX]; a phone's key hash never holds a colon.
 */
internal class CompanionPairings(
    private val preferences: SharedPreferences,
    private val wallClock: () -> Long = System::currentTimeMillis,
    private val elapsed: () -> Long,
) {
    data class Pending(val hash: String, val name: String, val device: String? = null) {
        val code: String get() = CompanionProtocol.confirmationCode(hash)
    }

    /** How a phone was linked: by the installer's setup connection, on the TV with the remote, or by another admin. */
    enum class Via { INSTALL, TV, ADMIN }

    data class Phone(
        val hash: String, val name: String, val via: Via = Via.TV, val addedBy: String? = null, val since: Long? = null,
        val device: String? = null,
    )

    /** A banned phone: [id] is its device identifier, or its key hash when it sent none. */
    data class Banned(val id: String, val name: String, val since: Long?)

    enum class Request { APPROVED, WAITING, FORBIDDEN, BANNED, BUSY, FULL, FAILED }
    enum class Link { LINKED, BANNED, FAILED }

    private var invite: String? = null
    private var expiresAt = 0L
    private var allowFirstPhone = false
    private var pending: Pending? = null
    private var adminInvite: String? = null
    private var adminInviteExpiresAt = 0L
    private var adminInviter = ""

    /** The TV screen's code. Another admin's invitation is separate and stays valid meanwhile. */
    @Synchronized fun begin(allowFirstPhone: Boolean = false): String = CompanionProtocol.newSecret().also {
        invite = it
        expiresAt = elapsed() + INVITATION_MILLIS
        this.allowFirstPhone = allowFirstPhone && phones().isEmpty()
        pending = null
    }

    @Synchronized fun cancel() {
        invite = null
        allowFirstPhone = false
        pending = null
    }

    @Synchronized fun invitation(): String? = invite?.takeIf { elapsed() < expiresAt }
    @Synchronized fun pending(): Pending? = pending?.takeIf { invitation() != null }

    @Synchronized fun request(secret: String, credential: String, name: String, device: String = ""): Request {
        if (!CompanionProtocol.validSecret(credential)) return Request.FORBIDDEN
        val fromAdmin = adminInvites(secret)
        if (!fromAdmin && !screenInvites(secret)) return Request.FORBIDDEN
        val hash = CompanionProtocol.tokenHash(credential)
        val id = device.takeIf(CompanionProtocol::validSecret)
        if (isBanned(hash, id)) return Request.BANNED
        val linked = phones()
        val phone = Pending(hash, phoneName(name), id)
        if (fromAdmin) {
            // One scan per invitation, so a photo of the code cannot link a second phone.
            if (linked.none { it.hash == hash } && linked.size >= MAX_PHONES) return Request.FULL
            if (linked.none { it.hash == hash } && !save(phone, Via.ADMIN, adminInviter)) return Request.FAILED
            adminInvite = null
            return Request.APPROVED
        }
        if (linked.size >= MAX_PHONES) return Request.FULL
        if (pending?.hash?.let { it != hash } == true) return Request.BUSY
        if (allowFirstPhone && linked.isEmpty()) {
            return if (remember(phone)) Request.APPROVED else Request.FAILED
        }
        pending = phone
        return Request.WAITING
    }

    @Synchronized fun invites(secret: String): Boolean = screenInvites(secret) || adminInvites(secret)

    private fun screenInvites(secret: String) = invitation()?.let { same(it, secret) } == true

    private fun adminInvites(secret: String) =
        adminInvite?.takeIf { elapsed() < adminInviteExpiresAt }?.let { same(it, secret) } == true

    private fun same(a: String, b: String) = MessageDigest.isEqual(a.toByteArray(), b.toByteArray())

    @Synchronized fun approve(hash: String): Boolean {
        val phone = pending()?.takeIf { it.hash == hash } ?: return false
        return phones().size < MAX_PHONES && remember(phone)
    }

    @Synchronized fun reject(hash: String) {
        if (pending?.hash == hash) {
            pending = null
            if (invitation() != null) {
                invite = CompanionProtocol.newSecret()
                expiresAt = elapsed() + INVITATION_MILLIS
            }
        }
    }

    /** The installer phone, over the setup connection that already controls the whole TV. */
    @Synchronized fun link(hash: String, name: String, device: String = ""): Link {
        if (!CompanionProtocol.validSecret(hash)) return Link.FAILED
        val id = device.takeIf(CompanionProtocol::validSecret)
        if (isBanned(hash, id)) return Link.BANNED
        val linked = phones()
        if (linked.any { it.hash == hash }) return Link.LINKED
        val saved = linked.size < MAX_PHONES && save(Pending(hash, phoneName(name), id), Via.INSTALL, null)
        return if (saved) Link.LINKED else Link.FAILED
    }

    /** A one-time invitation, valid [CompanionProtocol.ADMIN_INVITE_MILLIS], made by an approved phone. */
    @Synchronized fun createAdminInvite(credential: String): String? {
        val inviter = phone(credential) ?: return null
        return CompanionProtocol.newSecret().also {
            adminInvite = it
            adminInviteExpiresAt = elapsed() + CompanionProtocol.ADMIN_INVITE_MILLIS
            adminInviter = inviter.name
        }
    }

    private fun remember(phone: Pending): Boolean {
        if (!save(phone, Via.TV, null)) return false
        cancel()
        return true
    }

    private fun save(phone: Pending, via: Via, addedBy: String?): Boolean {
        val record = buildJsonObject {
            put("name", JsonPrimitive(phone.name))
            put("via", JsonPrimitive(via.name))
            if (addedBy != null) put("by", JsonPrimitive(addedBy))
            put("since", JsonPrimitive(wallClock()))
            if (phone.device != null) put("device", JsonPrimitive(phone.device))
        }
        val editor = preferences.edit()
        // A phone that links again makes a new key: its older entry goes, so the list shows each phone once.
        if (phone.device != null) phones().filter { it.device == phone.device && it.hash != phone.hash }.forEach { editor.remove(it.hash) }
        return editor.putString(phone.hash, record.toString()).commit()
    }

    @Synchronized fun allows(credential: String): Boolean =
        CompanionProtocol.validSecret(credential) && preferences.contains(CompanionProtocol.tokenHash(credential))

    /**
     * Unlinks the phone and refuses it from now on, whatever key it links with next. Every entry of the same phone
     * goes with it. False when the phone is no longer linked or the store could not be written.
     */
    @Synchronized fun ban(hash: String): Boolean {
        val phone = phones().firstOrNull { it.hash == hash } ?: return false
        val record = buildJsonObject {
            put("name", JsonPrimitive(phone.name))
            put("since", JsonPrimitive(wallClock()))
        }
        val editor = preferences.edit().putString(BAN_PREFIX + (phone.device ?: phone.hash), record.toString())
        phones().filter { it.hash == hash || (phone.device != null && it.device == phone.device) }.forEach { editor.remove(it.hash) }
        return editor.commit()
    }

    @Synchronized fun banned(): List<Banned> = preferences.all.mapNotNull { (key, value) ->
        if (!key.startsWith(BAN_PREFIX)) return@mapNotNull null
        val record = runCatching { Json.parseToJsonElement(value as String) as? JsonObject }.getOrNull()
        Banned(
            id = key.removePrefix(BAN_PREFIX),
            name = (record?.get("name") as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull ?: "هاتف",
            since = (record?.get("since") as? JsonPrimitive)?.longOrNull,
        )
    }.sortedBy { it.name }

    /** Lets the phone link again; it still needs a new code or invitation like any other phone. */
    @Synchronized fun unban(id: String): Boolean = preferences.edit().remove(BAN_PREFIX + id).commit()

    private fun isBanned(hash: String, device: String?): Boolean =
        preferences.contains(BAN_PREFIX + hash) || (device != null && preferences.contains(BAN_PREFIX + device))

    @Synchronized fun phone(credential: String): Phone? =
        if (!CompanionProtocol.validSecret(credential)) null
        else CompanionProtocol.tokenHash(credential).let { hash -> phones().firstOrNull { it.hash == hash } }

    @Synchronized fun phones(): List<Phone> = preferences.all.mapNotNull { (hash, value) ->
        if (hash.startsWith(BAN_PREFIX)) null else (value as? String)?.let { parse(hash, it) }
    }.sortedBy { it.name }

    @Synchronized fun revoke(hash: String): Boolean = preferences.edit().remove(hash).commit()
    @Synchronized fun revokeAll(): Boolean = preferences.edit().clear().commit().also {
        cancel()
        adminInvite = null
    }

    private fun parse(hash: String, value: String): Phone {
        val record = runCatching { Json.parseToJsonElement(value) as? JsonObject }.getOrNull()
            ?: return Phone(hash, value)
        fun text(key: String) = (record[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
        return Phone(
            hash = hash,
            name = text("name") ?: "هاتف",
            via = text("via")?.let { name -> Via.entries.firstOrNull { it.name == name } } ?: Via.TV,
            addedBy = text("by"),
            since = (record["since"] as? JsonPrimitive)?.longOrNull,
            device = text("device")?.takeIf(CompanionProtocol::validSecret),
        )
    }

    companion object {
        const val INVITATION_MILLIS = 3 * 60_000L
        private const val BAN_PREFIX = "ban:"
        private const val MAX_PHONES = 12
        private const val PREFERENCES = "mosque-admin-phones"

        fun open(context: Context, elapsed: () -> Long) =
            CompanionPairings(context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE), elapsed = elapsed)

        fun phoneName(name: String): String = name.filterNot { it.isISOControl() || Character.getType(it) == Character.FORMAT.toInt() }
            .trim().take(45).ifBlank { "هاتف" }
    }
}
