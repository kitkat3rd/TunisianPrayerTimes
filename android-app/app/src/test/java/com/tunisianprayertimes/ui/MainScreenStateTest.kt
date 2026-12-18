package com.tunisianprayertimes.ui

import android.app.Application
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import com.tunisianprayertimes.ManualSilenceMode
import com.tunisianprayertimes.Prayer
import com.tunisianprayertimes.PrayerWakeConfig
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.platform.SharedAndroid
import com.tunisianprayertimes.wake.PrayerWakeRepository
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class MainScreenStateTest {
    @get:Rule val compose = createComposeRule(effectContext = StandardTestDispatcher())

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        SharedAndroid.init(app)
        PrefsManager.markFirstLaunchDone(app)
    }

    @Test
    fun manualDurationSurvivesRefreshAndRecreationUntilTheSheetIsDismissed() {
        lateinit var silence: MainSilenceState
        val restoration = StateRestorationTester(compose)
        restoration.setContent { silence = rememberMainSilenceState() }
        compose.runOnIdle {
            silence.manualOptionsOpen = true
            silence.selectMode(ManualSilenceMode.DURATION)
            silence.selectDuration(90)
            silence.editDuration(hours = "0", minutes = "0")
            silence.refresh()
            assertEquals(0, silence.draft.totalMinutes)
            assertEquals(90, PrefsManager.getManualSilenceDurationMinutes(app))
        }

        restoration.emulateSavedInstanceStateRestore()
        compose.runOnIdle {
            assertTrue(silence.manualOptionsOpen)
            assertEquals(0, silence.draft.totalMinutes)
            silence.dismissOptions()
            assertFalse(silence.manualOptionsOpen)
            assertEquals(90, silence.draft.totalMinutes)
        }
    }

    @Test
    fun timelineEditReturnsToPrayersOnceUnlessANewNotificationTakesOver() {
        val alarm = PrayerWakeConfig(id = "timeline", prayer = Prayer.FAJR, enabled = false)
        runBlocking { PrayerWakeRepository(app).replaceWakeConfigs(listOf(alarm)) }
        val sequence = mutableIntStateOf(1)
        var opened = 0
        var returned = 0
        lateinit var alarms: WakeAlarmsState
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            val scope = rememberCoroutineScope()
            val lifecycle = LocalLifecycleOwner.current.lifecycle
            val silence = rememberMainSilenceState()
            val schedule = remember { MainSchedule(app, lifecycle, scope, silence) }
            alarms = rememberWakeAlarmsState(sequence.intValue, schedule) { returned++ }
        }
        compose.waitUntil(10_000) { alarms.stored?.any { it.id == alarm.id } == true }
        compose.runOnIdle {
            alarms.editFromTimeline("missing") { opened++ }
            assertNull(alarms.draft)
            alarms.editFromTimeline(alarm.id) { opened++ }
            assertEquals(1, opened)
            assertFalse(alarms.showAddButton)
        }
        restoration.emulateSavedInstanceStateRestore()
        compose.runOnIdle {
            assertEquals(alarm.id, alarms.draft?.id)
            assertEquals(0, returned)
            alarms.dismiss()
        }
        compose.runOnIdle {
            assertNull(alarms.draft)
            assertEquals("Closing the restored editor should return to prayers", 1, returned)
        }
        compose.waitUntil(10_000) { alarms.stored?.any { it.id == alarm.id } == true }
        compose.runOnIdle {
            assertTrue(alarms.showAddButton)
            alarms.editFromTimeline(alarm.id) { opened++ }
        }
        compose.runOnIdle {
            assertEquals(2, opened)
            sequence.intValue++
        }
        compose.runOnIdle {
            assertNull(alarms.draft)
            assertEquals(1, returned)
        }
    }
}
