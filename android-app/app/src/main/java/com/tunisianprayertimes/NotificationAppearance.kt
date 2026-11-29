package com.tunisianprayertimes

import android.content.Context
import androidx.annotation.ColorInt
import androidx.compose.ui.graphics.toArgb
import com.tunisianprayertimes.ui.appPalette

/** The accent requested for notification cards. Android tints status-bar icons separately. */
@ColorInt
internal fun Context.notificationAccent(): Int = LauncherIcon.current(this).appPalette.accent.toArgb()
