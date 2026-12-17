package com.tunisianprayertimes.wake

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.tunisianprayertimes.MainActivityPendingIntents
import com.tunisianprayertimes.R
import com.tunisianprayertimes.Prayer
import com.tunisianprayertimes.RingtonePreset
import com.tunisianprayertimes.SilenceModeController
import com.tunisianprayertimes.setNotificationAppearance
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.min

/**
 * Foreground service that implements the "Awake Check" safety net.
 *
 * Flow:
 * 1. Shows a quiet notification asking "Are you still awake?"
 * 2. Waits 60 seconds for the user to tap "Yes, I'm awake"
 * 3. If no response: vibrates until the user confirms
 * 4. User can dismiss at any point by tapping "Yes, I'm awake"
 */
class AwakeCheckService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val audioController by lazy { AlarmAudioController(this, serviceScope) }
    private var escalationJob: Job? = null
    private var motivationJob: Job? = null
    private var notificationPrompt = R.string.awake_check_prompt
    private var runningScheduledTriggerAtMillis: Long? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CANCEL_OCCURRENCE) {
            val targetEventId = intent.getStringExtra(EXTRA_EVENT_ID)
            val targetOccurrenceAtMillis = intent.getLongExtra(EXTRA_WAKE_OCCURRENCE_AT_MILLIS, 0L)
            if (runningEventId == null ||
                (runningEventId == targetEventId &&
                    (runningOccurrenceAtMillis == targetOccurrenceAtMillis || runningOccurrenceAtMillis == 0L))
            ) {
                stopSelf(startId)
            }
            return START_NOT_STICKY
        }
        if (intent == null) return START_NOT_STICKY
        val eventId = intent.getStringExtra(EXTRA_EVENT_ID)
        if (eventId == null) {
            if (runningEventId == null) stopRejectedStart(startId)
            return START_NOT_STICKY
        }
        val occurrenceAtMillis = intent.getLongExtra(EXTRA_WAKE_OCCURRENCE_AT_MILLIS, 0L)
        val scheduledTriggerAtMillis = intent.getLongExtra(EXTRA_AWAKE_CHECK_TRIGGER_AT_MILLIS, 0L)
            .takeIf { millis -> millis > 0L }
        if (AwakeCheckScheduler.wasCancelled(this, eventId, scheduledTriggerAtMillis)) {
            if (runningEventId == null) stopRejectedStart(startId)
            return START_NOT_STICKY
        }
        val alarmId = wakeAlarmIdFromEventId(eventId)
        if (alarmId != null && occurrenceAtMillis > 0L &&
            WakeOccurrenceSkipRegistry.contains(alarmId, occurrenceAtMillis)
        ) {
            AwakeCheckScheduler.cancelIfMatching(
                this, eventId, occurrenceAtMillis, scheduledTriggerAtMillis,
            )
            if (runningEventId == null) stopRejectedStart(startId)
            return START_NOT_STICKY
        }
        val ringtonePreset = intent.getStringExtra(EXTRA_RINGTONE)
            ?.let { raw -> runCatching { RingtonePreset.valueOf(raw) }.getOrNull() }
        val customRingtoneUri = intent.getStringExtra(EXTRA_CUSTOM_RINGTONE_URI)
        val autoSilenceOverrideAllowed = intent.getBooleanExtra(
            EXTRA_AUTO_SILENCE_OVERRIDE_ALLOWED,
            false,
        )
        val autoSilenceConflictPrayer = intent.getStringExtra(EXTRA_AUTO_SILENCE_CONFLICT_PRAYER)
            ?.let { rawPrayer -> runCatching { Prayer.valueOf(rawPrayer) }.getOrNull() }
        if (scheduledTriggerAtMillis != null &&
            AwakeCheckScheduler.triggerAtMillis(this, eventId)?.let { stored ->
                stored != scheduledTriggerAtMillis
            } == true
        ) {
            if (runningEventId == null) stopRejectedStart(startId)
            return START_NOT_STICKY
        }

        if (cancelIfSilenceActive(
                eventId = eventId,
                occurrenceAtMillis = occurrenceAtMillis,
                autoSilenceOverrideAllowed = autoSilenceOverrideAllowed,
                autoSilenceConflictPrayer = autoSilenceConflictPrayer,
                scheduledTriggerAtMillis = scheduledTriggerAtMillis,
                startId = startId,
            )
        ) {
            return START_NOT_STICKY
        }

        runningEventId?.takeIf { previous -> previous != eventId }
            ?.let { previous -> AwakeCheckScheduler.cancel(this, previous) }
        runningEventId = eventId
        runningOccurrenceAtMillis = occurrenceAtMillis
        runningScheduledTriggerAtMillis = scheduledTriggerAtMillis
        runningTriggerAtMillis = scheduledTriggerAtMillis ?: 0L
        runningStartedAtMillis = System.currentTimeMillis()
        motivationJob?.cancel()
        _motivation.value = null
        notificationPrompt = R.string.awake_check_prompt
        _isRunning.value = true

        createChannel()
        startForeground(NOTIFICATION_ID, buildNotification(eventId))
        val motivationTriggerAtMillis = scheduledTriggerAtMillis
            ?: occurrenceAtMillis.takeIf { it > 0L } ?: runningStartedAtMillis
        motivationJob = serviceScope.launch {
            val message = resolveAwakeCheckMotivation(
                applicationContext, eventId, motivationTriggerAtMillis, occurrenceAtMillis,
            )
            getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification(eventId, message))
            _motivation.value = message
        }
        startEscalation(
            eventId = eventId,
            occurrenceAtMillis = occurrenceAtMillis,
            ringtonePreset = ringtonePreset,
            customRingtoneUri = customRingtoneUri,
            autoSilenceOverrideAllowed = autoSilenceOverrideAllowed,
            autoSilenceConflictPrayer = autoSilenceConflictPrayer,
            scheduledTriggerAtMillis = scheduledTriggerAtMillis,
        )
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        val finishedAlarmId = runningEventId?.let(::wakeAlarmIdFromEventId)
        runningEventId?.let { eventId ->
            AwakeCheckScheduler.cancelIfMatching(
                this, eventId, runningOccurrenceAtMillis, runningScheduledTriggerAtMillis,
            )
        }
        runningEventId = null
        runningOccurrenceAtMillis = 0L
        runningScheduledTriggerAtMillis = null
        runningTriggerAtMillis = 0L
        runningStartedAtMillis = 0L
        _isRunning.value = false
        _motivation.value = null
        // Clear the running state before the background cleanup reads it.
        finishedAlarmId?.let { alarmId ->
            WakeAlarmScheduler.removeExpiredOneOffAfterAwakeCheckAsync(applicationContext, alarmId)
        }
        escalationJob?.cancel()
        stopPlayback()
        SilenceModeController.resumeAutoSilenceAfterAwakeCheck(this)
        serviceScope.cancel()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    private fun startEscalation(
        eventId: String,
        occurrenceAtMillis: Long,
        ringtonePreset: RingtonePreset?,
        customRingtoneUri: String?,
        autoSilenceOverrideAllowed: Boolean,
        autoSilenceConflictPrayer: Prayer?,
        scheduledTriggerAtMillis: Long?,
    ) {
        escalationJob?.cancel()
        escalationJob = serviceScope.launch {
            delay(QUIET_WAIT_MILLIS)
            if (cancelIfSilenceActive(
                    eventId = eventId,
                    occurrenceAtMillis = occurrenceAtMillis,
                    autoSilenceOverrideAllowed = autoSilenceOverrideAllowed,
                    autoSilenceConflictPrayer = autoSilenceConflictPrayer,
                    scheduledTriggerAtMillis = scheduledTriggerAtMillis,
                )
            ) return@launch

            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationPrompt = R.string.awake_check_no_response
            notificationManager.notify(NOTIFICATION_ID, buildNotification(eventId))
            audioController.startVibrationOnly(strong = true)

            var remainingVibrationMillis = AlarmAudioController.STRONG_VIBRATION_MILLIS
            while (isActive && remainingVibrationMillis > 0L) {
                val stepMillis = min(SILENCE_RECHECK_INTERVAL_MILLIS, remainingVibrationMillis)
                delay(stepMillis)
                remainingVibrationMillis -= stepMillis
                if (cancelIfSilenceActive(
                        eventId = eventId,
                        occurrenceAtMillis = occurrenceAtMillis,
                        autoSilenceOverrideAllowed = autoSilenceOverrideAllowed,
                        autoSilenceConflictPrayer = autoSilenceConflictPrayer,
                        scheduledTriggerAtMillis = scheduledTriggerAtMillis,
                    )
                ) return@launch
            }

            notificationPrompt = R.string.awake_check_ringing
            notificationManager.notify(NOTIFICATION_ID, buildNotification(eventId))
            if (!audioController.startRingtoneRamp(
                    ringtonePreset = ringtonePreset,
                    customRingtoneUri = customRingtoneUri,
                    rampDurationMillis = AlarmAudioController.LONG_RAMP_MILLIS,
                    maximizeAlarmVolume = true,
                )
            ) {
                audioController.startVibrationOnly(strong = true)
            }

            while (isActive) {
                delay(SILENCE_RECHECK_INTERVAL_MILLIS)
                if (cancelIfSilenceActive(
                        eventId = eventId,
                        occurrenceAtMillis = occurrenceAtMillis,
                        autoSilenceOverrideAllowed = autoSilenceOverrideAllowed,
                        autoSilenceConflictPrayer = autoSilenceConflictPrayer,
                        scheduledTriggerAtMillis = scheduledTriggerAtMillis,
                    )
                ) return@launch
            }
        }
    }

    private fun buildNotification(eventId: String, motivation: WakeMotivation? = _motivation.value): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setNotificationAppearance(this, android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(getString(R.string.awake_check_title))
            .setContentText(getString(notificationPrompt))
            .apply {
                motivation?.let { message ->
                    setStyle(NotificationCompat.BigTextStyle().bigText(
                        listOfNotNull(getString(notificationPrompt), message.text, message.note, message.source)
                            .joinToString("\n\n"),
                    ))
                }
            }
            .setPriority(
                if (notificationPrompt == R.string.awake_check_prompt) NotificationCompat.PRIORITY_HIGH
                else NotificationCompat.PRIORITY_MAX,
            )
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setSilent(true)
            .addAction(
                android.R.drawable.ic_menu_send,
                getString(R.string.awake_check_confirm),
                dismissPendingIntent(eventId),
            )
            .setContentIntent(appPendingIntent())
            .build()

    private fun stopPlayback() {
        audioController.stop()
    }

    private fun cancelIfSilenceActive(
        eventId: String,
        occurrenceAtMillis: Long,
        autoSilenceOverrideAllowed: Boolean,
        autoSilenceConflictPrayer: Prayer?,
        scheduledTriggerAtMillis: Long?,
        startId: Int? = null,
    ): Boolean {
        val shouldCancel = if (startId == null) {
            !AwakeCheckSilencePolicy.prepareForEscalation(
                context = this,
                autoSilenceOverrideAllowed = autoSilenceOverrideAllowed,
                autoSilenceConflictPrayer = autoSilenceConflictPrayer,
            )
        } else {
            AwakeCheckSilencePolicy.shouldCancelBeforeStart(
                context = this,
                autoSilenceOverrideAllowed = autoSilenceOverrideAllowed,
                scheduledTriggerAtMillis = scheduledTriggerAtMillis,
            )
        }
        if (!shouldCancel) return false

        Log.d(TAG, "Awake check suppressed during app-controlled silence eventId=$eventId")
        AwakeCheckScheduler.cancelIfMatching(
            this, eventId, occurrenceAtMillis, scheduledTriggerAtMillis,
        )
        motivationJob?.cancel()
        stopPlayback()
        if (startId == null) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        } else {
            stopRejectedStart(startId)
        }
        return true
    }

    private fun stopRejectedStart(startId: Int) {
        if (runningEventId == null) {
            createChannel()
            acknowledgeRejectedAlarmStart(NOTIFICATION_ID, CHANNEL_ID)
        }
        stopSelf(startId)
    }

    private fun createChannel() {
        AlarmAudioController.createSilentAlarmChannel(
            context = this,
            channelId = CHANNEL_ID,
            name = getString(R.string.awake_check_channel_name),
            description = getString(R.string.awake_check_channel_description),
        )
    }

    private fun dismissPendingIntent(eventId: String): PendingIntent {
        val intent = Intent(this, AwakeCheckReceiver::class.java)
            .setAction(ACTION_AWAKE_CHECK_CONFIRMED)
            .setData(wakeEventUri("awake-check-confirm:$eventId:${runningScheduledTriggerAtMillis ?: 0L}"))
            .putExtra(EXTRA_EVENT_ID, eventId)
            .putExtra(EXTRA_AWAKE_CHECK_TRIGGER_AT_MILLIS, runningScheduledTriggerAtMillis ?: 0L)

        return PendingIntent.getBroadcast(
            this,
            "awake_check_dismiss".hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun appPendingIntent(): PendingIntent = MainActivityPendingIntents.awakeCheck(this)

    companion object {
        internal const val CHANNEL_ID = "tunisianprayertimes.awake.check.silent"
        private const val NOTIFICATION_ID = 0x7A0E
        private const val TAG = "AwakeCheckService"

        const val ACTION_AWAKE_CHECK_CONFIRMED =
            "com.tunisianprayertimes.action.AWAKE_CHECK_CONFIRMED"
        private const val ACTION_CANCEL_OCCURRENCE =
            "com.tunisianprayertimes.action.CANCEL_AWAKE_CHECK_OCCURRENCE"

        private const val QUIET_WAIT_MILLIS = 60_000L
        private const val SILENCE_RECHECK_INTERVAL_MILLIS = 5_000L

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning
        private val _motivation = MutableStateFlow<WakeMotivation?>(null)
        internal val motivation: StateFlow<WakeMotivation?> = _motivation
        @Volatile private var runningEventId: String? = null
        @Volatile private var runningOccurrenceAtMillis: Long = 0L
        @Volatile private var runningTriggerAtMillis: Long = 0L
        @Volatile private var runningStartedAtMillis: Long = 0L

        fun activeOccurrenceForEvent(eventId: String): Long? =
            runningOccurrenceAtMillis.takeIf { runningEventId == eventId && it > 0L }

        /** When the running check was due, as it was scheduled, else when it started. */
        fun activeTriggerForEvent(eventId: String): Long? =
            (runningTriggerAtMillis.takeIf { it > 0L } ?: runningStartedAtMillis.takeIf { it > 0L })
                ?.takeIf { runningEventId == eventId }

        fun cancelForOccurrence(context: Context, eventId: String, occurrenceAtMillis: Long) {
            if (runningEventId != eventId) return
            context.startService(
                Intent(context, AwakeCheckService::class.java)
                    .setAction(ACTION_CANCEL_OCCURRENCE)
                    .putExtra(EXTRA_EVENT_ID, eventId)
                    .putExtra(EXTRA_WAKE_OCCURRENCE_AT_MILLIS, occurrenceAtMillis),
            )
        }

        fun confirmRunningFromNotification(context: Context, eventId: String, triggerAtMillis: Long) {
            if (runningEventId == eventId &&
                (triggerAtMillis == 0L || runningTriggerAtMillis == triggerAtMillis)
            ) {
                context.stopService(Intent(context, AwakeCheckService::class.java))
            }
        }

        /** Confirm awake from the app UI — stops the service. */
        fun confirmAwake(context: Context) {
            context.stopService(Intent(context, AwakeCheckService::class.java))
        }

        fun intent(
            context: Context,
            eventId: String,
            ringtonePreset: RingtonePreset?,
            customRingtoneUri: String?,
            autoSilenceOverrideAllowed: Boolean = false,
            autoSilenceConflictPrayer: Prayer? = null,
            scheduledTriggerAtMillis: Long? = null,
            occurrenceAtMillis: Long = 0L,
        ): Intent = Intent(context, AwakeCheckService::class.java).apply {
            putExtra(EXTRA_EVENT_ID, eventId)
            ringtonePreset?.let { putExtra(EXTRA_RINGTONE, it.name) }
            customRingtoneUri?.let { putExtra(EXTRA_CUSTOM_RINGTONE_URI, it) }
            putExtra(EXTRA_AUTO_SILENCE_OVERRIDE_ALLOWED, autoSilenceOverrideAllowed)
            scheduledTriggerAtMillis?.let { putExtra(EXTRA_AWAKE_CHECK_TRIGGER_AT_MILLIS, it) }
            putExtra(EXTRA_WAKE_OCCURRENCE_AT_MILLIS, occurrenceAtMillis)
            autoSilenceConflictPrayer?.let { putExtra(EXTRA_AUTO_SILENCE_CONFLICT_PRAYER, it.name) }
        }
    }
}
