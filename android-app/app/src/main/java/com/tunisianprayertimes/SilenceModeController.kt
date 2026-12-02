package com.tunisianprayertimes

import com.tunisianprayertimes.mosque.MosqueSilenceSettings
import com.tunisianprayertimes.mosque.SilenceCoordinator
import com.tunisianprayertimes.mosque.MosqueSilenceMonitor
import com.tunisianprayertimes.mosque.SilenceOwner
import com.tunisianprayertimes.mosque.AutomaticSilencePause
import com.tunisianprayertimes.mosque.observeSilenceSound

import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.tunisianprayertimes.adhkar.DhikrReminderScheduler
import com.tunisianprayertimes.nap.NapPrefs
import com.tunisianprayertimes.nap.NapSilenceController
import com.tunisianprayertimes.wake.WakeAlarmScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

object SilenceModeController {
    private val refreshScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    internal var isAutoSilencePausedForAwakeCheck = false
        private set

    /** Adhkar nudges are deferred while DND is active; deliver them once it is lifted. */
    private fun refreshDhikrReminders(context: Context) {
        val app = context.applicationContext
        refreshScope.launch { runCatching { DhikrReminderScheduler.refresh(app, rearm = true) } }
    }



    /**
     * Restores the interruption filter and ringer mode.
     *
     * On some devices (Pixel 6, etc.) [NotificationManager.setInterruptionFilter]
     * is processed asynchronously — a ringer-mode change made while the old DND
     * state is still in effect can be silently clamped to SILENT.  To handle
     * every device variant we:
     *  1. Set the ringer mode immediately (works when the filter call is sync).
     *  2. Clear / change the interruption filter.
     *  3. Post a second ringer-mode write so it runs after the filter update
     *     has been processed (handles the async case).
     */
    private fun restoreState(
        context: Context,
        owner: SilenceOwner,
        notificationManager: NotificationManager,
        audioManager: AudioManager,
        previousFilter: Int,
        previousRinger: Int
    ) {
        SilenceDiagnostics.record(context, "legacy_audio_restore_requested", "owner" to owner,
            "ringer_mode" to previousRinger, "interruption_filter" to previousFilter)
        SilenceDiagnostics.expectAudioChange()
        try {
            audioManager.ringerMode = previousRinger                   // (1)
            notificationManager.setInterruptionFilter(previousFilter)  // (2)
            try {
                Thread.sleep(150)                                      // Wait synchronously for OS to process filter
            } catch (e: InterruptedException) { }
            audioManager.ringerMode = previousRinger                   // (3)
        } catch (error: RuntimeException) {
            SilenceDiagnostics.record(context, "legacy_audio_restore_failed", "owner" to owner, "error" to error.javaClass.simpleName)
            throw error
        }
        SilenceDiagnostics.audioState(context, "legacy_audio_restore")
        observeSilenceSound(context) { restored(context, owner) }
    }

