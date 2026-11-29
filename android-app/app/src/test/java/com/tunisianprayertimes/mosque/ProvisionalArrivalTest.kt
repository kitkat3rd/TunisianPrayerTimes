package com.tunisianprayertimes.mosque

import com.tunisianprayertimes.mosque.presence.AdaptiveObservation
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

class ProvisionalArrivalTest {
    private fun point(x: Int, y: Int) = GeoPoint(y / 110_574.0, x / 111_319.5)

    private val hall = SilenceArea("hall", 1, listOf(SilencePolygon(listOf(
        point(0, -75), point(80, -75), point(80, 75), point(0, 75),
    ))))

    private data class Sample(val seconds: Int, val x: Int, val y: Int, val accuracy: Double)

    // The x=0 wall faces the pavement. Both approach readings are well outside.
    private val approach = listOf(Sample(0, -30, -40, 8.0), Sample(27, -26, -22, 11.0))

    // Walk 13's accuracy and wall clearances on an invented straight doorway.
    private val outdoor = Sample(0, -30, -30, 8.7)
    private val doorway = listOf(Sample(27, 3, -3, 10.94), Sample(28, 3, -2, 10.86), Sample(30, 4, 0, 10.16))
    private val inside = Sample(32, 5, 2, 8.7)

    private fun observing(strict: Boolean = false, inWindow: Boolean = true,
        areas: List<SilenceArea> = listOf(hall)) =
        AdaptiveObservation(areas.map { it.copy(requireStrongerEvidence = strict) }, 0).also {
            it.start(0, forceBurst = true)
            it.period(inWindow, 0)
        }

    private fun AdaptiveObservation.feed(sample: Sample) {
        val at = sample.seconds * 1_000L
        assertTrue(observe(PresenceFix(point(sample.x, sample.y), sample.accuracy, at), at))
    }

    private fun AdaptiveObservation.expectUnconfirmed(samples: List<Sample>, silent: Boolean) {
        for (sample in samples) {
            feed(sample)
            assertNull("unexpected confirmed arrival at ${sample.seconds} s", detector.arrival)
            assertEquals("silence at ${sample.seconds} s", silent, desired)
        }
    }

    @Test fun theFirstIndoorCentreAfterAMeasuredApproachSilencesWhateverItsUncertaintyOverlaps() {
        val observation = observing()
        observation.expectUnconfirmed(listOf(outdoor), silent = false)
        // Three metres across the wall with an 11 m radius: the 43 m walked since the outdoor reading is the evidence.
        observation.expectUnconfirmed(doorway + inside, silent = true)
        assertEquals(72_000L, observation.detector.tentativeUntil)

        // A passerby who brushes the doorway and turns back is released once a reading shows them walking away.
        observation.expectUnconfirmed(listOf(Sample(39, -12, 6, 6.0)), silent = true)
        observation.expectUnconfirmed(listOf(Sample(43, -19, 8, 6.0)), silent = false)
    }

    @Test fun anIndoorCentreNearTheWallNeedsARecentReadingOutside() {
        observing().expectUnconfirmed(doorway + inside, silent = false)
        // The outdoor reading is more than five minutes old by the time the centre crosses the wall.
        val lateDoorway = doorway.map { it.copy(seconds = it.seconds + 274) }
        observing().expectUnconfirmed(listOf(outdoor) + lateDoorway + inside.copy(seconds = 306), silent = false)
    }

    @Test fun aCoarseReadingCannotStartSilence() {
        val observation = observing()
        observation.expectUnconfirmed(listOf(outdoor, doorway[0].copy(accuracy = 25.0), doorway[1].copy(accuracy = 35.0)),
            silent = false)
        observation.expectUnconfirmed(listOf(doorway[2], inside), silent = true)
    }

