package com.tunisianprayertimes.mosque

import com.tunisianprayertimes.mosque.presence.AdaptiveObservation
import com.tunisianprayertimes.mosque.presence.AdaptiveVisitDetector
import com.tunisianprayertimes.mosque.presence.GeoPoint
import com.tunisianprayertimes.mosque.presence.PresenceFix
import com.tunisianprayertimes.mosque.presence.SilenceArea
import com.tunisianprayertimes.mosque.presence.SilencePolygon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Indoors a phone seldom knows where it is. Its readings grow vague, or land beside a wall, or across the street.
 * None of that is a sign of leaving. Once a visitor has been seen walking in, only readings that rule out their
 * still being there may end the silence.
 */
class MosqueUncertainReadingsTest {
    private fun point(x: Double, y: Double) = GeoPoint(y / 110_574.28, x / 111_319.49)

    private class Sample(val x: Double, val y: Double, val accuracy: Double)

    /** The west wall is x = 0. The door is in it at y = 0, and the street runs along it. */
    private fun hall(depth: Double, halfWidth: Double) = SilenceArea("hall", 1, listOf(SilencePolygon(listOf(
        point(0.0, -halfWidth), point(depth, -halfWidth), point(depth, halfWidth), point(0.0, halfWidth)))))

    private val large = hall(40.0, 30.0)
    private val small = hall(12.0, 10.0)

    /** One reading a second, offered to the engine the way the location service would deliver them. */
    private inner class Visit(private val area: SilenceArea, private val opens: Int = 0) {
        val samples = mutableListOf<Sample>()
        /** One step a second while the visitor walks, which the replay turns into the motion sensor firing. */
        private val steps = mutableListOf<Long>()
        var crossed = 0
            private set
        var leaving = 0
            private set
        private val seconds get() = samples.size

        private fun jitter(second: Int) = ((second * 7) % 5 - 2) * 0.4
        private fun scatter(second: Int, spread: Double) = ((second * 13) % 9 - 4) / 4.0 * spread

        fun rest(x: Double, forSeconds: Int) = readings(x, forSeconds, 6.0)

        fun walkIn(to: Double, accuracy: Double = 5.0, from: Double = -45.0) = apply {
            var x = from
            while (x < to) {
                if (x >= 0 && crossed == 0) crossed = seconds
                steps += seconds * 1_000L + 500
                samples += Sample(x, jitter(seconds), accuracy)
                x += 1.2
            }
        }

        /** Readings centred on [x], [spread] metres either way, claiming [accuracy]. */
        fun readings(x: Double, forSeconds: Int, accuracy: Double = 5.0, spread: Double = 0.0) = apply {
            repeat(forSeconds) {
                samples += Sample(x + jitter(seconds) + scatter(seconds, spread), jitter(seconds + 2) + scatter(seconds + 3, spread), accuracy)
            }
        }

        fun walkOut(from: Double) = apply {
            leaving = seconds
            var x = from
            while (x > -60) {
                x -= 1.2
                steps += seconds * 1_000L + 500
                samples += Sample(x, jitter(seconds), 5.0)
            }
        }

        /** With [motionSensor] the phone has one, and it fires after eight steps in eight seconds while armed. */
        fun replay(coarseBalanced: Boolean = false, geofences: List<Pair<Long, Int>> = emptyList(),
            motionSensor: Boolean = false): WalkReplay {
            val shape = area.polygons.single()
            val fixes = samples.mapIndexed { second, s ->
                val position = point(s.x, s.y)
                val distance = shape.boundaryDistance(position)
                RecordedWalk.Fix(second * 1_000L, position, s.accuracy, if (shape.contains(position)) -distance else distance)
            }
            val walk = RecordedWalk(0, area, fixes, if (motionSensor) steps else emptyList(), opens * 1_000L,
                Long.MAX_VALUE / 8, null, null)
            val sensor = { engine: AdaptiveObservation, at: Long -> engine.motion(at); Unit }.takeIf { motionSensor }
            return WalkReplay(walk, 27_000, sensor, geofences, coarseBalanced).run()
        }
    }

