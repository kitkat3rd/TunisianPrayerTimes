package com.tunisianprayertimes

import com.tunisianprayertimes.RamadanOverrideChecker.RamadanOverride
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HistoricalCalendarTest {
    private enum class Event(val month: Int, val day: Int) {
        RAMADAN(9, 1), EID_FITR(10, 1), EID_ADHA(12, 10)
    }

    private data class Observation(val year: Int, val event: Event, val date: LocalDate)

    private fun observations(): List<Observation> {
        val input = checkNotNull(javaClass.getResourceAsStream("/islamic-calendar/tunisia-observed-1430-1447.tsv"))
        return input.bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.filterNot { it.startsWith('#') }.drop(1).map { line ->
                val (year, event, date) = line.split('\t')
                Observation(year.toInt(), Event.valueOf(event), LocalDate.parse(date))
            }.toList()
        }
    }

    @Test
    fun forecastsUseOnlyEarlierAnnouncementsAndKeepLunarMonthsContinuous() {
        val observations = observations()
        assertEquals(52, observations.size)
        assertEquals(52, observations.distinctBy { it.year to it.event }.size)
        assertTrue(observations.zipWithNext().all { (a, b) -> a.date < b.date }, "Replay must be chronological")

        val known = mutableMapOf<Int, RamadanOverride>()
        var calendar = TunisianHijriCalendar()
        val misses = mutableListOf<String>()
        for ((year, event, observed) in observations) {
            val month = calendar.month(year, event.month)
            assertTrue(month.isEstimated, "$year $event leaked into its own forecast")
            val predicted = month.start.plusDays(event.day - 1L)
            if (predicted != observed) misses += "$year $event predicted $predicted, observed $observed"
            assertTrue(observed in calendar.eventDates(year, event.month), "$year $event omitted $observed from its planning dates")

            val previous = known[year] ?: RamadanOverride(year, null, null, null)
            known[year] = when (event) {
                Event.RAMADAN -> previous.copy(ramadanStart = observed)
                Event.EID_FITR -> previous.copy(eidFitrDate = observed)
                Event.EID_ADHA -> previous.copy(eidAdhaDate = observed)
            }
            calendar = TunisianHijriCalendar(known)
            val confirmed = calendar.month(year, event.month)
            assertFalse(confirmed.isEstimated, "$year $event was dropped")
            assertEquals(observed, confirmed.start.plusDays(event.day - 1L))

            var nextStart = calendar.month(year, 1).start
            for (number in 1..12) {
                val resolved = calendar.month(year, number)
                assertEquals(nextStart, resolved.start, "Gap or overlap at $year/$number after $event")
                assertTrue(resolved.lengthOfMonth in 29..30, "$year/$number has ${resolved.lengthOfMonth} days")
                nextStart = resolved.endExclusive
            }
            assertEquals(nextStart, calendar.month(year + 1, 1).start)
        }
        // Plain Umm al-Qura matches 44 dates in this sample. Six more misses reveal the old carry rule.
        val correct = observations.size - misses.size
        assertTrue(correct >= 44, "$correct of ${observations.size} correct\n${misses.joinToString("\n")}")
    }
}
