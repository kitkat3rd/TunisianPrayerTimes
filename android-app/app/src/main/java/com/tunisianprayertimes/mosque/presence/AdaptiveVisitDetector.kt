package com.tunisianprayertimes.mosque.presence

import kotlin.math.hypot

internal const val MAX_DEPARTURE_GAP_MILLIS = 15_000L

/** Evidence stays in memory, separately for each component of each saved mosque. Times are elapsed milliseconds. */
internal class AdaptiveVisitDetector(areas: List<SilenceArea>) {
    private companion object {
        const val RELIABLE_ACCURACY_METERS = 10.0
        /** Two readings measure a walk only when both are at least this accurate. */
        const val WALK_ACCURACY_METERS = 20.0
        const val BOUNDARY_MARGIN_METERS = 2.0
        const val TEMPORARY_SILENCE_MILLIS = 45_000L
        /** Each reading well on the indoor side keeps temporary silence this much longer, up to the limit. */
        const val TEMPORARY_SUPPORT_MILLIS = 30_000L
        const val TEMPORARY_LIMIT_MILLIS = 150_000L
        const val APPROACH_MILLIS = 60_000L
        /**
         * A reading indoors is a walk in when the phone was outside this recently. Looks at a phone whose
         * balanced readings are coarse come two minutes apart, and the walk in can fall between two of them.
         */
        const val ENTRY_MEMORY_MILLIS = 300_000L
        /** A walker measured approaching is arriving once this near the wall, or as near as their accuracy circle reaches. */
        const val ARRIVING_METERS = 10.0
        /** Temporary silence is lifted by a reading this much farther out than that. */
        const val LEAVING_METERS = 5.0
        /** After silence is lifted, only a reading well indoors can start it again for this long. */
        const val CAUTIOUS_ENTRY_MILLIS = 60_000L
        /** A visitor who has left is not arriving again this soon, wherever their way home passes the wall. */
        const val AFTER_VISIT_MILLIS = 300_000L
        const val WALK_GAP_MILLIS = 10_000L
        /** A brisk walk. Two readings further apart than this allows, beyond their margin, are a leap. */
        const val WALKING_PACE_METERS_PER_SECOND = 2.5
        const val SETTLED_MILLIS = 45_000L
        const val SETTLED_RADIUS_METERS = 10.0
        const val RETURN_MILLIS = 120_000L
        /** A reading this accurate is believed, whichever side of the wall it places the visitor on. */
        const val PRECISE_ACCURACY_METERS = 8.0
        /** Seen indoors, and not ruled out for this long, is a visitor. */
        const val STAY_MILLIS = 25_000L
        const val RESTART_ACCURACY_METERS = 30.0
        /** A phone found indoors is a visitor after this many readings centred inside, this far apart, in this long. */
        const val FOUND_SIGHTINGS = 4
        const val FOUND_SPACING_MILLIS = 20_000L
        const val FOUND_MILLIS = 180_000L
        /** A visit ends when nothing for this long has left room for the visitor still being there. */
        const val VISIT_LAPSE_MILLIS = 900_000L
        /** Past the scheduled end of silence, the visitor has to keep showing up in the readings: this often, */
        const val LATE_LAPSE_MILLIS = 300_000L
        /** and in ones no vaguer than this. */
        const val LATE_ACCURACY_METERS = 100.0
        /** A motion sensor can miss a walk, so its silence holds a release back this long and no longer. */
        const val STILL_HOLD_MILLIS = 180_000L
    }

    enum class Arrival { INSIDE, EDGE, EARLIER_PRECISE, WALKED_IN }
    enum class Departure { CLEAR_OUTSIDE, SUSTAINED_OUTSIDE, WALKED_OUT }
    enum class RestartEvidence { INSIDE, OUTSIDE, INDOOR_ESTIMATES, UNCERTAIN }
    private data class Reading(val point: GeoPoint, val at: Long, val accuracy: Double, val distance: Double) {
        fun separation(other: Reading): Double {
            val (x, y) = project(point, other.point)
            return hypot(x, y)
        }
        fun reachableFrom(previous: Reading) =
            point.reachableOnFootFrom(previous.point, at - previous.at, previous.accuracy + accuracy)
        /** The two positions differ by more than their reported errors explain. */
        fun movedFrom(other: Reading) = separation(other) >= maxOf(8.0, 0.75 * (accuracy + other.accuracy))
        /** The wall is nearer than it was at [other] by more than the two reported errors explain. */
        fun nearerThan(other: Reading) = other.distance - distance >= maxOf(8.0, 0.75 * (accuracy + other.accuracy))
        /** How far from the wall still counts as being at the mosque. */
        val reach get() = maxOf(ARRIVING_METERS, accuracy)
        /** Clearance that separates one side of a wall from jitter across it. */
        val margin get() = maxOf(3.0, accuracy / 2)
        val nearEdge get() = distance <= 3
        val inside get() = distance < -(accuracy + BOUNDARY_MARGIN_METERS)
        val accuracyCircleInside get() = distance < -accuracy
        val shallowInterior get() = accuracy <= RELIABLE_ACCURACY_METERS &&
            distance < -maxOf(BOUNDARY_MARGIN_METERS, accuracy / 2)
        val indoorEstimate get() = accuracy <= 60 && distance < -maxOf(0.0, accuracy - 30.0) / 3.0
        val clearlyOutside get() = distance > accuracy + 8
        val nearby get() = distance > 3 && distance <= accuracy
        /** The accuracy circle reaches the outline, so the visitor may be indoors whatever side the centre is on. */
        val possiblyInside get() = distance <= accuracy
        /**
         * Leaves room for the visitor still being where [place] put them. An accurate reading beyond the wall is
         * believed. A vague one whose circle still covers the place says nothing against it.
         */
        fun couldBeAt(place: Reading) = possiblyInside && (nearEdge || accuracy > PRECISE_ACCURACY_METERS) &&
            separation(place) <= accuracy + place.accuracy
    }

