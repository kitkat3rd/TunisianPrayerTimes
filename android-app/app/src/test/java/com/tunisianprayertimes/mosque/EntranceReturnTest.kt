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
import org.junit.Assert.assertTrue
import org.junit.Test

class EntranceReturnTest {
    // Invented metre grid. The observed entrance is halfway along the x = 0 wall.
    private fun point(x: Int, y: Int) = GeoPoint(y / 110_574.0, x / 111_319.5)

    private val hall = SilenceArea("hall", 1, listOf(SilencePolygon(listOf(
        point(0, -100), point(110, -100), point(110, 100), point(0, 100),
    ))))

    private inner class Visit(areas: List<SilenceArea> = listOf(hall)) {
        val observation = AdaptiveObservation(areas, 0).apply {
            period(true, 0)
            start(0)
        }
        private var at = 0L

        fun fix(x: Int, y: Int = 0, after: Long = 5_000, accuracy: Double? = 6.0, delay: Long = 0) {
            at += after
            val accepted = observation.observe(PresenceFix(point(x, y), accuracy, at), at + delay)
            assertEquals("delivery at ${at}ms", accuracy != null, accepted)
        }

        fun enterAndStop(minutes: Int = 10, seat: Int = 65) {
            fix(-35)
            fix(-24, after = 10_000, accuracy = 11.0)
            for (x in listOf(2, 8, 13, 18)) fix(x)
            assertEquals(hall.id, observation.detector.confirmedAreaId)
            fix(seat, after = 30_000)
            repeat(2 * minutes) { fix(seat, after = 30_000) }
            assertTrue(observation.desired)
        }

        fun approachDoor(y: Int = 0) {
            fix(35, y / 2, after = 30_000)
            fix(16, y, after = 18_000)
            assertTrue(observation.desired)
        }

        fun poorIndoorReadings(x: Int = 65) {
            // Each update arrives on time. None is accurate enough to establish a stop.
            for (accuracy in listOf(20.0, 199.0, 41.0, 21.0, 21.0, 108.0)) {
                fix(x, after = 30_000, accuracy = accuracy)
                assertTrue(observation.desired)
            }
        }

        fun recoverAtSeat() {
            fix(65, after = 30_000, accuracy = 11.6)
            fix(64, after = 5_000, accuracy = 11.6)
            fix(63, after = 30_000, accuracy = 14.4)
        }

        fun reachDoorWithOverlappingAccuracy() {
            fix(64, after = 30_000, accuracy = 27.0)
            fix(56, after = 27_000, accuracy = 9.4)
            fix(10, after = 27_000, accuracy = 10.7)
            assertTrue(observation.desired)
        }
    }

    private fun returningVisit() = Visit().apply {
        enterAndStop()
        approachDoor()
    }

    @Test fun aSustainedStayAndReturnToTheObservedDoorReleaseAfterTwoOutwardFixes() {
        val visit = returningVisit()
        // The indoor precision probe has expired. The first circle clears the wall by only 1 m.
        visit.fix(-8, after = 18_000, accuracy = 7.0)
        assertTrue(visit.observation.desired)
        assertEquals(Sampling.PRECISE, visit.observation.sampling)
        visit.fix(-9, after = 350, accuracy = 7.0)
        assertTrue("callbacks a fraction of a second apart cannot corroborate exit", visit.observation.desired)
        visit.fix(-12, after = 2_650, accuracy = 7.0)
        assertFalse(visit.observation.desired)
        assertEquals(Departure.ENTRANCE_RETURN, visit.observation.detector.departureOnLastFix)
    }

    @Test fun aKnownStaySurvivesPoorClusteredReadingsAndAWellMeasuredReturnCanReachAnUncertainDoorway() {
        val visit = Visit()
        visit.enterAndStop()
        visit.poorIndoorReadings()
        visit.recoverAtSeat()
        visit.reachDoorWithOverlappingAccuracy()
        assertEquals(Sampling.PRECISE, visit.observation.sampling)
        visit.fix(-11, after = 27_000, accuracy = 7.5)
        assertTrue(visit.observation.desired)
        visit.fix(-15, after = 2_700, accuracy = 7.5)
        assertEquals(Departure.ENTRANCE_RETURN, visit.observation.detector.departureOnLastFix)
        assertFalse(visit.observation.desired)
    }

