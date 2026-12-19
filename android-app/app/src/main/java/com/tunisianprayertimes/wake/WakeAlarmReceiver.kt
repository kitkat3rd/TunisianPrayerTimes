package com.tunisianprayertimes.wake

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat
import com.tunisianprayertimes.telemetry.AlarmOutcomes
import com.tunisianprayertimes.ManualSilenceScheduler
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.SilenceStatus
import com.tunisianprayertimes.WakeMainAlarmMode
import com.tunisianprayertimes.isSuppressedWakeOccurrence
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class WakeAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val triggerPayload = intent.toWakeTriggerPayload() ?: return
        val receivedAt = System.currentTimeMillis()
        if (triggerPayload.mainAlarmMode == WakeMainAlarmMode.PRAYER_RELATIVE && !PrefsManager.canUsePlaceForAutomation(context)) {
            AlarmOutcomes.received(context, "wake", triggerPayload.eventId, triggerPayload.triggerAtMillis, receivedAt)
            triggerPayload.recordWakeOutcome(context, AlarmOutcomes.Outcome.SUPPRESSED)
            return
        }
        WakeAlarmDeliveryTracker.begin(triggerPayload)
        WakeAlarmScheduler.markDelivered(context, triggerPayload)
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            var handedToPlayback = false
            try {
                AlarmOutcomes.received(context, "wake", triggerPayload.eventId, triggerPayload.triggerAtMillis, receivedAt)
                val alarmId = wakeAlarmIdFromEventId(triggerPayload.eventId)
                val config = alarmId?.let { PrayerWakeRepository(context).getWakeAlarm(it) }
                // Cancellation cannot retract a broadcast already handed off for delivery.
                // A missing config can be a one-off alarm removed by expiry cleanup.
                if (config?.enabled == false) {
                    triggerPayload.recordWakeOutcome(context, AlarmOutcomes.Outcome.SUPPRESSED)
                    Log.d(TAG, "Ignoring disabled wake alarm eventId=${triggerPayload.eventId}")
                    return@launch
                }

                val occurrenceAtMillis = triggerPayload.resolvedOccurrenceAtMillis()
                if (config?.isSuppressedWakeOccurrence(occurrenceAtMillis) == true) {
                    triggerPayload.recordWakeOutcome(context, AlarmOutcomes.Outcome.SUPPRESSED)
                    Log.d(TAG, "Ignoring skipped recurring wake occurrence eventId=${triggerPayload.eventId}")
                    WakeAlarmScheduler.scheduleAll(context)
                    return@launch
                }

                ManualSilenceScheduler.syncExpiredTimer(context)
                val payload = WakeAutoSilenceConflictController.withRuntimeConflictIfNeeded(
                    context = context,
                    payload = triggerPayload,
                )
                val latestConfig = alarmId?.let { PrayerWakeRepository(context).getWakeAlarm(it) }
                if (latestConfig?.enabled == false) {
                    triggerPayload.recordWakeOutcome(context, AlarmOutcomes.Outcome.SUPPRESSED)
                    return@launch
                }
                if (latestConfig?.isSuppressedWakeOccurrence(occurrenceAtMillis) == true) {
                    triggerPayload.recordWakeOutcome(context, AlarmOutcomes.Outcome.SUPPRESSED)
                    WakeAlarmScheduler.scheduleAll(context)
                    return@launch
                }
                Log.d("WakeFlow", "WakeAlarmReceiver.onReceive eventId=${payload.eventId}")

                // If this alarm had silence activated, restore audio state before playing the wake-up alarm
                if (alarmId != null && WakeAlarmScheduler.isSilencedAlarm(context, alarmId)) {
                    Log.d("WakeFlow", "Silenced alarm fired — restoring audio state")
                    WakeAlarmScheduler.releaseSilenceForRingingAlarm(context, alarmId)
				}

                val liftedAutoSilence = WakeAutoSilenceConflictController.liftAutoSilenceIfNeeded(context, payload)
                if (SilenceStatus.isAppControlledSilenceActive(context) && !liftedAutoSilence) {
                    payload.recordWakeOutcome(context, AlarmOutcomes.Outcome.SUPPRESSED)
                    Log.d("WakeFlow", "Wake alarm suppressed during app-controlled silence eventId=${payload.eventId}")
                } else {
                    ContextCompat.startForegroundService(
                        context,
                        WakePlaybackService.playbackIntent(context, payload),
                    )
                    handedToPlayback = true
                }

                if (!handedToPlayback) WakeAlarmDeliveryTracker.finish(triggerPayload)
                WakeAlarmScheduler.scheduleAll(context)
            } catch (error: Exception) {
                if (!handedToPlayback) triggerPayload.recordWakeOutcome(context, AlarmOutcomes.Outcome.FAILED)
                Log.w(TAG, "Failed to handle wake alarm trigger", error)
            } finally {
                if (!handedToPlayback) WakeAlarmDeliveryTracker.finish(triggerPayload)
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "WakeAlarmReceiver"
    }
}

internal fun WakeTriggerPayload.recordWakeOutcome(context: Context, outcome: AlarmOutcomes.Outcome) {
    AlarmOutcomes.finished(context, "wake", eventId, triggerAtMillis, outcome)
}
