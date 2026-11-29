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

class PavementVisitTest {
    // The west wall is x = 0; the pavement runs north/south at x = -5.
    private fun point(x: Int, y: Int) = GeoPoint(y / 110_574.0, x / 111_319.5)

    private fun rectangle(id: String, west: Int, east: Int, south: Int, north: Int) =
        SilenceArea(id, 1, listOf(SilencePolygon(listOf(
            point(west, south), point(east, south), point(east, north), point(west, north),
        ))))

    private val hall = rectangle("hall", 0, 100, -90, 90)

    private inner class Walk(areas: List<SilenceArea> = listOf(hall)) {
        val observation = AdaptiveObservation(areas, 0).also { it.start(0); it.period(true, 0) }
        var time = 0L
            private set

        fun fix(x: Int, y: Int, accuracy: Double = 8.0, seconds: Int = 5) {
            time += seconds * 1_000L
            assertTrue("rejected ($x,$y) at $time",
                observation.observe(PresenceFix(point(x, y), accuracy, time), time))
        }

        /** Silence starts 10 m from the wall and lasts 45 seconds at most. The pavement confirms nothing. */
        fun approachOnPavement(startY: Int = -40) {
            fix(-36, startY - 15)
            fix(-26, startY - 12)
            fix(-18, startY - 9)
            assertFalse(observation.desired)
            fix(-9, startY - 6)
            val until = time + 45_000L
            for (y in startY..0 step 8) {
                fix(-5, y)
                assertEquals("approaching on the pavement at y=$y", time < until, observation.desired)
                assertNull(observation.detector.arrival)
            }
        }

        fun enterAndPray() {
            fix(3, 0, 4.0)
            fix(11, 0, 4.0)
            fix(19, 0, 4.0)
            fix(25, 0, 4.0)
            repeat(4) { fix(25, 0, 4.0) }
            assertEquals(hall.id, observation.detector.confirmedAreaId)
            assertTrue(observation.desired)
            repeat(6) { fix(25, 0, 4.0, seconds = 55) }
            assertTrue("confirmed visit must survive ordinary indoor sampling", observation.desired)
        }

        fun reachDoor(y: Int = 0) {
            fix(17, y, 4.0, seconds = 30)
            fix(10, y, 4.0)
            fix(3, y, 4.0)
            assertTrue(observation.desired)
        }
    }

    @Test fun stoppingBesideTheWallAfterAnApproachIsSilencedOnceForFortyFiveSecondsAndNeverConfirmed() {
        // Walking up to the wall is taken for arriving. Someone who then stays outside it is not moving
        // away, so only the time limit lifts silence, and lingering there does not bring it back.
        for (x in listOf(-5, -2)) {
            val walk = Walk()
            for (from in listOf(-50, -40, -30, -20)) walk.fix(from, 0)
            assertFalse(walk.observation.desired)
            walk.fix(-9, 0)
            assertTrue("within ten metres of the wall after a measured approach", walk.observation.desired)
            val until = walk.time + 45_000L
            assertEquals(until, walk.observation.detector.tentativeUntil)
            repeat(40) {
                walk.fix(x, 0)
                assertNull("arrival $x m from the wall at ${walk.time}", walk.observation.detector.arrival)
                assertEquals("silence $x m from the wall at ${walk.time}", walk.time < until, walk.observation.desired)
            }
        }
    }

    @Test fun walkingAwayFromTheWallLiftsSilenceAndAMinutePassesBeforeAnApproachCountsAgain() {
        val walk = Walk()
        for (x in listOf(-40, -30, -20, -10, -6)) walk.fix(x, 0)
        assertTrue(walk.observation.desired)
        walk.fix(-12, 0)
        assertTrue("twelve metres out could still be someone at the door", walk.observation.desired)
        walk.fix(-18, 0)
        assertFalse("eighteen metres out and going", walk.observation.desired)
        val lifted = walk.time

        for (x in listOf(-30, -20, -9, -4)) walk.fix(x, 0)
        assertFalse("walking back up to the wall within the minute", walk.observation.desired)
        walk.fix(-30, 0, seconds = 15)
        walk.fix(-30, 0, seconds = 30)
        assertTrue(walk.time >= lifted + 60_000L)
        walk.fix(-20, 0)
        assertFalse(walk.observation.desired)
        walk.fix(-9, 0)
        assertTrue(walk.observation.desired)
    }

