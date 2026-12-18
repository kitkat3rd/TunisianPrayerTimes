package com.tunisianprayertimes

import net.sf.geographiclib.Constants
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.log2
import kotlin.math.sin

// The map is a local, level Web Mercator view. Nothing here changes the saved prayer place.
internal data class QiblaMapPoint(val latitude: Double, val longitude: Double) {
    val canDisplay: Boolean
        get() = validCoordinates(latitude, longitude) && abs(latitude) <= 85.05112878
}

// On the last few hundred metres display the actual destination in the map.
// Leave space for its badge and the user's position even on a short display.
internal fun nearbyKaabaZoom(distanceMeters: Double): Double {
    val circumference = 2 * Math.PI * Constants.WGS84_a * cos(Math.toRadians(KAABA_LATITUDE))
    val spacing = 64.0 // dp on a 512 dp MapLibre world at zoom zero
    return log2(circumference / 512 * spacing / distanceMeters.coerceAtLeast(1.0)).coerceIn(12.0, 21.0)
}

// WGS84 azimuth is measured on the ellipsoid. Web Mercator uses spherical northing.
// Apply the local east/north scale ratio to directions only, never magnetic declination.
private fun meridianScale(latitude: Double): Double {
    val f = Constants.WGS84_f
    val e2 = f * (2.0 - f)
    val s = sin(Math.toRadians(latitude))
    return (1.0 - e2) / (1.0 - e2 * s * s)
}

internal fun qiblaMapAngle(trueDegrees: Double, latitude: Double): Double {
    val angle = Math.toRadians(trueDegrees)
    return normalizeDegrees(Math.toDegrees(atan2(sin(angle) * meridianScale(latitude), cos(angle))))
}

internal fun trueMapAngle(mapDegrees: Double, latitude: Double): Double {
    val angle = Math.toRadians(mapDegrees)
    return normalizeDegrees(Math.toDegrees(atan2(sin(angle), cos(angle) * meridianScale(latitude))))
}

/** Clockwise from the top of the screen. A tap at the centre has no direction. */
internal fun mapTouchAngle(x: Double, y: Double, deadZone: Double): Double? {
    if (!x.isFinite() || !y.isFinite() || hypot(x, y) <= deadZone) return null
    return normalizeDegrees(Math.toDegrees(atan2(x, -y)))
}

/** Coordinates are local to the pin in the screen plane, y increasing downwards. */
internal data class MapOffset(val x: Double, val y: Double) {
    fun distanceTo(other: MapOffset) = hypot(x - other.x, y - other.y)
}

internal data class QiblaFacade(
    val start: MapOffset,
    val end: MapOffset,
    val distance: Double,
    val facingDegrees: Double,
) {
    fun distanceTo(point: MapOffset): Double {
        val dx = end.x - start.x
        val dy = end.y - start.y
        val t = ((point.x - start.x) * dx + (point.y - start.y) * dy) / (dx * dx + dy * dy)
        val fraction = t.coerceIn(0.0, 1.0)
        return hypot(start.x + dx * fraction - point.x, start.y + dy * fraction - point.y)
    }

    // Perpendicular in the room, not on the projected screen. Undo the
    // projection on the wall's tangent before taking its right angle.
    fun trueFacing(latitude: Double): Double =
        normalizeDegrees(trueMapAngle(facingDegrees - 90, latitude) + 90)
}

/** One polygon, with any courtyards. A MultiPolygon may include other, detached houses. */
internal class QiblaBuilding(private val rings: List<List<MapOffset>>) {
    val walls get() = rings.firstOrNull().orEmpty()

    fun contains(point: MapOffset): Boolean {
        var inside = false
        for (ring in rings) {
            for (index in 1 until ring.size) {
                val a = ring[index - 1]
                val b = ring[index]
                if ((a.y > point.y) == (b.y > point.y)) continue
                val crossing = a.x + (point.y - a.y) * (b.x - a.x) / (b.y - a.y)
                if (crossing > point.x) inside = !inside
            }
        }
        return inside
    }
}

