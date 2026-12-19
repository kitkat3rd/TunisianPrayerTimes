package com.tunisianprayertimes.mosque

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.tunisianprayertimes.BuildConfig
import java.io.File
import java.time.LocalDate
import java.util.UUID
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class AppMetricOutboxTest {
    private val context get() = ApplicationProvider.getApplicationContext<Application>()
    private val store get() = MosqueReportStore.get(context)
    private val day = LocalDate.now().toString()
    private val build = BuildConfig.VERSION_CODE

    private fun record(feature: String, counts: Map<String, Int>, cohort: String = day, version: Int = build) {
        store.db.atomic { store.addAppCounts(feature, cohort, version, counts) }
    }

    private fun batches() = store.keys("SELECT body FROM outbox WHERE kind='app_metrics'").map(::JSONObject)

    @Test
    fun anUploadRunTakesTheOpenCountsWithIt() {
        androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(context)
        store.put("participation", MosqueReportStore.SHARING_ON)
        record("adhan", mapOf("due" to 2))
        assertTrue(batches().isEmpty())

        MosqueReportDelivery.closeCounts(context, store, System.currentTimeMillis())

        assertEquals(2, batches().single { it.getString("feature") == "adhan" }.getJSONObject("counts").getInt("due"))
        assertTrue(store.keys("SELECT feature FROM app_counts").isEmpty())
    }

    @Test
    fun theWaitIsReportedInHoursAndDays() {
        val hour = 3_600_000L
        assertEquals(
            listOf("lt1h", "lt1h", "lt6h", "lt24h", "lt72h", "ge72h"),
            listOf(-5L, 10 * 60_000L, hour, 6 * hour, 24 * hour, 72 * hour).map(MosqueReportDelivery::waitBand),
        )
    }

    @Test
    fun aggregatesOnlyWithinTheSameFeatureDayAndBuildAndSealsEachBatchOnce() {
        store.put("participation", MosqueReportStore.SHARING_ON)
        val previousDay = LocalDate.parse(day).minusDays(1).toString()
        record("wake", mapOf("due" to 1, "playback_started" to 1))
        record("wake", mapOf("due" to 2, "suppressed" to 1, "unresolved" to 1))
        record("wake", mapOf("due" to 4), previousDay)
        record("wake", mapOf("due" to 5), version = build - 1)
        record("adhan", mapOf("due" to 3))
        val now = System.currentTimeMillis()
        store.sealAppCounts(now)
        val firstBatches = batches()
        assertEquals(4, firstBatches.size)
        assertEquals(4, firstBatches.map { UUID.fromString(it.getString("id")) }.toSet().size)
        val current = firstBatches.single {
            it.getString("feature") == "wake" && it.getString("day") == day && it.getInt("build") == build
        }
        assertEquals(2, current.getInt("schema"))
        assertEquals(BuildConfig.MOSQUE_REPORT_CHANNEL, current.getString("channel"))
        assertEquals(setOf("id", "schema", "channel", "build", "day", "feature", "counts"), current.keys().asSequence().toSet())
        val counts = current.getJSONObject("counts")
        assertEquals(3, counts.getInt("due"))
        assertEquals(1, counts.getInt("playback_started"))
        assertEquals(1, counts.getInt("suppressed"))
        assertEquals(1, counts.getInt("unresolved"))

        store.sealAppCounts(now + 1)
        assertEquals(4, batches().size)
        record("wake", mapOf("due" to 1))
        store.sealAppCounts(now + 2)
        val finalBatches = batches()
        assertEquals(5, finalBatches.size)
        for (original in firstBatches) {
            val sealed = finalBatches.single { it.getString("id") == original.getString("id") }
            assertEquals(original.toString(), sealed.toString())
        }
    }

    @Test
    fun preservesTheChannelWhereTheOccurrenceWasArmedAcrossAnUpgrade() {
        store.put("participation", MosqueReportStore.SHARING_ON)
        store.db.atomic {
            store.addAppCounts("wake", day, build, mapOf("due" to 1), channel = "beta")
            store.addAppCounts("wake", day, build, mapOf("due" to 2), channel = "production")
        }
        store.sealAppCounts(System.currentTimeMillis())
        val totals = batches().associate { it.getString("channel") to it.getJSONObject("counts").getInt("due") }
        assertEquals(mapOf("beta" to 1, "production" to 2), totals)
    }

    @Test
    fun forceStoppedPendingCountsExpireAndSealingKeepsTheOriginalDeadline() {
        store.put("participation", MosqueReportStore.SHARING_ON)
        val now = System.currentTimeMillis()
        val cutoff = now - MosqueReportStore.OUTBOX_RETENTION_MS
        store.db.atomic {
            store.addAppCounts("wake", day, build, mapOf("due" to 1), observedAt = cutoff - 1)
            store.addAppCounts("adhan", day, build, mapOf("due" to 2), observedAt = cutoff + 1)
            store.addAppCounts("adhan", day, build, mapOf("due" to 1), observedAt = now)
        }
        store.sealAppCounts(now)
        val sealed = batches().associateBy { it.getString("feature") }
        assertEquals(setOf("adhan", "delivery"), sealed.keys)
        val adhan = sealed.getValue("adhan")
        assertEquals(3, adhan.getJSONObject("counts").getInt("due"))
        assertEquals(listOf((cutoff + 1).toString()),
            store.keys("SELECT created FROM outbox WHERE id=?", adhan.getString("id")))
        assertEquals(1, sealed.getValue("delivery").getJSONObject("counts").getInt("expired"))
    }

    @Test
    fun aRefusalStopsTheCounterWriter() {
        store.put("participation", MosqueReportStore.SHARING_OFF)
        assertFalse(MosqueReportStore.enabled(context))
        record("onboarding", mapOf("started" to 1))
        store.put("participation", MosqueReportStore.SHARING_ON)
        assertTrue(MosqueReportStore.enabled(context))
        record("onboarding", mapOf("started" to 1))
        store.sealAppCounts(System.currentTimeMillis())
        assertEquals(1, batches().single().getJSONObject("counts").getInt("started"))
    }

    @Test
    fun upgradingTheOldDatabasePurgesAutomaticUploadsAndKeepsContributorReceipts() {
        val databaseFile = File(context.noBackupFilesDir, "mosque-reports-v1.db")
        val ticketId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        SQLiteDatabase.openOrCreateDatabase(databaseFile, null).use { legacy ->
            legacy.execSQL("CREATE TABLE local (key TEXT PRIMARY KEY, value TEXT NOT NULL)")
            legacy.execSQL("INSERT INTO local VALUES ('participation','explicit_on')")
            legacy.execSQL("CREATE TABLE outbox (id TEXT PRIMARY KEY, kind TEXT NOT NULL, created INTEGER NOT NULL, body TEXT NOT NULL)")
            legacy.execSQL("INSERT INTO outbox VALUES (?, 'metrics', ?, '{}')", arrayOf<Any>(UUID.randomUUID().toString(), now))
            legacy.execSQL("INSERT INTO outbox VALUES (?, 'ticket', ?, '{}')", arrayOf<Any>(ticketId, now))
            legacy.execSQL("CREATE TABLE receipts (id TEXT PRIMARY KEY, secret TEXT NOT NULL, kind TEXT NOT NULL, status TEXT NOT NULL, created INTEGER NOT NULL)")
            legacy.execSQL("INSERT INTO receipts VALUES (?, 'proof', 'feedback', 'queued', ?)", arrayOf<Any>(ticketId, now))
        }

        assertEquals(listOf(ticketId), store.keys("SELECT id FROM outbox"))
        assertEquals(listOf("proof"), store.keys("SELECT secret FROM receipts WHERE id=?", ticketId))
        store.put("participation", MosqueReportStore.SHARING_ON)
        record("onboarding", mapOf("started" to 1))
        store.sealAppCounts(now)
        assertEquals(1, batches().size)
    }

    @Test
    fun clearingAutomaticDataPreservesVoluntarySubmissionsAndDoesNotReplayOldCountsAfterOptIn() {
        val now = System.currentTimeMillis()
        store.put("participation", MosqueReportStore.SHARING_ON)
        record("wake", mapOf("due" to 1))
        store.sealAppCounts(now)
        record("adhan", mapOf("due" to 1))
        store.db.atomic {
            store.queue("metrics", JSONObject().put("kind", "summary"), now)
            MosqueReportDelivery.queueSubmission(store, "walk", JSONObject(), UUID.randomUUID().toString())
            MosqueReportDelivery.queueSubmission(store, "feedback", JSONObject(), UUID.randomUUID().toString())
            store.put("participation", "off")
            store.clearMetrics()
        }
        assertEquals(listOf("ticket", "walk"), store.keys("SELECT kind FROM outbox ORDER BY kind"))
        assertEquals(2, store.keys("SELECT id FROM receipts").size)
        store.put("participation", MosqueReportStore.SHARING_ON)
        store.sealAppCounts(now + 1)
        assertTrue(batches().isEmpty())
    }

    @Test
    fun routineSummariesCannotEvictAnEarlierUrgentFault() {
        val now = System.currentTimeMillis()
        store.put("participation", MosqueReportStore.SHARING_ON)
        val faultId = store.db.atomic {
            val fault = store.queue("metrics", JSONObject().put("kind", "fault"), now)
            repeat(300) { index ->
                store.queue("metrics", JSONObject().put("kind", "summary"), now + index + 1)
            }
            fault
        }
        assertEquals(listOf(faultId), store.keys("SELECT id FROM outbox WHERE id=?", faultId))
        assertTrue(store.keys("SELECT id FROM outbox WHERE kind='metrics'").size <= 256)
        store.sealAppCounts(now + 301)
        val deliveryLoss = batches().single { it.getString("feature") == "delivery" }
        assertTrue(deliveryLoss.getJSONObject("counts").getInt("evicted") > 0)
    }

    @Test
    fun removingAnExpiredOrRejectedReportCountsItOnceAndNeverCountsLossOfTheLossReport() {
        store.put("participation", MosqueReportStore.SHARING_ON)
        val now = System.currentTimeMillis()
        record("wake", mapOf("due" to 1))
        record("adhan", mapOf("due" to 2))
        store.sealAppCounts(now)
        val queued = batches().associate { it.getString("feature") to it.getString("id") }
        store.db.atomic {
            store.removeMetric(queued.getValue("wake"), "expired")
            store.removeMetric(queued.getValue("wake"), "expired")
            store.removeMetric(queued.getValue("adhan"), "rejected")
        }
        store.sealAppCounts(now + 1)
        val loss = batches().single()
        assertEquals("delivery", loss.getString("feature"))
        assertEquals(1, loss.getJSONObject("counts").getInt("expired"))
        assertEquals(1, loss.getJSONObject("counts").getInt("rejected"))

        store.db.atomic { store.removeMetric(loss.getString("id"), "rejected") }
        store.sealAppCounts(now + 2)
        assertTrue(batches().isEmpty())
    }

}
