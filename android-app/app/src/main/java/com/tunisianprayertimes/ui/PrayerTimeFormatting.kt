package com.tunisianprayertimes.ui

import android.content.Context
import com.tunisianprayertimes.Prayer
import com.tunisianprayertimes.R
import com.tunisianprayertimes.wake.displayName
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

internal fun prayerName(context: Context, prayer: Prayer, estimatedEid: Boolean = false): String {
    val name = prayer.displayName(context)
    return if (estimatedEid) context.getString(R.string.timetable_eid_estimated, name) else name
}

internal fun formatCountdownRemaining(targetAtMillis: Long, currentTimeMillis: Long): String {
    val remainingMillis = (targetAtMillis - currentTimeMillis).coerceAtLeast(0L)
    if (remainingMillis < 60_000L) {
        val remainingSeconds = ((remainingMillis + 999L) / 1_000L)
            .coerceAtLeast(0L)
            .toInt()
        return "${remainingSeconds}\u00a0ث"
    }

    val remainingMinutes = ((remainingMillis + 59_999L) / 60_000L)
        .coerceAtLeast(1L)
        .toInt()
    return formatDurationText(remainingMinutes)
}

internal fun formatDurationText(totalMinutes: Int): String {
    val h = totalMinutes / 60
    val m = totalMinutes % 60
    return when {
        h > 0 && m > 0 -> "${h}\u00a0س و\u00a0${m}\u00a0د"
        h > 0 -> "${h}\u00a0س"
        else -> "${m}\u00a0د"
    }
}

internal fun formatWakeAlarmDate(timeInMillis: Long): String {
    val formatter = SimpleDateFormat("EEE d MMM", Locale.forLanguageTag("ar-TN-u-nu-latn"))
    return formatter.format(Date(timeInMillis))
}

/** «06:05»: a 24-hour clock with the digits 0-9, whatever the phone's locale. */
internal fun formatClock(hour: Int, minute: Int): String = String.format(Locale.ROOT, "%02d:%02d", hour, minute)

/** [targetTimeInMillis] on the phone's clock, written as [formatClock] writes it. */
internal fun formatPhoneClock(targetTimeInMillis: Long): String {
    val calendar = Calendar.getInstance().apply { timeInMillis = targetTimeInMillis }
    return formatClock(calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE))
}

/** Keeps numbers, signs and slashes left to right inside Arabic text. */
internal fun ltr(value: String): String = "⁦$value⁩"