    private class Stop {
        private val readings = ArrayDeque<Reading>()
        val started get() = readings.isNotEmpty()
        fun clear() = readings.clear()
        fun fits(r: Reading) = readings.all { r.separation(it) <= 12 }
        fun add(r: Reading, qualifies: Boolean, edgeException: Boolean = false) {
            if (!qualifies || !fits(r)) clear()
            if (!qualifies) return
            if (edgeException && !r.nearEdge && (!started || r.distance > r.accuracy ||
                    readings.takeLast(2).any { !it.nearEdge })) { clear(); return }
            readings.addLast(r)
            // Keep enough of the current stop for the longest decision, including its first endpoint.
            while (readings.size > 3 && readings[1].at <= r.at - 45_000) readings.removeFirst()
        }
        fun spans(ms: Long) = readings.size >= 3 && readings.last().at - readings.first().at >= ms
        fun hasRestartIndoorEstimates(): Boolean {
            if (readings.size < 2) return false
            val previous = readings[readings.lastIndex - 1]
            val latest = readings.last()
            return previous.distance < -previous.margin && latest.distance < -latest.margin &&
                minOf(previous.accuracy, latest.accuracy) <= RESTART_ACCURACY_METERS
        }

        fun edgeComplete(): Boolean {
            val last = readings.lastOrNull() ?: return false
            val dwell = if (readings.any { it.accuracy > RELIABLE_ACCURACY_METERS }) 25_000L else 15_000L
            if (!last.nearEdge || !spans(dwell)) return false
            // Allow brief edge jitter after corroborated interior readings in this stop.
            var lastInsideAt: Long? = null
            for (index in readings.lastIndex downTo 0) {
                val sample = readings[index]
                if (sample.distance > sample.accuracy) return false
                if (!sample.accuracyCircleInside) continue
                if (lastInsideAt == null) {
                    if (last.at - sample.at > 12_000) return false
                    lastInsideAt = sample.at
                } else if (lastInsideAt - sample.at >= 3_000) {
                    return lastInsideAt - sample.at <= 12_000
                }
            }
            return false
        }
        fun shallowStopComplete() = spans(25_000) && readings.any {
            it.at - readings.first().at >= 1_500 && readings.last().at - it.at >= 1_500
        }
    }

    /**
     * Temporary silence at one polygon. It starts when a walker measured approaching comes within reach of
     * the wall, or at the first reading indoors, and lasts a limited time: someone who walks on is released by
     * a reading that shows them moving away, and a visitor is confirmed by the readings that follow.
     */
    private class Entry(private val first: Reading, private val measured: Boolean) {
        val at get() = first.at
        var until = at + TEMPORARY_SILENCE_MILLIS
            private set
        private var last = first
        /** The first reading indoors. The walk in is measured from it. */
        private var indoors = first.takeIf { it.distance < 0 }
        private var indoorReadings = if (first.distance < 0) 1 else 0
        private var deepSince: Long? = null
        private var walking = true
        var supportsStop = true
            private set
        /** Where the visitor was last seen well indoors, and the readings since that left room for them still being there. */
        private var seen: Reading? = null
        private var latest: Reading? = null
        private var notRuledOut = 0
        /** A leap separates the readings from the walk in that was measured. */
        private var broken = false

        fun interrupt() {
            supportsStop = false
            walking = false
        }

        fun continues(r: Reading, shallowStop: Stop): Boolean {
            val gap = r.at - last.at
            if (!r.reachableFrom(last) || !r.reachableFrom(first)) { supportsStop = false; walking = false; broken = true }
            // The walk in is watched from its first reading indoors. Before the wall, a gap only delays it.
            if (gap > 12_000 && indoors != null) walking = false
            last = r
            // Three balanced readings may take two minutes. Only an uninterrupted stop that
            // started during the temporary window can finish confirming after its deadline.
            if (gap > 75_000 || r.at > at + TEMPORARY_LIMIT_MILLIS) return false
            if (r.at >= until && !(supportsStop && r.shallowInterior && shallowStop.started && shallowStop.fits(r))) return false
            if (r.distance < 0) {
                indoorReadings++
                if (indoors == null) {
                    // Silence that began on the approach lasts as long past the wall as any other.
                    indoors = r
                    until = minOf(at + TEMPORARY_LIMIT_MILLIS, maxOf(until, r.at + TEMPORARY_SILENCE_MILLIS))
                }
                // A centre barely across the wall says little. One well on the indoor side says the
                // visitor is still walking in, so the phone stays silent while such readings continue.
                if (r.accuracy <= WALK_ACCURACY_METERS && r.distance <= -r.margin) {
                    until = minOf(at + TEMPORARY_LIMIT_MILLIS, maxOf(until, r.at + TEMPORARY_SUPPORT_MILLIS))
                }
                return true
            }
            // A reading back outside breaks the walk in. Silence holds while the readings stay at the wall,
            // where indoor jitter and a visitor at the door look alike, and ends once one moves away.
            if (indoors != null) walking = false
            return r.distance <= r.reach + LEAVING_METERS
        }

