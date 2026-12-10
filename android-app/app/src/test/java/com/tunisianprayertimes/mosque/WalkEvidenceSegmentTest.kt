package com.tunisianprayertimes.mosque

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.tunisianprayertimes.mosque.presence.GeoPoint
import com.tunisianprayertimes.mosque.presence.SilencePolygon
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class WalkEvidenceSegmentTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val store get() = MosqueReportStore.get(context)
    private val window = "sample-window"
    private val start = 1_800_000_000_000L

    @Before fun clearWalk() {
        store.db.delete("walk_samples", "window=?", arrayOf(window))
        store.db.delete("walk_shapes", "window=?", arrayOf(window))
    }

    private fun fix(offset: Long, longitude: Double = 10.1) {
        store.db.execSQL(
            "INSERT INTO walk_samples(window,at,kind,lon,lat,accuracy) VALUES(?,?,'used',?,36.8,5.0)",
            arrayOf<Any>(window, start + offset, longitude),
        )
    }

    private fun event(offset: Long, kind: String) {
        store.db.execSQL(
            "INSERT INTO walk_samples(window,at,kind) VALUES(?,?,?)",
            arrayOf<Any>(window, start + offset, kind),
        )
    }

    private fun addShape(longitude: Double): String {
        val corners = listOf(
            GeoPoint(36.7999, longitude - 0.0001), GeoPoint(36.7999, longitude + 0.0001),
            GeoPoint(36.8001, longitude + 0.0001), GeoPoint(36.8001, longitude - 0.0001),
        )
        val shape = reportGeometry(listOf(SilencePolygon(corners))).toString()
        store.db.execSQL("INSERT INTO walk_shapes(window,shape) VALUES(?,?)", arrayOf(window, shape))
        return shape
    }

    private fun JSONArray.events() = List(length()) { index ->
        getJSONArray(index).let { it.getLong(0) to it.getString(1) }
    }

    @Test fun disjointClipsKeepOriginalOffsetsAndABreakBetweenRetainedPoints() {
        fix(170_000)
        fix(180_000)
        fix(420_000)
        fix(450_000)
        fix(480_000)
        fix(720_000)
        fix(721_000)
        event(300_000, "arrival")
        event(450_000, "activation")
        event(600_000, "departure")

        val segment = requireNotNull(store.buildWalkSegment(window, start, listOf(start + 300_000, start + 600_000), false))
        val times = List(segment.points.length()) { segment.points.getJSONArray(it).getLong(0) }
        assertEquals(listOf(180_000L, 420_000L, 480_000L, 720_000L), times)
        val events = segment.events.events()
        assertTrue(events.contains(300_000L to "arrival"))
        assertTrue(events.contains(600_000L to "departure"))
        assertFalse(events.any { it.second == "activation" })
        val gap = events.single { it.second == "route_gap" }.first
        assertTrue(gap in 420_001L..480_000L)
    }

    @Test fun plannedTrialMarkersAreReleasedOnlyAfterTheVolunteerSubmits() {
        fix(200_000)
        event(190_000, "trial_start")
        event(200_000, "trial_pass")
        event(211_000, "trial_exit")
        event(220_000, "trial_exit")
        val anchors = listOf(start + 200_000)
        val selected = setOf(start + 190_000, start + 200_000, start + 211_000)
        val before = requireNotNull(store.buildWalkSegment(window, start, anchors, false, selected))
        assertTrue(before.events.events().isEmpty())

        val submitted = requireNotNull(store.buildWalkSegment(window, start, anchors, true, selected))
        assertEquals(
            listOf(190_000L to "manual_arrival", 200_000L to "manual_pass", 211_000L to "manual_departure"),
            submitted.events.events(),
        )
    }

    @Test fun anOutlineBesideAnOmittedFixStaysOutsideTheSharedSegment() {
        fix(250_000, 10.1)
        fix(30_000, 10.45)
        val nearby = addShape(10.1)
        addShape(10.45)
        val segment = requireNotNull(store.buildWalkSegment(window, start, listOf(start + 250_000), false))
        assertEquals(1, segment.boundaries.length())
        assertEquals(nearby, segment.boundaries.getJSONObject(0).toString())
        assertNull(store.buildWalkSegment(window, start, listOf(start + 900_000), false))
    }

    @Test fun denseEntryCannotCrowdOutSparseExitEndpointsOrItsSubmittedLabel() {
        store.db.atomic {
            repeat(5_000) { fix(250_000L + it) }
            repeat(600) { event(260_000L + it, "provisional") }
            fix(590_000)
            fix(610_000)
            event(600_001, "trial_exit")
        }
        val segment = requireNotNull(store.buildWalkSegment(
            window, start, listOf(start + 300_000, start + 600_000), true, setOf(start + 600_001),
        ))
        val points = segment.points
        assertEquals(4_800, points.length())
        assertEquals(250_000L, points.getJSONArray(0).getLong(0))
        assertEquals(254_999L, points.getJSONArray(points.length() - 3).getLong(0))
        assertEquals(590_000L, points.getJSONArray(points.length() - 2).getLong(0))
        assertEquals(610_000L, points.getJSONArray(points.length() - 1).getLong(0))
        val events = segment.events.events()
        assertTrue(events.size <= 512)
        assertTrue(events.contains(600_001L to "manual_departure"))
        assertTrue(events.single { it.second == "route_gap" }.first in 255_000L..590_000L)
    }
}
