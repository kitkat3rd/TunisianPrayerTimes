package com.tunisianprayertimes.mosque

import android.content.Context
import android.os.SystemClock
import com.tunisianprayertimes.ActivePrayerDates
import com.tunisianprayertimes.EidSilenceWindows
import com.tunisianprayertimes.Prayer
import com.tunisianprayertimes.PrayerTimesRepository
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.SilenceScheduler
import com.tunisianprayertimes.mosque.presence.*
import com.tunisianprayertimes.silence.SilenceWindow
import java.time.Instant
import java.util.UUID

internal data class MosquePeriods(val observation: WindowCoverage?, val silence: WindowCoverage?,
    val targets: List<SilenceWindow>, val continuationEnd: Long? = null) {
    companion object {
        const val LEAD = 600_000L
        const val CONTINUATION_MILLIS = 15 * 60_000L
        fun earlyStart(w: SilenceWindow) = minOf(w.start.toEpochMilli(), w.adhan.toEpochMilli() - LEAD)
        fun from(windows: List<SilenceWindow>, now: Long): MosquePeriods {
            fun id(w: SilenceWindow) = "${w.prayer}@${w.prayerDay}"
            val silence = windows.map { PrayerWindow(id(it), it.start.toEpochMilli(), it.end.toEpochMilli()) }
            val watch = windows.flatMap { w ->
                val a = w.adhan.toEpochMilli()
                if (w.start.toEpochMilli() > a + LEAD) listOf(
                    PrayerWindow(id(w) + "/early", earlyStart(w), a),
                    PrayerWindow(id(w), w.start.toEpochMilli(), w.end.toEpochMilli()))
                else listOf(PrayerWindow(id(w), earlyStart(w), w.end.toEpochMilli()))
            }
            val observing = WindowScope.coverage(watch, emptySet(), now)
            val active = WindowScope.coverage(silence, emptySet(), now)
            val ids = active?.occurrences ?: observing?.occurrences.orEmpty().map { it.removeSuffix("/early") }.toSet()
            return MosquePeriods(observing, active, windows.filter { id(it) in ids }.sortedBy { it.start })
        }
    }
}

/** Called under the same lock as the Android DND write. */
internal object AdaptiveMosqueMonitor {
    /** Granted only after Android accepts silence for a confirmed visit in a nominal window. */
    private data class HeldVisit(val areaId: String, val windows: List<SilenceWindow>, val expiresElapsed: Long)
    private data class Runtime(var observation: WindowCoverage, var personal: List<SilenceArea>, var token: String,
        val engine: AdaptiveObservation,
        var observedEnd: Long, var silenceStart: Long? = null,
        var held: HeldVisit? = null, var continuing: Boolean = false,
        var targets: List<SilenceWindow> = emptyList(), var observing: Boolean = false,
        var checkpoint: MosqueVisitCheckpoint? = null, var decision: Decision? = null, var cutoffJobEnd: Long? = null,
        val publicProofs: MutableMap<String, Lazy<PublicBoundaryReference?>> = mutableMapOf()) {
        var areas = personal.filter { it.enabled }
        var excluded = personal.mapTo(hashSetOf()) { it.id }
        /** The power state last written to the reports, and when it was last read. */
        var power: PhonePower? = null
        var powerReadAt = 0L
        /** Google's location service last said that it had no location, and has not said otherwise since. */
        var availabilityLost = false

        fun nearby(index: MosqueCoverage, fix: PresenceFix) {
            val candidates = index.nearby(fix.point, excluded)
            val next = buildList {
                addAll(personal.filter { it.enabled })
                addAll(candidates)
                // A jump outside the lookup cell must still supply departure evidence.
                for (area in areas) if (area.id !in excluded && area !in candidates &&
                    engine.detector.retainForFix(area.id, fix.elapsedRealtimeMillis)) add(area)
                restartVisit?.checkpoint?.areaId?.let { id ->
                    if (id !in excluded && none { it.id == id }) index.area(id)?.let(::add)
                }
            }
            if (next != areas) {
                areas = next
                engine.detector.updateNearby(next)
            }
        }
    }
    private data class Decision(val state: PresenceState, val sampling: AdaptiveObservation.Sampling,
        val desired: Boolean, val arrival: AdaptiveVisitDetector.Arrival?, val provisional: Boolean,
        val continuing: Boolean, val silenceStart: Long?)
    private data class RestartVisit(val checkpoint: MosqueVisitCheckpoint, val held: HeldVisit, val until: Long)
    private data class Schedule(val periods: MosquePeriods, val carriesVisit: Boolean = false)
    private var current: Runtime? = null
    private var restartVisit: RestartVisit? = null
    private var lastServiceRetry = -60_000L
    private fun prefs(c: Context) = c.getSharedPreferences("mosque_presence", Context.MODE_PRIVATE)

    private fun windows(c: Context, instant: Instant) = SilenceScheduler.planner(c).windows(instant)
        .filter { !SilenceScheduler.isDismissed(c, it.prayer, it.prayerDay) }

    fun periods(c: Context): MosquePeriods = synchronized(SilenceCoordinator.serial) {
        schedule(c, SilenceScheduler.now(), SystemClock.elapsedRealtime()).periods
    }