        /**
         * Seen well indoors after walking in, and since then no reading has ruled out that they stayed. Indoor
         * readings soon grow vague. A vague reading is no sign of leaving, so it cannot count against the visitor.
         */
        fun stayed(r: Reading): Boolean {
            if (r.at >= until) return false
            val place = seen
            // A reading no walker could have reached is a bad one. It says nothing about where the visitor is.
            if (place != null && !r.reachableFrom(latest ?: place)) return false
            if (place == null || !r.couldBeAt(place)) {
                // The whole circle indoors, or an accurate centre well indoors at the end of the measured walk.
                val indoors = r.accuracy <= WALK_ACCURACY_METERS && r.inside ||
                    measured && !broken && r.accuracy <= PRECISE_ACCURACY_METERS && r.distance <= -r.margin
                seen = r.takeIf { indoors }
                latest = null
                notRuledOut = 0
                return false
            }
            latest = r
            notRuledOut++
            return notRuledOut >= 3 && r.at - place.at >= STAY_MILLIS
        }

        /** An unbroken walk from the first indoor reading to two readings well inside, three seconds apart. */
        fun walkedIn(r: Reading): Boolean {
            val entered = indoors
            if (entered == null || !walking || r.accuracy > RELIABLE_ACCURACY_METERS) {
                deepSince = null
                return false
            }
            // Between two strong fixes, the accuracy circle must stay inside. The points can
            // settle on the same coordinates after the measured advance through the entrance.
            if (!r.accuracyCircleInside) {
                deepSince = null
                return false
            }
            if (!r.inside) return false
            val deep = deepSince ?: r.at.also { deepSince = it }
            // From an uncertain edge, require actual inward progress. If the first indoor reading was
            // already well inside, subsequent movement can be in any direction.
            val advance = if (entered.inside) entered.separation(r) else entered.distance - r.distance
            return measured && indoorReadings >= 3 && r.at - deep >= 3_000 && r.at - entered.at >= 8_000 &&
                advance >= maxOf(2.0, minOf(entered.accuracy, r.accuracy) / 2)
        }
    }

    private class Component(val areaId: String, val polygon: SilencePolygon) {
        private val history = ArrayDeque<Reading>()
        private val inside = Stop()
        private val edge = Stop()
        private val drift = Stop()
        private val shallowInterior = Stop()
        /** Recent readings outside this polygon. They outlive gaps and coarse fixes, for five minutes. */
        private val outsideTrail = ArrayDeque<Reading>()
        var entry: Entry? = null
            private set
        private var cautiousUntil = 0L
        private var approachFrom = 0L
        private val spacedInterior = ArrayDeque<Reading>(3)
        private var previousInterior: Reading? = null
        /** Readings centred indoors at one place, with none centred outside between them. */
        private val foundIndoors = ArrayDeque<Reading>(FOUND_SIGHTINGS)
        private var firstDoor: Reading? = null
        private var door: Reading? = null
        private var lastAt: Long? = null
        var arrival: Arrival? = null
            private set

        fun clear() {
            entry = null
            outsideTrail.clear()
            foundIndoors.clear()
            clearMeasurements()
        }

        fun unusableFix() {
            entry?.interrupt()
            clearMeasurements()
        }

        /** Silence was just lifted here. Jitter across the same wall must not bring it straight back. */
        fun beCautious(at: Long) {
            cautiousUntil = at + CAUTIOUS_ENTRY_MILLIS
        }

        fun afterVisit(at: Long) {
            beCautious(at)
            approachFrom = at + AFTER_VISIT_MILLIS
        }

        fun endEntry(at: Long) {
            if (entry == null) return
            entry = null
            shallowInterior.clear()
            beCautious(at)
        }

        fun expireEntry(now: Long) {
            if (entry?.let { now >= it.at + TEMPORARY_LIMIT_MILLIS } == true) endEntry(now)
        }

        private fun clearMeasurements() {
            spacedInterior.clear()
            previousInterior = null
            clearDwellEvidence()
        }

        fun endBurst() {
            // A change of request does not invalidate a fresh exterior fix. The entry checks
            // the actual age, reachability and gaps between delivered fixes.
            clearDwellEvidence(keepShallowStop = entry != null)
        }

        private fun clearDwellEvidence(keepShallowStop: Boolean = false) {
            history.clear()
            inside.clear(); edge.clear(); drift.clear()
            if (!keepShallowStop) shallowInterior.clear()
            firstDoor = null; door = null; lastAt = null; arrival = null
        }

        private fun approaching(): Boolean {
            if (history.size < 6) return false
            val first = history.take(3)
            val last = history.takeLast(3)
            fun median(group: List<Reading>, value: (Reading) -> Double) = group.map(value).sorted()[1]
            val drop = median(first, Reading::distance) - median(last, Reading::distance)
            return drop > maxOf(6.0, median(first, Reading::accuracy) + median(last, Reading::accuracy))
        }

