package com.tunisianprayertimes.mosque

import com.tunisianprayertimes.mosque.presence.SilencePolygon
import kotlin.math.cos
import kotlin.math.hypot
import org.json.JSONArray
import org.json.JSONObject

/** [heard] holds the readings left out of [points] because the phone had not moved: their time, never a position. */
internal data class WalkSegment(val points: JSONArray, val events: JSONArray, val boundaries: JSONArray, val heard: JSONArray)

private const val CONTEXT_MS = 120_000L
private const val DAY_MS = 86_400_000L
private const val POINT_LIMIT = 4_800
private const val TRAVEL_LIMIT = 800
private const val EVENT_LIMIT = 512

/** Past this many readings left out, the walk keeps this many, evenly spread over them. */
private const val HEARD_LIMIT = 4_800

/** Away from an event, a fix is sent only when the phone has moved this far from the last fix sent. */
internal const val WALK_STEP_METERS = 20.0

/** Nothing recorded for [CONTEXT_MS] and then a fix this far away: the route between the two is not known. */
private const val UNKNOWN_ROUTE_METERS = 100.0

private fun metersBetween(latitude: Double, longitude: Double, otherLatitude: Double, otherLongitude: Double): Double {
    val east = Math.toRadians(otherLongitude - longitude) * cos(Math.toRadians((latitude + otherLatitude) / 2))
    return hypot(east, Math.toRadians(otherLatitude - latitude)) * 6_371_000.0
}

/** The two minutes on each side of every event and of the visit, merged where they meet. */
private fun slices(span: LongRange, anchors: List<Long>, visit: LongRange?): List<LongRange> {
    val wanted = anchors.filter { it in span }.map { it..it } +
        listOfNotNull(visit?.takeIf { it.first <= span.last && it.last >= span.first })
    val result = mutableListOf<LongRange>()
    for (part in wanted.sortedBy { it.first }) {
        val first = maxOf(span.first, part.first - CONTEXT_MS)
        val last = minOf(span.last, part.last + CONTEXT_MS)
        val previous = result.lastOrNull()
        if (previous != null && previous.last >= first) {
            result[result.lastIndex] = previous.first..maxOf(previous.last, last)
        } else {
            result.add(first..last)
        }
    }
    return result
}

/** The words of the detector and of the phone that a walk carries, as the server knows them. */
private val SHARED_EVENTS = setOf(
    "activation", "release", "activation_failed", "release_failed", "release_overdue",
    "arrival", "departure", "provisional", "manual_arrival", "manual_departure",
    "precise", "balanced", "parked", "request_accepted", "unanswered", "location_off", "location_on", "motion",
    "visit_quiet", "visit_heard", "visit_handover", "visit_lapsed", "timetable", "timetable_end_visit",
    "timetable_end_away", "look", "look_unsure", "no_answer", "extra_time",
    "saver_on", "saver_off", "screen_on", "screen_off", "idle_on", "idle_off",
    "display_on", "display_off", "display_doze", "availability_lost", "availability_back", "observing",
    // Why the engine turned GPS on, how each look ended, and how soon it gave a reading of 30 m or better.
    "gps_first", "gps_wake", "gps_routine", "gps_motion", "gps_moving", "gps_approach", "gps_entry", "gps_arrival",
    "gps_return", "gps_leaving", "gps_exterior", "gps_visit_coarse", "gps_visit_edge", "gps_visit_quiet", "gps_window",
    "gps_end_far", "gps_end_rest", "gps_end_inside", "gps_end_time", "gps_end_other",
    "gps_fix_lt5", "gps_fix_lt10", "gps_fix_lt20", "gps_fix_ge20", "gps_fix_none",
    // From detector 7: a precise request that was slow to start and was left running, and a reading that came
    // after the limit for "no answer" and was used.
    "slow_gps_start", "reading_late_gps", "reading_late",
)

/** Reserve the endpoints of every slice, then spread the remaining budget over its interior samples. */
private fun pointBudgets(sizes: LongArray, limit: Int): LongArray {
    if (sizes.sum() <= limit) return sizes
    val budgets = LongArray(sizes.size) { minOf(sizes[it], 2L) }
    val interior = sizes.sum() - budgets.sum()
    val remaining = limit - budgets.sum()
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
    in SHARED_EVENTS -> kind
    else -> null
}

/**
 * The walk of one prayer window as the recorder holds it, without what repeats: every fix within two minutes of an
 * event and through the whole [visit], and elsewhere a fix only when the phone has moved since the last one sent.
 * A stay outside the visit is one point. The fixes of the stay that are left out go to [WalkSegment.heard] without
 * their position, so a reviewer knows that the location answered.
 *
 * [span] is the part of the recording this walk covers, and [outline] the public outline of its mosque. All wire
 * timestamps use the original window origin.
 */