    /** Capture the windows that actually own this write, before a stop or a subsequent fix changes them. */
    fun trialTargets(releasing: Boolean): List<SilenceWindow> = synchronized(SilenceCoordinator.serial) {
        val held = if (releasing) current?.held?.windows ?: restartVisit?.held?.windows else null
        held ?: current?.targets.orEmpty()
    }

    fun recoverVisit(c: Context, interrupted: Boolean): Boolean {
        restartVisit = null
        val saved = MosqueVisitCheckpoint.load(c) ?: return false
        val now = SystemClock.elapsedRealtime()
        val probeUntil = saved.recheckUntil ?: now + MosqueVisitCheckpoint.RECHECK_MILLIS
        val until = saved.recoveryDeadline(probeUntil)
        val unexpected = interrupted || saved.interrupted
        if (now < saved.supportedAt || now >= until && !unexpected || !MosqueSilenceSettings.combined(c) ||
            !PrefsManager.isEnabled(c) || !SilenceCoordinator.mosqueRuleStillActive(c)) return false
        val instant = SilenceScheduler.now()
        val matching = windows(c, instant).filter { MosqueVisitCheckpoint.windowKey(it) in saved.windows }
        if (matching.isEmpty() || matching.size != saved.windows.size) return false
        val wall = instant.toEpochMilli()
        val continuing = matching.any {
            val end = it.end.toEpochMilli()
            wall >= end && wall < end + MosquePeriods.CONTINUATION_MILLIS && now < saved.continuationEnd
        }
        if (!continuing && matching.none { instant in it }) return false
        val areas = PrivateSilenceAreaStore.read(c)
        if (!areas.containsVisit(c, saved) || MosqueReadiness.issues(c, areas).isNotEmpty()) return false
        val checking = saved.copy(recheckUntil = probeUntil, interrupted = unexpected)
        val visit = RestartVisit(checking, HeldVisit(saved.areaId, matching, saved.continuationEnd), until)
        if (now >= until) {
            endFailedRecovery(c, visit, instant, now)
            return false
        }
        if (!checking.save(c) || !MosqueSilenceMonitor.armDeadline(c, until)) return false
        restartVisit = visit
        return true
    }

    private fun schedule(c: Context, instant: Instant, elapsed: Long): Schedule {
        if (!MosqueSilenceSettings.combined(c) || !PrefsManager.isEnabled(c)) return Schedule(MosquePeriods(null, null, emptyList()))
        val windows = windows(c, instant)
        val wall = instant.toEpochMilli()
        val nominal = MosquePeriods.from(windows, wall)
        val r = current
        val held = r?.held?.takeIf {
            !r.engine.fallback && r.engine.desired && r.engine.detector.confirmedAreaId == it.areaId &&
                elapsed < (r.engine.detector.expiry ?: 0L)
        } ?: restartVisit?.takeIf { elapsed < it.until }?.held ?: return Schedule(nominal)
        if (elapsed >= held.expiresElapsed) return Schedule(nominal)
        // An edited or dismissed occurrence cannot lend its old end to a different prayer.
        val tails = held.windows.filter { window ->
            window in windows && wall >= window.end.toEpochMilli() && wall < window.end.toEpochMilli() + MosquePeriods.CONTINUATION_MILLIS
        }
        if (tails.isEmpty() || !SilenceCoordinator.requested(c, SilenceOwner.MOSQUE)) return Schedule(nominal)
        // A new nominal window takes over a still-live visit without toggling its Android rule.
        if (nominal.silence != null) return Schedule(nominal, carriesVisit = true)
        val until = minOf(tails.maxOf { it.end.toEpochMilli() } + MosquePeriods.CONTINUATION_MILLIS,
            wall + (held.expiresElapsed - elapsed))
        val watch = nominal.observation
        val observationStart = watch?.start ?: r?.observation?.start ?: tails.minOf(MosquePeriods::earlyStart)
        val observation = WindowCoverage(observationStart, maxOf(watch?.activeEnd ?: until, until),
            watch?.occurrences.orEmpty() + tails.map(MosquePrayerActions::key))
        return Schedule(MosquePeriods(observation, null, tails, continuationEnd = until), carriesVisit = true)
    }

    fun stop(c: Context, barrier: Boolean) {
        restartVisit = null
        val r = current
        if (barrier && r != null) prefs(c).edit().putLong("adaptive_blocked_start", r.observation.start).commit()
        if (r?.engine?.tracingOutage == true)
            MosqueMetrics.outageStopped(c, r.targets.map(MosquePrayerActions::key), SystemClock.elapsedRealtime())
        if (r != null) finishObservation(c, r)
        current = null
    }
    fun dismiss(c: Context, expected: Set<String>) {
        val before = periods(c)
        val activeIds = before.targets.map(MosquePrayerActions::key).toSet()
        val chosen = expected.intersect(activeIds)
        if (chosen.isEmpty()) return
        MosqueSilenceMonitor.recordDismissals(c, chosen)
        val after = periods(c)
        val beforeWatch = before.observation?.occurrences.orEmpty()
        val afterWatch = after.observation
        if (afterWatch == null || beforeWatch.intersect(afterWatch.occurrences).isEmpty()) {
            MosqueSilenceMonitor.stopLocked(c, needsRearm = false)
        } else {
            // The same observation/active prayer still covers this instant after another prayer was skipped.
            current?.observation = afterWatch
            if (before.silence?.occurrences.orEmpty().intersect(after.silence?.occurrences.orEmpty()).isNotEmpty())
                current?.silenceStart = after.silence?.start
            reconcile(c)
        }
    }

