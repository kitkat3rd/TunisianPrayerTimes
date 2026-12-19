package com.tunisianprayertimes.mosque

import com.tunisianprayertimes.pendingIntent
import android.app.AlarmManager
import android.app.Application
import android.content.Intent
import com.tunisianprayertimes.DelayMode
import com.tunisianprayertimes.Prayer
import com.tunisianprayertimes.PrayerSilenceConfig
import com.tunisianprayertimes.PrayerTimesRepository
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.ScheduleRefreshCoordinator
import com.tunisianprayertimes.SilenceReceiver
import com.tunisianprayertimes.SilenceScheduler
import com.tunisianprayertimes.SilenceWindowEdit
import com.tunisianprayertimes.ui.persistPrayerSilenceConfig
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class, shadows = [AvailablePlayServices::class],
    instrumentedPackages = ["com.google.android.gms.common"])
class MosqueSilenceWindowEditTest : MosqueGraceFixture() {
    private val friday = LocalDate.of(2026, 12, 11)
    private val prayer = Prayer.JOMOAA
    private val original = PrayerSilenceConfig(
        delayMode = DelayMode.FIXED_TIME, delayFixedHour = 13, delayFixedMinute = 37, endOffsetMinutes = 45,
    )

    @Before fun arrangeFridaySchedule() {
        wall = clockTime(12, 45)
        Prayer.entries.filter { it != prayer }.forEach { PrefsManager.setPrayerSilenceEnabled(context, it, false) }
        PrefsManager.setJumuaTime(context, PrayerTimesRepository.place(context), LocalTime.of(13, 36))
        PrefsManager.setConfig(context, prayer, original)
        SilenceScheduler.scheduleAll(context)
    }

    @Test fun savingAnAlreadyOpenFridayWindowStartsLocationAndChecksPresence() {
        advanceTo(clockTime(13, 22, 47))
        sync(saveStart(0))

        assertNull(alarm("com.tunisianprayertimes.ACTION_SILENCE"))
        assertNull(alarm(SilenceScheduler.ACTION_MOSQUE_OBSERVE))
        assertNull(alarm(MosqueControlReceiver.RECHECK_EDIT))
        assertEquals(clockTime(14, 21).toEpochMilli(), alarm("com.tunisianprayertimes.ACTION_UNSILENCE")?.triggerAtMs)
        assertServiceStart()

        window = requireNotNull(SilenceScheduler.windowOf(context, prayer, friday))
        val plan = requireNotNull(AdaptiveMosqueMonitor.reconcile(context))
        assertTrue(plan.highAccuracy)
        token = plan.token
        val savedAt = Duration.between(window.end, wall).seconds
        assertFalse(requested())
        fix(savedAt + 1, inside = false)
        assertFalse(requested())
        fix(savedAt + 4)
        assertTrue(requested())
    }

    @Test fun savingBeforeTheStartKeepsTheNormalAlarm() {
        advanceTo(clockTime(12, 59, 59))
        sync(saveStart(0))
        assertNull(shadowOf(context).nextStartedService)
        assertNull(alarm(MosqueControlReceiver.RECHECK_EDIT))
        val start = requireNotNull(alarm("com.tunisianprayertimes.ACTION_SILENCE"))
        assertEquals(clockTime(13, 0).toEpochMilli(), start.triggerAtMs)

        advanceTo(clockTime(13, 0))
        SilenceReceiver().onReceive(context, Intent(shadowOf(start.pendingIntent).savedIntent))
        assertServiceStart()
    }

    @Test fun queuedSaveStartsLocationWhenReschedulingReachesTheExactStart() {
        advanceTo(clockTime(12, 59, 59))
        val edit = saveStart(0)
        advanceTo(clockTime(13, 0))
        sync(edit)
        assertServiceStart()
        assertNull(alarm(MosqueControlReceiver.RECHECK_EDIT))
    }

    @Test fun lockingBeforeTheCheckUsesTheScopedAlarm() {
        advanceTo(clockTime(13, 22, 47))
        sync(saveStart(0), visible = false)
        assertNull(shadowOf(context).nextStartedService)
        assertNotNull(alarm(MosqueControlReceiver.RECHECK_EDIT))
        deliverEditRecheck()
        assertServiceStart()
        assertFalse(requested())
    }

    @Test fun aRecheckForTheOldEditCannotStartTheNewWindowOfTheSamePrayer() {
        advanceTo(clockTime(13, 22, 47))
        sync(saveStart(0), visible = false)
        saveStart(5)
        deliverEditRecheck()
        assertNull(shadowOf(context).nextStartedService)
        assertNull(AdaptiveMosqueMonitor.reconcile(context))
    }

    @Test fun savingTheEndWhileTheStartEditIsQueuedChecksTheLatestWindow() {
        advanceTo(clockTime(13, 22, 47))
        val startEdit = saveStart(0)
        val endEdit = requireNotNull(SilenceWindowEdit.record(context, prayer) {
            val saved = PrefsManager.getEffectiveConfig(context, prayer, PrayerTimesRepository.place(context), friday)
            persistPrayerSilenceConfig(context, prayer, saved.copy(endOffsetMinutes = 54), prayerDay = friday)
        })
        sync(startEdit)
        assertNull(shadowOf(context).nextStartedService)
        sync(endEdit)
        assertServiceStart()
    }

    @Test fun dismissingTheWindowBeforeTheAlarmKeepsThePhoneAudible() {
        advanceTo(clockTime(13, 22, 47))
        sync(saveStart(0), visible = false)
        SilenceScheduler.dismissCurrentWindows(context)
        deliverEditRecheck()
        assertNull(shadowOf(context).nextStartedService)
        assertFalse(requested())
    }

    @Test fun changingTheFridayPrayerTimeCanOpenAnAdhanRelativeWindow() {
        val place = PrayerTimesRepository.place(context)
        PrefsManager.setConfig(context, prayer, PrayerSilenceConfig(endOffsetMinutes = 45))
        advanceTo(clockTime(13, 22, 47))
        val edit = requireNotNull(SilenceWindowEdit.record(context, prayer) {
            PrefsManager.setJumuaTime(context, place, LocalTime.of(13, 0))
        })
        sync(edit)
        assertServiceStart()
    }

    private fun clockTime(hour: Int, minute: Int, second: Int = 0): Instant =
        friday.atTime(hour, minute, second).atZone(PrayerTimesRepository.place(context).zone).toInstant()

    private fun advanceTo(time: Instant) {
        ShadowSystemClock.advanceBy(Duration.between(wall, time))
        wall = time
    }

    private fun saveStart(minute: Int): SilenceWindowEdit =
        requireNotNull(SilenceWindowEdit.record(context, prayer) {
            persistPrayerSilenceConfig(context, prayer, original.copy(delayFixedMinute = minute), prayerDay = friday)
        })

    private fun sync(edit: SilenceWindowEdit, visible: Boolean = true) = runBlocking {
        ScheduleRefreshCoordinator.syncSilenceAfterEdit(context, edit) { visible }
    }

    private fun alarm(action: String) =
        shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms.singleOrNull { alarm ->
            alarm.pendingIntent?.let { shadowOf(it).savedIntent.action } == action
        }

    private fun deliverEditRecheck() {
        val pending = requireNotNull(alarm(MosqueControlReceiver.RECHECK_EDIT)?.pendingIntent)
        advanceTo(wall.plusSeconds(1))
        MosqueControlReceiver().onReceive(context, Intent(shadowOf(pending).savedIntent))
    }

    private fun assertServiceStart() {
        assertEquals(MosqueObservationService::class.java.name, shadowOf(context).nextStartedService?.component?.className)
    }
}