    private fun WalkReplay.describe() = changes.joinToString { "${it.at / 1000} s ${if (it.silent) "silent" else "audible"}" }

    /** Silent from five seconds after [from] until the visitor gets up to leave, and audible again afterwards. */
    private fun assertSilentThroughout(name: String, visit: Visit, replay: WalkReplay, from: Int = visit.crossed,
        released: Boolean = true) {
        assertEquals("$name: audible while indoors (${replay.describe()})", 0L,
            replay.audible((from + 5) * 1_000L, visit.leaving * 1_000L))
        if (released) {
            val last = replay.changes.last()
            assertFalse("$name: still silent at the end (${replay.describe()})", last.silent)
            assertTrue("$name: released before leaving (${replay.describe()})", last.at >= visit.leaving * 1_000L)
        }
    }

    @Test fun aVisitorSeatedBesideAWallStaysSilentThroughALongPrayer() {
        // Four metres from the far wall, where a 5 m reading can never have its whole circle indoors.
        for (accuracy in listOf(5.0, 12.0)) for (coarse in listOf(false, true)) {
            val visit = Visit(large).walkIn(36.0).readings(36.0, 1_800, accuracy).walkOut(36.0)
            val replay = visit.replay(coarse)
            assertSilentThroughout("radius $accuracy m, coarse $coarse", visit, replay, released = !coarse)
            if (!coarse) assertEquals(replay.describe(), 2, replay.changes.size)
        }
    }

    @Test fun vagueReadingsCentredOnTheVisitorKeepTheVisit() {
        // Mid-hall and confirmed. Then half an hour of readings that could be anywhere within 25, 50 or 150 m.
        for ((accuracy, spread) in listOf(25.0 to 6.0, 50.0 to 15.0, 150.0 to 40.0)) for (coarse in listOf(false, true)) {
            val visit = Visit(large).walkIn(20.0).readings(20.0, 120).readings(20.0, 1_800, accuracy, spread).walkOut(20.0)
            assertSilentThroughout("radius $accuracy m, coarse $coarse", visit, visit.replay(coarse), released = false)
        }
    }

    @Test fun inASmallHallReadingsWiderThanTheHallKeepTheVisit() {
        for (accuracy in listOf(8.0, 12.0, 20.0)) {
            val visit = Visit(small).walkIn(6.0).readings(6.0, 60).readings(6.0, 1_800, accuracy).walkOut(6.0)
            assertSilentThroughout("radius $accuracy m", visit, visit.replay())
        }
    }

    @Test fun aVisitConfirmedBeforeSilenceOpensIsSilencedWhenItOpens() {
        // The visitor arrives during the lead time. Five minutes later the silence period opens on them seated
        // beside the far wall, mid-hall, or just inside the door.
        for (seat in listOf(36.0, 33.0, 20.0, 4.0)) for (accuracy in listOf(5.0, 12.0)) {
            val visit = Visit(large, opens = 300).walkIn(seat).readings(seat, 60).readings(seat, 840, accuracy).walkOut(seat)
            val replay = visit.replay()
            val name = "seated at $seat m, radius $accuracy m"
            assertTrue("$name: silent before the period opened (${replay.describe()})", replay.changes.first().at >= 300_000L)
            assertSilentThroughout(name, visit, replay, from = 300)
        }
    }