    fun serviceGone(c: Context, token: String?) = synchronized(SilenceCoordinator.serial) {
        val r = current
        if (r != null && token == r.token && r.engine.sampling != AdaptiveObservation.Sampling.PARKED) {
            observationLost(c, serviceLost = true)
        }
    }

    fun observationLost(c: Context, serviceLost: Boolean) {
        val collecting = current?.observing == true
        val checking = restartVisit
        failedStart(c, serviceLost)
        // A failed provider cannot prove an outage. Only an already-owned, confirmed
        // rule can use the finite recheck that also protects an interrupted process.
        stop(c, barrier = false)
        if (collecting && recoverVisit(c, interrupted = true)) {
            prefs(c).edit().remove("adaptive_failed_start").commit()
            MosqueObservationService.cancelNative(c)
        } else {
            // A second failure can end a visit's recheck before the new request is accepted.
            if (checking != null) endFailedRecovery(c, checking, SilenceScheduler.now(), SystemClock.elapsedRealtime())
            MosqueSilenceMonitor.stopLocked(c, needsRearm = false)
        }
        if (collecting) {
            val now = SystemClock.elapsedRealtime()
            val delay = (lastServiceRetry + 60_000L - now).coerceIn(1_000L, 60_000L)
            lastServiceRetry = now + delay
            MosqueSilenceMonitor.requestRecheck(c, delay)
        }
    }

    fun failedStart(c: Context, serviceLost: Boolean) {
        val r = current
        val now = SilenceScheduler.now().toEpochMilli()
        // A service or provider callback can arrive before the end alarm processes the cutoff.
        if (r != null && now >= r.observedEnd) return
        if (serviceLost) MosqueMetrics.flag(c, "interrupted")
        MosqueMetrics.fault(c, "monitor_start_failed", now)
        if (r != null) prefs(c).edit().putLong("adaptive_failed_start", r.observation.start).commit()
    }
    private fun blocked(c: Context, periods: MosquePeriods): Boolean {
        val state = prefs(c)
        return state.getLong("adaptive_blocked_start", -1) == periods.observation?.start ||
            state.getLong("blocked_silence_start", -1) == periods.silence?.start
    }

    fun rearm(c: Context): Boolean =
        prefs(c).edit().remove("adaptive_blocked_start").remove("blocked_silence_start").commit()