    // Each change reads the saved state, then writes the ringer, the filter and the state: one at a time, as the
    // receivers (main thread) and the screens' re-plans (a worker) may both change it.
    @Synchronized
    fun enableAutoSilence(context: Context, prayer: Prayer? = null): Boolean {
        if (!PrefsManager.isEnabled(context)) return false
        if (MosqueSilenceSettings.mode(context) == null) {
            if (MosqueSilenceSettings.usesOwnedRules(context)) SilenceCoordinator.releaseAuto(context)
            return false
        }
        if (isAutoSilencePausedForAwakeCheck) {
            SilenceDiagnostics.record(context, "automatic_silence_paused", "reason" to AutomaticSilencePause.AWAKE_CHECK, "prayer" to prayer)
            return true
        }
        if (MosqueSilenceSettings.combined(context)) {
            MosqueSilenceMonitor.reconcile(context)
            return SilenceCoordinator.autoActive(context)
        }
        if (MosqueSilenceSettings.usesOwnedRules(context)) return SilenceCoordinator.enableTime(context)
        if (AndroidAutoConnection.isProjected(context)) {
            pauseLegacyAutoSilenceForAndroidAuto(context)
            return false
        }
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!notificationManager.isNotificationPolicyAccessGranted) {
            SilenceDiagnostics.record(context, "legacy_silence_rejected", "owner" to SilenceOwner.PRAYER, "reason" to "missing_dnd_access")
            return false
        }

        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val isNewSilenceSession = !PrefsManager.isAutoSilenceActive(context) && !PrefsManager.isManualSilenceActive(context)
        if (isNewSilenceSession) {
            PrefsManager.clearCallReceivedDuringSilence(context)
        }
        if (PrefsManager.isManualSilenceActive(context)) {
            SilenceDiagnostics.record(context, "legacy_auto_silence_deferred_to_manual", "prayer" to prayer)
            notificationManager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_NONE)
            audioManager.ringerMode = AudioManager.RINGER_MODE_SILENT
            SilenceGuardService.stopIfNotNeeded(context)
            return true
        }
        if (!PrefsManager.isAutoSilenceActive(context)) {
            // A silence-until-alarm has already silenced the phone: keep the state it saved before it.
            val napSilenceActive = WakeAlarmScheduler.isSilenceUntilAlarmActive(context)
            PrefsManager.markAutoSilenceActive(
                context = context,
                previousRingerMode = if (napSilenceActive) {
                    NapPrefs.getPreviousRingerMode(context)
                } else {
                    audioManager.ringerMode
                },
                previousInterruptionFilter = if (napSilenceActive) {
                    NapPrefs.getPreviousInterruptionFilter(context)
                } else {
                    notificationManager.currentInterruptionFilter
                }
            )
        }

        if (isNewSilenceSession) {
            SilenceDiagnostics.record(context, "legacy_silence_requested", "owner" to SilenceOwner.PRAYER, "prayer" to prayer)
            SilenceDiagnostics.expectAudioChange()
        }
        try {
            notificationManager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_NONE)
            audioManager.ringerMode = AudioManager.RINGER_MODE_SILENT
        } catch (error: RuntimeException) {
            SilenceDiagnostics.record(context, "legacy_silence_failed", "owner" to SilenceOwner.PRAYER, "error" to error.javaClass.simpleName)
            throw error
        }
        if (isNewSilenceSession) {
            SilenceDiagnostics.audioState(context, "legacy_auto_silence")
            observeSilenceSound(context) { requested(context, SilenceOwner.PRAYER, prayer) }
            AnalyticsTracker.phoneSilenced(context, source = "auto_prayer", prayer = prayer)
        }
        SilenceGuardService.start(context)
        return true
    }

    @Synchronized
    fun disableAutoSilence(context: Context): Boolean {
        if (MosqueSilenceSettings.usesOwnedRules(context)) {
            val released = SilenceCoordinator.releaseAuto(context)
            refreshDhikrReminders(context)
            return released
        }
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!notificationManager.isNotificationPolicyAccessGranted) return false
        if (PrefsManager.isManualSilenceActive(context)) return false
        if (!PrefsManager.isAutoSilenceActive(context)) return false

        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (WakeAlarmScheduler.isSilenceUntilAlarmActive(context)) {
            SilenceDiagnostics.record(context, "legacy_silence_transferred_to_wake", "previous_owner" to SilenceOwner.PRAYER)
            // A pending silence-until-alarm keeps the phone silenced and restores the state from
            // before the window when its alarm rings.
            NapSilenceController.takeOverSilence(
                context,
                PrefsManager.getAutoSilencePreviousRingerMode(context),
                PrefsManager.getAutoSilencePreviousInterruptionFilter(context)
            )
        } else {
            restoreState(
                context, SilenceOwner.PRAYER,
                notificationManager, audioManager,
                PrefsManager.getAutoSilencePreviousInterruptionFilter(context),
                PrefsManager.getAutoSilencePreviousRingerMode(context)
            )
        }
        PrefsManager.clearAutoSilenceState(context)
        SilenceGuardService.stopIfNotNeeded(context)
        refreshDhikrReminders(context)
        return true
    }

    @Synchronized
    internal fun reconcileAndroidAutoSilence(context: Context) {
        if (!PrefsManager.isAutoSilenceActive(context) || !AndroidAutoConnection.isProjected(context)) return
        if (MosqueSilenceSettings.usesOwnedRules(context)) {
            SilenceCoordinator.releaseAutoRules(context, AutomaticSilencePause.ANDROID_AUTO)
            refreshDhikrReminders(context)
        } else {
            pauseLegacyAutoSilenceForAndroidAuto(context)
        }
    }

    private fun pauseLegacyAutoSilenceForAndroidAuto(context: Context) {
        // A skipped window can end after the head unit disconnects; its end has no DND to restore.
        observeSilenceSound(context) { legacyPause(context, AutomaticSilencePause.ANDROID_AUTO) }
        SilenceDiagnostics.record(context, "automatic_silence_paused", "reason" to AutomaticSilencePause.ANDROID_AUTO)
        PrefsManager.markAutoSilenceSkippedForAndroidAuto(context)
        disableAutoSilence(context)
    }

    /** An awake check borrows the current silence; it does not dismiss the prayer occurrence. */
    @Synchronized
    internal fun pauseAutoSilenceForAwakeCheck(context: Context): Boolean {
        if (isAutoSilencePausedForAwakeCheck) return true
        if (!PrefsManager.isAutoSilenceActive(context) || PrefsManager.isManualSilenceActive(context)) return false
        isAutoSilencePausedForAwakeCheck = true
        val owned = MosqueSilenceSettings.usesOwnedRules(context)
        val lifted = if (owned) {
            SilenceCoordinator.releaseAutoRules(context, AutomaticSilencePause.AWAKE_CHECK)
        } else {
            disableAutoSilence(context)
        }
        if (!lifted) isAutoSilencePausedForAwakeCheck = false
        else if (!owned) observeSilenceSound(context) { legacyPause(context, AutomaticSilencePause.AWAKE_CHECK) }
        return lifted
    }

    @Synchronized
    internal fun resumeAutoSilenceAfterAwakeCheck(context: Context) {
        if (!isAutoSilencePausedForAwakeCheck) return
        isAutoSilencePausedForAwakeCheck = false
        SilenceDiagnostics.record(context, "automatic_silence_resumed", "reason" to "awake_check_ended")
        if (!PrefsManager.isEnabled(context)) return
        if (MosqueSilenceSettings.combined(context)) {
            // Revalidate the live visit, including expiry/departure, rather than replaying old presence.
            MosqueSilenceMonitor.reconcile(context)
            return
        }
        val window = SilenceScheduler.planner(context).containing(SilenceScheduler.now())
            .firstOrNull { !SilenceScheduler.isDismissed(context, it.prayer, it.prayerDay) }
        if (window != null) enableAutoSilence(context, window.prayer)
    }

    @Synchronized
    fun setManualSilent(context: Context): Boolean {
        if (MosqueSilenceSettings.usesOwnedRules(context)) {
            val alreadyManual = PrefsManager.isManualSilenceActive(context)
            if (!SilenceCoordinator.setManual(context, true)) return false
            PrefsManager.clearManualSilenceEndsAt(context)
            if (!alreadyManual) PrefsManager.clearCallReceivedDuringSilence(context)
            return true
        }
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!notificationManager.isNotificationPolicyAccessGranted) return false

        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val alreadyManual = PrefsManager.isManualSilenceActive(context)
        val alreadyAutomatic = PrefsManager.isAutoSilenceActive(context)
        val currentRinger = audioManager.ringerMode
        val currentFilter = notificationManager.currentInterruptionFilter
        // A prayer silence or a silence-until-alarm has already silenced the phone: keep the
        // state it saved before it.
        val previousRingerMode = if (alreadyAutomatic) {
            PrefsManager.getAutoSilencePreviousRingerMode(context)
        } else if (WakeAlarmScheduler.isSilenceUntilAlarmActive(context)) {
            NapPrefs.getPreviousRingerMode(context)
        } else {
            currentRinger
        }
        val previousInterruptionFilter = if (alreadyAutomatic) {
            PrefsManager.getAutoSilencePreviousInterruptionFilter(context)
        } else if (WakeAlarmScheduler.isSilenceUntilAlarmActive(context)) {
            NapPrefs.getPreviousInterruptionFilter(context)
        } else {
            currentFilter
        }
        // DND access can be revoked after the check. Keep the previous owner's timer and
        // saved ringer state until both Android calls have accepted the change.
        var filterApplied = false
        SilenceDiagnostics.record(context, "legacy_silence_requested", "owner" to SilenceOwner.MANUAL)
        SilenceDiagnostics.expectAudioChange()
        try {
            notificationManager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_NONE)
            filterApplied = true
            audioManager.ringerMode = AudioManager.RINGER_MODE_SILENT
        } catch (denied: SecurityException) {
            if (filterApplied && currentFilter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN) {
                try {
                    notificationManager.setInterruptionFilter(currentFilter)
                    if (audioManager.ringerMode != currentRinger) audioManager.ringerMode = currentRinger
                } catch (_: SecurityException) {
                    // Android now owns the sound policy; it may also reject the rollback.
                }
            }
            observeSilenceSound(context) { manualWriteFailed(context) }
            SilenceDiagnostics.record(context, "legacy_silence_failed", "owner" to SilenceOwner.MANUAL, "error" to denied.javaClass.simpleName)
            return false
        }
        SilenceDiagnostics.audioState(context, "legacy_manual_silence")

        PrefsManager.clearAutoSilenceState(context)
        PrefsManager.clearManualSilenceEndsAt(context)
        SilenceGuardService.stopIfNotNeeded(context)
        if (!alreadyManual) {
            observeSilenceSound(context) { requested(context, SilenceOwner.MANUAL) }
            PrefsManager.clearCallReceivedDuringSilence(context)
            PrefsManager.markManualSilenceActive(
                context = context,
                previousRingerMode = previousRingerMode,
                previousInterruptionFilter = previousInterruptionFilter
            )
        }

        if (!alreadyManual && !alreadyAutomatic) {
            AnalyticsTracker.phoneSilenced(context, source = "manual")
        }
        return true
    }

    @Synchronized
    fun setManualNormal(context: Context): Boolean {
        if (MosqueSilenceSettings.usesOwnedRules(context)) {
            if (!SilenceCoordinator.setManual(context, false)) return false
            ManualSilenceScheduler.cancel(context)
            SilenceCoordinator.stopAutomaticForUser(context)
            refreshDhikrReminders(context)
            return true
        }
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!notificationManager.isNotificationPolicyAccessGranted) return false

        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

        if (WakeAlarmScheduler.isSilenceUntilAlarmActive(context)) {
            // A pending silence-until-alarm keeps the phone silenced and restores the state from
            // before the manual silence when its alarm rings.
            if (PrefsManager.isManualSilenceActive(context)) {
                SilenceDiagnostics.record(context, "legacy_silence_transferred_to_wake", "previous_owner" to SilenceOwner.MANUAL)
                NapSilenceController.takeOverSilence(
                    context,
                    PrefsManager.getManualSilencePreviousRingerMode(context),
                    PrefsManager.getManualSilencePreviousInterruptionFilter(context)
                )
            }
        } else if (PrefsManager.isManualSilenceActive(context)) {
            restoreState(
                context, SilenceOwner.MANUAL,
                notificationManager, audioManager,
                PrefsManager.getManualSilencePreviousInterruptionFilter(context),
                PrefsManager.getManualSilencePreviousRingerMode(context)
            )
        } else {
            restoreState(
                context, SilenceOwner.MANUAL,
                notificationManager, audioManager,
                NotificationManager.INTERRUPTION_FILTER_ALL,
                AudioManager.RINGER_MODE_NORMAL
            )
        }

        ManualSilenceScheduler.cancel(context)
        PrefsManager.clearManualSilenceState(context)
        PrefsManager.clearAutoSilenceState(context)
        SilenceGuardService.stopIfNotNeeded(context)
        refreshDhikrReminders(context)
        return true
    }

    /**
     * Unconditionally forces normal mode and clears all silence state.
     * Used as a safety net by the alarm receiver when the auto-silence flag
     * was already cleared but the phone may still be in DND.
     */
    /**
     * Ends a manual silence that is still on, as one step: the timer's alarm (main thread) and the screen's resume pass
     * (the scheduling queue) can both end it at the same moment, and the second must find it ended, not restore a
     * normal ringer over the user's own. True when the silence was on.
     */
    @Synchronized
    fun endManualSilenceIfActive(context: Context): Boolean {
        if (MosqueSilenceSettings.usesOwnedRules(context)) {
            val wasActive = PrefsManager.isManualSilenceActive(context)
            if (!SilenceCoordinator.setManual(context, false)) return false
            ManualSilenceScheduler.cancel(context)
            refreshDhikrReminders(context)
            return wasActive
        }
        if (PrefsManager.isManualSilenceActive(context)) return setManualNormal(context)
        ManualSilenceScheduler.cancel(context)
        return false
    }

    @Synchronized
    fun forceNormalMode(context: Context): Boolean {
        if (MosqueSilenceSettings.usesOwnedRules(context)) {
            // Recovery may withdraw our automatic request; another owner's DND/ringer is untouched.
            return SilenceCoordinator.releaseAuto(context)
        }
        // The receiver read the flags before taking this lock: a silence the screen started since is not forced off.
        if (PrefsManager.isManualSilenceActive(context) || PrefsManager.isAutoSilenceActive(context)) return false
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!notificationManager.isNotificationPolicyAccessGranted) return false

        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        ManualSilenceScheduler.cancel(context)
        restoreState(
            context, SilenceOwner.PRAYER,
            notificationManager, audioManager,
            NotificationManager.INTERRUPTION_FILTER_ALL,
            AudioManager.RINGER_MODE_NORMAL
        )
        PrefsManager.clearAutoSilenceState(context)
        PrefsManager.clearManualSilenceState(context)
        SilenceGuardService.stopIfNotNeeded(context)
        refreshDhikrReminders(context)
        return true
    }

    /**
     * One-shot end-of-silence alert: consume the missed-call flag and vibrate
     * only when the user enabled this behavior.
     */
    fun notifyIfMissedCallDuringSilence(context: Context) {
        val hadCallDuringSilence = PrefsManager.consumeCallReceivedDuringSilence(context)
        if (hadCallDuringSilence && PrefsManager.isCallEndVibrationEnabled(context)) {
            vibrateEndOfSilence(context)
        }
    }

    /**
     * Vibrates the phone briefly to alert the user that the silence period
     * has ended and they may have missed notifications or calls.
     */
    fun vibrateEndOfSilence(context: Context) {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            manager.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        if (!vibrator.hasVibrator()) return

        // Two short pulses: 300ms vibrate, 200ms pause, 300ms vibrate
        val pattern = longArrayOf(0, 300, 200, 300)
        vibrator.vibrateAsAlarm(VibrationEffect.createWaveform(pattern, -1))
    }
}
