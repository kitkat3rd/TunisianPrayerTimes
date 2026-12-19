package com.tunisianprayertimes.telemetry

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.tunisianprayertimes.BuildConfig
import com.tunisianprayertimes.mosque.MosqueReportStore
import com.tunisianprayertimes.mosque.atomic
import java.util.concurrent.TimeUnit
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class AlarmOutcomesTest {
    private val context get() = ApplicationProvider.getApplicationContext<Application>()
    private val store get() = MosqueReportStore.get(context)

    @Before
    fun enableCollection() {
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        store.put("participation", MosqueReportStore.SHARING_ON)
    }

    private fun batches(): List<JSONObject> {
        store.sealAppCounts(System.currentTimeMillis())
        return store.keys("SELECT body FROM outbox WHERE kind='app_metrics'").map(::JSONObject)
    }

    private fun counts(feature: String): Map<String, Int> {
        val result = mutableMapOf<String, Int>()
        for (batch in batches().filter { it.getString("feature") == feature }) {
            val counters = batch.getJSONObject("counts")
            for (counter in counters.keys()) {
                result[counter] = result.getOrDefault(counter, 0) + counters.getInt(counter)
            }
        }
        return result
    }

    @Test
    fun repeatedCallbacksCountOneDueOccurrenceAndKeepItsFirstTerminalOutcome() {
        val at = System.currentTimeMillis()
        val key = "local-private-occurrence"
        repeat(2) { AlarmOutcomes.armed(context, "wake", key, at) }
        AlarmOutcomes.received(context, "wake", key, at, at + 60_000)
        AlarmOutcomes.received(context, "wake", key, at, at + 60_001)
        AlarmOutcomes.finished(context, "wake", key, at, AlarmOutcomes.Outcome.PLAYBACK_STARTED)
        AlarmOutcomes.finished(context, "wake", key, at, AlarmOutcomes.Outcome.FAILED)
        AlarmOutcomes.reconcile(context, at + TimeUnit.DAYS.toMillis(1))

        assertEquals(mapOf("due" to 1, "receiver_on_time" to 1, "playback_started" to 1), counts("wake"))
        assertTrue(counts("adhan").isEmpty())
        val payload = batches().joinToString()
        assertFalse(payload.contains(key))
        assertFalse(payload.contains(at.toString()))
    }

    @Test
    fun lateReceiptAndIntentionalSuppressionAreIndependentObservations() {
        val at = System.currentTimeMillis()
        AlarmOutcomes.armed(context, "adhan", "slot", at)
        AlarmOutcomes.received(context, "adhan", "slot", at, at + 60_001)
        AlarmOutcomes.finished(context, "adhan", "slot", at, AlarmOutcomes.Outcome.SUPPRESSED)
        assertEquals(mapOf("due" to 1, "receiver_late" to 1, "suppressed" to 1), counts("adhan"))
    }

    @Test
    fun receiverPlaybackAndUnresolvedCountsStayWithTheBuildAndChannelThatArmedThem() {
        val at = System.currentTimeMillis()
        val betaBuild = BuildConfig.VERSION_CODE - 1
        AlarmOutcomes.armed(context, "wake", "delivered", at)
        AlarmOutcomes.armed(context, "wake", "lost", at)
        // Model the rows already on disk when the installation upgrades away from beta.
        store.db.execSQL(
            "UPDATE alarm_occurrences SET build=?, channel='beta' WHERE feature='wake'",
            arrayOf(betaBuild),
        )
        AlarmOutcomes.armed(context, "wake", "delivered", at)
        AlarmOutcomes.received(context, "wake", "delivered", at, at)
        AlarmOutcomes.finished(context, "wake", "delivered", at, AlarmOutcomes.Outcome.PLAYBACK_STARTED)
        AlarmOutcomes.reconcile(context, at + TimeUnit.DAYS.toMillis(1))

        assertEquals(
            mapOf("due" to 2, "receiver_on_time" to 1, "playback_started" to 1, "unresolved" to 1),
            counts("wake"),
        )
        val wakeBatches = batches().filter { it.getString("feature") == "wake" }
        assertEquals(setOf(betaBuild to "beta"), wakeBatches.map { it.getInt("build") to it.getString("channel") }.toSet())
    }

    @Test
    fun scheduleRefreshCancelsRemovedFutureOccurrenceAndAllowsItToBeArmedAgain() {
        val now = System.currentTimeMillis()
        val at = now + TimeUnit.MINUTES.toMillis(5)
        AlarmOutcomes.armed(context, "wake", "edited", at)
        AlarmOutcomes.armed(context, "wake", "unchanged", at)
        repeat(2) { AlarmOutcomes.retainFuture(context, "wake", mapOf("unchanged" to at), now) }
        AlarmOutcomes.armed(context, "wake", "edited", at)
        AlarmOutcomes.received(context, "wake", "edited", at, at)
        AlarmOutcomes.finished(context, "wake", "edited", at, AlarmOutcomes.Outcome.VIBRATION_STARTED)
        AlarmOutcomes.received(context, "wake", "unchanged", at, at)
        AlarmOutcomes.finished(context, "wake", "unchanged", at, AlarmOutcomes.Outcome.FAILED)
        assertEquals(
            mapOf("cancelled" to 1, "due" to 2, "receiver_on_time" to 2, "vibration_started" to 1, "failed" to 1),
            counts("wake"),
        )
    }

    @Test
    fun disappearingPastOccurrenceWaitsForDeliveryGraceThenCountsOneUnknown() {
        val at = System.currentTimeMillis()
        AlarmOutcomes.armed(context, "wake", "late", at)
        AlarmOutcomes.retainFuture(context, "wake", emptyMap(), at + 1)
        AlarmOutcomes.reconcile(context, at + TimeUnit.HOURS.toMillis(11))
        assertEquals(0, counts("wake").getOrDefault("unresolved", 0))
        val afterGrace = at + TimeUnit.HOURS.toMillis(12) + 1
        repeat(2) { AlarmOutcomes.reconcile(context, afterGrace) }
        AlarmOutcomes.received(context, "wake", "late", at, afterGrace + 1)
        AlarmOutcomes.finished(context, "wake", "late", at, AlarmOutcomes.Outcome.PLAYBACK_STARTED)
        assertEquals(mapOf("due" to 1, "unresolved" to 1), counts("wake"))
    }

    @Test
    fun failedRegistrationCanBeRepairedAndDoesNotInflateTheDueDenominator() {
        val at = System.currentTimeMillis()
        repeat(2) { AlarmOutcomes.scheduleFailed(context, "adhan", "repaired", at) }
        AlarmOutcomes.scheduleFailed(context, "adhan", "never-armed", at)
        AlarmOutcomes.armed(context, "adhan", "repaired", at)
        AlarmOutcomes.received(context, "adhan", "repaired", at, at)
        AlarmOutcomes.finished(context, "adhan", "repaired", at, AlarmOutcomes.Outcome.PLAYBACK_STARTED)
        AlarmOutcomes.reconcile(context, at + TimeUnit.DAYS.toMillis(1))
        assertEquals(
            mapOf("schedule_failed" to 2, "due" to 1, "receiver_on_time" to 1, "playback_started" to 1),
            counts("adhan"),
        )
    }

    @Test
    fun losingAnArmedSlotToAFailedRepairCountsAsOneScheduleFailure() {
        val now = System.currentTimeMillis()
        val at = now + TimeUnit.MINUTES.toMillis(5)
        AlarmOutcomes.armed(context, "wake", "timer", at)
        repeat(2) {
            AlarmOutcomes.scheduleFailed(context, "wake", "timer", at, now)
            AlarmOutcomes.retainFuture(context, "wake", emptyMap(), now)
        }
        AlarmOutcomes.reconcile(context, at + TimeUnit.DAYS.toMillis(1))
        assertEquals(mapOf("schedule_failed" to 1), counts("wake"))
    }

    @Test
    fun revocationClearsTrackedOccurrencesAndDeclinedRegistrationsCannotBeRecoveredAfterOptIn() {
        val at = System.currentTimeMillis()
        AlarmOutcomes.armed(context, "wake", "before-refusal", at)
        store.db.atomic {
            store.put("participation", "off")
            store.clearMetrics()
        }
        AlarmOutcomes.armed(context, "wake", "while-off", at)
        store.put("participation", MosqueReportStore.SHARING_ON)
        for (key in listOf("before-refusal", "while-off")) {
            AlarmOutcomes.received(context, "wake", key, at, at)
            AlarmOutcomes.finished(context, "wake", key, at, AlarmOutcomes.Outcome.PLAYBACK_STARTED)
        }
        AlarmOutcomes.reconcile(context, at + TimeUnit.DAYS.toMillis(1))
        assertTrue(counts("wake").isEmpty())
    }
}