    @Test fun aVisitorWhoHasLeftIsNotTakenForArrivingWhenTheirWayHomePassesTheWallAgain() {
        val walk = Walk()
        walk.approachOnPavement()
        walk.enterAndPray()
        walk.reachDoor()
        walk.fix(-5, 0)
        walk.fix(-5, -8)
        assertFalse(walk.observation.desired)
        // Out to the street, along it for a minute and a half, then back beside the wall where the car is parked.
        for (x in listOf(-12, -20, -28)) walk.fix(x, -16)
        repeat(3) { walk.fix(-28, -30 - 10 * it, seconds = 30) }
        for (x in listOf(-18, -9, -4)) {
            walk.fix(x, -60)
            assertFalse("beside the wall again at ${walk.time}", walk.observation.desired)
        }
        // Coming back indoors is still an arrival.
        walk.fix(8, -60, 4.0)
        assertTrue(walk.observation.desired)
    }

    @Test fun beingNearTheWallWithoutHavingWalkedUpToItDoesNotSilence() {
        // Home, a shop or a parked car 5 m from the mosque: the readings wander but show no approach.
        val walk = Walk()
        for (step in 0 until 40) {
            walk.fix(-5 - step % 3, step % 4)
            assertFalse("at ${walk.time}", walk.observation.desired)
        }
        // Nor does walking along the wall at a steady 12 m.
        val along = Walk()
        for (y in -80..80 step 8) {
            along.fix(-12, y)
            assertFalse("12 m from the wall at y=$y", along.observation.desired)
        }
    }

    @Test fun shallowIndoorDwellCanConfirmAfterCrossingButAnIsolatedIndoorFixCannot() {
        // A 10 m-wide hall has nowhere to place an entire 7 m uncertainty radius.
        val narrow = rectangle("narrow", 0, 10, -30, 30)
        fun approach(walk: Walk) {
            for (x in listOf(-45, -35, -25, -17, -8)) walk.fix(x, 0, 7.0)
            assertNull(walk.observation.detector.arrival)
        }
        val visit = Walk(listOf(narrow))
        approach(visit)
        repeat(6) { visit.fix(5, 0, 7.0) }
        assertEquals(narrow.id, visit.observation.detector.confirmedAreaId)
        assertTrue(visit.observation.desired)

        // One reading well indoors, then readings two metres outside the wall. With a 7 m radius they do not
        // rule out that the visitor stayed, and a hall this narrow often reads that way. It is a visit.
        val atTheWall = Walk(listOf(narrow))
        approach(atTheWall)
        atTheWall.fix(5, 0, 7.0)
        repeat(4) {
            atTheWall.fix(-2, 0, 7.0)
            assertTrue("one ambiguous exterior centre cannot undo the recent crossing", atTheWall.observation.desired)
            assertNull(atTheWall.observation.detector.arrival)
        }
        atTheWall.fix(-2, 0, 7.0)
        assertEquals(AdaptiveVisitDetector.Arrival.EARLIER_PRECISE, atTheWall.observation.detector.arrival)
        assertTrue(atTheWall.observation.desired)

        // The same reading indoors, then readings six metres outside. Readings this accurate are believed.
        val passer = Walk(listOf(narrow))
        approach(passer)
        passer.fix(5, 0, 7.0)
        val until = passer.time + 45_000L
        repeat(13) {
            passer.fix(-6, 0, 7.0)
            assertNull("one stray point inside cannot authorize a stop outside", passer.observation.detector.arrival)
            assertEquals("silence at ${passer.time}", passer.time < until, passer.observation.desired)
        }

        val strict = Walk(listOf(narrow.copy(requireStrongerEvidence = true)))
        approach(strict)
        assertFalse("walking up to the wall is not enough here", strict.observation.desired)
        repeat(8) { strict.fix(5, 0, 7.0) }
        assertFalse("strict mode still requires stronger evidence", strict.observation.desired)
    }