    @Test fun theRequestedPrecisionFixesCanFollowTheSameApproachToTheDoor() {
        val visit = Visit()
        visit.enterAndStop()
        visit.poorIndoorReadings()
        visit.recoverAtSeat()
        visit.reachDoorWithOverlappingAccuracy()
        visit.fix(9, after = 2_000, accuracy = 10.5)
        visit.fix(7, after = 2_000, accuracy = 9.8)
        visit.fix(4, after = 2_000, accuracy = 8.5)
        visit.fix(-2, after = 4_000, accuracy = 7.5)
        assertTrue(visit.observation.desired)
        visit.fix(-11, after = 6_000, accuracy = 7.5)
        assertTrue(visit.observation.desired)
        visit.fix(-15, after = 2_700, accuracy = 7.5)
        assertEquals(Departure.ENTRANCE_RETURN, visit.observation.detector.departureOnLastFix)
    }

    @Test fun anUncertainDoorwayFixNeedsARecentAccurateIndoorObservationOfTheApproach() {
        val visit = Visit()
        visit.enterAndStop()
        visit.fix(56, after = 27_000, accuracy = 27.0)
        visit.fix(10, after = 27_000, accuracy = 10.7)
        visit.fix(-11, after = 27_000, accuracy = 7.5)
        visit.fix(-15, after = 2_700, accuracy = 7.5)
        assertTrue(visit.observation.desired)
    }

    private fun approachObservedCorner() = Visit().apply {
        // The entrance is 3 m south of the northwest corner on the west wall.
        fix(-35, 97, accuracy = 4.0)
        fix(-18, 97, after = 8_000, accuracy = 4.0)
        fix(2, 97, after = 8_000, accuracy = 4.0)
        fix(8, 88, accuracy = 4.0)
        fix(15, 80, accuracy = 4.0)
        assertEquals(hall.id, observation.detector.confirmedAreaId)
        fix(48, 50, after = 30_000)
        repeat(20) { fix(48, 50, after = 30_000) }
        fix(24, 78, after = 27_000)
        fix(8, 89, after = 18_000)
        assertTrue(observation.desired)
    }

    @Test fun crossingTheAdjacentSideAtTheEntranceCornerNeedsAThirdOutwardReading() {
        val visit = approachObservedCorner()
        visit.fix(5, 108, after = 14_000, accuracy = 4.0) // Crosses the north wall near x=6 m.
        visit.fix(5, 113, after = 3_000, accuracy = 4.0)
        assertTrue(visit.observation.desired)
        visit.fix(5, 118, after = 5_500, accuracy = 4.0)
        assertFalse(visit.observation.desired)

        val sparse = approachObservedCorner()
        sparse.fix(5, 108, after = 14_000, accuracy = 4.0)
        sparse.fix(5, 118, after = 8_500, accuracy = 4.0)
        assertTrue("two good fixes suffice only for an unambiguous same-wall return", sparse.observation.desired)
    }

    @Test fun lingeringJustOutsideTheEntranceCornerCannotLiftSilenceEarly() {
        val visit = approachObservedCorner()
        visit.fix(5, 108, after = 14_000, accuracy = 4.0)
        visit.fix(5, 111, after = 4_000, accuracy = 4.0)
        visit.fix(5, 112, after = 4_500, accuracy = 4.0) // Only 4 m farther out, within combined uncertainty.
        assertTrue(visit.observation.desired)
        visit.fix(7, 97, after = 6_000, accuracy = 4.0)
        assertTrue(visit.observation.desired)
    }

    @Test fun aSingleOutwardJumpAmongStationaryCornerReadingsCannotCompleteDeparture() {
        for (middle in listOf(108, 118)) {
            val visit = approachObservedCorner()
            visit.fix(5, 108, after = 14_000, accuracy = 4.0)
            visit.fix(5, middle, after = 4_000, accuracy = 4.0)
            visit.fix(5, 118, after = 4_500, accuracy = 4.0)
            assertTrue(visit.observation.desired)
        }
    }

    private fun nearCornerAt85SecondsFromSeat() = approachObservedCorner().apply {
        fix(7, 90, after = 40_000, accuracy = 4.0) // The two preceding indoor intervals were 27 s and 18 s.
    }

    @Test fun aCornerExitThatStartsWithinTwoMinutesCanFinishJustAfterTheWalkDeadline() {
        val visit = nearCornerAt85SecondsFromSeat()
        visit.fix(5, 108, after = 31_000, accuracy = 4.0) // 116 s since last fix at the seat.
        visit.fix(5, 113, after = 5_000, accuracy = 4.0)
        assertTrue(visit.observation.desired)
        visit.fix(5, 118, after = 5_000, accuracy = 4.0) // Third exterior fix at 126 s.
        assertEquals(Departure.ENTRANCE_CORNER, visit.observation.detector.departureOnLastFix)
        assertFalse(visit.observation.desired)
    }

