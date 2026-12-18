package com.tunisianprayertimes.mosque

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.tunisianprayertimes.FirstRunPlaceChoice
import com.tunisianprayertimes.Locality
import com.tunisianprayertimes.Prayer
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.silence.EndResolution
import com.tunisianprayertimes.silence.SilenceWindow
import java.time.Instant
import java.time.LocalDate
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class MosqueMetricsTest {
    private val c: Context
        get() = ApplicationProvider.getApplicationContext()

    private val store
        get() = MosqueReportStore.get(c)

    private val day = LocalDate.of(2026, 11, 28)
    private val start = Instant.parse("2026-11-28T05:00:00Z")
    private val end = start.plusSeconds(1800)

    private fun window(prayer: Prayer = Prayer.FAJR) =
        SilenceWindow(prayer, day, start, start, end, EndResolution.AS_SET, false)

    private fun reports(): List<JSONObject> {
        MosqueMetrics.awaitWrites()
        return store.keys("SELECT body FROM outbox WHERE kind='metrics'").map(::JSONObject)
    }

    @Before
    fun prepare() {
        PrefsManager.initializeFirstRun(c)
        PrefsManager.completeFirstRun(
            c,
            FirstRunPlaceChoice.Local(Locality("sfax", "صفاقس", "", 1, 386, "صفاقس")),
        )
        store.clearMetrics()
        store.db.execSQL("DELETE FROM local")
    }

    @Test
    fun aWalkLeavesOnlyForAPublicMosqueAndThenWhole() {
        if (runCatching { androidx.work.WorkManager.getInstance(c) }.isFailure)
            androidx.work.WorkManager.initialize(c, androidx.work.Configuration.Builder().build())
        val sharing = MosqueWalkSharing
        store.put("participation", MosqueReportStore.SHARING_ON)
        val since = store.sharingSince()
        val at = since + 660_000
        val begin = Instant.ofEpochMilli(at)
        val ownPlace = SilenceWindow(Prayer.DHUHR, day, begin, begin, begin.plusSeconds(120), EndResolution.AS_SET, false)
        val publicMosque = ownPlace.copy(prayer = Prayer.ASR)
        val beside = com.tunisianprayertimes.mosque.presence.GeoPoint(48.01, 2.01)
        val home = beside.copy(latitude = 48.02)
        val outline = listOf(com.tunisianprayertimes.mosque.presence.SilencePolygon(
            listOf(beside, beside.copy(longitude = 2.011), beside.copy(latitude = 48.011)),
        ))
        fun fix(point: com.tunisianprayertimes.mosque.presence.GeoPoint, time: Long) =
            sharing.fix(c, com.tunisianprayertimes.mosque.presence.PresenceFix(point, 7.0, 1000), time, true)
        fun scope(w: SilenceWindow) = sharing.scope(c, MosquePeriods(null, null, listOf(w)))
        fun close() {
            sharing.scope(c, MosquePeriods(null, null, emptyList()))
            sharing.finish(c, at + 121_000)
            sharing.awaitWrites()
        }
        // A fault at a place the catalogue does not know, such as a person's own area: nothing leaves.
        scope(ownPlace)
        fix(beside, at)
        sharing.event(c, at + 20, "activation_failed")
        close()
        assertTrue(store.keys("SELECT id FROM outbox WHERE kind='walk'").isEmpty())
        assertTrue(store.keys("SELECT window FROM walk_samples").isEmpty())

        scope(publicMosque)
        fix(home, at)
        fix(beside, at + 10)
        fix(beside, at + 15)
        sharing.boundary(c, at + 20, "arrival", lazy { PublicBoundaryReference("mosque-1", "0123456789abcdef") }, "n", outline)
        sharing.event(c, at + 20, "arrival")
        sharing.event(c, at + 30, "activation")
        close()
        val detail = JSONObject(store.keys("SELECT body FROM outbox WHERE kind='walk'").single()).getJSONObject("fields")
        assertEquals("mosque-1", detail.getString("catalogue_id"))
        assertEquals("reference", detail.getString("selection"))
        // The whole walk is sent, from where the recording began.
        val points = detail.getJSONArray("points")
        assertEquals(3, points.length())
        assertEquals(home.latitude, points.getJSONArray(0).getDouble(2), 0.0)
        assertEquals(0, detail.getJSONArray("heard").length())
        assertEquals(1, detail.getJSONArray("boundaries").length())
        assertTrue(store.keys("SELECT window FROM walk_samples").isEmpty())

        MosqueMetrics.setEnabled(c, false)
        assertTrue(store.keys("SELECT id FROM outbox WHERE kind='walk'").isEmpty())
        assertTrue(store.keys("SELECT id FROM receipts WHERE kind='walk' AND status='queued'").isEmpty())
    }

    @Test
    fun aVisitWithASilentLocationIsSentAsAnIncidentWithEveryReadingOfTheVisit() {
        if (runCatching { androidx.work.WorkManager.getInstance(c) }.isFailure)
            androidx.work.WorkManager.initialize(c, androidx.work.Configuration.Builder().build())
        val sharing = MosqueWalkSharing
        store.put("participation", MosqueReportStore.SHARING_ON)
        val at = store.sharingSince() + 660_000
        val begin = Instant.ofEpochMilli(at)
        val window = SilenceWindow(Prayer.MAGHRIB, day, begin, begin, begin.plusSeconds(1_200), EndResolution.AS_SET, false)
        val inside = com.tunisianprayertimes.mosque.presence.GeoPoint(48.01, 2.01)
        val outline = listOf(com.tunisianprayertimes.mosque.presence.SilencePolygon(
            listOf(inside, inside.copy(longitude = 2.011), inside.copy(latitude = 48.011)),
        ))
        sharing.scope(c, MosquePeriods(null, null, listOf(window)))
        sharing.power(c, PhonePower(saver = true, locationMode = 2, screenOn = false, idle = false, exempt = false))
        sharing.event(c, at, "saver_on")
        sharing.event(c, at + 5, "observing")
        sharing.event(c, at + 10, "availability_lost")
        sharing.boundary(c, at + 20, "arrival", lazy { PublicBoundaryReference("mosque-1", "0123456789abcdef") }, "n", outline)
        sharing.event(c, at + 20, "arrival")
        sharing.event(c, at + 30, "activation")
        // The phone does not move for ten minutes. Each of its readings is still sent: they show how the
        // location answered during the visit.
        for (minute in 0..9) sharing.fix(c,
            com.tunisianprayertimes.mosque.presence.PresenceFix(inside, 100.0, 1000, speedMetersPerSecond = 0.25),
            at + minute * 60_000L, true, age = 800)
        sharing.event(c, at + 780_000, "visit_quiet")
        sharing.event(c, at + 1_100_000, "visit_lapsed")
        sharing.event(c, at + 1_100_010, "release")
        // Well after the visit the phone still has not moved: these readings go without their position.
        for (offset in listOf(1_250_000L, 1_260_000L)) sharing.fix(c,
            com.tunisianprayertimes.mosque.presence.PresenceFix(inside, 100.0, 1000, speedMetersPerSecond = 0.25),
            at + offset, true, age = 800)
        sharing.scope(c, MosquePeriods(null, null, emptyList()))
        sharing.finish(c, at + 1_300_000)
        sharing.awaitWrites()
        val detail = JSONObject(store.keys("SELECT body FROM outbox WHERE kind='walk'").single()).getJSONObject("fields")
        assertEquals("incident", detail.getString("selection"))
        assertEquals("visit_lapsed", detail.getString("incident"))
        assertEquals(10, detail.getJSONArray("points").length())
        val reading = detail.getJSONArray("points").getJSONArray(3)
        assertEquals(800L, reading.getLong(5))
        assertEquals(0.25, reading.getDouble(6), 0.0)
        val heard = detail.getJSONArray("heard")
        assertEquals(2, heard.length())
        assertEquals(1_250_000L, heard.getJSONArray(0).getLong(0) - detail.getJSONArray("points").getJSONArray(0).getLong(0))
        assertEquals(5, heard.getJSONArray(0).length())
        assertEquals(800L, heard.getJSONArray(0).getLong(3))
        val events = detail.getJSONArray("events").let { all -> List(all.length()) { all.getJSONArray(it).getString(1) } }
        assertTrue(events.containsAll(listOf("saver_on", "observing", "availability_lost", "arrival", "activation",
            "visit_quiet", "visit_lapsed", "release")))
        assertEquals(1_200_000L, detail.getJSONArray("silence_window").getLong(1) - detail.getJSONArray("silence_window").getLong(0))
        assertTrue(detail.getBoolean("battery_saver"))
        assertEquals(2, detail.getInt("location_saver_mode"))
        assertFalse(detail.getBoolean("battery_exempt"))
    }

    @Test
    fun aRefusalRecordsNothing() {
        assertTrue(PrefsManager.isFirstRunSilencePending(c))
        store.put("participation", MosqueReportStore.SHARING_OFF)
        assertFalse(MosqueReportStore.enabled(c))
        MosqueMetrics.scheduled(c, listOf(window()), start.minusSeconds(700).toEpochMilli())
        assertTrue(reports().isEmpty())
        assertTrue(store.keys("SELECT key FROM windows").isEmpty())
        store.put("participation", MosqueReportStore.SHARING_ON)
        assertTrue(MosqueReportStore.enabled(c))
    }

    @Test
    fun faultPrecedesOneFinalSummaryAndPreservesOriginalDeviceAndPrayer() {
        store.put("participation", MosqueReportStore.SHARING_ON)
        val w = window()
        MosqueMetrics.scheduled(c, listOf(w), start.minusSeconds(700).toEpochMilli())
        MosqueMetrics.scope(
            c,
            MosquePeriods(null, null, listOf(w)),
            start.toEpochMilli(),
            true,
            emptyList(),
        )
        MosqueMetrics.started(c, start.toEpochMilli())
        MosqueMetrics.fix(c, true, 12.0, 100, true, start.toEpochMilli())
        MosqueMetrics.rule(c, true, false, start.plusSeconds(1).toEpochMilli())
        MosqueMetrics.rule(c, true, false, start.plusSeconds(3).toEpochMilli())
        val early = reports().single()
        assertEquals("fault", early.getString("kind"))
        MosqueMetrics.finish(c, end.toEpochMilli())
        MosqueMetrics.finish(c, end.plusSeconds(2).toEpochMilli())
        val result = reports().single { it.getString("kind") == "summary" }
        assertEquals("FAJR", result.getString("prayer"))
        assertEquals(day.toString(), result.getString("day"))
        assertEquals(2, result.getJSONObject("counts").getInt("activation_failed"))
        assertEquals(1, result.getJSONObject("counts").getInt("expected"))
        assertEquals(early.getString("device_model"), result.getString("device_model"))
        assertEquals(35, result.getInt("android_api_level"))
        assertFalse(result.has("coordinates"))
    }

    @Test
    fun aGpsLookIsCountedByTheCauseThatStartedIt() {
        store.put("participation", MosqueReportStore.SHARING_ON)
        val w = window()
        MosqueMetrics.scheduled(c, listOf(w), start.minusSeconds(700).toEpochMilli())
        MosqueMetrics.scope(c, MosquePeriods(null, null, listOf(w)), start.toEpochMilli(), true, emptyList())
        MosqueMetrics.notes(c, listOf(1_000L to "gps_routine", 1_000L to "precise", 5_000L to "gps_arrival"),
            start.toEpochMilli(), 5_000L, null, false)
        MosqueMetrics.notes(c, listOf(21_000L to "gps_end_time", 21_000L to "gps_fix_none", 21_000L to "balanced",
            30_000L to "look", 30_000L to "precise", 40_000L to "gps_end_other", 40_000L to "gps_fix_lt5",
            40_000L to "balanced"), start.plusSeconds(40).toEpochMilli(), 40_000L, null, false)
        MosqueMetrics.finish(c, end.toEpochMilli())
        val counts = reports().single { it.getString("kind") == "summary" }.getJSONObject("counts")
        assertEquals(1, counts.getInt("gps_routine"))
        assertFalse(counts.has("gps_arrival"))
        assertEquals(20, counts.getInt("gps_seconds_routine"))
        assertEquals(1, counts.getInt("gps_look"))
        assertEquals(10, counts.getInt("gps_seconds_look"))
        assertEquals(1, counts.getInt("gps_end_time"))
        assertEquals(1, counts.getInt("gps_fix_none"))
    }

    @Test
    fun outageDetailsKeepExtraTimeRecoveriesAndFallbacksInThePrayerSummary() {
        store.put("participation", MosqueReportStore.SHARING_ON)
        val w = window()
        MosqueMetrics.scheduled(c, listOf(w), start.minusSeconds(700).toEpochMilli())
        MosqueMetrics.scope(c, MosquePeriods(null, null, listOf(w)), start.toEpochMilli(), true, emptyList())
        val notes = listOf(
            1_000L to "outage_start_balanced", 46_000L to "outage_retry", 47_000L to "outage_retry_accepted",
            102_000L to "outage_callback", 105_999L to "outage_fix_away_le10", 105_999L to "outage_end",
            200_000L to "outage_start_precise", 320_000L to "outage_fallback",
            330_000L to "outage_callback", 331_000L to "outage_fix_unclear_gt30", 351_000L to "timetable_end_away",
            351_000L to "outage_end",
        )
        val power = PhonePower(saver = false, locationMode = 0, screenOn = false, idle = true, exempt = false)
        MosqueMetrics.notes(c, notes, start.plusSeconds(350).toEpochMilli(), 351_000L, power, true)
        MosqueMetrics.finish(c, end.toEpochMilli())
        val report = reports().single { it.getString("kind") == "summary" }
        val counts = report.getJSONObject("counts")
        assertEquals(2, counts.getInt("outage_at_90"))
        assertEquals(1, counts.getInt("outage_fix_90_120"))
        assertEquals(1, counts.getInt("outage_away_90_120"))
        assertEquals(1, counts.getInt("outage_fallback_120"))
        val details = report.getJSONArray("outages")
        assertEquals(2, details.length())
        assertEquals(45, details.getJSONObject(0).getInt("retry_s"))
        assertEquals(104, details.getJSONObject(0).getInt("fix_s"))
        val fallback = details.getJSONObject(1)
        assertEquals(120, fallback.getInt("fallback_s"))
        assertEquals(130, fallback.getInt("callback_after_fallback_s"))
        assertEquals("gt30", fallback.getString("fix_accuracy"))
        assertEquals(151, fallback.getInt("decision_s"))
        assertEquals("away", fallback.getString("decision"))
        assertTrue(fallback.getJSONObject("power").getBoolean("doze"))
    }

    @Test
    fun overlappingWindowsAttributeOneAndroidWriteToSharedCoverage() {
        store.put("participation", MosqueReportStore.SHARING_ON)
        val both = listOf(window(), window(Prayer.ASR))
        MosqueMetrics.scheduled(c, both, start.minusSeconds(700).toEpochMilli())
        MosqueMetrics.scope(c, MosquePeriods(null, null, both), start.toEpochMilli(), true, emptyList())
        MosqueMetrics.rule(c, true, true, start.toEpochMilli())
        MosqueMetrics.rule(c, false, true, end.toEpochMilli())
        MosqueMetrics.finish(c, end.toEpochMilli())
        val summaries = reports().filter { it.getString("kind") == "summary" }
        assertEquals(1, summaries.sumOf { it.getJSONObject("counts").optInt("activation_ok") })
        assertEquals(1, summaries.single { it.getString("prayer") == "SHARED" }.getJSONObject("counts").getInt("release_ok"))
        assertEquals(2, summaries.sumOf { it.getJSONObject("counts").optInt("expected") })
    }

    @Test
    fun graceDoesNotAlertEarlyAndOverdueCleanupDoesNotDuplicateTheSummary() {
        store.put("participation", MosqueReportStore.SHARING_ON)
        val w = window()
        MosqueMetrics.scheduled(c,listOf(w),start.minusSeconds(700).toEpochMilli())
        MosqueMetrics.scope(c,MosquePeriods(null,null,listOf(w)),start.toEpochMilli(),true,emptyList())
        MosqueMetrics.rule(c,true,true,start.toEpochMilli())
        MosqueMetrics.hold(c,true,null)
        MosqueMetrics.finish(c,end.toEpochMilli())
        assertTrue(reports().isEmpty())
        val hard=end.plusSeconds(900).toEpochMilli()
        MosqueMetrics.rule(c,false,false,hard)
        MosqueMetrics.finish(c,hard)
        MosqueMetrics.finish(c,hard+5000)
        MosqueMetrics.rule(c,false,true,hard+6000,cleanup=true)
        MosqueMetrics.finish(c,hard+6000)
        val all=reports()
        assertEquals(1,all.count {it.getString("kind")=="summary"})
        assertEquals(1,all.count {it.getString("kind")=="fault" && it.getJSONObject("counts").has("release_overdue")})
        assertEquals(1,all.count {it.getString("kind")=="recovery"})
    }

    @Test
    fun missingAndSkippedWindowsAreDifferent() {
        store.put("participation", MosqueReportStore.SHARING_ON)
        MosqueMetrics.scheduled(
            c,
            listOf(window(), window(Prayer.ASR)),
            start.minusSeconds(700).toEpochMilli(),
        )
        MosqueMetrics.dismiss(c, listOf("ASR@" + day))
        MosqueMetrics.finish(c, end.toEpochMilli())
        val summary = reports().associate { it.getString("prayer") to it.getJSONObject("counts") }
        assertEquals(1, summary.getValue("FAJR").getInt("missed_start"))
        assertEquals(0, summary.getValue("ASR").optInt("missed_start"))
    }
}
