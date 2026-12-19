package com.tunisianprayertimes

import com.tunisianprayertimes.RamadanOverrideChecker.RamadanOverride
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class AnnouncementWindowTest {
    @Test
    fun detectorAndDeviceUseTheSameEstimatesAndWatchDates() {
        val input = checkNotNull(javaClass.getResourceAsStream("/islamic-calendar/announcement-windows.tsv"))
        input.bufferedReader().useLines { lines ->
            lines.drop(1).forEach { line ->
                val row = line.split('\t')
                fun date(column: Int): LocalDate? = row[column].takeIf { it.isNotEmpty() }?.let(LocalDate::parse)
                val year = row[0].toInt()
                val month = when (row[4]) {
                    "ramadan_start" -> 9
                    "eid_fitr" -> 10
                    "eid_adha" -> 12
                    else -> error("Unknown event in fixture: ${row[4]}")
                }
                val record = RamadanOverride(year, date(1), date(2), date(3))
                val calendar = TunisianHijriCalendar(mapOf(year to record))
                val estimate = calendar.month(year, month).start.plusDays(if (month == 12) 9 else 0)
                assertEquals(date(5), estimate, line)
                assertEquals(date(6)!!..date(7)!!, calendar.eventDates(year, month), line)
                assertEquals(date(8)!!..date(9)!!, calendar.announcementWindow(year, month), line)
            }
        }
    }
}
