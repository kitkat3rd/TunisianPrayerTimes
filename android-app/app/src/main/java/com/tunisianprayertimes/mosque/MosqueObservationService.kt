package com.tunisianprayertimes.mosque

import android.annotation.SuppressLint
import android.app.ForegroundServiceStartNotAllowedException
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
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import com.google.android.gms.location.*
import com.tunisianprayertimes.R
import com.tunisianprayertimes.setNotificationAppearance

/** A finite, typed location service. Start authority is checked by its exact-alarm/UI callers. */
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

        fun start(context: Context, token: String, onForegroundStartDenied: (() -> Unit)? = null) {
            if (Build.VERSION.SDK_INT < 29 || MosqueSilenceMonitor.plan(context, token) == null) return
            try {
                val intent = Intent(context, MosqueObservationService::class.java).putExtra(TOKEN, token)
                context.startForegroundService(MosqueSilenceMonitor.stampObservation(context, intent))
            } catch (error: Exception) {
                // A denied background/while-in-use start is a real loss of readiness, never a reason
                // to run a receiver-side location request or claim confirmation.
                observationFailed(context)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && error is ForegroundServiceStartNotAllowedException) {
                    onForegroundStartDenied?.invoke()
                }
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
                if (service.token == expected &&
                    (expected == null || MosqueSilenceMonitor.plan(context, expected) == null)) service.cancelProvider()
            }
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
                cancelProvider()
                watchMotion(false)
                stopSelf()
                return
            }
            updateProvider(plan)
            if (callback != null) MosqueSilenceMonitor.serviceHeartbeat(this@MosqueObservationService)
            watchMotion(plan.watchesMotion)
            handler.postDelayed(this, (plan.deadlineElapsed - SystemClock.elapsedRealtime()).coerceIn(1L, 30_000L))
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        val channel = NotificationChannel(CHANNEL, getString(R.string.mosque_rule_combined), NotificationManager.IMPORTANCE_LOW).apply {
            setSound(null, null); enableVibration(false); setShowBadge(false)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        try {
            if (Build.VERSION.SDK_INT >= 29) startForeground(NOTIFICATION, serviceNotice(), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
            else startForeground(NOTIFICATION, serviceNotice())
            promoted = true
        } catch (_: RuntimeException) {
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
            if (token?.let { MosqueSilenceMonitor.plan(this, it) } == null) stopSelf(startId)
            return START_NOT_STICKY
        }
        if (token != incoming) {
            cancelProvider()
            // A new observation has heard nothing from the sensor yet, and must be told when it is armed.
            watchMotion(false)
            token = incoming
        }
        handler.removeCallbacks(tick)
        tick.run()
        return START_REDELIVER_INTENT
    }
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onDestroy() {
        mosqueQaEvent("mosque_service_destroyed")
        handler.removeCallbacks(tick)
        cancelProvider()
        watchMotion(false)
        if (instance === this) {
            instance = null
            AdaptiveMosqueMonitor.serviceGone(this, token)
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
                // Google's location service says whether it has a location. Only the reports keep it.
                override fun onLocationAvailability(availability: LocationAvailability) {
                    if (callback !== this) return
                    MosqueSilenceMonitor.onAvailability(this@MosqueObservationService, expected, availability.isLocationAvailable)
                }
            }
            callback = listener; requestIntervalMillis = checked.intervalMillis; generation = checked.generation; requestEnd = checked.providerEnd
            val request = LocationRequest.Builder(if (checked.highAccuracy) Priority.PRIORITY_HIGH_ACCURACY else Priority.PRIORITY_BALANCED_POWER_ACCURACY, checked.intervalMillis)
                .setMinUpdateIntervalMillis(if (checked.highAccuracy) ARRIVAL_FIX_INTERVAL_MILLIS else checked.intervalMillis / 2)
                .setMaxUpdateAgeMillis(0).setMaxUpdateDelayMillis(0).setDurationMillis(remaining)
                .setWaitForAccurateLocation(checked.highAccuracy).build()
            try {
                if (MosqueSilenceMonitor.plan(this, expected) == null) { cancelProvider(); return }
                fused.requestLocationUpdates(request, listener, Looper.getMainLooper()).addOnSuccessListener {
                    if (callback !== listener || MosqueSilenceMonitor.plan(this, expected)?.generation != checked.generation) fused.removeLocationUpdates(listener)
                    else synchronized(SilenceCoordinator.serial) {
                        mosqueQaEvent("mosque_provider_accepted")
                        AdaptiveMosqueMonitor.accepted(this, expected, checked.generation)
                    }
                }.addOnFailureListener {
                    if (callback === listener && token == expected) { providerFailed(expected); stopSelf() }
                }
            } catch (_: SecurityException) {
                providerFailed(expected); stopSelf()
            }
        }
    }

    private fun providerFailed(expected: String) {
        if (token != expected) return
        observationFailed(this)
    }

    private fun cancelProvider() {
        callback?.let { runCatching { fused.removeLocationUpdates(it) } }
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

    // Post only the notice required for the foreground service. Visit status and controls live in the app.
    private fun serviceNotice(): android.app.Notification =
        NotificationCompat.Builder(this, CHANNEL)
            .setNotificationAppearance(this, R.drawable.mosque_silhouette)
            .setContentTitle(getString(R.string.mosque_rule_combined))
            .setContentIntent(PendingIntent.getActivity(this, 81_203, Intent(this, MosqueSettingsActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setOngoing(true).setSilent(true).setOnlyAlertOnce(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_DEFERRED)
            .build()
}
