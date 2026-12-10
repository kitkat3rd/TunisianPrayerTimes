package com.tunisianprayertimes.mosque

import android.database.Cursor
import com.tunisianprayertimes.mosque.presence.GeoPoint
import com.tunisianprayertimes.mosque.presence.SilencePolygon
import kotlin.math.cos
import org.json.JSONArray
import org.json.JSONObject

internal data class WalkSegment(val points: JSONArray, val events: JSONArray, val boundaries: JSONArray)

private const val CONTEXT_MS = 120_000L
private const val DAY_MS = 86_400_000L
private const val POINT_LIMIT = 4_800
private const val EVENT_LIMIT = 512
private const val OUTLINE_RADIUS = 300.0

private fun slices(start: Long, anchors: List<Long>): List<LongRange> {
    val end = start + DAY_MS
    val result = mutableListOf<LongRange>()
    for (at in anchors.filter { it in start..end }.sorted()) {
        val first = maxOf(start, at - CONTEXT_MS)
        val last = minOf(end, at + CONTEXT_MS)
        val previous = result.lastOrNull()
        if (previous != null && previous.last >= first) {
            result[result.lastIndex] = previous.first..last
        } else {
            result.add(first..last)
        }
    }
    return result
}

private fun Cursor.forEachInSlice(ranges: List<LongRange>, read: (Int, Long, Cursor) -> Unit) {
    var index = 0
    while (moveToNext()) {
        val at = getLong(0)
        while (at > ranges[index].last) {
            if (++index == ranges.size) return
        }
        if (at >= ranges[index].first) read(index, at, this)
    }
}

/** Reserve the endpoints of every slice, then spread the remaining budget over its interior samples. */
private fun pointBudgets(sizes: LongArray): LongArray {
    if (sizes.sum() <= POINT_LIMIT) return sizes
    val budgets = LongArray(sizes.size) { minOf(sizes[it], 2L) }
    val interior = sizes.sum() - budgets.sum()
    val remaining = POINT_LIMIT - budgets.sum()
    var accumulated = 0L
    for (i in sizes.indices) {
        val previous = accumulated
        accumulated += sizes[i] - budgets[i]
        budgets[i] += accumulated * remaining / interior - previous * remaining / interior
    }
    return budgets
}

private fun sharedEvent(kind: String, labelsSubmitted: Boolean): String? = when (kind) {
    "trial_start" -> "manual_arrival".takeIf { labelsSubmitted }
    "trial_pass" -> "manual_pass".takeIf { labelsSubmitted }
    "trial_exit" -> "manual_departure".takeIf { labelsSubmitted }
    "activation", "release", "activation_failed", "release_failed", "release_overdue",
    "arrival", "departure", "provisional", "route_gap", "manual_arrival", "manual_departure" -> kind
    else -> null
}

/** Reads only selected portions of the existing recorder. All wire timestamps use the original window origin. */
internal fun MosqueReportStore.buildWalkSegment(
    window: String,
    start: Long,
    anchors: List<Long>,
    labelsSubmitted: Boolean,
    trialMarkers: Set<Long> = emptySet(),
): WalkSegment? {
    val ranges = slices(start, anchors)
    if (ranges.isEmpty()) return null
    val where = "window=? AND at BETWEEN ? AND ?"
    val args = arrayOf(window, ranges.first().first.toString(), ranges.last().last.toString())
    val sizes = LongArray(ranges.size)
    db.rawQuery("SELECT at FROM walk_samples WHERE $where AND lon IS NOT NULL ORDER BY at,rowid", args).use { rows ->
        rows.forEachInSlice(ranges) { i, _, _ -> sizes[i]++ }
    }
    if (sizes.all { it == 0L }) return null
    val budgets = pointBudgets(sizes)
    val positions = LongArray(ranges.size)
    val points = JSONArray()
    val locations = ArrayList<GeoPoint>()
    // A clipped interval must never be shown as continuous movement. Reserve gaps and selected markers before
    // distributing the remaining event budget to the observational context.
    val gaps = ranges.indices.filter { sizes[it] > 0L }.drop(1).map { (ranges[it].first - start) to "route_gap" }
    val labels = linkedSetOf<Pair<Long, String>>()
    val markers = linkedSetOf<Pair<Long, String>>()
    val context = linkedSetOf<Pair<Long, String>>()
    val anchorTimes = anchors.toHashSet()
    db.rawQuery("SELECT at,kind,lon,lat,accuracy FROM walk_samples WHERE $where ORDER BY at,rowid", args).use { rows ->
        rows.forEachInSlice(ranges) { i, at, row ->
            val offset = at - start
            val kind = row.getString(1)
            if (row.isNull(2)) {
                sharedEvent(kind, labelsSubmitted && at in trialMarkers)?.let { event ->
                    val target = when {
                        event.startsWith("manual_") -> labels
                        at in anchorTimes || event == "route_gap" -> markers
                        else -> context
                    }
                    if (target.size < EVENT_LIMIT) target.add(offset to event)
                }
            } else {
                val n = sizes[i]
                val position = positions[i]++
                val intervals = budgets[i] - 1
                if (budgets[i] == n || position == 0L ||
                    position * intervals / (n - 1) != (position - 1) * intervals / (n - 1)
                ) {
                    val point = GeoPoint(row.getDouble(3), row.getDouble(2))
                    locations.add(point)
                    points.put(JSONArray().put(offset).put(point.longitude).put(point.latitude)
                        .put(if (row.isNull(4)) JSONObject.NULL else row.getDouble(4)).put(kind))
                }
            }
        }
    }
    val events = JSONArray()
    (gaps + labels + markers + context).distinct().take(EVENT_LIMIT).sortedBy { it.first }.forEach { (at, kind) ->
        events.put(JSONArray().put(at).put(kind))
    }
    val boundaries = JSONArray()
    var vertices = 0
    db.rawQuery("SELECT shape FROM walk_shapes WHERE window=? ORDER BY rowid LIMIT 16", arrayOf(window)).use { rows ->
        while (rows.moveToNext()) {
            val nearby = reportPolygons(JSONObject(rows.getString(0))).filter { it.nearSegment(locations) }
            val added = nearby.sumOf { polygon ->
                (listOf(polygon.exterior) + polygon.holes).sumOf { ring -> ring.size + 1 }
            }
            if (added > 0 && vertices + added <= POINT_LIMIT) {
                boundaries.put(reportGeometry(nearby))
                vertices += added
            }
        }
    }
    return WalkSegment(points, events, boundaries)
}

private fun SilencePolygon.nearSegment(points: List<GeoPoint>): Boolean {
    // Reject distant components cheaply before calculating exact distance to rings.
    val south = exterior.minOf { it.latitude } - OUTLINE_RADIUS / 110_000
    val north = exterior.maxOf { it.latitude } + OUTLINE_RADIUS / 110_000
    val padding = OUTLINE_RADIUS / (110_000 * cos(Math.toRadians(maxOf(kotlin.math.abs(south), kotlin.math.abs(north)))))
    val west = exterior.minOf { it.longitude } - padding
    val east = exterior.maxOf { it.longitude } + padding
    return points.any { it.latitude in south..north && it.longitude in west..east &&
        (contains(it) || boundaryDistance(it) <= OUTLINE_RADIUS) }
}
