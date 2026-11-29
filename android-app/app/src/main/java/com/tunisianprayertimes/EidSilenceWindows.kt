package com.tunisianprayertimes

import android.content.Context
import com.tunisianprayertimes.engine.PrayerDay
import com.tunisianprayertimes.engine.TimeEvent
import com.tunisianprayertimes.place.PrayerPlace
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/** The timetable can show possible Eid dates. Automatic silence needs a decision for that date. */
internal object EidSilenceWindows {
    val prayers = listOf(Prayer.AID_FITR, Prayer.AID_ADHA)

    private fun YearDates.event(prayer: Prayer): EventDate = when (prayer) {
        Prayer.AID_FITR -> eidFitr
        Prayer.AID_ADHA -> eidAdha
        else -> error("Expected an Eid prayer")
    }

    private fun dates(day: LocalDate) = IslamicDays.yearDates(IslamicDays.hijriYearOf(day))

    fun dateSource(prayer: Prayer, day: LocalDate): DateSource? {
        if (prayer !in prayers) return null
        val event = dates(day).event(prayer)
        return event.source.takeIf { day in event.candidateDates }
    }

    fun isChosen(context: Context, prayer: Prayer, day: LocalDate): Boolean =
        prayer in prayers && PrefsManager.eidSilenceChoice(context, prayer, IslamicDays.hijriYearOf(day)) == day

    /** A new choice replaces the earlier day for this Eid only. A stale tap cannot move an announced prayer. */
    suspend fun setChosen(context: Context, prayer: Prayer, day: LocalDate, chosen: Boolean): Boolean =
        withContext(NonCancellable + ScheduleRefreshCoordinator.scheduling) {
            if (dateSource(prayer, day) != DateSource.ESTIMATE) return@withContext true
            val year = IslamicDays.hijriYearOf(day)
            val previous = PrefsManager.eidSilenceChoice(context, prayer, year)
            if ((previous == day) == chosen) return@withContext true
            if (!PrefsManager.setEidSilenceChoice(context, prayer, year, day.takeIf { chosen })) return@withContext false
            if (previous != null) ActivePrayerDates.clear(context, prayer, previous)
            SilenceScheduler.onOfficialDatesChanged(context)
            ScheduleRefreshCoordinator.syncWake(context)
            true
        }

    /** All possible days, including the alternative, for browsing and choosing a date in the timetable. */
    fun eidPrayers(context: Context, place: PrayerPlace, date: LocalDate, day: PrayerDay?) =
        occurrences(context, place, date, day) { _, event, _ -> date in event.candidateDates }

    /** One countdown per Eid. Prefer the day the user chose while offline. */
    fun nextPrayers(context: Context, place: PrayerPlace, date: LocalDate, day: PrayerDay?) =
        occurrences(context, place, date, day) { prayer, event, year ->
            val chosen = PrefsManager.eidSilenceChoice(context, prayer, year)
            date == (chosen?.takeIf { it in event.candidateDates } ?: event.date)
        }

    fun authorizedPrayers(context: Context, place: PrayerPlace, date: LocalDate, day: PrayerDay?) =
        occurrences(context, place, date, day) { prayer, event, year ->
            (date in event.candidateDates &&
                (event.source == DateSource.OFFICIAL || PrefsManager.eidSilenceChoice(context, prayer, year) == date)) ||
                ActivePrayerDates.startedEid(context, place, date, prayer)
        }

    private inline fun occurrences(
        context: Context, place: PrayerPlace, date: LocalDate, day: PrayerDay?,
        include: (Prayer, EventDate, Int) -> Boolean,
    ): List<Pair<Prayer, Instant>> {
        if (place !is PrayerPlace.Inm || day == null) return emptyList()
        val dates = dates(date)
        return prayers.mapNotNull { prayer ->
            val event = dates.event(prayer)
            if (include(prayer, event, dates.hijriYear)) {
                prayerTime(context, prayer, place, date, day)?.let { prayer to it }
            } else null
        }
    }

    /** Kept independent of the calendar so a correction cannot interrupt a prayer already in progress. */
    fun prayerTime(context: Context, prayer: Prayer, place: PrayerPlace, date: LocalDate, day: PrayerDay?): Instant? {
        if (place !is PrayerPlace.Inm || prayer !in prayers) return null
        val sunrise = day?.get(TimeEvent.SUNRISE)?.at ?: return null
        val (hour, minute) = if (prayer == Prayer.AID_FITR) {
            PrefsManager.getAidFitrTimeHour(context) to PrefsManager.getAidFitrTimeMinute(context)
        } else {
            PrefsManager.getAidAdhaTimeHour(context) to PrefsManager.getAidAdhaTimeMinute(context)
        }
        return if (hour in 0..23 && minute in 0..59) {
            ZonedDateTime.of(date, LocalTime.of(hour, minute), place.zone).toInstant()
        } else sunrise
    }
}