    @Test fun anImplausibleJumpCannotCompleteAWalkIn() {
        // The same steps inward, taken beside the doorway or 60 m along the wall after a one-second leap.
        for (y in listOf(0, 60)) {
            val observation = observing()
            observation.expectUnconfirmed(listOf(outdoor), silent = false)
            observation.expectUnconfirmed(listOf(doorway.first(), Sample(28, 3, y, 10.86), Sample(32, 8, y, 6.0),
                Sample(35, 14, y, 5.0)), silent = true)
            observation.feed(Sample(38, 18, y, 5.0))
            assertTrue(observation.desired)
            if (y == 0) assertEquals(AdaptiveVisitDetector.Arrival.WALKED_IN, observation.detector.arrival)
            else assertNull("a leap is no walk", observation.detector.arrival)
        }
    }

    @Test fun crossingACornerSurvivesOneAmbiguousOutsideFixAndReleasesImmediatelyWhenClearlyOutside() {
        val observation = observing()
        observation.expectUnconfirmed(approach, silent = false)
        observation.expectUnconfirmed(listOf(
            Sample(50, 1, 54, 9.0), Sample(53, 4, 62, 8.0), Sample(56, 7, 69, 7.0),
            Sample(58, 8, 73, 7.5),
        ), silent = true)
        // Two metres outside at y=77, then one metre back inside. Neither is a fresh exterior anchor.
        observation.expectUnconfirmed(listOf(Sample(61, 10, 77, 7.0), Sample(64, 8, 74, 7.0)), silent = true)
        observation.expectUnconfirmed(listOf(Sample(75, -26, 74, 6.0)), silent = false)
        // Silence was just lifted, so a centre one metre across the wall does not bring it back. One six metres in does.
        observation.expectUnconfirmed(listOf(Sample(88, 1, 70, 7.0)), silent = false)
        observation.expectUnconfirmed(listOf(Sample(91, 6, 66, 7.0)), silent = true)
    }

    @Test fun improvingAccuracyOnAParallelTrackDoesNotConfirmTheTemporaryVisit() {
        val observation = observing()
        observation.expectUnconfirmed(approach, silent = false)
        observation.expectUnconfirmed(listOf(
            Sample(50, 8, 0, 9.5), Sample(52, 8, 4, 8.5), Sample(54, 8, 8, 7.0),
            Sample(56, 8, 12, 6.5), Sample(58, 8, 16, 6.0), Sample(60, 8, 20, 5.0),
            Sample(62, 8, 24, 4.5), Sample(64, 8, 28, 4.0),
        ), silent = true)
        // Stepping back out beside the wall keeps silence. Walking away from it lifts it.
        observation.expectUnconfirmed(listOf(Sample(66, -2, 31, 6.0), Sample(70, -3, 38, 6.0)), silent = true)
        observation.expectUnconfirmed(listOf(Sample(74, -17, 45, 6.0)), silent = false)
    }

    private val narrow = SilenceArea("narrow", 1, listOf(SilencePolygon(listOf(
        point(0, -120), point(10, -120), point(10, 120), point(0, 120),
    ))))

    @Test fun aSparseApproachAndOneAmbiguousReversalStillConfirmASeatedVisitor() {
        val observation = observing(areas = listOf(narrow))
        observation.expectUnconfirmed(approach, silent = false)
        observation.expectUnconfirmed(listOf(Sample(50, 2, 0, 7.0), Sample(52, -1, 0, 9.0)), silent = true)
        for (at in 54..82 step 2) {
            observation.feed(Sample(at, 5, 0, 8.0))
            assertTrue("silence at ${at}s", observation.desired)
        }
        assertEquals(narrow.id, observation.detector.confirmedAreaId)
        for (at in 112..412 step 30) {
            observation.feed(Sample(at, 5, 0, 8.0))
            assertTrue(observation.desired)
        }
    }

    @Test fun eachIndoorReadingKeepsTemporarySilenceForHalfAMinuteAndSlowOnesCanConfirmAStop() {
        val observation = observing(areas = listOf(narrow))
        observation.expectUnconfirmed(approach, silent = false)
        observation.expectUnconfirmed(listOf(Sample(50, 5, 0, 8.0), Sample(80, 5, 0, 8.0)), silent = true)
        observation.tick(109_999)
        assertTrue(observation.desired)
        observation.tick(110_000)
        assertFalse(observation.desired)
        observation.feed(Sample(110, 5, 0, 8.0))
        assertEquals(narrow.id, observation.detector.confirmedAreaId)
        assertTrue(observation.desired)
    }

