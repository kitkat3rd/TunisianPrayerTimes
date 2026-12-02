package com.tunisianprayertimes.mosque

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.provider.Settings
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.SilenceDiagnostics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Watches the master location switch on behalf of a parked observer, within this prayer only. */
class MosqueLocationSwitchJob : JobService() {
    companion object {
        internal const val ID = 0x4D4F5301

        internal fun watch(context: Context, replace: Boolean = false): Boolean {
            val extras = MosqueSilenceMonitor.stampObservation(context, Intent()).extras ?: return false
            val remaining = extras.getLong("until_elapsed") - SystemClock.elapsedRealtime()
            if (remaining <= 0) return false
            return try {
                val scheduler = context.getSystemService(JobScheduler::class.java)
                val previous = scheduler.getPendingJob(ID)?.transientExtras
                if (!replace && previous != null && previous.getString("boot") == extras.getString("boot") &&
                    previous.getLong("until_wall") == extras.getLong("until_wall") &&
                    previous.getStringArrayList("scope")?.toSet() == extras.getStringArrayList("scope")?.toSet() &&
                    previous.getLong("until_elapsed") > SystemClock.elapsedRealtime()) return true

                // This URI is a change signal. Read the actual setting through LocationManager in readiness.
                @Suppress("DEPRECATION")
                val locationSwitch = Settings.Secure.getUriFor(Settings.Secure.LOCATION_MODE)
                val job = JobInfo.Builder(ID, ComponentName(context, MosqueLocationSwitchJob::class.java))
                    .setTransientExtras(extras)
                    .addTriggerContentUri(JobInfo.TriggerContentUri(locationSwitch, 0))
                    .setTriggerContentUpdateDelay(500)
                    .setTriggerContentMaxDelay(1_000)
                    .setOverrideDeadline(remaining)
                    .build()
                val armed = scheduler.schedule(job) == JobScheduler.RESULT_SUCCESS
                SilenceDiagnostics.record(context, "mosque_location_switch_watch", "armed" to armed)
                armed
            } catch (error: RuntimeException) {
                // The independent prayer-scoped alarm still covers providers without a change notification.
                SilenceDiagnostics.record(context, "mosque_location_switch_watch_failed", "reason" to error.javaClass.simpleName)
                false
            }
        }

        internal fun cancel(context: Context) {
            context.getSystemService(JobScheduler::class.java).cancel(ID)
        }

        private fun currentWindow(context: Context, window: Intent) =
            MosqueSilenceSettings.combined(context) && PrefsManager.isEnabled(context) &&
                MosqueSilenceMonitor.stillObserving(context, window)

        internal fun changed(context: Context, window: Intent): Boolean {
            if (!currentWindow(context, window)) return false
            SilenceDiagnostics.record(context, "mosque_location_switch_job_received")
            // A content change authorizes rechecking the setting. Any new location service
            // still starts from the app's existing scoped alarm or another allowed start.
            MosqueSilenceMonitor.reconcile(context)
            synchronized(SilenceCoordinator.serial) {
                if (!currentWindow(context, window)) return false
                val issues = MosqueReadiness.issues(context)
                if (issues.any { !MosqueReadiness.locationIssue(it) }) return false
                if (issues.isEmpty()) MosqueSilenceMonitor.requestRecheck(context)
                // Replacing the content-triggered job after handling it preserves changes
                // arriving during delivery. An expired or dismissed window never rearms it.
                return watch(context, replace = true)
            }
        }
    }

    private var running: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        if (params.triggeredContentAuthorities.isNullOrEmpty()) return false
        val window = Intent().putExtras(params.transientExtras)
        running = CoroutineScope(Dispatchers.IO).launch {
            val replaced = try {
                changed(applicationContext, window)
            } catch (error: RuntimeException) {
                SilenceDiagnostics.record(applicationContext, "mosque_location_switch_job_failed",
                    "reason" to error.javaClass.simpleName)
                false
            }
            if (isActive && !replaced) jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        running?.cancel()
        running = null
        return false
    }
}