        private fun recordSpacedInterior(r: Reading): Boolean {
            // Keep the ordinary boundary margin for reliable fixes. For every metre of excess
            // uncertainty, require another metre of clearance inside the saved polygon.
            val extraMargin = maxOf(0.0, r.accuracy - RELIABLE_ACCURACY_METERS)
            val requiredClearance = r.accuracy + BOUNDARY_MARGIN_METERS + extraMargin
            if (r.distance >= -requiredClearance) {
                spacedInterior.clear()
                previousInterior = null
                return false
            }
            val previous = previousInterior
            val first = spacedInterior.firstOrNull()
            // Balanced requests ask for one fix per minute. Allow delivery jitter, and require
            // three separated observations so a single delayed fix cannot complete a dense dwell.
            if (previous != null && (r.at - previous.at > 75_000 || !r.reachableFrom(previous)) ||
                first != null && !r.reachableFrom(first)) spacedInterior.clear()
            previousInterior = r
            val latest = spacedInterior.lastOrNull()
            if (latest == null || r.at - latest.at >= 20_000) spacedInterior.addLast(r)
            return spacedInterior.size >= 3
        }

        /**
         * Monitoring can start on a phone already indoors: early for Friday prayer, or staying on between two
         * prayers. Beside a wall, or in a small hall, no reading is sure of it. During the hours of prayer a phone
         * whose best guess stays inside the mosque is taken to be there. The guesses have to agree: one centre
         * outside the wall, or away from the others, and the count starts again.
         */
        private fun foundIndoors(r: Reading): Boolean {
            val first = foundIndoors.firstOrNull()
            // A coarse centre has to stay farther inside as the radius grows. A cluster of
            // guesses in the same part of a hall is stronger than one isolated indoor fix.
            if (!r.indoorEstimate) {
                foundIndoors.clear()
                return false
            }
            if (first != null && (r.at - first.at > FOUND_MILLIS ||
                    r.separation(first) > minOf(15.0, r.accuracy + first.accuracy))) foundIndoors.clear()
            if (foundIndoors.lastOrNull()?.let { r.at - it.at < FOUND_SPACING_MILLIS } != true) {
                foundIndoors.addLast(r)
            }
            val extraDwell = (foundIndoors.maxOf { it.accuracy } - 30.0).coerceAtLeast(0.0) * 2_000
            return foundIndoors.size >= FOUND_SIGHTINGS &&
                r.at - foundIndoors.first().at >= (FOUND_SIGHTINGS - 1) * FOUND_SPACING_MILLIS + extraDwell
        }

        /** Monitoring can start inside. A continuous, accurate indoor walk also establishes presence. */
        private fun sustainedInterior(r: Reading): Boolean {
            if (recordSpacedInterior(r)) return true
            var newer = r
            for (i in history.lastIndex downTo 0) {
                val sample = history[i]
                if (sample.accuracy > RELIABLE_ACCURACY_METERS || !sample.inside ||
                    !newer.reachableFrom(sample) || !r.reachableFrom(sample))
                    return false
                if (history.size - i >= 3 && r.at - sample.at >= 15_000) return true
                newer = sample
            }
            return false
        }

        private fun approachedShallowStop(r: Reading, approach: Boolean): Boolean {
            entry?.let { return it.supportsStop }
            return (shallowInterior.started || approach) && history.any {
                it.clearlyOutside && it.accuracy <= RELIABLE_ACCURACY_METERS &&
                    r.at - it.at <= 60_000 && r.reachableFrom(it)
            }
        }

        private fun rememberOutside(r: Reading) {
            while (outsideTrail.isNotEmpty() && r.at - outsideTrail.first().at > ENTRY_MEMORY_MILLIS) outsideTrail.removeFirst()
            if (r.distance <= 0) return
            // Dense fixes add nothing to one another here. Keep the trail short.
            if (outsideTrail.lastOrNull()?.let { r.at - it.at < 3_000 } == true) return
            outsideTrail.addLast(r)
        }

        /**
         * Whether this reading starts temporary silence. Null: no. True: the visitor measurably walked here from
         * farther out. False: the whole accuracy circle is indoors and nothing shows how they came.
         */
        private fun entering(r: Reading): Boolean? {
            if (r.accuracy > WALK_ACCURACY_METERS) return null
            if (r.at < cautiousUntil && r.distance > -maxOf(5.0, 0.75 * r.accuracy)) return null
            val walkedFrom = outsideTrail.filter { r.at - it.at <= ENTRY_MEMORY_MILLIS && r.reachableFrom(it) }
            return when {
                r.distance < 0 -> if (walkedFrom.any { r.movedFrom(it) }) true else false.takeIf { r.inside }
                // Someone who saved this mosque and walks up to its wall is almost always coming in. Walking up
                // is a matter of the last minute: over five, anyone nearby has been farther away.
                r.at >= approachFrom && r.distance <= r.reach &&
                    walkedFrom.any { r.at - it.at <= APPROACH_MILLIS && r.nearerThan(it) } -> true
                else -> null
            }
        }

