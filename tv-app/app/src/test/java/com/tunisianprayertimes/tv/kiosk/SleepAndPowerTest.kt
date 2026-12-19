package com.tunisianprayertimes.tv.kiosk

import kotlin.math.abs
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SleepAndPowerTest {

    @Test
    fun aLongSleepIsFoundWithItsWallTimes() {
        val slept = (3 * 60 + 40) * 60_000L
        val before = ClockSample(wallMillis = 1_000_000, elapsedMillis = 500_000, uptimeMillis = 400_000)
        val after = ClockSample(wallMillis = 1_000_000 + slept + 60_000, elapsedMillis = 500_000 + slept + 60_000, uptimeMillis = 460_000)
        assertEquals(SleepGap(1_000_000, 1_000_000 + slept + 60_000, slept), SleepGapDetector.compare(before, after))
    }

    @Test
    fun shortPausesAndRebootsAreNotSleeps() {
        val before = ClockSample(0, 100_000, 100_000)
        assertNull(SleepGapDetector.compare(before, ClockSample(90_000, 190_000, 160_000)))
        assertNull(SleepGapDetector.compare(before, ClockSample(90_000, 5_000, 5_000)))
    }

    private fun reader(attentive: () -> Long?, stayOn: () -> Int?) = object : PowerSettingsReader {
        override fun attentiveTimeoutMillis() = attentive()
        override fun stayOnWhilePluggedIn() = stayOn()
    }

    @Test
    fun powerSettingsAreJudgedAndUnreadableOnesAreUnknown() {
        val saver = PowerSettingsProbe.probe(reader({ 1_800_000L }, { 0 }))
        assertEquals(PowerLevel.WARNING, saver.attentiveTimeout)
        assertEquals(PowerLevel.WARNING, saver.stayAwake)
        assertEquals(PowerLevel.OK, PowerSettingsProbe.probe(reader({ -1L }, { 7 })).attentiveTimeout)
        assertEquals(PowerLevel.OK, PowerSettingsProbe.probe(reader({ 0L }, { 7 })).stayAwake)
        val refused = PowerSettingsProbe.probe(reader({ throw SecurityException() }, { null }))
        assertEquals(PowerLevel.UNKNOWN, refused.attentiveTimeout)
        assertEquals(PowerLevel.UNKNOWN, refused.stayAwake)
    }

    @Test
    fun anUnreadableEnergySaverWarnsWhereTheBoxMayHaveOne() {
        assertEquals(PowerLevel.WARNING, PowerSettingsProbe.probe(reader({ null }, { 7 }), energySaver = true).attentiveTimeout)
        assertEquals(PowerLevel.UNKNOWN, PowerSettingsProbe.probe(reader({ null }, { 7 }), energySaver = false).attentiveTimeout)
        assertEquals(PowerLevel.OK, PowerSettingsProbe.probe(reader({ -1L }, { 7 }), energySaver = true).attentiveTimeout)
    }

    @Test
    fun aSleepGapIsLoggedAsItsRawTimes() {
        val gap = SleepGap(1_000L, 3_601_000L, 3_600_000L)
        assertEquals(gap, SleepGap.parse(gap.detail))
        assertNull(SleepGap.parse("09-29 03:00 → 09-29 04:00 (60 min)"))
        assertNull(SleepGap.parse("1 2"))
    }

    @Test
    fun theScreenDriftsTooSlowlyToBeSeenAndStaysClose() {
        val turn = PixelShift.TURN_MINUTES * 60
        val start = 1_797_000_000L
        for (second in start until start + turn) {
            val (x, y) = PixelShift.offsetAt(second)
            assertTrue(hypot(x, y) <= PixelShift.RADIUS_DP + 0.001f)
        }
        // On a 720p, a 1080p and a 4K screen (1, 2 and 4 pixels a dp): never a jump. From one second
        // to the next the picture stays, or moves one pixel each way.
        for (pxPerDp in listOf(1f, 2f, 4f)) {
            val reach = Math.round(PixelShift.RADIUS_DP * pxPerDp)
            val places = (start..start + turn).map { PixelShift.pixelsAt(it, pxPerDp) }
            places.zipWithNext { (x0, y0), (x1, y1) ->
                assertTrue(abs(x1 - x0) <= 1)
                assertTrue(abs(y1 - y0) <= 1)
            }
            // A whole turn: back where it started, having gone as far as the radius each way.
            assertEquals(places.first(), places.last())
            assertEquals(-reach, places.minOf { it.first })
            assertEquals(reach, places.maxOf { it.first })
            assertEquals(-reach, places.minOf { it.second })
            assertEquals(reach, places.maxOf { it.second })
        }
        // At most a pixel every 38 seconds on a 1080p screen: the eye has nothing to catch.
        val moves = (start until start + turn).count { PixelShift.pixelsAt(it, 2f).first != PixelShift.pixelsAt(it + 1, 2f).first }
        assertTrue(moves <= turn / 38)
    }
}
