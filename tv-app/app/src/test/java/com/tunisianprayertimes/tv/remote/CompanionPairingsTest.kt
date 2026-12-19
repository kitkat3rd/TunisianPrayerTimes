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
