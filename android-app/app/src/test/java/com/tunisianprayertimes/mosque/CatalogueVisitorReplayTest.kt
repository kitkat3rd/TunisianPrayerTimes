package com.tunisianprayertimes.mosque

import com.tunisianprayertimes.mosque.presence.*
import java.io.File
import kotlin.math.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

/** Reproducible visitor and exterior routes through actual approved footprints of different sizes. */
class CatalogueVisitorReplayTest {
    private data class Crossing(val polygon: SilencePolygon, val origin: GeoPoint, val east: Double,
        val north: Double, val depth: Double) {
        fun point(inward: Double, along: Double = 0.0): GeoPoint {
            val dx = east * inward - north * along
            val dy = north * inward + east * along
            return GeoPoint(origin.latitude + dy / 110_900,
                origin.longitude + dx / (111_320 * cos(Math.toRadians(origin.latitude))))
        }
    }

    private fun crossing(polygon: SilencePolygon): Crossing? {
        val ring = polygon.exterior
        val sides = ring.indices.map { ring[it] to ring[(it + 1) % ring.size] }
            .sortedByDescending { (a, b) -> a.distanceFrom(b) }
        for (depth in listOf(16.0, 10.0, 6.0)) for ((a, b) in sides) {
            val (east, north) = project(b, a)
            val length = hypot(east, north)
            // Some catalogues divide a long straight frontage into short segments.
            if (length < 1) continue
            val origin = GeoPoint((a.latitude + b.latitude) / 2, (a.longitude + b.longitude) / 2)
            for (sign in listOf(1, -1)) {
                val path = Crossing(polygon, origin, -sign * north / length, sign * east / length, depth)
                if ((-65..depth.toInt() step 2).all { polygon.contains(path.point(it.toDouble())) == (it > 0) } &&
                    polygon.boundaryDistance(path.point(depth)) > 0.65 * depth) return path
            }
        }
        return null
    }

    private data class Route(val walk: RecordedWalk, val crossed: Long, val exit: Long)

    private fun route(area: SilenceArea, path: Crossing, pace: Double, exterior: Boolean): Route {
        val fixes = mutableListOf<RecordedWalk.Fix>()
        val steps = mutableListOf<Long>()
        var crossed = -1L
        var exit = -1L
        fun reading(depth: Double, moving: Boolean) {
            val second = fixes.size
            val at = second * 1_000L
            if (depth > 0 && crossed < 0) crossed = at
            if (depth <= 0 && crossed >= 0 && exit < 0) exit = at
            // Repeatable metre-scale correlated drift in addition to the reported uncertainty.
            val point = path.point(depth + 1.2 * sin(second / 4.0), 0.8 * cos(second / 5.0))
            val distance = path.polygon.boundaryDistance(point)
            fixes += RecordedWalk.Fix(at, point, 5.0, if (path.polygon.contains(point)) -distance else distance)
            if (moving) steps += at + 500
        }
        val seat = if (exterior) -4.5 else path.depth
        var position = -65.0
        while (position < seat) {
            reading(position, true)
            position += 1.2
        }
        repeat(210) { reading(seat, false) }
        position = seat
        while (position > -55) {
            reading(position, true)
            position -= pace
        }
        repeat(120) { reading(-55.0, false) }
        return Route(RecordedWalk(0, area, fixes, steps, 0, 1_800_000L, null, null), crossed, exit)
    }

    @Test fun visitsAndPavementStopsAcrossApprovedMosqueShapes() {
        val catalog = parseMosqueCatalog(JSONObject(File("src/main/assets/" + MosqueRepository.ASSET_PATH).readText()))
        val ids = listOf("TN00074", "TN01775", "TN03564", "TN00303", "TN01771", "TN01772", "TN01751",
            "TN05353", "TN00018", "TN00019", "TN00021", "TN02353", "TN01703", "TN00251", "TN00461", "TN01437")
        val entries = mutableListOf<Double>()
        val releases = mutableListOf<Double>()
        val outsideQuiet = mutableListOf<Double>()
        for (id in ids) {
            val mosque = catalog.mosques.single { it.id == id }
            val polygons = mosque.approvedPolygons()
            val path = requireNotNull(polygons.firstNotNullOfOrNull(::crossing)) { id }
            val area = SilenceArea(id, 1, polygons)
            for (coarse in listOf(false, true)) for (sensor in listOf(false, true)) {
                val motion = if (sensor) { e: AdaptiveObservation, at: Long -> e.motion(at); Unit } else null
                for (speed in listOf(.3, 1.2)) {
                    val trip = route(area, path, speed, false)
                    val replay = WalkReplay(trip.walk, 55_000, motion, coarseBalanced = coarse,
                        visitBalancedIntervalMillis = 15_000).run()
                    val label = "$id coarse=$coarse motion=$sensor exit speed=$speed"
                    val first = requireNotNull(replay.changes.firstOrNull { it.silent }) { label }
                    assertTrue("$label missed the seated visitor", first.at <= trip.crossed + 90_000)
                    assertEquals("$label audible at prayer", 0L,
                        replay.audible(trip.crossed + 90_000, trip.exit - 40_000))
                    val last = replay.changes.last()
                    assertFalse("$label remained silent after walking away", last.silent)
                    assertTrue("$label released before the door", last.at >= trip.exit - 2_000)
                    entries += (first.at - trip.crossed) / 1000.0
                    releases += (last.at - trip.exit) / 1000.0
                    if (System.getenv("MOSQUE_ROUTE_DETAIL") == id) println("$label door=${trip.exit / 1000} " +
                        "release=${last.at / 1000}: ${replay.notes}")
                }
                for (strict in listOf(false, true)) {
                    val trip = route(area.copy(requireStrongerEvidence = strict), path, 1.2, true)
                    val replay = WalkReplay(trip.walk, 55_000, motion, coarseBalanced = coarse,
                        visitBalancedIntervalMillis = 15_000).run()
                    assertFalse("$id confirmed on the pavement", replay.notes.any { "arrival=" in it })
                    val quiet = replay.silent(0, trip.walk.end)
                    assertTrue("$id strict=$strict quiet=$quiet", quiet <= if (strict) 0L else 46_000L)
                    outsideQuiet += quiet / 1000.0
                }
            }
        }
        assertTrue("slowest release: ${releases.max()}", releases.max() <= 60.0)
        assertTrue("90th percentile exit", releases.sorted()[(releases.size * .9).toInt()] <= 30.0)
        println("Approved footprints=${ids.size}, visits=${entries.size}, exterior controls=${outsideQuiet.size}, " +
            "latest onset=${entries.max()} s, worst release=${releases.max()} s, " +
            "p90 release=${releases.sorted()[(releases.size * .9).toInt()]} s, longest outside silence=${outsideQuiet.max()} s")
    }
}
