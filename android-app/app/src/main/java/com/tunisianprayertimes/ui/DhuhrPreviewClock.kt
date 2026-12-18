package com.tunisianprayertimes.ui

import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ClockFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)

/** A single illustrative interval for all onboarding scenes, independent of saved prayer rules. */
internal object DhuhrExample {
    const val START = 12 * 60 + 45
    const val PRAYER_START = 13 * 60
    const val PRAYER_END = 13 * 60 + 7
    const val EXIT = 13 * 60 + 8
    const val END = 13 * 60 + 15
    const val DURATION = END - START
    fun isActive(minutes: Float) = minutes >= START && minutes < END

    fun timeText(minute: Int): String = ClockFormat.format(LocalTime.ofSecondOfDay(minute * 60L))

    val startText = timeText(START)
    val endText = timeText(END)
    val range = "$startText – $endText"
}