    @Test fun aWalkInThatFallsBetweenTwoLooksIsSilencedByTheNextOne() {
        // Balanced readings too coarse to show a walk, and no motion sensor, leave one precise look every two
        // minutes. The visitor is 80 m away at one look and seated at the next, beside a wall or in a small hall,
        // where no reading has its whole circle indoors. Having been outside minutes ago is what shows they walked in.
        for ((hall, seats) in listOf(large to listOf(36.0, 5.0), small to listOf(6.0, 4.0))) for (seat in seats)
            for (rest in listOf(300, 330, 360, 390)) {
                val visit = Visit(hall).rest(-80.0, rest).walkIn(seat, from = -80.0).readings(seat, 900).walkOut(seat)
                val replay = visit.replay(coarseBalanced = true, geofences = listOf(14_000L to 1, 75_000L to 4))
                val name = "seated at $seat m after setting out at $rest s"
                val silenced = replay.changes.firstOrNull { it.silent }?.at
                assertTrue("$name: never silenced", silenced != null)
                val wait = requireNotNull(silenced) - visit.crossed * 1_000L
                assertTrue("$name: silenced $wait ms after the wall", wait <= 150_000L)
                assertEquals("$name: audible again while indoors (${replay.describe()})", 0L,
                    replay.audible(silenced, visit.leaving * 1_000L))
            }
    }

    @Test fun aPhoneAlreadyIndoorsWhenMonitoringStartsIsFoundWithinAboutAMinute() {
        // Early for Friday prayer, or staying on between two prayers: nobody saw this visitor walk in. Beside a wall
        // or in a small hall no reading is sure, however good. During the hours of prayer it is enough that the
        // phone's best guess stays inside the mosque.
        for ((hall, seat, accuracy) in listOf(Triple(large, 36.0, 5.0), Triple(large, 36.0, 12.0), Triple(large, 36.0, 25.0),
            Triple(large, 33.0, 18.0), Triple(large, 5.0, 8.0), Triple(large, 3.0, 12.0), Triple(large, 3.0, 18.0),
            Triple(small, 6.0, 5.0), Triple(small, 6.0, 18.0), Triple(small, 6.0, 25.0), Triple(small, 4.0, 12.0)))
            for (coarse in listOf(false, true)) {
            val visit = Visit(hall).readings(seat, 1_200, accuracy).walkOut(seat).readings(-60.0, 90)
            val replay = visit.replay(coarse)
            val name = "seated at $seat m, radius $accuracy m, coarse $coarse"
            val silenced = replay.changes.firstOrNull { it.silent }?.at
            assertTrue("$name: never silenced", silenced != null)
            assertTrue("$name: silenced after $silenced ms", requireNotNull(silenced) <= 90_000L)
            assertEquals("$name: audible again while indoors (${replay.describe()})", 0L,
                replay.audible(silenced, visit.leaving * 1_000L))
        }
    }

    @Test fun aPhoneRestingJustBeyondTheWallIsNeverTakenForAVisitorByReadingsThatStrayIndoors() {
        // The neighbour's side of the wall, twenty minutes of it. Twice a minute a reading strays 8 m into the
        // mosque. An accurate stray can start a temporary silence. It never makes a visit: the readings around it
        // have their centres beyond the wall, and they are the many.
        for (accuracy in listOf(5.0, 8.0, 12.0, 18.0)) {
            val visit = Visit(large)
            repeat(40) { visit.readings(-5.0, 28, accuracy).readings(8.0, 2, accuracy) }
            val replay = visit.replay()
            assertTrue("radius $accuracy m: ${replay.notes}", replay.notes.none { "arrival" in it })
            if (accuracy > 8) assertTrue("radius $accuracy m: ${replay.describe()}", replay.changes.isEmpty())
        }
    }

    @Test fun readingsAcrossTheStreetWithACircleThatReachesTheMosqueKeepAConfirmedVisit() {
        // Seated and confirmed, then 25 minutes of readings centred 15 m beyond the wall.
        for (hall in listOf(large, small)) for (accuracy in listOf(25.0, 15.0)) {
            val seat = if (hall === large) 15.0 else 6.0
            val visit = Visit(hall).walkIn(seat).readings(seat, 300).readings(-15.0, 1_500, accuracy).walkOut(seat)
            assertSilentThroughout("radius $accuracy m", visit, visit.replay(), released = false)
        }
    }

