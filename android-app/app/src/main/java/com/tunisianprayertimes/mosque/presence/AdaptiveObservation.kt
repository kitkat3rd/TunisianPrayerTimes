package com.tunisianprayertimes.mosque.presence

/** Sampling and DND eligibility have independent lifetimes. All durations use elapsed realtime. */
internal class AdaptiveObservation(areas: List<SilenceArea>, private val openedAt: Long) {
    enum class Sampling { PARKED, BALANCED, PRECISE }
    val detector = AdaptiveVisitDetector(areas)
    var wakeCircles = mosqueWakeCircles(areas)
        private set
    fun replaceOtherAreas(areas: List<SilenceArea>, now: Long) {
        detector.replaceOtherAreas(areas)
        wakeCoverageUntil = 0L
        wakeCircles = mosqueWakeCircles(areas)
        recent.clear()
        lastDistance = null
        motionWatched(false, now)
        burst(now, EXIT_PROBE_MILLIS)
    }
    var wakeCoverageUntil = 0L
    var observationEnd = 0L
    var sampling = Sampling.PARKED
        private set
    var generation = 0L
        private set
    var fallback = false
        private set
    var approachingOnLastFix = false
        private set
    private var unavailable = false
    private var validFrom = openedAt
    private var eligiblePeriod = false
    private var requested = false
    private var diagnosticStart: Long? = null
    private var acceptedAt: Long? = null
    private var lastValid: Long? = null
    private var lastDistance: Double? = null
    private var lastRadius = 0.0
    private var retried = false
    private var recoveryStart: Long? = null
    private var recoveryOutside: LongRange? = null
    private var burstEnd: Long? = null
    private var preciseSince = 0L
    private var lastGeofence: Pair<Int, Long>? = null
    private var lastBoundaryCheck: Long? = null
    private var probingExit = false
    private var nextVisitProbe: Long? = null
    private var lastCoarseProbePoint: GeoPoint? = null
    // Measure a gradual outward course across several sparse fixes. A slow walker
    // need not cover the whole eight metres between any adjacent pair of readings.
    private val visitDistances = ArrayDeque<ApproachFix>()
    private companion object {
        const val EXIT_PROBE_MILLIS = 30_000L
        const val VISIT_PROBE_RETRY_MILLIS = 120_000L
        /** Balanced readings too coarse to show an approach, for this long, get a few precise ones this often. */
        const val COARSE_MILLIS = 45_000L
        const val COARSE_LOOK_MILLIS = 20_000L
        const val COARSE_LOOK_RETRY_MILLIS = 120_000L
        /** How long precise readings continue after the phone was last seen or felt to move. */
        const val MOVING_MILLIS = 60_000L
        /** A visitor who gets up is usually leaving, and often stops to put on shoes before the door. */
        const val LEAVING_MILLIS = 120_000L
        /** Rest this long and the next movement is no longer part of walking in. */
        const val SETTLED_MILLIS = 90_000L
        /** Following movement that leads nowhere is granted this much, then a quarter of the time that passes. */
        const val MOVING_ALLOWANCE_MILLIS = 300_000L
    }
    private data class ApproachFix(val at: Long, val distance: Double, val accuracy: Double)
    private val recentApproach = ArrayDeque<ApproachFix>()
    private var checkedInterior = false
    private var lastEntryCheck: Long? = null
    private var lastCoarseLook: Long? = null
    private class Seen(val fix: PresenceFix, val distance: Double)
    /** Usable readings of the last minute. A phone that has travelled within it is being carried. */
    private val recent = ArrayDeque<Seen>()
    /** No reading has shown the phone moving since this time. */
    private var restSince = openedAt
    private var restReadings = 0
    /** The latest reading accurate enough to place the phone. */
    private var seenAt = openedAt
    private var movingAway = false
    private var returnCheckUntil = 0L
    /** Movement justifies precise readings until this time. */
    private var movingUntil = 0L
    private var movingAllowance = MOVING_ALLOWANCE_MILLIS
    private var allowanceAt = openedAt

    private fun change(next: Sampling, force: Boolean = false) {
        if (next != sampling || force) {
            generation++
            acceptedAt = null
            recentApproach.clear()
            sampling = next
            if (next != Sampling.PRECISE) probingExit = false
        }
    }

