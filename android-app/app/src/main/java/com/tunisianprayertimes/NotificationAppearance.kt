package com.tunisianprayertimes

import android.app.Notification
import android.content.Context
import androidx.annotation.ColorInt
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.toArgb
import androidx.core.app.NotificationCompat
import com.tunisianprayertimes.ui.appPalette

internal fun NotificationCompat.Builder.setNotificationAppearance(
    context: Context,
    @DrawableRes icon: Int,
): NotificationCompat.Builder = setColor(context.notificationAccent()).setSmallIcon(icon)

internal fun Notification.Builder.setNotificationAppearance(
    context: Context,
    @DrawableRes icon: Int,
): Notification.Builder = setColor(context.notificationAccent()).setSmallIcon(icon)

/** The accent requested for notification cards. Android tints status-bar icons separately. */
@ColorInt
private fun Context.notificationAccent(): Int = LauncherIcon.current(this).appPalette.accent.toArgb()