    @Test fun steppingInAndThenVagueReadingsAcrossTheStreetIsAVisit() {
        // Good readings for the first four or six metres past the door, then the phone loses its place: wide circles
        // centred beyond the wall.
        for (hall in listOf(large, small)) for (depth in listOf(4.8, 7.2)) for ((x, accuracy) in listOf(-12.0 to 15.0, -12.0 to 25.0, -6.0 to 12.0)) {
            // No reading placed this visitor indoors for long, so the walk out has nothing to be measured from.
            // Leaving shows once they stand clear of the wall, which the minute and a half at the end allows for.
            val visit = Visit(hall).walkIn(depth).readings(x, 300, accuracy).walkOut(0.0).readings(-60.0, 90)
            assertSilentThroughout("good readings to $depth m, then $x m at radius $accuracy m", visit, visit.replay())
        }
    }

    @Test fun withoutAReadingWellIndoorsVagueReadingsAcrossTheStreetConfirmNothing() {
        // The readings go wide at the door itself. Someone who walked up and went into the house opposite reads the
        // same, so this is silence for the approach and no more.
        for ((x, accuracy) in listOf(-12.0 to 15.0, -12.0 to 25.0)) {
            val visit = Visit(large).walkIn(0.0).readings(x, 300, accuracy).walkOut(0.0)
            val replay = visit.replay()
            assertEquals(replay.describe(), 2, replay.changes.size)
            val (silenced, lifted) = replay.changes.map { it.at }
            assertTrue(replay.describe(), lifted - silenced in 40_000L..60_000L)
        }
    }

    @Test fun pastTheScheduledEndTheVisitorHasToKeepShowingUpInTheReadings() {
        // Within the scheduled period a circle 150 m wide rules nothing out, and the schedule says the prayer
        // is still on. Once that has ended, only the visit keeps the phone silent, and five minutes without a
        // reading that places the visitor within 100 m of the mosque end it.
        for ((accuracy, late) in listOf(150.0 to false, 60.0 to true, 150.0 to true)) {
            val observation = AdaptiveObservation(listOf(large), 0)
            observation.period(true, 0)
            observation.start(0)
            fun reading(at: Long, accuracy: Double) =
                assertTrue(observation.observe(PresenceFix(point(20.0, 0.0), accuracy, at), at))
            for (at in listOf(1_000L, 9_000L, 17_000L)) reading(at, 5.0)
            assertTrue(observation.desired)
            observation.detector.pastScheduledEnd = late
            for (at in 47_000L..617_000L step 30_000L) {
                reading(at, accuracy)
                assertEquals("radius $accuracy m, past the end $late, at $at", !(late && accuracy > 100 && at >= 317_000L),
                    observation.desired)
            }
        }
    }

    @Test fun aVisitorWhoseMotionSensorStaysSilentIsNotReleasedByReadingsThatJumpAcrossTheStreet() {
        // The sensor fired on the walk in, so it works on this phone. Seated, it has been silent since. Readings
        // that then stand 15 m beyond the wall, sure of it to 5 m, describe a walk nobody made.
        for (coarse in listOf(false, true)) {
            val visit = Visit(large).walkIn(15.0).readings(15.0, 300).readings(-15.0, 150, 5.0).readings(15.0, 180).walkOut(15.0)
                .readings(-60.0, 90)
            val replay = visit.replay(coarse, motionSensor = true)
            assertSilentThroughout("coarse $coarse", visit, replay)
            assertEquals(replay.describe(), 2, replay.changes.size)
        }
    }

    @Test fun theSilenceOfTheMotionSensorHoldsAReleaseForThreeMinutesAndNoLonger() {
        // The same readings, kept up for ten minutes. A sensor can miss a walk, so after three minutes they win.
        val visit = Visit(large).walkIn(15.0).readings(15.0, 300).readings(-15.0, 600, 5.0)
        val replay = visit.replay(motionSensor = true)
        val jumped = (visit.samples.size - 600) * 1_000L
        assertEquals(replay.describe(), 2, replay.changes.size)
        val released = replay.changes.last().at - jumped
        assertTrue("released $released ms after the readings jumped (${replay.describe()})", released in 180_000L..215_000L)
    }

