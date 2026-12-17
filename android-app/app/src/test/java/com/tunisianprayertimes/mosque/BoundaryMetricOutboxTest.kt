package com.tunisianprayertimes.mosque

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.WorkManager
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import androidx.work.workDataOf
import com.tunisianprayertimes.BuildConfig
import java.time.Instant
import java.util.UUID
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class BoundaryMetricOutboxTest {
    private val context get() = ApplicationProvider.getApplicationContext<Application>()
    private val store get() = MosqueReportStore.get(context)
    private val time = Instant.parse("2026-12-09T14:00:00Z").toEpochMilli()
    private val revision = "1234567890abcdef"

    private fun observe(
        at: Long = time,
        id: String = "TN00006",
        version: String = revision,
        movement: String = "entry",
        sector: String = "n",
        position: String = "edge",
        accuracy: String = "le10",
    ) = store.db.atomic { store.addBoundaryObservation(id, version, movement, sector, position, accuracy, at) }

    private fun batches(schema: Int): List<JSONObject> =
        store.keys("SELECT body FROM outbox WHERE kind=?", MosqueReportStore.APP_METRICS)
            .map(::JSONObject)
            .filter { it.getInt("schema") == schema }

    @Test
    fun repeatedTransitionsAggregateWithoutMixingDistinctBoundaryObservations() {
        store.put("participation", MosqueReportStore.SHARING_ON)
        observe()
        observe(at = time + 1)
        observe(id = "TN00043")
        observe(version = "fedcba0987654321")
        observe(movement = "exit")
        observe(sector = "sw")
        observe(position = "outside")
        observe(accuracy = "gt30")
        val tomorrow = time + 86_400_000
        observe(at = tomorrow)
        store.sealAppCounts(tomorrow)

        val reports = batches(3)
        assertEquals(8, reports.size)
        assertEquals(8, reports.map { UUID.fromString(it.getString("id")) }.toSet().size)
        val repeated = reports.single { it.getJSONObject("counts").getInt("observations") == 2 }
        assertEquals("TN00006", repeated.getString("catalogue_id"))
        assertEquals(revision, repeated.getString("boundary_revision"))
        assertEquals("2026-12-09", repeated.getString("day"))
        assertEquals("entry", repeated.getString("transition"))
        assertEquals("edge", repeated.getString("position"))
        assertEquals("n", repeated.getString("sector"))
        assertEquals("le10", repeated.getString("accuracy"))
        assertEquals(BuildConfig.VERSION_CODE, repeated.getInt("build"))
        assertEquals(BuildConfig.MOSQUE_REPORT_CHANNEL, repeated.getString("channel"))
        assertEquals(MosqueReportStore.metadata().getInt("detector"), repeated.getInt("detector"))
        assertEquals(
            setOf("id", "schema", "day", "channel", "build", "detector", "catalogue_id", "boundary_revision",
                "transition", "sector", "accuracy", "position", "counts"),
            repeated.keys().asSequence().toSet(),
        )
        assertEquals(setOf("observations"), repeated.getJSONObject("counts").keys().asSequence().toSet())

        store.sealAppCounts(tomorrow + 1)
        assertEquals(8, batches(3).size)
        observe(at = tomorrow + 2)
        store.sealAppCounts(tomorrow + 3)
        val withNext = batches(3)
        assertEquals(9, withNext.size)
        for (report in reports) {
            val original = withNext.single { it.getString("id") == report.getString("id") }
            assertEquals(report.toString(), original.toString())
        }
    }

    @Test
    fun withdrawingParticipationPurgesBothDraftAndSealedObservations() {
        store.put("participation", MosqueReportStore.SHARING_ON)
        observe()
        store.sealAppCounts(time)
        observe(sector = "ne")
        store.db.atomic {
            store.put("participation", "off")
            store.clearMetrics()
        }
        store.put("participation", MosqueReportStore.SHARING_ON)
        store.sealAppCounts(time + 1)
        assertTrue(batches(3).isEmpty())
    }

    @Test
    fun delayedSealingExpiresOldGroupsAndRetainsFirstObservationTimeForSurvivors() {
        store.put("participation", MosqueReportStore.SHARING_ON)
        val cutoff = time - MosqueReportStore.OUTBOX_RETENTION_MS
        observe(at = cutoff - 1, sector = "s")
        observe(at = cutoff + 1, sector = "n")
        observe(at = cutoff + 2, sector = "n")
        store.sealAppCounts(time)
        val survivor = batches(3).single()
        assertEquals("n", survivor.getString("sector"))
        assertEquals(2, survivor.getJSONObject("counts").getInt("observations"))
        assertEquals(listOf((cutoff + 1).toString()),
            store.keys("SELECT created FROM outbox WHERE id=?", survivor.getString("id")))
    }

    @Test
    fun boundaryBacklogPreservesOrdinaryAppCountersAndUrgentMosqueFaults() {
        store.put("participation", MosqueReportStore.SHARING_ON)
        val faultId = store.db.atomic {
            store.addAppCounts("wake", "2026-12-09", 156, mapOf("due" to 1), observedAt = time)
            store.queue("metrics", JSONObject().put("kind", "fault"), time)
        }
        repeat(150) { index ->
            observe(at = time + index + 1, version = index.toString(16).padStart(16, '0'))
        }
        store.sealAppCounts(time + 200)
        val ordinary = batches(2).single { it.getString("feature") == "wake" }
        assertEquals(1, ordinary.getJSONObject("counts").getInt("due"))
        assertEquals(listOf(faultId), store.keys("SELECT id FROM outbox WHERE kind='metrics' AND urgent=1"))
        val boundaryBatches = batches(3)
        assertTrue(boundaryBatches.isNotEmpty())
        assertTrue(boundaryBatches.size + batches(2).size <= 128)
        assertTrue(boundaryBatches.any { it.getString("boundary_revision") == "0000000000000095" })
    }

    @Test
    fun everyAutomaticReportWaitsForOneUnmeteredJobAndAPersonsOwnSubmissionDoesNot() {
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        store.put("participation", MosqueReportStore.SHARING_ON)
        val walk = UUID.randomUUID().toString()
        val ticket = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        store.db.atomic {
            store.queue("metrics", JSONObject().put("kind", "fault"), now)
            store.queue(MosqueReportStore.APP_METRICS, JSONObject(), now)
            MosqueReportDelivery.queueSubmission(store, "walk", JSONObject(), walk)
            MosqueReportDelivery.queueSubmission(store, "feedback", JSONObject(), ticket)
        }
        MosqueReportDelivery.scheduleNew(context, store)
        val work = WorkManager.getInstance(context)
        val upload = work.getWorkInfosForUniqueWork(MosqueReportDelivery.UPLOAD_WORK).get().single()
        assertEquals(NetworkType.UNMETERED, upload.constraints.requiredNetworkType)
        val own = work.getWorkInfosForUniqueWork("mosque-report-ticket-" + ticket).get().single()
        assertEquals(NetworkType.CONNECTED, own.constraints.requiredNetworkType)
        // A fault, a count and a walk have no job of their own: none can leave ahead of the shared upload.
        for (name in listOf("mosque-report-walk-$walk", "mosque-report-unmetered-walk-$walk"))
            assertTrue(work.getWorkInfosForUniqueWork(name).get().isEmpty())

        // An older build gave the walk its own job. That job now leaves the walk to the shared upload.
        val retired = TestListenableWorkerBuilder<MosqueReportWorker>(context)
            .setInputData(workDataOf("id" to walk, "kind" to "walk"))
            .build()
        assertEquals(ListenableWorker.Result.success(), retired.doWork())
        assertEquals(listOf(walk), store.keys("SELECT id FROM outbox WHERE kind='walk'"))
        assertEquals(listOf("queued"), store.keys("SELECT status FROM receipts WHERE id=?", walk))
    }

    @Test
    fun theUploadNeverStartsOnMobileDataOrAfterARefusal() {
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        store.put("participation", MosqueReportStore.SHARING_ON)
        val id = store.db.atomic { store.queue("metrics", JSONObject().put("kind", "fault"), System.currentTimeMillis()) }
        // Robolectric's active network is mobile data.
        assertNull(MosqueReportDelivery.unmeteredNetwork(context))
        val upload = TestListenableWorkerBuilder<AutomaticReportWorker>(context).build()
        assertEquals(ListenableWorker.Result.retry(), upload.doWork())
        assertEquals(listOf(id), store.keys("SELECT id FROM outbox WHERE kind='metrics'"))

        store.put("participation", MosqueReportStore.SHARING_OFF)
        assertEquals(ListenableWorker.Result.success(), TestListenableWorkerBuilder<AutomaticReportWorker>(context).build().doWork())
    }
}
