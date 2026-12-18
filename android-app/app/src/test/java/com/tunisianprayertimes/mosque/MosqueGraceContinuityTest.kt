package com.tunisianprayertimes.mosque

import com.tunisianprayertimes.pendingIntent
import android.app.AlarmManager
import android.app.Application
import android.content.Intent
import com.tunisianprayertimes.AndroidAutoConnection
import com.tunisianprayertimes.AndroidAutoSilenceTest.ProjectionProvider
import com.tunisianprayertimes.Prayer
import com.tunisianprayertimes.PrayerSilenceConfig
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.SilenceModeController
import com.tunisianprayertimes.SilenceReceiver
import com.tunisianprayertimes.SilenceScheduler
import com.tunisianprayertimes.mosque.presence.AutomaticSilenceMode
import com.tunisianprayertimes.mosque.presence.PresenceState
import com.tunisianprayertimes.mosque.presence.GeoPoint
import com.tunisianprayertimes.mosque.presence.SilencePolygon
import com.tunisianprayertimes.silence.SilenceWindow
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class, shadows = [AvailablePlayServices::class],
    instrumentedPackages = ["com.google.android.gms.common"])
class MosqueGraceContinuityTest : MosqueGraceFixture() {
    @Test fun earlyDhuhrWakeAndModeSwitchRecoverBeforePrayerStarts() {
        PrefsManager.setConfig(context, Prayer.DHUHR, PrayerSilenceConfig(delayMinutes = 5, endOffsetMinutes = 30))
        window = requireNotNull(SilenceScheduler.windowOf(context, Prayer.DHUHR, LocalDate.of(2026, 6, 1)))
        val early = MosquePeriods.earlyStart(window)
        wall = Instant.ofEpochMilli(early - 78_312)
        SilenceScheduler.scheduleAll(context)
        val alarms = shadowOf(context.getSystemService(AlarmManager::class.java))
        fun alarm(action: String, time: Long) = alarms.scheduledAlarms.single {
            shadowOf(it.pendingIntent).savedIntent.action == action && it.triggerAtMs == time
        }
        fun deliver(intent: Intent) = SilenceReceiver().onReceive(context, Intent(intent))
        val observe = alarm(SilenceScheduler.ACTION_MOSQUE_OBSERVE, early)
        deliver(shadowOf(observe.pendingIntent).savedIntent)
        assertNull(AdaptiveMosqueMonitor.reconcile(context))
        assertFalse(requested())
        val retryAction = SilenceScheduler.ACTION_MOSQUE_OBSERVE_RETRY
        val retry = alarm(retryAction, early)
        assertEquals(early, requireNotNull(retry.alarmClockInfo).triggerTime)
        val retryIntent = Intent(shadowOf(retry.pendingIntent).savedIntent)

        // Even a second early delivery cannot recursively schedule another alarm.
        context.getSystemService(AlarmManager::class.java).cancel(requireNotNull(retry.pendingIntent))
        deliver(retryIntent)
        assertFalse(alarms.scheduledAlarms.any { shadowOf(it.pendingIntent).savedIntent.action == retryAction })
        assertNull(AdaptiveMosqueMonitor.reconcile(context))

        deliver(shadowOf(observe.pendingIntent).savedIntent)
        wall = Instant.ofEpochMilli(early + 1)
        SilenceScheduler.scheduleAll(context)
        deliver(shadowOf(alarm(retryAction, early).pendingIntent).savedIntent)
        val firstVisit = requireNotNull(AdaptiveMosqueMonitor.reconcile(context)).token
        assertTrue(SilenceCoordinator.switchMode(context, AutomaticSilenceMode.TIME_ONLY))
        assertTrue(SilenceCoordinator.switchMode(context, AutomaticSilenceMode.TIME_AND_MOSQUE))
        MosqueSilenceMonitor.reconcile(context, canStart = true)
        token = requireNotNull(AdaptiveMosqueMonitor.reconcile(context)).token
        assertTrue(token != firstVisit)
        assertNull(MosqueSilenceMonitor.plan(context, firstVisit))

        val start = window.start.toEpochMilli()
        val startOffset = Duration.between(window.end, window.start).seconds
        at(startOffset)
        deliver(shadowOf(alarm("com.tunisianprayertimes.ACTION_SILENCE", start).pendingIntent).savedIntent)
        fix(startOffset + 1, inside = false)
        assertFalse(requested())
        fix(startOffset + 5)
        assertTrue(requested())
    }