    fun start(now: Long, forceBurst: Boolean = false) {
        if (unavailable) return
        if (forceBurst && sampling != Sampling.PRECISE) burst(now)
        else if (sampling == Sampling.PARKED) change(Sampling.BALANCED)
    }

    fun geofence(now: Long, transition: Int): Boolean {
        val previous = lastGeofence
        if (sampling != Sampling.PARKED && previous?.first == transition && now - previous.second < 120_000) return false
        lastGeofence = transition to now
        if (detector.arrival != null) probeVisit(now) else start(now, forceBurst = true)
        return true
    }

    private fun burst(now: Long, duration: Long = 120_000, probeExit: Boolean = false) {
        probingExit = probeExit
        burstEnd = now + duration
        if (sampling != Sampling.PRECISE) preciseSince = now
        change(Sampling.PRECISE, force = sampling == Sampling.PRECISE)
    }

    /** Precise readings for as long as the phone moves, without a new request for every reading. */
    private fun follow(now: Long, duration: Long = MOVING_MILLIS) {
        probingExit = false
        if (sampling != Sampling.PRECISE) burst(now, duration)
        else if ((burstEnd ?: now) < now + duration / 2) burstEnd = now + duration
    }

    /** A visitor who had settled and gets up is usually leaving, and may stop for shoes on the way out. */
    private fun followVisitor(now: Long) {
        movingUntil = now + LEAVING_MILLIS
        follow(now, LEAVING_MILLIS)
    }

    private fun clearSamplingEvidence(next: Sampling) {
        change(next, force = next == Sampling.BALANCED)
        burstEnd = null; diagnosticStart = null; lastValid = null; retried = false
        checkedInterior = false
        recent.clear()
        detector.clearEvidence()
    }

    fun locationDisabled(disabled: Boolean, now: Long) {
        if (unavailable == disabled) return
        unavailable = disabled
        validFrom = now
        if (disabled) {
            wakeCoverageUntil = 0L
            clearSamplingEvidence(Sampling.PARKED)
            detector.reset()
            lastDistance = null
            returnCheckUntil = 0L
            movingUntil = 0L
            restSince = now
            restReadings = 0
            seenAt = now
            motionHeard = false
            stillSince = null
            fallback = eligiblePeriod
            recoveryStart = null; recoveryOutside = null
        } else start(now, forceBurst = true)
    }

    fun period(active: Boolean, now: Long) {
        if (active == eligiblePeriod) return
        eligiblePeriod = active
        requested = false
        fallback = active && unavailable
        recoveryStart = null; recoveryOutside = null
        if (active && !unavailable && detector.arrival == null) {
            // Re-run an expired pre-window diagnostic. Never count parked time.
            if (sampling == Sampling.PARKED || diagnosticStart != null) {
                diagnosticStart = null; retried = false
                change(Sampling.BALANCED, force = true)
            }
        }
        tick(now)
        // A visit confirmed earlier silences on its next reading that does not rule it out. Balanced readings
        // can be a minute apart.
        if (active && !unavailable && detector.arrival != null && !requested && sampling == Sampling.BALANCED) {
            burst(now, EXIT_PROBE_MILLIS)
        }
    }

    fun accepted(request: Long, now: Long) {
        if (request != generation || sampling == Sampling.PARKED) return
        acceptedAt = now
        if (!fallback && diagnosticStart == null && lastValid == null) diagnosticStart = now
    }

    /** True while a wake-up from the phone's motion sensor would start precise readings. */
    val awaitsMotion get() = !unavailable && !fallback && sampling == Sampling.BALANCED &&
        if (detector.arrival != null) seenAt - restSince >= SETTLED_MILLIS else lastDistance?.let { it <= lastRadius + 100 } == true

    /**
     * True while the motion sensor should be armed: whenever its wake-up would start precise readings, and
     * throughout a visit, where its silence shows that the visitor has not walked.
     */
    val watchesMotion get() = awaitsMotion ||
        !unavailable && !fallback && sampling != Sampling.PARKED && detector.arrival != null

    /** The motion sensor has fired during this observation, so on this phone its silence means something. */
    private var motionHeard = false
    /** The motion sensor has been armed, and silent, since this time. */
    private var stillSince: Long? = null

    /** The service reports its motion sensor armed or not. */
    fun motionWatched(armed: Boolean, now: Long) {
        stillSince = if (armed) stillSince ?: now else null
    }

