package com.tunisianprayertimes

import com.tunisianprayertimes.platform.Preferences
import java.util.concurrent.TimeUnit

/** One throttle for the calendar, foreground refreshes and background work, keyed by Hijri year. */
internal class OfficialDateRefreshPolicy(
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val readAttempt: (Int) -> String? = { null },
    private val writeAttempt: (Int, String) -> Unit = { _, _ -> },
) {
    enum class Status { DUE, FRESH, BACKOFF }

    private data class Attempt(val time: Long, val failures: Int)

    private val attempts = mutableMapOf<Int, Attempt?>()

    @Synchronized
    fun status(year: Int, inWindow: Boolean): Status {
        val last = lastAttempt(year) ?: return Status.DUE
        val now = nowMillis()
        // A clock correction must never postpone a request until the clock catches up.
        if (now < last.time) return Status.DUE
        val interval = if (last.failures == 0) {
            if (inWindow) TimeUnit.HOURS.toMillis(1) else TimeUnit.DAYS.toMillis(1)
        } else {
            val firstRetry = if (inWindow) TimeUnit.MINUTES.toMillis(15) else TimeUnit.HOURS.toMillis(6)
            // One, two, then four times the initial interval (one hour or one day maximum).
            firstRetry * (1L shl (last.failures - 1))
        }
        if (now - last.time >= interval) return Status.DUE
        return if (last.failures == 0) Status.FRESH else Status.BACKOFF
    }

    @Synchronized
    fun finished(year: Int, success: Boolean) {
        val failures = if (success) 0 else ((lastAttempt(year)?.failures ?: 0) + 1).coerceAtMost(3)
        val attempt = Attempt(nowMillis(), failures)
        attempts[year] = attempt
        // Persistence is best effort. The process still backs off if preferences are unavailable.
        try {
            writeAttempt(year, "${attempt.time},${attempt.failures}")
        } catch (_: Exception) {
            // The calendar and the last verified date remain usable.
        }
    }

    private fun lastAttempt(year: Int): Attempt? {
        if (year in attempts) return attempts[year]
        val raw = try { readAttempt(year) } catch (_: Exception) { null }
        val parts = raw?.split(',', limit = 2)
        val time = parts?.getOrNull(0)?.toLongOrNull()
        val failures = parts?.getOrNull(1)?.toIntOrNull()
        val saved = if (time != null && time >= 0 && failures != null && failures in 0..3) {
            Attempt(time, failures)
        } else null
        attempts[year] = saved
        return saved
    }

    companion object {
        fun persistent() = OfficialDateRefreshPolicy(
            nowMillis = { RamadanOverrideChecker.nowInstant().toEpochMilli() },
            readAttempt = Preferences::getOfficialDateRefreshAttempt,
            writeAttempt = Preferences::setOfficialDateRefreshAttempt,
        )
    }
}