    @Test fun switchingMosqueDetectionBackOnHonorsAnExplicitPrayerSkip() {
        begin(Prayer.DHUHR)
        MosqueSilenceMonitor.skip(context, setOf(MosquePrayerActions.key(window)))
        assertTrue(SilenceCoordinator.switchMode(context, AutomaticSilenceMode.TIME_ONLY))
        assertTrue(SilenceCoordinator.switchMode(context, AutomaticSilenceMode.TIME_AND_MOSQUE))
        MosqueSilenceMonitor.reconcile(context, canStart = true)
        assertTrue(SilenceScheduler.isDismissed(context, window.prayer, window.prayerDay))
        assertNull(AdaptiveMosqueMonitor.reconcile(context))
        assertFalse(requested())
    }

    @Test fun enablingTheMasterSwitchRestartsTheAlreadySelectedMosqueMethod() {
        begin(Prayer.DHUHR)
        PrefsManager.setEnabled(context, false)
        assertNull(plan())
        assertTrue(PrefsManager.activateConfiguredSilence(context, AutomaticSilenceMode.TIME_AND_MOSQUE, firstRun = false))
        val fresh = requireNotNull(AdaptiveMosqueMonitor.reconcile(context, canStart = true))
        assertTrue(token != fresh.token)
        assertFalse(requested())
    }

    @Test fun changingAnotherSavedAreaKeepsTheVisitorAndInvalidatesTheOldProvider() {
        begin()
        confirm()
        val original = token
        val other = SilencePolygon(listOf(GeoPoint(1.0, 1.0), GeoPoint(1.0, 1.001), GeoPoint(1.001, 1.001)))
        PrivateSilenceAreaStore.save(context, AreaDraft("other", "Other hall", ""), listOf(other))
        assertNull(MosqueSilenceMonitor.plan(context, original))
        val kept = requireNotNull(AdaptiveMosqueMonitor.reconcile(context))
        assertEquals(PresenceState.VISIT_CONFIRMED, kept.state)
        assertEquals(2, kept.areas.size)
        assertTrue(requested())
        PrivateSilenceAreaStore.setEnabled(context, "hall", false)
        assertFalse(requested())
        assertNull(MosqueSilenceMonitor.plan(context, kept.token))
    }

    @Test fun endingManualSilenceBeforeMaghribKeepsObservationThroughTheStartAlarm() {
        PrefsManager.setConfig(context, Prayer.MAGHRIB,
            PrayerSilenceConfig(delayMinutes = 3, endOffsetMinutes = 30))
        begin(Prayer.MAGHRIB, secondsBeforeEnd = 34 * 60L)
        assertFalse(MosqueSilenceMonitor.hasWindow(context))
        fix(-34 * 60L, inside = false)
        assertTrue(SilenceModeController.setManualSilent(context))
        assertTrue(SilenceModeController.setManualNormal(context))
        assertFalse(PrefsManager.isManualSilenceActive(context))

        at(-27 * 60L)
        assertEquals(window.start, wall)
        SilenceReceiver().onReceive(context, Intent("com.tunisianprayertimes.ACTION_SILENCE")
            .putExtra(SilenceScheduler.EXTRA_PRAYER, window.prayer.name)
            .putExtra(SilenceScheduler.EXTRA_PRAYER_DAY, window.prayerDay.toEpochDay()))
        assertEquals(token, requireNotNull(plan()).token)
        assertFalse(requested())
        fix(-27 * 60L + 1)
        assertTrue(requested())
    }

    @Test fun aLocationRefreshMovingMaghribEarlierKeepsTheRunningObservation() {
        Prayer.entries.forEach {
            PrefsManager.setPrayerSilenceEnabled(context, it, it == Prayer.MAGHRIB)
        }
        PrefsManager.setDelegationId(context, 391) // El Omrane
        PrefsManager.setConfig(context, Prayer.MAGHRIB,
            PrayerSilenceConfig(delayMinutes = 3, endOffsetMinutes = 30))
        val beforePrayer = -34 * 60L
        begin(Prayer.MAGHRIB, secondsBeforeEnd = -beforePrayer)
        fix(beforePrayer, inside = false)
        SilenceScheduler.scheduleAll(context)
        val alarms = shadowOf(context.getSystemService(AlarmManager::class.java))
        val startAction = "com.tunisianprayertimes.ACTION_SILENCE"
        val startAlarm = alarms.scheduledAlarms.single {
            it.triggerAtMs == window.start.toEpochMilli() && shadowOf(it.pendingIntent).savedIntent.action == startAction
        }
        val startOffset = Duration.between(window.end, window.start).seconds
        at(startOffset)
        SilenceReceiver().onReceive(context, Intent(shadowOf(startAlarm.pendingIntent).savedIntent))
        val originalPlan = requireNotNull(plan())
        assertTrue(originalPlan.highAccuracy)
        assertFalse(requested())

        // The prayer-start location refresh saved a place whose timetable is one minute earlier.
        PrefsManager.setDelegationId(context, 389) // Cité El Khadra
        val revised = requireNotNull(SilenceScheduler.windowOf(context, window.prayer, window.prayerDay))
        assertEquals(window.start.minusSeconds(60), revised.start)
        assertEquals(window.end.minusSeconds(60), revised.end)
        SilenceScheduler.scheduleAll(context)

        val continued = requireNotNull(plan()) { "The reschedule stopped the running Maghrib observation" }
        assertEquals(token, continued.token)
        assertEquals(originalPlan.generation, continued.generation)
        assertEquals(originalPlan.endElapsed - 60_000, continued.endElapsed)
        fix(startOffset + 1, inside = false)
        assertFalse(requested())
        fix(startOffset + 5)
        assertTrue(requested())
        fix(startOffset + 13)
        fix(startOffset + 21)
        assertEquals(PresenceState.VISIT_CONFIRMED, requireNotNull(plan()).state)
    }

