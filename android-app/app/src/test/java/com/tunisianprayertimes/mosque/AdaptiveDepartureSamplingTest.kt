package com.tunisianprayertimes.mosque

import com.tunisianprayertimes.mosque.presence.AdaptiveObservation
import com.tunisianprayertimes.mosque.presence.AdaptiveObservation.Sampling
import com.tunisianprayertimes.mosque.presence.AdaptiveVisitDetector.Departure
import com.tunisianprayertimes.mosque.presence.GeoPoint
import com.tunisianprayertimes.mosque.presence.PresenceFix
import com.tunisianprayertimes.mosque.presence.SilenceArea
import com.tunisianprayertimes.mosque.presence.SilencePolygon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveDepartureSamplingTest {
    private fun point(x: Int, y: Int = 0) = GeoPoint(y / 110_574.0, x / 111_319.5)

    private fun area(id: String, west: Int, east: Int) = SilenceArea(id, 1, listOf(SilencePolygon(listOf(
        point(west, -40), point(east, -40), point(east, 40), point(west, 40),
    ))))

    private val hall = area("hall", -60, 0)

    private fun AdaptiveObservation.fix(at: Long, x: Int, accuracy: Double = 6.0) {
        assertTrue(observe(PresenceFix(point(x), accuracy, at), at))
    }

    private fun seated(vararg otherAreas: SilenceArea): AdaptiveObservation {
        val observation = AdaptiveObservation(listOf(hall) + otherAreas, 0)
        observation.period(true, 0)
        observation.start(0)
        for (at in listOf(1_000L, 9_000L, 17_000L)) observation.fix(at, -20)
        assertEquals(hall.id, observation.detector.confirmedAreaId)
        assertTrue(observation.desired)
        assertEquals(Sampling.BALANCED, observation.sampling)
        return observation
    }

    @Test fun aVisitConfirmedBeforeTheWindowAsksForAFreshReadingWhenItOpens() {
        val observation = AdaptiveObservation(listOf(hall), 0)
        observation.start(0)
        for (at in listOf(1_000L, 9_000L, 17_000L)) observation.fix(at, -20)
        assertEquals(hall.id, observation.detector.confirmedAreaId)
        assertEquals(Sampling.BALANCED, observation.sampling)
        assertFalse(observation.desired)

        observation.period(true, 60_000)
        assertFalse("the last reading indoors is 43 seconds old", observation.desired)
        // The next balanced reading may be a minute away, so a precise one is requested now.
        assertEquals(Sampling.PRECISE, observation.sampling)
        assertEquals(90_000L, observation.requestEnd)
        observation.fix(62_000, -20)
        assertTrue(observation.desired)
        assertEquals(Sampling.BALANCED, observation.sampling)
    }

    @Test fun aSettledVisitorSeenMovingIsFollowedForTwoMinutesAndKeepsSilenceWhereTheyStop() {
        val observation = seated()
        for (at in 47_000L..137_000L step 30_000L) observation.fix(at, -20)
        assertEquals(Sampling.BALANCED, observation.sampling)
        observation.fix(167_000, -8) // Twelve metres towards the door since the last reading.
        assertEquals(Sampling.PRECISE, observation.sampling)
        assertEquals(287_000L, observation.requestEnd)
        // They stop there, perhaps for their shoes. Nothing renews the request, and silence holds.
        for (at in 169_000L..285_000L step 2_000L) {
            observation.fix(at, -8)
            assertEquals(287_000L, observation.requestEnd)
            assertTrue(observation.desired)
        }
        observation.tick(287_000)
        assertEquals(Sampling.BALANCED, observation.sampling)
        assertTrue(observation.desired)
    }

    @Test fun theMotionSensorIsAwaitedOnceAVisitorHasSettledAndNeverTouchesSilence() {
        val observation = seated()
        assertFalse("a visitor still arriving", observation.awaitsMotion)
        assertFalse(observation.motion(20_000))
        assertEquals(Sampling.BALANCED, observation.sampling)
        for (at in 47_000L..107_000L step 30_000L) observation.fix(at, -20)
        assertTrue(observation.awaitsMotion)
        assertTrue(observation.motion(110_000))
        assertEquals(Sampling.PRECISE, observation.sampling)
        assertEquals(230_000L, observation.requestEnd)
        assertFalse(observation.awaitsMotion)
        assertTrue(observation.desired)

        // A sensor that fires again and again under someone at prayer runs out of allowance.
        var at = 110_000L
        var granted = 1
        while (true) {
            at += 121_000L
            observation.fix(at - 1_000L, -20) // An ordinary reading at their place, once the request has ended.
            assertEquals(Sampling.BALANCED, observation.sampling)
            assertTrue(observation.desired)
            if (!observation.motion(at)) break
            granted++
        }
        assertEquals(3, granted)
        assertEquals(Sampling.BALANCED, observation.sampling)
        assertTrue(observation.desired)
    }

    @Test fun persistentlyCoarseFixesGetAShortCheckEveryTwoMinutesAndNeverALongOne() {
        // A coarse reading clearly away from the hall is checked at once. One whose circle overlaps the hall
        // is checked once nothing better has come for 45 seconds, here since the reading at 17 s.
        for ((metersOutside, first) in listOf(60 to 45_000L, 40 to 65_000L)) {
            val observation = seated()
            for (at in 45_000L..885_000L step 5_000L) {
                observation.fix(at, metersOutside, accuracy = 45.0)
                val shouldProbe = at >= first && (at - first) % 120_000L < 30_000L
                assertEquals("sampling at $at, $metersOutside m outside",
                    if (shouldProbe) Sampling.PRECISE else Sampling.BALANCED, observation.sampling)
                assertNull(observation.detector.outsideSince)
                assertTrue(observation.desired)
            }
        }
    }

    @Test fun scheduleFallbackNeedsFreshExteriorReadingsWhenLocationReturnsNearTheHall() {
        val observation = AdaptiveObservation(listOf(hall), 0)
        observation.locationDisabled(true, 0)
        observation.period(true, 0)
        observation.locationDisabled(false, 1_000)
        for (at in 5_000L..25_000L step 5_000) {
            observation.fix(at, 60, accuracy = 45.0)
            assertTrue(observation.fallback)
        }
        observation.fix(30_000, 60)
        assertFalse(observation.observe(PresenceFix(point(60), null, 36_000), 36_000))
        for (at in 40_000L..55_000L step 5_000) {
            observation.fix(at, 60)
            assertTrue(observation.desired)
        }
        observation.fix(60_000, 60)
        assertFalse(observation.desired)
    }

    @Test fun usableExteriorEvidenceBypassesTheCoarseRetryDelayAndRestoresSound() {
        val observation = seated()
        observation.fix(45_000, 60, accuracy = 45.0)
        observation.tick(75_000)
        assertEquals(Sampling.BALANCED, observation.sampling)
        observation.fix(105_000, 60)
        assertEquals(Sampling.PRECISE, observation.sampling)
        for (at in 110_000L..125_000L step 5_000L) observation.fix(at, 60)
        assertEquals(Departure.CLEAR_OUTSIDE, observation.detector.departureOnLastFix)
        assertFalse(observation.desired)
    }

    @Test fun intermittentIndoorFixesAndFenceTransitionsCannotRefillTheCoarseProbeBudget() {
        val observation = seated()
        observation.fix(45_000, 60, accuracy = 45.0)
        observation.tick(75_000)
        observation.fix(105_000, -20)
        for ((index, event) in listOf(1, 2, 4, 1, 2).withIndex()) {
            observation.geofence(110_000L + index * 5_000, event)
            assertEquals(Sampling.BALANCED, observation.sampling)
        }
        observation.fix(160_000, 60, accuracy = 45.0)
        assertEquals(Sampling.BALANCED, observation.sampling)
        assertTrue(observation.desired)
        // Two minutes after the first check, the next coarse reading gets another.
        observation.fix(165_000, 60, accuracy = 45.0)
        assertEquals(Sampling.PRECISE, observation.sampling)
        assertTrue(observation.desired)
    }

    @Test fun readingsThatLeaveRoomForTheVisitorKeepTheVisitAndAskForNoCheck() {
        val observation = seated()
        // Five metres indoors with a 12 m radius proves nothing, and rules nothing out. Indoors, most readings
        // are like this one, so the visit continues, twenty minutes here, without spending precise readings on it.
        for (at in 45_000L..1_245_000L step 30_000L) {
            observation.fix(at, -5, accuracy = 12.0)
            assertEquals("sampling at $at", Sampling.BALANCED, observation.sampling)
            assertTrue("silence at $at", observation.desired)
        }
    }

    @Test fun readingsThatRuleTheVisitorOutGetALongCheckAndEndTheVisitAfterFifteenMinutes() {
        val observation = seated()
        // Twenty metres outside with a 15 m radius: the circle no longer reaches the mosque, yet no reading is
        // clear enough to be a departure. The last reading that left room for the visitor was at 17 s.
        var checked = false
        for (at in 45_000L..975_000L step 30_000L) {
            observation.fix(at, 20, accuracy = 15.0)
            if (observation.requestEnd?.let { it - at > 60_000L } == true) checked = true
            assertEquals("silence at $at", at < 917_000L, observation.desired)
        }
        assertTrue("one long precise check before giving up", checked)
        assertNull(observation.detector.arrival)
    }

    @Test fun shallowIndoorReturnCancelsTheCheckAndDoorwayJitterKeepsSilence() {
        val observation = seated()
        observation.fix(45_000, 2)
        assertEquals(Sampling.PRECISE, observation.sampling)
        assertNull(observation.detector.outsideSince)
        assertTrue(observation.desired)

        observation.fix(48_000, -1, accuracy = 31.0)
        assertEquals(Sampling.PRECISE, observation.sampling)
        observation.fix(50_000, -1)
        assertEquals(Sampling.BALANCED, observation.sampling)
        for ((i, x) in listOf(3, -2, 4, -3, 2).withIndex()) {
            observation.fix(55_000L + 5_000L * i, x)
            assertEquals(Sampling.BALANCED, observation.sampling)
            assertTrue(observation.desired)
        }
    }

    @Test fun shallowExteriorFixesKeepTheCheckRunningEvenWhileIndoorEvidenceStillSupportsSilence() {
        val observation = seated()
        for (at in 25_000L..40_000L step 5_000L) observation.fix(at, -7)
        observation.fix(42_000, 1)
        observation.fix(44_000, 1)
        assertEquals(44_000L, observation.detector.lastSupport)
        assertEquals(Sampling.PRECISE, observation.sampling)
        assertTrue(observation.desired)
        observation.fix(46_000, -1)
        assertEquals(Sampling.BALANCED, observation.sampling)
    }

    @Test fun lingeringJustOutsideCannotRenewTheCheckOrReleaseSilence() {
        val observation = seated()
        observation.fix(45_000, 2)
        assertEquals(Sampling.PRECISE, observation.sampling)
        val end = requireNotNull(observation.requestEnd)
        assertEquals(75_000L, end)
        for (at in 50_000L until end step 5_000L) {
            observation.fix(at, 3)
            assertEquals(end, observation.requestEnd)
        }
        observation.tick(end)
        observation.fix(end + 1_000L, 4)
        assertEquals(Sampling.BALANCED, observation.sampling)
        assertNull(observation.detector.outsideSince)
        assertTrue(observation.desired)
        observation.fix(160_000L, 2)
        assertEquals(Sampling.BALANCED, observation.sampling)
        observation.fix(165_000L, 2)
        assertEquals(Sampling.PRECISE, observation.sampling)
        assertTrue(observation.desired)
    }

    @Test fun clearDepartureGetsTheFullExitCheckEvenLateInTheShortBurst() {
        val observation = seated()
        observation.fix(45_000, 2)
        assertEquals(Sampling.PRECISE, observation.sampling)
        val end = requireNotNull(observation.requestEnd)
        val firstClear = end - 1_000L
        observation.fix(firstClear, 22)
        observation.tick(end)
        assertEquals(Sampling.PRECISE, observation.sampling)
        observation.fix(firstClear + 15_000L, 28)
        assertTrue(observation.desired)
        observation.fix(firstClear + 20_000L, 29)
        assertEquals(Departure.CLEAR_OUTSIDE, observation.detector.departureOnLastFix)
        assertFalse(observation.desired)
    }

    @Test fun clearDepartureBypassesTheDoorwayJitterCooldown() {
        val observation = seated()
        observation.fix(45_000, 2)
        observation.fix(50_000, -1)
        observation.fix(55_000, 3)
        assertEquals(Sampling.BALANCED, observation.sampling)
        observation.fix(60_000, 22)
        assertEquals(Sampling.PRECISE, observation.sampling)
        assertTrue(observation.desired)
        observation.fix(70_000, 25)
        observation.fix(80_000, 27)
        assertEquals(Departure.CLEAR_OUTSIDE, observation.detector.departureOnLastFix)
        assertFalse(observation.desired)
    }

    @Test fun aNewConfirmedVisitGetsItsOwnDepartureCheck() {
        val observation = seated()
        observation.fix(45_000, 2)
        observation.fix(50_000, 22)
        observation.fix(60_000, 24)
        observation.fix(70_000, 25)
        assertFalse(observation.desired)
        for (at in listOf(85_000L, 93_000L, 101_000L)) observation.fix(at, -20)
        assertTrue(observation.desired)
        assertEquals(Sampling.BALANCED, observation.sampling)
        observation.fix(115_000, 2)
        assertEquals(Sampling.PRECISE, observation.sampling)
        assertTrue(observation.desired)
    }

    @Test fun theFixMustBeUsableAndItsCentreBeyondEverySavedPolygon() {
        val observation = seated(area("annex", 5, 45))
        observation.fix(45_000, 0)
        assertEquals(Sampling.BALANCED, observation.sampling)
        observation.fix(50_000, 3, accuracy = 31.0)
        assertEquals(Sampling.BALANCED, observation.sampling)
        observation.fix(55_000, 7)
        assertEquals(Sampling.BALANCED, observation.sampling)
        observation.fix(60_000, 3, accuracy = 30.0)
        assertEquals(Sampling.PRECISE, observation.sampling)
        assertTrue(observation.desired)
    }

    @Test fun twoClearOutsideFixesSeparatedByAnOutageStartANewSequence() {
        val observation = seated()
        observation.fix(45_000, 27)
        observation.fix(88_000, 28)
        assertEquals(88_000L, observation.detector.outsideSince)
        observation.fix(98_000, 28)
        assertTrue(observation.desired)
        observation.fix(108_000, 28)
        assertEquals(Departure.CLEAR_OUTSIDE, observation.detector.departureOnLastFix)
        assertFalse(observation.desired)
    }

    @Test fun unusableIndoorFixesBreakAnOtherwiseContinuousExteriorSequence() {
        val observation = seated()
        observation.fix(45_000, 27)
        observation.fix(55_000, 27)
        for (at in 56_000L..62_000L step 2_000L) observation.fix(at, -10, accuracy = 120.0)
        observation.fix(65_000, 28)
        assertFalse(observation.observe(PresenceFix(point(-10), null, 67_000L), now = 67_000L))
        observation.fix(75_000, 28)
        observation.fix(85_000, 28)
        assertTrue(observation.desired)
        observation.fix(95_000, 28)
        assertEquals(Departure.CLEAR_OUTSIDE, observation.detector.departureOnLastFix)
    }

    @Test fun anUnfamiliarExitCanBeConfirmedByLingeringJustBeyondTheAccuracyCircle() {
        val observation = seated()
        for (at in listOf(45_000L, 60_000L, 75_000L, 89_999L)) {
            observation.fix(at, 9, accuracy = 5.0)
            assertTrue(observation.desired)
            assertEquals(Sampling.PRECISE, observation.sampling)
        }
        observation.fix(90_000, 9, accuracy = 5.0)
        assertEquals(Departure.SUSTAINED_OUTSIDE, observation.detector.departureOnLastFix)
        assertFalse(observation.desired)
    }

    @Test fun exteriorPointsOnOppositeSidesOfTheBuildingDoNotProveAContinuousExit() {
        val observation = seated()
        for ((i, x) in listOf(9, -69, 9, -69, 9, -69, 9).withIndex()) {
            observation.fix(45_000L + i * 10_000L, x, accuracy = 5.0)
            assertTrue(observation.desired)
        }
    }

    @Test fun implausibleJumpsAlongTheOutsideOfALongWallDoNotProveAMarginalExit() {
        val observation = seated(area("long hall", -300, 0))
        for (i in 0..10) {
            val x = if (i % 2 == 0) -20 else -220
            val at = 45_000L + i * 5_000L
            assertTrue(observation.observe(PresenceFix(point(x, 49), 5.0, at), at))
            assertTrue(observation.desired)
        }
    }

    @Test fun aDelayedBatchNeedsAFreshExteriorFixBeforeReleasing() {
        val observation = seated()
        for (at in listOf(45_000L, 55_000L, 65_000L)) {
            assertTrue(observation.observe(PresenceFix(point(27), 6.0, at), now = at + 20_000L))
            assertTrue(observation.desired)
        }
        assertTrue(observation.observe(PresenceFix(point(28), 6.0, 75_000L), now = 85_000L))
        assertEquals(Departure.CLEAR_OUTSIDE, observation.detector.departureOnLastFix)
        assertFalse(observation.desired)
    }
}
