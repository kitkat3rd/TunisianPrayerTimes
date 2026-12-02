package com.tunisianprayertimes.mosque

import com.tunisianprayertimes.mosque.presence.*
import org.junit.Assert.*
import org.junit.Test

class MosqueVisitorEdgeTest {
    private fun point(east: Double, north: Double = 0.0) = GeoPoint(north / 110_574.28, east / 111_319.49)
    private fun hall(id: String, west: Double = 0.0, east: Double = 40.0, strict: Boolean = false) =
        SilenceArea(id, 1, listOf(SilencePolygon(listOf(point(west, -20.0), point(east, -20.0),
            point(east, 20.0), point(west, 20.0)))), requireStrongerEvidence = strict)
    private fun observation(vararg areas: SilenceArea) = AdaptiveObservation(areas.toList(), 0).apply {
        period(true, 0)
        start(0, forceBurst = true)
    }
    private fun AdaptiveObservation.read(s: Int, east: Double, radius: Double = 5.0, north: Double = 0.0) {
        val at = s * 1_000L
        assertTrue("accepted at $s", observe(PresenceFix(point(east, north), radius, at), at))
    }

    @Test fun slowAndOrdinaryWalkersReleaseAfterCrossingAtDifferentAngles() {
        for (pace in listOf(0.15, 0.3, 0.6, 1.2)) for (slope in listOf(0.0, 0.4)) {
            val m = observation(hall("A"))
            for (s in 1..121 step 2) m.read(s, 18.0)
            assertNotNull(m.detector.arrival)
            val crossing = 121 + 18 / pace
            var released: Int? = null
            for (s in 123..381 step 2) {
                val distance = (s - 121) * pace
                m.read(s, 18 - distance, north = distance * slope)
                if (!m.desired) {
                    released = s
                    break
                }
            }
            val delay = requireNotNull(released) - crossing
            assertTrue("pace=$pace slope=$slope delay=$delay", delay in 0.0..(5.5 / pace + 4))
        }
    }

    @Test fun doorwayJitterAndAStopIndoorsAreNotSlowDepartures() {
        val m = observation(hall("A"))
        for (s in 1..121 step 2) m.read(s, 12.0)
        for (s in 123..259 step 2) {
            val depth = when {
                s < 150 -> maxOf(1.0, 12 - (s - 121) * .5)
                else -> listOf(-4.0, 1.0, -2.0, 2.0, -1.0)[(s / 2) % 5]
            }
            m.read(s, depth)
            assertTrue("released at $s", m.desired)
        }
    }

    @Test fun coarseSeatedVisitorsNeedRepeatedConsistentIndoorCentres() {
        for (radius in listOf(25.0, 30.0, 31.0, 36.0, 50.0)) for (strict in listOf(false, true)) {
            val m = observation(hall("A", strict = strict))
            for (s in 1..141 step 2) {
                m.read(s, 3.0, radius)
                if (s < 61) assertNull(m.detector.arrival)
            }
            assertEquals("radius $radius strict $strict", !strict && radius <= 36.0, m.desired)
        }
        val neighbour = observation(hall("A"))
        for (s in 1..601 step 2) {
            neighbour.read(s, if (s % 20 == 1) -2.0 else 4.0, 31.0)
            assertFalse(neighbour.desired)
        }
    }

    @Test fun aSecondHallMustEstablishItsOwnVisitBeforeBecomingTheRecoveryArea() {
        val a = hall("A", 0.0, 24.0)
        val b = hall("B", 30.0, 54.0)
        val m = observation(a, b)
        for (s in 1..31 step 2) m.read(s, 12.0, 4.0)
        m.read(61, 42.0, 4.0)
        assertEquals("A", m.detector.confirmedAreaId)
        for (s in 91..181 step 30) {
            m.read(s, 42.0, 4.0)
            assertTrue(m.desired)
        }
        val saved = requireNotNull(m.detector.confirmedAreaId)
        assertEquals("B", saved)
        val fresh = AdaptiveVisitDetector(listOf(a, b))
        val fix = PresenceFix(point(42.0), 4.0, 182_000L)
        assertTrue(fresh.observe(fix, 182_000, 181_000))
        assertEquals(AdaptiveVisitDetector.RestartEvidence.INSIDE, fresh.recheckVisit(saved, fix))
    }

    @Test fun softIndoorRecoveryRequiresFreshConsecutiveReadingsInTheSavedHall() {
        for (strict in listOf(false, true)) {
            val detector = AdaptiveVisitDetector(listOf(hall("A", strict = strict)))
            fun check(s: Int, x: Double, result: AdaptiveVisitDetector.RestartEvidence) {
                val fix = PresenceFix(point(x), 31.0, s * 1_000L)
                assertTrue(detector.observe(fix, s * 1_000L, 0))
                assertEquals(result, detector.recheckVisit("A", fix))
            }
            val uncertain = AdaptiveVisitDetector.RestartEvidence.UNCERTAIN
            check(1, 3.0, uncertain)
            check(7, 3.0, uncertain)
            check(10, -1.0, uncertain)
            check(15, 3.0, uncertain)
            check(21, 3.0, uncertain)
            check(27, 3.0, if (strict) uncertain else AdaptiveVisitDetector.RestartEvidence.INSIDE)
        }
    }

    @Test fun aRecentFixFromBeforeGpsWasRestoredCannotReacquireOrLiftFallback() {
        for (active in listOf(false, true)) {
            val m = observation(hall("A"))
            m.period(active, 0)
            m.read(1, 16.0)
            m.locationDisabled(true, 4_000)
            m.tick(4_000)
            assertEquals(active, m.fallback)
            m.locationDisabled(false, 8_000)
            assertEquals(AdaptiveObservation.Sampling.PRECISE, m.sampling)
            assertFalse(m.observe(PresenceFix(point(16.0), 3.0, 3_900), 8_001))
            assertEquals(active, m.desired)
            assertNull(m.detector.arrival)
            for (s in 9..33 step 4) m.read(s, -65.0)
            assertFalse(m.desired)
            assertFalse(m.fallback)
        }
    }
}