/** All distinct frontages of the building containing the user, nearest first. */
internal fun exteriorQiblaWalls(buildings: List<QiblaBuilding>): List<QiblaFacade> {
    val origin = MapOffset(0.0, 0.0)
    val covering = buildings.filter { it.contains(origin) }
    // A row of flats can have many closer party walls. Look past the wall
    // both where the user faces it and midway along its visible frontage.
    fun outside(sample: MapOffset) = buildings.none { it.contains(sample) }
    val faces = covering.flatMap { building ->
        building.walls.zipWithNext().mapNotNull { (a, b) ->
            qiblaWallSegment(a, b, automatic = true, isOutside = ::outside)
        }
    }.sortedBy { it.distance }
    if (faces.isEmpty()) return emptyList()
    // At vector-tile resolution a long straight frontage can be split into
    // several short, slightly jagged edges. Extend only through shared corners.
    fun extend(tip: MapOffset, other: MapOffset): MapOffset {
        val dx = tip.x - other.x
        val dy = tip.y - other.y
        val length = hypot(dx, dy)
        var best = tip
        var longest = 0.0
        for (building in buildings) {
            val wall = building.walls
            for (i in 1 until wall.size) {
                val next = when (tip) {
                    wall[i - 1] -> wall[i]
                    wall[i] -> wall[i - 1]
                    else -> continue
                }
                val x = next.x - tip.x
                val y = next.y - tip.y
                val along = (dx * x + dy * y) / length
                val across = abs(dx * y - dy * x) / length
                // About two degrees, with at most 60 cm of lateral displacement.
                if (along <= longest || along > 35.0 || across > minOf(.6, along * .035)) continue
                longest = along
                best = next
            }
        }
        return best
    }
    fun frontage(face: QiblaFacade): QiblaFacade {
        var result = face
        repeat(2) {
            val a = extend(result.start, result.end)
            val b = extend(result.end, result.start)
            if (a == result.start && b == result.end) return result
            result = qiblaWallSegment(a, b, automatic = true, isOutside = ::outside) ?: return result
        }
        return result
    }

    // Map tiles can repeat the same outline. Do not put two hit areas on top
    // of one another, or merge the opposite sides of a narrow building.
    val distinct = mutableListOf<QiblaFacade>()
    for (face in faces) {
        val wall = frontage(face)
        if (distinct.none {
                abs(shortestSignedAngleDegrees(it.facingDegrees, wall.facingDegrees)) < 2.0 &&
                    abs(it.distance - wall.distance) < .7
            }
        ) distinct += wall
    }
    return distinct
}

/** Metre offsets from the user's pin. The side of the pin resolves the two
 * possible normals, independently of the order in which the ends are tapped.
 * A person may trace just part of a long wall. For automatic suggestions
 * require the actual frontage to be directly opposite the pin.
 */
internal fun qiblaWallSegment(
    a: MapOffset,
    b: MapOffset,
    automatic: Boolean = false,
    isOutside: (MapOffset) -> Boolean = { true },
): QiblaFacade? {
    val dx = b.x - a.x
    val dy = b.y - a.y
    val length = hypot(dx, dy)
    if (!length.isFinite() || length < (if (automatic) 6.0 else 1.0)) return null
    val t = -(a.x * dx + a.y * dy) / (length * length)
    if (automatic && t !in 0.0..1.0) return null
    val x = a.x + t * dx
    val y = a.y + t * dy
    val distance = hypot(x, y)
    val facing = mapTouchAngle(x, y, if (automatic) .7 else .25) ?: return null
    if (automatic) {
        if (distance > 35.0) return null
        val beyond = 1.25 / distance
        fun outside(position: Double) = isOutside(
            MapOffset(a.x + position * dx + x * beyond, a.y + position * dy + y * beyond),
        )
        if (!outside(t) || !outside(.5)) return null
    }
    return QiblaFacade(a, b, distance, facing)
}

