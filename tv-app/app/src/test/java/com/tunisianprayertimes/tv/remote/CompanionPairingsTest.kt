package com.tunisianprayertimes.tv.remote

import com.tunisianprayertimes.tv.data.InMemoryPreferences
import org.junit.Assert.*
import org.junit.Test

class CompanionPairingsTest {
    @Test fun approvalsPersistAndRevocationTakesEffectImmediately() {
        val disk = InMemoryPreferences()
        val first = CompanionPairings(disk) { 0 }
        val second = CompanionPairings(disk) { 0 }
        val key = CompanionProtocol.newSecret()
        val invite = first.begin()
        assertEquals(CompanionPairings.Request.WAITING, first.request(invite, key, "Phone"))
        assertFalse(second.allows(key))
        val pending = checkNotNull(first.pending())
        assertTrue(first.approve(pending.hash))
        assertTrue(second.allows(key))
        assertFalse(disk.contains(key))
        assertFalse(first.invites(invite))
        assertTrue(second.revoke(pending.hash))
        assertFalse(first.allows(key))
    }

    @Test fun anExpiredOrReplacedRequestCannotBeApproved() {
        var now = 0L
        val invites = CompanionPairings(InMemoryPreferences()) { now }
        val first = invites.begin()
        val key = CompanionProtocol.newSecret()
        val other = CompanionProtocol.newSecret()
        assertEquals(CompanionPairings.Request.WAITING, invites.request(first, key, "Phone"))
        assertEquals(CompanionPairings.Request.BUSY, invites.request(first, other, "Another phone"))
        val pending = checkNotNull(invites.pending())
        now = CompanionPairings.INVITATION_MILLIS
        assertFalse(invites.approve(pending.hash))
        val second = invites.begin()
        assertEquals(CompanionPairings.Request.FORBIDDEN, invites.request(first, other, "Old QR"))
        assertEquals(CompanionPairings.Request.WAITING, invites.request(second, other, "New QR"))
        assertFalse(invites.approve(pending.hash))
    }

    @Test fun firstSetupQrApprovesOnePhoneAndAdditionalPhonesStillRequireApproval() {
        val invites = CompanionPairings(InMemoryPreferences()) { 0 }
        val invite = invites.begin(allowFirstPhone = true)
        val first = CompanionProtocol.newSecret()
        val second = CompanionProtocol.newSecret()
        assertEquals(CompanionPairings.Request.APPROVED, invites.request(invite, first, "Installer"))
        assertTrue(invites.allows(first))
        assertNull(invites.pending())
        assertEquals(CompanionPairings.Request.FORBIDDEN, invites.request(invite, second, "Other phone"))
        val next = invites.begin(allowFirstPhone = true)
        assertEquals(CompanionPairings.Request.WAITING, invites.request(next, second, "Other phone"))
        assertFalse(invites.allows(second))
    }

    @Test fun closingFirstSetupQrRevokesItsInvitation() {
        val invites = CompanionPairings(InMemoryPreferences()) { 0 }
        val invite = invites.begin(allowFirstPhone = true)
        invites.cancel()
        assertEquals(CompanionPairings.Request.FORBIDDEN, invites.request(invite, CompanionProtocol.newSecret(), "Phone"))
        assertTrue(invites.phones().isEmpty())
    }

    @Test fun theInstallerPhoneIsLinkedWithoutApprovalAndRecordedAsSuch() {
        val pairings = CompanionPairings(InMemoryPreferences(), wallClock = { 1_000 }) { 0 }
        val key = CompanionProtocol.newSecret()
        assertEquals(CompanionPairings.Link.LINKED, pairings.link(CompanionProtocol.tokenHash(key), "Installer"))
        assertTrue(pairings.allows(key))
        assertEquals(CompanionPairings.Link.LINKED, pairings.link(CompanionProtocol.tokenHash(key), "Installer"))
        val phone = pairings.phones().single()
        assertEquals(CompanionPairings.Via.INSTALL, phone.via)
        assertEquals(1_000L, phone.since)
        assertEquals(CompanionPairings.Link.FAILED, pairings.link("not a hash", "Other"))
    }

    @Test fun aBannedPhoneIsUnlinkedAndRefusedWhateverKeyItUsesNext() {
        val pairings = CompanionPairings(InMemoryPreferences()) { 0 }
        val device = CompanionProtocol.deviceId("a1b2c3")
        val admin = CompanionProtocol.newSecret()
        pairings.link(CompanionProtocol.tokenHash(admin), "Admin", CompanionProtocol.deviceId("admin"))
        val old = CompanionProtocol.newSecret()
        assertEquals(CompanionPairings.Request.APPROVED,
            pairings.request(checkNotNull(pairings.createAdminInvite(admin)), old, "Redmi", device))

        assertTrue(pairings.ban(CompanionProtocol.tokenHash(old)))
        assertFalse(pairings.allows(old))
        assertEquals(listOf("Admin"), pairings.phones().map { it.name })
        val ban = pairings.banned().single()
        assertEquals("Redmi", ban.name)

        // A new key from the same phone, by another admin's invitation, by the TV's code or by the setup connection.
        val fresh = CompanionProtocol.newSecret()
        assertEquals(CompanionPairings.Request.BANNED,
            pairings.request(checkNotNull(pairings.createAdminInvite(admin)), fresh, "Redmi", device))
        assertEquals(CompanionPairings.Request.BANNED, pairings.request(pairings.begin(), fresh, "Redmi", device))
        assertNull(pairings.pending())
        assertEquals(CompanionPairings.Link.BANNED, pairings.link(CompanionProtocol.tokenHash(fresh), "Redmi", device))
        assertFalse(pairings.allows(fresh))

        assertTrue(pairings.unban(ban.id))
        assertTrue(pairings.banned().isEmpty())
        assertEquals(CompanionPairings.Request.WAITING, pairings.request(pairings.begin(), fresh, "Redmi", device))
    }