    fun reconcile(c: Context, canStart: Boolean = false, deliberate: Boolean = false, burst: Boolean = false,
        recoverUnavailable: Boolean = false): MosqueObservationPlan? {
        val now = SystemClock.elapsedRealtime()
        val instant = SilenceScheduler.now()
        val wall = instant.toEpochMilli()
        if (restartVisit != null && !SilenceCoordinator.requested(c, SilenceOwner.MOSQUE)) abandonRestart(c, now)
        val schedule = schedule(c, instant, now)
        val periods = schedule.periods
        val scope = periods.observation
        val continuing = periods.continuationEnd != null
        val savedAreas = if (scope == null) null else PrivateSilenceAreaStore.read(c)
        val issues = savedAreas?.let { MosqueReadiness.issues(c, it) }.orEmpty()
        val hardLoss = issues.any(MosqueReadiness::locationIssue)
        val restarting = restartVisit
        if (restarting != null) {
            val sameVisit = periods.targets.any { it in restarting.held.windows } &&
                savedAreas?.containsVisit(c, restarting.checkpoint) == true
            if (!sameVisit || issues.isNotEmpty()) {
                if (sameVisit && periods.silence != null && hardLoss && issues.all(MosqueReadiness::locationIssue)) {
                    // This same prayer authorizes schedule fallback while GPS is off. Drop
                    // the location checkpoint without submitting a momentary FALSE to Android.
                    restartVisit = null
                    MosqueVisitCheckpoint.clear(c)
                } else abandonRestart(c, now)
                return reconcile(c, canStart, deliberate, burst)
            }
            if (now >= restarting.until) {
                val scheduled = periods.silence
                if (scheduled != null && !restarting.checkpoint.receivedUsableLocation &&
                    SilenceCoordinator.mosqueRuleStillActive(c) && current?.engine?.useFallbackForUnansweredRecovery() == true) {
                    // This visit already owns silence. Transfer it at its recovery deadline so the
                    // ordinary no-fix timer cannot lift and then reapply the same mosque rule.
                    MosqueSilenceMonitor.rememberUnavailableFallback(c, scheduled)
                    restartVisit = null
                } else endFailedRecovery(c, restarting, instant, now)
                return reconcile(c, canStart, deliberate, burst)
            }
        }
        MosqueMetrics.scope(c, periods, wall, canStart, issues)
        MosqueWalkSharing.scope(c, periods)
        if (scope == null || issues.any { !MosqueReadiness.locationIssue(it) } || continuing && hardLoss) {
            if (current != null) MosqueSilenceMonitor.stopLocked(c, needsRearm = false)
            else SilenceCoordinator.set(c, SilenceOwner.MOSQUE, false)
            return null
        }
        if (deliberate && canStart) rearm(c)
        val enabledAreas = requireNotNull(savedAreas).areas.filter { it.geometry.enabled }
        val personal = savedAreas.areas.map { it.geometry }
        val index = requireNotNull(MosqueCoverage.load(c)) // checked by MosqueReadiness
        var r = current
        if (r != null) {
            val previous = r.observation
            // A timetable refresh can move the start without ending this prayer's observation.
            val continuous = previous.start == scope.start || schedule.carriesVisit ||
                (wall in previous.start until previous.activeEnd && previous.occurrences.any { it in scope.occurrences })
            val confirmedId = r.engine.detector.confirmedAreaId
            if (continuous && r.personal != personal && confirmedId != null) {
                val heldArea = r.areas.firstOrNull { it.id == confirmedId }
                val resolved = personal.firstOrNull { it.id == confirmedId } ?: index.area(confirmedId)
                if (heldArea != null && heldArea == resolved) {
                    finishObservation(c, r)
                    r.personal = personal
                    r.excluded = personal.mapTo(hashSetOf()) { it.id }
                    r.areas = enabledAreas.map { it.geometry } + listOfNotNull(heldArea.takeUnless { confirmedId in r.excluded })
                    r.engine.replaceOtherAreas(r.areas, now)
                    r.publicProofs.clear()
                    r.token = UUID.randomUUID().toString()
                }
            }
            if (!continuous || r.personal != personal) {
                MosqueSilenceMonitor.stopLocked(c, needsRearm = false)
                r = null
            } else r.observation = scope
        }
        val failed = prefs(c).getLong("adaptive_failed_start", -1) == scope.start
        if (failed && canStart) prefs(c).edit().remove("adaptive_failed_start").commit()
        if (blocked(c, periods) || failed && !canStart) {
            if (r != null) MosqueSilenceMonitor.stopLocked(c, needsRearm = false)
            else abandonRestart(c, now)
            return null
        }
        if (r == null) {
            if (continuing && restarting == null || !canStart && !hardLoss && !recoverUnavailable) {
                if (restarting == null) SilenceCoordinator.set(c, SilenceOwner.MOSQUE, false)
                return null
            }
            val engine = AdaptiveObservation(personal, now)
            if (recoverUnavailable) engine.locationDisabled(true, now)
            r = Runtime(scope, personal, UUID.randomUUID().toString(), engine, scope.activeEnd)
            current = r
            mosqueQaEvent("mosque_observation_started") { put("restoring_visit", restarting != null) }
            MosqueSilenceMonitor.rememberObservation(c, scope.activeEnd)
        }
        val engine = r.engine
        // Keep silence through a time change while the same prayer is still active on both schedules.
        if (!schedule.carriesVisit && r.silenceStart != periods.silence?.start) {
            val activeOccurrences = periods.silence?.occurrences.orEmpty()
            val sameActivePrayer = r.silenceStart != null &&
                r.targets.any { instant in it && MosquePrayerActions.key(it) in activeOccurrences }
            if (!sameActivePrayer) engine.period(false, now)
        }
        r.targets = periods.targets
        r.silenceStart = periods.silence?.start
        val startsExtraTime = continuing && !r.continuing
        r.continuing = continuing
        engine.period(periods.silence != null || continuing, now)
        // Past the nominal end this monitor stops with the visit, and could not restore a mistaken release.
        engine.detector.pastScheduledEnd = continuing
        val previouslyDisabled = engine.isUnavailable
        engine.locationDisabled(hardLoss, now)
        if (hardLoss != previouslyDisabled) {
            if (hardLoss) MosqueObservationService.cancelNative(c)
            else {
                // Give the recovered provider a new identity, so a late callback of the old request is ignored.
                r.token = UUID.randomUUID().toString()
                if (!canStart) MosqueSilenceMonitor.requestRecheck(c)
            }
        }
        if (canStart && !hardLoss) {
            engine.start(now, restarting != null || deliberate || burst && engine.detector.arrival == null)
        }
        engine.tick(now)
        recordTelemetry(c, r, startsExtraTime, now, wall)
        val decision = Decision(engine.state, engine.sampling, engine.desired, engine.detector.arrival,
            engine.detector.tentativeUntil != null, continuing, r.silenceStart)
        if (decision != r.decision) {
            r.decision = decision
            mosqueQaEvent("mosque_decision") { put("state", decision.state.name).put("continuing", continuing) }
        }
        MosqueMetrics.decision(c, engine, wall)
        if (continuing && restarting == null && (engine.detector.arrival == null || engine.fallback || !engine.desired)) {
            MosqueSilenceMonitor.stopLocked(c, needsRearm = false)
            return null
        }
        // Android's rule survives this process. Install its wake-up before requesting silence,
        // including the first provisional crossing, while the nominal cutoff still bounds it.
        val scopeEnd = now + scope.activeEnd - wall
        val silenceEnd = periods.silence?.let { now + it.activeEnd - wall }
        val graceEnd = periods.continuationEnd?.let { now + it - wall }
        val deadline = listOfNotNull(scopeEnd, silenceEnd, graceEnd, engine.deadline, restarting?.until).min()
        if (restarting != null || engine.desired) {
            if (!MosqueSilenceMonitor.armDeadline(c, deadline)) {
                MosqueMetrics.fault(c, "deadline_failed", wall)
                MosqueSilenceMonitor.stopLocked(c, needsRearm = false)
                return null
            }
            // Android can kill the process and remove all exact alarms on revocation.
            // Keep an independent opportunity to withdraw an owned rule at this cutoff.
            val ruleEnd = periods.silence?.activeEnd ?: periods.continuationEnd ?: scope.activeEnd
            if (r.cutoffJobEnd != ruleEnd && MosqueLocationSwitchJob.armCutoff(c, ruleEnd)) r.cutoffJobEnd = ruleEnd
        }
        if (restarting == null && !SilenceCoordinator.set(c, SilenceOwner.MOSQUE, engine.desired) && engine.desired) {
            MosqueSilenceMonitor.stopLocked(c, needsRearm = true)
            return null
        }
        if (r.cutoffJobEnd != null && !SilenceCoordinator.requested(c, SilenceOwner.MOSQUE)) {
            MosqueLocationSwitchJob.cancelCutoff(c)
            r.cutoffJobEnd = null
        }
        if (hardLoss && engine.fallback && engine.desired && periods.silence != null) {
            MosqueSilenceMonitor.rememberUnavailableFallback(c, periods.silence)
        } else if (!engine.fallback) MosqueSilenceMonitor.forgetUnavailableFallback(c)
        if (engine.desired && periods.silence != null) {
            for (window in periods.targets) {
                if (instant in window && (window.prayer == Prayer.ISHA || window.prayer in EidSilenceWindows.prayers)) {
                    ActivePrayerDates.remember(c, PrayerTimesRepository.place(c), window)
                }
            }
        }
        val area = engine.detector.confirmedAreaId
        if (!continuing) {
            r.held = if (periods.silence != null && area != null && engine.desired && !engine.fallback &&
                SilenceCoordinator.requested(c, SilenceOwner.MOSQUE)) {
                r.held?.takeIf { it.areaId == area && it.windows == periods.targets } ?: HeldVisit(area, periods.targets,
                    now + (periods.silence.activeEnd - wall) + MosquePeriods.CONTINUATION_MILLIS)
            } else null
        }
        // Enlarge the existing native request before the cutoff; its lifetime must not depend on
        // the end alarm being delivered at the exact instant the old request would have expired.
        val hold = r.held
        if (restarting == null) recordSilencedVisit(c, r, hold, minOf(silenceEnd ?: Long.MAX_VALUE,
            graceEnd ?: Long.MAX_VALUE, engine.detector.expiry ?: Long.MAX_VALUE))
        MosqueMetrics.hold(c, hold != null, periods.continuationEnd)
        val nativeEnd = if (hold == null || periods.silence == null) scope.activeEnd else maxOf(scope.activeEnd,
            minOf(periods.silence.activeEnd + MosquePeriods.CONTINUATION_MILLIS, wall + (hold.expiresElapsed - now)))
        if (r.observedEnd != nativeEnd) {
            r.observedEnd = nativeEnd
            MosqueSilenceMonitor.rememberObservation(c, nativeEnd)
        }
        val observeEnd = now + nativeEnd - wall
        if (!engine.desired) MosqueSilenceMonitor.armDeadline(c, deadline)
        if (hardLoss || engine.sampling == AdaptiveObservation.Sampling.PARKED) {
            MosqueLocationSwitchJob.watch(c)
            // Android only delivers location-switch changes to a live process. Keep a
            // finite prayer-scoped wake even if that process dies while GPS is off.
            if (hardLoss || engine.fallback) MosqueSilenceMonitor.requestRecheck(c, 120_000L)
            finishObservation(c, r)
            return null
        }
        if (r.observing) MosqueMetrics.started(c, wall)
        return MosqueObservationPlan(r.token, observeEnd, deadline,
            engine.sampling == AdaptiveObservation.Sampling.PRECISE, engine.state, r.areas,
            engine.generation, minOf(observeEnd, engine.requestEnd ?: observeEnd), engine.watchesMotion)
    }

