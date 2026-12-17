package com.tunisianprayertimes

import net.sf.geographiclib.Geodesic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.atan2
import kotlin.math.asinh
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.tan

class QiblaMapTest {
    @Test
    fun nearbyZoomKeepsTheActualKaabaInTheMapAndLimitsExtremeZoom() {
        assertEquals(21.0, nearbyKaabaZoom(0.0), 0.0)
        val circumference = 40_075_016.69 * cos(Math.toRadians(KAABA_LATITUDE))
        for (distance in listOf(3.0, 10.0, 57.0, 160.0, 499.99)) {
            val separation = distance * 512 * 2.0.pow(nearbyKaabaZoom(distance)) / circumference
            assertEquals(64.0, separation, 0.01)
        }
    }

    @Test
    fun mapRayFollowsAnIndependentWgs84StepProjectedIntoWebMercator() {
        for (lat in listOf(-84.0, -31.0, 0.0, 21.41, 36.8, 48.85579, 84.9)) {
            for (lng in listOf(-179.99999, 2.36452, 10.18, 179.99999)) {
                for (bearing in (0..359 step 15).map(Int::toDouble) + calculateQiblaBearing(lat, lng)) {
                    val destination = Geodesic.WGS84.Direct(lat, lng, bearing, 5.0)
                    fun northing(degrees: Double) = asinh(tan(Math.toRadians(degrees)))
                    val screenAngle = Math.toDegrees(atan2(
                        Math.toRadians(shortestSignedAngleDegrees(lng, destination.lon2)),
                        northing(destination.lat2) - northing(lat),
                    ))
                    val angle = qiblaMapAngle(bearing, lat)
                    assertEquals(0.0, shortestSignedAngleDegrees(screenAngle, angle), 0.001)
                    assertEquals(0.0, shortestSignedAngleDegrees(bearing, trueMapAngle(angle, lat)), 1e-8)
                }
            }
        }
    }

    @Test
    fun parisWestFacadeAndStatueBothGiveTheSameTurnInTheExample() {
        val user = QiblaMapPoint(48.85579285, 2.36452280)
        val qibla = calculateQiblaBearing(user.latitude, user.longitude)
        val facade = qiblaWallSegment(
            MapOffset(27.0 / 2.54, -35.0 / 2.54), MapOffset(-27.0 / 2.54, 178.0 / 2.54), automatic = true,
        )!!
        val trueHeading = facade.trueFacing(user.latitude)
        val landmark = Geodesic.WGS84.Inverse(user.latitude, user.longitude, 48.85562344, 2.36553667)
        assertEquals(119.05, qibla, .01)
        assertEquals(104.26, trueHeading, .02)
        assertEquals(14.79, shortestSignedAngleDegrees(trueHeading, qibla), .02)
        assertEquals(14.84, shortestSignedAngleDegrees(landmark.azi1, qibla), .02)
        for (camera in 0..359) {
            val line = normalizeDegrees(qiblaMapAngle(qibla, user.latitude) - camera)
            val front = normalizeDegrees(facade.facingDegrees - camera)
            assertEquals(14.9, shortestSignedAngleDegrees(front, line), .1)
        }
    }

    @Test
    fun sharedWallsDetachedWingsAndCourtyardsAreNotFacadesOfThisRoom() {
        fun rectangle(left: Double, top: Double, right: Double, bottom: Double) = listOf(
            MapOffset(left, top), MapOffset(right, top), MapOffset(right, bottom),
            MapOffset(left, bottom), MapOffset(left, top),
        )
        val room = rectangle(-13.0, -2.0, 7.0, 12.0)
        val neighbour = rectangle(-13.0, -15.0, 7.0, -2.0)
        val row = listOf(QiblaBuilding(listOf(room)), QiblaBuilding(listOf(neighbour)))
        val walls = exteriorQiblaWalls(row)
        assertEquals(90.0, walls.first().facingDegrees, .01)
        assertEquals(setOf(90.0, 180.0, 270.0), walls.map { it.facingDegrees }.toSet())
        val detached = rectangle(-14.0, 1.0, 8.0, 10.0)
        assertTrue(exteriorQiblaWalls(listOf(QiblaBuilding(listOf(detached)))).isEmpty())
        val courtyard = rectangle(-3.0, -1.0, 4.0, 5.0)
        assertTrue(exteriorQiblaWalls(listOf(QiblaBuilding(listOf(room, courtyard)))).isEmpty())
        val wholeBlock = QiblaBuilding(listOf(rectangle(-50.0, -50.0, 50.0, 50.0)))
        assertTrue(exteriorQiblaWalls(row + wholeBlock).isEmpty())
    }

