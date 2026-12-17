package com.tunisianprayertimes

import android.app.AlarmManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

private fun ShadowAlarmManager.silenceAlarms() = scheduledAlarms.filter {
    it.operation?.let { operation -> Shadows.shadowOf(operation).savedIntent.component?.className } == SilenceReceiver::class.java.name
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26])
class SilenceSchedulerApi26Test {

    private lateinit var context: Context
    private lateinit var shadowAlarmManager: ShadowAlarmManager

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        shadowAlarmManager = Shadows.shadowOf(alarmManager)

        // Clear prefs
        context.getSharedPreferences("prayer_silence_prefs", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @Test
    fun scheduleAll_whenEnabled_schedulesAlarms() {
        PrefsManager.setEnabled(context, true)
        SilenceScheduler.scheduleAll(context)

        // Should have scheduled alarms (silence + unsilence for future prayers + midnight reschedule)
        assertTrue("Should schedule at least one silence alarm", shadowAlarmManager.silenceAlarms().isNotEmpty())
    }

    @Test
    fun scheduleAll_whenDisabled_cancelsAlarms() {
        // First schedule
        PrefsManager.setEnabled(context, true)
        SilenceScheduler.scheduleAll(context)
        assertTrue("Silence alarms must exist before disabling", shadowAlarmManager.silenceAlarms().isNotEmpty())

        // Then disable
        PrefsManager.setEnabled(context, false)
        SilenceScheduler.scheduleAll(context)

        assertTrue("No silence alarms when disabled", shadowAlarmManager.silenceAlarms().isEmpty())
    }

    @Test
    fun cancelAll_removesAllAlarms() {
        PrefsManager.setEnabled(context, true)
        SilenceScheduler.scheduleAll(context)
        SilenceScheduler.cancelAll(context)

        assertTrue("All silence alarms cancelled", shadowAlarmManager.silenceAlarms().isEmpty())
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class SilenceSchedulerApi30Test {

    private lateinit var context: Context
    private lateinit var shadowAlarmManager: ShadowAlarmManager

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        shadowAlarmManager = Shadows.shadowOf(alarmManager)
        context.getSharedPreferences("prayer_silence_prefs", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @Test
    fun scheduleAll_api30_noExactAlarmPermissionNeeded() {
        // API 30 doesn't require SCHEDULE_EXACT_ALARM
        PrefsManager.setEnabled(context, true)
        SilenceScheduler.scheduleAll(context)
        assertTrue("Should schedule silence alarms on API 30", shadowAlarmManager.silenceAlarms().isNotEmpty())
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SilenceSchedulerApi33Test {

    private lateinit var context: Context
    private lateinit var shadowAlarmManager: ShadowAlarmManager

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        shadowAlarmManager = Shadows.shadowOf(alarmManager)
        context.getSharedPreferences("prayer_silence_prefs", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @Test
    fun scheduleAll_api33_withoutPermission_schedulesNoAlarms() {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        PrefsManager.setEnabled(context, true)
        SilenceScheduler.scheduleAll(context)
        assertTrue("Should skip silence alarms without exact alarm access", shadowAlarmManager.silenceAlarms().isEmpty())
    }

    @Test
    fun cancelAll_api33_doesNotCrash() {
        SilenceScheduler.cancelAll(context)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SilenceSchedulerApi34Test {

    private lateinit var context: Context
    private lateinit var shadowAlarmManager: ShadowAlarmManager

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        shadowAlarmManager = Shadows.shadowOf(alarmManager)
        context.getSharedPreferences("prayer_silence_prefs", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @Test
    fun scheduleAll_api34_withoutPermission_schedulesNoAlarms() {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        PrefsManager.setEnabled(context, true)
        SilenceScheduler.scheduleAll(context)
        assertTrue("Should skip silence alarms without exact alarm access", shadowAlarmManager.silenceAlarms().isEmpty())
    }

    @Test
    fun cancelAll_api34_doesNotCrash() {
        SilenceScheduler.cancelAll(context)
    }
}