    /**
     * What the engine and the phone did since the last look, for the reports. It runs before any release, so a
     * release can name its cause. It never changes a decision.
     */
    private fun recordTelemetry(c: Context, r: Runtime, startsExtraTime: Boolean, now: Long, wall: Long) {
        val notes = r.engine.drainJournal()
        if (!MosqueReportStore.enabled(c)) return
        runCatching {
            for ((at, what) in notes) {
                if (!what.startsWith("outage_")) MosqueWalkSharing.event(c, wall - (now - at), what)
            }
            if (startsExtraTime) MosqueWalkSharing.event(c, wall, "extra_time")
            if (notes.isNotEmpty()) {
                val power = if (notes.any { it.second == "outage_fallback" }) PhonePower.read(c) else null
                MosqueMetrics.notes(c, notes, wall, now, power, r.availabilityLost)
            }
            if (r.power != null && now - r.powerReadAt < 5_000L) return@runCatching
            r.powerReadAt = now
            val power = PhonePower.read(c) ?: return@runCatching
            val before = r.power
            if (power == before) return@runCatching
            r.power = power
            if (before?.saver != power.saver) MosqueWalkSharing.event(c, wall, if (power.saver) "saver_on" else "saver_off")
            if (before?.screenOn != power.screenOn)
                MosqueWalkSharing.event(c, wall, if (power.screenOn) "screen_on" else "screen_off")
            if (before?.idle != power.idle) MosqueWalkSharing.event(c, wall, if (power.idle) "idle_on" else "idle_off")
            // The display itself, apart from Android's awake state above. An unknown state is not written.
            if (power.display != null && before?.display != power.display)
                MosqueWalkSharing.event(c, wall, "display_" + power.display)
            MosqueWalkSharing.power(c, power)
            MosqueMetrics.power(c, power)
        }.onFailure { android.util.Log.w("MosqueReports", "Could not record the engine's notes") }
    }