        fun observe(r: Reading, holding: Arrival?): Boolean {
            if (holding != null) entry = null
            if (r.accuracy > 30) {
                // Too coarse to place the visitor, though not to leave room for them still being where they were seen.
                val stayed = holding == null && entry?.stayed(r) == true
                unusableFix()
                val found = holding == null && foundIndoors(r)
                arrival = when {
                    stayed -> Arrival.EARLIER_PRECISE
                    found -> Arrival.INSIDE
                    else -> null
                }
                return arrival != null
            }
            if (entry?.continues(r, shallowInterior) == false) endEntry(r.at)
            if (polygon.inHole(r.point)) {
                rememberOutside(r)
                foundIndoors.clear()
                clearMeasurements()
                return false
            }
            if (lastAt?.let { r.at - it > 12_000 } == true) clearDwellEvidence(keepShallowStop = entry != null)
            lastAt = r.at
            if (holding != null) {
                edge.add(r, r.nearEdge || edge.started, edgeException = true)
                if (holding == Arrival.EDGE) shallowInterior.add(r, r.shallowInterior)
                return r.inside || edge.edgeComplete() || (holding == Arrival.EDGE && r.shallowInterior)
            }
            history.addLast(r)
            while (history.first().at < r.at - 90_000) history.removeFirst()
            var approach = approaching()
            if (approach && r.accuracyCircleInside && r.accuracy <= 8) {
                val first = firstDoor
                if (first == null || first.separation(r) > 12) firstDoor = r
                else if (r.at - first.at >= 5_000) { door = r; firstDoor = r }
            } else firstDoor = null
            if (door?.let { r.at - it.at > 45_000 } == true) door = null
            if (door?.let { r.distance > r.accuracy || !r.nearEdge &&
                    (r.accuracy <= 8 || it.separation(r) > it.accuracy + r.accuracy) } == true) {
                clearMeasurements()
                lastAt = r.at; history.addLast(r); approach = false
            }
            inside.add(r, r.inside)
            edge.add(r, (edge.started || approach) && (edge.started || r.nearEdge), edgeException = true)
            drift.add(r, door != null && r.accuracy > 8 && r.nearby)
            if (entry == null) entering(r)?.let { measured -> entry = Entry(r, measured) }
            rememberOutside(r)
            val walkedIn = entry?.walkedIn(r) == true
            val stayed = entry?.stayed(r) == true
            val found = foundIndoors(r)
            // A narrow hall may never enclose the entire uncertainty circle. Require a measured
            // approach from outside followed by a sustained stop on the indoor side.
            val shallowCandidate = r.shallowInterior && approachedShallowStop(r, approach)
            shallowInterior.add(r, shallowCandidate)
            arrival = when {
                inside.spans(15_000) -> Arrival.INSIDE
                walkedIn -> Arrival.WALKED_IN
                sustainedInterior(r) || found -> Arrival.INSIDE
                edge.edgeComplete() || shallowInterior.shallowStopComplete() -> Arrival.EDGE
                drift.spans(25_000) || stayed -> Arrival.EARLIER_PRECISE
                else -> null
            }
            return arrival != null
        }
    }

    /** Where a confirmed visitor stopped, from readings accurate enough to tell it from a walk. */
    private class Settled(val anchor: Reading) {
        var last = anchor.at
        val established get() = last - anchor.at >= SETTLED_MILLIS
    }

    /** A visit that just ended. A reading back where the visitor stopped, or was last seen indoors, shows they never left. */
    private class Left(val component: Component, val arrival: Arrival, val places: List<Reading>, val at: Long)

    private fun componentsFor(areas: List<SilenceArea>) = areas.filter { it.enabled }.flatMap { area ->
        area.polygons.map { Component(area.id, it) }
    }
    private var components = componentsFor(areas)

    // Cell crossings are not visits. Keep the actual evidence objects for every
    // polygon that remains in range, including the hall currently being left.
    fun retainForFix(id: String, at: Long): Boolean =
        source?.areaId == id || tentative?.areaId == id ||
            left?.let { it.component.areaId == id && at - it.at <= RETURN_MILLIS } == true

    fun updateNearby(areas: List<SilenceArea>) {
        val existing = components.groupBy { it.areaId }
        components = areas.flatMap { area ->
            existing[area.id] ?: area.polygons.map { Component(area.id, it) }
        }
    }

