package com.tunisianprayertimes

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.util.Log
import com.tunisianprayertimes.adhkar.DhikrReminderReceiver
import com.tunisianprayertimes.adhkar.DhikrReminderScheduler
import com.tunisianprayertimes.mosque.MosqueSilenceMonitor
import com.tunisianprayertimes.wake.WakeAlarmScheduler
import com.tunisianprayertimes.wake.WakeAlarmVerifyWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object ScheduleRefreshCoordinator {
    /**
     * Where the screens run their silence and alarm work: off the main thread (each pass is about a hundred
     * AlarmManager calls, and restoring the ringer waits 150 ms), and one task at a time, in the order asked, so a
     * re-plan never interleaves with a tap on «إعادة الصوت».
     */
    val scheduling = Dispatchers.IO.limitedParallelism(1)
    /** Runs the hifz refresh off the caller's thread: it reads the notebook and the prayer times. */
    private val hifzScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    const val RESULT_SUCCESS = "success"
    const val RESULT_DISABLED = "disabled"
    const val RESULT_PERMISSION_MISSING = "permission_missing"
    const val RESULT_MANUAL_ACTIVE = "manual_active"

    fun syncSilence(
        context: Context,
        skipWhileManualSilence: Boolean = false,
    ): String {
        val appContext = context.applicationContext
        // The hifz reminders after prayers come when the silences end: they move with them.
        hifzScope.launch {
            runCatching { com.tunisianprayertimes.quran.hifz.HifzReminder.refresh(appContext) }
                .onFailure { Log.w("ScheduleRefresh", "Could not restore hifz reminders", it) }
            // The fasting reminder comes after the Maghrib silence, at the place's times: it moves with them.
            runCatching { com.tunisianprayertimes.fasting.FastingReminder.refresh(appContext) }
                .onFailure { Log.w("ScheduleRefresh", "Could not restore the fasting reminder", it) }
            com.tunisianprayertimes.worship.WorshipReminder.refreshAll(appContext)
            // «انصحني» keeps out of prayer times: it moves with them too.
            runCatching { com.tunisianprayertimes.remembrance.DeathReminder.refresh(appContext) }
                .onFailure { Log.w("ScheduleRefresh", "Could not restore the remembrance reminder", it) }
            // The adhans come at the prayer times, whether or not the silence is on.
            runCatching { com.tunisianprayertimes.adhan.AdhanScheduler.refresh(appContext) }
                .onFailure { Log.w("ScheduleRefresh", "Could not restore the adhans", it) }
        }

        SilenceVerifyWorker.reconcileSchedule(appContext)
        if (!PrefsManager.isEnabled(appContext)) {
            SilenceScheduler.cancelAll(appContext)
            SilenceGuardService.stop(appContext)
            return RESULT_DISABLED
        }

        if (!hasSilencePermissions(appContext)) {
            SilenceScheduler.cancelAll(appContext)
            SilenceGuardService.stop(appContext)
            return RESULT_PERMISSION_MISSING
        }

        if (skipWhileManualSilence && PrefsManager.isManualSilenceActive(appContext)) {
            SilenceGuardService.stopIfNotNeeded(appContext)
            return RESULT_MANUAL_ACTIVE
        }

        SilenceScheduler.scheduleAll(appContext)
        SilenceGuardService.stopIfNotNeeded(appContext)

        return RESULT_SUCCESS
    }

    internal suspend fun syncSilenceAfterEdit(context: Context, edit: SilenceWindowEdit, isVisible: () -> Boolean) {
        if (syncSilence(context) != RESULT_SUCCESS) return
        val window = edit.activeWindow(context, SilenceScheduler.now()) ?: return
        withContext(Dispatchers.Main.immediate) {
            MosqueSilenceMonitor.checkEditedWindow(context, window, canStart = isVisible())
        }
    }

    suspend fun syncWake(context: Context) {
        val appContext = context.applicationContext
        val hasFutureAlarms = WakeAlarmScheduler.hasEnabledWakeAlarms(appContext)
        // A timer can be due while Android is handing off its ring. Inspect its persisted
        // registration before clearing silence, even if its one-off time has just passed.
        if (hasFutureAlarms || WakeAlarmScheduler.silencedAlarmIds(appContext).isNotEmpty()) {
            WakeAlarmScheduler.scheduleAll(appContext)
        } else {
            WakeAlarmScheduler.cancelAll(appContext)
        }
        WakeAlarmVerifyWorker.cancel(appContext)
    }

    suspend fun syncAll(
        context: Context,
        skipSilenceWhileManualSilence: Boolean = false,
    ) = withContext(NonCancellable + scheduling) {
        try {
            DhikrReminderScheduler.refresh(context.applicationContext, rearm = true)
        } catch (error: Exception) {
            Log.w("ScheduleRefresh", "Could not restore Adhkar reminders", error)
            runCatching { DhikrReminderReceiver.enqueueFailureRepair(context.applicationContext) }
        }
        syncSilence(context = context, skipWhileManualSilence = skipSilenceWhileManualSilence)
        syncWake(context)
    }

    internal fun hasSilencePermissions(context: Context): Boolean {
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        return notificationManager.isNotificationPolicyAccessGranted && hasExactAlarmPermission(context)
    }

    private fun hasExactAlarmPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            return alarmManager.canScheduleExactAlarms()
        }
        return true
    }
}
