package com.tunisianprayertimes.wake

import android.content.Context
import androidx.annotation.StringRes
import com.tunisianprayertimes.OffsetDirection
import com.tunisianprayertimes.Prayer
import com.tunisianprayertimes.R
import com.tunisianprayertimes.WakeMainAlarmMode
import com.tunisianprayertimes.formatArabicMinutes
import com.tunisianprayertimes.ui.formatClock
import com.tunisianprayertimes.ui.formatPhoneClock

/** The prayer's name, the same in every screen and notification; in a composable, `stringResource(prayer.nameRes)`. */
@get:StringRes
internal val Prayer.nameRes: Int
    get() = when (this) {
        Prayer.FAJR -> R.string.prayer_fajr
        Prayer.DHUHR -> R.string.prayer_dhuhr
        Prayer.ASR -> R.string.prayer_asr
        Prayer.MAGHRIB -> R.string.prayer_maghrib
        Prayer.ISHA -> R.string.prayer_isha
        Prayer.JOMOAA -> R.string.prayer_jomoaa
        Prayer.AID_FITR -> R.string.prayer_aid_fitr
        Prayer.AID_ADHA -> R.string.prayer_aid_adha
    }

internal fun Prayer.displayName(context: Context): String = context.getString(nameRes)

internal fun formatWakeOffset(
    context: Context,
    minutes: Int,
    direction: OffsetDirection,
): String = context.getString(
    if (direction == OffsetDirection.BEFORE) {
        R.string.wake_alarm_offset_before
    } else {
        R.string.wake_alarm_offset_after
    },
    formatArabicMinutes(minutes),
)

internal fun WakeTriggerPayload.title(context: Context): String =
    when (mainAlarmMode) {
        WakeMainAlarmMode.FIXED_TIME -> context.getString(R.string.wake_alarm_title_fixed)
        WakeMainAlarmMode.FROM_NOW -> context.getString(R.string.wake_alarm_title_one_off)
        WakeMainAlarmMode.PRAYER_RELATIVE ->
        context.getString(R.string.wake_alarm_notification_title, effectivePrayer.displayName(context))
    }

internal fun WakeTriggerPayload.notificationTime(): String {
    // The payload's hour and minute refer to the parent alarm.
    if (triggerAtMillis > 0L) return formatPhoneClock(triggerAtMillis)
    val offset = when (offsetDirection) {
        OffsetDirection.BEFORE -> -(offsetMinutes ?: 0)
        OffsetDirection.AFTER -> offsetMinutes ?: 0
        null -> 0
    }
    val minutes = (hour * 60 + minute + if (isSubAlarm) offset else 0).mod(24 * 60)
    return formatClock(minutes / 60, minutes % 60)
}

internal fun WakeTriggerPayload.alertTypeLabel(context: Context): String = when {
    isSubAlarm && offsetMinutes != null && offsetDirection != null -> context.getString(
        R.string.wake_alarm_alert_subalarm_type,
        formatWakeOffset(context, offsetMinutes, offsetDirection),
    )

    isSubAlarm -> context.getString(R.string.wake_alarm_alert_subalarm_type_plain)
    else -> context.getString(R.string.wake_alarm_main_label)
}