    /** Caller verified that the confirmed area, including its revision, is unchanged. */
    fun replaceOtherAreas(areas: List<SilenceArea>) {
        val held = requireNotNull(source)
        components = componentsFor(areas).map { next ->
            if (next.areaId == held.areaId && next.polygon == held.polygon) held else next
        }
        tentative = null
        left = null
        // Historical union distances refer to the old set of buildings.
        clearVisit()
    }
    var departureOnLastFix: Departure? = null
        private set
    /**
     * The scheduled end of silence has passed and only the visit keeps it going. The monitor stops with the
     * visit, so a release cannot be undone, and the schedule no longer argues that the visitor is still there.
     */
    var pastScheduledEnd = false
    /**
     * The phone's motion sensor has been armed and silent since this time, on a phone where it has been heard to
     * fire. A visitor who has not walked has not left, whatever the readings claim. Null when nothing is known.
     */
    var stillSince: Long? = null
    private var source: Component? = null
    private var tentative: Component? = null
    private var tentativeSince = 0L
    val tentativeUntil get() = tentative?.entry?.let { minOf(it.until, tentativeSince + TEMPORARY_LIMIT_MILLIS) }
    val confirmedAreaId get() = source?.areaId
    private var lastTimestamp = -1L
    var arrival: Arrival? = null
        private set
    var lastSupport: Long? = null
        private set
    // A confirmed visitor seated near the wall may never enclose a full accuracy
    // circle indoors. Only centres on the indoor side can renew this restart evidence.
    var lastIndoorEstimate: Long? = null
        private set
    private val restartStop = Stop()
    private var restartStopComponent: Component? = null
    private var restartReadingAt = -1L
    /**
     * The latest reading that left room for the visitor still being at the mosque of this visit. Proof of
     * presence is rare indoors, so the visit lasts until readings rule it out, and not until proof runs dry.
     */
    var lastPossible: Long? = null
        private set
    var outsideSince: Long? = null
        private set
    private var fullyOutsideSince: Long? = null
    private var previousExterior: Reading? = null
    val checkingExterior get() = fullyOutsideSince != null
    var distance = Double.POSITIVE_INFINITY
        private set
    var clearlyAway = false
        private set
    /** Readings of the current visit against every saved polygon, newest last. */
    private val trail = ArrayDeque<Reading>()
    private var settling: Settled? = null
    private var stopped: Settled? = null
    private var left: Left? = null
    val expiry get() = if (arrival == null) null else
        lastPossible!! + if (pastScheduledEnd) LATE_LAPSE_MILLIS else VISIT_LAPSE_MILLIS
    fun tick(now: Long) {
        components.forEach { it.expireEntry(now) }
        if (arrival == null) handOn(now)
        if (expiry?.let { now >= it } == true) reset()
    }

    /** Temporary silence follows whichever polygon still has it, within one limit from where it first began. */
    private fun handOn(at: Long) {
        val current = tentative
        if (current?.entry != null && tentativeUntil?.let { at < it } == true) return
        // Overlapping areas may hand the visitor on. They cannot restart the limit: at its end, all of them stop.
        if (current != null && at >= tentativeSince + TEMPORARY_LIMIT_MILLIS) components.forEach { it.endEntry(at) }
        val next = components.firstOrNull { it.entry?.let { entry -> entry.until > at } == true }
        if (next != null && current == null) tentativeSince = requireNotNull(next.entry).at
        tentative = next
        if (tentativeUntil?.let { at >= it } != false) tentative = null
    }
    fun clearEvidence() {
        tentative = null
        left = null
        components.forEach { it.clear() }
        clearVisit()
    }
    fun endBurst() { components.forEach { it.endBurst() } }
    fun reset() {
        clearEvidence()
        restartStop.clear()
        restartStopComponent = null
        lastIndoorEstimate = null
        source = null; arrival = null; lastSupport = null; lastPossible = null
        departureOnLastFix = null
    }

    private fun clearVisit() {
        trail.clear()
        settling = null
        stopped = null
        clearExteriorEvidence()
    }

    private fun clearExteriorEvidence() {
        outsideSince = null
        fullyOutsideSince = null
        previousExterior = null
    }

    private fun crossesBoundary(from: Reading, to: Reading) =
        components.any { it.polygon.crossesBoundary(from.point, to.point) }

    private fun continuesOutside(previous: Reading, r: Reading): Boolean {
        if (r.at - previous.at > MAX_DEPARTURE_GAP_MILLIS) return false
        // Near a wall, successive fixes must describe a plausible walk or stop. Clearly
        // distant observations can also come from someone who drove away after the visit.
        if ((!previous.clearlyOutside || !r.clearlyOutside) && !r.reachableFrom(previous)) return false
        // A segment shorter than the sum of the endpoint clearances cannot cross a boundary.
        if (r.separation(previous) < r.distance + previous.distance) return true
        return !crossesBoundary(previous, r)
    }

    private fun exteriorDeparture(r: Reading): Departure? {
        val clear = r.accuracy <= 30 && r.clearlyOutside
        if (!clear && (r.accuracy > RELIABLE_ACCURACY_METERS || r.distance <= r.accuracy + BOUNDARY_MARGIN_METERS)) {
            clearExteriorEvidence()
            return null
        }
        val previous = previousExterior
        if (previous != null && !continuesOutside(previous, r)) clearExteriorEvidence()
        previousExterior = r
        val fullyOutside = fullyOutsideSince ?: r.at.also { fullyOutsideSince = it }
        outsideSince = if (clear) outsideSince ?: r.at else null
        // With at most 15 seconds between fixes these spans require at least three and four
        // observations respectively. The slower path also works at an unobserved door.
        return when {
            outsideSince?.let { r.at - it >= 20_000 } == true -> Departure.CLEAR_OUTSIDE
            r.at - fullyOutside >= 45_000 -> Departure.SUSTAINED_OUTSIDE
            else -> null
        }
    }

    /**
     * Readings stand clear of the mosque under a phone that was not carried there: the motion sensor was armed
     * before the last reading that still allowed the mosque, and has not fired. A reading can be wrong and
     * claim to be accurate. Only evidence of another kind can tell.
     */
    private fun heldStill(at: Long): Boolean {
        val still = stillSince ?: return false
        val there = lastPossible ?: return false
        val outside = fullyOutsideSince ?: return false
        return still <= there && at - outside < STILL_HOLD_MILLIS
    }

    private fun rememberStop(r: Reading, sourceDistance: Double) {
        if (r.accuracy > WALK_ACCURACY_METERS || sourceDistance >= 0) return
        val current = settling
        if (current != null && r.separation(current.anchor) <= SETTLED_RADIUS_METERS) {
            current.last = r.at
            if (current.established) stopped = current
        } else settling = Settled(r)
    }