    @Test fun aPhoneThatLinksAgainReplacesItsOlderEntry() {
        val pairings = CompanionPairings(InMemoryPreferences()) { 0 }
        val device = CompanionProtocol.deviceId("same phone")
        val first = CompanionProtocol.newSecret()
        val second = CompanionProtocol.newSecret()
        pairings.link(CompanionProtocol.tokenHash(first), "Phone", device)
        pairings.link(CompanionProtocol.tokenHash(second), "Phone", device)
        assertEquals(listOf(CompanionProtocol.tokenHash(second)), pairings.phones().map { it.hash })
        assertFalse(pairings.allows(first))
    }

    @Test fun resettingTheTvLiftsEveryBan() {
        val pairings = CompanionPairings(InMemoryPreferences()) { 0 }
        val key = CompanionProtocol.newSecret()
        pairings.link(CompanionProtocol.tokenHash(key), "Phone", CompanionProtocol.deviceId("x"))
        pairings.ban(CompanionProtocol.tokenHash(key))
        pairings.revokeAll()
        assertTrue(pairings.banned().isEmpty())
    }

    @Test fun anAdminsInvitationLinksOnePhoneAtOnceAndOnlyOnce() {
        val pairings = CompanionPairings(InMemoryPreferences()) { 0 }
        val admin = CompanionProtocol.newSecret()
        pairings.link(CompanionProtocol.tokenHash(admin), "Samsung A15")
        assertNull(pairings.createAdminInvite(CompanionProtocol.newSecret()))

        val invite = checkNotNull(pairings.createAdminInvite(admin))
        assertTrue(pairings.invites(invite))
        val newcomer = CompanionProtocol.newSecret()
        assertEquals(CompanionPairings.Request.APPROVED, pairings.request(invite, newcomer, "Redmi Note 12"))
        assertTrue(pairings.allows(newcomer))
        val added = pairings.phones().single { it.name == "Redmi Note 12" }
        assertEquals(CompanionPairings.Via.ADMIN, added.via)
        assertEquals("Samsung A15", added.addedBy)

        // A photo of the code cannot link a second phone.
        assertFalse(pairings.invites(invite))
        assertEquals(CompanionPairings.Request.FORBIDDEN, pairings.request(invite, CompanionProtocol.newSecret(), "Third"))
    }

    @Test fun anAdminsInvitationExpiresAndLeavesTheScreenCodeAlone() {
        var now = 0L
        val pairings = CompanionPairings(InMemoryPreferences()) { now }
        val admin = CompanionProtocol.newSecret()
        pairings.link(CompanionProtocol.tokenHash(admin), "Admin")
        val screen = pairings.begin()
        val invite = checkNotNull(pairings.createAdminInvite(admin))
        assertTrue(pairings.invites(screen))
        now = CompanionProtocol.ADMIN_INVITE_MILLIS
        assertEquals(CompanionPairings.Request.FORBIDDEN, pairings.request(invite, CompanionProtocol.newSecret(), "Late"))
        assertEquals(1, pairings.phones().size)
    }

    @Test fun rejectingAQrRequestRetiresTheScannedInvitation() {
        val pairings = CompanionPairings(InMemoryPreferences()) { 0 }
        val invite = pairings.begin()
        pairings.request(invite, CompanionProtocol.newSecret(), "Other phone")
        val other = checkNotNull(pairings.pending())
        pairings.reject(other.hash)
        assertNull(pairings.pending())
        assertFalse(pairings.invites(invite))
        assertFalse(pairings.approve(other.hash))
    }

    @Test fun phonesSavedAsPlainNamesStillRead() {
        val disk = InMemoryPreferences()
        val hash = CompanionProtocol.tokenHash(CompanionProtocol.newSecret())
        disk.edit().putString(hash, "Old phone").commit()
        assertEquals(CompanionPairings.Phone(hash, "Old phone"), CompanionPairings(disk) { 0 }.phones().single())
    }

    @Test fun onlyCanonicalLocalInvitationsParse() {
        val invite = CompanionProtocol.Invitation("192.168.10.2", 8764, CompanionProtocol.newSecret(), CompanionProtocol.newSecret())
        assertEquals(invite, CompanionProtocol.Invitation.parse(invite.encode()))
        listOf("127.0.0.1", "192.168.010.2", "8.8.8.8", "tunis.local", "192.168.10.2@10.0.0.1").forEach { host ->
            assertNull(CompanionProtocol.Invitation.parse(invite.copy(host = host).encode()))
        }
        assertNull(CompanionProtocol.Invitation.parse(invite.encode() + "?redirect=yes"))
        assertNull(CompanionProtocol.Invitation.parse(invite.encode().replace("/v1/", "/v2/")))
    }
}
