package com.tunisianprayertimes

import android.app.PendingIntent
import org.robolectric.shadows.ShadowAlarmManager

/**
 * The PendingIntent a scheduled alarm sends. Robolectric deprecates the public field and offers no getter in its
 * place (4.14 to 4.18 at least), so the tests read it here, in one place.
 */
@Suppress("DEPRECATION")
internal val ShadowAlarmManager.ScheduledAlarm.pendingIntent: PendingIntent?
    get() = operation