    @Test fun aLocationRefreshMovingMaghribEarlierKeepsAnAlreadyConfirmedVisitSilent() {
        PrefsManager.setDelegationId(context, 391) // El Omrane
        PrefsManager.setConfig(context, Prayer.MAGHRIB, PrayerSilenceConfig(endOffsetMinutes = 30))
        begin(Prayer.MAGHRIB, secondsBeforeEnd = 120)
        fix(-120)
        fix(-112)
        fix(-104)
        assertEquals(PresenceState.VISIT_CONFIRMED, requireNotNull(plan()).state)
        assertTrue(requested())

        // The last indoor fix still supports the visit but is too old to activate a fresh silence.
        at(-65)
        PrefsManager.setDelegationId(context, 389) // Cité El Khadra
        SilenceScheduler.scheduleAll(context)

        assertEquals(token, requireNotNull(plan()).token)
        assertTrue(requested())
    }

    @Test fun endingManualSilenceDuringAnActiveMosqueSilenceDismissesThatPrayer() {
        begin()
        confirm()
        assertTrue(SilenceModeController.setManualSilent(context))
        assertTrue(SilenceModeController.setManualNormal(context))

        assertFalse(PrefsManager.isManualSilenceActive(context))
        assertFalse(requested())
        assertTrue(SilenceScheduler.isDismissed(context, window.prayer, window.prayerDay))
        assertNull(plan())
    }

    @Test fun lateEndAlarmKeepsTheOriginalDeadline() {
        begin()
        confirm()
        endAlarm(45)

        assertTrue(requested())
        assertEquals(window.end.plusSeconds(900).toEpochMilli(), MosqueSilenceMonitor.endWall(context))
    }

    @Test fun disconnectingAndroidAutoCannotRestartAReleasedVisitDuringGrace() {
        val projection = Robolectric.setupContentProvider(ProjectionProvider::class.java, AndroidAutoConnection.AUTHORITY)
        begin()
        confirm()
        endAlarm()
        assertTrue(requested())

        projection.state = 2
        SilenceModeController.reconcileAndroidAutoSilence(context)
        assertFalse(requested())
        projection.state = 0
        at(1)
        // A new rule write journals its intent before validating the visit.
        assertFalse(SilenceCoordinator.set(context, SilenceOwner.MOSQUE, true))
        MosqueSilenceMonitor.reconcile(context, canStart = true, deliberate = true)
        assertFalse(requested())
    }

    @Test fun movingTheScheduledEndBreaksTheOldOccurrenceAuthorization() {
        PrefsManager.setConfig(context, Prayer.ISHA, PrayerSilenceConfig(afterMinutes = 30))
        begin()
        confirm()
        endAlarm()
        assertTrue(requested())

        PrefsManager.setConfig(context, Prayer.ISHA, PrayerSilenceConfig(afterMinutes = 25))
        val changed = requireNotNull(SilenceScheduler.windowOf(context, Prayer.ISHA, window.prayerDay))
        assertEquals(window.end.minusSeconds(300), changed.end)
        MosqueSilenceMonitor.reconcile(context, canStart = true)
        assertFalse(requested())
    }

