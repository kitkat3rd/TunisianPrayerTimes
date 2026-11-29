package com.tunisianprayertimes

import java.time.LocalDate

/** Whether the night beginning on a prayer location's civil evening falls in Ramadan. */
enum class RamadanNight {
    ORDINARY,
    ESTIMATED,
    CONFIRMED;

    companion object {
        fun of(evening: LocalDate, calendar: TunisianHijriCalendar = OfficialIslamicDates.calendar()): RamadanNight {
            if (evening < calendar.supportedFirst.minusDays(1) || evening >= calendar.supportedLast) return ORDINARY
            val followingDay = evening.plusDays(1)
            return beforeDay(followingDay, calendar.date(followingDay), calendar)
        }

        internal fun beforeDay(day: LocalDate, hijri: HijriCalendarDate, calendar: TunisianHijriCalendar): RamadanNight {
            if (hijri.month == 9) return if (hijri.isEstimated) ESTIMATED else CONFIRMED
            // An estimated first of Shawwal can still become the 30th fast.
            if (hijri.month == 10 && hijri.day == 1 && hijri.isEstimated &&
                day < calendar.eventDates(hijri.year, 10).endInclusive
            ) return ESTIMATED
            return ORDINARY
        }
    }
}
