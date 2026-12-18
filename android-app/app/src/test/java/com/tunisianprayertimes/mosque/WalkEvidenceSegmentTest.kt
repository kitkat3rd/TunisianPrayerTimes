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

    // The mosque's public outline. A fix at the default longitude stands inside it.
    private val outline = listOf(SilencePolygon(listOf(
        GeoPoint(36.7999, 10.0999), GeoPoint(36.7999, 10.1001), GeoPoint(36.8001, 10.1001), GeoPoint(36.8001, 10.0999),
    )))

    private fun JSONArray.events() = List(length()) { index ->
        getJSONArray(index).let { it.getLong(0) to it.getString(1) }
    }

    @Test fun theWholeWalkIsSentWithoutWhatRepeats() {
        val home = 10.09 // about 890 m west of the mosque
        for (minute in 0..4) fix(minute * 60_000L, home)
        // The way to the mosque: a fix every 20 seconds, each about 44 m further on.
        val way = (1..20).map { 240_000L + it * 20_000L }
        for ((step, at) in way.withIndex()) fix(at, home + (step + 1) * 0.0005)
        // A second fix half a second later and 4 m away says nothing new.
        fix(300_500, home + 3 * 0.0005 + 0.00005)
        fix(650_000)
        event(650_000, "arrival")
        val atTheDoor = (1..5).map { 650_000L + it * 1_000L }
        for (at in atTheDoor) fix(at)
        // Sitting inside, long after the arrival.
        for (minute in 3..12) fix(650_000L + minute * 60_000L)

        val segment = requireNotNull(store.buildWalkSegment(window, start, listOf(start + 650_000), false, outline))
        val times = List(segment.points.length()) { segment.points.getJSONArray(it).getLong(0) }
        // The stay at home is one point, the way is whole, every fix around the arrival is there, and the stay
        // inside adds nothing.
        assertEquals(listOf(0L) + way + listOf(650_000L) + atTheDoor, times)
        assertEquals(home, segment.points.getJSONArray(0).getDouble(1), 0.0)
        // The readings left out are still known, by their time and accuracy only.
        val heard = List(segment.heard.length()) { segment.heard.getJSONArray(it) }
        assertEquals(
            (1..4).map { it * 60_000L } + listOf(300_500L) + (3..12).map { 650_000L + it * 60_000L },
            heard.map { it.getLong(0) },
        )
        assertEquals(3, heard.first().length())
        assertEquals(5.0, heard.first().getDouble(1), 0.0)
        assertEquals("used", heard.first().getString(2))
        assertEquals(listOf(650_000L to "arrival"), segment.events.events())
        assertEquals(reportGeometry(outline).toString(), segment.boundaries.getJSONObject(0).toString())
    }

    @Test fun plannedTrialMarkersAreReleasedOnlyAfterTheVolunteerSubmits() {
        fix(200_000)
        event(190_000, "trial_start")
        event(200_000, "trial_pass")
        event(211_000, "trial_exit")
        event(220_000, "trial_exit")
        val anchors = listOf(start + 200_000)
        val selected = setOf(start + 190_000, start + 200_000, start + 211_000)
        val before = requireNotNull(store.buildWalkSegment(window, start, anchors, false, outline, selected))
        assertTrue(before.events.events().isEmpty())

        val submitted = requireNotNull(store.buildWalkSegment(window, start, anchors, true, outline, selected))
        assertEquals(
            listOf(190_000L to "manual_arrival", 200_000L to "manual_pass", 211_000L to "manual_departure"),
            submitted.events.events(),
        )
    }

    @Test fun aJumpAfterALongSilenceIsNotShownAsARoute() {
        fix(0, 10.09)
        // Nothing was recorded for more than two minutes, and the phone is now 890 m away.
        fix(400_000)
        event(400_000, "arrival")
        val segment = requireNotNull(store.buildWalkSegment(window, start, listOf(start + 400_000), false, outline))
        assertEquals(2, segment.points.length())
        assertEquals(setOf(400_000L to "arrival", 400_000L to "route_gap"), segment.events.events().toSet())

        // A part of the recording that belongs to another walk is left out.
        val later = requireNotNull(
            store.buildWalkSegment(window, start, listOf(start + 400_000), false, outline, span = start + 1..start + 500_000),
        )
        assertEquals(1, later.points.length())

        clearWalk()
        event(400_000, "arrival")
        assertNull(store.buildWalkSegment(window, start, listOf(start + 400_000), false, outline))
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
            window, start, listOf(start + 300_000, start + 600_000), true, outline, setOf(start + 600_001),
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
    }
}
