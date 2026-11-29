package com.tunisianprayertimes

import java.time.Instant
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PollingDecisionTest {
    private fun watching(calendar: TunisianHijriCalendar, day: String, year: Int = 1447): Boolean =
        RamadanOverrideChecker.isInAnnouncementWindow(calendar, year, LocalDate.parse(day))

    @Test
    fun downloaderUsesTheVersionedSignedYear() {
        assertEquals(
            "https://kitkat3rd.github.io/TunisianPrayerTimes/data/official-islamic-dates/v2/1447.json",
            RamadanOverrideChecker.officialDatesUrlForTest(1447),
        )
    }

    @Test
    fun estimateAloneCoversBothPossibleStartDatesAndTheFollowingDay() {
        val calendar = TunisianHijriCalendar()
        // Umm al-Qura starts on February 18, 2026. A late national start remains possible.
        assertFalse(watching(calendar, "2026-02-14"))
        assertTrue(watching(calendar, "2026-02-15"))
        assertTrue(watching(calendar, "2026-02-20"))
        assertFalse(watching(calendar, "2026-02-21"))
        assertFalse(watching(calendar, "2026-02-18", year = 1448))
    }

    @Test
    fun allThreeConfirmedDecisionsRemainOpenForCorrectionsUntilTheFollowingDay() {
        val complete = RamadanOverrideChecker.RamadanOverride(
            1447, LocalDate.parse("2026-02-19"), LocalDate.parse("2026-03-20"), LocalDate.parse("2026-05-27"),
        )
        val calendar = TunisianHijriCalendar(mapOf(1447 to complete))
        for (date in listOf("2026-02-16", "2026-02-19", "2026-02-20",
                "2026-03-17", "2026-03-20", "2026-03-21",
                "2026-05-15", "2026-05-18", "2026-05-27", "2026-05-28")) {
            assertTrue(watching(calendar, date), date)
        }
        for (date in listOf("2026-02-15", "2026-02-21", "2026-03-16", "2026-03-22", "2026-05-14", "2026-05-29")) {
            assertFalse(watching(calendar, date), date)
        }
    }

    @Test
    fun aLateRamadanMovesTheFitrWatchToTheFeasibleDates() {
        val calendar = TunisianHijriCalendar(mapOf(1448 to RamadanOverrideChecker.RamadanOverride(
            1448, LocalDate.parse("2027-02-09"), null, null,
        )))
        assertFalse(watching(calendar, "2027-03-06", year = 1448))
        assertTrue(watching(calendar, "2027-03-07", year = 1448))
        assertTrue(watching(calendar, "2027-03-12", year = 1448))
        assertFalse(watching(calendar, "2027-03-13", year = 1448))
    }

    @Test
    fun aColdAppChecksAfterTheWindowAndSharesFailureBackoffWithTheCalendar() {
        val requests = mutableListOf<Int>()
        val env = OfficialDateTestEnvironment(fetchYear = { year -> requests += year; null })
        try {
            RamadanOverrideChecker.testDateOverride = LocalDate.parse("2026-04-05")
            assertFalse(RamadanOverrideChecker.isInAnnouncementWindow())
            assertFalse(RamadanOverrideChecker.refreshIfDue())
            assertFalse(OfficialIslamicDates.loadYear(1447))
            assertEquals(listOf(1447), requests)
            assertTrue(OfficialIslamicDates.loadYear(1448))
            assertEquals(listOf(1447), requests)
        } finally {
            env.close()
        }
    }

    @Test
    fun correctedAppInstantAndTunisMidnightControlTheActiveWindow() {
        val env = OfficialDateTestEnvironment()
        val oldClock = RamadanOverrideChecker.instantProvider
        val oldDate = RamadanOverrideChecker.todayProvider
        try {
            RamadanOverrideChecker.testDateOverride = null
            RamadanOverrideChecker.todayProvider = { null }
            RamadanOverrideChecker.instantProvider = { Instant.parse("2026-02-14T22:59:59Z") }
            assertFalse(RamadanOverrideChecker.isInAnnouncementWindow())
            RamadanOverrideChecker.instantProvider = { Instant.parse("2026-02-14T23:00:00Z") }
            assertEquals(LocalDate.parse("2026-02-15"), RamadanOverrideChecker.today())
            assertTrue(RamadanOverrideChecker.isInAnnouncementWindow())
        } finally {
            RamadanOverrideChecker.instantProvider = oldClock
            RamadanOverrideChecker.todayProvider = oldDate
            env.close()
        }
    }
}