    @Test
    fun consecutiveStraightBuildingFrontsReduceTileRoundingWithoutTurningACorner() {
        // West side of Place des Vosges, local tile coordinates in metres.
        fun point(east: Double, south: Double) = MapOffset(east * .393, south * .393)
        val a = point(27.0, -35.0)
        val b = point(18.0, 1.0)
        val c = point(-1.0, 72.0)
        val d = point(-10.0, 107.0)
        val e = point(-27.0, 178.0)
        fun building(p: MapOffset, q: MapOffset) = QiblaBuilding(listOf(listOf(
            p, q, MapOffset(q.x - 20, q.y - 5), MapOffset(p.x - 20, p.y - 5), p,
        )))
        val front = building(b, c)
        val row = listOf(front, building(a, b), building(c, d), building(d, e))
        val wall = exteriorQiblaWalls(row).first()
        assertEquals(a, wall.start)
        assertEquals(e, wall.end)
        assertEquals(104.26, wall.trueFacing(48.85579), .02)
        val corner = exteriorQiblaWalls(listOf(front, building(a, b), building(c, point(-23.0, 91.0)))).first()
        assertEquals(c, corner.end)
    }

    @Test
    fun impossibleJumpResetsManualCorrectionAndPreAnchorSamplesCannotMoveIt() {
        val reference = QiblaHeadingReference()
        reference.sample(359.0, 0f, 20, 0, 119.0)
        assertTrue(reference.anchor(119.0, 119.0, 40, 0))
        reference.sample(170.0, 0f, 30, 0, 119.0)
        assertTrue(reference.active)
        reference.sample(1.0, 0f, 55, 0, 119.0)
        assertTrue(reference.active)
        reference.sample(170.0, 0f, 70, 0, 119.0)
        assertFalse(reference.active)
    }

    @Test
    fun facadeFacesOutFromThePinWhateverTheWinding() {
        val forward = listOf(MapOffset(-8.0, -5.0), MapOffset(8.0, -5.0))
        val behind = listOf(MapOffset(-8.0, 8.0), MapOffset(8.0, 8.0))
        for (ring in listOf(forward, forward.reversed())) {
            assertEquals(0.0, qiblaWallSegment(ring[0], ring[1])!!.facingDegrees, 0.0)
        }
        assertEquals(180.0, qiblaWallSegment(behind[0], behind[1])!!.facingDegrees, 0.0)
        val east = listOf(MapOffset(3.0, -4.0), MapOffset(3.0, 6.0))
        assertEquals(90.0, qiblaWallSegment(east[0], east[1])!!.facingDegrees, .01)
    }

    @Test
    fun noSuggestionFromDistantOrAmbiguousWalls() {
        val edges = listOf(
            listOf(MapOffset(4.0, -4.0), MapOffset(4.0, -1.0)),
            listOf(MapOffset(-12.0, 60.0), MapOffset(12.0, 60.0)),
            listOf(MapOffset(0.0, -14.0), MapOffset(.1, 25.0)),
            listOf(MapOffset(8.0, 1.0), MapOffset(8.0, 12.0)),
            listOf(MapOffset(0.0, 0.0), MapOffset(0.0, 0.0)),
        )
        for ((a, b) in edges) assertNull(qiblaWallSegment(a, b, automatic = true))
        assertTrue(exteriorQiblaWalls(emptyList()).isEmpty())
        assertNull(mapTouchAngle(.1, .1, 24.0))
        assertNull(mapTouchAngle(Double.NaN, 1.0, 5.0))
        assertEquals(270.0, mapTouchAngle(-50.0, .0, 24.0)!!, .001)
        assertFalse(QiblaMapPoint(89.0, 12.0).canDisplay)
        assertFalse(QiblaMapPoint(0.0, Double.NaN).canDisplay)
        assertTrue(QiblaMapPoint(0.0, 0.0).canDisplay)
    }

