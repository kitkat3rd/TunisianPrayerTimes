package com.tunisianprayertimes.wake

import android.app.Service
import androidx.core.app.NotificationCompat
import com.tunisianprayertimes.R
import com.tunisianprayertimes.setNotificationAppearance

/** Complete the foreground start before stopping a service that rejected an alarm. */
internal fun Service.acknowledgeRejectedAlarmStart(notificationId: Int, channelId: String) {
    val notification = NotificationCompat.Builder(this, channelId)
        .setNotificationAppearance(this, android.R.drawable.ic_lock_idle_alarm)
        .setContentTitle(getString(R.string.app_name))
        .setShowWhen(false)
        .setSilent(true)
        .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_DEFERRED)
        .build()
    startForeground(notificationId, notification)
}
