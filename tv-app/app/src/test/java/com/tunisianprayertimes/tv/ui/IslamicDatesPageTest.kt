package com.tunisianprayertimes.tv.ui

import com.tunisianprayertimes.DateSource
import com.tunisianprayertimes.EventDate
import com.tunisianprayertimes.TunisianHijriCalendar
import com.tunisianprayertimes.YearDates
import com.tunisianprayertimes.mosque.MosqueSettingsFile.DateEvent
import com.tunisianprayertimes.tv.ui.kiosk.HealthLevel
import com.tunisianprayertimes.tv.ui.settings.EstimatedDates
import com.tunisianprayertimes.tv.ui.settings.stepDate
import com.tunisianprayertimes.tv.ui.settings.dateLabel
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IslamicDatesPageTest {
    private val ramadan = LocalDate.of(2027, 2, 8)
    private val fitr = LocalDate.of(2027, 3, 9)
    private val adha = LocalDate.of(2027, 5, 16)
    private fun estimate(date: LocalDate) = EventDate(date, DateSource.ESTIMATE, date, announced = false)
    private val year = YearDates(1448, estimate(ramadan), estimate(fitr), estimate(adha))
    private val noneDismissed = { _: Int, _: DateEvent, _: LocalDate -> false }

    @Test
    fun steppingChangesOnlyTheChosenDayWithinTheAllowedRange() {
        assertEquals(fitr.plusDays(1), stepDate(fitr, fitr, 1))
        assertEquals(fitr, stepDate(fitr.minusDays(1), fitr, 1))
        assertEquals(fitr.minusDays(3), stepDate(fitr.minusDays(3), fitr, -1))
        assertEquals(fitr.plusDays(3), stepDate(fitr.plusDays(3), fitr, 1))
        // An imported date outside the local range can still be moved toward it.
        assertEquals(fitr.plusDays(4), stepDate(fitr.plusDays(5), fitr, -1))
        assertEquals(fitr.plusDays(5), stepDate(fitr.plusDays(5), fitr, 1))
    }

    @Test
    fun missingEventProducesAnAdminReminderInTheNationalWatchWindow() {
        val watch = year.eidFitr.watchWindow
        for (day in listOf(watch.start, fitr, watch.endInclusive)) {
            val notice = EstimatedDates.notices(day, year, noneDismissed).single()
            assertEquals(DateEvent.EID_FITR, notice.event)
            assertEquals(HealthLevel.WARNING, notice.healthRow.level)
            assertTrue(notice.wallMark.contains(TvStrings.EID_FITR))
        }
        assertTrue(EstimatedDates.notices(watch.start.minusDays(1), year, noneDismissed).isEmpty())
        assertTrue(EstimatedDates.notices(watch.endInclusive.plusDays(1), year, noneDismissed).isEmpty())
    }

    @Test
    fun adhaReminderCoversTheAnnouncementOfTheFirstOfDhulHijja() {
        val window = TunisianHijriCalendar().announcementWindow(1448, 12)
        val dates = year.copy(eidAdha = year.eidAdha.copy(watchWindow = window))
        val notice = EstimatedDates.notices(dates.eidAdha.date.minusDays(10), dates, noneDismissed).single()
        assertEquals(DateEvent.EID_ADHA, notice.event)
    }

    @Test
    fun dismissalOnlyHidesTheExactPendingDate() {
        val dismissed = { hijriYear: Int, event: DateEvent, date: LocalDate ->
            hijriYear == 1448 && event == DateEvent.EID_FITR && date == fitr
        }
        assertTrue(EstimatedDates.notices(fitr, year, dismissed).isEmpty())
        assertEquals(DateSource.ESTIMATE, year.eidFitr.source)
        val changed = year.copy(eidFitr = estimate(fitr.plusDays(1)))
        assertEquals(fitr.plusDays(1), EstimatedDates.notices(fitr, changed, dismissed).single().value.date)
        assertEquals(DateEvent.RAMADAN_START, EstimatedDates.notices(ramadan, year, dismissed).single().event)
        val announced = changed.copy(eidFitr = EventDate(fitr.plusDays(1), DateSource.OFFICIAL, fitr.plusDays(1), true))
        assertTrue(EstimatedDates.notices(fitr, announced, dismissed).isEmpty())
    }

    @Test
    fun theDateShownIncludesOnlyTheRemainingPossibleDays() {
        val earliest = LocalDate.of(2027, 3, 10)
        val latest = earliest.plusDays(1)
        assertEquals("10 أو 11 مارس 2027", dateLabel(estimate(earliest).copy(candidateDates = earliest..latest)))
        assertEquals(TvStrings.gregorianDate(latest), dateLabel(EventDate(latest, DateSource.OFFICIAL, latest, true)))
    }

    @Test
    fun aLocalChoiceKeepsItsDateAndShowsTheNationalDifferenceEvenAfterDismissal() {
        val sameDay = EventDate(fitr, DateSource.MANUAL, fitr, announced = true)
        assertTrue(EstimatedDates.notices(fitr, year.copy(eidFitr = sameDay), noneDismissed).isEmpty())
        val different = sameDay.copy(withoutManual = fitr.plusDays(1))
        val notice = EstimatedDates.notices(fitr, year.copy(eidFitr = different)) { _, _, _ -> true }.single()
        assertEquals(fitr, notice.value.date)
        assertTrue(notice.wallMark.contains(TvStrings.EID_FITR))
        assertTrue(notice.healthRow.text.contains(TvStrings.gregorianDate(fitr)))
        assertTrue(notice.healthRow.text.contains(TvStrings.gregorianDate(fitr.plusDays(1))))
    }
}
