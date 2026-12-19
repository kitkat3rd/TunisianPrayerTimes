package com.tunisianprayertimes.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.tunisianprayertimes.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ar-rTN-w360dp-h800dp-mdpi", application = Application::class)
class FirstRunManualSilencePreviewTest {
    private val motion = object : MotionDurationScale {
        override var scaleFactor = 1f
    }
    @get:Rule val compose = createComposeRule(effectContext = motion)
    private val app: Application get() = ApplicationProvider.getApplicationContext()

    private fun show() {
        var replay by mutableIntStateOf(0)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            AndroidAppTheme { FirstRunManualSilencePreview(replay, onReplay = { replay++ }) }
        }
    }

    private fun assertIllustratedAction(label: Int) {
        compose.onNodeWithText(app.getString(label), useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithContentDescription(app.getString(R.string.first_silence_manual_preview_description))
            .assertIsDisplayed()
    }

    @Test fun demoShowsBothActionsThenSettlesAndReplaysWithoutOfferingARealSilenceButton() {
        show()
        compose.mainClock.advanceTimeBy(900)
        assertIllustratedAction(R.string.manual_silence_action_indefinite)
        compose.mainClock.advanceTimeBy(1_100)
        assertIllustratedAction(R.string.manual_silence_action_stop)
        compose.onAllNodes(hasClickAction(), useUnmergedTree = true).assertCountEquals(1)
        compose.mainClock.advanceTimeBy(2_100)
        assertIllustratedAction(R.string.manual_silence_action_indefinite)
        compose.onNodeWithTag("onboarding_manual_replay").performClick()
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(2_000)
        assertIllustratedAction(R.string.manual_silence_action_stop)
    }

    @Test fun reducedMotionShowsTheIdleCrescentImmediatelyAndStaysStill() {
        motion.scaleFactor = 0f
        show()
        assertIllustratedAction(R.string.manual_silence_action_indefinite)
        compose.mainClock.advanceTimeBy(2_000)
        assertIllustratedAction(R.string.manual_silence_action_indefinite)
        compose.onAllNodes(hasClickAction(), useUnmergedTree = true).assertCountEquals(0)
    }
}