    @Test fun aNewShallowStopAfterTemporarySilenceExpiresCannotBorrowAnOlderCrossing() {
        val observation = observing(areas = listOf(narrow))
        observation.expectUnconfirmed(approach, silent = false)
        observation.expectUnconfirmed(listOf(Sample(50, 5, 0, 8.0), Sample(80, 5, 1, 8.0)), true)
        // Temporary silence ended at 110 s. A stop elsewhere in the hall then has no crossing of its own.
        observation.expectUnconfirmed(listOf(Sample(130, 5, 30, 8.0), Sample(145, 5, 30, 8.0),
            Sample(160, 5, 30, 8.0)), false)
    }

    @Test fun aCrossingCannotConfirmAStopAfterAnImpossibleJump() {
        val observation = observing(areas = listOf(narrow))
        observation.expectUnconfirmed(approach, silent = false)
        observation.expectUnconfirmed(listOf(Sample(50, 5, 0, 8.0)), silent = true)
        // Two seconds later the readings are 98 m along the hall. One place or the other is wrong, so the walk
        // measured to the first says nothing about the second, and a minute there is too short to stand alone.
        val later = (52..100 step 2).map { Sample(it, 5, 98, 8.0) }
        for (sample in later) {
            observation.feed(sample)
            assertNull("unsupported stop at ${sample.seconds}s", observation.detector.arrival)
        }
        // Indoor readings keep temporary silence for half a minute each. They never confirm this stop.
        observation.tick(later.last().seconds * 1_000L + 30_000L)
        assertFalse(observation.desired)
    }

    @Test fun afterAnOutageTheCrossingIsForgottenAndAPhoneFoundWellIndoorsFourTimesIsStillAVisitor() {
        val observation = observing(areas = listOf(narrow))
        observation.expectUnconfirmed(approach, silent = false)
        observation.expectUnconfirmed(listOf(Sample(50, 5, 0, 8.0)), silent = true)
        // Eighty seconds without a reading end the temporary silence, and the stop it could have confirmed.
        observation.tick(129_000)
        assertFalse(observation.desired)
        // The same place, mid-hall, read again and again. No reading of a hall this narrow has its whole circle
        // indoors, but four of them twenty seconds apart agree.
        for (at in 130..168 step 2) {
            observation.feed(Sample(at, 5, 0, 8.0))
            assertNull("found indoors at $at s", observation.detector.arrival)
        }
        observation.feed(Sample(170, 5, 0, 8.0))
        assertEquals(AdaptiveVisitDetector.Arrival.INSIDE, observation.detector.arrival)
        assertTrue(observation.desired)
    }

    @Test fun aSamplingBurstEndingBeforeTheDoorPreservesAFreshExteriorAnchor() {
        val observation = observing()
        observation.expectUnconfirmed(listOf(Sample(95, -32, 0, 8.0), Sample(115, -19, 0, 7.0)), false)
        observation.tick(120_000)
        observation.expectUnconfirmed(listOf(Sample(126, 2, 0, 7.0)), true)
    }

    @Test fun overlappingCrossingsCannotCarryTemporarySilencePastItsLimit() {
        val other = SilenceArea("other", 1, listOf(SilencePolygon(listOf(
            point(-20, 0), point(20, 0), point(20, 120), point(-20, 120),
        ))))
        val observation = observing(areas = listOf(narrow, other))
        observation.expectUnconfirmed(listOf(Sample(0, -30, -50, 7.0)), false)
        observation.expectUnconfirmed(listOf(Sample(25, 1, -30, 7.0), Sample(43, 1, 2, 7.0),
            Sample(48, -8, 2, 6.0)), true)
        // Walking on inside the second area, 7 m from its wall, supports silence without confirming a visit.
        // When the first area's 45 seconds end at 70 s, the second carries silence on without a break.
        observation.expectUnconfirmed((53..170 step 9).mapIndexed { i, at -> Sample(at, -13, 10 + 8 * i, 6.0) }, true)
        // The limit still runs from the first crossing, at 25 s, and ends silence in both.
        assertEquals(175_000L, observation.detector.tentativeUntil)
        observation.tick(174_999)
        assertTrue(observation.desired)
        observation.tick(175_000)
        assertFalse(observation.desired)
        observation.expectUnconfirmed(listOf(Sample(179, -13, 118, 6.0)), false)
    }

