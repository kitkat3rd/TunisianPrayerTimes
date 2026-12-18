package com.tunisianprayertimes.wake

import com.tunisianprayertimes.pendingIntent
import android.app.AlarmManager
import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.tunisianprayertimes.OffsetDirection
import com.tunisianprayertimes.platform.SharedAndroid
import com.tunisianprayertimes.platform.SilenceController
import com.tunisianprayertimes.platform.TimerScheduler
import com.tunisianprayertimes.Prayer
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.PrayerWakeConfig
import com.tunisianprayertimes.PrayerWakeSubAlarm
import com.tunisianprayertimes.WakeMainAlarmConfig
import com.tunisianprayertimes.WakeMainAlarmMode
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
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26])
class AwakeCheckDisableTest {
    private lateinit var context: Context
    private lateinit var repository: PrayerWakeRepository
    private lateinit var shadowAlarmManager: ShadowAlarmManager

    @Before
    fun setup() = runBlocking {
        // AwakeCheckScheduler.isPending drops a check scheduled before boot, the wall clock less elapsedRealtime. Here
        // the wall clock is real time but elapsedRealtime starts near 100 ms and stands still, so a check became "from
        // before boot", and its one-off was deleted, once that much real time had passed (CI, 18 Dec 2026). An hour
        // since boot, set before anything is scheduled, keeps the two clocks as a phone has them.
        ShadowSystemClock.advanceBy(Duration.ofHours(1))
        context = ApplicationProvider.getApplicationContext()
        // What the app's start-up wires for this, without the background work it also launches (robolectric.properties).
        SharedAndroid.init(context)
        SilenceController.init(context)
        TimerScheduler.init(context)
        // These checks are due minutes from the real clock: with prayer-time silence on (the default), one due in a
        // prayer's window is dropped before it starts, and the test failed around Dhuhr (CI, 18 Dec 2026).
        PrefsManager.setEnabled(context, false)
        repository = PrayerWakeRepository(context)
        repository.clearAllWakeConfigs()
        shadowAlarmManager = Shadows.shadowOf(context.getSystemService(Context.ALARM_SERVICE) as AlarmManager)
    }

    @Test
    fun disablingAlarmCancelsItsPendingAwakeCheckAndPreservesOtherAlarms() = runBlocking {
        val alarm = PrayerWakeConfig(id = "alarm-to-disable", prayer = Prayer.FAJR, enabled = true)
        val otherAlarm = PrayerWakeConfig(id = "other-alarm", prayer = Prayer.FAJR, enabled = true)
        repository.saveWakeConfig(alarm)
        repository.saveWakeConfig(otherAlarm)
        scheduleAwakeCheck(wakeMainEventId(alarm.id))
        scheduleAwakeCheck(wakeMainEventId(otherAlarm.id))
        assertEquals(2, shadowAlarmManager.scheduledAlarms.size)

        repository.saveWakeConfig(alarm.copy(enabled = false))

        assertFalse(requireNotNull(repository.getWakeAlarm(alarm.id)).enabled)
        assertEquals(setOf(wakeMainEventId(otherAlarm.id)), scheduledEventIds())
    }

    @Test
    fun disablingLegacyConfigWithoutIdCancelsResolvedAlarmsAwakeCheck() = runBlocking {
        val alarm = PrayerWakeConfig(id = "existing-alarm", prayer = Prayer.FAJR, enabled = true)
        repository.saveWakeConfig(alarm)
        scheduleAwakeCheck(wakeMainEventId(alarm.id))

        repository.saveWakeConfig(alarm.copy(id = "", enabled = false))

        assertTrue(shadowAlarmManager.scheduledAlarms.isEmpty())
    }

    @Test
    fun disablingAlarmAlsoCancelsFollowUpsForRemovedSubAlarms() = runBlocking {
        val alarm = PrayerWakeConfig(
            id = "alarm-with-sub",
            prayer = Prayer.FAJR,
            enabled = true,
            subAlarms = listOf(PrayerWakeSubAlarm("old-sub", 5, OffsetDirection.AFTER)),
        )
        repository.saveWakeConfig(alarm)
        scheduleAwakeCheck(wakeSubAlarmEventId(alarm.id, "old-sub"))

        repository.saveWakeConfig(alarm.copy(enabled = false, subAlarms = emptyList()))

        assertTrue(shadowAlarmManager.scheduledAlarms.isEmpty())
    }