    @Test fun walkingOutOntoThePavementReleasesOnTheSecondReadingOutsideEvenWithinTheGpsRadius() {
        // The visitor may have come this way, by another, or have been indoors when monitoring began.
        for (approach in listOf<(Walk) -> Unit>({ it.approachOnPavement() }, { it.approachOnPavement(startY = -80) }, {})) {
            val walk = Walk()
            approach(walk)
            walk.enterAndPray()
            walk.reachDoor()
            walk.fix(-5, 0)
            assertTrue("one exterior reading could be indoor drift", walk.observation.desired)
            walk.fix(-5, -8)
            assertFalse("walking on, 5 m from the wall with 8 m accuracy", walk.observation.desired)
            assertEquals(AdaptiveVisitDetector.Departure.WALKED_OUT, walk.observation.detector.departureOnLastFix)
            assertNull(walk.observation.detector.arrival)
        }
    }

    @Test fun aReleaseThatCannotBeUndoneWaitsForAThirdReadingOutside() {
        val walk = Walk()
        walk.approachOnPavement()
        walk.enterAndPray()
        walk.reachDoor()
        walk.observation.detector.pastScheduledEnd = true
        walk.fix(-5, 0)
        walk.fix(-5, -8)
        assertTrue(walk.observation.desired)
        walk.fix(-5, -16)
        assertFalse(walk.observation.desired)
        assertEquals(AdaptiveVisitDetector.Departure.WALKED_OUT, walk.observation.detector.departureOnLastFix)
    }

    @Test fun aReadingBackWhereTheVisitorWasUndoesTheRelease() {
        fun released(): Walk {
            val walk = Walk()
            walk.approachOnPavement()
            walk.enterAndPray()
            walk.reachDoor()
            walk.fix(-5, 0)
            walk.fix(-5, -8)
            assertFalse(walk.observation.desired)
            return walk
        }
        // Four metres indoors, beside the last indoor reading: too shallow to start silence afresh so soon.
        val atTheDoor = released()
        atTheDoor.fix(4, 2, 4.0)
        assertEquals(hall.id, atTheDoor.observation.detector.confirmedAreaId)
        assertTrue(atTheDoor.observation.desired)

        val atThePrayerPlace = released()
        atThePrayerPlace.fix(-5, -16)
        atThePrayerPlace.fix(22, 3, 4.0, seconds = 20)
        assertEquals(hall.id, atThePrayerPlace.observation.detector.confirmedAreaId)
        assertTrue(atThePrayerPlace.observation.desired)

        // The same shallow reading 30 m along the wall is nowhere the visitor has been.
        val elsewhere = released()
        elsewhere.fix(4, 30, 4.0)
        assertNull(elsewhere.observation.detector.arrival)
        assertFalse(elsewhere.observation.desired)

        // Two minutes on, a reading at the door is a new arrival like any other.
        val late = released()
        late.fix(-5, -16, seconds = 60)
        late.fix(4, 2, 4.0, seconds = 65)
        assertNull(late.observation.detector.arrival)
    }

    @Test fun oneReadingFarOutsideIsALeapAndNotAWalk() {
        val walk = Walk()
        walk.approachOnPavement()
        walk.enterAndPray()
        walk.reachDoor()
        walk.fix(-2, 0)
        walk.fix(-30, 0)
        assertTrue("28 m in five seconds", walk.observation.desired)
        walk.fix(3, 0, 4.0)
        assertTrue(walk.observation.desired)
        // Two readings that agree with each other, a walking stride apart, are a walk after all.
        walk.fix(-2, 0)
        walk.fix(-30, 0)
        walk.fix(-30, -6)
        assertFalse(walk.observation.desired)
    }