/** A generous touch target along the segment, including its ends. Corner
 * taps equidistant from different sides should not decide a 90° turn.
 */
internal fun pickQiblaWall(
    walls: List<QiblaFacade>,
    touch: MapOffset,
    metersPerDp: Double,
): QiblaFacade? {
    if (!metersPerDp.isFinite() || metersPerDp <= 0.0) return null
    val hits = walls.map { it to it.distanceTo(touch) }.filter { it.second <= 22 * metersPerDp }
        .sortedBy { it.second }
    val first = hits.firstOrNull() ?: return null
    val second = hits.getOrNull(1)
    if (second != null && second.second - first.second < 3 * metersPerDp) return null
    return first.first
}

/** A relative yaw remains useful for a short uninterrupted turn after a manual sighting. */
internal const val QIBLA_TRACKING_MS = 60_000L
internal const val QIBLA_GYRO_GAP_MS = 500L

internal class QiblaHeadingReference {
    private var lastSampleMs: Long? = null
    private var lastRotation = 0
    private var lastYaw = 0.0
    private var offsetDegrees = 0.0
    private var filter = CompassHeadingFilter()
    private var anchorMs: Long? = null

    val active: Boolean get() = anchorMs != null
    var tilted = false
        private set
    var heading: CompassState? = null
        private set

    fun reset() {
        lastSampleMs = null
        anchorMs = null
        tilted = false
        heading = null
        filter = CompassHeadingFilter()
    }

    fun expiresAtMs(): Long? {
        val sample = lastSampleMs ?: return null
        return minOf(sample + QIBLA_GYRO_GAP_MS, anchorMs?.plus(QIBLA_TRACKING_MS) ?: Long.MAX_VALUE)
    }

    fun canAnchor(nowMs: Long, displayRotation: Int): Boolean {
        val sample = lastSampleMs ?: return false
        return !tilted && displayRotation == lastRotation && nowMs - sample in 0 until QIBLA_GYRO_GAP_MS
    }

    fun anchor(trueHeading: Double, target: Double, nowMs: Long, displayRotation: Int): Boolean {
        if (!trueHeading.isFinite() || !target.isFinite() || !canAnchor(nowMs, displayRotation)) return false
        offsetDegrees = shortestSignedAngleDegrees(lastYaw, trueHeading)
        anchorMs = nowMs
        filter = CompassHeadingFilter()
        updateHeading(nowMs, target)
        return true
    }

    fun sample(yaw: Double, tilt: Float, sampleMs: Long, displayRotation: Int, target: Double) {
        val previous = lastSampleMs
        if (previous != null && sampleMs <= previous || sampleMs < (anchorMs ?: Long.MIN_VALUE)) return
        if (!yaw.isFinite() || !tilt.isFinite() || !target.isFinite()) {
            reset()
            return
        }
        // A sensor restart can jump to an arbitrary yaw while the screen stays on.
        // Allow a quick deliberate turn and a few degrees of timestamp jitter.
        val jumped = previous != null &&
            abs(shortestSignedAngleDegrees(lastYaw, yaw)) > 8.0 + .9 * (sampleMs - previous)
        if (jumped || displayRotation != lastRotation || expiresAtMs()?.let { sampleMs >= it } == true) reset()
        tilted = isPhoneTooTilted(tilt, tilted)
        lastSampleMs = sampleMs
        lastRotation = displayRotation
        lastYaw = yaw
        if (tilted) {
            // At vertical, the projection of the phone's top edge has no azimuth.
            anchorMs = null
            heading = null
        } else if (active) {
            updateHeading(sampleMs, target)
        }
    }

    private fun updateHeading(sampleMs: Long, target: Double) {
        // Anchor once. Never integrate rounded changes and never feed magnetometer
        // samples or a second declination correction into the relative reference.
        filter.update(normalizeDegrees(lastYaw + offsetDegrees), sampleMs, target)
        heading = CompassState(
            hasCompass = true,
            headingDegrees = filter.degrees,
            settledOnTarget = filter.settledOnTarget,
        )
    }
}