    @Test
    fun editingEnabledAlarmPreservesItsPendingAwakeCheck() = runBlocking {
        val alarm = PrayerWakeConfig(id = "enabled-alarm", prayer = Prayer.FAJR, enabled = true)
        repository.saveWakeConfig(alarm)
        scheduleAwakeCheck(wakeMainEventId(alarm.id))

        repository.saveWakeConfig(alarm.copy(title = "Updated title"))

        assertEquals(setOf(wakeMainEventId(alarm.id)), scheduledEventIds())
    }

    @Test
    fun alreadyDeliveredAwakeCheckDoesNotStartAfterParentIsDisabled() = runBlocking {
        val alarm = PrayerWakeConfig(id = "disabled-parent", prayer = Prayer.FAJR, enabled = true)
        repository.saveWakeConfig(alarm)
        scheduleAwakeCheck(wakeMainEventId(alarm.id))
        val deliveredIntent = Intent(Shadows.shadowOf(shadowAlarmManager.scheduledAlarms.single().pendingIntent).savedIntent)
        repository.saveWakeConfig(alarm.copy(enabled = false))

        context.deliverWakeBroadcast(AwakeCheckReceiver(), deliveredIntent)

        assertNull(Shadows.shadowOf(context as Application).nextStartedService)
    }

    @Test
    fun alreadyDeliveredAwakeCheckDoesNotStartAfterParentIsDeleted() = runBlocking {
        val alarm = PrayerWakeConfig(id = "deleted-parent", prayer = Prayer.FAJR, enabled = true)
        repository.saveWakeConfig(alarm)
        scheduleAwakeCheck(wakeMainEventId(alarm.id))
        val deliveredIntent = Intent(Shadows.shadowOf(shadowAlarmManager.scheduledAlarms.single().pendingIntent).savedIntent)
        repository.deleteWakeAlarm(alarm.id)

        context.deliverWakeBroadcast(AwakeCheckReceiver(), deliveredIntent)

        assertNull(Shadows.shadowOf(context as Application).nextStartedService)
        assertFalse(AwakeCheckScheduler.isPending(context, wakeMainEventId(alarm.id)))
    }

    @Test
    fun missingParentCancelsItsMatchingAwakeCheckWithoutStartingService() = runBlocking {
        val eventId = wakeMainEventId("missing-parent")
        scheduleAwakeCheck(eventId)
        val deliveredIntent = Intent(Shadows.shadowOf(shadowAlarmManager.scheduledAlarms.single().pendingIntent).savedIntent)

        context.deliverWakeBroadcast(AwakeCheckReceiver(), deliveredIntent)

        assertNull(Shadows.shadowOf(context as Application).nextStartedService)
        assertNull(AwakeCheckScheduler.triggerAtMillis(context, eventId))
        assertTrue(shadowAlarmManager.scheduledAlarms.isEmpty())
    }

    @Test
    fun completedOneOffIsKeptUntilItsAwakeCheckStarts() = runBlocking {
        val alarm = PrayerWakeConfig(
            id = "completed-one-off",
            prayer = Prayer.FAJR,
            enabled = true,
            mainAlarm = WakeMainAlarmConfig(
                mode = WakeMainAlarmMode.FROM_NOW,
                oneOffTriggerAtMillis = System.currentTimeMillis() - 60_000L,
            ),
        )
        repository.saveWakeConfig(alarm)
        scheduleAwakeCheck(wakeMainEventId(alarm.id))
        val deliveredIntent = Intent(Shadows.shadowOf(shadowAlarmManager.scheduledAlarms.single().pendingIntent).savedIntent)
        // The expiry cleanup waits for the check, so the Alarms tab can still show it and Stop can end it.
        WakeAlarmScheduler.scheduleAll(context)
        assertNotNull(repository.getWakeAlarm(alarm.id))

        context.deliverWakeBroadcast(AwakeCheckReceiver(), deliveredIntent)

        val startedService = Shadows.shadowOf(context as Application).nextStartedService
        assertEquals(AwakeCheckService::class.java.name, startedService?.component?.className)
    }

    private fun scheduleAwakeCheck(eventId: String) {
        assertTrue(
            AwakeCheckScheduler.schedule(
                context = context,
                eventId = eventId,
                delayMinutes = 3,
                ringtonePresetName = null,
                customRingtoneUri = null,
                occurrenceAtMillis = System.currentTimeMillis(),
            ),
        )
    }

    private fun scheduledEventIds(): Set<String?> = shadowAlarmManager.scheduledAlarms.mapTo(linkedSetOf()) { alarm ->
        Shadows.shadowOf(alarm.pendingIntent).savedIntent.getStringExtra(EXTRA_EVENT_ID)
    }
}
