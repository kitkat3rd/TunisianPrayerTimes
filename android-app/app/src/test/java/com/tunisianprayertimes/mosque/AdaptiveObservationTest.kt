package com.tunisianprayertimes.mosque

import com.tunisianprayertimes.mosque.presence.*
import org.junit.Assert.*
import org.junit.Test

class AdaptiveObservationTest {
    @Test fun anEnabledButSilentProviderCanRecoverOutdoorsWithoutAnotherAlarm() {
        val monitor = AdaptiveObservation(areas(), 0)
        monitor.period(true, 0)
        monitor.start(0, forceBurst = true)
        monitor.accepted(monitor.generation, 0)
        monitor.tick(45_000)
        monitor.accepted(monitor.generation, 45_000)
        monitor.tick(120_000)
        assertTrue(monitor.fallback)
        assertEquals(AdaptiveObservation.Sampling.BALANCED, monitor.sampling)
        val waiting = monitor.generation
        monitor.accepted(waiting, 120_000)
        monitor.tick(240_000)
        assertEquals(waiting, monitor.generation)

        monitor.observe(fix(241_000, x = 700.0), 241_000)
        monitor.accepted(monitor.generation, 241_000)
        assertTrue(monitor.desired)
        monitor.observe(fix(251_000, x = 700.0), 251_000)
        monitor.observe(fix(261_000, x = 700.0), 261_000)
        assertFalse(monitor.fallback)
        assertFalse(monitor.desired)
    }

    private val rows = requireNotNull(javaClass.getResourceAsStream("/mosque-adaptive-megrine.txt"))
        .bufferedReader().useLines { lines -> lines.map { it.split(' ') }.toList() }.groupBy { it.first() }
    private fun point(x: Double, y: Double) = GeoPoint(36.76868 - y / 110_972.0, 10.22545 + x / 89_273.0)
    private val polygon = SilencePolygon(rows.getValue("boundary").map { point(it[1].toDouble(), it[2].toDouble()) })
    private fun areas() = listOf(SilenceArea("TN01775", 1, listOf(polygon)))
    private fun fix(t: Long, x: Double = 2.0, y: Double = -3.0, a: Double = 4.0) = PresenceFix(point(x,y), a, t)

    @Test fun allSixteenWalksUseTheProductionDecision() {
        // Walking up to the wall is taken for arriving. These walkers stop beside it without going in.
        // Silence lasts until they move away, or 45 seconds from reaching the wall: the last reading that
        // may still find them silent.
        val besideTheWall = mapOf("adjacent" to 70, "door" to 81, "jitter" to 71, "gap" to 80, "frontage" to 62)
        // A phone already indoors when monitoring starts, its best guess 14 m inside the mosque with a 25 m radius.
        // Four such readings 20 seconds apart are a visit.
        val foundIndoors = mapOf("indoorUnclear" to 72)
        val expected = mapOf("precise" to 60, "coarse" to null, "adjacent" to null, "inside" to 60, "door" to null,
            "jitter" to null, "shifted" to null, "opposite" to null,
            "pass" to null, "frontage" to null, "stationary" to null, "gap" to null, "wait" to null,
            "noHistory" to null, "accurateOpposite" to null, "indoorUnclear" to null)
        assertEquals(expected.keys, rows.keys - "boundary")
        for ((name, first) in expected) {
            val machine = AdaptiveObservation(areas(), 0)
            machine.start(0, forceBurst = true)
            val readings = rows.getValue(name).associateBy { it[1].toInt() }
            val on = mutableListOf<Int>()
            for (t in (readings.keys + 60 + 120).sorted()) {
                val now = t * 1_000L
                machine.period(t in 60 until 120, now)
                readings[t]?.let { machine.observe(fix(now, it[2].toDouble(), it[3].toDouble(), it[4].toDouble()), now) }
                machine.tick(now)
                if (machine.desired) on += t
            }
            val lifted = besideTheWall[name]
            assertEquals(name, foundIndoors[name] ?: if (lifted != null) 60 else first, on.firstOrNull())
            if (lifted != null) {
                assertEquals("$name is silenced until", lifted, on.last())
                assertNull("$name is never taken for a visit", machine.detector.arrival)
            }
            assertFalse(120 in on)
            if (name == "precise") assertFalse(115 in on)
        }
    }

    @Test fun onlyAnAcceptedRequestCanEstablishAnOutageAndRetriesShareItsDeadline() {
        val m = AdaptiveObservation(areas(),0)
        m.period(true,0); m.start(0); m.tick(240_000); assertFalse(m.desired)
        m.accepted(m.generation-1,240_000); m.tick(350_000); assertFalse(m.desired)
        m.accepted(m.generation,350_000); val generation = m.generation
        m.tick(395_000); assertTrue(generation != m.generation)
        m.accepted(m.generation,396_000)
        m.tick(469_999); assertFalse(m.desired)
        m.tick(470_000); assertTrue(m.desired); assertTrue(m.fallback)
        m.period(false,470_001); assertFalse(m.desired)
    }