    @Test fun walkingToTheDoorAndTurningBackKeepsSilence() {
        val walk = Walk()
        walk.approachOnPavement()
        walk.enterAndPray()
        walk.reachDoor()
        for ((x, accuracy) in listOf(1 to 4.0, -1 to 8.0, 2 to 4.0, 10 to 4.0, 17 to 4.0, 25 to 4.0)) {
            walk.fix(x, 0, accuracy)
            assertTrue("at x=$x", walk.observation.desired)
        }
    }

    @Test fun aCoarseOrLateReadingCannotBeTheOneThatReleases() {
        val coarse = Walk()
        coarse.approachOnPavement()
        coarse.enterAndPray()
        coarse.reachDoor()
        coarse.fix(-5, 0)
        coarse.fix(-5, -8, accuracy = 25.0)
        assertTrue("a 25 m radius measures no walk", coarse.observation.desired)
        coarse.fix(-5, -16)
        assertFalse(coarse.observation.desired)

        val late = Walk()
        late.approachOnPavement()
        late.enterAndPray()
        late.reachDoor()
        late.fix(-5, 0)
        val at = late.time + 5_000L
        assertTrue(late.observation.observe(PresenceFix(point(-5, -8), 8.0, at), at + 6_000L))
        assertTrue("delivered six seconds late, the visitor may be anywhere by now", late.observation.desired)
    }

    @Test fun stoppingForShoesOutsideTheDoorReleasesAsSoonAsTheWalkResumes() {
        val walk = Walk()
        walk.approachOnPavement()
        walk.enterAndPray()
        walk.reachDoor()
        // Three metres outside with 8 m accuracy says too little, however long it lasts.
        repeat(8) {
            walk.fix(-3, it % 2)
            assertTrue("standing just outside the door", walk.observation.desired)
        }
        walk.fix(-5, -6)
        assertFalse(walk.observation.desired)
        assertEquals(AdaptiveVisitDetector.Departure.WALKED_OUT, walk.observation.detector.departureOnLastFix)
    }

    private fun confirmedNarrowVisit(): Walk {
        val walk = Walk(listOf(rectangle("narrow", 0, 10, -90, 90)))
        walk.approachOnPavement(startY = -32)
        repeat(7) { walk.fix(5, 0, 7.0) }
        assertEquals(AdaptiveVisitDetector.Arrival.EDGE, walk.observation.detector.arrival)
        return walk
    }

    @Test fun shallowVisitInANarrowHallCanReturnToItsPavement() {
        val walk = confirmedNarrowVisit()
        repeat(6) { walk.fix(5, 0, 7.0, seconds = 55) }
        assertTrue(walk.observation.desired)

        for (y in 0 downTo -24 step 6) {
            walk.fix(5, y, 7.0)
            assertTrue("walking south inside the same narrow hall", walk.observation.desired)
        }
        walk.fix(-5, -24)
        assertTrue("an isolated exterior fix in the indoor walk", walk.observation.desired)
        for (y in -24..0 step 6) {
            walk.fix(5, y, 7.0)
            assertTrue("walking back to the door inside", walk.observation.desired)
        }
        // Readings of a hall this narrow land on its pavement while the visitor is indoors. Only one that
        // clears the wall by its whole accuracy radius counts as outside.
        walk.fix(-5, 0)
        for (y in -8 downTo -40 step 8) {
            walk.fix(-5, y)
            assertTrue("5 m from the wall with 8 m accuracy", walk.observation.desired)
        }
        walk.fix(-12, -40)
        assertFalse("clear of the wall by more than the accuracy radius", walk.observation.desired)
        assertEquals(AdaptiveVisitDetector.Departure.WALKED_OUT, walk.observation.detector.departureOnLastFix)
    }

    @Test fun oneShallowIndoorFixAfterLosingTheIndoorReferenceCannotAuthorizeAnExit() {
        val walk = confirmedNarrowVisit()
        repeat(3) { walk.fix(1, 0, 8.0, seconds = 45) }
        walk.fix(5, 0, 7.0)
        assertTrue(walk.observation.desired)
        for (y in 0 downTo -32 step 8) {
            walk.fix(-5, y)
            assertTrue("fresh shallow indoor support needs corroboration", walk.observation.desired)
        }
    }

