package com.tunisianprayertimes

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.tunisianprayertimes.mosque.MosqueAlarm
import com.tunisianprayertimes.mosque.MosquePeriods
import com.tunisianprayertimes.mosque.MosqueSilenceMonitor
import com.tunisianprayertimes.mosque.MosqueSilenceSettings
import com.tunisianprayertimes.mosque.SilenceCoordinator
import com.tunisianprayertimes.wake.WakeAlarmScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SilenceReceiver : BroadcastReceiver() {
    companion object {
        private const val TAG = "SilenceReceiver"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        Log.d(TAG, "Received action: $action")
        val occurrencePrayer = intent.getStringExtra(SilenceScheduler.EXTRA_PRAYER)?.let { name ->
            Prayer.entries.firstOrNull { it.name == name }
        }
        val occurrenceDay = SilenceScheduler.prayerDayOf(intent)
        val scheduledAt = intent.getLongExtra(SilenceScheduler.EXTRA_TRIGGER_AT, -1).takeIf { it >= 0 }
        val receivedAt = SilenceScheduler.now().toEpochMilli()
        SilenceDiagnostics.record(context, "alarm_received", "action" to action, "prayer" to occurrencePrayer,
            "day" to occurrenceDay?.toString(), "trigger_at_ms" to scheduledAt,
            "delay_ms" to scheduledAt?.let { receivedAt - it })
        fun ignore(reason: String) = SilenceDiagnostics.record(context, "alarm_ignored",
            "action" to action, "prayer" to occurrencePrayer, "day" to occurrenceDay?.toString(), "reason" to reason)

        when (action) {
            SilenceScheduler.ACTION_MOSQUE_OBSERVE, SilenceScheduler.ACTION_MOSQUE_OBSERVE_RETRY -> {
                if (!PrefsManager.isEnabled(context) || !MosqueSilenceSettings.combined(context)) return ignore("mosque_mode_disabled")
                val prayer = occurrencePrayer ?: return ignore("missing_prayer")
                val day = occurrenceDay ?: return ignore("missing_prayer_day")
                val w = SilenceScheduler.windowOf(context, prayer, day) ?: return ignore("window_changed")
                val now = SilenceScheduler.now()
                if (SilenceScheduler.isDismissed(context, prayer, day)) return ignore("dismissed")
                if (now >= w.start) return ignore("silence_window_already_started")
                val early = MosquePeriods.earlyStart(w)
                val retry = action == SilenceScheduler.ACTION_MOSQUE_OBSERVE_RETRY
                if (retry && scheduledAt != early) return ignore("observation_start_changed")
                if (now.toEpochMilli() < early) {
                    if (!retry && scheduledAt == early && early < w.start.toEpochMilli()) {
                        SilenceScheduler.retryMosqueObservation(context, w)
                        return
                    }
                    return ignore("before_observation_window")
                }
                val scope = MosquePeriods.from(listOf(w), now.toEpochMilli())
                if (scope.observation == null) return ignore("outside_observation_window")
                MosqueSilenceMonitor.reconcile(context, canStart = true) {
                    prayerAlarm(prayer.name, MosqueAlarm.OBSERVE)
                }
            }
            "com.tunisianprayertimes.ACTION_SILENCE" -> {
                if (!PrefsManager.isEnabled(context)) return ignore("automatic_silence_disabled")
                val prayerName = intent.getStringExtra("extra_prayer") ?: "UNKNOWN"
                val prayer = occurrencePrayer
                if (prayer != null && !PrefsManager.isPrayerSilenceEnabled(context, prayer)) {
                    Log.d(TAG, "Silence disabled for $prayerName, skipping")
                    return ignore("prayer_disabled")
                }
                // The alarm names its prayer day (6.9). A dismissal covers that occurrence only, and an alarm
                // that no longer matches a window of the scan (the window moved, or a cancel came too late to
                // retract an already dispatched broadcast) is obsolete: everything is armed again instead.
                val prayerDay = occurrenceDay
                if (prayerDay == null && prayer in EidSilenceWindows.prayers) {
                    // A pre-upgrade alarm has no date. Only the current planner may start an Eid silence.
                    ignore("legacy_eid_alarm")
                    SilenceScheduler.scheduleAll(context)
                    return
                }
                val started = if (prayer != null && prayerDay != null) {
                    if (SilenceScheduler.isDismissed(context, prayer, prayerDay)) {
                        Log.d(TAG, "User dismissed $prayerName of $prayerDay, skipping")
                        return ignore("dismissed")
                    }
                    val window = SilenceScheduler.windowOf(context, prayer, prayerDay)
                    if (window == null || SilenceScheduler.now() !in window) {
                        Log.d(TAG, "Obsolete start of $prayerName of $prayerDay, rescheduling")
                        ignore("obsolete_start")
                        SilenceScheduler.scheduleAll(context)
                        return
                    }
                    window
                } else {
                    // An alarm armed before 6.9 carries no prayer day.
                    if (PrefsManager.getAutoSilenceDismissedPrayer(context) == prayerName) return ignore("legacy_dismissal")
                    null
                }
                Log.d(TAG, "Handling the silence window for $prayerName")
                PrefsManager.clearAutoSilenceDismissed(context)
                if (MosqueSilenceSettings.combined(context)) {
                    // Exact, user-requested existing window callback: legal bounded FGS start route.
                    MosqueSilenceMonitor.reconcile(context, canStart = true, burst = true) {
                        prayerAlarm(prayerName, MosqueAlarm.START)
                    }
                } else {
                    SilenceModeController.enableAutoSilence(context, prayer)
                }
                started?.let { ActivePrayerDates.remember(context, PrayerTimesRepository.place(context), it) }
                // Update delegation from cached location in the background,
                // so the next reschedule uses the correct prayer times. Android gives
                // no location here without the background-location permission (6.8).
                if (DelegationLocator.canUpdateTravelInBackground(context)) {
                    val pendingResult = goAsync()
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            if (DelegationLocator.updatePlaceFromLastLocation(context, background = true) == DelegationLocator.FixOutcome.CHANGED) {
                                Log.d(TAG, "Delegation updated at prayer $prayerName, rescheduling")
                                SilenceScheduler.scheduleAll(context)
                            }
                        } catch (e: Exception) {
                            Log.w(TAG, "Failed to update delegation", e)
                        } finally {
                            pendingResult?.finish()
                        }
                    }
                }
            }
            "com.tunisianprayertimes.ACTION_UNSILENCE" -> {
                val prayerName = intent.getStringExtra("extra_prayer") ?: "UNKNOWN"
                if (MosqueSilenceSettings.combined(context)) {
                    Log.d(TAG, "Checking the current mosque visit at the scheduled end of $prayerName")
                    MosqueSilenceMonitor.reconcile(context) { prayerAlarm(prayerName, MosqueAlarm.END) }
                    return
                }
                Log.d(TAG, "Restoring normal mode after $prayerName")
                if (MosqueSilenceSettings.usesOwnedRules(context)) {
                    if (!SilenceScheduler.isOtherSilenceWindowActive(context,
                            runCatching { Prayer.valueOf(prayerName) }.getOrNull(), SilenceScheduler.prayerDayOf(intent))) {
                        SilenceCoordinator.releaseAuto(context)
                    } else ignore("another_window_active")
                    return
                }
                // Snapshot both flags once to avoid a race where manual silence
                // toggles on between the two reads, causing forceNormalMode()
                // to incorrectly clear the user's manual silence.
                val manualActive = PrefsManager.isManualSilenceActive(context)
                val autoActive = PrefsManager.isAutoSilenceActive(context)
                if (manualActive) {
                    Log.d(TAG, "Manual silence is active, skipping auto unsilence")
                    ignore("manual_silence_active")
                    PrefsManager.clearAutoSilenceState(context)
                    SilenceGuardService.stopIfNotNeeded(context)
                    return
                }
                if (autoActive) {
                    val prayer = runCatching { Prayer.valueOf(prayerName) }.getOrNull()
                    if (SilenceScheduler.isOtherSilenceWindowActive(context, prayer, SilenceScheduler.prayerDayOf(intent))) {
                        // Overlapping windows, another occurrence of the same prayer included: the
                        // latest one's own end alarm ends the silence (6.9).
                        Log.d(TAG, "Another silence window is still active, keeping silence")
                        return ignore("another_window_active")
                    }
                    SilenceModeController.disableAutoSilence(context)
                } else if (SilenceStatus.isPhoneSilenced(context) &&
                    !WakeAlarmScheduler.isSilenceUntilAlarmActive(context) &&
                    !PrefsManager.wasAutoSilenceSkippedForAndroidAuto(context) && !AndroidAutoConnection.isProjected(context)) {
                    // Flag was already cleared (manual toggle, scheduleAll, etc.)
                    // but the phone is still silenced — force normal so DND is never
                    // left on permanently. A ringer mode the user chose is left as it
                    // is, and a silence-until-alarm is ended by its own alarm.
                    Log.d(TAG, "Auto-silence flag already cleared, forcing normal mode")
                    SilenceModeController.forceNormalMode(context)
                }
                SilenceModeController.notifyIfMissedCallDuringSilence(context)
            }
            ManualSilenceScheduler.ACTION_MANUAL_UNSILENCE -> {
                ManualSilenceScheduler.syncExpiredTimer(context)
            }
            "com.tunisianprayertimes.ACTION_DELEGATION_CHECK" -> {
                val prayerName = intent.getStringExtra("extra_prayer") ?: "UNKNOWN"
                Log.d(TAG, "Checking delegation before $prayerName")
                if (DelegationLocator.canUpdateTravelInBackground(context)) {
                    val pendingResult = goAsync()
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            checkDelegationBeforePrayer(context, prayerName)
                        } catch (e: Exception) {
                            Log.w(TAG, "Failed to update delegation before $prayerName", e)
                        } finally {
                            pendingResult.finish()
                        }
                    }
                }
            }
            "com.tunisianprayertimes.ACTION_RESCHEDULE" -> {
                Log.d(TAG, "Rescheduling alarms")
                if (DelegationLocator.canUpdateTravelInBackground(context)) {
                    val pendingResult = goAsync()
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            if (DelegationLocator.updatePlaceFromLastLocation(context, background = true) == DelegationLocator.FixOutcome.CHANGED) {
                                Log.d(TAG, "Delegation updated before reschedule")
                            }
                            SilenceScheduler.scheduleAll(context)
                        } catch (e: Exception) {
                            Log.w(TAG, "Failed to update delegation before reschedule", e)
                            SilenceScheduler.scheduleAll(context)
                        } finally {
                            pendingResult.finish()
                        }
                    }
                } else {
                    SilenceScheduler.scheduleAll(context)
                }
            }
        }
    }

    internal suspend fun checkDelegationBeforePrayer(context: Context, prayerName: String): Boolean {
        if (DelegationLocator.updatePlaceFromCurrentLocation(context, background = true) != DelegationLocator.FixOutcome.CHANGED) {
            return false
        }

        Log.d(TAG, "Delegation updated before $prayerName, rescheduling")
        SilenceScheduler.scheduleAll(context)
        return true
    }
}
