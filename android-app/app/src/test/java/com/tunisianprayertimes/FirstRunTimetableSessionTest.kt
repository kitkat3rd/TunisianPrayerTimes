package com.tunisianprayertimes

import android.app.Application
import android.content.Context
import android.os.Bundle
import androidx.test.core.app.ApplicationProvider
import com.tunisianprayertimes.mosque.MosqueReportStore
import com.tunisianprayertimes.place.PrayerPlace
import java.time.LocalDate
import java.time.ZoneOffset
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class FirstRunTimetableSessionTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val store get() = MosqueReportStore.get(context)
    private val firstDay = LocalDate.now(ZoneOffset.UTC).minusDays(1)
    private var now = 4_000L
    private var day = firstDay
    private val task = 47

    // A release build asks first. These tests follow a person who agrees during onboarding.
    @Before fun startWithoutSharing() {
        store.put("participation", MosqueReportStore.SHARING_OFF)
    }

    private fun open(fresh: Boolean = true, saved: Bundle? = null) =
        FirstRunTimetableSession.open(context, task, fresh, saved, { now }, { day.toString() })

    private fun sharing(enabled: Boolean, taskId: Int = task) {
        store.put("participation", if (enabled) MosqueReportStore.SHARING_ON else "off")
        if (!enabled) store.clearMetrics()
        FirstRunTimetableSession.sharingChangedInTask(taskId, enabled)
    }

    private fun reports(): List<JSONObject> {
        store.sealAppCounts(System.currentTimeMillis())
        return store.keys("SELECT body FROM outbox WHERE kind=?", MosqueReportStore.APP_METRICS)
            .map(::JSONObject)
            .filter { it.getString("feature") == "onboarding" }
    }

    private fun totals(): Map<String, Int> {
        val result = mutableMapOf<String, Int>()
        reports().forEach { report ->
            assertEquals(firstDay.toString(), report.getString("day"))
            assertEquals(BuildConfig.VERSION_CODE, report.getInt("build"))
            val counts = report.getJSONObject("counts")
            for (key in counts.keys()) result[key] = result.getOrDefault(key, 0) + counts.getInt(key)
        }
        return result
    }

    @Test
    fun eligibleStartIsCommittedBeforeAUserReturnsOrSeesATimetable() {
        assertNull(open(fresh = false))
        assertNull(open(saved = Bundle()))
        requireNotNull(open())
        assertTrue(reports().isEmpty())
        sharing(true)
        sharing(true)
        assertEquals(mapOf("started" to 1), totals())
        assertNull(open()) // A new task cannot finish an abandoned one.
    }

    @Test
    fun validRowsUseTheOriginalConsentedCohortAcrossRecreationAndMidnight() {
        val original = requireNotNull(open())
        now += 60_000  // Onboarding time before agreement is excluded.
        sharing(true)
        val initial = PrefsManager.getPlace(context)
        now += 9_999
        original.timetableShown(context, initial, confirmed = true, hasPrayerTime = true)
        PrefsManager.completeFirstRun(context, FirstRunPlaceChoice.Browse(initial, label = null))
        original.timetableShown(context, initial, confirmed = true, hasPrayerTime = true)
        original.timetableShown(context, initial, confirmed = false, hasPrayerTime = false)
        original.timetableShown(context, initial, confirmed = false, hasPrayerTime = true)
        val state = Bundle().also(original::save)
        original.detach()
        day = firstDay.plusDays(1)
        val restored = requireNotNull(open(fresh = false, saved = state))
        restored.timetableShown(context, initial, confirmed = false, hasPrayerTime = true)
        val chosen = PrayerPlace.Inm(999)
        PrefsManager.setDelegationId(context, chosen.delegationId)
        restored.timetableShown(context, initial, confirmed = true, hasPrayerTime = true)
        restored.timetableShown(context, chosen, confirmed = true, hasPrayerTime = false)
        now += 20_001
        restored.timetableShown(context, chosen, confirmed = true, hasPrayerTime = true)
        restored.timetableShown(context, chosen, confirmed = true, hasPrayerTime = true)
        assertEquals(mapOf(
            "started" to 1, "suggested" to 1, "suggested_0_9s" to 1,
            "confirmed" to 1, "confirmed_30_59s" to 1,
        ), totals())
        assertNull(open(saved = state))
    }

    @Test
    fun openingSettingsOutsideTheFirstTaskOrAfterViewingTimesCannotBackfill() {
        val session = requireNotNull(open())
        val state = Bundle().also(session::save)
        sharing(true, taskId = task + 1)
        assertTrue(reports().isEmpty())
        session.detach()
        val restored = requireNotNull(open(fresh = false, saved = state))
        val shown = PrefsManager.getPlace(context)
        PrefsManager.markFirstLaunchDone(context)
        restored.timetableShown(context, shown, confirmed = true, hasPrayerTime = true)
        sharing(true)
        assertTrue(reports().isEmpty())
    }

    @Test
    fun recreationWhileOffCanEnrollBeforeTheTimetable() {
        val original = requireNotNull(open())
        val state = Bundle().also(original::save)
        original.detach()
        val restored = requireNotNull(open(fresh = false, saved = state))
        val chosen = PrayerPlace.Inm(999)
        PrefsManager.markFirstLaunchDone(context)
        PrefsManager.setDelegationId(context, chosen.delegationId)
        sharing(true)
        restored.timetableShown(context, chosen, confirmed = true, hasPrayerTime = true)
        assertEquals(mapOf("started" to 1, "confirmed" to 1, "confirmed_0_9s" to 1), totals())
    }

    @Test
    fun optOutPurgesTheStartAndClosesItsSavedTask() {
        val session = requireNotNull(open())
        sharing(true)
        val state = Bundle().also(session::save)
        assertEquals(mapOf("started" to 1), totals())
        sharing(false)
        assertTrue(reports().isEmpty())
        sharing(true)
        assertNull(open(fresh = false, saved = state))
        assertTrue(reports().isEmpty())
    }

    @Test
    fun failedCounterWriteCannotAdvanceTheTaskAlone() {
        val session = requireNotNull(open())
        store.db.execSQL(
            """CREATE TRIGGER fail_counter BEFORE INSERT ON app_counts
               BEGIN SELECT RAISE(ABORT, 'fixture'); END"""
        )
        sharing(true)
        store.db.execSQL("DROP TRIGGER fail_counter")
        sharing(true)
        assertEquals(mapOf("started" to 1), totals())
        val shown = PrefsManager.getPlace(context)
        PrefsManager.markFirstLaunchDone(context)
        store.db.execSQL(
            """CREATE TRIGGER fail_confirmation BEFORE INSERT ON app_counts
               BEGIN SELECT RAISE(ABORT, 'fixture'); END"""
        )
        session.timetableShown(context, shown, confirmed = true, hasPrayerTime = true)
        store.db.execSQL("DROP TRIGGER fail_confirmation")
        session.timetableShown(context, shown, confirmed = true, hasPrayerTime = true)
        assertEquals(mapOf("started" to 1, "confirmed" to 1, "confirmed_0_9s" to 1), totals())
    }
}