    @Test fun validButImpreciseAndFarReadingsDoNotSilenceAtHome() {
        val m = AdaptiveObservation(areas(),0)
        m.period(true,0); m.start(0); m.accepted(m.generation,0)
        m.observe(fix(30_000, 2_000.0, 10.0, 160.0),30_000)
        m.tick(240_000); assertFalse(m.desired); assertFalse(m.fallback)
        // Far from every mosque the low-power readings go on.
        assertEquals(AdaptiveObservation.Sampling.BALANCED,m.sampling)
    }

    @Test fun hardOutageAndRecoveryRespectWindowAndRequireSustainedOutside() {
        val m = AdaptiveObservation(areas(),0)
        m.locationDisabled(true,0); assertFalse(m.desired)
        m.period(true,60_000); assertTrue(m.desired)
        m.locationDisabled(false,61_000); m.accepted(m.generation,61_000)
        m.observe(fix(62_000,1_000.0,0.0,70.0),62_000); assertTrue(m.desired)
        m.observe(fix(105_000,1_000.0,0.0,70.0),105_000); assertTrue(m.desired)
        m.observe(fix(115_000,1_000.0,0.0,70.0),115_000); assertTrue(m.desired)
        m.observe(fix(125_000,1_000.0,0.0,70.0),125_000); assertFalse(m.desired)
    }

    @Test fun theTimetableHoldsThroughReadingsThatCannotTellAndPreWindowTimeoutMustBeRechecked() {
        val m = AdaptiveObservation(areas(),0)
        m.start(0); m.accepted(m.generation,0); m.tick(90_000); assertFalse(m.desired)
        m.period(true,100_000); m.accepted(m.generation,100_000); m.tick(220_000); assertTrue(m.desired)
        m.start(221_000,true); m.accepted(m.generation,221_000)
        // Ten minutes of readings 70 m wide, centred in the mosque: neither a visit nor a phone that is away.
        for (t in 221_000L..791_000L step 5_000) {
            m.observe(fix(t,a=70.0),t)
            assertTrue(m.desired)
        }
        assertTrue(m.fallback)
        // The looks for an answer are short. Precise readings do not stay on between them.
        m.tick(840_000)
        assertEquals(AdaptiveObservation.Sampling.BALANCED, m.sampling)
        // Coarse readings far from every mosque are an answer once they agree for a minute.
        m.observe(fix(850_000,2_000.0,10.0,160.0),850_000); assertTrue(m.desired)
        m.observe(fix(880_000,2_000.0,10.0,160.0),880_000); assertTrue(m.desired)
        m.observe(fix(911_000,2_000.0,10.0,160.0),911_000)
        assertFalse(m.fallback)
        assertFalse(m.desired)
    }

    private fun seated(): AdaptiveObservation {
        val m = AdaptiveObservation(areas(), 0)
        m.start(0)
        m.period(true, 0)
        m.accepted(m.generation, 0)
        for (t in listOf(0L, 8_000L, 16_000L)) m.observe(fix(t), t)
        assertEquals(AdaptiveVisitDetector.Arrival.INSIDE, m.detector.arrival)
        return m
    }

    /** The location stops answering. Every request is accepted and brings no reading. */
    private fun silence(m: AdaptiveObservation, from: Long, until: Long) {
        var generation = -1L
        for (t in from..until step 5_000) {
            m.tick(t)
            if (m.generation != generation) {
                generation = m.generation
                m.accepted(generation, t)
            }
        }
    }

    @Test fun aLocationThatStopsAnsweringDoesNotEraseAConfirmedVisit() {
        val m = seated()
        silence(m, 20_000, 600_000)
        assertTrue(m.quietVisit)
        assertEquals(AdaptiveVisitDetector.Arrival.INSIDE, m.detector.arrival)
        assertFalse(m.fallback)
        assertTrue(m.desired)
        // The readings return, too coarse to prove anything. The visit goes on.
        for (t in 600_000L..720_000L step 20_000) m.observe(fix(t, a = 100.0), t)
        assertFalse(m.quietVisit)
        assertEquals(AdaptiveVisitDetector.Arrival.INSIDE, m.detector.arrival)
        assertTrue(m.desired)
    }

