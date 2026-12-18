package com.tunisianprayertimes.mosque.presence

internal const val NO_FIX_FALLBACK_MILLIS = 120_000L

/** Sampling and DND eligibility have independent lifetimes. All durations use elapsed realtime. */
internal class AdaptiveObservation(areas: List<SilenceArea>, private val openedAt: Long) {
    /** PARKED asks for no readings: before the first start, with location off, or after a check no provider answered. */
    enum class Sampling { PARKED, BALANCED, PRECISE }
    val detector = AdaptiveVisitDetector(areas)
    fun replaceOtherAreas(areas: List<SilenceArea>, now: Long) {
        clock = now
        detector.replaceOtherAreas(areas)
        recent.clear()
        lastDistance = null
        motionWatched(false, now)
        burst("first", now, EXIT_PROBE_MILLIS)
    }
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
    var tracingOutage = false
        private set
    private var tracedCallback = false
    private var tracedFix = false
    /** The outage check runs on a precise request that was slow to start and was left running. */
    private var keepsRequest = false
    /** The service holds a reading that [observe] has not judged yet. */
    private var arriving = false
    private var recoveryStart: Long? = null
    private var recoveryOutside: LongRange? = null
    /** The current look for an answer, after the timetable took over, ends at this time. */
    private var recoveryUntil: Long? = null
    /** No new look before this time. Readings that cannot tell must not hold precise readings on. */
    private var nextRecovery = 0L
    private var recoveryLooks = 0
    /** Every usable reading since this time was far from every mosque. */
    private var farSince: Long? = null
    /** Usable readings since the last one that could be the visited mosque. */
    private var doubts = 0
    /**
     * The location stopped answering during a confirmed visit. The visit goes on: missing readings never end
     * it and never erase it. Only its own rules do.
     */
    var quietVisit = false
        private set
    /** What changed and when, for the reports. The monitor empties it. Names only: no reading is kept here. */
    private val journal = ArrayDeque<Pair<Long, String>>()
    private var clock = openedAt
    private fun note(what: String) {
        if (journal.size >= 64) journal.removeFirst()
        journal.addLast(clock to what)
    }
    fun drainJournal(): List<Pair<Long, String>> = journal.toList().also { journal.clear() }
    // For the reports only: why the current precise look runs, how it ends, and when its first reading of
    // 30 m or better came. No decision reads them.
    private var lookCause: String? = null
    private var lookEnd: String? = null
    private var lookFixAt: Long? = null
    /**
     * Notes why precise readings start, just before they do, or why a running look goes on for another reason.
     * A repeat of the last cause is not noted.
     */
    private fun why(cause: String) {
        if (sampling != Sampling.PRECISE) { lookCause = null; lookFixAt = null }
        if (cause == lookCause) return
        lookCause = cause
        // The look under the timetable writes its own note.
        if (cause != "look") note("gps_$cause")
    }
    /** Notes how a precise look ended, and how long its first reading of 30 m or better took. */
    private fun lookEnded() {
        note(lookEnd ?: "gps_end_other")
        val delay = lookFixAt?.let { it - preciseSince }
        note(when {
            delay == null -> "gps_fix_none"
            delay < 5_000 -> "gps_fix_lt5"
            delay < 10_000 -> "gps_fix_lt10"
            delay < 20_000 -> "gps_fix_lt20"
            else -> "gps_fix_ge20"
        })
    }
    private var burstEnd: Long? = null
    private var preciseSince = 0L
    private var lastBoundaryCheck: Long? = null
    private var probingExit = false
    private var nextVisitProbe: Long? = null
    private var lastCoarseProbePoint: GeoPoint? = null
    // Measure a gradual outward course across several sparse fixes. A slow walker
    // need not cover the whole eight metres between any adjacent pair of readings.
    private val visitDistances = ArrayDeque<ApproachFix>()
    private companion object {
        const val OUTAGE_RETRY_MILLIS = 45_000L
        const val CONFIRMED_VISIT_QUIET_MILLIS = 90_000L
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
        /** The first precise look for an answer once readings return under the timetable. Later looks are short. */
        const val RECOVERY_MILLIS = 120_000L
        /** The wait before the next look. It doubles after each look without an answer, up to eight minutes. */
        const val RECOVERY_RETRY_MILLIS = 120_000L
        /** Fewer readings than this cannot show that a visitor has left. */
        const val DOUBTS_TO_END_A_VISIT = 5
        /** One coarse reading can be wrong by hundreds of metres. Far from every mosque they must agree this long. */
        const val FAR_MILLIS = 60_000L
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
            keepsRequest = false
            recentApproach.clear()
            if (sampling == Sampling.PRECISE && next != Sampling.PRECISE) lookEnded()
            if (next != sampling) note(next.name.lowercase())
            sampling = next
            if (next != Sampling.PRECISE) probingExit = false
        }
        lookEnd = null
    }

    fun start(now: Long, forceBurst: Boolean = false) {
        clock = now
        if (unavailable) return
        // Without a reading yet, this is the first look. Otherwise the app was woken and asks again.
        if (forceBurst && sampling != Sampling.PRECISE) burst(if (lastDistance == null) "first" else "wake", now)
        else if (sampling == Sampling.PARKED) change(Sampling.BALANCED)
    }

    private fun burst(cause: String, now: Long, duration: Long = 120_000, probeExit: Boolean = false) {
        probingExit = probeExit
        burstEnd = now + duration
        if (sampling != Sampling.PRECISE) preciseSince = now
        why(cause)
        change(Sampling.PRECISE, force = sampling == Sampling.PRECISE)
    }

    /** Precise readings for as long as the phone moves, without a new request for every reading. */
    private fun follow(cause: String, now: Long, duration: Long = MOVING_MILLIS) {
        probingExit = false
        if (sampling != Sampling.PRECISE) burst(cause, now, duration)
        else if ((burstEnd ?: now) < now + duration / 2) {
            why(cause)
            burstEnd = now + duration
        }
    }

    /** A visitor who had settled and gets up is usually leaving, and may stop for shoes on the way out. */
    private fun followVisitor(now: Long) {
        movingUntil = now + LEAVING_MILLIS
        follow("leaving", now, LEAVING_MILLIS)
    }

    private fun clearSamplingEvidence(next: Sampling) {
        change(next, force = next == Sampling.BALANCED)
        burstEnd = null; diagnosticStart = null; lastValid = null; retried = false
        quietVisit = false
        checkedInterior = false
        recent.clear()
        detector.clearEvidence()
    }

    fun locationDisabled(disabled: Boolean, now: Long) {
        if (unavailable == disabled) return
        clock = now
        note(if (disabled) "location_off" else "location_on")
        unavailable = disabled
        validFrom = now
        if (disabled) {
            endOutageTrace()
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
            if (eligiblePeriod && !fallback) note("timetable")
            fallback = eligiblePeriod
            clearRecovery()
        } else start(now, forceBurst = true)
    }

    private fun clearRecovery() {
        recoveryStart = null; recoveryOutside = null; recoveryUntil = null
        nextRecovery = 0L; recoveryLooks = 0; farSince = null
    }

    fun period(active: Boolean, now: Long) {
        if (active == eligiblePeriod) return
        clock = now
        if (!active) endOutageTrace()
        eligiblePeriod = active
        requested = false
        if (active && unavailable) note("timetable")
        fallback = active && unavailable
        clearRecovery()
        // A visit confirmed before silence opens waits for a reading that does not rule it out. With the
        // location silent none will come, and the timetable takes over at once.
        if (active && !unavailable && quietVisit) {
            note("visit_handover")
            finishOutageCheck()
        }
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
            burst("window", now, EXIT_PROBE_MILLIS)
        }
    }

    fun accepted(request: Long, now: Long) {
        if (request != generation || sampling == Sampling.PARKED) return
        clock = now
        acceptedAt = now
        if (!fallback && !quietVisit && diagnosticStart == null && lastValid == null) beginOutageCheck(now)
        else if (tracingOutage && !fallback && retried) note("outage_retry_accepted")
    }

    private fun beginOutageCheck(now: Long, keepRequest: Boolean = false) {
        diagnosticStart = now
        keepsRequest = keepRequest
        if (!eligiblePeriod || detector.arrival != null) return
        tracingOutage = true
        tracedCallback = false
        tracedFix = false
        note("outage_start_" + sampling.name.lowercase())
    }

    private fun endOutageTrace() {
        if (tracingOutage) note("outage_end")
        tracingOutage = false
    }

    /**
     * The service holds a reading of this request and is about to pass it on. Until [observe] has judged it,
     * the request does not count as unanswered: the reading may be the very answer that was missing.
     */
    fun readingArrives(request: Long) {
        arriving = request == generation && sampling != Sampling.PARKED
    }

    /** The reading that was announced has been judged, or was dropped before it reached [observe]. */
    fun readingJudged() {
        arriving = false
    }

    /** No reading since Android accepted the request, or since the last one, for twice the interval asked for. */
    private fun overdue(now: Long): Boolean {
        val last = lastValid ?: return false
        val accepted = acceptedAt ?: return false
        return now - maxOf(last, accepted) >= 2 * (if (sampling == Sampling.PRECISE) 5_000L else 60_000L)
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
        clock = now
        note("motion")
        motionHeard = true
        stillSince = null
        tick(now)
        if (!awaitsMotion) return false
        if (detector.arrival == null) return followOutside("motion", now)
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
    private fun followOutside(cause: String, now: Long): Boolean {
        val covered = burstEnd?.takeIf { sampling == Sampling.PRECISE } ?: now
        if (covered < now + MOVING_MILLIS / 2) {
            if (!afford(now, now + MOVING_MILLIS - maxOf(covered, now))) return false
            follow(cause, now)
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

    fun observe(fix: PresenceFix, now: Long, refreshAreas: (() -> Unit)? = null): Boolean {
        clock = now
        // This reading is judged before its request can count as unanswered.
        arriving = true
        tick(now)
        arriving = false
        if (sampling == Sampling.PARKED || unavailable) return false
        if (tracingOutage && !tracedCallback) {
            note("outage_callback")
            tracedCallback = true
        }
        val at = fix.elapsedRealtimeMillis
        val present = detector.arrival != null
        detector.stillSince = stillSince.takeIf { motionHeard }
        val possibleBefore = detector.lastPossible
        if (!detector.observe(fix, now, validFrom, refreshAreas)) {
            // A new but unusable measurement interrupts recovery. Old or mock callbacks add no evidence.
            val previous = recoveryOutside
            if (previous != null && !fix.isMock && at > previous.last && at <= now) recoveryOutside = null
            return false
        }
        approachingOnLastFix = false
        // This reading came after the limit for "no answer", on a request that was left running. Builds before
        // detector 7 dropped such a reading and made the request again. The note is for the reports only.
        if (if (diagnosticStart == null) overdue(now) else keepsRequest)
            note(if (sampling == Sampling.PRECISE) "reading_late_gps" else "reading_late")
        lastValid = now; diagnosticStart = null; retried = false
        if (quietVisit) note("visit_heard")
        quietVisit = false
        doubts = if (detector.arrival != null && detector.lastPossible == possibleBefore) doubts + 1 else 0
        val radius = requireNotNull(fix.accuracyMeters)
        if (sampling == Sampling.PRECISE && lookFixAt == null && radius <= 30.0) lookFixAt = now
        val distance = detector.distance
        val near = distance <= radius + 100
        if (tracingOutage && !tracedFix) {
            val position = if (detector.clearlyAway && (!near || radius <= 30)) "away" else "unclear"
            val accuracy = when {
                radius <= 10 -> "le10"
                radius <= 30 -> "le30"
                else -> "gt30"
            }
            note("outage_fix_${position}_$accuracy")
            tracedFix = true
            if (!fallback) endOutageTrace()
        }
        val settled = at - restSince >= SETTLED_MILLIS
        // Without satellites a reading can be 100 m wide, and several in a row show neither a walk nor an arrival.
        val coarse = radius > 30.0 && at - seenAt >= COARSE_MILLIS
        val moving = moved(fix, radius, distance)
        if (fallback) {
            // The timetable holds the silence until the location gives a clear answer: a visit, or a phone that
            // is away. Readings that cannot tell are no answer, however long they go on.
            if (recoveryStart == null && now >= nextRecovery) {
                val look = if (recoveryLooks++ == 0) RECOVERY_MILLIS else EXIT_PROBE_MILLIS
                recoveryStart = now
                recoveryUntil = now + look
                note("look")
                burst("look", now, look)
            }
            val previous = recoveryOutside
            recoveryOutside = when {
                !detector.clearlyAway || (near && radius > 30) || now - at > MAX_DEPARTURE_GAP_MILLIS -> null
                previous == null || at - previous.last > MAX_DEPARTURE_GAP_MILLIS -> at..at
                else -> previous.first..at
            }
            // Far from every mosque a coarse or sparse reading is an answer too, once several agree.
            farSince = if (near) null else farSince ?: at
            val away = recoveryOutside?.let { it.last - it.first >= 20_000 } == true ||
                farSince?.let { at - it >= FAR_MILLIS } == true
            if (detector.arrival != null || away) {
                note(if (detector.arrival != null) "timetable_end_visit" else "timetable_end_away")
                endFallback()
                endOutageTrace()
            }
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
            if (sampling == Sampling.PRECISE) {
                why("return")
                burstEnd = now + EXIT_PROBE_MILLIS
            } else burst("return", now, EXIT_PROBE_MILLIS)
            probingExit = false
            movingAllowance = 0L
            allowanceAt = now
        } else if (tentativeUntil != null && !fallback) {
            // Keep collecting arrival evidence until this crossing is confirmed or expires. Each indoor reading
            // moves that time on, and every change replaces the request, so one already running is only
            // lengthened once it has less than 15 seconds left.
            if (sampling != Sampling.PRECISE) burst("arrival", now, duration = tentativeUntil - now)
            else if ((burstEnd ?: now) < minOf(tentativeUntil, now + 15_000)) {
                why("arrival")
                burstEnd = tentativeUntil
            }
        } else if (!fallback && now < returnCheckUntil && distance <= 20.0) {
            val until = minOf(now + EXIT_PROBE_MILLIS, returnCheckUntil)
            if (sampling != Sampling.PRECISE) burst("return", now, until - now)
            else if ((burstEnd ?: now) < until - 5_000) {
                why("return")
                burstEnd = until
            }
        } else if (!fallback) {
            if (near) sampleApproach(fix, distance, radius, now, moving, coarse)
            else {
                // Far from every mosque the low-power readings go on. Nothing else would show the way to the next one.
                lookEnd = "gps_end_far"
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
            follow("exterior", now)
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
                burst("visit_coarse", now, EXIT_PROBE_MILLIS)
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
            burst("visit_edge", now, duration = EXIT_PROBE_MILLIS, probeExit = true)
        } else if (backInside) {
            lookEnd = "gps_end_inside"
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
        val cause = if (supportExpired) "visit_quiet" else "visit_coarse"
        if (supportExpired && retry == null) burst(cause, now)
        else burst(cause, now, duration = EXIT_PROBE_MILLIS, probeExit = true)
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
            burst("approach", now, EXIT_PROBE_MILLIS)
        } else if (moving && !movingAway && followOutside("moving", now)) {
            if (entry) checkedInterior = true
        } else if (sampling != Sampling.BALANCED) {
            // A phone seen lying still for 20 seconds, clearly outside, has nothing more to tell a precise request.
            if (now >= movingUntil && restReadings >= 3 &&
                fix.elapsedRealtimeMillis - maxOf(restSince, preciseSince) >= 20_000 && distance > accuracy + 8) {
                lookEnd = "gps_end_rest"
                change(Sampling.BALANCED)
                burstEnd = null
            }
        } else if (lastDistance == null) {
            if (entry) checkedInterior = true
            burst("first", now)
        } else if (entry && (lastEntryCheck == null || now - lastEntryCheck!! >= 300_000)) {
            // Balanced GPS may only report every minute. Give the detector several fresh fixes now.
            checkedInterior = true
            lastEntryCheck = now
            burst("entry", now, duration = 30_000)
        } else if (coarse && lastCoarseLook?.let { now - it < COARSE_LOOK_RETRY_MILLIS } != true) {
            lastCoarseLook = now
            burst("routine", now, duration = COARSE_LOOK_MILLIS)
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
        fallback = false
        clearRecovery()
    }

    /** A confirmed visit's recovery can hand over silence once its accepted location check goes unanswered. */
    fun useFallbackForUnansweredRecovery(): Boolean {
        if (!eligiblePeriod || unavailable || (diagnosticStart == null && !fallback)) return false
        if (!fallback) finishOutageCheck()
        requested = true
        return true
    }

    private fun finishOutageCheck(timedOut: Boolean = false) {
        if (timedOut && tracingOutage) {
            note("outage_fallback")
            tracedCallback = false
        } else endOutageTrace()
        note(if (eligiblePeriod) "timetable" else "no_answer")
        fallback = eligiblePeriod
        clearRecovery()
        detector.reset()
        // While the phone is actually silent, a delayed background alarm must not
        // hide the first usable fix from a provider that comes back on its own.
        clearSamplingEvidence(if (fallback) Sampling.BALANCED else Sampling.PARKED)
    }

    fun tick(now: Long) {
        clock = now
        // A visit that runs out while the location is silent, or after a few stray readings, was not ruled out.
        // Inside the window the timetable takes over. Past the scheduled end the visit simply ends.
        val unheard = (quietVisit || doubts < DOUBTS_TO_END_A_VISIT) && detector.arrival != null &&
            !detector.pastScheduledEnd && detector.expiry?.let { now >= it } == true
        val lapsing = detector.arrival != null && detector.expiry?.let { now >= it } == true
        detector.tick(now)
        if (lapsing && detector.arrival == null) note(if (unheard) "visit_handover" else "visit_lapsed")
        if (detector.arrival == null) {
            lastCoarseProbePoint = null
            visitDistances.clear()
            lastBoundaryCheck = null
            nextVisitProbe = null
            probingExit = false
            quietVisit = false
            doubts = 0
        }
        if (unheard) finishOutageCheck()
        if (unavailable) { fallback = eligiblePeriod; requested = fallback; return }
        if (burstEnd?.let { now >= it } == true) {
            burstEnd = null
            detector.endBurst()
            lookEnd = "gps_end_time"
            change(Sampling.BALANCED)
        }
        if (recoveryUntil?.let { now >= it } == true) {
            // This look found no answer. The timetable goes on, and a later reading may start another look.
            recoveryStart = null; recoveryUntil = null; recoveryOutside = null
            nextRecovery = now + (RECOVERY_RETRY_MILLIS shl minOf(recoveryLooks - 1, 2))
            note("look_unsure")
        }
        val diag = diagnosticStart
        if (arriving) {
            // A reading is in hand. It is judged first: a check that ran now would take its request for
            // unanswered, replace the request, and the reading would be dropped with the old request.
        } else if (diag != null && now >= diag + outageTimeout) {
            if (detector.arrival != null) {
                quietVisit = true
                diagnosticStart = null; retried = false
                note("visit_quiet")
            } else finishOutageCheck(timedOut = true)
        } else if (diag != null && now >= diag + OUTAGE_RETRY_MILLIS && !retried) {
            retried = true
            if (tracingOutage) note("outage_retry")
            change(sampling, force = true)
        } else if (diag == null && sampling != Sampling.PARKED && overdue(now)) {
            if (sampling == Sampling.PRECISE && lastValid!! <= acceptedAt!!) {
                // GPS often needs longer than this for its first reading. A precise request that Android has
                // just accepted, and that has given nothing yet, is left running: a new request would start its
                // wait again. The check for an outage starts now, as it would on a new request.
                note("slow_gps_start")
                lastValid = null
                if (!fallback && !quietVisit) beginOutageCheck(now, keepRequest = true)
            } else {
                note("unanswered")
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
    // An outage check on a request that was left running does not shorten that request: a new end time would
    // replace it. The engine still wakes when the check is due.
    private val outageTimeout get() =
        if (detector.arrival == null) NO_FIX_FALLBACK_MILLIS else CONFIRMED_VISIT_QUIET_MILLIS

    val requestEnd get() = listOfNotNull(burstEnd, diagnosticStart?.takeUnless { keepsRequest }?.plus(outageTimeout),
        recoveryUntil).minOrNull()
    val deadline get() = listOfNotNull(requestEnd, diagnosticStart?.plus(outageTimeout), detector.tentativeUntil, detector.expiry,
        diagnosticStart?.takeUnless { retried }?.plus(OUTAGE_RETRY_MILLIS)).minOrNull()
    val state get() = when {
        fallback -> PresenceState.SCHEDULE_FALLBACK
        detector.checkingExterior -> PresenceState.EXITING
        detector.arrival != null -> PresenceState.VISIT_CONFIRMED
        desired && detector.tentativeUntil != null -> PresenceState.ENTERING
        sampling != Sampling.PARKED -> PresenceState.ACQUIRING
        else -> PresenceState.IDLE
    }
}