    /**
     * The motion sensor felt the phone being carried. Location still decides arrival and departure. The sensor
     * brings the next precise readings forward, and its silence can hold back a release that no walk explains.
     */
    fun motion(now: Long): Boolean {
        motionHeard = true
        stillSince = null
        tick(now)
        if (!awaitsMotion) return false
        if (detector.arrival == null) return followOutside(now)
        // A sensor that keeps firing under a worshipper at prayer must not hold precise readings on.
        if (!afford(now, LEAVING_MILLIS)) return false
        followVisitor(now)
        return true
    }

    private fun afford(now: Long, cost: Long): Boolean {
        movingAllowance = minOf(MOVING_ALLOWANCE_MILLIS, movingAllowance + (now - allowanceAt) / 4)
        allowanceAt = now
        if (movingAllowance < cost) return false
        movingAllowance -= cost
        return true
    }

    /** Someone who has not arrived draws on the allowance, so pacing beside a mosque cannot hold precise readings on. */
    private fun followOutside(now: Long): Boolean {
        val covered = burstEnd?.takeIf { sampling == Sampling.PRECISE } ?: now
        if (covered < now + MOVING_MILLIS / 2) {
            if (!afford(now, now + MOVING_MILLIS - maxOf(covered, now))) return false
            follow(now)
        }
        movingUntil = maxOf(movingUntil, minOf(now + MOVING_MILLIS, burstEnd ?: now))
        return true
    }

    /** Whether this reading shows the phone being carried, and if so whether away from every saved mosque. */
    private fun moved(fix: PresenceFix, radius: Double, distance: Double): Boolean {
        if (radius > 30.0) return false
        val at = fix.elapsedRealtimeMillis
        fun separation(other: Seen) = fix.point.distanceFrom(other.fix.point)
        fun elapsed(other: Seen) = at - other.fix.elapsedRealtimeMillis
        fun error(other: Seen) = radius + requireNotNull(other.fix.accuracyMeters)
        while (recent.isNotEmpty() && elapsed(recent.first()) > 60_000) recent.removeFirst()
        // A leap no walker could make is a bad reading or a drive, and starts over from here.
        if (recent.lastOrNull()?.let { separation(it) > walkingDistanceAllowance(elapsed(it), error(it)) } == true) {
            recent.clear()
            restSince = at; restReadings = 0
        }
        // A wrong guess here costs a minute of precise readings, so this asks for less than the detector does.
        val origin = recent.filter { separation(it) >= maxOf(8.0, 0.6 * error(it)) }.maxByOrNull { separation(it) }
        // Slow drift and a sharper reading of a phone at rest also add up to such a distance. Only a
        // position that still changed over the last few seconds is movement.
        val lately = recent.lastOrNull { elapsed(it) >= 6_000 }
        val resting = lately != null && separation(lately) < 2.5 + 0.1 * elapsed(lately) / 1_000.0
        seenAt = at
        recent.addLast(Seen(fix, distance))
        if (recent.size > 40) recent.removeFirst()
        if (origin == null || resting) {
            restReadings++
            return false
        }
        restSince = at; restReadings = 0
        movingAway = distance > origin.distance + 5.0
        return true
    }

