package com.tunisianprayertimes.wake

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class WakeAlarmRepairReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_REPAIR) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (WakeAlarmScheduler.hasEnabledWakeAlarms(context)) {
                    WakeAlarmScheduler.scheduleAll(context)
                } else {
                    WakeAlarmScheduler.cancelAll(context)
                }
            } catch (error: Exception) {
                Log.w(TAG, "Failed to repair wake alarm schedule", error)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_REPAIR = "com.tunisianprayertimes.wake.ACTION_REPAIR"
        private const val TAG = "WakeAlarmRepairReceiver"
    }
}
