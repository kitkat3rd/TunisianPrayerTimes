package com.tunisianprayertimes

import android.app.Application
import android.content.Context
import android.util.Log
import com.tunisianprayertimes.adhkar.DhikrReminderScheduler
import com.tunisianprayertimes.adhkar.DhikrRepository
import com.tunisianprayertimes.mosque.MosqueSilenceMonitor
import com.tunisianprayertimes.mosque.MosqueSilenceSettings
import com.tunisianprayertimes.mosque.SilenceCoordinator
import com.tunisianprayertimes.platform.SharedAndroid
import com.tunisianprayertimes.platform.SilenceController
import com.tunisianprayertimes.platform.TimerScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

class TunisianPrayerTimesApplication : Application() {
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    // SharedPreferences keeps listeners weakly; retain the subscription for the process lifetime.
    private var dhikrLocationSubscription: (() -> Unit)? = null
    private var launcherShortcutsSubscription: (() -> Unit)? = null

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        // WorkManager's startup provider can run before Application.onCreate.
        PrefsManager.initializeFirstRun(this)
    }

    override fun onCreate() {
        val started = android.os.SystemClock.elapsedRealtime()
        super.onCreate()
        runCatching { DhikrRepository(this).initializeDefaults() }
            .onFailure { Log.w("Adhkar", "Could not initialize default reminders", it) }
        // Clear the retired tracker's exact wake timestamps, including those from abandoned alarms.
        deleteSharedPreferences("privacy_safe_analytics")
        removeRetiredLogs()
        // Preferences, official Ramadan/Eid dates and the prayer-time and location loaders,
        // started the same way as in the TV app.
        SharedAndroid.init(this)
        PrefsManager.migrateRamadanIshaSettings(this)
        // A background grant may have changed outside the app. WorkManager retains the cadence across restarts.
        if (DelegationLocator.canUpdateTravelInBackground(this)) SilenceVerifyWorker.reconcileSchedule(this)
        // Revalidate surviving rules. A scoped service start obtains any new location evidence.
        SilenceCoordinator.recover(this)
        com.tunisianprayertimes.mosque.MosqueMetrics.resume(this)
        AndroidAutoConnection.observe(this)
        val locationSwitch = object : android.content.BroadcastReceiver() {
            override fun onReceive(context: android.content.Context, intent: android.content.Intent) {
                if (MosqueSilenceSettings.combined(context)) {
                    // Reevaluate fallback immediately; a scoped prayer alarm can restart the provider.
                    MosqueSilenceMonitor.reconcile(context)
                }
            }
        }
        val locationFilter = android.content.IntentFilter(android.location.LocationManager.MODE_CHANGED_ACTION)
        if (android.os.Build.VERSION.SDK_INT >= 33) registerReceiver(locationSwitch, locationFilter, RECEIVER_NOT_EXPORTED)
        else registerReceiver(locationSwitch, locationFilter)
        launcherShortcutsSubscription = LauncherShortcuts.observe(this)
        SilenceController.init(this)
        TimerScheduler.init(this)
        // The reminders of «المراجعة» keep clear of the prayers, and a prayer ends a fresh point's wait.
        com.tunisianprayertimes.quran.hifz.HifzReminder.installPrayerSpans(this)
        refreshDhikrReminders()
        restoreManualSilenceTimer()
        dhikrLocationSubscription = PrefsManager.observeLocationSelection(this) { refreshDhikrReminders() }
        observeOfficialDateChanges()
        OfficialDateRefreshWorker.ensurePeriodic(this)
        // The Quran tab's opening trace (adb shell setprop log.tag.QuranOpen DEBUG): this start's share of a cold one.
        com.tunisianprayertimes.ui.QuranOpenTrace.mark(
            "application: onCreate in ${android.os.SystemClock.elapsedRealtime() - started} ms, " +
                "${started - android.os.Process.getStartElapsedRealtime()} ms after the process started",
        )
    }

    /** The local silencing log, the development walk recorder and the separate walk choice are retired. */
    private fun removeRetiredLogs() {
        applicationScope.launch(Dispatchers.IO) {
            runCatching {
                java.io.File(noBackupFilesDir, "silence-diagnostics").deleteRecursively()
                java.io.File(noBackupFilesDir, "silence-walk-reports").deleteRecursively()
                for (suffix in listOf("", "-journal", "-wal", "-shm"))
                    java.io.File(noBackupFilesDir, "silence-walks.db$suffix").delete()
                java.io.File(noBackupFilesDir, "mosque-walk-sharing-since").delete()
                deleteSharedPreferences("debug_silence_walk")
            }
        }
    }

    private fun restoreManualSilenceTimer() {
        applicationScope.launch(Dispatchers.IO) {
            // A force-stop clears the end alarm of a timed manual silence, as a reboot does.
            runCatching { ManualSilenceScheduler.restoreTimer(this@TunisianPrayerTimesApplication) }
                .onFailure { Log.w("ManualSilence", "Could not restore the manual silence timer", it) }
        }
    }

    private fun refreshDhikrReminders() {
        applicationScope.launch(Dispatchers.IO) {
            try {
                // Rearm on process start: alarms can be dropped by force-stop or OEM
                // cleanup while the prefs still claim they are scheduled.
                DhikrReminderScheduler.refresh(this@TunisianPrayerTimesApplication, rearm = true)
            } catch (error: Exception) {
                Log.w("Adhkar", "Could not refresh dhikr reminders", error)
            }
            // The hifz reminders after prayers too: they follow the city's prayer times.
            runCatching { com.tunisianprayertimes.quran.hifz.HifzReminder.refresh(this@TunisianPrayerTimesApplication) }
                .onFailure { Log.w("Hifz", "Could not refresh hifz reminders", it) }
            runCatching { com.tunisianprayertimes.fasting.FastingReminder.refresh(this@TunisianPrayerTimesApplication) }
                .onFailure { Log.w("Fasting", "Could not refresh the fasting reminder", it) }
            com.tunisianprayertimes.worship.WorshipReminder.refreshAll(this@TunisianPrayerTimesApplication)
            runCatching { com.tunisianprayertimes.remembrance.DeathReminder.refresh(this@TunisianPrayerTimesApplication) }
                .onFailure { Log.w("Remembrance", "Could not refresh the remembrance reminder", it) }
        }
    }

    private fun observeOfficialDateChanges() {
        applicationScope.launch(Dispatchers.IO) {
            OfficialIslamicDates.updates.collect {
                try {
                    OfficialDateRefreshWorker.reconcileAlarms(this@TunisianPrayerTimesApplication)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    Log.w("OfficialIslamicDates", "Could not refresh schedules after a date change", error)
                    OfficialDateRefreshWorker.request(this@TunisianPrayerTimesApplication)
                }
            }
        }
    }
}
