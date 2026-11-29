package com.tunisianprayertimes

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.tunisianprayertimes.fasting.FastingReminder
import com.tunisianprayertimes.remembrance.DeathReminder
import com.tunisianprayertimes.time.TunisTime
import java.time.Instant
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Downloads and applies official dates in the same WorkManager run, even with the screen closed. */
class OfficialDateRefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            updateCadence(applicationContext, RamadanOverrideChecker.isInAnnouncementWindow())
            val fetched = RamadanOverrideChecker.refreshIfDue()
            ensureActive()
            // If a previous process stopped between saving the date and arming alarms, finish its work too.
            reconcileAlarms(applicationContext)
            if (fetched) Result.success() else retryOrFinish()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.w(TAG, "Could not finish the official date refresh", error)
            retryOrFinish()
        }
    }

    private fun retryOrFinish(): Result = if (runAttemptCount < 2) Result.retry() else Result.failure()

    companion object {
        private const val TAG = "OfficialDateRefresh"
        internal const val PERIODIC_NAME = "official_dates_periodic"
        internal const val REQUEST_NAME = "official_dates_now"
        private val connected = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        private val alarmRefresh = OfficialDateAlarmRefresh()

        private fun periodicRequest(hours: Long) = PeriodicWorkRequestBuilder<OfficialDateRefreshWorker>(hours, TimeUnit.HOURS)
            .setConstraints(connected)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .build()

        fun ensurePeriodic(context: Context) {
            try {
                WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                    PERIODIC_NAME, ExistingPeriodicWorkPolicy.KEEP, periodicRequest(24),
                )
            } catch (error: IllegalStateException) {
                Log.w(TAG, "Could not schedule the periodic date refresh", error)
            }
        }

        fun request(context: Context) {
            val request = OneTimeWorkRequestBuilder<OfficialDateRefreshWorker>()
                .setConstraints(connected)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
                .build()
            try {
                WorkManager.getInstance(context).enqueueUniqueWork(REQUEST_NAME, ExistingWorkPolicy.KEEP, request)
            } catch (error: IllegalStateException) {
                Log.w(TAG, "Could not schedule the date refresh", error)
            }
        }

        // UPDATE retains the existing schedule and lets a currently running periodic check finish.
        internal fun updateCadence(context: Context, inWindow: Boolean) {
            val hours = if (inWindow) 1L else 24L
            val work = WorkManager.getInstance(context)
            val active = work.getWorkInfosForUniqueWork(PERIODIC_NAME).get().firstOrNull { !it.state.isFinished }
            if (active?.periodicityInfo?.repeatIntervalMillis != TimeUnit.HOURS.toMillis(hours)) {
                work.enqueueUniquePeriodicWork(PERIODIC_NAME, ExistingPeriodicWorkPolicy.UPDATE, periodicRequest(hours))
                    .result.get()
            }
        }

        internal suspend fun reconcileAlarms(context: Context) = withContext(ScheduleRefreshCoordinator.scheduling) {
            val now = SilenceScheduler.now()
            alarmRefresh.applyIfChanged(
                dates = {
                    val today = now.atZone(TunisTime.ZONE).toLocalDate()
                    IslamicDays.yearDates(IslamicDays.hijriYearOf(today))
                },
                apply = { rearm(context, now) },
            )
        }

        private suspend fun rearm(context: Context, now: Instant) {
            // A failure applying one feature must not leave another feature on the previous date.
            var failure: Exception? = null
            suspend fun repair(action: suspend () -> Unit) {
                try {
                    action()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    val previous = failure
                    if (previous == null) failure = error else previous.addSuppressed(error)
                }
            }
            repair { SilenceScheduler.onOfficialDatesChanged(context) }
            repair { ScheduleRefreshCoordinator.syncWake(context) }
            repair { FastingReminder.refresh(context, now) }
            repair { DeathReminder.refresh(context, now) }
            failure?.let { throw it }
        }
    }
}

/** The first update in each new process also repairs alarms lost at force-stop or during a prior run. */
internal class OfficialDateAlarmRefresh {
    private val mutex = Mutex()
    private var applied: YearDates? = null

    suspend fun applyIfChanged(dates: () -> YearDates, apply: suspend () -> Unit) {
        mutex.withLock {
            val latest = dates()
            if (latest == applied) return
            apply()
            applied = latest
        }
    }
}
