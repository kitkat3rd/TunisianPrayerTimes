package com.tunisianprayertimes.mosque

import com.tunisianprayertimes.mosque.presence.AdaptiveObservation
import com.tunisianprayertimes.mosque.presence.AdaptiveObservation.Sampling
import com.tunisianprayertimes.mosque.presence.AdaptiveVisitDetector
import com.tunisianprayertimes.mosque.presence.GeoPoint
import com.tunisianprayertimes.mosque.presence.PresenceFix
import com.tunisianprayertimes.mosque.presence.SilenceArea
import com.tunisianprayertimes.mosque.presence.SilencePolygon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveApproachSamplingTest {
    private val mosque = SilencePolygon(listOf(GeoPoint(0.0, 0.0), GeoPoint(0.001, 0.0),
        GeoPoint(0.001, 0.001), GeoPoint(0.0, 0.001)))

    private fun observing() = AdaptiveObservation(listOf(SilenceArea("test", 1, listOf(mosque))), 0).also {
        it.period(true, 0)
        it.start(0)
    }

    /** East of the east wall, or indoors when [metersOutside] is negative. [metersAlong] runs north beside the wall. */
    private fun AdaptiveObservation.fix(at: Long, metersOutside: Double, accuracy: Double, metersAlong: Double = 0.0) {
        val point = GeoPoint(0.0005 + metersAlong / 110_574.0, 0.001 + metersOutside / 111_319.49)
        observe(PresenceFix(point, accuracy, at), at)
    }

    /** A phone seen lying still near the mosque: the first closer look is over and readings are balanced. */
    private fun resting(metersOutside: Double = 37.0): AdaptiveObservation {
        val m = observing()
        for (at in 1_000L..23_000L step 2_000L) m.fix(at, metersOutside, 5.0)
        assertEquals(Sampling.BALANCED, m.sampling)
        return m
    }

    @Test fun theFirstCloserLookEndsOnceThePhoneIsSeenAtRestClearlyOutside() {
        val m = observing()
        m.fix(1_000, 37.0, 5.0)
        assertEquals(Sampling.PRECISE, m.sampling)
        assertEquals(121_000L, m.requestEnd)
        for (at in 3_000L..19_000L step 2_000L) {
            m.fix(at, 37.0, 5.0)
            assertEquals("sampling at $at", Sampling.PRECISE, m.sampling)
        }
        m.fix(21_000, 37.0, 5.0)
        assertEquals(Sampling.BALANCED, m.sampling)

        // Ten metres from the wall the phone may yet turn out to be indoors, so the look runs its course.
        val beside = observing()
        for (at in 1_000L..119_000L step 2_000L) {
            beside.fix(at, 10.0, 5.0)
            assertEquals("sampling at $at", Sampling.PRECISE, beside.sampling)
        }
        beside.tick(121_000)
        assertEquals(Sampling.BALANCED, beside.sampling)
        assertFalse(beside.desired)
    }

    @Test fun movementNearTheMosqueGetsPreciseReadingsForAMinute() {
        val m = resting()
        m.fix(50_000, 27.0, 5.0) // Ten metres closer than every reading of the last minute.
        assertEquals(Sampling.PRECISE, m.sampling)
        assertEquals(110_000L, m.requestEnd)
        assertFalse(m.desired)

        // While the walk goes on, the request is extended before it runs out, without a new one each time.
        val request = m.generation
        var meters = 27.0
        for (at in 52_000L..90_000L step 2_000L) {
            meters -= 0.4
            m.fix(at, meters, 5.0, metersAlong = (at - 50_000) / 1_000.0)
            assertEquals(Sampling.PRECISE, m.sampling)
        }
        assertEquals(request, m.generation)
        assertEquals(142_000L, m.requestEnd)

        // Then the walker stops. Nothing extends the request, and it ends a minute after the last movement seen.
        for (at in 92_000L..140_000L step 2_000L) m.fix(at, meters, 5.0, metersAlong = 40.0)
        assertEquals(142_000L, m.requestEnd)
        m.tick(142_000)
        assertEquals(Sampling.BALANCED, m.sampling)
    }

    @Test fun aSlowApproachSeenOnlyByBalancedReadingsStillStartsPreciseOnes() {
        val m = resting()
        m.fix(150_000, 37.0, 3.0)
        m.fix(177_000, 35.0, 9.0)
        m.fix(204_000, 31.0, 8.0)
        assertEquals("six metres in a minute is within the readings' own error", Sampling.BALANCED, m.sampling)
        m.fix(231_000, 21.0, 9.0)
        assertEquals(Sampling.PRECISE, m.sampling)
        assertEquals(291_000L, m.requestEnd)
        assertFalse(m.desired)
    }

    @Test fun walkingAwayOrAnImpossibleLeapStartsNothing() {
        val leaving = resting()
        leaving.fix(50_000, 50.0, 5.0)
        leaving.fix(77_000, 85.0, 5.0)
        assertEquals(Sampling.BALANCED, leaving.sampling)

        // Sixty metres in two seconds is a bad reading, not a walk.
        val leap = resting(90.0)
        leap.fix(25_000, 30.0, 5.0)
        assertEquals(Sampling.BALANCED, leap.sampling)
    }

    @Test fun balancedReadingsTooCoarseToShowAWalkGetAShortPreciseLookEveryTwoMinutes() {
        val m = resting()
        val looks = mutableListOf<Long>()
        // Readings 60 m wide, as a phone gives without satellites. The last usable one came at 23 s.
        for (at in 50_000L..470_000L step 30_000L) {
            m.fix(at, 37.0, 60.0)
            if (m.sampling == Sampling.PRECISE) {
                looks += at
                assertEquals(at + 20_000L, m.requestEnd)
            }
            assertFalse(m.desired)
            m.tick(at + 20_000L)
            assertEquals(Sampling.BALANCED, m.sampling)
        }
        assertEquals(listOf(80_000L, 200_000L, 320_000L, 440_000L), looks)

        // Precise readings that show a walk are followed like any other.
        val walking = resting()
        walking.fix(80_000, 37.0, 60.0)
        for ((at, meters) in listOf(82_000L to 30.0, 84_000L to 27.0, 86_000L to 24.0, 88_000L to 21.0)) {
            walking.fix(at, meters, 6.0)
        }
        assertEquals(Sampling.PRECISE, walking.sampling)
        assertEquals(148_000L, walking.requestEnd)

        // Far from every mosque a coarse reading is all that is needed.
        val far = resting(90.0)
        far.fix(80_000, 400.0, 60.0)
        far.fix(140_000, 400.0, 60.0)
        assertEquals(Sampling.BALANCED, far.sampling)
    }

    @Test fun pacingBesideTheMosqueCannotHoldPreciseReadingsOn() {
        val m = resting(30.0)
        // Back and forth along a 60 m stretch of pavement at 1.2 m/s, read every 2 s or every 30 s as requested.
        fun along(at: Long): Double {
            val travelled = (at - 30_000) / 1_000.0 * 1.2 % 120.0
            return if (travelled <= 60.0) travelled - 30.0 else 90.0 - travelled
        }
        var at = 30_000L
        var early = 0L
        var late = 0L
        while (at < 3_630_000L) {
            m.fix(at, 30.0, 5.0, metersAlong = along(at))
            assertFalse(m.desired)
            val step = if (m.sampling == Sampling.PRECISE) 2_000L else 30_000L
            if (m.sampling == Sampling.PRECISE) {
                if (at < 330_000L) early += step
                if (at >= 1_830_000L) late += step
            }
            at += step
            m.tick(at)
        }
        assertTrue("followed for most of the first five minutes, in fact $early ms", early >= 240_000L)
        assertTrue("a quarter of the time in the long run, in fact $late ms of the last half hour", late in 240_000L..540_000L)
    }

    @Test fun aCentreIndoorsWithNoSignOfAWalkGetsACloserLookAndIsAVisitOnlyIfItStaysIndoors() {
        val m = resting()
        // No reading of the last five minutes shows how the phone came to be two metres across the wall.
        m.fix(400_000, -2.0, 7.0)
        assertEquals(Sampling.PRECISE, m.sampling)
        assertEquals(430_000L, m.requestEnd)
        assertFalse(m.desired)
        // Half a minute there is not yet a visit.
        for (at in 402_000L..428_000L step 2_000L) {
            m.fix(at, -2.0, 7.0)
            assertFalse(m.desired)
        }
        m.tick(430_000)
        assertEquals(Sampling.BALANCED, m.sampling)
        m.fix(460_000, -2.0, 7.0)
        assertFalse(m.desired)
        // A minute and a half is: during the hours of prayer the phone's best guess has stayed inside the mosque.
        m.fix(490_000, -2.0, 7.0)
        assertEquals(AdaptiveVisitDetector.Arrival.INSIDE, m.detector.arrival)
        assertTrue(m.desired)

        // One centre back outside the wall in that time, and the count starts again.
        val wavering = resting()
        for (at in 400_000L..1_000_000L step 30_000L) {
            wavering.fix(at, if (at % 120_000L == 40_000L) 2.0 else -2.0, 7.0)
            assertFalse("wavering at $at", wavering.desired)
        }
        assertNull(wavering.detector.arrival)
    }

    @Test fun aCentreIndoorsMinutesAfterThePhoneWasSeenOutsideIsAWalkInThatFellBetweenTwoLooks() {
        val m = resting()
        // Three minutes on, the next reading is five metres indoors. The phone was 37 m outside when last seen.
        m.fix(200_000, -5.0, 7.0)
        assertTrue(m.desired)
        assertEquals(Sampling.PRECISE, m.sampling)
        assertEquals(245_000L, m.requestEnd)
        // It stays there, and nothing rules that out. Twenty-five seconds later it is a visit.
        for (at in 202_000L..224_000L step 2_000L) {
            m.fix(at, -5.0, 7.0)
            assertTrue(m.desired)
            assertNull(m.detector.arrival)
        }
        m.fix(226_000, -5.0, 7.0)
        assertEquals(AdaptiveVisitDetector.Arrival.EDGE, m.detector.arrival)
        assertTrue(m.desired)
    }

    @Test fun aMeasuredCrossingSilencesAtOnceAndIsReadPreciselyUntilTheVisitIsConfirmed() {
        val m = resting(33.0)
        m.fix(125_000, 33.0, 7.0)
        assertEquals(Sampling.BALANCED, m.sampling)
        m.fix(152_000, -3.0, 7.0)
        assertTrue("the first indoor centre after a measured walk starts temporary silence", m.desired)
        assertNull(m.detector.arrival)
        assertEquals(Sampling.PRECISE, m.sampling)
        assertEquals(197_000L, m.requestEnd)
        m.fix(155_000, -6.0, 5.0)
        m.fix(158_000, -10.0, 5.0)
        assertNull(m.detector.arrival)
        m.fix(163_000, -13.0, 5.0)
        assertEquals(AdaptiveVisitDetector.Arrival.WALKED_IN, m.detector.arrival)
        assertTrue(m.desired)
        assertEquals("a visitor still walking in needs no closer look", Sampling.BALANCED, m.sampling)
    }

    @Test fun aLongWalkAlongTheInsideOfTheWallDoesNotReplaceTheRequestAtEveryReading() {
        val m = resting(33.0)
        m.fix(125_000, 33.0, 7.0)
        m.fix(152_000, -3.0, 7.0, metersAlong = -20.0)
        assertEquals(197_000L, m.requestEnd)
        // Five metres indoors for a minute: each reading keeps temporary silence half a minute longer.
        val request = m.generation
        val ends = mutableSetOf(m.requestEnd)
        for (at in 154_000L..212_000L step 2_000L) {
            m.fix(at, -5.0, 7.0, metersAlong = -20.0 + (at - 152_000) * 0.75 / 1_000)
            assertTrue("silence at $at", m.desired)
            assertNull(m.detector.arrival)
            assertTrue("precise readings must outlast the next one", requireNotNull(m.requestEnd) >= at + 13_000)
            ends += m.requestEnd
        }
        assertEquals(242_000L, m.detector.tentativeUntil)
        assertEquals(request, m.generation)
        assertEquals(setOf(197_000L, 214_000L, 230_000L), ends)
    }

    @Test fun aReadingWithItsWholeAccuracyCircleIndoorsSilencesWithoutAnyApproach() {
        val m = resting()
        m.fix(200_000, -18.0, 6.0)
        assertTrue(m.desired)
        assertNull(m.detector.arrival)
        assertEquals(245_000L, m.requestEnd)
        m.fix(206_000, -18.0, 6.0)
        m.fix(211_000, -18.0, 6.0)
        assertNull(m.detector.arrival)
        m.fix(216_000, -18.0, 6.0)
        assertEquals(AdaptiveVisitDetector.Arrival.INSIDE, m.detector.arrival)
        assertTrue(m.desired)
        assertEquals(Sampling.BALANCED, m.sampling)
    }

    @Test fun theMotionSensorStartsPreciseReadingsOnlyNearAMosque() {
        val m = resting()
        assertTrue(m.awaitsMotion)
        assertTrue(m.motion(40_000))
        assertEquals(Sampling.PRECISE, m.sampling)
        assertEquals(100_000L, m.requestEnd)
        assertFalse("precise readings already show any movement", m.awaitsMotion)
        assertFalse(m.motion(41_000))
        assertFalse("motion alone never silences", m.desired)

        val far = observing()
        far.fix(1_000, 400.0, 5.0)
        assertEquals(Sampling.BALANCED, far.sampling)
        assertFalse(far.awaitsMotion)
        assertFalse(far.motion(2_000))
        assertEquals(Sampling.BALANCED, far.sampling)
    }

    @Test fun repeatedMotionWithoutAnArrivalRunsOutOfAllowance() {
        val m = resting()
        var at = 40_000L
        var granted = 0
        while (m.motion(at)) {
            granted++
            assertEquals(at + 60_000L, m.requestEnd)
            at += 61_000L
            m.tick(at)
            assertEquals(Sampling.BALANCED, m.sampling)
        }
        assertEquals("five minutes at once, refilled at a quarter of the time that passes", 6, granted)
        assertEquals(Sampling.BALANCED, m.sampling)
        m.tick(at + 180_000L)
        assertTrue(m.motion(at + 180_000L))
    }
}
