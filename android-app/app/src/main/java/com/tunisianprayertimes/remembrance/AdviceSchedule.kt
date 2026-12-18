package com.tunisianprayertimes.remembrance

import com.tunisianprayertimes.remembrance.DeathReminder.Frequency
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.SplittableRandom
import org.json.JSONArray
import org.json.JSONObject

/** The days and the distribution within each day are independent. A null window follows the sun. */
internal data class AdviceSchedule(
    val days: Days,
    val timing: Timing = Timing.Spread(1),
    val window: Window? = null,
) {
    sealed interface Days {
        data class Every(val period: Int = 1, val anchor: Long = 0) : Days {
            init { require(period in 1..365) }
        }
        data class Weekdays(val selected: Set<DayOfWeek>) : Days {
            init { require(selected.isNotEmpty()) }
        }
        data class Weekly(val count: Int) : Days {
            init { require(count in 1..6) }
        }
        data class Monthly(val day: Int) : Days {
            init { require(day in 1..31) }
        }
    }

    sealed interface Timing {
        data class Spread(val count: Int) : Timing {
            init { require(count in 1..24) }
        }
        data class Interval(val minutes: Int) : Timing {
            init { require(minutes in 15..1440) }
        }
        data class Fixed(val minutes: List<Int>) : Timing {
            init {
                require(minutes.isNotEmpty() && minutes.all { it in 0..1439 })
                require(minutes.zipWithNext().all { (a, b) -> a < b })
            }
        }
    }

    data class Window(val start: Int, val end: Int) {
        init { require(start in 0..1439 && end in (start + 1)..1440) }
    }

    init { require(timing !is Timing.Fixed || window == null) }

    /** Custom daylight intervals run from the previous delivery. */
    val usesRollingInterval: Boolean get() = timing is Timing.Interval && window == null

    /** A chosen start stays fixed, even when prayer or reading delays an individual reminder. */
    val clockTimes: Iterable<Int>? get() = when (timing) {
        is Timing.Fixed -> timing.minutes
        is Timing.Interval -> window?.let { it.start until it.end step timing.minutes }
        is Timing.Spread -> null
    }

    fun includes(day: LocalDate, salt: Long): Boolean = when (days) {
        is Days.Every -> Math.floorMod(day.toEpochDay() - days.anchor, days.period.toLong()) == 0L
        is Days.Weekdays -> day.dayOfWeek in days.selected
        is Days.Weekly -> weeklyDay(day, days.count, salt)
        is Days.Monthly -> day.dayOfMonth == minOf(days.day, day.lengthOfMonth())
    }

    /** Keep the existing one-, two- and three-day draws. Four to six choose the days to leave out. */
    private fun weeklyDay(day: LocalDate, count: Int, salt: Long): Boolean {
        if (count > 3) return !weeklyDay(day, 7 - count, salt)
        val week = Math.floorDiv(day.toEpochDay() + 3, 7L) // Monday starts the week.
        val weekday = day.dayOfWeek.value - 1
        val draw = draw(salt, week, WEEK_STREAM)
        val first = draw.nextInt(7)
        if (weekday == first) return true
        if (count == 1) return false
        if (count == 3) return weekday == (first + 2) % 7 || weekday == (first + 4) % 7
        return weekday == (first + 2 + draw.nextInt(4)) % 7
    }

    /** One preference holds a whole valid schedule, never a partially edited combination. */
    fun encode(): String = JSONObject().apply {
        when (days) {
            is Days.Every -> put("every", days.period).put("anchor", days.anchor)
            is Days.Weekdays -> put("weekdays", JSONArray(days.selected.map { it.value }.sorted()))
            is Days.Weekly -> put("weekly", days.count)
            is Days.Monthly -> put("monthly", days.day)
        }
        when (timing) {
            is Timing.Spread -> put("count", timing.count)
            is Timing.Interval -> put("interval", timing.minutes)
            is Timing.Fixed -> put("times", JSONArray(timing.minutes))
        }
        if (window != null) put("start", window.start).put("end", window.end)
    }.toString()

    companion object {
        private const val WEEK_STREAM = 0x5745454BL
        private const val MINUTE_STREAM = 0x4D494E55L
        private const val CADENCE_STREAM = 0x43414445L

        private fun draw(salt: Long, index: Long, stream: Long) =
            SplittableRandom(salt xor (index * -7046029254386353131L) xor (stream * 0x2545F4914F6CDD1DL))

        fun minuteDraw(salt: Long, day: LocalDate) = draw(salt, day.toEpochDay(), MINUTE_STREAM)

        /** Upgrading, or opening the editor, must not move any existing reader's days. */
        fun preset(frequency: Frequency, salt: Long): AdviceSchedule {
            fun every(period: Int) = Days.Every(period, draw(salt, period.toLong(), CADENCE_STREAM).nextInt(period).toLong())
            val days = when (frequency) {
                Frequency.DAILY -> Days.Every()
                Frequency.EVERY_OTHER_DAY -> every(2)
                Frequency.FORTNIGHTLY -> every(14)
                Frequency.MONTHLY -> Days.Monthly(draw(salt, 0L, CADENCE_STREAM).nextInt(1, 29))
                Frequency.WEEKLY -> Days.Weekly(1)
                Frequency.TWICE -> Days.Weekly(2)
                Frequency.THREE_TIMES -> Days.Weekly(3)
            }
            return AdviceSchedule(days)
        }

        fun decode(encoded: String): AdviceSchedule {
            val json = JSONObject(encoded)
            fun list(key: String) = json.getJSONArray(key).let { values -> List(values.length()) { values.getInt(it) } }
            val days = when {
                json.has("weekdays") -> Days.Weekdays(list("weekdays").map(DayOfWeek::of).toSet())
                json.has("weekly") -> Days.Weekly(json.getInt("weekly"))
                json.has("monthly") -> Days.Monthly(json.getInt("monthly"))
                else -> Days.Every(json.getInt("every"), json.getLong("anchor"))
            }
            val timing = when {
                json.has("times") -> Timing.Fixed(list("times"))
                json.has("interval") -> Timing.Interval(json.getInt("interval"))
                else -> Timing.Spread(json.getInt("count"))
            }
            val window = if (json.has("start")) Window(json.getInt("start"), json.getInt("end")) else null
            return AdviceSchedule(days, timing, window)
        }
    }
}
