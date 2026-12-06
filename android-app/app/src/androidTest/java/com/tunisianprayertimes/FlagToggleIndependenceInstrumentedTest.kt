package com.tunisianprayertimes

import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.espresso.Espresso.pressBack
import com.tunisianprayertimes.ui.TestTags
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import org.junit.runners.model.Statement

/** The silence and call feedback switches update and persist independently. */
@RunWith(AndroidJUnit4::class)
class FlagToggleIndependenceInstrumentedTest {

    private val prefsRule = TestRule { base, _ ->
        object : Statement() {
            override fun evaluate() {
                val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
                PrefsManager.markFirstLaunchDone(ctx)
                PrefsManager.setEnabled(ctx, true)
                PrefsManager.setCallEndVibrationEnabled(ctx, true)
                base.evaluate()
            }
        }
    }

    private val composeRule = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val ruleChain: RuleChain = RuleChain.outerRule(prefsRule).around(composeRule)

    private fun SemanticsNodeInteraction.performToggle() {
        performScrollTo()
        performSemanticsAction(SemanticsActions.OnClick)
    }

    private fun openPrayerTabSettings() {
        composeRule.onNodeWithTag(TestTags.PRAYER_TAB_SETTINGS_BUTTON)
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun autoSilenceSetting_persistsAfterRecreation() {
        val ctx = composeRule.activity
        openPrayerTabSettings()
        val autoSilenceSwitch = composeRule.onNodeWithTag(TestTags.AUTO_SILENCE_SWITCH)
        autoSilenceSwitch.performScrollTo().assertIsOn()
        autoSilenceSwitch.performToggle()
        composeRule.waitForIdle()
        autoSilenceSwitch.assertIsOff()
        assert(!PrefsManager.isEnabled(ctx))
        assert(PrefsManager.isCallEndVibrationEnabled(ctx))
        composeRule.onNodeWithTag(TestTags.CALL_END_VIBRATION_SWITCH).performScrollTo().assertIsOn()

        composeRule.onNodeWithTag(TestTags.AUTO_SILENCE_SWITCH)
            .performScrollTo().assertIsOff()
        pressBack()
        composeRule.activityRule.scenario.recreate()
        composeRule.waitForIdle()
        openPrayerTabSettings()
        composeRule.onNodeWithTag(TestTags.AUTO_SILENCE_SWITCH).performScrollTo().assertIsOff()
    }

    @Test
    fun togglingCallEndVibration_persistsAndUpdatesUiImmediately() {
        val ctx = composeRule.activity
        openPrayerTabSettings()
        val switch = composeRule.onNodeWithTag(TestTags.CALL_END_VIBRATION_SWITCH)

        switch.performScrollTo().assertIsOn()

        switch.performToggle()
        composeRule.waitForIdle()

        switch.assertIsOff()
        assert(!PrefsManager.isCallEndVibrationEnabled(ctx)) {
            "Call-end-vibration pref should be false after toggling switch off"
        }
        composeRule.onNodeWithTag(TestTags.AUTO_SILENCE_SWITCH).performScrollTo().assertIsOn()
        assert(PrefsManager.isEnabled(ctx))
    }
}