    private fun endFailedRecovery(c: Context, visit: RestartVisit, instant: Instant, now: Long) {
        // Loss of the process or provider alone says nothing about the sound setting.
        // Report only a withdrawal of verified mosque silence during a still-eligible prayer.
        val affected = if (visit.checkpoint.interrupted && MosqueSilenceSettings.combined(c) &&
            PrefsManager.isEnabled(c) && SilenceCoordinator.mosqueRuleStillActive(c)) {
            windows(c, instant).filter { instant in it && it in visit.held.windows }
        } else emptyList()
        val stillEligible = affected.isNotEmpty() && PrivateSilenceAreaStore.read(c).let { areas ->
            areas.containsVisit(c, visit.checkpoint) && MosqueReadiness.issues(c, areas).isEmpty()
        }
        if (abandonRestart(c, now) && stillEligible) MosqueObservationInterruptions.silenceEndedEarly(c, affected)
    }

    private fun abandonRestart(c: Context, now: Long): Boolean {
        if (restartVisit != null) {
            restartVisit = null
            current?.engine?.let {
                it.detector.reset()
                it.tick(now)
            }
        }
        return SilenceCoordinator.set(c, SilenceOwner.MOSQUE, false)
    }

    private fun recordSilencedVisit(c: Context, r: Runtime, hold: HeldVisit?, cutoff: Long) {
        val engine = r.engine
        val support = listOfNotNull(engine.detector.lastSupport, engine.detector.lastIndoorEstimate).maxOrNull()
        val area = r.areas.firstOrNull { it.id == engine.detector.confirmedAreaId }
        if (hold == null || area == null || support == null || !engine.desired || engine.fallback ||
            !SilenceCoordinator.requested(c, SilenceOwner.MOSQUE)) {
            if (r.checkpoint != null) MosqueVisitCheckpoint.clear(c)
            r.checkpoint = null
            return
        }
        val next = MosqueVisitCheckpoint(area.id, area.revision,
            hold.windows.map { MosqueVisitCheckpoint.windowKey(it) }.toSet(), support, cutoff, hold.expiresElapsed)
        val saved = r.checkpoint
        // Throttle fix updates, but record a new cutoff as soon as the prayer enters its continuation.
        if (saved != null && saved.cutoff > SystemClock.elapsedRealtime() && cutoff >= saved.cutoff &&
            support - saved.supportedAt < 30_000 &&
            saved.copy(supportedAt = support, cutoff = cutoff) == next) return
        if (next.save(c)) r.checkpoint = next
    }

    /**
     * Google's location service said whether it has a location. The reports keep each change: a first "available"
     * with no loss before it says nothing new. The engine never reads it.
     */
    fun availability(c: Context, token: String, available: Boolean) {
        val r = current?.takeIf { it.token == token } ?: return
        if (available != r.availabilityLost) return
        r.availabilityLost = !available
        val wall = SilenceScheduler.now().toEpochMilli()
        runCatching {
            MosqueWalkSharing.event(c, wall, if (available) "availability_back" else "availability_lost")
            if (!available) MosqueMetrics.availabilityLost(c)
        }.onFailure { android.util.Log.w("MosqueReports", "Could not record the location availability") }
    }

    fun motionWatch(token: String, armed: Boolean) {
        current?.takeIf { it.token == token }?.engine?.motionWatched(armed, SystemClock.elapsedRealtime())
    }

    fun motion(c: Context, token: String) {
        val r = current?.takeIf { it.token == token } ?: return
        val followed = r.engine.motion(SystemClock.elapsedRealtime())
        if (followed) reconcile(c)
    }

    fun canActivate(c: Context, alreadyRequested: Boolean): Boolean {
        val r = current ?: return false
        val now = SystemClock.elapsedRealtime()
        val schedule = schedule(c, SilenceScheduler.now(), now)
        val p = schedule.periods
        val continuing = p.continuationEnd != null
        // A binder recheck can cross the boundary after reconcile took its schedule snapshot.
        // Only the already-owned, same visit can bridge that change of prayer or observation.
        if (!(alreadyRequested && schedule.carriesVisit)) {
            if (p.silence == null || p.silence.start != r.silenceStart || p.observation?.start != r.observation.start) return false
        }
        if (blocked(c, p)) return false
        val issues = MosqueReadiness.issues(c)
        if (issues.any { !MosqueReadiness.locationIssue(it) }) return false
        val hardLoss = issues.any(MosqueReadiness::locationIssue)
        // The sound-rule check can run before the location-switch broadcast. Reconciliation
        // owns the transition, including invalidating old fixes and waking a new provider.
        if (hardLoss) return !continuing && p.silence != null
        r.engine.tick(now)
        return r.engine.desired && (!continuing || (r.engine.detector.arrival != null && !r.engine.fallback))
    }