    @Test fun lateOrInterruptedExteriorEvidenceCannotExtendTheWalkDeadline() {
        val late = nearCornerAt85SecondsFromSeat()
        late.fix(5, 108, after = 37_000, accuracy = 4.0) // First fully exterior reading at 122 s.
        late.fix(5, 113, after = 5_000, accuracy = 4.0)
        late.fix(5, 118, after = 5_000, accuracy = 4.0)
        assertTrue(late.observation.desired)

        val interrupted = nearCornerAt85SecondsFromSeat()
        interrupted.fix(5, 108, after = 31_000, accuracy = 4.0)
        interrupted.fix(5, 102, after = 3_000, accuracy = 4.0) // Circle overlaps wall at 119 s.
        interrupted.fix(5, 108, after = 3_000, accuracy = 4.0)
        interrupted.fix(5, 113, after = 5_000, accuracy = 4.0)
        interrupted.fix(5, 118, after = 5_000, accuracy = 4.0)
        assertTrue(interrupted.observation.desired)
    }

    @Test fun aLongLocationOutageOrDisplacedReadingsCannotCarryTheOldStayForward() {
        for (displaced in listOf(false, true)) {
            val visit = Visit()
            visit.enterAndStop()
            if (displaced) visit.poorIndoorReadings(x = 24)
            else visit.fix(65, after = 180_000)
            visit.recoverAtSeat()
            visit.approachDoor()
            visit.fix(-11, after = 18_000, accuracy = 7.5)
            visit.fix(-15, after = 2_700, accuracy = 7.5)
            assertTrue("fast release after displaced readings=$displaced", visit.observation.desired)
        }
    }

    @Test fun poorClusteredReadingsCannotEarnAStayForABriefVisitor() {
        val visit = Visit()
        visit.enterAndStop(minutes = 1)
        visit.poorIndoorReadings()
        visit.recoverAtSeat()
        visit.approachDoor()
        visit.fix(-11, after = 18_000, accuracy = 7.5)
        visit.fix(-15, after = 2_700, accuracy = 7.5)
        assertTrue(visit.observation.desired)
    }

    @Test fun poorReadingsNeedTimelyAccurateRevalidationAtTheStoppingPlace() {
        for (expired in listOf(false, true)) {
            val visit = Visit()
            visit.enterAndStop()
            visit.poorIndoorReadings()
            if (expired) {
                // Nine minutes without an accurate reading at the seat exceeds the bridge.
                repeat(2) { visit.poorIndoorReadings() }
                visit.recoverAtSeat()
            }
            // With no return to the seat, the first accurate indoor fix is already moving to the door.
            visit.approachDoor()
            visit.fix(-11, after = 18_000, accuracy = 7.5)
            visit.fix(-15, after = 2_700, accuracy = 7.5)
            assertTrue("old seat used after expired=$expired", visit.observation.desired)
        }
    }

    @Test fun aRecoveredStayAndAnUncertainDoorwayDoNotReleaseOnAReversalOrADifferentDoor() {
        for (otherDoor in listOf(false, true)) {
            val visit = Visit()
            visit.enterAndStop()
            visit.poorIndoorReadings()
            visit.recoverAtSeat()
            visit.reachDoorWithOverlappingAccuracy()
            val y = if (otherDoor) 45 else 0
            visit.fix(-11, y, after = 27_000, accuracy = 7.5)
            assertTrue(visit.observation.desired)
            if (otherDoor) visit.fix(-15, y, after = 2_700, accuracy = 7.5)
            else {
                visit.fix(-8, after = 2_700, accuracy = 7.5)
                visit.fix(5, after = 4_000)
            }
            assertTrue("early release with otherDoor=$otherDoor", visit.observation.desired)
        }
    }

    @Test fun walkingToTheDoorAndTurningBackKeepsSilence() {
        val visit = returningVisit()
        visit.fix(3, after = 9_000)
        visit.fix(-9)
        assertTrue(visit.observation.desired)
        visit.fix(-7, after = 3_000) // Still outside the accuracy circle but turning inward.
        assertTrue(visit.observation.desired)
        visit.fix(2)
        visit.fix(12)
        assertEquals(hall.id, visit.observation.detector.confirmedAreaId)
        assertTrue(visit.observation.desired)
    }

