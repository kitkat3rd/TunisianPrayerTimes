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

class AdaptiveDepartureReplayTest {
    private data class Sample(val at: Long, val metersOutside: Double, val accuracy: Double)

    @Test fun aSettledVisitorWhoMovesIsFollowedAndReleasedOnTheThirdReadingWalkingAway() {
        // Replay the measured perpendicular clearances against an invented straight boundary.
        // Time zero corresponds to 14:04:00 on the recorded walk.
        val boundary = SilencePolygon(listOf(
            GeoPoint(-0.001, -0.001), GeoPoint(0.001, -0.001),
            GeoPoint(0.001, 0.0), GeoPoint(-0.001, 0.0),
        ))
        val mosque = SilenceArea("test", 1, listOf(boundary))
        val observation = AdaptiveObservation(listOf(mosque), 0)
        observation.period(true, 0)
        observation.start(0, forceBurst = true)

        fun deliver(sample: Sample) {
            val point = GeoPoint(0.0, sample.metersOutside / 111_319.49)
            assertTrue(observation.observe(PresenceFix(point, sample.accuracy, sample.at), sample.at))
        }

        // Establish the visit, then supply the ordinary balanced monitor fixes before departure.
        deliver(Sample(0, -12.0, 6.0))
        deliver(Sample(7_000, -12.0, 6.0))
        deliver(Sample(15_746, -12.280, 6.535))
        assertTrue(observation.desired)
        deliver(Sample(43_330, -13.676, 9.728))
        deliver(Sample(70_591, -16.273, 11.109))
        assertEquals(AdaptiveObservation.Sampling.BALANCED, observation.sampling)
        // Eleven metres since the last reading, after a minute and a half at rest: the visitor may be leaving.
        deliver(Sample(98_091, -5.379, 6.950))
        assertEquals(AdaptiveObservation.Sampling.PRECISE, observation.sampling)
        assertEquals(218_091L, observation.requestEnd)
        deliver(Sample(125_488, -8.152, 6.230))
        assertEquals(AdaptiveObservation.Sampling.PRECISE, observation.sampling)

        // The door was passed between two readings, so the crossing itself went unseen.
        deliver(Sample(152_698, 6.161, 10.147))
        assertTrue(observation.desired)
        deliver(Sample(155_360, 12.260, 9.257))
        assertTrue("two readings outside without a seen crossing", observation.desired)
        deliver(Sample(157_680, 16.532, 9.007))
        assertFalse(observation.desired)
        assertEquals(AdaptiveVisitDetector.Departure.WALKED_OUT, observation.detector.departureOnLastFix)
        // A short precise check follows, in case a reading back at the visitor's place undoes the release.
        assertEquals(AdaptiveObservation.Sampling.PRECISE, observation.sampling)
        assertEquals(187_680L, observation.requestEnd)
    }
}
