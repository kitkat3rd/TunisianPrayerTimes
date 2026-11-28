package com.tunisianprayertimes.mosque.presence

import com.tunisianprayertimes.mosque.presence.AdaptiveVisitDetector.Departure

/** Evidence from one confirmed visit with a measured entrance crossing. All times are elapsed milliseconds. */
internal class EntranceReturn(
    private val polygon: SilencePolygon,
    private val entrance: ExteriorCrossing,
    private val otherPolygons: List<SilencePolygon>,
) {
    private companion object {
        const val STOP_MILLIS = 180_000L
        const val RETURN_MILLIS = 120_000L
        const val INDOOR_GAP_MILLIS = 75_000L
        const val EXTERIOR_PAIR_MILLIS = 12_000L
        const val STOP_RECOVERY_MILLIS = 240_000L
    }

    private var stop: GeoPoint? = null
    private var stopStart = 0L
    private var lastAtStop = 0L
    private var stayed = false
    private var lastClusterReading: Long? = null
    private var previous: PresenceFix? = null
    private var priorWasReliableIndoor = false
    private var lastInside: PresenceFix? = null
    private var closestToEntrance = Double.POSITIVE_INFINITY
    private var crossingExit: Departure? = null
    private class ExteriorFix(val at: Long, val clearance: Double, val accuracy: Double) {
        var middleAt: Long? = null
        var middleClearance = 0.0
    }
    private var firstOutside: ExteriorFix? = null
    private var lastClearance = 0.0
    val returning get() = lastInside != null
    private val exteriorWindow get() = if (crossingExit == Departure.ENTRANCE_CORNER) 20_000L else EXTERIOR_PAIR_MILLIS
    val exteriorCheckUntil get() = firstOutside?.at?.plus(exteriorWindow)

    fun interrupt() {
        lastClusterReading = null
        priorWasReliableIndoor = false
        lastInside = null
        closestToEntrance = Double.POSITIVE_INFINITY
        crossingExit = null
        firstOutside = null
    }

    private fun forgetStop() {
        stop = null
        stayed = false
        interrupt()
    }

    fun observe(fix: PresenceFix, clearance: Double, otherClearance: Double, inHole: Boolean, now: Long): Departure? {
        val at = fix.elapsedRealtimeMillis
        val accuracy = requireNotNull(fix.accuracyMeters)
        val prior = previous
        val priorIndoor = prior.takeIf { priorWasReliableIndoor }
        priorWasReliableIndoor = false
        if (inHole || otherClearance <= accuracy) {
            forgetStop()
            return null
        }
        if (now - at > MAX_DEPARTURE_GAP_MILLIS) {
            interrupt()
            return null
        }
        val reliableIndoor = accuracy <= 15 && clearance < -accuracy
        val clusterAt = lastClusterReading
        // Weak readings can preserve an already observed stay while their centres stay at
        // the same indoor spot. Only a reliable reading there refreshes its recovery deadline.
        if (clusterAt != null && at - clusterAt <= INDOOR_GAP_MILLIS && at - lastAtStop <= STOP_RECOVERY_MILLIS &&
            clearance < 0 && fix.point.distanceFrom(requireNotNull(stop)) <= 12) {
            interrupt()
            lastClusterReading = at
            if (reliableIndoor) {
                lastAtStop = at
                previous = fix
                priorWasReliableIndoor = true
            }
            return null
        }
        lastClusterReading = null
        if (prior != null && (at - prior.elapsedRealtimeMillis > INDOOR_GAP_MILLIS ||
                !fix.point.reachableOnFootFrom(prior.point, at - prior.elapsedRealtimeMillis,
                    accuracy + requireNotNull(prior.accuracyMeters)))) forgetStop()
        if (accuracy > 30) {
            interrupt()
            return null
        }
        previous = fix
        // The walk must reach the door on time. A fully exterior sequence that began on
        // time can finish within its own fixed window while the readings remain outside.
        val finishingExit = clearance > accuracy && exteriorCheckUntil?.let { at <= it } == true
        if (stop != null && at - lastAtStop > RETURN_MILLIS && !finishingExit) forgetStop()
        if (clearance < 0) {
            if (crossingExit != null) interrupt()
            observeIndoors(fix, clearance, accuracy, reliableIndoor, priorIndoor)
            priorWasReliableIndoor = reliableIndoor
            return null
        }
        return if (observeOutdoors(fix, clearance, prior) && now - at <= 5_000) crossingExit else null
    }

    private fun observeOutdoors(fix: PresenceFix, clearance: Double, prior: PresenceFix?): Boolean {
        val at = fix.elapsedRealtimeMillis
        val accuracy = requireNotNull(fix.accuracyMeters)
        val inner = lastInside ?: run {
            if (clearance > accuracy) forgetStop()
            return false
        }
        val maxDistance = if (crossingExit == Departure.ENTRANCE_CORNER) 45 else 25
        if (accuracy > 10 || at - inner.elapsedRealtimeMillis > INDOOR_GAP_MILLIS ||
            fix.point.distanceFrom(entrance.point) > maxDistance) {
            interrupt()
            return false
        }
        if (crossingExit == null) {
            if (clearance == 0.0) return false
            val crossing = polygon.singleExteriorCrossing(inner.point, fix.point)
            crossingExit = when {
                crossing == null || otherPolygons.any { it.crossesBoundary(inner.point, fix.point) } -> null
                crossing.segmentIndex == entrance.segmentIndex && crossing.point.distanceFrom(entrance.point) <= 15 ->
                    Departure.ENTRANCE_RETURN
                polygon.crossingsNearConvexCorner(entrance, crossing, 15.0) -> Departure.ENTRANCE_CORNER
                else -> null
            }
            if (crossingExit == null) {
                interrupt()
                return false
            }
        } else if (prior != null && (at - prior.elapsedRealtimeMillis > EXTERIOR_PAIR_MILLIS ||
                polygon.crossesBoundary(prior.point, fix.point) ||
                otherPolygons.any { it.crossesBoundary(prior.point, fix.point) })) {
            interrupt()
            return false
        }
        if (clearance <= accuracy) {
            firstOutside = null
            return false
        }
        val first = firstOutside
        if (first != null && (at - first.at > exteriorWindow || clearance < lastClearance - 1.0)) {
            interrupt()
            return false
        }
        lastClearance = clearance
        if (first == null) {
            firstOutside = ExteriorFix(at, clearance, accuracy)
            return false
        }
        val span = at - first.at
        if (crossingExit == Departure.ENTRANCE_CORNER) {
            // Adjacent walls can represent different doors. Require three spaced outdoor fixes
            // and outward travel exceeding the two endpoint accuracy radii.
            if (span >= 2_000 && first.middleAt == null && clearance - first.clearance >= 2.0) {
                first.middleAt = at
                first.middleClearance = clearance
            }
            return span >= 8_000 && first.middleAt?.let { at - it >= 2_000 } == true &&
                clearance - first.middleClearance >= 2.0 &&
                clearance - first.clearance > maxOf(8.0, first.accuracy + accuracy)
        }
        return span >= 2_000 && clearance - first.clearance >= 2.0 &&
            clearance - accuracy > first.clearance - first.accuracy
    }

    private fun observeIndoors(fix: PresenceFix, clearance: Double, accuracy: Double, reliableIndoor: Boolean,
        priorIndoor: PresenceFix?) {
        val at = fix.elapsedRealtimeMillis
        val toEntrance = fix.point.distanceFrom(entrance.point)
        if (!stayed && accuracy <= 15 && stop?.let { fix.point.distanceFrom(it) > 12 } == true) forgetStop()
        if (reliableIndoor && toEntrance >= 30) {
            val anchor = stop
            if (anchor == null || !stayed && at - lastAtStop > INDOOR_GAP_MILLIS) {
                stop = fix.point
                stopStart = at
            }
            if (fix.point.distanceFrom(requireNotNull(stop)) <= 12) {
                lastAtStop = at
                stayed = stayed || at - stopStart >= STOP_MILLIS
                interrupt()
                if (stayed) lastClusterReading = at
                return
            }
        }
        val anchor = stop ?: return
        if (!stayed || accuracy > 12 || toEntrance > closestToEntrance + accuracy) {
            interrupt()
            return
        }
        // Require an indoor observation well on the way back before considering any exterior pair.
        val inner = lastInside
        if (inner != null && (polygon.crossesBoundary(inner.point, fix.point) ||
                otherPolygons.any { it.crossesBoundary(inner.point, fix.point) })) {
            interrupt()
            return
        }
        if (!returning && (accuracy > 10 || !reliableIndoor)) {
            // A centre just inside a doorway may have a circle slightly across the wall.
            // Require independent, recent inward-side evidence of a substantial walk toward it.
            if (clearance + accuracy > 2 || toEntrance > 25 || priorIndoor == null ||
                at - priorIndoor.elapsedRealtimeMillis > 45_000 ||
                priorIndoor.point.distanceFrom(entrance.point) - toEntrance <
                    maxOf(20.0, requireNotNull(priorIndoor.accuracyMeters) + accuracy) ||
                polygon.crossesBoundary(priorIndoor.point, fix.point) ||
                otherPolygons.any { it.crossesBoundary(priorIndoor.point, fix.point) }) {
                interrupt()
                return
            }
        }
        if (!returning && (toEntrance > 35 ||
                anchor.distanceFrom(entrance.point) - toEntrance < maxOf(20.0, 2 * accuracy))) return
        closestToEntrance = minOf(closestToEntrance, toEntrance)
        lastInside = fix
    }
}