    fun plan(c: Context, token: String): MosqueObservationPlan? =
        if (current?.token == token) reconcile(c)?.takeIf { it.token == token } else null

    fun accepted(c: Context, token: String, generation: Long) {
        val r = current ?: return
        if (r.token != token || r.engine.generation != generation ||
            r.engine.sampling == AdaptiveObservation.Sampling.PARKED) return
        r.engine.accepted(generation, SystemClock.elapsedRealtime())
        MosqueWalkSharing.event(c, SilenceScheduler.now().toEpochMilli(), "request_accepted")
        MosqueSilenceMonitor.observationAccepted(c)
        MosqueMetrics.started(c, SilenceScheduler.now().toEpochMilli())
        recordObservation(c, r)
    }

    private fun recordObservation(c: Context, r: Runtime) {
        if (r.observing) return
        MosqueObservationInterruptions.observing(c)
        r.observing = true
        // When the service really began to observe, or began again after a restart or a pause.
        MosqueWalkSharing.event(c, SilenceScheduler.now().toEpochMilli(), "observing")
    }

    private fun finishObservation(c: Context, r: Runtime) {
        if (!r.observing) return
        MosqueObservationInterruptions.finished(c)
        r.observing = false
    }

    fun observe(c: Context, token: String, generation: Long, fix: PresenceFix, fixTime: Long) {
        // The reading in hand is judged before the engine can take its request for unanswered. Without this,
        // the check in plan() replaced the request of a reading that came late, and the reading was dropped.
        val waiting = current?.takeIf { it.token == token }?.engine
        waiting?.readingArrives(generation)
        try {
            observeArrived(c, token, generation, fix, fixTime)
        } finally {
            waiting?.readingJudged()
        }
    }

    private fun observeArrived(c: Context, token: String, generation: Long, fix: PresenceFix, fixTime: Long) {
        val plan = plan(c, token)
        if (plan == null || plan.generation != generation) return
        val runtime = current ?: return
        val engine = runtime.engine
        val previousArrival = engine.detector.arrival
        val previousAreaId = engine.detector.confirmedAreaId
        val wasProvisional = engine.detector.tentativeUntil != null
        val now = SystemClock.elapsedRealtime()
        val used = engine.observe(fix, now) { runtime.nearby(requireNotNull(MosqueCoverage.load(c)), fix) }
        if (used && engine.fallback) MosqueSilenceMonitor.forgetUnavailableFallback(c)
        // The visitor may cross between two saved halls without a clean exit in between.
        // Keep the original prayer deadline when fresh evidence establishes the new hall.
        val nextArea = engine.detector.confirmedAreaId
        runtime.held?.let { held ->
            if (used && nextArea != null && previousArrival != null && nextArea != held.areaId)
                runtime.held = held.copy(areaId = nextArea)
        }
        mosqueQaEvent("mosque_fix") {
            put("used", used).put("accuracy_m", fix.accuracyMeters).put("state", engine.state.name)
                .put("confirmed_area_id", engine.detector.confirmedAreaId)
        }
        val restarting = restartVisit
        var hasRecentIndoorEstimates = false
        if (used && restarting != null && now < restarting.until &&
            now - fix.elapsedRealtimeMillis <= MAX_DEPARTURE_GAP_MILLIS) {
            val areaId = restarting.checkpoint.areaId
            val evidence = if (engine.detector.confirmedAreaId == areaId) AdaptiveVisitDetector.RestartEvidence.INSIDE
            else engine.detector.recheckVisit(areaId, fix)
            when (evidence) {
                AdaptiveVisitDetector.RestartEvidence.INSIDE -> {
                    if (engine.detector.confirmedAreaId == areaId) {
                        runtime.held = restarting.held
                        restartVisit = null
                        engine.tick(now)
                    }
                }
                AdaptiveVisitDetector.RestartEvidence.OUTSIDE -> abandonRestart(c, now)
                AdaptiveVisitDetector.RestartEvidence.INDOOR_ESTIMATES ->
                    hasRecentIndoorEstimates = fix.elapsedRealtimeMillis >= restarting.until - MAX_DEPARTURE_GAP_MILLIS
                AdaptiveVisitDetector.RestartEvidence.UNCERTAIN -> Unit
            }
        }
        if (used && restarting != null && restartVisit === restarting) {
            val saved = restarting.checkpoint
            val probeUntil = requireNotNull(saved.recheckUntil)
            val extend = hasRecentIndoorEstimates && restarting.until == saved.supportDeadline &&
                minOf(probeUntil, saved.cutoff) > restarting.until
            if (!saved.receivedUsableLocation || extend) {
                // Remember inconclusive fixes across a kill so they cannot trigger the no-fix handoff.
                val answered = saved.copy(receivedUsableLocation = true)
                val checking = if (extend) answered.copy(recoveryGraceGranted = true) else answered
                val checkpoint = if (checking.save(c)) checking else {
                    // A failed commit can still update in-memory preferences. Retire that uncommitted grant.
                    if (extend) answered.save(c)
                    answered
                }
                val until = checkpoint.recoveryDeadline(probeUntil)
                restartVisit = restarting.copy(checkpoint = checkpoint, until = until)
            }
        }
        MosqueWalkSharing.fix(c, fix, fixTime, used, now - fix.elapsedRealtimeMillis)
        if (used) {
            val arrived = previousArrival == null && engine.detector.arrival != null
            val departed = previousAreaId != null && engine.detector.departureOnLastFix != null && nextArea == null
            if (arrived) MosqueWalkSharing.event(c, fixTime, "arrival")
            if (departed) MosqueWalkSharing.event(c, fixTime, "departure")
            // Observation and reporting failures must never postpone the subsequent silence reconciliation.
            runCatching {
                if (MosqueFieldTrial.isActive(c)) {
                    val owner = nextArea ?: previousAreaId.takeIf { departed }
                    val accurate = fix.accuracyMeters?.let { it > 0 && it <= 30.0 } == true && !fix.isMock
                    val candidate = if (fix.isMock || owner == null && !accurate) BoundaryCandidate() else
                        PublicBoundaryEvidence.candidate(runtime.areas, fix.point, fix.accuracyMeters, owner)
                    val proof = runtime.proof(c, candidate.area)
                    MosqueFieldTrial.observed(c, { runtime.targets }, fix.elapsedRealtimeMillis, nextArea != null,
                        departed, proof.takeIf { owner != null }, accurate = accurate,
                        nearby = proof.takeIf { owner == null },
                        ambiguousNearby = owner == null && (candidate.ambiguous || candidate.area != null && proof == null),
                        ruleEligible = runtime.silenceStart != null || runtime.continuing)
                }
            }.onFailure { android.util.Log.w("MosqueReports", "Could not record field-trial fix") }
            runCatching { recordBoundary(c, runtime, fix, fixTime, arrived, departed, previousAreaId, nextArea) }
                .onFailure { android.util.Log.w("MosqueReports", "Could not record boundary observation") }
        }
        if (used && !wasProvisional && engine.detector.tentativeUntil != null) MosqueWalkSharing.event(c, fixTime, "provisional")
        // The reading the detector acts on counts as entry evidence, whether indoors or arriving at the wall.
        MosqueMetrics.fix(c, used, fix.accuracyMeters, SystemClock.elapsedRealtime() - fix.elapsedRealtimeMillis,
            used && (engine.detector.distance <= 0 || engine.detector.tentativeUntil != null),
            SilenceScheduler.now().toEpochMilli())
        // A first native fix can race the asynchronous request-accepted callback.
        if (used && engine.sampling != AdaptiveObservation.Sampling.PARKED)
            recordObservation(c, runtime)
        reconcile(c)
    }

