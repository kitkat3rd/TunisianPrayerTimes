package com.tunisianprayertimes.wake

import com.tunisianprayertimes.pendingIntent
import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.tunisianprayertimes.OffsetDirection
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.Prayer
import com.tunisianprayertimes.PrayerWakeConfig
import com.tunisianprayertimes.PrayerWakeSubAlarm
import com.tunisianprayertimes.WakeMainAlarmConfig
import com.tunisianprayertimes.WakeMainAlarmMode
import com.tunisianprayertimes.mosque.MosqueReportStore
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class WakeAlarmDisableTest {
    private lateinit var context: Context
    private lateinit var repository: PrayerWakeRepository
    private lateinit var alarms: ShadowAlarmManager
    private lateinit var now: Calendar

    @Before
    fun setup() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        repository = PrayerWakeRepository(context)
        repository.clearAllWakeConfigs()
        context.getSharedPreferences("prayer_silence_prefs", Context.MODE_PRIVATE)
            .edit().clear().commit()
        context.getSharedPreferences("wake_alarm_scheduler", Context.MODE_PRIVATE)
            .edit().clear().commit()
        PrefsManager.setEnabled(context, false)
        alarms = Shadows.shadowOf(context.getSystemService(AlarmManager::class.java))
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        now = Calendar.getInstance()
    }

    @Test
    fun aTimerRingsWithoutDndAndOnlyAnExplicitRetryCanStartItsSilence() = runBlocking {
        val timer = alarm("timer").copy(silenceUntilAlarm = true)
        val policy = Shadows.shadowOf(context.getSystemService(NotificationManager::class.java))
        policy.setNotificationPolicyAccessGranted(false)
        repository.saveWakeConfig(timer)
        schedule(timer)
        assertFalse(WakeAlarmScheduler.applyEditedTimerSilence(context, timer))
        assertFalse(WakeAlarmScheduler.isSilencedAlarm(context, timer.id))
        assertTrue(wakeMainEventId(timer.id) in scheduledWakeIntents())
        assertEquals(true, repository.getWakeAlarm(timer.id)?.silenceUntilAlarm)

        policy.setNotificationPolicyAccessGranted(true)
        assertFalse(WakeAlarmScheduler.isSilenceUntilAlarmActive(context))
        assertTrue(WakeAlarmScheduler.applyEditedTimerSilence(context, timer))
        assertTrue(WakeAlarmScheduler.isSilencedAlarm(context, timer.id))
        repository.saveWakeConfig(timer.copy(enabled = false))
        assertTrue(WakeAlarmScheduler.applyEditedTimerSilence(context, timer)) // stale callback
        assertFalse(WakeAlarmScheduler.isSilencedAlarm(context, timer.id))
    }

    @Test
    fun revokingExactAccessEndsTimerSilenceButKeepsItsSavedAlarm() = runBlocking {
        val notifications = context.getSystemService(NotificationManager::class.java)
        Shadows.shadowOf(notifications).setNotificationPolicyAccessGranted(true)
        notifications.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
        val timer = alarm("exact-lost").copy(silenceUntilAlarm = true, subAlarms = emptyList())
        repository.saveWakeConfig(timer)
        schedule(timer)
        assertTrue(WakeAlarmScheduler.applyEditedTimerSilence(context, timer))

        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        schedule(timer)
        assertFalse(WakeAlarmScheduler.isSilencedAlarm(context, timer.id))
        assertEquals(NotificationManager.INTERRUPTION_FILTER_ALL, notifications.currentInterruptionFilter)
        assertFalse(wakeMainEventId(timer.id) in scheduledWakeIntents())
        assertEquals(true, repository.getWakeAlarm(timer.id)?.silenceUntilAlarm)
    }

    @Test
    fun cancelledTimerAwaitsDndReleaseAndRespectsAChangedExternalMode() = runBlocking {
        val notifications = context.getSystemService(NotificationManager::class.java)
        val policy = Shadows.shadowOf(notifications)
        policy.setNotificationPolicyAccessGranted(true)
        notifications.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
        val timer = alarm("cancelled").copy(silenceUntilAlarm = true)
        repository.saveWakeConfig(timer)
        schedule(timer)
        assertTrue(WakeAlarmScheduler.applyEditedTimerSilence(context, timer))

        policy.setNotificationPolicyAccessGranted(false)
        WakeAlarmScheduler.cancelAll(context)
        assertTrue(WakeAlarmScheduler.isSilencedAlarm(context, timer.id))
        policy.setNotificationPolicyAccessGranted(true)
        notifications.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
        WakeAlarmScheduler.cancelAll(context)
        assertFalse(WakeAlarmScheduler.isSilencedAlarm(context, timer.id))
        assertEquals(NotificationManager.INTERRUPTION_FILTER_PRIORITY, notifications.currentInterruptionFilter)
    }

    @Test
    fun dueAndDeliveringTimerKeepTheirOwnerUntilTheRegistrationIsGone() = runBlocking {
        val notifications = context.getSystemService(NotificationManager::class.java)
        Shadows.shadowOf(notifications).setNotificationPolicyAccessGranted(true)
        notifications.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
        val timer = alarm("due").copy(silenceUntilAlarm = true, subAlarms = emptyList())
        repository.saveWakeConfig(timer)
        schedule(timer)
        assertTrue(WakeAlarmScheduler.applyEditedTimerSilence(context, timer))
        val payload = requireNotNull(scheduledWakeIntents().getValue(wakeMainEventId(timer.id)).toWakeTriggerPayload())
        val due = (now.clone() as Calendar).apply { timeInMillis = payload.triggerAtMillis + 1 }
        WakeAlarmScheduler.scheduleAllInternal(context, due, listOf(timer))
        assertTrue(WakeAlarmScheduler.isSilencedAlarm(context, timer.id))

        WakeAlarmDeliveryTracker.begin(payload)
        try {
            WakeAlarmScheduler.cancelAll(context)
            assertTrue(WakeAlarmScheduler.isSilencedAlarm(context, timer.id))
        } finally {
            WakeAlarmDeliveryTracker.finish(payload)
        }
        WakeAlarmScheduler.scheduleAllInternal(context, due, emptyList())
        assertFalse(WakeAlarmScheduler.isSilencedAlarm(context, timer.id))
        assertEquals(NotificationManager.INTERRUPTION_FILTER_ALL, notifications.currentInterruptionFilter)
    }

    @Test
    fun provisionalPlaceHoldsRelativeAlarmsWhileFixedAlarmsAndTimersRun() = runBlocking {
        val relative = alarm("fajr").copy(mainAlarm = WakeMainAlarmConfig(mode = WakeMainAlarmMode.PRAYER_RELATIVE))
        val timer = alarm("timer")
        val fixed = alarm("clock").copy(mainAlarm = WakeMainAlarmConfig(mode = WakeMainAlarmMode.FIXED_TIME))
        repository.saveWakeConfig(relative)
        repository.saveWakeConfig(timer)
        PrefsManager.initializeFirstRun(context)
        PrefsManager.markFirstLaunchDone(context)
        PrefsManager.setPlaceProvisional(context, true)
        schedule(relative, timer, fixed)
        assertTrue(wakeMainEventId(timer.id) in scheduledWakeIntents())
        assertTrue(wakeMainEventId(fixed.id) in scheduledWakeIntents())
        assertTrue(wakeMainEventId(relative.id) !in scheduledWakeIntents())
        assertEquals(true, repository.getWakeAlarm(relative.id)?.enabled)

        PrefsManager.setPlaceProvisional(context, false)
        schedule(relative, timer, fixed)
        assertTrue(wakeMainEventId(relative.id) in scheduledWakeIntents())
    }

    @Test
    fun disablingParentCancelsMainAndExtrasAndReenablingRestoresThem() {
        val parent = alarm("parent")
        schedule(parent)
        val expectedIds = setOf(
            wakeMainEventId(parent.id),
            wakeSubAlarmEventId(parent.id, "before"),
            wakeSubAlarmEventId(parent.id, "after"),
        )
        assertEquals(expectedIds, scheduledWakeIntents().keys)

        schedule(parent.copy(enabled = false))
        assertTrue("Disabling the last alarm must cancel its extras and repair alarm", !hasWakeAlarms())

        schedule(parent)
        assertEquals(expectedIds, scheduledWakeIntents().keys)
    }

    @Test
    fun repeatedRepairsOnlyCountActualRemovalOfFutureRings() {
        val store = MosqueReportStore.get(context)
        store.put("participation", MosqueReportStore.SHARING_ON)
        val parent = alarm("recurring-slot")
        schedule(parent)
        schedule(parent)
        schedule(parent.copy(enabled = false))
        schedule(parent.copy(enabled = false))

        assertEquals(3, count(store, "cancelled"))
        assertEquals(0, count(store, "due"))
    }

    @Test
    fun deniedExactAlarmsRecordConcreteRingsOnceAndCanBeArmedOnRetry() {
        val store = MosqueReportStore.get(context)
        store.put("participation", MosqueReportStore.SHARING_ON)
        val parent = alarm("permission-blocked")
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        schedule(parent)
        schedule(parent)
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        schedule(parent)
        assertEquals(3, scheduledWakeIntents().size)
        assertEquals(3, count(store, "schedule_failed"))
        assertEquals(0, count(store, "due"))
    }

    @Test
    fun receivedRingSuppressedDuringParentDisableRaceRecordsNoPlayback() = runBlocking {
        val store = MosqueReportStore.get(context)
        store.put("participation", MosqueReportStore.SHARING_ON)
        val parent = alarm("disabled-race")
        repository.saveWakeConfig(parent)
        schedule(parent)
        val intent = scheduledWakeIntents().getValue(wakeMainEventId(parent.id))
        // The broadcast is committed by Android while the new config has already been saved.
        repository.saveWakeConfig(parent.copy(enabled = false))
        context.deliverWakeBroadcast(WakeAlarmReceiver(), intent)
        context.deliverWakeBroadcast(WakeAlarmReceiver(), intent)

        assertNull(startedService())
        assertEquals(1, count(store, "due"))
        assertEquals(1, count(store, "receiver_on_time"))
        assertEquals(1, count(store, "suppressed"))
        assertEquals(0, count(store, "playback_started"))
    }

    private fun count(store: MosqueReportStore, counter: String): Int {
        store.sealAppCounts(System.currentTimeMillis())
        return store.keys("SELECT body FROM outbox WHERE kind=?", MosqueReportStore.APP_METRICS)
            .map(::JSONObject)
            .filter { it.getString("feature") == "wake" }
            .sumOf { it.getJSONObject("counts").optInt(counter) }
    }

    @Test
    fun disablingOneParentPreservesOtherParentsExtras() {
        val parent = alarm("parent")
        val other = alarm("other")
        schedule(parent, other)

        schedule(parent.copy(enabled = false), other)

        assertEquals(
            setOf(wakeMainEventId(other.id), wakeSubAlarmEventId(other.id, "before"), wakeSubAlarmEventId(other.id, "after")),
            scheduledWakeIntents().keys,
        )
    }

    @Test
    fun extraAlreadyDispatchedDoesNotRingAfterParentIsDisabled() = runBlocking {
        val parent = alarm("parent")
        repository.saveWakeConfig(parent)
        schedule(parent)
        // Android may have already handed this broadcast off when the user disables the alarm.
        val pendingExtra = Intent(scheduledWakeIntents().getValue(wakeSubAlarmEventId(parent.id, "after")))

        repository.saveWakeConfig(parent.copy(enabled = false))
        schedule(parent.copy(enabled = false))
        assertTrue(!hasWakeAlarms())
        context.deliverWakeBroadcast(WakeAlarmReceiver(), pendingExtra)

        assertNull("An extra must not ring after its parent is disabled", startedService())
    }

    @Test
    fun enabledParentsExtraStillRingsAfterMainTriggerHasPassed() = runBlocking {
        val parent = alarm("parent", mainTriggerAtMillis = now.timeInMillis - 60_000L)
        repository.saveWakeConfig(parent)
        schedule(parent)

        context.deliverWakeBroadcast(
            WakeAlarmReceiver(),
            scheduledWakeIntents().getValue(wakeSubAlarmEventId(parent.id, "after")),
        )

        assertEquals(WakePlaybackService::class.java.name, startedService()?.component?.className)
    }

    private fun alarm(id: String, mainTriggerAtMillis: Long = now.timeInMillis + 10 * 60_000L) =
        PrayerWakeConfig(
            id = id,
            prayer = Prayer.FAJR,
            enabled = true,
            mainAlarm = WakeMainAlarmConfig(
                mode = WakeMainAlarmMode.FROM_NOW,
                oneOffTriggerAtMillis = mainTriggerAtMillis,
            ),
            subAlarms = listOf(
                PrayerWakeSubAlarm("before", 2, OffsetDirection.BEFORE),
                PrayerWakeSubAlarm("after", 2, OffsetDirection.AFTER),
            ),
        )

    private fun schedule(vararg configs: PrayerWakeConfig) =
        WakeAlarmScheduler.scheduleAllInternal(context, now, configs.toList())

    private fun hasWakeAlarms(): Boolean = alarms.scheduledAlarms.any {
        val receiver = it.pendingIntent?.let { operation -> Shadows.shadowOf(operation).savedIntent.component?.className }
        receiver == WakeAlarmReceiver::class.java.name || receiver == WakeAlarmRepairReceiver::class.java.name
    }

    private fun scheduledWakeIntents(): Map<String, Intent> = alarms.scheduledAlarms
        .map { Shadows.shadowOf(it.pendingIntent).savedIntent }
        .filter { it.component?.className == WakeAlarmReceiver::class.java.name }
        .associateBy { requireNotNull(it.action) }

    private fun startedService(): Intent? =
        Shadows.shadowOf(context.applicationContext as Application).nextStartedService
}
