package com.tunisianprayertimes.mosque

import android.Manifest
import android.app.AlarmManager
import android.app.AppOpsManager
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.SilenceDiagnostics
import com.tunisianprayertimes.SilenceScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Watches the master location switch and rechecks an owned rule at the prayer cutoff. */
class MosqueLocationSwitchJob : JobService() {
    companion object {
        internal const val ID = 0x4D4F5301
        internal const val CUTOFF_ID = 0x4D4F5302
        private const val PERMISSION_CHECK_LEAD = 60_000L
        private var permissionWatch: AppOpsManager.OnOpChangedListener? = null

        private fun watchAlarmAccess(context: Context) {
            if (Build.VERSION.SDK_INT < 31 || permissionWatch != null) return
            val op = AppOpsManager.permissionToOp(Manifest.permission.SCHEDULE_EXACT_ALARM) ?: return
            val app = context.applicationContext
            val withdraw = SilenceCoordinator.prepareMosqueWithdrawal(app) ?: return
            val alarms = app.getSystemService(AlarmManager::class.java)
            val listener = AppOpsManager.OnOpChangedListener { changed, pkg ->
                if (changed == op && pkg == app.packageName && !alarms.canScheduleExactAlarms()) {
                    synchronized(SilenceCoordinator.serial) {
                        // Android may kill this process between the callback and the next disk write.
                        // Withdraw just this rule first. Normal recovery reconciles its journal.
                        try { withdraw() } catch (_: RuntimeException) { /* The regular release can retry it. */ }
                        SilenceDiagnostics.record(app, "mosque_exact_alarm_access_lost")
                        MosqueSilenceMonitor.environmentChanged(app)
                    }
                }
            }
            try {
                app.getSystemService(AppOpsManager::class.java).startWatchingMode(op, app.packageName, listener)
                permissionWatch = listener
            } catch (error: RuntimeException) {
                SilenceDiagnostics.record(app, "mosque_alarm_access_watch_failed", "reason" to error.javaClass.simpleName)
            }
        }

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

        internal fun armCutoff(context: Context, endWall: Long, finalCheck: Boolean = false): Boolean {
            val extras = MosqueSilenceMonitor.stampObservation(context, Intent()).extras ?: return false
            val remaining = endWall - SilenceScheduler.now().toEpochMilli()
            if (remaining <= 0) return false
            watchAlarmAccess(context)
            val checksPermission = !finalCheck && Build.VERSION.SDK_INT >= 31 && remaining > PERMISSION_CHECK_LEAD
            // A deadline set at the cutoff allowed both phones to dispatch after it.
            // Give the first permission check time to run. A healthy grant rearms the real cutoff.
            val latest = if (checksPermission) remaining - minOf(PERMISSION_CHECK_LEAD, remaining / 2) else remaining
            val earliest = if (checksPermission) (latest - 15_000L).coerceAtLeast(0) else latest
            extras.putLong("rule_cutoff", endWall)
            extras.putBoolean("checks_permission", checksPermission)
            return try {
                val job = JobInfo.Builder(CUTOFF_ID, ComponentName(context, MosqueLocationSwitchJob::class.java))
                    .setTransientExtras(extras)
                    .setMinimumLatency(earliest)
                    .setOverrideDeadline(latest)
                    .build()
                context.getSystemService(JobScheduler::class.java).schedule(job) == JobScheduler.RESULT_SUCCESS
            } catch (error: RuntimeException) {
                SilenceDiagnostics.record(context, "mosque_cutoff_job_failed", "reason" to error.javaClass.simpleName)
                false
            }
        }

        internal fun cancelCutoff(context: Context) {
            context.getSystemService(JobScheduler::class.java).cancel(CUTOFF_ID)
            permissionWatch?.let { context.getSystemService(AppOpsManager::class.java).stopWatchingMode(it) }
            permissionWatch = null
        }

        internal fun cancel(context: Context) {
            context.getSystemService(JobScheduler::class.java).cancel(ID)
            cancelCutoff(context)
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

        internal fun cutoff(context: Context, window: Intent): Boolean = synchronized(SilenceCoordinator.serial) {
            if (!SilenceCoordinator.requested(context, SilenceOwner.MOSQUE)) return false
            val bound = window.getLongExtra("rule_cutoff", 0)
            SilenceDiagnostics.record(context, "mosque_cutoff_job_received")
            // A revocation kills the process and its exact alarms. Android can run this
            // check before the boundary. Keep an authorized rule until the real cutoff.
            if (window.getBooleanExtra("checks_permission", false) && currentWindow(context, window) &&
                SilenceScheduler.now().toEpochMilli() < bound && Build.VERSION.SDK_INT >= 31 &&
                context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()) {
                return armCutoff(context, bound, finalCheck = true)
            }
            MosqueSilenceMonitor.reconcile(context)
            val next = context.getSystemService(JobScheduler::class.java).getPendingJob(CUTOFF_ID)?.transientExtras
            next != null && next.getLong("rule_cutoff") != bound
        }
    }

    private val running = mutableMapOf<Int, Job>()

    override fun onStartJob(params: JobParameters): Boolean {
        val locationChanged = !params.triggeredContentAuthorities.isNullOrEmpty()
        val window = Intent().putExtras(params.transientExtras)
        running[params.jobId] = CoroutineScope(Dispatchers.IO).launch {
            val replaced = try {
                when {
                    params.jobId == CUTOFF_ID -> cutoff(applicationContext, window)
                    locationChanged -> changed(applicationContext, window)
                    else -> false
                }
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
        running.remove(params.jobId)?.cancel()
        return false
    }
}