    fun observe(fix: PresenceFix, now: Long): Boolean {
        tick(now)
        if (sampling == Sampling.PARKED || unavailable) return false
        val at = fix.elapsedRealtimeMillis
        val present = detector.arrival != null
        detector.stillSince = stillSince.takeIf { motionHeard }
        if (!detector.observe(fix, now, validFrom)) {
            // A new but unusable measurement interrupts recovery. Old or mock callbacks add no evidence.
            val previous = recoveryOutside
            if (previous != null && !fix.isMock && at > previous.last && at <= now) recoveryOutside = null
            return false
        }
        approachingOnLastFix = false
        lastValid = now; diagnosticStart = null; retried = false
        val radius = requireNotNull(fix.accuracyMeters)
        val distance = detector.distance
        val near = distance <= radius + 100
        val settled = at - restSince >= SETTLED_MILLIS
        // Without satellites a reading can be 100 m wide, and several in a row show neither a walk nor an arrival.
        val coarse = radius > 30.0 && at - seenAt >= COARSE_MILLIS
        val moving = moved(fix, radius, distance)
        if (fallback) {
            if (recoveryStart == null) { recoveryStart = now; burst(now) }
            val previous = recoveryOutside
            recoveryOutside = when {
                !detector.clearlyAway || (near && radius > 30) || now - at > MAX_DEPARTURE_GAP_MILLIS -> null
                previous == null || at - previous.last > MAX_DEPARTURE_GAP_MILLIS -> at..at
                else -> previous.first..at
            }
            if (detector.arrival != null || recoveryOutside?.let { it.last - it.first >= 20_000 } == true) endFallback()
        }
        val tentativeUntil = detector.tentativeUntil
        if (detector.arrival != null) {
            returnCheckUntil = 0L
            sampleVisit(fix, distance, radius, now, moving && settled, coarse)
        } else if (present && !fallback) {
            // Someone may come straight back through another door. Keep the existing
            // short departure look, and watch a nearby return within the detector's
            // two-minute correction window. Walking away does not extend the look.
            returnCheckUntil = if (detector.pastScheduledEnd) now else now + 120_000L
            if (sampling == Sampling.PRECISE) burstEnd = now + EXIT_PROBE_MILLIS else burst(now, EXIT_PROBE_MILLIS)
            probingExit = false
            movingAllowance = 0L
            allowanceAt = now
        } else if (tentativeUntil != null && !fallback) {
            // Keep collecting arrival evidence until this crossing is confirmed or expires. Each indoor reading
            // moves that time on, and every change replaces the request, so one already running is only
            // lengthened once it has less than 15 seconds left.
            if (sampling != Sampling.PRECISE) burst(now, duration = tentativeUntil - now)
            else if ((burstEnd ?: now) < minOf(tentativeUntil, now + 15_000)) burstEnd = tentativeUntil
        } else if (!fallback && now < returnCheckUntil && distance <= 20.0) {
            val until = minOf(now + EXIT_PROBE_MILLIS, returnCheckUntil)
            if (sampling != Sampling.PRECISE) burst(now, until - now)
            else if ((burstEnd ?: now) < until - 5_000) burstEnd = until
        } else if (!fallback) {
            if (near) sampleApproach(fix, distance, radius, now, moving, coarse)
            else if (wakeCoverageUntil > now && wakeCoverageUntil >= observationEnd - 1_000 &&
                wakeCircles.size in 1..MAX_WAKE_CIRCLES && wakeCircles.none { it.overlaps(fix) }) {
                clearSamplingEvidence(Sampling.PARKED)
            } else {
                // Inside a wake circle there may be no further transition before reaching the mosque.
                // An unregistered or expiring circle cannot wake a parked observer either.
                change(Sampling.BALANCED)
                burstEnd = null
            }
        }
        lastDistance = distance; lastRadius = radius
        tick(now)
        return true
    }

    private fun sampleVisit(fix: PresenceFix, distance: Double, accuracy: Double, now: Long, leaving: Boolean, coarse: Boolean) {
        val at = fix.elapsedRealtimeMillis
        while (visitDistances.isNotEmpty() && at - visitDistances.first().at > 90_000) visitDistances.removeFirst()
        val outward = visitDistances.any { distance - it.distance >= 8.0 }
        if (visitDistances.lastOrNull()?.let { at - it.at < 3_000 } != true)
            visitDistances.addLast(ApproachFix(at, distance, accuracy))
        // A visitor who had settled and moves may be leaving. One still walking in needs no closer look.
        if (leaving) {
            followVisitor(now)
            return
        }
        if (detector.checkingExterior) {
            follow(now)
            return
        }
        if (accuracy > 30) {
            // A balanced network fix can move towards the door long before its uncertainty
            // circle clears the building. Spend a short precise look on that movement.
            // The coarse centre itself never proves a departure.
            val alreadyChecked = nextVisitProbe?.let { now < it } == true &&
                lastCoarseProbePoint?.let { fix.point.distanceFrom(it) < 8.0 } == true
            if (!alreadyChecked && outward && distance >= -30 && sampling == Sampling.BALANCED &&
                at - restSince >= SETTLED_MILLIS && afford(now, EXIT_PROBE_MILLIS)) {
                movingUntil = now + EXIT_PROBE_MILLIS
                lastCoarseProbePoint = fix.point
                nextVisitProbe = now + VISIT_PROBE_RETRY_MILLIS
                burst(now, EXIT_PROBE_MILLIS)
                return
            }
            // A few precise readings show whether the visitor is still indoors.
            if (coarse || detector.clearlyAway) {
                if (nextVisitProbe?.let { now < it } != true) lastCoarseProbePoint = fix.point
                probeVisit(now)
            }
            return
        }
        if (detector.lastSupport == at && nextVisitProbe?.let { now >= it } == true) nextVisitProbe = null
        val backInside = if (probingExit) distance < 0 && accuracy <= 30 else detector.lastSupport == at && now >= movingUntil
        // A centre that rests just outside every saved polygon warrants a few more fixes. The detector alone decides departure.
        if (sampling == Sampling.BALANCED && distance > 0 && accuracy <= 30 &&
            lastBoundaryCheck?.let { now - it < 120_000 } != true) {
            lastBoundaryCheck = now
            burst(now, duration = EXIT_PROBE_MILLIS, probeExit = true)
        } else if (backInside) {
            change(Sampling.BALANCED)
            burstEnd = null
        }
    }

