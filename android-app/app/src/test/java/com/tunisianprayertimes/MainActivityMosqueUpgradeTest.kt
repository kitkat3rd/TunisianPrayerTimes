package com.tunisianprayertimes

import kotlinx.coroutines.test.StandardTestDispatcher
import android.app.Application
import android.content.Intent
import android.os.Bundle
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.tunisianprayertimes.mosque.MosqueSettingsActivity
import com.tunisianprayertimes.mosque.MosqueSilenceSettings
import com.tunisianprayertimes.mosque.presence.AutomaticSilenceMode
import com.tunisianprayertimes.platform.SharedAndroid
import com.tunisianprayertimes.ui.TestTags
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ar-rTN-w360dp-h800dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MainActivityMosqueUpgradeTest {
    @get:Rule val compose = createEmptyComposeRule(StandardTestDispatcher())
    private val app: Application get() = ApplicationProvider.getApplicationContext()

    @Before fun seedUpgrade() {
        SharedAndroid.init(app)
        PrefsManager.markFirstLaunchDone(app)
        PrefsManager.setEnabled(app, false)
        @Suppress("DEPRECATION")
        val info = app.packageManager.getPackageInfo(app.packageName, 0)
        info.firstInstallTime = 1000L
        info.lastUpdateTime = 2000L
        shadowOf(app.packageManager).installPackage(info)
        PrefsManager.initializeFirstRun(app)
    }

    @Test fun alarmLinkSkipsTheIntroductionAndLauncherShowsItOnlyOnce() {
        val link = Intent(app, MainActivity::class.java)
            .putExtra(MainTabNavigation.EXTRA_DESTINATION, MainTabNavigation.DESTINATION_ALARMS)
        val controller = Robolectric.buildActivity(MainActivity::class.java, link).setup()
        try {
            compose.waitUntil(15_000) { compose.onAllNodesWithTag(TestTags.MAIN_TAB_ALARMS).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag(TestTags.MAIN_TAB_ALARMS).assertIsSelected()
            introductionTitle().assertDoesNotExist()
            compose.runOnIdle { controller.newIntent(launcherIntent()) }
            introductionTitle().assertIsDisplayed()
            compose.runOnIdle { controller.recreate() }
            introductionTitle().assertIsDisplayed()
            compose.onNodeWithText(app.getString(R.string.mosque_upgrade_intro_continue)).performClick()
            compose.runOnIdle { controller.newIntent(launcherIntent()) }
            introductionTitle().assertDoesNotExist()
            compose.onNodeWithTag(TestTags.MAIN_TAB_ALARMS).assertIsSelected()
            assertFalse(PrefsManager.isAutomaticSilenceRequested(app))
        } finally {
            controller.pause().stop().destroy()
        }
    }

    @Test fun resumingTheLauncherTaskSavedByTheOldVersionStillShowsTheIntroduction() {
        val launch = launcherIntent().addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)
        val controller = Robolectric.buildActivity(MainActivity::class.java, launch).setup(Bundle())
        try {
            introductionTitle().assertIsDisplayed()
        } finally {
            controller.pause().stop().destroy()
        }
    }

    @Test fun setupOpensExistingMosqueActivationWithoutChangingTheUsersMode() {
        val controller = Robolectric.buildActivity(MainActivity::class.java, launcherIntent()).setup()
        try {
            val activity = controller.get()
            introductionTitle().assertIsDisplayed()
            assertNull(shadowOf(activity).nextStartedActivity)
            compose.onNodeWithText(app.getString(R.string.mosque_upgrade_intro_setup)).performClick()
            val expected = MosqueSettingsActivity.enableIntent(app, AutomaticSilenceMode.TIME_AND_MOSQUE)
            val launched = requireNotNull(shadowOf(activity).nextStartedActivity)
            assertEquals(expected.component, launched.component)
            assertEquals(expected.action, launched.action)
            for (key in requireNotNull(expected.extras).keySet()) {
                assertEquals(expected.getStringExtra(key), launched.getStringExtra(key))
            }
            assertEquals(AutomaticSilenceMode.TIME_ONLY, MosqueSilenceSettings.mode(app))
            assertFalse(PrefsManager.isAutomaticSilenceRequested(app))
            assertFalse(MosqueSilenceSettings.backgroundDisclosureAccepted(app))
            introductionTitle().assertDoesNotExist()
        } finally {
            controller.pause().stop().destroy()
        }
    }

    private fun introductionTitle() = compose.onNodeWithText(app.getString(R.string.mosque_upgrade_intro_title))

    private fun launcherIntent() = Intent(app, MainActivity::class.java)
        .setAction(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
}
