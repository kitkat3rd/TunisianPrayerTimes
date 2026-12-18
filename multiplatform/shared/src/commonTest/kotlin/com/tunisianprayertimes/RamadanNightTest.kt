package com.tunisianprayertimes

import com.tunisianprayertimes.RamadanOverrideChecker.RamadanOverride
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class RamadanNightTest {
    private fun calendar(year: Int, ramadan: String?, fitr: String?) = TunisianHijriCalendar(
        mapOf(year to RamadanOverride(year, ramadan?.let(LocalDate::parse), fitr?.let(LocalDate::parse), null)),
    )

    private fun assertNight(status: RamadanNight, evening: String, calendar: TunisianHijriCalendar) {
        val civilDay = LocalDate.parse(evening)
        assertEquals(status, RamadanNight.of(civilDay, calendar))
        assertEquals(status, IslamicDays.of(civilDay.plusDays(1), calendar).precedingRamadanNight)
    }

    @Test
    fun theFirstIshaPrecedesTheFirstFastAndTheLastIshaPrecedesTheLastFast() {
        val dates = calendar(1447, "2026-02-19", "2026-03-20")
        assertNight(RamadanNight.ORDINARY, "2026-02-17", dates)
        assertNight(RamadanNight.CONFIRMED, "2026-02-18", dates)
        assertNight(RamadanNight.CONFIRMED, "2026-03-18", dates)
        assertNight(RamadanNight.ORDINARY, "2026-03-19", dates)
        assertNight(RamadanNight.ORDINARY, "2026-03-20", dates)
    }

    @Test
    fun possibleThirtiethNightKeepsRamadanUntilEidIsKnown() {
        val pending = calendar(1448, "2027-02-09", null)
        assertNight(RamadanNight.CONFIRMED, "2027-03-08", pending)
        assertNight(RamadanNight.ESTIMATED, "2027-03-09", pending)
        assertNight(RamadanNight.ORDINARY, "2027-03-10", pending)

        val short = calendar(1448, "2027-02-09", "2027-03-10")
        val long = calendar(1448, "2027-02-09", "2027-03-11")
        assertNight(RamadanNight.ORDINARY, "2027-03-09", short)
        assertNight(RamadanNight.CONFIRMED, "2027-03-09", long)
        assertNight(RamadanNight.ORDINARY, "2027-03-10", long)
    }

    @Test
    fun estimatedStartKeepsItsUncertaintyAndConfirmedEidEndsTheNights() {
        val unknown = TunisianHijriCalendar()
        assertNight(RamadanNight.ESTIMATED, "2026-02-17", unknown)
        assertNight(RamadanNight.ESTIMATED, "2026-03-19", unknown)
        assertNight(RamadanNight.ORDINARY, "2026-03-20", unknown)

        val eidOnly = calendar(1447, null, "2026-03-20")
        assertNight(RamadanNight.ESTIMATED, "2026-03-18", eidOnly)
        assertNight(RamadanNight.ORDINARY, "2026-03-19", eidOnly)
    }

    @Test
    fun aMosqueDateControlsItsOwnLastNight() {
        val dates = TunisianHijriCalendar(
            mapOf(1447 to RamadanOverride(1447, LocalDate.parse("2026-02-19"), LocalDate.parse("2026-03-20"), null)),
            mapOf(1447 to ManualIslamicDates(eidFitr = LocalDate.parse("2026-03-21"))),
        )
        assertNight(RamadanNight.CONFIRMED, "2026-03-19", dates)
        assertNight(RamadanNight.ORDINARY, "2026-03-20", dates)
    }

    @Test
    fun nightsOutsideCalendarRangeAreOrdinary() {
        val dates = TunisianHijriCalendar()
        assertEquals(RamadanNight.ORDINARY, RamadanNight.of(LocalDate.MIN, dates))
        assertEquals(RamadanNight.ORDINARY, RamadanNight.of(dates.supportedLast, dates))
        assertEquals(RamadanNight.ORDINARY, RamadanNight.of(LocalDate.MAX, dates))
    }
}