    /**
     * The readings follow the visitor across the wall and on outside. A walk needs no waiting: nobody
     * at prayer produces it, and a reading back at the stopping place undoes a release at once.
     */
    private fun walkedOut(r: Reading, now: Long): Boolean {
        // A hall narrower than the phone's error leaves a centre just outside it open to more doubt.
        val narrow = arrival == Arrival.EDGE || arrival == Arrival.EARLIER_PRECISE
        if (r.accuracy > WALK_ACCURACY_METERS || now - r.at > 5_000 ||
            r.distance < if (narrow) maxOf(5.0, r.accuracy) else r.margin) return false
        val usable = trail.filter { r.at - it.at <= 90_000 && it.accuracy <= WALK_ACCURACY_METERS }
        val previous = usable.lastOrNull() ?: return false
        if (r.at - previous.at < 1_500 || r.distance < previous.distance - 1) return false
        // Back over the readings outside. Standing in a doorway scatters them within a few metres, and one
        // bad reading leaps away from the rest. A walk does neither.
        var moving = false
        var outside = 1
        var newer = r
        var index = usable.lastIndex
        while (index >= 0) {
            val earlier = usable[index]
            if (earlier.distance <= 0 || newer.at - earlier.at > WALK_GAP_MILLIS || !newer.reachableFrom(earlier) ||
                crossesBoundary(earlier, newer)) break
            if (r.at - earlier.at <= WALK_GAP_MILLIS) {
                val apart = r.separation(earlier)
                val stride = WALKING_PACE_METERS_PER_SECOND * (r.at - earlier.at) / 1_000.0 + r.margin
                if (apart >= maxOf(4.0, r.accuracy / 2) && apart <= stride) moving = true
            }
            if (outside == usable.lastIndex - index + 1 && earlier.distance >= earlier.margin) outside++
            newer = earlier
            index--
        }
        if (!moving) return false
        // How far the visitor has come from anywhere a reading of the last minute and a half placed them indoors.
        val travelled = usable.filter { it.distance <= -it.margin && r.reachableFrom(it) }.maxOfOrNull { r.separation(it) } ?: 0.0
        val away = travelled >= maxOf(15.0, r.accuracy + 8)
        val sustained = outside >= 3 && r.at - usable[usable.lastIndex - 1].at >= 4_000
        // Seen crossing: the reading before those outside was indoors. Two readings beyond the wall are
        // enough while a mistake can still be undone, and three when it cannot.
        val indoors = usable.getOrNull(index)?.takeIf {
            it.distance < 0 && newer.at - it.at <= WALK_GAP_MILLIS && newer.reachableFrom(it)
        }
        if (indoors != null && (away || r.movedFrom(indoors)) && (sustained || !pastScheduledEnd)) return true
        // Crossing unseen between two sparse readings: three in a row outside, well away from the indoor ones.
        return away && sustained
    }

    /** A slow walker makes too little progress in one stride for walkedOut. Follow the
     * whole crossing instead. A jittering doorway, a jump, and a stop wholly outdoors
     * supply no continuous track from inside. The narrow-hall margin is retained. */
    private fun slowWalkOut(r: Reading, now: Long): Boolean {
        if (r.accuracy > RELIABLE_ACCURACY_METERS || now - r.at > 5_000 ||
            r.distance < maxOf(4.0, r.accuracy) || heldStill(r.at)) return false
        var newer = r
        var exterior = 1
        var retreat = 0.0
        var readings = 1
        for (i in trail.indices.reversed()) {
            val earlier = trail[i]
            val gap = newer.at - earlier.at
            if (r.at - earlier.at > 90_000 || gap !in 1..WALK_GAP_MILLIS ||
                earlier.accuracy > RELIABLE_ACCURACY_METERS ||
                newer.separation(earlier) > 1.5 + WALKING_PACE_METERS_PER_SECOND * gap / 1_000.0) break
            retreat += maxOf(0.0, earlier.distance - newer.distance)
            if (retreat > r.margin) break
            if (earlier.distance > 0 && newer.distance > 0 && !continuesOutside(earlier, newer)) break
            if (earlier.distance > 0) exterior++
            readings++
            if (earlier.distance <= -earlier.margin && exterior >= 3 && readings >= 5 &&
                r.at - earlier.at >= 12_000 && r.distance - earlier.distance >= maxOf(8.0, r.accuracy + earlier.accuracy))
                return true
            newer = earlier
        }
        return false
    }

