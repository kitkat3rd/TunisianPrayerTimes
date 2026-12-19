package com.tunisianprayertimes

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.NetworkType
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class)
class OfficialDateRefreshWorkerTest {
    @Test fun backgroundAndForegroundChecksAreUniqueAndRequireNetwork() = runBlocking(Dispatchers.IO) {
        val app = ApplicationProvider.getApplicationContext<Application>()
        WorkManagerTestInitHelper.initializeTestWorkManager(app, Configuration.Builder().build())
        val work = WorkManager.getInstance(app)
        fun active(name: String) = work.getWorkInfosForUniqueWork(name).get(5, TimeUnit.SECONDS)
            .single { !it.state.isFinished }

        repeat(2) {
            OfficialDateRefreshWorker.ensurePeriodic(app)
            OfficialDateRefreshWorker.request(app)
        }
        val regular = active(OfficialDateRefreshWorker.PERIODIC_NAME)
        assertEquals(TimeUnit.DAYS.toMillis(1), regular.periodicityInfo?.repeatIntervalMillis)
        assertEquals(NetworkType.CONNECTED, regular.constraints.requiredNetworkType)
        assertEquals(NetworkType.CONNECTED, active(OfficialDateRefreshWorker.REQUEST_NAME).constraints.requiredNetworkType)

        OfficialDateRefreshWorker.updateCadence(app, inWindow = true)
        val duringWatch = active(OfficialDateRefreshWorker.PERIODIC_NAME)
        assertEquals(regular.id, duringWatch.id)
        assertEquals(TimeUnit.HOURS.toMillis(1), duringWatch.periodicityInfo?.repeatIntervalMillis)
        OfficialDateRefreshWorker.updateCadence(app, inWindow = false)
        assertEquals(TimeUnit.DAYS.toMillis(1), active(OfficialDateRefreshWorker.PERIODIC_NAME).periodicityInfo?.repeatIntervalMillis)
    }

    @Test fun confirmingTheSameDayAndWithdrawingItEachApplyTheSchedulesOnce() = runBlocking {
        val refresh = OfficialDateAlarmRefresh()
        val unknown = dates()
        val accepted = unknown.copy(eidAdha = unknown.eidAdha.copy(source = DateSource.OFFICIAL, announced = true))
        val applied = mutableListOf<YearDates>()
        for (state in listOf(unknown, accepted, accepted, unknown)) {
            refresh.applyIfChanged({ state }) { applied += state }
        }
        assertEquals(listOf(unknown, accepted, unknown), applied)
    }

    @Test fun interruptedRearmDoesNotAcknowledgeTheRevision() = runBlocking {
        val refresh = OfficialDateAlarmRefresh()
        val latest = dates()
        val started = CompletableDeferred<Unit>()
        val pending = CompletableDeferred<Unit>()
        val cancelled = launch {
            refresh.applyIfChanged({ latest }) {
                started.complete(Unit)
                pending.await()
            }
        }
        started.await()
        cancelled.cancelAndJoin()
        var applied = false
        refresh.applyIfChanged({ latest }) { applied = true }
        assertTrue(applied)
    }

    @Test fun concurrentObserverAndWorkerWaitForOneCompletedRearm() = runBlocking {
        val refresh = OfficialDateAlarmRefresh()
        val latest = dates()
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        var runs = 0
        val observer = launch {
            refresh.applyIfChanged({ latest }) {
                runs++
                started.complete(Unit)
                release.await()
            }
        }
        started.await()
        val worker = launch(start = CoroutineStart.UNDISPATCHED) {
            refresh.applyIfChanged({ latest }) { runs++ }
        }
        assertTrue(worker.isActive)
        assertEquals(1, runs)
        release.complete(Unit)
        observer.join()
        worker.join()
        assertEquals(1, runs)
    }

    private fun dates(): YearDates {
        fun estimate(day: String): EventDate {
            val date = LocalDate.parse(day)
            return EventDate(date, DateSource.ESTIMATE, date, false)
        }
        return YearDates(1447, estimate("2026-02-18"), estimate("2026-03-20"), estimate("2026-05-27"))
    }
}