    @Test fun worseningAccuracyOrLateDeliveryCannotCompleteTheFastExit() {
        val uncertain = returningVisit()
        uncertain.fix(-9, accuracy = 3.0)
        uncertain.fix(-12, after = 3_000, accuracy = 9.0)
        assertTrue(uncertain.observation.desired)

        val delayed = returningVisit()
        delayed.fix(-9)
        delayed.fix(-14, after = 3_000, delay = 8_000)
        assertTrue(delayed.observation.desired)
    }

    @Test fun stoppingOnTheWayToTheDoorEndsThePrecisionCheckOnTimeAndKeepsSilence() {
        val visit = Visit()
        visit.enterAndStop()
        assertEquals(Sampling.BALANCED, visit.observation.sampling)
        visit.fix(24, after = 30_000)
        val end = requireNotNull(visit.observation.requestEnd)
        assertEquals(Sampling.PRECISE, visit.observation.sampling)
        repeat(5) {
            visit.fix(24)
            assertEquals(end, visit.observation.requestEnd)
            assertEquals(Sampling.PRECISE, visit.observation.sampling)
            assertTrue(visit.observation.desired)
        }
        // At 30 s the burst ends. Repeated positions at the same indoor spot do not renew it.
        repeat(30) {
            visit.fix(24)
            assertEquals(Sampling.BALANCED, visit.observation.sampling)
            assertTrue(visit.observation.desired)
        }
        visit.fix(-9, after = 30_000)
        visit.fix(-14, after = 3_000)
        assertTrue("the old route cannot lend its early exit to a later departure", visit.observation.desired)
    }

    @Test fun anotherDoorAlongTheSameWallKeepsTheOrdinaryDepartureCheck() {
        val visit = Visit()
        visit.enterAndStop()
        visit.approachDoor(y = 55)
        visit.fix(-9, y = 55, after = 18_000)
        visit.fix(-14, y = 55, after = 3_000)
        assertTrue(visit.observation.desired)
    }

    @Test fun aLongStayAloneCannotReplaceAnObservedReturnTowardTheEntrance() {
        val visit = Visit()
        visit.enterAndStop()
        visit.fix(-9, after = 30_000) // A balanced interval could miss the entire indoor walk.
        visit.fix(-14, after = 3_000)
        assertTrue(visit.observation.desired)
    }

    @Test fun shuttlingAcrossTheHallCannotQualifyAsAStationaryStay() {
        val visit = Visit()
        visit.enterAndStop(minutes = 0)
        // The visitor revisits the same indoor spot every minute but walks away between visits.
        repeat(6) {
            visit.fix(20, after = 30_000)
            visit.fix(65, after = 30_000)
        }
        visit.approachDoor()
        visit.fix(-9, after = 18_000)
        visit.fix(-14, after = 3_000)
        assertTrue(visit.observation.desired)
    }

    @Test fun bothExteriorReadingsMustClearOtherSavedAreasToo() {
        val annex = SilenceArea("annex", 1, listOf(SilencePolygon(listOf(
            point(-18, 4), point(-6, 4), point(-6, 15), point(-18, 15),
        ))))
        val visit = Visit(listOf(hall, annex))
        visit.enterAndStop()
        visit.approachDoor()
        visit.fix(-9, after = 18_000)
        visit.fix(-14, after = 3_000)
        assertTrue("both 6 m accuracy circles overlap the annex", visit.observation.desired)
    }

    @Test fun aShortStopOrASeatCloseToTheDoorCannotAuthorizeTheQuickExit() {
        val short = Visit()
        short.enterAndStop(minutes = 1)
        short.approachDoor()
        short.fix(-9, after = 18_000)
        short.fix(-14, after = 3_000)
        assertTrue(short.observation.desired)

        val close = Visit()
        close.enterAndStop(seat = 14)
        close.fix(10, after = 30_000)
        close.fix(-9, after = 18_000)
        close.fix(-14, after = 3_000)
        assertTrue(close.observation.desired)
    }

    @Test fun aGapCannotCorroborateTheFirstExteriorReading() {
        val visit = returningVisit()
        visit.fix(-9, after = 18_000)
        visit.fix(-14, after = 13_000)
        assertTrue(visit.observation.desired)
    }

    @Test fun anUnusableOrBoundaryStraddlingFixBreaksTheExteriorPair() {
        for ((x, uncertainty) in listOf(-11 to null, -35 to 32.0, -5 to 7.0)) {
            val visit = returningVisit()
            visit.fix(-9, after = 18_000)
            visit.fix(x, after = 2_000, accuracy = uncertainty)
            visit.fix(-14, after = 2_000)
            assertTrue("intervening x=$x with accuracy $uncertainty", visit.observation.desired)
        }
    }
}