    @Test fun overlappingNominalPrayersUseTheLaterEndAndKeepItsOwnDismissalTarget() {
        val isha = setEveningWindows(maghribEndAfterIshaStart = 1, ishaDuration = 3)
        begin(Prayer.MAGHRIB)
        confirm() // Both prayers are active.
        endAlarm()
        assertTrue(requested())
        assertTrue(MosqueSilenceMonitor.hasWindow(context))
        fix(60)
        fix(119)
        at(120)
        MosqueSilenceMonitor.reconcile(context)

        assertTrue(requested())
        assertFalse(MosqueSilenceMonitor.hasWindow(context))
        assertEquals(isha.end.plusSeconds(900).toEpochMilli(), MosqueSilenceMonitor.endWall(context))
        MosqueSilenceMonitor.skip(context, setOf(MosquePrayerActions.key(isha)))
        assertFalse(requested())
    }

    @Test fun staleAndPartialSkipActionsPreserveTheRemainingPrayerDuringGrace() {
        val isha = setEveningWindows(maghribEndAfterIshaStart = 2, ishaDuration = 2)
        begin(Prayer.MAGHRIB)
        assertEquals(isha.end, window.end)
        confirm()
        endAlarm()
        val staleKey = "${Prayer.ISHA}@${isha.prayerDay.minusDays(1)}"
        val maghribKey = MosquePrayerActions.key(window)
        val ishaKey = MosquePrayerActions.key(isha)

        fun skip(key: String) {
            val intent = Intent(MosqueControlReceiver.SKIP)
                .putStringArrayListExtra("occurrences", arrayListOf(key))
            MosqueControlReceiver().onReceive(context, intent)
        }
        fun targets() = AdaptiveMosqueMonitor.periods(context).targets.map(MosquePrayerActions::key).toSet()

        assertEquals(setOf(maghribKey, ishaKey), targets())
        skip(staleKey)
        assertFalse(MosqueSilenceMonitor.isDismissed(context, staleKey))
        assertEquals(setOf(maghribKey, ishaKey), targets())
        assertEquals(token, requireNotNull(plan()).token)
        assertTrue(requested())

        skip(maghribKey)
        assertTrue(MosqueSilenceMonitor.isDismissed(context, maghribKey))
        assertEquals(setOf(ishaKey), targets())
        assertEquals(token, requireNotNull(plan()).token)
        assertTrue(requested())
        skip(ishaKey)
        assertFalse(requested())
        assertNull(plan())
    }

    @Test fun missingAnEntireLaterPrayerCannotGrantAnotherGracePeriod() {
        val isha = setEveningWindows(maghribEndAfterIshaStart = -14, ishaDuration = 1)
        begin(Prayer.MAGHRIB)
        confirm()
        endAlarm()
        for (second in 60L..780L step 60L) fix(second)
        fix(825)
        assertTrue(requested())
        assertTrue(wall < isha.start)
        // The last fix is only 76 seconds old, but the next callback missed Isha entirely.
        endAlarm(901)
        assertTrue(wall > isha.end)
        assertFalse(requested())
        assertNull(plan())
    }

    @Test fun aNewNominalWindowCanSilenceAfterThePreviousVisitLostItsGrace() {
        val isha = setEveningWindows(maghribEndAfterIshaStart = -1, ishaDuration = 3)
        begin(Prayer.MAGHRIB)
        confirm()
        endAlarm()
        assertTrue(requested())
        SilenceCoordinator.releaseAutoRules(context)
        MosqueSilenceMonitor.reconcile(context)
        assertFalse(requested())

        at(60)
        assertEquals(isha.start, wall)
        token = requireNotNull(AdaptiveMosqueMonitor.reconcile(context, canStart = true)).token
        fix(60)
        fix(68)
        fix(76)
        assertTrue(requested())
        assertTrue(MosqueSilenceMonitor.hasWindow(context))
    }

    private fun setEveningWindows(maghribEndAfterIshaStart: Int, ishaDuration: Int): SilenceWindow {
        Prayer.entries.forEach {
            PrefsManager.setPrayerSilenceEnabled(context, it, it == Prayer.MAGHRIB || it == Prayer.ISHA)
        }
        PrefsManager.setConfig(context, Prayer.ISHA, PrayerSilenceConfig(afterMinutes = ishaDuration))
        val day = LocalDate.of(2026, 6, 1)
        val isha = requireNotNull(SilenceScheduler.windowOf(context, Prayer.ISHA, day))
        val maghrib = requireNotNull(SilenceScheduler.windowOf(context, Prayer.MAGHRIB, day))
        val offset = Duration.between(maghrib.adhan, isha.start).toMinutes().toInt() + maghribEndAfterIshaStart
        PrefsManager.setConfig(context, Prayer.MAGHRIB, PrayerSilenceConfig(endOffsetMinutes = offset))
        return isha
    }
}
