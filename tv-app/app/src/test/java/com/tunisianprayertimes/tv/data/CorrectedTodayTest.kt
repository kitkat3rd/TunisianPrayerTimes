package com.tunisianprayertimes.tv.data

import java.time.Duration
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CorrectedTodayTest {

    private val store = PrefsClockStore(InMemoryPreferences())

    @Test
    fun downloadsUseTheSameInstantAsTheScreenIncludingItsCorrection() {
        // The device clock was set three days ahead by hand; the network corrected the screen.
        val device = Instant.parse("2027-02-10T21:00:00Z")
        assertEquals(device, correctedInstant(store, device))
        store.correctionMillis = -Duration.ofDays(3).toMillis()
        assertEquals(Instant.parse("2027-02-07T21:00:00Z"), correctedInstant(store, device))
        // The admin or network can correct the box again while a refresh is pending.
        store.correctionMillis = Duration.ofMinutes(11).toMillis()
        assertEquals(Instant.parse("2027-02-10T21:11:00Z"), correctedInstant(store, device))
    }

    @Test
    fun aTimeThatCannotBeRightGivesNoDate() {
        assertNull(correctedInstant(store, Instant.parse("2015-01-01T00:00:00Z")))
    }
}
