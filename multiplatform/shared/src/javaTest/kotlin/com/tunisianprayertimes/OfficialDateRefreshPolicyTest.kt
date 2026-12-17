package com.tunisianprayertimes

import com.tunisianprayertimes.OfficialDateRefreshPolicy.Status
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals

class OfficialDateRefreshPolicyTest {
    private var now = 1_800_000_000_000L
    private val saved = mutableMapOf<Int, String>()

    private fun restart() = OfficialDateRefreshPolicy(
        nowMillis = { now }, readAttempt = saved::get, writeAttempt = { year, value -> saved[year] = value },
    )

    @Test
    fun aConfirmedYearIsRecheckedHourlyDuringTheWatchAndDailyAfterIt() {
        val policy = restart()
        assertEquals(Status.DUE, policy.status(1448, true))
        policy.finished(1448, true)
        now += TimeUnit.HOURS.toMillis(1) - 1
        assertEquals(Status.FRESH, restart().status(1448, true))
        now++
        assertEquals(Status.DUE, policy.status(1448, true))
        assertEquals(Status.FRESH, policy.status(1448, false))
        now += TimeUnit.HOURS.toMillis(23)
        assertEquals(Status.DUE, restart().status(1448, false))
    }

    @Test
    fun missingYearBacksOffAcrossRestartsAndBecomesDueAtTheStartOfTheWatch() {
        repeat(3) { restart().finished(1448, false) }
        now += TimeUnit.HOURS.toMillis(1) - 1
        assertEquals(Status.BACKOFF, restart().status(1448, true))
        now++
        assertEquals(Status.DUE, restart().status(1448, true))
        assertEquals(Status.BACKOFF, restart().status(1448, false))
        now += TimeUnit.HOURS.toMillis(23)
        assertEquals(Status.DUE, restart().status(1448, false))
        assertEquals(Status.DUE, restart().status(1447, false))
    }

    @Test
    fun delaysIncreaseOnlyForConsecutiveFailures() {
        val policy = restart()
        for (minutes in listOf(15L, 30L, 60L, 60L)) {
            policy.finished(1447, false)
            now += TimeUnit.MINUTES.toMillis(minutes) - 1
            assertEquals(Status.BACKOFF, policy.status(1447, true))
            now++
            assertEquals(Status.DUE, restart().status(1447, true))
        }
        policy.finished(1447, true)
        now += TimeUnit.HOURS.toMillis(1)
        policy.finished(1447, false)
        now += TimeUnit.MINUTES.toMillis(15)
        assertEquals(Status.DUE, policy.status(1447, true))
    }

    @Test
    fun invalidAttemptOrClockCorrectionCannotSuppressNextCheck() {
        for (value in listOf("invalid", "bad,1", "123,-1", "123,4", "-1,0")) {
            saved[1447] = value
            assertEquals(Status.DUE, restart().status(1447, true), value)
        }
        val policy = restart()
        policy.finished(1447, true)
        now--
        assertEquals(Status.DUE, policy.status(1447, false))
    }
}
