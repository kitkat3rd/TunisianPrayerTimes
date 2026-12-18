package com.tunisianprayertimes.wake

import android.content.Context
import com.tunisianprayertimes.OffsetDirection
import com.tunisianprayertimes.Prayer
import com.tunisianprayertimes.R
import com.tunisianprayertimes.WakeMainAlarmMode
import com.tunisianprayertimes.formatArabicMinutes
import java.util.Calendar
import java.util.Locale

internal fun Prayer.displayName(context: Context): String = when (this) {
    Prayer.FAJR -> context.getString(R.string.prayer_fajr)
    Prayer.DHUHR -> context.getString(R.string.prayer_dhuhr)
    Prayer.ASR -> context.getString(R.string.prayer_asr)
    Prayer.MAGHRIB -> context.getString(R.string.prayer_maghrib)
    Prayer.ISHA -> context.getString(R.string.prayer_isha)
    Prayer.JOMOAA -> context.getString(R.string.prayer_jomoaa)
    Prayer.AID_FITR -> context.getString(R.string.prayer_aid_fitr)
    Prayer.AID_ADHA -> context.getString(R.string.prayer_aid_adha)
}

internal fun formatWakeTime(hour: Int, minute: Int): String =
    String.format(Locale.getDefault(), "%02d:%02d", hour, minute)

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
    if (triggerAtMillis > 0L) {
        val trigger = Calendar.getInstance().apply { timeInMillis = triggerAtMillis }
        return formatWakeTime(trigger.get(Calendar.HOUR_OF_DAY), trigger.get(Calendar.MINUTE))
    }
    val offset = when (offsetDirection) {
        OffsetDirection.BEFORE -> -(offsetMinutes ?: 0)
        OffsetDirection.AFTER -> offsetMinutes ?: 0
        null -> 0
    }
    val minutes = (hour * 60 + minute + if (isSubAlarm) offset else 0).mod(24 * 60)
    return formatWakeTime(minutes / 60, minutes % 60)
}

internal fun WakeTriggerPayload.alertTypeLabel(context: Context): String = when {
    isSubAlarm && offsetMinutes != null && offsetDirection != null -> context.getString(
        R.string.wake_alarm_alert_subalarm_type,
        formatWakeOffset(context, offsetMinutes, offsetDirection),
    )

    isSubAlarm -> context.getString(R.string.wake_alarm_alert_subalarm_type_plain)
    else -> context.getString(R.string.wake_alarm_main_label)
}