    @Test fun motionEvidenceCountsOnlyFromASensorThatHasBeenHeardAndIsArmed() {
        fun seated(): AdaptiveObservation {
            val observation = AdaptiveObservation(listOf(large), 0)
            observation.period(true, 0)
            observation.start(0)
            for (at in listOf(1_000L, 9_000L, 17_000L, 47_000L)) {
                assertTrue(observation.observe(PresenceFix(point(20.0, 0.0), 5.0, at), at))
            }
            assertTrue(observation.desired)
            return observation
        }
        /** Thirty metres beyond the wall from 60 s on, a reading every two seconds. Returns when silence ended. */
        fun AdaptiveObservation.releasedAt(during: (Long) -> Unit = {}): Long? {
            for (at in 60_000L..300_000L step 2_000L) {
                during(at)
                assertTrue(observe(PresenceFix(point(-30.0, 0.0), 5.0, at), at))
                if (!desired) return at
            }
            return null
        }
        // No sensor, or one that has never fired here: twenty seconds standing clear end the visit, as ever.
        assertEquals(80_000L, seated().releasedAt())
        assertEquals(80_000L, seated().also { it.motionWatched(true, 48_000) }.releasedAt())
        // Heard earlier, armed since before the last reading indoors, and silent: three minutes.
        val still = seated().also { it.motion(48_000); it.motionWatched(true, 49_000) }
        assertTrue(still.observe(PresenceFix(point(20.0, 0.0), 5.0, 50_000), 50_000))
        assertEquals(240_000L, still.releasedAt())
        // It fires while the readings stand outside: the visitor is walking, and the readings are believed.
        val walking = seated().also { it.motion(48_000); it.motionWatched(true, 49_000) }
        assertTrue(walking.observe(PresenceFix(point(20.0, 0.0), 5.0, 50_000), 50_000))
        assertEquals(90_000L, walking.releasedAt { at -> if (at == 90_000L) walking.motion(at) })
        // Armed only after the last reading indoors: it was not listening when the visitor could have left.
        val late = seated().also { it.motion(48_000) }
        assertEquals(80_000L, late.releasedAt { at -> if (at == 60_000L) late.motionWatched(true, at) })
    }

    @Test fun aWalkOutThatTheReadingsFollowNeedsNoWordFromTheMotionSensor() {
        // Heard earlier, armed and silent now, as a sensor that misses this walk would be. The readings cross the
        // wall step by step, and that is seen, not inferred.
        val observation = AdaptiveObservation(listOf(large), 0)
        observation.period(true, 0)
        observation.start(0)
        observation.motion(500)
        observation.motionWatched(true, 600)
        var at = 1_000L
        fun reading(x: Double) {
            assertTrue(observation.observe(PresenceFix(point(x, 0.0), 5.0, at), at))
            at += 2_000L
        }
        repeat(30) { reading(15.0) }
        assertTrue(observation.desired)
        var x = 15.0
        while (x > -20 && observation.desired) { x -= 2.4; reading(x) }
        assertFalse(observation.desired)
        assertEquals(AdaptiveVisitDetector.Departure.WALKED_OUT, observation.detector.departureOnLastFix)
        assertTrue("released $x m from the wall", x > -15)
    }

    @Test fun aReadingThatClaimsToBeAccurateIsBelievedOnAPhoneWithoutAMotionSensor() {
        // Fifteen metres beyond the wall and sure of it to 5 m. Nothing in the readings tells this from the truth.
        val visit = Visit(large).walkIn(15.0).readings(15.0, 300).readings(-15.0, 180, 5.0).readings(15.0, 180).walkOut(15.0)
        val replay = visit.replay()
        val changes = replay.changes
        assertEquals(replay.describe(), 4, changes.size)
        val across = (visit.leaving - 360) * 1_000L
        assertTrue("released within a minute of the readings moving (${replay.describe()})", changes[1].at - across in 20_000L..60_000L)
        assertTrue("silent again within half a minute of their return (${replay.describe()})",
            changes[2].at - (across + 180_000L) in 0L..30_000L)
    }
}
