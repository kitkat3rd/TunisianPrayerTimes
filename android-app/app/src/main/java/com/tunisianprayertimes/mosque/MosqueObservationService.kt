package com.tunisianprayertimes.mosque

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorManager
import android.hardware.TriggerEvent
import android.hardware.TriggerEventListener
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import com.google.android.gms.location.*
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.R
import com.tunisianprayertimes.SilenceDiagnostics
import com.tunisianprayertimes.mosque.presence.MAX_WAKE_CIRCLES
import com.tunisianprayertimes.mosque.presence.PresenceState
import com.tunisianprayertimes.mosque.presence.mosqueWakeCircles
import com.tunisianprayertimes.setNotificationAppearance

/** A finite, typed location service. Start authority is checked by its exact-alarm/geofence/UI callers. */
class MosqueObservationService : Service() {
    companion object {
        internal const val CHANNEL = "mosque_window_observation"
        private const val NOTIFICATION = 7_204
        private const val TOKEN = "observation_token"
        @Volatile private var instance: MosqueObservationService? = null
        internal fun refreshRunning(): Boolean {
            val service = instance ?: return false
            if (service.callback == null || service.token == null) return false
            service.handler.removeCallbacks(service.tick)
            service.tick.run()
            return true
        }

        fun start(context: Context, token: String) {
            if (Build.VERSION.SDK_INT < 29 || MosqueSilenceMonitor.plan(context, token) == null) {
                SilenceDiagnostics.record(context, "mosque_service_start_skipped", "reason" to "unsupported_or_obsolete_plan")
                return
            }
            SilenceDiagnostics.record(context, "mosque_service_start_requested")
            try {
                val intent = Intent(context, MosqueObservationService::class.java).putExtra(TOKEN, token)
                context.startForegroundService(MosqueSilenceMonitor.stampObservation(context, intent))
            } catch (error: Exception) {
                SilenceDiagnostics.record(context, "mosque_service_start_failed", "error" to error.javaClass.simpleName)
                // A denied background/while-in-use start is a real loss of readiness, never a reason
                // to run a receiver-side location request or claim confirmation.
                observationFailed(context)
            }
        }
        internal fun observationFailed(context: Context) {
            if (!MosqueSilenceSettings.combined(context)) return
            if (MosqueReadiness.issues(context).any(MosqueReadiness::locationIssue)) {
                MosqueSilenceMonitor.reconcile(context)
            } else {
                MosqueSilenceMonitor.environmentChanged(context, failed = true)
            }
        }
        fun stop(context: Context) {
            // A pending start must get its onCreate/startForeground before it stops itself.
            val service = instance ?: return
            val expected = service.token
            service.handler.post {
                if (service.token == expected && (expected == null || MosqueSilenceMonitor.plan(context, expected) == null)) service.stopSelf()
            }
        }
        internal fun cancelNative(context: Context) {
            val service = instance
            val expected = service?.token
            service?.handler?.post {
                if (service.token == expected) {
                    service.geofenceAttempt++
                    service.geofenceEnd = -1L
                    service.geofenceRetryAt = 0L
                    if (expected == null || MosqueSilenceMonitor.plan(context, expected) == null) service.cancelProvider()
                }
            }
            removeSavedGeofences(context)
        }
        private fun geofenceIntent(context: Context, token: String): PendingIntent = PendingIntent.getBroadcast(
            context, 81_202, Intent(context, MosqueControlReceiver::class.java)
                .setAction(MosqueControlReceiver.GEOFENCE).setData(Uri.parse("mosque-silence://window/$token")),
            PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
        internal fun removeSavedGeofences(context: Context, includeCurrent: Boolean = true) {
            val state = context.getSharedPreferences("mosque_presence", MODE_PRIVATE)
            val tokens = state.getStringSet("geofence_cleanup", emptySet()).orEmpty().toMutableSet()
            if (includeCurrent) state.getString("geofence_token", null)?.let { tokens.add(it) }
            val edit = state.edit().putStringSet("geofence_cleanup", tokens.toSet())
            if (includeCurrent) edit.remove("geofence_token")
            edit.commit() // Journal before asynchronous native removal; invalidates incoming transitions.
            tokens.forEach { token ->
                runCatching {
                    LocationServices.getGeofencingClient(context).removeGeofences(geofenceIntent(context, token)).addOnSuccessListener {
                        SilenceDiagnostics.record(context, "mosque_geofence_removed")
                        synchronized(SilenceCoordinator.serial) {
                            val pending = state.getStringSet("geofence_cleanup", emptySet()).orEmpty() - token
                            state.edit().putStringSet("geofence_cleanup", pending).commit()
                        }
                    }.addOnFailureListener {
                        SilenceDiagnostics.record(context, "mosque_geofence_remove_failed", "error" to it.javaClass.simpleName)
                    }
                }.onFailure { SilenceDiagnostics.record(context, "mosque_geofence_remove_failed", "error" to it.javaClass.simpleName) }
            }
        }
        internal fun validGeofenceToken(context: Context, token: String) =
            context.getSharedPreferences("mosque_presence", MODE_PRIVATE).getString("geofence_token", null) == token

        internal fun wakeCirclesLost(context: Context, token: String) {
            synchronized(SilenceCoordinator.serial) {
                if (!validGeofenceToken(context, token)) return
                AdaptiveMosqueMonitor.setWakeCoverage(token, 0L)
                instance?.takeIf { it.token == token }?.let { service ->
                    if (service.geofenceRetryAt > SystemClock.elapsedRealtime()) return
                    service.deferGeofences()
                    if (service.callback != null && MosqueSilenceMonitor.plan(context, token) != null) return
                }
            }
            // A geofencing event may wake a parked service. Existing fused updates and visit evidence
            // remain usable when Play Services reports that its circles are unavailable.
            MosqueSilenceMonitor.reconcile(context, canStart = true)
        }
    }

    internal val handler = Handler(Looper.getMainLooper())
    private val fused by lazy { LocationServices.getFusedLocationProviderClient(this) }
    private var token: String? = null
    private var callback: LocationCallback? = null
    private var promoted = false
    private var generation = -1L
    private var requestEnd = -1L
    private var requestIntervalMillis = -1L
    private var geofenceEnd = -1L
    private var geofenceAttempt = 0L
    private var geofenceRetryAt = 0L
    private val sensors by lazy { getSystemService(SensorManager::class.java) }
    private val motionSensor by lazy { sensors?.getDefaultSensor(Sensor.TYPE_SIGNIFICANT_MOTION) }
    private var motionArmed = false
    private var motionRetryAt = 0L
    // Between two balanced readings a worshipper can stand up and reach the door. The phone's own
    // low-power motion sensor wakes the service the moment they start walking. While it stays armed and
    // silent through a visit, the visitor has not walked anywhere.
    private val motion = object : TriggerEventListener() {
        override fun onTrigger(event: TriggerEvent?) {
            motionArmed = false
            motionRetryAt = SystemClock.elapsedRealtime() + 30_000L
            val current = token ?: return
            MosqueSilenceMonitor.onMotion(this@MosqueObservationService, current)
            handler.removeCallbacks(tick)
            tick.run()
        }
    }
    private val tick = object : Runnable {
        override fun run() {
            val current = token ?: return
            val plan = MosqueSilenceMonitor.plan(this@MosqueObservationService, current)
            if (plan == null) {
                SilenceDiagnostics.record(this@MosqueObservationService, "mosque_service_idle", "reason" to "no_provider_plan")
                cancelProvider()
                watchMotion(false)
                // Circles remain only until this currently eligible window ends. They may start a
                // bounded new episode on a later qualifying event; no timer reacquisition loop.
                stopSelf()
                return
            }
            DetectionRecording.foreground(this@MosqueObservationService, current)
            updateProvider(plan)
            if (callback != null) MosqueSilenceMonitor.serviceHeartbeat(this@MosqueObservationService)
            watchMotion(plan.watchesMotion)
            registerGeofences(plan)
            getSystemService(NotificationManager::class.java).notify(NOTIFICATION, notification(plan.state))
            handler.postDelayed(this, (plan.deadlineElapsed - SystemClock.elapsedRealtime()).coerceIn(1L, 30_000L))
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        val channel = NotificationChannel(CHANNEL, getString(R.string.mosque_channel), NotificationManager.IMPORTANCE_LOW).apply {
            setSound(null, null); enableVibration(false); setShowBadge(false)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        try {
            if (Build.VERSION.SDK_INT >= 29) startForeground(NOTIFICATION, notification(null), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
            else startForeground(NOTIFICATION, notification(null))
            promoted = true
            SilenceDiagnostics.record(this, "mosque_service_foreground")
        } catch (error: RuntimeException) {
            SilenceDiagnostics.record(this, "mosque_service_foreground_failed", "error" to error.javaClass.simpleName)
            observationFailed(this)
            stopSelf()
        }
    }
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        var incoming = intent?.getStringExtra(TOKEN)
        if (promoted && intent != null && flags and START_FLAG_REDELIVERY != 0 &&
            MosqueSilenceMonitor.stillObserving(this, intent) &&
            incoming?.let { MosqueSilenceMonitor.plan(this, it) } == null) {
            incoming = synchronized(SilenceCoordinator.serial) {
                AdaptiveMosqueMonitor.reconcile(this, canStart = true, burst = true)?.token
            }
        }
        if (!promoted || incoming == null || MosqueSilenceMonitor.plan(this, incoming) == null) {
            SilenceDiagnostics.record(this, "mosque_service_start_ignored", "promoted" to promoted, "has_token" to (incoming != null))
            if (token?.let { MosqueSilenceMonitor.plan(this, it) } == null) stopSelf(startId)
            return START_NOT_STICKY
        }
        if (token != incoming) {
            cancelProvider()
            // A new observation has heard nothing from the sensor yet, and must be told when it is armed.
            watchMotion(false)
            geofenceEnd = -1L
            geofenceRetryAt = 0L
            token = incoming
        }
        handler.removeCallbacks(tick)
        tick.run()
        return START_REDELIVER_INTENT
    }
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onDestroy() {
        SilenceDiagnostics.record(this, "mosque_service_destroyed")
        handler.removeCallbacks(tick)
        cancelProvider()
        watchMotion(false)
        if (instance === this) {
            instance = null
            AdaptiveMosqueMonitor.serviceGone(this, token)
            DetectionRecording.serviceGone(this, token)
        }
        super.onDestroy()
    }

    @SuppressLint("MissingPermission")
    private fun updateProvider(plan: MosqueObservationPlan) {
        synchronized(SilenceCoordinator.serial) {
            if (callback != null && requestIntervalMillis == plan.intervalMillis && generation == plan.generation && kotlin.math.abs(requestEnd - plan.providerEnd) < 1_000) return
            cancelProvider()
            // Do not issue any native call on an obsolete plan after a mode/window/settings change.
            val checked = MosqueSilenceMonitor.plan(this, plan.token) ?: return
            val remaining = checked.providerEnd - SystemClock.elapsedRealtime()
            if (remaining <= 0) return
            val expected = checked.token
            val listener = object : LocationCallback() {
                override fun onLocationResult(result: LocationResult) {
                    if (callback !== this) return
                    result.locations.forEach { MosqueSilenceMonitor.onLocation(this@MosqueObservationService, expected, it, checked.generation) }
                    handler.removeCallbacks(tick); tick.run()
                }
            }
            callback = listener; requestIntervalMillis = checked.intervalMillis; generation = checked.generation; requestEnd = checked.providerEnd
            val request = LocationRequest.Builder(if (checked.highAccuracy) Priority.PRIORITY_HIGH_ACCURACY else Priority.PRIORITY_BALANCED_POWER_ACCURACY, checked.intervalMillis)
                .setMinUpdateIntervalMillis(if (checked.highAccuracy) ARRIVAL_FIX_INTERVAL_MILLIS else checked.intervalMillis / 2)
                .setMaxUpdateAgeMillis(0).setMaxUpdateDelayMillis(0).setDurationMillis(remaining)
                .setWaitForAccurateLocation(checked.highAccuracy).build()
            try {
                if (MosqueSilenceMonitor.plan(this, expected) == null) { cancelProvider(); return }
                SilenceDiagnostics.record(this, "mosque_provider_requested", "generation" to checked.generation,
                    "high_accuracy" to checked.highAccuracy, "interval_ms" to checked.intervalMillis, "duration_ms" to remaining)
                fused.requestLocationUpdates(request, listener, Looper.getMainLooper()).addOnSuccessListener {
                    if (callback !== listener || MosqueSilenceMonitor.plan(this, expected)?.generation != checked.generation) fused.removeLocationUpdates(listener)
                    else synchronized(SilenceCoordinator.serial) {
                        SilenceDiagnostics.record(this, "mosque_provider_accepted", "generation" to checked.generation)
                        AdaptiveMosqueMonitor.accepted(this, expected, checked.generation)
                    }
                }.addOnFailureListener {
                    SilenceDiagnostics.record(this, "mosque_provider_failed", "generation" to checked.generation, "error" to it.javaClass.simpleName)
                    if (callback === listener && token == expected) { providerFailed(expected); stopSelf() }
                }
            } catch (error: SecurityException) {
                SilenceDiagnostics.record(this, "mosque_provider_failed", "generation" to checked.generation, "error" to error.javaClass.simpleName)
                providerFailed(expected); stopSelf()
            }
        }
    }

    private fun providerFailed(expected: String) {
        if (token != expected) return
        observationFailed(this)
    }

    private fun cancelProvider() {
        callback?.let {
            SilenceDiagnostics.record(this, "mosque_provider_cancelled", "generation" to generation)
            runCatching { fused.removeLocationUpdates(it) }
        }
        callback = null; requestIntervalMillis = -1L; requestEnd = -1
    }

    /** One-shot and optional: a phone without the sensor keeps relying on its location readings. */
    private fun watchMotion(wanted: Boolean) {
        val sensor = motionSensor ?: return
        if (wanted == motionArmed || wanted && SystemClock.elapsedRealtime() < motionRetryAt) return
        motionArmed = runCatching {
            if (wanted) sensors.requestTriggerSensor(motion, sensor)
            else sensors.cancelTriggerSensor(motion, sensor).let { false }
        }.getOrDefault(false)
        token?.let { MosqueSilenceMonitor.onMotionWatch(it, motionArmed) }
    }

    private fun deferGeofences() {
        MosqueMetrics.flag(this, "geofence_failed")
        geofenceAttempt++
        geofenceEnd = -1L
        geofenceRetryAt = SystemClock.elapsedRealtime() + 5 * 60_000L
    }

    @SuppressLint("MissingPermission")
    private fun registerGeofences(plan: MosqueObservationPlan) {
        synchronized(SilenceCoordinator.serial) {
            if (kotlin.math.abs(geofenceEnd - plan.endElapsed) < 1_000 ||
                SystemClock.elapsedRealtime() < geofenceRetryAt) return
            val checked = MosqueSilenceMonitor.plan(this, plan.token) ?: return
            val remaining = checked.endElapsed - SystemClock.elapsedRealtime()
            if (remaining <= 0) return
            val regions = mosqueWakeCircles(checked.areas)
            if (regions.size !in 1..MAX_WAKE_CIRCLES) return
            val circles = regions.mapIndexed { index, region ->
                Geofence.Builder().setRequestId("${checked.token}:$index")
                    .setCircularRegion(region.center.latitude, region.center.longitude, region.radius)
                    .setTransitionTypes(Geofence.GEOFENCE_TRANSITION_ENTER or Geofence.GEOFENCE_TRANSITION_EXIT or Geofence.GEOFENCE_TRANSITION_DWELL)
                    .setLoiteringDelay(60_000).setNotificationResponsiveness(30_000)
                    .setExpirationDuration(remaining).build()
            }
            val attempt = ++geofenceAttempt
            geofenceEnd = checked.endElapsed
            AdaptiveMosqueMonitor.setWakeCoverage(checked.token, 0L)
            val request = GeofencingRequest.Builder().setInitialTrigger(GeofencingRequest.INITIAL_TRIGGER_ENTER).addGeofences(circles).build()
            val state = getSharedPreferences("mosque_presence", MODE_PRIVATE)
            val old = state.getString("geofence_token", null)
            if (old != null && old != checked.token) removeSavedGeofences(this)
            state.edit().putString("geofence_token", checked.token).commit()
            try {
                if (MosqueSilenceMonitor.plan(this, checked.token) == null) return
                val pending = geofenceIntent(this, checked.token)
                SilenceDiagnostics.record(this, "mosque_geofence_registration_requested", "count" to circles.size,
                    "duration_ms" to remaining)
                LocationServices.getGeofencingClient(this).addGeofences(request, pending).addOnSuccessListener {
                    SilenceDiagnostics.record(this, "mosque_geofence_registered", "count" to circles.size)
                    // Acquisition may have finished while the registration was in flight. Idle circles
                    // are still useful until this same actual window ends.
                    synchronized(SilenceCoordinator.serial) {
                        if (!validGeofenceToken(this, checked.token) || !MosqueSilenceMonitor.canObserve(this) || !MosqueReadiness.ready(this))
                            LocationServices.getGeofencingClient(this).removeGeofences(pending)
                        else if (instance === this && token == checked.token && geofenceAttempt == attempt)
                            AdaptiveMosqueMonitor.setWakeCoverage(checked.token, checked.endElapsed)
                    }
                }.addOnFailureListener {
                    SilenceDiagnostics.record(this, "mosque_geofence_registration_failed", "error" to it.javaClass.simpleName)
                    if (instance === this && token == checked.token && geofenceAttempt == attempt) deferGeofences()
                }
            } catch (error: SecurityException) {
                SilenceDiagnostics.record(this, "mosque_geofence_registration_failed", "error" to error.javaClass.simpleName)
                deferGeofences()
            }
        }
    }

    private fun notification(state: PresenceState?): android.app.Notification {
        val periods = AdaptiveMosqueMonitor.periods(this)
        val target = periods.targets.firstOrNull()
        val actionState = when {
            periods.continuationEnd != null -> MosquePrayerActions.continuationLabel(this, periods.continuationEnd)
            state == PresenceState.SCHEDULE_FALLBACK -> getString(R.string.mosque_adaptive_fallback)
            periods.observation != null && periods.silence == null -> getString(R.string.mosque_adaptive_early)
            state == PresenceState.ENTERING -> getString(R.string.mosque_status_entering)
            state == PresenceState.VISIT_CONFIRMED -> getString(R.string.mosque_adaptive_hold)
            state == PresenceState.EXITING -> getString(R.string.mosque_status_uncertain)
            else -> getString(R.string.mosque_status_checking)
        }
        val builder = NotificationCompat.Builder(this, CHANNEL)
        .setNotificationAppearance(this, R.drawable.mosque_silhouette).setContentTitle(getString(R.string.mosque_observing_title))
        .setContentText(actionState)
        .setContentIntent(PendingIntent.getActivity(this, 81_203, Intent(this, MosqueSettingsActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))

        .setOngoing(true).setSilent(true).setOnlyAlertOnce(true)
        .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        if (periods.continuationEnd != null) {
            builder.setStyle(NotificationCompat.BigTextStyle().bigText(actionState))
        }
        fun action(code: Int, name: String, title: String, key: String? = null) {
            val intent = Intent(this, MosqueControlReceiver::class.java).setAction(name)
            if (key != null) {
                intent.data = Uri.Builder().scheme("mosque-action").authority("prayer").appendPath(key).build()
                intent.putExtra("occurrence", key).putStringArrayListExtra("occurrences", arrayListOf(key))
            }
            if (name == MosqueControlReceiver.UNDO_MANUAL) intent.putExtra("end",
                PrefsManager.getManualSilenceEndsAtMillis(this))
            builder.addAction(0, title, PendingIntent.getBroadcast(this, code, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        }
        if (target != null) {
            val key = MosquePrayerActions.key(target)
            action(81_204, MosqueControlReceiver.SKIP, getString(R.string.mosque_adaptive_skip, MosquePrayerActions.name(this, target)), key)
            if (MosquePrayerActions.canUndo(this))
                action(81_206, MosqueControlReceiver.UNDO_MANUAL, getString(R.string.mosque_adaptive_undo))
            else if (periods.silence != null)
                action(81_205, MosqueControlReceiver.MANUAL, getString(R.string.mosque_adaptive_manual, MosquePrayerActions.label(this, target)), key)
        }
        return builder.build()
    }
}