    @Test fun readingsJustOutsideTheWallKeepTemporarySilenceUntilItsTimeLimit() {
        val observation = observing()
        observation.expectUnconfirmed(approach, silent = false)
        // One centre indoors, then a metre or two outside: a visitor at the door and indoor jitter look alike.
        // A coarse reading and one without accuracy among them change nothing.
        observation.expectUnconfirmed(listOf(Sample(50, 2, 0, 7.0), Sample(52, -1, 0, 9.0),
            Sample(68, -1, 0, 9.0), Sample(70, -1, 0, 60.0), Sample(73, -2, 0, 9.0)), true)
        val missingAccuracy = PresenceFix(point(0, 0), null, 75_000L)
        assertFalse(observation.observe(missingAccuracy, 75_000L))
        observation.expectUnconfirmed(listOf(Sample(78, -2, 0, 9.0), Sample(82, -2, 0, 9.0), Sample(94, -2, 0, 9.0)), true)
        observation.expectUnconfirmed(listOf(Sample(95, -2, 0, 9.0), Sample(99, -2, 0, 9.0)), false)
    }

    @Test fun noFurtherFixesExpireTemporarySilenceAndWeakInteriorReadingsCannotRearmIt() {
        val observation = observing()
        observation.expectUnconfirmed(approach, silent = false)
        observation.expectUnconfirmed(listOf(Sample(50, 1, 0, 9.0), Sample(55, 2, 7, 8.0)), silent = true)
        observation.tick(94_999)
        assertTrue(observation.desired)
        observation.tick(95_000)
        assertFalse(observation.desired)
        observation.expectUnconfirmed(listOf(Sample(99, 2, 13, 8.0), Sample(105, 4, 20, 7.0)), silent = false)
    }

    @Test fun silenceThatBeganAtTheWallLastsThroughASlowWalkToTheDoorWhichIsStillMeasuredAsAWalkIn() {
        val observation = observing()
        observation.expectUnconfirmed(listOf(approach.first()), silent = false)
        // Three metres outside after walking 27 m closer, then 22 m along the wall to the door, unseen for 35 seconds.
        observation.expectUnconfirmed(listOf(Sample(27, -3, -22, 11.0)), silent = true)
        assertEquals(72_000L, observation.detector.tentativeUntil)
        observation.expectUnconfirmed(listOf(Sample(62, 1, 0, 7.0)), silent = true)
        assertEquals("45 seconds from the first reading indoors", 107_000L, observation.detector.tentativeUntil)
        observation.expectUnconfirmed(listOf(Sample(65, 7, 4, 6.0), Sample(68, 12, 8, 5.0)), silent = true)
        observation.feed(Sample(71, 16, 12, 5.0))
        assertEquals(AdaptiveVisitDetector.Arrival.WALKED_IN, observation.detector.arrival)
        assertTrue(observation.desired)
    }

    @Test fun strictMosquesAndThePrePrayerObservationPeriodCannotStartTemporarySilence() {
        val track = approach + listOf(
            Sample(50, 1, 0, 9.0), Sample(52, 5, 4, 8.0), Sample(54, 9, 8, 8.0),
            Sample(56, 9, 12, 8.0), Sample(58, 8, 16, 7.5), Sample(60, 9, 20, 7.5),
            Sample(62, 9, 24, 7.5),
        )
        observing(strict = true).expectUnconfirmed(track, silent = false)
        observing(inWindow = false).expectUnconfirmed(track, silent = false)
    }

    @Test fun theWindowEndingCutsTemporarySilenceShort() {
        val observation = observing()
        observation.expectUnconfirmed(approach, silent = false)
        observation.expectUnconfirmed(listOf(Sample(50, 1, 0, 9.0)), silent = true)
        observation.period(false, 51_000)
        assertFalse(observation.desired)
    }
}
