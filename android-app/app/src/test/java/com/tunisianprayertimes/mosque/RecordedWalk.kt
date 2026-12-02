package com.tunisianprayertimes.mosque

import com.tunisianprayertimes.mosque.presence.AdaptiveObservation
import com.tunisianprayertimes.mosque.presence.AdaptiveObservation.Sampling
import com.tunisianprayertimes.mosque.presence.GeoPoint
import com.tunisianprayertimes.mosque.presence.PresenceFix
import com.tunisianprayertimes.mosque.presence.SilenceArea
import com.tunisianprayertimes.mosque.presence.SilencePolygon
import java.io.BufferedReader

/**
 * A walk recorded on a phone, in an anonymised metre grid: `polygon`, `window start end`, `actual silenced released`,
 * then `f time x y accuracy source` location readings and `s time` steps. Times are milliseconds from the first
 * row. The source says who received the reading: the monitor (M), the debug route recorder (R) or both (B).
 */
internal class RecordedWalk(
    val id: Int,
    val area: SilenceArea,
    val fixes: List<Fix>,
    val steps: List<Long>,
    val windowStart: Long,
    val windowEnd: Long,
    val actualSilenced: Long?,
    val actualReleased: Long?,
) {
    /** [clearance] is negative inside the outline. */
    class Fix(val at: Long, val point: GeoPoint, val accuracy: Double, val clearance: Double)

    /** The first reading inside the outline. */
    val firstInside = fixes.firstOrNull { it.clearance < 0 }?.at
    /** The first reading outside after the last one well inside, so a walk along the wall does not move it. */
    val leftAt: Long? = fixes.indexOfLast { it.clearance <= -10 }.takeIf { it >= 0 }?.let { deep ->
        fixes.drop(deep).firstOrNull { it.clearance >= 0 }?.at
    }
    /**
     * The first reading outside after the last one inside: later than [leftAt] when the walk out follows the
     * wall, and null when the recording ends indoors.
     */
    val goneAt: Long? = fixes.indexOfLast { it.clearance < 0 }.takeIf { it >= 0 }?.let { fixes.getOrNull(it + 1)?.at }
    val end = maxOf(fixes.lastOrNull()?.at ?: 0, steps.lastOrNull() ?: 0)

    companion object {
        private fun point(x: Double, y: Double) = GeoPoint(y / 110_574.28, x / 111_319.49)

        fun read(source: BufferedReader): RecordedWalk {
            var id = 0
            var outline: SilencePolygon? = null
            var window = 0L to Long.MAX_VALUE / 4
            var actual: Pair<Long?, Long?> = null to null
            val fixes = mutableListOf<Fix>()
            val steps = mutableListOf<Long>()
            source.useLines { lines ->
                for (line in lines) {
                    val row = line.trim().split(' ')
                    when (row[0]) {
                        "walk" -> id = row[1].toInt()
                        "polygon" -> outline = SilencePolygon(row.drop(1).map {
                            val (x, y) = it.split(',')
                            point(x.toDouble(), y.toDouble())
                        })
                        "window" -> window = row[1].toLong() to row[2].toLong()
                        "actual" -> actual = row[1].toLongOrNull() to row[2].toLongOrNull()
                        "s" -> steps += row[1].toLong()
                        "f" -> {
                            val shape = requireNotNull(outline) { "polygon must precede readings" }
                            val position = point(row[2].toDouble(), row[3].toDouble())
                            val distance = shape.boundaryDistance(position)
                            fixes += Fix(row[1].toLong(), position, row[4].toDouble(),
                                if (shape.contains(position)) -distance else distance)
                        }
                    }
                }
            }
            return RecordedWalk(id, SilenceArea("recorded", 1, listOf(requireNotNull(outline))), fixes, steps,
                window.first, window.second, actual.first, actual.second)
        }
    }
}

/**
 * Feeds a recorded walk to the engine the way the location service would: every reading while the engine asks
 * for precise sampling, one about every [balancedIntervalMillis] otherwise, and none while parked. The motion
 * sensor is taken to fire after eight recorded steps in eight seconds, and [geofences] at the given times.
 * The recordings were made with the satellite receiver already on for the route recorder, which flatters a
 * balanced request. [coarseBalanced] gives every balanced reading the 60 m radius of one taken without it.
 */
