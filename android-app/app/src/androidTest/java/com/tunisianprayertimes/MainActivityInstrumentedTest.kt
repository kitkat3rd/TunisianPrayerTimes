package com.tunisianprayertimes

import kotlinx.coroutines.test.StandardTestDispatcher
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeWithVelocity
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tunisianprayertimes.ui.TestTags
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import org.junit.runners.model.Statement

/**
 * Compose UI tests for the main screen.
 * Tests UI presence, Arabic localisation, interactions, and the core silence feature.
 */
@RunWith(AndroidJUnit4::class)
class MainActivityInstrumentedTest {

    private val prefsRule = TestRule { base, _ ->
        object : Statement() {
            override fun evaluate() {
                val context = ApplicationProvider.getApplicationContext<android.content.Context>()
                PrefsManager.markFirstLaunchDone(context)
                base.evaluate()
            }
        }
    }

    private val composeRule = createAndroidComposeRule<MainActivity>(StandardTestDispatcher())

    @get:Rule
    val ruleChain: RuleChain = RuleChain.outerRule(prefsRule).around(composeRule)

    /** Automatic silencing lives in the settings sheet beside the location header. */
    private fun openPrayerTabSettings() {
        composeRule.onNodeWithTag(TestTags.PRAYER_TAB_SETTINGS_BUTTON)
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
    }

    // --- UI presence tests ---

    @Test
    fun statusCardIsDisplayed() {
        composeRule.onNodeWithTag(TestTags.STATUS_CARD).assertIsDisplayed()
    }

    @Test
    fun autoSilenceSwitchIsDisplayed() {
        openPrayerTabSettings()
        composeRule.onNodeWithTag(TestTags.AUTO_SILENCE_SWITCH)
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun prayerSettingsStaysOpenForOrdinaryScrollAndClosesForAQuickFlick() {
        openPrayerTabSettings()
        val appearanceTitle = composeRule.activity.getString(R.string.prayer_appearance_title)
        composeRule.onNodeWithText(appearanceTitle).performScrollTo()

        val settingsList = composeRule.onNode(
            hasScrollAction() and hasAnyDescendant(hasTestTag(TestTags.AUTO_SILENCE_SWITCH)),
        )
        repeat(3) {
            settingsList.performTouchInput {
                swipeWithVelocity(
                    start = Offset(centerX, height * 0.1f),
                    end = Offset(centerX, height * 0.9f),
                    endVelocity = 650.dp.toPx(),
                )
            }
        }
        val firstSetting = composeRule.onNodeWithTag(TestTags.AUTO_SILENCE_SWITCH)
        firstSetting.assertIsDisplayed()

        settingsList.performTouchInput {
            swipeWithVelocity(
                start = Offset(centerX, height * 0.1f),
                end = Offset(centerX, height * 0.9f),
                endVelocity = 2600.dp.toPx(),
            )
        }
        firstSetting.assertDoesNotExist()
    }

    @Test
    fun manualSilenceButtonIsDisplayed() {
        composeRule.onNodeWithTag(TestTags.HERO_PHONE_SILENCE_BUTTON)
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun navigationAnnouncesTheSelectedTabAfterSwitching() {
        val prayers = composeRule.onNodeWithTag(TestTags.MAIN_TAB_TODAY)
        val alarms = composeRule.onNodeWithTag(TestTags.MAIN_TAB_ALARMS)
        prayers.assertIsSelected()
        alarms.assertIsNotSelected().performClick()
        alarms.assertIsSelected()
        prayers.assertIsNotSelected().performClick()
        prayers.assertIsSelected()
    }

    // --- Arabic localisation tests ---

    @Test
    fun prayerTabIsLabelledInArabic() {
        composeRule.onNodeWithText("الصلاة").assertIsDisplayed().assertIsSelected()
    }

    @Test
    fun autoSilenceLabelIsInArabic() {
        openPrayerTabSettings()
        composeRule.onNodeWithText("الإسكات التلقائي أثناء الصلاة")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun prayerNamesAreInArabic() {
        val context = composeRule.activity
        assertEquals("الفجر", context.getString(R.string.prayer_fajr))
        assertEquals("الظهر", context.getString(R.string.prayer_dhuhr))
        assertEquals("العصر", context.getString(R.string.prayer_asr))
        assertEquals("المغرب", context.getString(R.string.prayer_maghrib))
        assertEquals("العشاء", context.getString(R.string.prayer_isha))
    }

    // --- Interaction tests ---

    @Test
    fun autoSilenceToggleIsClickable() {
        openPrayerTabSettings()
        composeRule.onNodeWithTag(TestTags.AUTO_SILENCE_SWITCH)
            .performScrollTo()
            .assertIsEnabled()
    }

    @Test
    fun silenceButtonIsClickable() {
        composeRule.onNodeWithTag(TestTags.HERO_PHONE_SILENCE_BUTTON)
            .performScrollTo()
            .assertIsEnabled()
    }

}