    /** Weak cues and missing indoor support share a budget. Usable exit evidence bypasses it in sampleVisit. */
    private fun probeVisit(now: Long, supportExpired: Boolean = false) {
        val retry = nextVisitProbe
        if (retry != null && now < retry) return
        nextVisitProbe = now + VISIT_PROBE_RETRY_MILLIS
        // A precision request already in progress gives the weak evidence its chance to improve.
        if (sampling != Sampling.BALANCED) return
        if (supportExpired && retry == null) burst(now)
        else burst(now, duration = EXIT_PROBE_MILLIS, probeExit = true)
    }

    private fun sampleApproach(fix: PresenceFix, distance: Double, accuracy: Double, now: Long, moving: Boolean,
        coarse: Boolean) {
        val entry = needsEntryCheck(distance, accuracy)
        val singleStep = lastDistance?.let { it - distance > maxOf(6.0, accuracy + lastRadius) } == true
        val gradual = cumulativeApproach(fix.elapsedRealtimeMillis, distance, accuracy)
        approachingOnLastFix = singleStep || gradual
        // A network fix cannot establish a walk. A substantial change towards a nearby
        // wall is still a reason to ask the precise provider before the next routine look.
        val coarseApproach = accuracy > 30 && accuracy <= 120 && distance <= 65 &&
            lastDistance?.let { it > 0 && it - distance >= maxOf(8.0, accuracy / 5) } == true
        // Someone moving this close can reach the wall between two balanced readings.
        if (sampling == Sampling.BALANCED && coarseApproach && afford(now, EXIT_PROBE_MILLIS)) {
            lastCoarseLook = now
            movingUntil = now + EXIT_PROBE_MILLIS
            burst(now, EXIT_PROBE_MILLIS)
        } else if (moving && !movingAway && followOutside(now)) {
            if (entry) checkedInterior = true
        } else if (sampling != Sampling.BALANCED) {
            // A phone seen lying still for 20 seconds, clearly outside, has nothing more to tell a precise request.
            if (now >= movingUntil && restReadings >= 3 &&
                fix.elapsedRealtimeMillis - maxOf(restSince, preciseSince) >= 20_000 && distance > accuracy + 8) {
                change(Sampling.BALANCED)
                burstEnd = null
            }
        } else if (lastDistance == null) {
            if (entry) checkedInterior = true
            burst(now)
        } else if (entry && (lastEntryCheck == null || now - lastEntryCheck!! >= 300_000)) {
            // Balanced GPS may only report every minute. Give the detector several fresh fixes now.
            checkedInterior = true
            lastEntryCheck = now
            burst(now, duration = 30_000)
        } else if (coarse && lastCoarseLook?.let { now - it < COARSE_LOOK_RETRY_MILLIS } != true) {
            lastCoarseLook = now
            burst(now, duration = COARSE_LOOK_MILLIS)
        }
    }

    /** A centre inside a saved polygon, without a visit, deserves one closer look. */
    private fun needsEntryCheck(distance: Double, accuracy: Double): Boolean {
        if (distance > accuracy + 8 && accuracy <= 30.0) checkedInterior = false
        return !checkedInterior && distance < 0 && accuracy <= 30.0
    }

