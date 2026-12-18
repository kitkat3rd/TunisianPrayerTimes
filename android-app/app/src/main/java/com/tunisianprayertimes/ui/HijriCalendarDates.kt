package com.tunisianprayertimes.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tunisianprayertimes.HijriCalendarDate
import com.tunisianprayertimes.HijriLabels
import com.tunisianprayertimes.OfficialIslamicDates
import com.tunisianprayertimes.TunisianHijriCalendar
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.chrono.HijrahDate
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.time.temporal.ChronoField
import java.util.Locale

internal val calendarLocale: Locale = Locale.forLanguageTag("ar-TN-u-nu-latn")

private val weekdayFormatter = DateTimeFormatter.ofPattern("EEEE", calendarLocale)
private val gregorianDayMonthFormatter = DateTimeFormatter.ofPattern("d MMMM", calendarLocale)
    .withDecimalStyle(DecimalStyle.STANDARD)
private val gregorianDateFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy 'م'", calendarLocale)
    .withDecimalStyle(DecimalStyle.STANDARD)

// Prayer data and day navigation use the device's local civil date, not a UTC date.
internal fun calendarLocalDate(timeMillis: Long): LocalDate =
    Instant.ofEpochMilli(timeMillis).atZone(ZoneId.systemDefault()).toLocalDate()

internal fun calendarDateMillis(date: LocalDate): Long =
    date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

// Tunisian month names ("ربيع الثاني", not CLDR's "ربيع الآخر"), shared with the TV app.
internal fun hijriMonthLabel(year: Int, month: Int): String = HijriLabels.monthLabel(year, month)

internal fun hijriDateLabel(date: HijriCalendarDate): String = HijriLabels.dateLabel(date)

internal fun withWeekday(date: LocalDate, label: String): String = "${weekdayFormatter.format(date)}، $label"

internal fun gregorianDateWithoutWeekday(date: LocalDate, includeYear: Boolean): String =
    (if (includeYear) gregorianDateFormatter else gregorianDayMonthFormatter).format(date)

internal fun gregorianDateLabel(date: LocalDate): String = withWeekday(date, gregorianDateWithoutWeekday(date, includeYear = true))

internal fun algorithmicHijriYear(date: LocalDate): Int = HijrahDate.from(date).get(ChronoField.YEAR)

@Composable
internal fun rememberTunisianHijriCalendar(): TunisianHijriCalendar {
    val overrides by OfficialIslamicDates.updates.collectAsStateWithLifecycle()
    return remember(overrides) { TunisianHijriCalendar(overrides) }
}