    @Test fun aVisitThatRunsOutWithNoReadingHandsOverToTheTimetable() {
        val m = seated()
        silence(m, 20_000, 920_000)
        assertNull(m.detector.arrival)
        assertTrue(m.fallback)
        assertTrue(m.desired)
        // One coarse reading that misses the mosque is no answer.
        m.observe(fix(930_000, 250.0, 0.0, 100.0), 930_000)
        silence(m, 935_000, 1_500_000)
        assertTrue(m.desired)
    }

    @Test fun pastTheScheduledEndAVisitThatRunsOutWithNoReadingEnds() {
        val m = seated()
        silence(m, 20_000, 200_000)
        m.detector.pastScheduledEnd = true
        silence(m, 205_000, 320_000)
        assertNull(m.detector.arrival)
        assertFalse(m.fallback)
        assertFalse(m.desired)
    }

    @Test fun readingsThatKeepMissingTheMosqueEndTheVisitAfterFifteenMinutes() {
        val m = seated()
        for (t in 30_000L..930_000L step 20_000) {
            m.observe(fix(t, 250.0, 0.0, 100.0), t)
            if (t < 900_000) assertTrue(m.desired)
        }
        assertNull(m.detector.arrival)
        assertFalse(m.fallback)
        assertFalse(m.desired)
    }

    private fun gpsNotes(m: AdaptiveObservation) = m.drainJournal().map { it.second }.filter { it.startsWith("gps_") }

    @Test fun aRoutineLookThatRunsOutWithNoAccurateReadingSaysSo() {
        val m = AdaptiveObservation(areas(), 0)
        m.start(0)
        // The first reading near the mosque starts the first look. It ends by its time.
        m.observe(fix(10_000, x = 120.0, a = 60.0), 10_000)
        m.tick(130_000)
        assertEquals(listOf("gps_first", "gps_end_time", "gps_fix_none"), gpsNotes(m))
        // More coarse readings near the mosque: the routine look.
        m.observe(fix(140_000, x = 120.0, a = 60.0), 140_000)
        assertEquals(AdaptiveObservation.Sampling.PRECISE, m.sampling)
        m.tick(160_000)
        assertEquals(AdaptiveObservation.Sampling.BALANCED, m.sampling)
        assertEquals(listOf("gps_routine", "gps_end_time", "gps_fix_none"), gpsNotes(m))
    }

    @Test fun aLookEndedByAnAccurateReadingFarAwaySaysHowSoonItCame() {
        val m = AdaptiveObservation(areas(), 0)
        m.start(0, forceBurst = true)
        m.observe(fix(3_000, x = 2_000.0, a = 5.0), 3_000)
        assertEquals(AdaptiveObservation.Sampling.BALANCED, m.sampling)
        assertEquals(listOf("gps_first", "gps_end_far", "gps_fix_lt5"), gpsNotes(m))
    }

    private fun notes(m: AdaptiveObservation) = m.drainJournal().map { it.second }

    /** The engine near the mosque, in its first look, with a precise request that Android accepted at 10 s. */
    private fun looking(): AdaptiveObservation {
        val m = AdaptiveObservation(areas(), 0)
        m.period(true, 0); m.start(0); m.accepted(m.generation, 0)
        m.observe(fix(10_000, x = 120.0, a = 60.0), 10_000)
        assertEquals(AdaptiveObservation.Sampling.PRECISE, m.sampling)
        m.accepted(m.generation, 10_000)
        m.drainJournal()
        return m
    }

    @Test fun aGpsReadingThatComesAfterTenSecondsIsUsedAndItsRequestIsKept() {
        val m = looking()
        val request = m.generation
        // The service announces the reading, then the monitor looks at the time, then the reading is judged.
        m.readingArrives(request)
        m.tick(24_000)
        assertEquals(request, m.generation)
        assertTrue(m.observe(fix(24_000, x = 120.0, a = 5.0), 24_000))
        m.readingJudged()
        val noted = notes(m)
        assertTrue("reading_late_gps" in noted)
        assertFalse("unanswered" in noted)
        assertFalse("slow_gps_start" in noted)
    }

    @Test fun aGpsRequestThatIsSlowToStartIsLeftRunningAndTheOutageCheckKeepsItsTimes() {
        val m = looking()
        val request = m.generation
        val end = m.requestEnd
        // 12 s with no reading. The request is not made again, and its end time does not move.
        m.tick(22_000)
        assertEquals(request, m.generation)
        assertEquals(end, m.requestEnd)
        assertEquals(listOf("slow_gps_start", "outage_start_precise"), notes(m))
        // The check for an outage runs from that moment: one new request after 45 s, the timetable after 120 s.
        m.tick(66_000)
        assertEquals(request, m.generation)
        m.tick(67_000)
        assertTrue(request != m.generation)
        m.accepted(m.generation, 67_000)
        m.tick(141_999)
        assertFalse(m.fallback)
        m.tick(142_000)
        assertTrue(m.fallback)
        assertTrue(m.desired)
    }