    @Test
    fun eachSideOfARoomIsTappableAndCornersAreAmbiguous() {
        val nw = MapOffset(-8.0, -5.0)
        val ne = MapOffset(8.0, -5.0)
        val se = MapOffset(8.0, 10.0)
        val sw = MapOffset(-8.0, 10.0)
        val room = QiblaBuilding(listOf(listOf(nw, ne, se, sw, nw)))
        val walls = exteriorQiblaWalls(listOf(room, room))
        assertEquals(4, walls.size)
        fun picked(x: Double, y: Double) = pickQiblaWall(walls, MapOffset(x, y), .1)?.facingDegrees
        assertEquals(0.0, picked(1.0, -4.5)!!, .001)
        assertEquals(90.0, picked(9.0, 3.0)!!, .001)
        assertEquals(180.0, picked(0.0, 11.0)!!, .001)
        assertEquals(270.0, picked(-7.0, 7.0)!!, .001)
        assertNull(picked(ne.x, ne.y))
        assertNull(picked(0.0, 0.0))
        assertNull(picked(8.0, 20.0))
        assertNull(picked(2.0, 13.0))
    }

    @Test
    fun manualAnchorTracksRelativeTurnsAcrossNorthAndNeverAddsDriftByRounding() {
        val reference = QiblaHeadingReference()
        assertFalse(reference.anchor(104.0, 119.0, 0, 0))
        reference.sample(355.0, 4f, 0, 0, 119.0)
        assertTrue(reference.anchor(104.0, 119.0, 30, 0))
        assertEquals(104.0, reference.heading!!.headingDegrees!!, 1e-8)
        for (time in 50L..2_500L step 50L) reference.sample(10.0, 5f, time, 0, 119.0)
        assertEquals(119.0, reference.heading!!.headingDegrees!!, .04)
        assertTrue(reference.heading!!.settledOnTarget)
        reference.sample(25.0, 4f, 2_550, 0, 119.0)
        assertFalse(reference.heading!!.settledOnTarget)
        for (time in 2_600L..5_000L step 50L) reference.sample(355.0, 6f, time, 0, 119.0)
        assertEquals(104.0, reference.heading!!.headingDegrees!!, .04)
    }

    @Test
    fun newSensorFrameLongGapTiltOrInvalidDataInvalidateAnAnchor() {
        fun anchor() = QiblaHeadingReference().apply {
            sample(5.0, 0f, 0, 0, 119.0)
            assertTrue(anchor(119.0, 119.0, 0, 0))
        }
        val rotated = anchor()
        rotated.sample(6.0, 3f, 60, 1, 119.0)
        assertNull(rotated.heading)
        val late = anchor()
        late.sample(6.0, 3f, QIBLA_GYRO_GAP_MS, 0, 119.0)
        assertNull(late.heading)
        val tilted = anchor()
        tilted.sample(8.0, 75f, 60, 0, 119.0)
        assertFalse(tilted.canAnchor(60, 0))
        tilted.sample(5.0, 0f, 100, 0, 119.0)
        assertNull(tilted.heading)
        val broken = anchor()
        broken.sample(Double.NaN, 3f, 50, 0, 119.0)
        assertFalse(broken.active)
        assertNull(broken.heading)
    }

    @Test
    fun manualReferenceExpiresEvenWithAnUninterruptedSensorStream() {
        val reference = QiblaHeadingReference()
        reference.sample(270.0, 2f, 100, 0, 119.0)
        assertFalse(reference.anchor(119.0, 119.0, 100, 1))
        assertTrue(reference.anchor(119.0, 119.0, 100, 0))
        val expiry = 100L + QIBLA_TRACKING_MS
        for (time in 200L until expiry step 100L) reference.sample(270.0, 2f, time, 0, 119.0)
        assertTrue(reference.active)
        assertEquals(expiry, reference.expiresAtMs())
        reference.sample(270.0, 2f, expiry, 0, 119.0)
        assertFalse(reference.active)
        assertNull(reference.heading)
    }
}
