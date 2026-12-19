package com.tunisianprayertimes.access

import kotlinx.coroutines.test.StandardTestDispatcher
import android.Manifest
import android.app.Application
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.tunisianprayertimes.MainActivity
import com.tunisianprayertimes.MainTabNavigation
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.Prayer
import com.tunisianprayertimes.PrayerWakeConfig
import com.tunisianprayertimes.R
import com.tunisianprayertimes.RamadanOverrideChecker
import com.tunisianprayertimes.WakeMainAlarmConfig
import com.tunisianprayertimes.WakeMainAlarmMode
import com.tunisianprayertimes.adhkar.DhikrRepository
import com.tunisianprayertimes.platform.SharedAndroid
import com.tunisianprayertimes.ui.TestTags
import com.tunisianprayertimes.wake.PrayerWakeRepository
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowAlarmManager

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MainEntryAccessTest {
    @get:Rule val compose = createEmptyComposeRule(StandardTestDispatcher())

    @Test fun completedOnboardingOpensTodayEvenWithDefaultRemindersAndMissingOptionalAccess() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        SharedAndroid.init(app)
        PrefsManager.initializeFirstRun(app)
        PrefsManager.markFirstLaunchDone(app)
        PrefsManager.setEnabled(app, false)
        DhikrRepository(app).initializeDefaults()
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS, Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

        withMainActivity(Intent(app, MainActivity::class.java)) {
            compose.onNodeWithTag(TestTags.MAIN_TAB_TODAY).assertIsSelected()
            compose.onNodeWithTag(TestTags.PRAYER_TAB_SETTINGS_BUTTON).assertIsDisplayed()
            compose.onNodeWithText("مراجعة الأذونات المطلوبة").assertDoesNotExist()
            compose.onNodeWithText("مراجعة أذونات", substring = true).assertDoesNotExist()
        }
    }

    @Test fun directAlarmsEntryShowsUnscheduledAlarmAndRechecksAccessOnReturnFromSettings() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        SharedAndroid.init(app)
        PrefsManager.markFirstLaunchDone(app)
        PrefsManager.setEnabled(app, false)
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        runBlocking {
            PrayerWakeRepository(app).replaceWakeConfigs(listOf(
                PrayerWakeConfig(id = "timer", prayer = Prayer.FAJR, enabled = true, mainAlarm = WakeMainAlarmConfig(
                    mode = WakeMainAlarmMode.FROM_NOW, oneOffTriggerAtMillis = System.currentTimeMillis() + 600_000,
                )),
            ))
        }
        val launch = Intent(app, MainActivity::class.java)
            .putExtra(MainTabNavigation.EXTRA_DESTINATION, MainTabNavigation.DESTINATION_ALARMS)
        withMainActivity(launch) { controller ->
            val warning = app.getString(R.string.wake_access_saved_needs_exact)
            compose.waitUntil(15_000) { compose.onAllNodesWithText(warning).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText(warning).assertIsDisplayed()
            compose.onNodeWithTag(TestTags.MAIN_TAB_ALARMS).assertIsSelected()
            compose.runOnIdle {
                controller.pause()
                ShadowAlarmManager.setCanScheduleExactAlarms(true)
                controller.resume()
            }
            compose.waitUntil(15_000) { compose.onAllNodesWithText(warning).fetchSemanticsNodes().isEmpty() }
            compose.onNodeWithTag(TestTags.MAIN_TAB_ALARMS).assertIsSelected()
            compose.runOnIdle {
                controller.pause()
                ShadowAlarmManager.setCanScheduleExactAlarms(false)
                controller.resume()
            }
            compose.waitUntil(15_000) { compose.onAllNodesWithText(warning).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText(warning).assertIsDisplayed()
        }
    }

    private fun withMainActivity(
        launch: Intent,
        inspect: (ActivityController<MainActivity>) -> Unit,
    ) {
        val clock = RamadanOverrideChecker.todayProvider
        // A normal day without any announcement polling, independent of the host date.
        RamadanOverrideChecker.todayProvider = { LocalDate.of(2026, 11, 27) }
        val controller = Robolectric.buildActivity(MainActivity::class.java, launch)
        try {
            controller.setup()
            inspect(controller)
        } finally {
            controller.pause().stop().destroy()
            RamadanOverrideChecker.todayProvider = clock
        }
    }
}