    @Test fun aReadingOnTheKeptRequestIsNotedAsLate() {
        val m = looking()
        m.tick(22_000)
        assertTrue(m.observe(fix(26_000, x = 120.0, a = 5.0), 26_000))
        assertTrue("reading_late_gps" in notes(m))
        // The outage check is over: no timetable follows.
        m.tick(142_000)
        assertFalse(m.fallback)
    }

    @Test fun anOutsideFixInTheExtraThirtySecondsAvoidsFallback() {
        val m = AdaptiveObservation(areas(), 0)
        m.period(true, 0)
        m.start(0)
        m.accepted(m.generation, 0)
        m.tick(45_000)
        m.accepted(m.generation, 46_000)
        m.tick(90_000)
        assertFalse(m.desired)
        assertTrue(m.observe(fix(104_000, x = 700.0), 104_000))
        m.tick(120_000)
        assertFalse(m.fallback)
        assertFalse(m.desired)
        assertEquals(listOf(
            0L to "outage_start_balanced", 45_000L to "outage_retry", 46_000L to "outage_retry_accepted",
            104_000L to "outage_callback", 104_000L to "outage_fix_away_le10", 104_000L to "outage_end",
        ), m.drainJournal().filter { it.second.startsWith("outage_") })
    }

    @Test fun aLowPowerReadingThatComesAfterTwoMinutesIsUsedAndItsRequestIsKept() {
        val m = AdaptiveObservation(areas(), 0)
        m.start(0); m.accepted(m.generation, 0)
        m.observe(fix(10_000, x = 2_000.0, a = 20.0), 10_000)
        assertEquals(AdaptiveObservation.Sampling.BALANCED, m.sampling)
        m.drainJournal()
        val request = m.generation
        m.readingArrives(request)
        m.tick(140_000)
        assertTrue(m.observe(fix(140_000, x = 2_000.0, a = 20.0), 140_000))
        m.readingJudged()
        assertEquals(request, m.generation)
        val noted = notes(m)
        assertTrue("reading_late" in noted)
        assertFalse("unanswered" in noted)
        // With no reading in hand, the same wait is still an unanswered request, and it is made again.
        m.tick(270_000)
        assertTrue("unanswered" in notes(m))
        assertTrue(request != m.generation)
    }

    @Test fun cachedMockAndDuplicateReadingsCannotBuildArrival() {
        val d = AdaptiveVisitDetector(areas())
        assertFalse(d.observe(fix(0),31_000,0))
        assertFalse(d.observe(fix(32_001),32_000,0))
        assertFalse(d.observe(fix(32_000).copy(isMock=true),32_000,0))
        assertTrue(d.observe(fix(33_000),33_000,0))
        assertFalse(d.observe(fix(33_000),42_000,0))
        assertFalse(d.observe(fix(32_999),43_000,0))
        assertNull(d.arrival)
    }

    @Test fun aHoleRemainsExcludedAndNearbyIsLocalToOneComponent() {
        val outer = listOf(point(-100.0,-100.0),point(100.0,-100.0),point(100.0,100.0),point(-100.0,100.0))
        val withHole = SilencePolygon(outer, listOf(polygon.exterior))
        val d = AdaptiveVisitDetector(listOf(SilenceArea("hole",1,listOf(withHole))))
        for (t in 0L..80_000 step 5_000) d.observe(fix(t),t,0)
        assertNull(d.arrival)
    }

    @Test fun alreadySeatedWorshipperIsRecognizedAndPresumedThereForFifteenMinutes() {
        val observation = AdaptiveObservation(areas(), 0)
        observation.start(0)
        observation.period(true, 0)
        for (time in listOf(0L, 8_000L)) {
            observation.observe(fix(time), time)
            // A reading whose whole accuracy circle is indoors silences at once.
            assertTrue(observation.desired)
            assertNull(observation.detector.arrival)
        }
        observation.observe(fix(16_000), 16_000)
        assertEquals(AdaptiveVisitDetector.Arrival.INSIDE, observation.detector.arrival)
        assertTrue(observation.desired)
        assertEquals(AdaptiveObservation.Sampling.BALANCED, observation.sampling)
        // Five minutes without a reading is no sign of leaving.
        observation.tick(316_000)
        assertTrue(observation.desired)
        observation.tick(915_999)
        assertTrue(observation.desired)
        assertNotNull(observation.detector.arrival)
        // The visit runs out with no reading against it. Inside the window the timetable keeps the silence.
        observation.tick(916_000)
        assertNull(observation.detector.arrival)
        assertTrue(observation.fallback)
        assertTrue(observation.desired)
    }
}
