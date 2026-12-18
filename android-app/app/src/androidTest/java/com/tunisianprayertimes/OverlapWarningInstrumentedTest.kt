package com.tunisianprayertimes

import kotlinx.coroutines.test.StandardTestDispatcher
import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tunisianprayertimes.ui.SavedPrayerSilence
import com.tunisianprayertimes.ui.TestTags
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The prayer editor explains when a saved silence window reaches the next prayer. */
@RunWith(AndroidJUnit4::class)
class OverlapWarningInstrumentedTest {
    @get:Rule val composeRule = createEmptyComposeRule(StandardTestDispatcher())

    @Test
    fun shortDurationDoesNotShowOverlapWarning() {
        withMaghribEditor(durationMinutes = 10) {
            composeRule.onNodeWithTag(TestTags.OVERLAP_WARNING).assertDoesNotExist()
        }
    }

    @Test
    fun excessiveDurationShowsOverlapWarning() {
        withMaghribEditor(durationMinutes = 180) {
            composeRule.onNodeWithTag(TestTags.OVERLAP_WARNING).performScrollTo().assertIsDisplayed()
        }
    }

    private fun withMaghribEditor(durationMinutes: Int, assertWarning: () -> Unit) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val original = SavedPrayerSilence.capture(context, Prayer.MAGHRIB)
        try {
            PrefsManager.markFirstLaunchDone(context)
            PrefsManager.setConfig(context, Prayer.MAGHRIB, PrayerSilenceConfig(afterMinutes = durationMinutes))
            val intent = Intent(context, MainActivity::class.java)
                .putExtra(MainTabNavigation.EXTRA_DESTINATION, MainTabNavigation.DESTINATION_PRAYERS)
            ActivityScenario.launch<MainActivity>(intent).use {
                composeRule.onNodeWithTag("today_time_MAGHRIB").performScrollTo().performClick()
                composeRule.onNodeWithTag("prayer_timeline_MAGHRIB").assertIsDisplayed()
                assertWarning()
            }
        } finally {
            original.restore(context, Prayer.MAGHRIB)
        }
    }
}
