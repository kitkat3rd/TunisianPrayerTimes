package com.tunisianprayertimes.mosque.replay

import com.tunisianprayertimes.mosque.presence.AdaptiveVisitDetector
import com.tunisianprayertimes.mosque.presence.GeoPoint
import com.tunisianprayertimes.mosque.presence.MAX_DEPARTURE_GAP_MILLIS
import com.tunisianprayertimes.mosque.presence.PresenceFix
import com.tunisianprayertimes.mosque.presence.SilenceArea
import com.tunisianprayertimes.mosque.presence.SilencePolygon
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import kotlin.system.exitProcess

private fun seconds(ms: Long) = String.format(Locale.ROOT, "%.1f s", ms / 1_000.0)

private fun ring(array: JSONArray): List<GeoPoint> = List(array.length()) { index ->
    val coordinate = array.getJSONArray(index)
    GeoPoint(latitude = coordinate.getDouble(1), longitude = coordinate.getDouble(0))
}

private fun area(index: Int, input: JSONObject): SilenceArea {
    val geometry = if (input.optString("type") == "Feature") input.getJSONObject("geometry") else input
    val coordinates = geometry.getJSONArray("coordinates")
    val parts = when (geometry.getString("type")) {
        "Polygon" -> listOf(coordinates)
        "MultiPolygon" -> List(coordinates.length(), coordinates::getJSONArray)
        else -> error("Expected a GeoJSON Polygon, MultiPolygon or a Feature carrying one.")
    }
    return SilenceArea(index.toString(), 0, parts.map { rings ->
        SilencePolygon(ring(rings.getJSONArray(0)), (1 until rings.length()).map { ring(rings.getJSONArray(it)) })
    })
}

internal data class ReplayEvent(val at: Long, val kind: String, val detail: String = "") {
    fun display() = "+${seconds(at)}  $kind" + if (detail.isEmpty()) "" else " ($detail)"
}

internal data class SelectedWalk(
    val fixes: List<PresenceFix>,
    val captured: List<SilenceArea>,
    val events: List<ReplayEvent>,
    val recordedPoints: Int,
    val selection: String,
) {
    companion object {
        fun read(input: JSONObject): SelectedWalk {
            val fields = input.optJSONObject("fields") ?: input.optJSONObject("payload") ?: input
            val points = fields.getJSONArray("points")
            val fixes = buildList {
                for (i in 0 until points.length()) {
                    val p = points.getJSONArray(i)
                    // QA route samples and rejected provider callbacks were never accepted detector inputs.
                    if (p.getString(4) != "used") continue
                    val accuracy = p.optDouble(3)
                    if (!accuracy.isFinite() || accuracy <= 0) continue
                    val fix = PresenceFix(GeoPoint(p.getDouble(2), p.getDouble(1)), accuracy, p.getLong(0))
                    require(fix.point.isValid() && fix.elapsedRealtimeMillis >= 0) { "Invalid accepted fix at index $i." }
                    add(fix)
                }
            }.sortedBy { it.elapsedRealtimeMillis }
            val shapes = fields.getJSONArray("boundaries")
            val captured = List(shapes.length()) { i -> area(i + 1, shapes.getJSONObject(i)) }
            val events = fields.getJSONArray("events")
            return SelectedWalk(fixes, captured, List(events.length()) { i ->
                val e = events.getJSONArray(i)
                ReplayEvent(e.getLong(0), e.getString(1))
            }.sortedBy { it.at }, points.length(), fields.optString("selection", "legacy"))
        }
    }

    fun corrected(proposal: JSONObject, selected: Int?): List<SilenceArea> {
        if (captured.isEmpty()) {
            require(selected == null) { "This walk has no captured outline to replace." }
            return listOf(area(1, proposal))
        }
        val number = selected ?: if (captured.size == 1) 1 else
            error("This walk has ${captured.size} captured outlines. Select the outline to replace with --boundary N (1-based).")
        require(number in 1..captured.size) { "The selected captured outline is outside 1..${captured.size}." }
        return captured.toMutableList().apply { set(number - 1, area(number, proposal)) }
    }

    fun replay(areas: List<SilenceArea>): List<ReplayEvent> {
        val detector = AdaptiveVisitDetector(areas)
        val changes = mutableListOf<ReplayEvent>()
        var knownArea: String? = null
        var wasTentative = false
        fun record(at: Long) {
            val current = detector.confirmedAreaId
            if (knownArea != current) {
                knownArea?.let { changes += ReplayEvent(at, "departure", "outline $it") }
                current?.let { changes += ReplayEvent(at, "arrival", "outline $it, ${detector.arrival}") }
                knownArea = current
            }
            val tentative = detector.tentativeUntil != null
            if (tentative != wasTentative) {
                changes += ReplayEvent(at, if (tentative) "provisional start" else "provisional end")
                wasTentative = tentative
            }
        }
        var previous = -1L
        for (fix in fixes) {
            val at = fix.elapsedRealtimeMillis
            // Advance known detector deadlines between fixes, never past the last retained input.
            var elapsed = previous
            while (true) {
                val deadline = listOfNotNull(detector.expiry, detector.tentativeUntil)
                    .filter { it > elapsed && it < at }.minOrNull() ?: break
                detector.tick(deadline)
                record(deadline)
                elapsed = deadline
            }
            detector.observe(fix, now = at, since = 0)
            record(at)
            previous = at
        }
        return changes
    }
}