    /** A gradual approach can cross the error margin over several balanced updates without crossing it in one. */
    private fun cumulativeApproach(at: Long, distance: Double, accuracy: Double): Boolean {
        if (accuracy > 30.0) {
            recentApproach.clear()
            return false
        }
        while (recentApproach.isNotEmpty() && at - recentApproach.first().at > 120_000L) {
            recentApproach.removeFirst()
        }
        val previous = recentApproach.lastOrNull()
        val approaching = distance <= 30.0 && previous != null && previous.distance > distance &&
            recentApproach.any { anchor ->
                anchor.distance > previous.distance && anchor.distance - distance > maxOf(6.0, anchor.accuracy + accuracy)
            }
        if (recentApproach.size >= 6) recentApproach.removeFirst()
        recentApproach.addLast(ApproachFix(at, distance, accuracy))
        return approaching
    }

    private fun endFallback() {
        fallback = false; recoveryStart = null; recoveryOutside = null
    }

    /** A confirmed visit's recovery can hand over silence once its accepted location check goes unanswered. */
    fun useFallbackForUnansweredRecovery(): Boolean {
        if (!eligiblePeriod || unavailable || (diagnosticStart == null && !fallback)) return false
        if (!fallback) finishOutageCheck()
        requested = true
        return true
    }

    private fun finishOutageCheck() {
        fallback = eligiblePeriod
        recoveryStart = null; recoveryOutside = null
        detector.reset()
        // While the phone is actually silent, a delayed background alarm must not
        // hide the first usable fix from a provider that comes back on its own.
        clearSamplingEvidence(if (fallback) Sampling.BALANCED else Sampling.PARKED)
    }

    fun tick(now: Long) {
        detector.tick(now)
        if (detector.arrival == null) {
            lastCoarseProbePoint = null
            visitDistances.clear()
            lastBoundaryCheck = null
            nextVisitProbe = null
            probingExit = false
        }
        if (unavailable) { fallback = eligiblePeriod; requested = fallback; return }
        if (burstEnd?.let { now >= it } == true) {
            burstEnd = null
            detector.endBurst()
            change(Sampling.BALANCED)
        }
        if (recoveryStart?.let { now >= it + 120_000 } == true) endFallback()
        val diag = diagnosticStart
        if (diag != null && now >= diag + 90_000) {
            finishOutageCheck()
        } else if (diag != null && now >= diag + 45_000 && !retried) {
            retried = true
            change(sampling, force = true)
        } else if (diag == null && sampling != Sampling.PARKED && lastValid != null && acceptedAt != null) {
            val interval = if (sampling == Sampling.PRECISE) 5_000L else 60_000L
            if (now - maxOf(lastValid!!, acceptedAt!!) >= 2 * interval) {
                lastValid = null
                change(sampling, force = true) // Start the diagnostic only when Android accepts this request.
            }
        }
        // A visit is presumed to continue until readings rule it out. Indoors they seldom prove it.
        val possible = detector.lastPossible
        if (detector.arrival != null && possible != null && sampling == Sampling.BALANCED &&
            now - possible >= 180_000) probeVisit(now, supportExpired = true)
        val fresh = possible != null && now - possible <= 30_000 && !detector.checkingExterior
        requested = eligiblePeriod && (fallback || detector.tentativeUntil != null ||
            detector.arrival != null && (requested || fresh))
    }

    val desired get() = requested
    val isUnavailable get() = unavailable
    val waitingForProviderRecovery get() = fallback && recoveryStart == null && sampling == Sampling.BALANCED
    val requestEnd get() = listOfNotNull(burstEnd, diagnosticStart?.plus(90_000), recoveryStart?.plus(120_000)).minOrNull()
    val deadline get() = listOfNotNull(requestEnd, detector.tentativeUntil, detector.expiry,
        diagnosticStart?.takeUnless { retried }?.plus(45_000)).minOrNull()
    val state get() = when {
        fallback -> PresenceState.SCHEDULE_FALLBACK
        detector.checkingExterior -> PresenceState.EXITING
        detector.arrival != null -> PresenceState.VISIT_CONFIRMED
        desired && detector.tentativeUntil != null -> PresenceState.ENTERING
        sampling != Sampling.PARKED -> PresenceState.ACQUIRING
        else -> PresenceState.IDLE
    }
}
