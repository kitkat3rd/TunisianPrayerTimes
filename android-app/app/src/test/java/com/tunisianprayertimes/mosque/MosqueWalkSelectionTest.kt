package com.tunisianprayertimes.mosque

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.tunisianprayertimes.Prayer
import com.tunisianprayertimes.mosque.presence.GeoPoint
import com.tunisianprayertimes.mosque.presence.PresenceFix
import com.tunisianprayertimes.mosque.presence.SilencePolygon
import com.tunisianprayertimes.silence.EndResolution
import com.tunisianprayertimes.silence.SilenceWindow
import java.time.Instant
import java.time.ZoneOffset
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class MosqueWalkSelectionTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val store get() = MosqueReportStore.get(context)
    private val sharing = MosqueWalkSharing
    private val mosqueId = "osm/relation/1426903"
    private val revision = "1234567890abcdef"
    // The public outline of the mosque. Every fix of a visit below stands on its first corner.
    private val outline = listOf(SilencePolygon(listOf(GeoPoint(36.8, 10.1), GeoPoint(36.8, 10.1005), GeoPoint(36.8004, 10.1))))
    private lateinit var first: Instant
    private var dayIndex = 0L

    @Before fun enableWalks() {
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        MosqueMetrics.setEnabled(context, true)
        first = Instant.ofEpochMilli(MosqueReportStore.sharingSince(context)).plusSeconds(1200)
    }

    @After fun forgetWalks() {
        sharing.awaitWrites()
        sharing.choiceChanged(context)
    }

    private fun open(): SilenceWindow {
        val start = first.plusSeconds(86400 * dayIndex++)
        val window = SilenceWindow(
            Prayer.DHUHR, start.atZone(ZoneOffset.UTC).toLocalDate(), start, start,
            start.plusSeconds(3600), EndResolution.AS_SET, false,
        )
        sharing.scope(context, MosquePeriods(null, null, listOf(window)))
        return window
    }

    private fun close(window: SilenceWindow, afterEndMillis: Long = 1L) {
        sharing.scope(context, MosquePeriods(null, null, emptyList()))
        sharing.finish(context, window.end.toEpochMilli() + afterEndMillis)
        sharing.awaitWrites()
    }

    private fun observations(): List<JSONObject> =
        store.keys("SELECT body FROM outbox WHERE kind='walk' ORDER BY rowid")
            .map { JSONObject(it).getJSONObject("fields") }

    private fun usedFix(at: Long, latitude: Double = 36.8, longitude: Double = 10.1) {
        val fix = PresenceFix(GeoPoint(latitude, longitude), 5.0, 1000)
        sharing.fix(context, fix, at, true)
    }

    private fun visit(entry: String = "n", shape: String = revision, releaseFailed: Boolean = false) {
        val window = open()
        val arrival = window.start.toEpochMilli()
        val departure = arrival + 900_000
        // Distinct positions before and after the visit show that the whole walk is sent.
        usedFix(arrival - 570_000, 36.9, 10.2)
        usedFix(arrival)
        val boundary = lazyOf(PublicBoundaryReference(mosqueId, shape))
        sharing.boundary(context, arrival, "arrival", boundary, entry, outline)
        sharing.event(context, arrival, "arrival")
        sharing.event(context, arrival + 1000, "activation")
        usedFix(departure)
        sharing.boundary(context, departure, "departure", boundary, "w", outline)
        sharing.event(context, departure, "departure")
        sharing.event(context, departure + 1000, if (releaseFailed) "release_failed" else "release")
        usedFix(departure + 1_800_000, 37.0, 10.3)
        close(window)
    }

    @Test fun revisitingAnEntranceAddsNoTraceUntilThereIsNewBoundaryEvidence() {
        visit()
        visit()
        visit(entry = "s")
        visit(entry = "s", shape = "fedcba0987654321")
        val walks = observations()
        assertEquals(listOf("reference", "reference", "reference"), walks.map { it.getString("selection") })
        assertEquals(listOf("n", "s", "s"), walks.map { it.getString("entry_sector") })
        assertEquals(listOf(revision, revision, "fedcba0987654321"), walks.map { it.getString("boundary_revision") })
        assertTrue(walks.all { it.getString("catalogue_id") == mosqueId && it.getString("exit_sector") == "w" })
        // It starts and ends where the recording did.
        val points = walks.first().getJSONArray("points")
        assertEquals(10.2, points.getJSONArray(0).getDouble(1), 0.00001)
        assertEquals(10.3, points.getJSONArray(points.length() - 1).getDouble(1), 0.00001)
        assertTrue(store.keys("SELECT key FROM walk_windows").isEmpty())
    }

    @Test fun repeatedFaultsGetOneIncidentAndOneSubsequentSuccessfulComparison() {
        visit()
        visit(releaseFailed = true)
        visit(releaseFailed = true)
        visit()
        visit()
        assertEquals(listOf("reference", "incident", "comparison"), observations().map { it.getString("selection") })
    }

    @Test fun expiredReservationsCanBeReplacedAndAcceptedReferencesSurviveReceiptCleanup() {
        visit()
        val expired = store.keys("SELECT id FROM outbox WHERE kind='walk'").single()
        store.db.delete("outbox", "id=?", arrayOf(expired))
        visit()
        val delivered = store.keys("SELECT id FROM outbox WHERE kind='walk'").single()
        assertNotEquals(expired, delivered)
        store.db.atomic {
            WalkEvidenceSelection.delivered(store.db, delivered)
            store.db.delete("outbox", "id=?", arrayOf(delivered))
            store.db.delete("receipts", "id=?", arrayOf(delivered))
        }
        visit()
        assertTrue(observations().isEmpty())
    }

    @Test fun aWalkTheServiceDidNotNeedIsNotOfferedAgain() {
        visit()
        val offered = store.keys("SELECT id FROM outbox WHERE kind='walk'").single()
        MosqueReportDelivery.dropUnneededWalk(store, offered)
        assertTrue(observations().isEmpty())
        assertTrue(store.keys("SELECT id FROM receipts WHERE id=?", offered).isEmpty())
        visit()
        assertTrue(observations().isEmpty())
    }

    @Test fun twoDifferentEntrancesInOneWindowCannotBeAttributedToTheLastDoor() {
        val w = open()
        val at = w.start.toEpochMilli()
        val ref = lazyOf(PublicBoundaryReference(mosqueId, revision))
        for ((i, sector) in listOf("n", "s").withIndex()) {
            val arrival = at + i * 900_000L
            usedFix(arrival)
            sharing.boundary(context, arrival, "arrival", ref, sector, outline)
            sharing.event(context, arrival, "arrival")
            sharing.event(context, arrival + 1000, "activation")
        }
        close(w)
        assertTrue(observations().isEmpty())
        visit(entry = "s")
        assertEquals("s", observations().single().getString("entry_sector"))
    }

    @Test fun aFaultWithNoPublicMosqueNeverLeavesThePhone() {
        for (result in listOf("release_failed", "release", "release")) {
            val w = open()
            val at = w.start.toEpochMilli()
            usedFix(at)
            sharing.event(context, at, "departure")
            sharing.event(context, at + 1000, result)
            close(w)
        }
        assertTrue(observations().isEmpty())
        assertTrue(store.keys("SELECT window FROM walk_samples").isEmpty())
    }

    @Test fun optedOutWalksClearSelectionHistoryAndCannotBeRecoveredOrResent() {
        visit()
        val old = open()
        usedFix(old.start.toEpochMilli())
        sharing.awaitWrites()
        MosqueMetrics.setEnabled(context, false)
        close(old)
        assertTrue(observations().isEmpty())
        assertTrue(store.keys("SELECT window FROM walk_samples").isEmpty())
        assertTrue(store.keys("SELECT key FROM walk_windows").isEmpty())
        MosqueMetrics.setEnabled(context, true)
        visit()
        assertEquals("reference", observations().single().getString("selection"))
    }

    @Test fun prospectiveFieldTrialCanRetainAnOrdinaryPassingWalkBesideAPublicMosque() {
        for (sampled in listOf(false, true)) {
            val w = open()
            val at = w.start.toEpochMilli()
            sharing.fieldTrialStarted(context, at, true, sampled, MosquePrayerActions.key(w))
            usedFix(at + 1000)
            sharing.boundary(context, at + 1000, "approach", lazyOf(PublicBoundaryReference(mosqueId, revision)), "n", outline)
            close(w, afterEndMillis = 86_400_001)
        }
        val fields = observations().single()
        assertEquals("field_sample", fields.getString("selection"))
        assertEquals(mosqueId, fields.getString("catalogue_id"))
        val events = fields.getJSONArray("events")
        assertFalse((0 until events.length()).any { events.getJSONArray(it).getString(1) == "manual_pass" })
    }

    @Test fun voluntaryPassLabelAndConfirmedActivationProduceAnIncidentAtThePublicMosque() {
        val w = open()
        val at = w.start.toEpochMilli()
        val key = MosquePrayerActions.key(w)
        sharing.fieldTrialStarted(context, at, true, false, key)
        usedFix(at + 1000)
        sharing.boundary(context, at + 1000, "approach", lazyOf(PublicBoundaryReference(mosqueId, revision)), "n", outline)
        sharing.event(context, at + 2000, "activation")
        sharing.fieldTrialSubmitted(context, key, true)
        close(w)
        val fields = observations().single()
        assertEquals("incident", fields.getString("selection"))
        val events = fields.getJSONArray("events")
        assertTrue((0 until events.length()).any { events.getJSONArray(it).getString(1) == "manual_pass" })
        assertEquals(mosqueId, fields.getString("catalogue_id"))
    }
}
