package com.tunisianprayertimes.mosque

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.location.Location
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import com.tunisianprayertimes.BuildConfig
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.SilenceDiagnostics
import com.tunisianprayertimes.SilenceScheduler
import com.tunisianprayertimes.mosque.presence.*
import com.tunisianprayertimes.silence.SilenceWindow

internal fun Location.toMosqueFix(): PresenceFix {
    val mock = if (Build.VERSION.SDK_INT >= 31) isMock else @Suppress("DEPRECATION") isFromMockProvider
    // Only the isolated route-test APK accepts mock positions from the fused provider.
    // Ordinary debug and release builds keep Android's mock flag for the detector.
    return PresenceFix(GeoPoint(latitude, longitude), if (hasAccuracy()) accuracy.toDouble() else null,
        elapsedRealtimeNanos / 1_000_000L, mock && !BuildConfig.MOSQUE_DEVICE_TEST)
}

internal const val ARRIVAL_FIX_INTERVAL_MILLIS = 2_000L

data class MosqueObservationPlan(val token: String, val endElapsed: Long, val deadlineElapsed: Long,
    val highAccuracy: Boolean, val state: PresenceState, val areas: List<SilenceArea>,
    val generation: Long = 0, val providerEnd: Long = endElapsed, val watchesMotion: Boolean = false) {
    // A confirmed visitor needs timely balanced updates to detect the start of a walk out.
    internal val intervalMillis: Long get() = when {
        highAccuracy -> ARRIVAL_FIX_INTERVAL_MILLIS
        state == PresenceState.VISIT_CONFIRMED || state == PresenceState.EXITING -> 15_000L
        else -> 60_000L
    }
}