private const val USAGE = "Walk replay: walk.json [--corrected corrected.geojson] [--boundary N]"

fun main(args: Array<String>) {
    if (args.contentEquals(arrayOf("--help"))) { println(USAGE); return }
    try {
        require(args.isNotEmpty() && args.size % 2 == 1) { USAGE }
        var correction: File? = null
        var boundary: Int? = null
        for (i in 1 until args.size step 2) {
            when (args[i]) {
                "--corrected" -> { require(correction == null) { USAGE }; correction = File(args[i + 1]) }
                "--boundary" -> { require(boundary == null) { USAGE }; boundary = args[i + 1].toInt() }
                else -> error(USAGE)
            }
        }
        require(boundary == null || correction != null) { "--boundary selects the outline to replace with --corrected." }
        val walk = SelectedWalk.read(JSONObject(File(args[0]).readText()))
        val corrected = correction?.let { walk.corrected(JSONObject(it.readText()), boundary) }
        println("Walk selection: ${walk.selection}. Accepted fixes: ${walk.fixes.size} / ${walk.recordedPoints} recorded points.")
        val gaps = walk.fixes.zipWithNext { a, b -> b.elapsedRealtimeMillis - a.elapsedRealtimeMillis }
        if (gaps.isNotEmpty()) println("Longest accepted-fix gap: ${seconds(gaps.max())}. " +
            "Gaps longer than ${seconds(MAX_DEPARTURE_GAP_MILLIS)}: ${gaps.count { it > MAX_DEPARTURE_GAP_MILLIS }}.")
        fun timeline(title: String, events: List<ReplayEvent>) {
            println("\n$title")
            if (events.isEmpty()) println("  None in the retained interval.")
            else events.forEach { println("  ${it.display()}") }
        }
        timeline("Volunteer markers", walk.events.filter { it.kind.startsWith("manual_") })
        timeline("Observed detector and phone events", walk.events.filterNot { it.kind.startsWith("manual_") })
        fun predictions(title: String, areas: List<SilenceArea>) {
            when {
                areas.isEmpty() -> println("\n$title\n  No captured boundary available.")
                walk.fixes.isEmpty() -> println("\n$title\n  No accepted detector fixes available.")
                else -> timeline(title, walk.replay(areas))
            }
        }
        predictions("Predicted detector transitions with captured outlines", walk.captured)
        if (corrected != null) predictions("Predicted transitions with the proposed outline", corrected)
        println("\nThe checkout's detector starts with empty state and normal evidence thresholds. " +
            "A cropped or sparse trace can omit decisive readings. Exported offsets approximate elapsed time. " +
            "Motion, schedule boundaries, process restarts and Android sound changes are outside this replay.")
    } catch (error: Exception) {
        System.err.println("Walk replay failed: ${error.message}")
        exitProcess(2)
    }
}