internal fun MosqueReportStore.buildWalkSegment(
    window: String,
    start: Long,
    anchors: List<Long>,
    labelsSubmitted: Boolean,
    outline: List<SilencePolygon>,
    trialMarkers: Set<Long> = emptySet(),
    span: LongRange = start..start + DAY_MS,
    visit: LongRange? = null,
): WalkSegment? {
    if (outline.isEmpty()) return null
    val detail = slices(span, anchors, visit)
    val where = "window=? AND at BETWEEN ? AND ?"
    val args = arrayOf(window, span.first.toString(), span.last.toString())
    val sizes = LongArray(detail.size)
    val travel = ArrayList<Long>()
    val repeats = ArrayList<Long>()
    // A line must never join two fixes when the phone was somewhere unknown between them.
    val gaps = mutableListOf<Pair<Long, String>>()
    db.rawQuery(
        "SELECT at,lat,lon,accuracy,rowid FROM walk_samples WHERE $where AND lon IS NOT NULL ORDER BY at,rowid", args,
    ).use { rows ->
        var slice = 0
        var seen = false
        var seenAt = 0L
        var seenLatitude = 0.0
        var seenLongitude = 0.0
        var sent = false
        var sentLatitude = 0.0
        var sentLongitude = 0.0
        while (rows.moveToNext()) {
            val at = rows.getLong(0)
            val latitude = rows.getDouble(1)
            val longitude = rows.getDouble(2)
            if (seen && at - seenAt > CONTEXT_MS &&
                metersBetween(seenLatitude, seenLongitude, latitude, longitude) > UNKNOWN_ROUTE_METERS
            ) gaps.add((at - start) to "route_gap")
            seen = true
            seenAt = at
            seenLatitude = latitude
            seenLongitude = longitude
            while (slice < detail.size && at > detail[slice].last) slice++
            if (slice < detail.size && at >= detail[slice].first) {
                sizes[slice]++
            } else {
                // A fix that lies within its own uncertainty of the last one sent says nothing new.
                val step = maxOf(WALK_STEP_METERS, if (rows.isNull(3)) 0.0 else rows.getDouble(3))
                if (sent && metersBetween(sentLatitude, sentLongitude, latitude, longitude) <= step) {
                    repeats.add(rows.getLong(4))
                    continue
                }
                travel.add(rows.getLong(4))
            }
            sent = true
            sentLatitude = latitude
            sentLongitude = longitude
        }
    }
    val moving =
        if (travel.size <= TRAVEL_LIMIT) travel.toHashSet()
        else List(TRAVEL_LIMIT) { travel[(it.toLong() * (travel.size - 1) / (TRAVEL_LIMIT - 1)).toInt()] }.toHashSet()
    if (moving.isEmpty() && sizes.all { it == 0L }) return null
    val still =
        if (repeats.size <= HEARD_LIMIT) repeats.toHashSet()
        else List(HEARD_LIMIT) { repeats[(it.toLong() * (repeats.size - 1) / (HEARD_LIMIT - 1)).toInt()] }.toHashSet()
    val budgets = pointBudgets(sizes, POINT_LIMIT - moving.size)
    val positions = LongArray(detail.size)
    val points = JSONArray()
    val heard = JSONArray()
    // Reserve gaps and selected markers before distributing the remaining event budget to the observational context.
    val labels = linkedSetOf<Pair<Long, String>>()
    val markers = linkedSetOf<Pair<Long, String>>()
    val context = linkedSetOf<Pair<Long, String>>()
    val anchorTimes = anchors.toHashSet()
    db.rawQuery("SELECT at,kind,lon,lat,accuracy,rowid,age,speed FROM walk_samples WHERE $where ORDER BY at,rowid", args).use { rows ->
        var slice = 0
        while (rows.moveToNext()) {
            val at = rows.getLong(0)
            val offset = at - start
            val kind = rows.getString(1)
            if (rows.isNull(2)) {
                sharedEvent(kind, labelsSubmitted && at in trialMarkers)?.let { event ->
                    val target = when {
                        event.startsWith("manual_") -> labels
                        at in anchorTimes -> markers
                        else -> context
                    }
                    if (target.size < EVENT_LIMIT) target.add(offset to event)
                }
                continue
            }
            while (slice < detail.size && at > detail[slice].last) slice++
            val inSlice = slice < detail.size && at >= detail[slice].first
            val send =
                if (inSlice) {
                    val n = sizes[slice]
                    val position = positions[slice]++
                    val intervals = budgets[slice] - 1
                    budgets[slice] == n || position == 0L ||
                        position * intervals / (n - 1) != (position - 1) * intervals / (n - 1)
                } else {
                    rows.getLong(5) in moving
                }
            // A reading left out because the phone had not moved is the same point without its position.
            val left = !send && !inSlice && rows.getLong(5) in still
            if (send || left) {
                val reading = JSONArray().put(offset)
                if (send) reading.put(rows.getDouble(2)).put(rows.getDouble(3))
                reading.put(if (rows.isNull(4)) JSONObject.NULL else rows.getDouble(4)).put(kind)
                // The age of the reading, then its speed. A reading recorded before these existed has neither.
                if (!rows.isNull(6) || !rows.isNull(7)) reading.put(if (rows.isNull(6)) JSONObject.NULL else rows.getLong(6))
                if (!rows.isNull(7)) reading.put(Math.round(rows.getDouble(7) * 100) / 100.0)
                (if (send) points else heard).put(reading)
            }
        }
    }
    val events = JSONArray()
    (gaps + labels + markers + context).distinct().take(EVENT_LIMIT).sortedBy { it.first }.forEach { (at, kind) ->
        events.put(JSONArray().put(at).put(kind))
    }
    return WalkSegment(points, events, JSONArray().put(reportGeometry(outline)), heard)
}