/** Production authority: actual planner intervals, never the future-prayer/45-minute bridge lookup. */
object MosqueSilenceMonitor {
    private const val EDITED_WINDOW = "edited_window"
    private var recoveryDone = false
    // Only a successful AlarmManager call in this process can establish this value.
    private var armedDeadline: Long? = null
    private data class Recheck(val at: Long, val occurrences: Set<String>, val watchesService: Boolean,
        val parkedToken: String?)
    private var armedRecheck: Recheck? = null
    private fun prefs(context: Context) = context.getSharedPreferences("mosque_presence", Context.MODE_PRIVATE)
    private fun boot(context: Context) = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1).toString()

    fun hasWindow(context: Context): Boolean = synchronized(SilenceCoordinator.serial) {
        AdaptiveMosqueMonitor.periods(context).silence != null
    }

    fun canObserve(context: Context): Boolean = synchronized(SilenceCoordinator.serial) {
        AdaptiveMosqueMonitor.periods(context).observation != null
    }

    internal fun rememberObservation(context: Context, end: Long) {
        val state = prefs(context)
        if (state.getLong("window_end", -1) != end || state.getString("boot", null) != boot(context))
            state.edit().putString("boot", boot(context)).putLong("window_end", end).commit()
    }

    internal fun rememberUnavailableFallback(context: Context, active: WindowCoverage) {
        val state = prefs(context)
        if (state.getStringSet("fallback_prayers", null) == active.occurrences &&
            state.getLong("fallback_end_wall", 0) == active.activeEnd && !state.contains(MosqueVisitCheckpoint.KEY)) return
        val remaining = active.activeEnd - SilenceScheduler.now().toEpochMilli()
        // A cold start must see either the confirmed visit or its scheduled fallback in the same journal.
        state.edit().remove(MosqueVisitCheckpoint.KEY).putStringSet("fallback_prayers", active.occurrences)
            .putLong("fallback_end_wall", active.activeEnd)
            .putLong("fallback_end_elapsed", SystemClock.elapsedRealtime() + remaining).commit()
    }

    internal fun forgetUnavailableFallback(context: Context) {
        val state = prefs(context)
        if (state.contains("fallback_prayers")) state.edit().remove("fallback_prayers")
            .remove("fallback_end_wall").remove("fallback_end_elapsed").commit()
    }

    /** Stable prayer/day suppression survives the legacy place-change dismissal pruning. */
    fun recordDismissals(context: Context, occurrences: Collection<String>) = synchronized(SilenceCoordinator.serial) {
        MosqueMetrics.dismiss(context, occurrences)
        val today = SilenceScheduler.now().atZone(com.tunisianprayertimes.PrayerTimesRepository.place(context).zone).toLocalDate()
        val state = prefs(context)
        val kept = (state.getStringSet("dismissed_occurrences", emptySet()).orEmpty() + occurrences).filter { key ->
            runCatching { !java.time.LocalDate.parse(key.substringAfter('@')).isBefore(today.minusDays(4)) }.getOrDefault(false)
        }
        state.edit().putStringSet("dismissed_occurrences", kept.toSet()).commit()
    }
    fun isDismissed(context: Context, occurrence: String): Boolean = synchronized(SilenceCoordinator.serial) {
        prefs(context).getStringSet("dismissed_occurrences", emptySet()).orEmpty().contains(occurrence)
    }

    /** canStart identifies a visible action, a scoped exact alarm, or a platform-exempt broadcast. */
    internal fun reconcile(context: Context, canStart: Boolean = false, deliberate: Boolean = false,
        burst: Boolean = false, transition: Int? = null, onForegroundStartDenied: (() -> Unit)? = null,
        trigger: (MosqueObservationDiagnostics.() -> Unit)? = null) {
        val app = context.applicationContext
        val plan = synchronized(SilenceCoordinator.serial) {
            recoverLocked(app)
            traceObservationTrigger(app, trigger) {
                AdaptiveMosqueMonitor.reconcile(app, canStart, deliberate, burst, transition)
            }
        }
        MosqueMetrics.finish(app, SilenceScheduler.now().toEpochMilli())
        if (plan != null && canStart) MosqueObservationService.start(app, plan.token, onForegroundStartDenied)
        else if (plan == null) MosqueObservationService.stop(app)
    }

    private fun isEditedWindowOpen(context: Context, key: String): Boolean {
        val now = SilenceScheduler.now()
        return AdaptiveMosqueMonitor.periods(context).targets.any {
            now in it && MosqueVisitCheckpoint.windowKey(it) == key
        }
    }

    internal fun checkEditedWindow(context: Context, window: SilenceWindow, canStart: Boolean) {
        val app = context.applicationContext
        synchronized(SilenceCoordinator.serial) {
            if (!isEditedWindowOpen(app, MosqueVisitCheckpoint.windowKey(window))) return
            if (canStart) {
                SilenceDiagnostics.record(app, "mosque_window_edit_check", "prayer" to window.prayer)
                reconcile(app, canStart = true, burst = true, onForegroundStartDenied = {
                    requestEditedWindowRecheck(app, window)
                })
            } else {
                requestEditedWindowRecheck(app, window)
            }
        }
    }

    private fun requestEditedWindowRecheck(context: Context, window: SilenceWindow) {
        val delay = 1_000L
        if (window.end.toEpochMilli() - SilenceScheduler.now().toEpochMilli() <= delay ||
            !MosqueReadiness.ready(context)) return
        val intent = Intent(context, MosqueControlReceiver::class.java)
            .setAction(MosqueControlReceiver.RECHECK_EDIT)
            .setData(Uri.fromParts("prayer", MosquePrayerActions.key(window), null))
            .putExtra(EDITED_WINDOW, MosqueVisitCheckpoint.windowKey(window))
        val pending = PendingIntent.getBroadcast(context, 81_204, stampObservation(context, intent),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_ONE_SHOT)
        try {
            deadlineManager(context).setExactAndAllowWhileIdle(
                AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + delay, pending)
            SilenceDiagnostics.record(context, "mosque_window_edit_recheck_armed", "prayer" to window.prayer)
        } catch (error: RuntimeException) {
            SilenceDiagnostics.record(context, "mosque_window_edit_recheck_failed", "reason" to error.javaClass.simpleName)
        }
    }

    internal fun editedWindowRecheckDelivered(context: Context, intent: Intent) {
        val window = intent.getStringExtra(EDITED_WINDOW) ?: return
        synchronized(SilenceCoordinator.serial) {
            if (stillObserving(context, intent) && isEditedWindowOpen(context, window)) {
                reconcile(context, canStart = true, burst = true)
            }
        }
    }

    internal fun canActivateLocked(context: Context, alreadyRequested: Boolean = false) =
        AdaptiveMosqueMonitor.canActivate(context, alreadyRequested)

    fun onLocation(context: Context, token: String, location: Location, generation: Long = 0) = synchronized(SilenceCoordinator.serial) {
        AdaptiveMosqueMonitor.observe(context, token, generation, location.toMosqueFix(), location.time)
    }

    fun plan(context: Context, token: String): MosqueObservationPlan? = synchronized(SilenceCoordinator.serial) {
        AdaptiveMosqueMonitor.plan(context, token)
    }

    /** The phone's motion sensor woke the service: the phone is being carried. */
    fun onMotion(context: Context, token: String) = synchronized(SilenceCoordinator.serial) {
        AdaptiveMosqueMonitor.motion(context, token)
    }

    /** The service armed or disarmed its motion sensor. Armed and silent, the phone is not being carried. */
    fun onMotionWatch(token: String, armed: Boolean) = synchronized(SilenceCoordinator.serial) {
        AdaptiveMosqueMonitor.motionWatch(token, armed)
    }

    internal fun stopLocked(context: Context, needsRearm: Boolean) {
        val released = SilenceCoordinator.set(context, SilenceOwner.MOSQUE, false)
        forgetUnavailableFallback(context)
        AdaptiveMosqueMonitor.stop(context, needsRearm)
        cancelRecheck(context)
        if (released) {
            MosqueLocationSwitchJob.cancel(context)
            deadlineManager(context).cancel(deadlineIntent(context))
            armedDeadline?.let { SilenceDiagnostics.record(context, "mosque_deadline_cancelled", "deadline_elapsed_ms" to it) }
            armedDeadline = null
        }
        MosqueObservationService.cancelNative(context)
        DetectionRecording.stopped(context)
    }

    internal fun recoverLocked(context: Context) {
        if (recoveryDone) return
        recoveryDone = true
        val state = prefs(context)
        val observation = MosqueObservationInterruptions.recover(context)
        // Older versions journaled a boundary-only visit by its silence start. Its samples
        // cannot be reused, and an interrupted or paused visit still needs an explicit recheck.
        if (state.contains("coverage_start")) {
            val edit = state.edit().remove("coverage_start").remove("live").remove("needs_rearm").remove("token")
            val start = state.getLong("coverage_start", -1)
            if (start >= 0 && (state.getBoolean("live", false) || state.getBoolean("needs_rearm", false))) {
                edit.putLong("blocked_silence_start", start)
            }
            edit.commit()
        }
        val recoveringVisit = AdaptiveMosqueMonitor.recoverVisit(context, observation.unexpectedInterruption)
        val sameBootWindow = state.getString("boot", null) == boot(context) &&
            state.getLong("window_end", 0) > SilenceScheduler.now().toEpochMilli()
        val active = AdaptiveMosqueMonitor.periods(context).silence
        val wasUnavailable = active != null && state.getStringSet("fallback_prayers", null).orEmpty().any { it in active.occurrences } &&
            SilenceScheduler.now().toEpochMilli() < state.getLong("fallback_end_wall", 0) &&
            SystemClock.elapsedRealtime() < state.getLong("fallback_end_elapsed", 0)
        // A parked process can be cold-started by the very switch that restored GPS.
        // Preserve only its owned nominal fallback while fresh positions establish where it is.
        val recheckFallback = !recoveringVisit && sameBootWindow && active != null &&
            SilenceCoordinator.mosqueRuleStillActive(context) && MosqueReadiness.issues(context).let {
                it.all(MosqueReadiness::locationIssue) && (it.isNotEmpty() || wasUnavailable)
            }
        SilenceDiagnostics.record(context, "mosque_recovery", "rechecking_visit" to recoveringVisit,
            "rechecking_fallback" to recheckFallback)
        if (recheckFallback) AdaptiveMosqueMonitor.reconcile(context, recoverUnavailable = wasUnavailable)
        else {
            forgetUnavailableFallback(context)
            if (!recoveringVisit) SilenceCoordinator.set(context, SilenceOwner.MOSQUE, false)
        }
        // A delivered GMS transition can itself cold-start this process. Preserve its finite, same-boot
        // registration until the receiver validates the actual current window; otherwise every cold
        // arrival would lose its legitimate start route in Application.onCreate.
        if (!MosqueSilenceSettings.combined(context) || !PrefsManager.isEnabled(context) ||
            !sameBootWindow)
            MosqueObservationService.removeSavedGeofences(context)
        else {
            MosqueObservationService.removeSavedGeofences(context, includeCurrent = false)
            if (recoveringVisit || observation.wasObserving) requestRecheck(context)
        }
    }

    fun environmentChanged(context: Context, failed: Boolean = false) {
        synchronized(SilenceCoordinator.serial) {
            SilenceDiagnostics.record(context, "mosque_environment_changed", "start_failed" to failed)
            if (failed) AdaptiveMosqueMonitor.observationLost(context, serviceLost = false)
            else stopLocked(context, needsRearm = false)
        }
        // No implicit location start after edits/settings changes; the screen offers an explicit recheck.
    }
    fun skip(context: Context, expected: Set<String>) {
        synchronized(SilenceCoordinator.serial) {
            AdaptiveMosqueMonitor.dismiss(context, expected)
        }
        MosqueObservationService.stop(context)
    }
    fun status(context: Context): PresenceState? = synchronized(SilenceCoordinator.serial) {
        AdaptiveMosqueMonitor.status(context)
    }
    fun endWall(context: Context): Long? = synchronized(SilenceCoordinator.serial) {
        AdaptiveMosqueMonitor.periods(context).let { it.silence?.activeEnd ?: it.continuationEnd }
    }

    private fun deadlineManager(context: Context) = context.getSystemService(AlarmManager::class.java)

    // Both an alarm and a redelivered service intent may arrive after an edit or dismissal.
    // A scope includes the early/nominal distinction and both clock bounds survive process loss.
    internal fun stampObservation(context: Context, intent: Intent): Intent {
        val scope = AdaptiveMosqueMonitor.periods(context).observation ?: return intent
        val remaining = scope.activeEnd - SilenceScheduler.now().toEpochMilli()
        return intent.putStringArrayListExtra("scope", ArrayList(scope.occurrences))
            .putExtra("until_elapsed", SystemClock.elapsedRealtime() + remaining)
            .putExtra("until_wall", scope.activeEnd).putExtra("boot", boot(context))
    }

    internal fun stillObserving(context: Context, intent: Intent): Boolean {
        if (intent.getStringExtra("boot") != boot(context) ||
            SystemClock.elapsedRealtime() >= intent.getLongExtra("until_elapsed", 0) ||
            SilenceScheduler.now().toEpochMilli() >= intent.getLongExtra("until_wall", 0)) return false
        val scope = AdaptiveMosqueMonitor.periods(context).observation ?: return false
        return intent.getStringArrayListExtra("scope")?.any { it in scope.occurrences } == true
    }

    private fun recheckIntent(context: Context) =
        Intent(context, MosqueControlReceiver::class.java).setAction(MosqueControlReceiver.RECHECK)

    internal fun cancelRecheck(context: Context) {
        val pending = PendingIntent.getBroadcast(context, 81_203, recheckIntent(context),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
        if (pending != null) deadlineManager(context).cancel(pending)
        armedRecheck = null
    }

    internal fun observationAccepted(context: Context) {
        if (armedRecheck?.watchesService == false) cancelRecheck(context)
    }

    internal fun serviceHeartbeat(context: Context) = synchronized(SilenceCoordinator.serial) {
        val armed = armedRecheck
        if (armed?.watchesService != true || armed.at <= SystemClock.elapsedRealtime() + 22_000)
            requestRecheck(context, 45_000L, watchService = true)
    }

    internal fun parked(context: Context) {
        val token = prefs(context).getString("geofence_token", null) ?: return
        // MODE_CHANGED is registered-only. Recheck the switch even if Android removes
        // the cached process. The check wakes only during the prayer observation period
        // and leaves the location provider stopped when the registered circles are healthy.
        requestRecheck(context, 120_000L, parkedToken = token)
    }

    internal fun requestRecheck(context: Context, delay: Long = 1_000L, watchService: Boolean = false,
        parkedToken: String? = null) {
        val scope = AdaptiveMosqueMonitor.periods(context).observation ?: return
        if (scope.activeEnd - SilenceScheduler.now().toEpochMilli() <= delay) return
        val now = SystemClock.elapsedRealtime()
        val at = now + delay
        val armed = armedRecheck
        if (armed != null && armed.at > now && armed.occurrences == scope.occurrences) {
            // A healthy service moves its safety wake forward before it fires. Never move
            // a pending urgent recovery later. The DND release deadline is a separate alarm.
            if (watchService && armed.parkedToken == null && (!armed.watchesService || armed.at > now + 22_000)) return
            // Replace a settings-only check with a provider recovery on location loss.
            if (!watchService && !armed.watchesService && armed.at <= at &&
                (armed.parkedToken == null || armed.parkedToken == parkedToken)) return
        }
        val manager = deadlineManager(context)
        if (Build.VERSION.SDK_INT >= 31 && !manager.canScheduleExactAlarms()) return
        val intent = stampObservation(context, recheckIntent(context)).putExtra("service_watch", watchService)
            .putExtra("parked_registration", parkedToken).putExtra("recheck_elapsed", at)
        val pending = PendingIntent.getBroadcast(context, 81_203, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        try {
            manager.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, pending)
            armedRecheck = Recheck(at, scope.occurrences, watchService, parkedToken)
            SilenceDiagnostics.record(context, "mosque_recheck_armed", "delay_ms" to delay,
                "service_watch" to watchService, "parked_settings" to (parkedToken != null))
        } catch (error: RuntimeException) {
            SilenceDiagnostics.record(context, "mosque_recheck_failed", "reason" to error.javaClass.simpleName)
        }
    }

    internal fun recheckDelivered(context: Context, intent: Intent) {
        synchronized(SilenceCoordinator.serial) {
            if (!stillObserving(context, intent)) return
            if (armedRecheck?.at == intent.getLongExtra("recheck_elapsed", 0)) armedRecheck = null
            val parkedToken = intent.getStringExtra("parked_registration")
            if (parkedToken != null && MosqueObservationService.validGeofenceToken(context, parkedToken) &&
                MosqueReadiness.ready(context) && !SilenceCoordinator.requested(context, SilenceOwner.MOSQUE)) {
                if (!MosqueObservationService.refreshRunning()) requestRecheck(context, 120_000L, parkedToken = parkedToken)
                return
            }
        }
        // Handler delays use uptime. A watch delivered after sleep must also advance
        // the detector's elapsed-time deadlines and check the native request.
        if (intent.getBooleanExtra("service_watch", false) && MosqueObservationService.refreshRunning()) return
        reconcile(context, canStart = true, burst = true)
    }
    private fun deadlineIntent(context: Context) = PendingIntent.getBroadcast(context, 81_201,
        Intent(context, MosqueControlReceiver::class.java).setAction(MosqueControlReceiver.DEADLINE),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    internal fun deadlineDelivered(context: Context) {
        synchronized(SilenceCoordinator.serial) {
            SilenceDiagnostics.record(context, "mosque_deadline_received", "deadline_elapsed_ms" to armedDeadline)
            armedDeadline = null
        }
        reconcile(context)
    }

    internal fun armDeadline(context: Context, elapsed: Long): Boolean {
        val manager = deadlineManager(context)
        return try {
            if (Build.VERSION.SDK_INT >= 31 && !manager.canScheduleExactAlarms()) {
                armedDeadline = null
                SilenceDiagnostics.record(context, "mosque_deadline_failed", "deadline_elapsed_ms" to elapsed,
                    "reason" to "missing_exact_alarm_access")
                return false
            }
            // A live earlier wake can reevaluate the visit. Keep it in place while later fixes
            // extend support, rather than continually pushing the safety alarm into the future.
            val armed = armedDeadline
            if (armed != null && armed > SystemClock.elapsedRealtime() && armed <= elapsed) return true
            manager.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, elapsed, deadlineIntent(context))
            armedDeadline = elapsed
            SilenceDiagnostics.record(context, "mosque_deadline_armed", "deadline_elapsed_ms" to elapsed)
            true
        } catch (error: RuntimeException) {
            armedDeadline = null
            SilenceDiagnostics.record(context, "mosque_deadline_failed", "deadline_elapsed_ms" to elapsed,
                "reason" to error.javaClass.simpleName)
            false
        }
    }
}