    /** Called only for a fresh fix already accepted by observe. */
    fun recheckVisit(areaId: String, fix: PresenceFix): RestartEvidence {
        val accuracy = requireNotNull(fix.accuracyMeters)
        val at = fix.elapsedRealtimeMillis
        val nearest = components.filter { it.areaId == areaId }.map { component ->
            val polygon = component.polygon
            val clearance = polygon.boundaryDistance(fix.point)
            component to Reading(fix.point, at, accuracy, if (polygon.contains(fix.point)) -clearance else clearance)
        }.minByOrNull { it.second.distance } ?: return RestartEvidence.UNCERTAIN
        val (component, reading) = nearest
        if (component !== restartStopComponent || at - restartReadingAt !in 1..MAX_DEPARTURE_GAP_MILLIS)
            restartStop.clear()
        restartStopComponent = component
        restartReadingAt = at
        restartStop.add(reading, reading.indoorEstimate)
        if (accuracy <= RESTART_ACCURACY_METERS &&
            (reading.accuracyCircleInside || reading.shallowInterior) ||
            restartStop.spans(12_000)) {
            if (arrival == null) {
                arrival = Arrival.INSIDE
                source = component
                tentative = null
                lastPossible = at
                lastSupport = at
                lastIndoorEstimate = at
                trail.addLast(reading)
            }
            return RestartEvidence.INSIDE
        }
        if (accuracy <= RESTART_ACCURACY_METERS && reading.clearlyOutside) return RestartEvidence.OUTSIDE
        return if (restartStop.hasRestartIndoorEstimates()) RestartEvidence.INDOOR_ESTIMATES else RestartEvidence.UNCERTAIN
    }

    /** True for a valid provider reading, even when its uncertainty makes it unusable for arrival. */
    fun observe(fix: PresenceFix, now: Long, since: Long, refreshAreas: (() -> Unit)? = null): Boolean {
        tick(now)
        val at = fix.elapsedRealtimeMillis
        val a = fix.accuracyMeters
        if (fix.isMock || at < since || at <= lastTimestamp || at > now || now - at > 30_000) return false
        lastTimestamp = at
        departureOnLastFix = null
        if (!fix.point.isValid() || a == null || !a.isFinite() || a <= 0) {
            components.forEach { it.unusableFix() }
            clearExteriorEvidence()
            trail.clear()
            return false
        }
        refreshAreas?.invoke()
        distance = Double.POSITIVE_INFINITY
        val previouslyPresent = arrival != null
        var supported = false
        var sourceDistance = Double.POSITIVE_INFINITY
        var handoff: Component? = null
        var handoffDistance = 0.0
        val clearances = ArrayList<Double>(components.size)
        for (component in components) {
            val shape = component.polygon
            val clearance = shape.boundaryDistance(fix.point)
            val d = if (shape.contains(fix.point)) -clearance else clearance
            clearances += d
            distance = minOf(distance, d)
            val reading = Reading(fix.point, at, a, d)
            if (previouslyPresent) {
                if (component === source) supported = component.observe(reading, arrival) || supported
                else if (component.observe(reading, null) && reading.inside && d < handoffDistance) {
                    handoff = component
                    handoffDistance = d
                }
            } else if (component.observe(reading, null) && arrival == null) {
                arrival = component.arrival
                source = component
                supported = true
            }
            if (component === source) sourceDistance = d
            val gone = left
            if (arrival == null && gone != null && gone.component === component && at - gone.at <= RETURN_MILLIS &&
                a <= WALK_ACCURACY_METERS && d <= -reading.margin) {
                // Back at a place of the visit: the readings that looked like a departure were wrong.
                gone.places.firstOrNull { reading.separation(it) <= SETTLED_RADIUS_METERS }?.let { place ->
                    arrival = gone.arrival
                    source = component
                    sourceDistance = d
                    supported = true
                    stopped = Settled(place).also { it.last = at }
                    settling = stopped
                }
            }
        }
        clearlyAway = distance > a + 8
        if (!previouslyPresent) handOn(at)
        if (arrival != null) {
            if (previouslyPresent && sourceDistance > 0 && handoff != null) {
                source = handoff
                sourceDistance = handoffDistance
                arrival = handoff.arrival
                supported = true
                clearVisit()
            }
            tentative = null
            left = null
            if (supported) lastSupport = at
            if (Reading(fix.point, at, a, sourceDistance).indoorEstimate) lastIndoorEstimate = at
            // Any polygon of the same mosque will do: a visitor moves between its halls. Past the scheduled end a
            // circle hundreds of metres wide, which reaches every mosque in the district, no longer counts.
            val area = source?.areaId
            val nearest = components.indices.filter { components[it].areaId == area }.minOfOrNull { clearances[it] }
            val reaches = nearest != null && nearest <= a && (a <= LATE_ACCURACY_METERS || !pastScheduledEnd)
            if (supported || lastPossible == null || reaches) lastPossible = at
            val reading = Reading(fix.point, at, a, distance)
            // Standing clear is inferred from where the readings rest. A walk out is seen, step by step.
            val departure = exteriorDeparture(reading)?.takeUnless { heldStill(at) }
                ?: Departure.WALKED_OUT.takeIf { walkedOut(reading, now) || slowWalkOut(reading, now) }
            if (a <= 30) {
                rememberStop(reading, sourceDistance)
                trail.addLast(reading)
                while (trail.size > 48 || at - trail.first().at > 90_000) trail.removeFirst()
            }
            if (departure != null && now - at <= MAX_DEPARTURE_GAP_MILLIS) {
                // The latest stop may be too recent to be established, yet seen often enough to recognise.
                val places = listOfNotNull(stopped?.anchor, settling?.takeIf { it.last - it.anchor.at >= 15_000 }?.anchor,
                    trail.lastOrNull { it.distance < 0 && it.accuracy <= WALK_ACCURACY_METERS }).distinct()
                val gone = source?.takeIf { places.isNotEmpty() }?.let { Left(it, requireNotNull(arrival), places, at) }
                reset()
                left = gone
                components.forEach { it.afterVisit(at) }
                departureOnLastFix = departure
            }
        }
        return true
    }
}
