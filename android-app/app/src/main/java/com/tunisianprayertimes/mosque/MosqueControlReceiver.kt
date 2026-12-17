package com.tunisianprayertimes.mosque

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.tunisianprayertimes.PrefsManager

/** Private PendingIntent receiver for the mosque rule's alarms and notification actions. */
class MosqueControlReceiver : BroadcastReceiver() {
    companion object {
        const val DEADLINE = "com.tunisianprayertimes.mosque.DEADLINE"
        const val RECHECK = "com.tunisianprayertimes.mosque.RECHECK"
        internal const val RECHECK_EDIT = "com.tunisianprayertimes.mosque.RECHECK_EDIT"
        const val MANUAL = "com.tunisianprayertimes.mosque.MANUAL"
        const val UNDO_MANUAL = "com.tunisianprayertimes.mosque.UNDO_MANUAL"
        const val SKIP = "com.tunisianprayertimes.mosque.SKIP"
    }
    override fun onReceive(context: Context, intent: Intent) {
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
        }
    }
}
