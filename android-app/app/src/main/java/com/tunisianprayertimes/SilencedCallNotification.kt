package com.tunisianprayertimes

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat

internal object SilencedCallNotification {
    const val CHANNEL_ID = "silenced_calls"

    fun postPending(context: Context) {
        if (!PrefsManager.consumeCallReceivedDuringSilence(context)) return
        if (NotificationAccess.issue(context, CHANNEL_ID) != null) return

        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.silenced_call_alert_title),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                setSound(null, null)
                vibrationPattern = longArrayOf(0, 300, 200, 300)
            },
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setNotificationAppearance(context, R.drawable.ic_silence_muted)
            .setContentTitle(context.getString(R.string.silenced_call_alert_message))
            .setLocalOnly(true)
            .build()

        try {
            manager.notify(CHANNEL_ID, 1, notification)
        } catch (_: SecurityException) {
            // Notification permission can change after the access check.
        }
    }
}