internal class WalkReplay(
    private val walk: RecordedWalk,
    private val balancedIntervalMillis: Long = 27_000,
    private val motionSensor: ((AdaptiveObservation, Long) -> Unit)? = null,
    private val geofences: List<Pair<Long, Int>> = emptyList(),
    private val coarseBalanced: Boolean = false,
    private val visitBalancedIntervalMillis: Long = balancedIntervalMillis,
) {
    class Change(val at: Long, val silent: Boolean, val state: String)

    val changes = mutableListOf<Change>()
    val notes = mutableListOf<String>()
    var preciseMillis = 0L
        private set
    var delivered = 0
        private set
    var stoppedAt: Long? = null
        private set

    /** Milliseconds the phone was audible between [from] and [until]. */
    fun audible(from: Long, until: Long) = span(from, until, silent = false)
    fun silent(from: Long, until: Long) = span(from, until, silent = true)

    private fun span(from: Long, until: Long, silent: Boolean): Long {
        var total = 0L
        var state = false
        var cursor = from
        for (change in changes) {
            if (change.at >= until) break
            if (change.at > cursor) {
                if (state == silent) total += change.at - cursor
                cursor = change.at
            }
            state = change.silent
        }
        if (until > cursor && state == silent) total += until - cursor
        return total
    }

    fun run(): WalkReplay {
        val engine = AdaptiveObservation(listOf(walk.area), 0)
        engine.observationEnd = Long.MAX_VALUE / 4
        engine.wakeCoverageUntil = engine.observationEnd
        var active = walk.windowStart <= 0
        engine.period(active, 0)
        engine.start(0, forceBurst = true)
        var generation = -1L
        var requestedAt = 0L
        var firstOfRequest = true
        var lastDelivered = Long.MIN_VALUE / 4
        var clock = 0L
        var silent = false
        var state = ""
        val stepWindow = ArrayDeque<Long>()
        var nextStep = 0
        var motionArmedAt = 0L

        fun settle(at: Long) {
            if (engine.generation != generation) {
                generation = engine.generation
                engine.accepted(generation, at)
                requestedAt = at
                firstOfRequest = true
            }
            val described = buildString {
                append(engine.sampling.name.lowercase())
                engine.detector.arrival?.let { append(" arrival=").append(it) }
                if (engine.detector.tentativeUntil != null) append(" tentative")
                engine.detector.departureOnLastFix?.let { append(" departure=").append(it) }
            }
            if (described != state) {
                notes += "${at / 1000.0} $described"
                state = described
            }
            if (engine.desired != silent) {
                silent = engine.desired
                changes += Change(at, silent, described)
            }
        }

        fun advance(to: Long) {
            while (clock < to) {
                val next = minOf(to, clock + 1_000)
                if (engine.sampling == Sampling.PRECISE) preciseMillis += next - clock
                clock = next
                val open = clock >= walk.windowStart && (clock < walk.windowEnd || engine.detector.arrival != null)
                if (open != active) {
                    active = open
                    engine.period(active, clock)
                }
                engine.detector.pastScheduledEnd = active && clock >= walk.windowEnd
                // The service arms the wake-up motion sensor while the engine asks for it, and again half a
                // minute after it has fired. Steps reach the app only while it is armed.
                var armed = motionSensor != null && engine.watchesMotion && clock >= motionArmedAt
                if (motionSensor != null) engine.motionWatched(armed, clock)
                while (nextStep < walk.steps.size && walk.steps[nextStep] <= clock) {
                    val step = walk.steps[nextStep++]
                    stepWindow.addLast(step)
                    while (stepWindow.first() < step - 8_000) stepWindow.removeFirst()
                    if (motionSensor != null && armed && stepWindow.size >= 8) {
                        motionSensor.invoke(engine, clock)
                        motionArmedAt = clock + 30_000
                        armed = false
                        settle(clock)
                    }
                }
                engine.tick(clock)
                settle(clock)
            }
        }

        settle(0)
        val geofence = geofences.filter { it.first < walk.end }
        var fence = 0
        for (fix in walk.fixes) {
            if (stoppedAt != null) break
            while (fence < geofence.size && geofence[fence].first <= fix.at) {
                advance(geofence[fence].first)
                engine.geofence(clock, geofence[fence].second)
                settle(clock)
                fence++
            }
            advance(fix.at)
            // The monitor stops for good once a visit that outlived its window has ended.
            if (clock >= walk.windowEnd && !active) {
                stoppedAt = clock
                break
            }
            val interval = when (engine.sampling) {
                Sampling.PARKED -> continue
                Sampling.PRECISE -> 1_800L
                Sampling.BALANCED -> if (engine.detector.confirmedAreaId != null) visitBalancedIntervalMillis else balancedIntervalMillis
            }
            val due = if (firstOfRequest) fix.at >= requestedAt + 200 else fix.at - lastDelivered >= interval
            if (!due) continue
            firstOfRequest = false
            lastDelivered = fix.at
            delivered++
            val accuracy = if (coarseBalanced && engine.sampling == Sampling.BALANCED) maxOf(fix.accuracy, 60.0) else fix.accuracy
            engine.observe(PresenceFix(fix.point, accuracy, fix.at), fix.at)
            settle(fix.at)
        }
        return this
    }
}