    @Test fun aBalancedFixCanRediscoverThePavementAfterMissingTheDoorway() {
        val walk = Walk()
        walk.approachOnPavement(startY = -80)
        walk.enterAndPray()
        assertEquals(AdaptiveObservation.Sampling.BALANCED, walk.observation.sampling)
        // The visitor is already 24 m along the familiar path by the first exterior fix.
        walk.fix(-5, -24, seconds = 50)
        assertTrue(walk.observation.desired)
        assertEquals(AdaptiveObservation.Sampling.PRECISE, walk.observation.sampling)
        for (y in -32 downTo -56 step 8) walk.fix(-5, y)
        assertFalse("the missed doorway does not strand the phone in silent mode", walk.observation.desired)
    }

    @Test fun afterAnImplausibleJumpOnlyThreeReadingsWalkingOutsideRelease() {
        val walk = Walk()
        walk.approachOnPavement(startY = -80)
        walk.enterAndPray()
        // Indoors in another wing, and one second later on the pavement 112 m away: one of the two is wrong.
        walk.fix(75, 55, 4.0, seconds = 60)
        walk.fix(-5, -24, seconds = 1)
        walk.fix(-5, -32)
        assertTrue("the crossing was not seen", walk.observation.desired)
        walk.fix(-5, -40)
        assertFalse("three readings in a row walking away from where the visitor prayed", walk.observation.desired)
    }

    @Test fun indoorParallelWalkAndAlternatingWallJitterDoNotBecomeDepartures() {
        val walk = Walk()
        walk.approachOnPavement()
        walk.enterAndPray()
        walk.reachDoor()
        for (y in 0 downTo -40 step 8) {
            walk.fix(4, y)
            assertTrue("walking along the inside wall", walk.observation.desired)
        }
        for (y in -40..0 step 8) {
            walk.fix(-5, y)
            walk.fix(3, y)
            assertTrue("a return inside interrupts the exterior sequence", walk.observation.desired)
        }
    }

    @Test fun standingAtTheDoorWithReadingsJustOutsideIsNotAWalkOut() {
        val walk = Walk()
        walk.approachOnPavement()
        walk.enterAndPray()
        walk.reachDoor()
        for (y in listOf(0, -2, 0, -2, -1, -3, -1, 0, -2)) {
            walk.fix(-5, y)
            assertTrue("uncertain stationary location at the doorway", walk.observation.desired)
        }
    }

    @Test fun sightingsOfThePavementAcrossALongGapAreNotAWalkAndFallBackToStandingClearOfTheWall() {
        val walk = Walk()
        walk.approachOnPavement()
        walk.enterAndPray()
        walk.reachDoor()
        walk.fix(-5, 0)
        walk.fix(-5, -32, seconds = 95)
        walk.fix(-5, -40)
        walk.fix(-5, -48)
        assertTrue("the indoor readings this walk would be measured from are too old by now",
            walk.observation.desired)
        // Twenty-five metres from the wall for twenty seconds is a departure however the visitor got there.
        walk.fix(-25, -48, 6.0, seconds = 15)
        walk.fix(-25, -48, 6.0, seconds = 10)
        assertTrue(walk.observation.desired)
        walk.fix(-25, -48, 6.0, seconds = 10)
        assertFalse(walk.observation.desired)
        assertEquals(AdaptiveVisitDetector.Departure.CLEAR_OUTSIDE, walk.observation.detector.departureOnLastFix)
    }

    @Test fun returningIntoAnotherEnabledAreaDoesNotReleaseTheVisit() {
        val adjacent = rectangle("adjacent", -40, -6, -44, 4)
        val walk = Walk(listOf(hall, adjacent))
        walk.approachOnPavement()
        walk.enterAndPray()
        walk.reachDoor()
        for (y in 0 downTo -40 step 8) {
            walk.fix(-7, y)
            assertTrue("another enabled mosque covers the returning track", walk.observation.desired)
        }
    }
}