    private fun recordBoundary(
        c: Context, runtime: Runtime, fix: PresenceFix, at: Long, arrived: Boolean, departed: Boolean,
        previousArea: String?, currentArea: String?,
    ) {
        // Mock locations are useful for controlled tests, but do not describe the released public footprint.
        if (fix.isMock || !MosqueReportStore.enabled(c)) return
        if (previousArea != null && currentArea != null && previousArea != currentArea) {
            MosqueWalkSharing.ambiguousBoundary(c)
            return
        }
        val transition = if (arrived) "entry" else if (departed) "exit" else null
        if (transition == null && currentArea != null) return
        val owner = if (arrived) currentArea else if (departed) previousArea else null
        if (transition != null && owner == null) return
        val area = PublicBoundaryEvidence.candidate(runtime.areas, fix.point, fix.accuracyMeters, owner).area
        val proof = runtime.proof(c, area)
        if (area == null || proof == null) {
            if (transition != null) MosqueWalkSharing.ambiguousBoundary(c)
            return
        }
        val reading = PublicBoundaryEvidence.at(area, fix.point, fix.accuracyMeters)
        if (transition != null) MosqueMetrics.boundary(c, proof, transition, reading, at)
        val kind = if (arrived) "arrival" else if (departed) "departure" else "approach"
        MosqueWalkSharing.boundary(c, at, kind, proof, reading.sector, area.polygons)
    }

    private fun Runtime.proof(c: Context, area: SilenceArea?): Lazy<PublicBoundaryReference?>? {
        area ?: return null
        return publicProofs[area.id] ?: PublicBoundaryEvidence.proof(c, area)?.also { publicProofs[area.id] = it }
    }
    fun requestedState(c: Context): PresenceState? = synchronized(SilenceCoordinator.serial) {
        current?.engine?.state?.takeIf { SilenceCoordinator.requested(c, SilenceOwner.MOSQUE) }
    }

    fun fallbackRequested(c: Context): Boolean = requestedState(c) == PresenceState.SCHEDULE_FALLBACK

    fun status(c: Context): PresenceState? {
        reconcile(c)
        current?.let { return it.engine.state }
        val p = periods(c)
        return p.observation?.let {
            if (blocked(c, p)) PresenceState.INACTIVE_NEEDS_REARM
            else if (prefs(c).getLong("adaptive_failed_start", -1) == it.start) PresenceState.INACTIVE_NEEDS_SETUP else null
        }
    }
}
