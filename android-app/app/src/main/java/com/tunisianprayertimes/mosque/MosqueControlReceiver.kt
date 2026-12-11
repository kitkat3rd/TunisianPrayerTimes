package com.tunisianprayertimes.mosque

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.google.android.gms.location.GeofencingEvent
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.SilenceDiagnostics
import org.json.JSONArray

/** Private PendingIntent receiver. A circle transition is a request to check, never polygon evidence. */
class MosqueControlReceiver : BroadcastReceiver() {
    companion object {
        const val DEADLINE = "com.tunisianprayertimes.mosque.DEADLINE"
        const val RECHECK = "com.tunisianprayertimes.mosque.RECHECK"
        internal const val RECHECK_EDIT = "com.tunisianprayertimes.mosque.RECHECK_EDIT"
        const val GEOFENCE = "com.tunisianprayertimes.mosque.GEOFENCE"
        const val MANUAL = "com.tunisianprayertimes.mosque.MANUAL"
        const val UNDO_MANUAL = "com.tunisianprayertimes.mosque.UNDO_MANUAL"
        const val SKIP = "com.tunisianprayertimes.mosque.SKIP"
    }
    override fun onReceive(context: Context, intent: Intent) {
        SilenceDiagnostics.record(context, "mosque_control_received", "action" to intent.action)
        when (intent.action) {
            SKIP -> {
                // An older notification without prayer IDs must never dismiss today's prayer.
                val keys = intent.getStringArrayListExtra("occurrences")?.toSet().orEmpty()
                if (keys.isNotEmpty() && MosqueSilenceSettings.combined(context)) MosqueSilenceMonitor.skip(context, keys)
            }
            MANUAL -> intent.getStringExtra("occurrence")?.let { MosquePrayerActions.manual(context, it) }
            UNDO_MANUAL -> if (intent.getLongExtra("end", -1) == PrefsManager.getManualSilenceEndsAtMillis(context)) MosquePrayerActions.undo(context)
            DEADLINE -> MosqueSilenceMonitor.deadlineDelivered(context)
            RECHECK -> MosqueSilenceMonitor.recheckDelivered(context, intent)
            RECHECK_EDIT -> MosqueSilenceMonitor.editedWindowRecheckDelivered(context, intent)
            GEOFENCE -> {
                val token = intent.data?.lastPathSegment
                if (token == null || !MosqueObservationService.validGeofenceToken(context, token)) {
                    SilenceDiagnostics.record(context, "mosque_geofence_ignored", "reason" to "obsolete_registration")
                    return
                }
                if (!MosqueSilenceMonitor.canObserve(context)) {
                    SilenceDiagnostics.record(context, "mosque_geofence_ignored", "reason" to "outside_observation_window")
                    MosqueSilenceMonitor.reconcile(context)
                    return
                }
                val event = GeofencingEvent.fromIntent(intent)
                if (event == null) {
                    SilenceDiagnostics.record(context, "mosque_geofence_ignored", "reason" to "missing_event")
                    return
                }
                val location = event.triggeringLocation
                val circleIndices = event.triggeringGeofences.orEmpty().mapNotNull {
                    it.requestId.takeIf { id -> id.substringBeforeLast(':') == token }?.substringAfterLast(':')?.toIntOrNull()
                }
                SilenceDiagnostics.record(context, "mosque_geofence_received", "transition" to event.geofenceTransition,
                    "error_code" to event.errorCode.takeIf { event.hasError() }, "circle_indices" to JSONArray(circleIndices),
                    "latitude" to location?.latitude, "longitude" to location?.longitude,
                    "fix_time_ms" to location?.time, "fix_elapsed_ms" to location?.elapsedRealtimeNanos?.div(1_000_000L),
                    "accuracy_m" to location?.takeIf { it.hasAccuracy() }?.accuracy?.toDouble())
                if (event.hasError()) {
                    MosqueObservationService.wakeCirclesLost(context, token)
                    return
                }
                // ENTER, EXIT and DWELL all request fresh, window-gated evidence. EXIT never clears DND.
                MosqueSilenceMonitor.reconcile(context, canStart = true, transition = event.geofenceTransition) {
                    geofence(event)
                }
            }
        }
    }
}
