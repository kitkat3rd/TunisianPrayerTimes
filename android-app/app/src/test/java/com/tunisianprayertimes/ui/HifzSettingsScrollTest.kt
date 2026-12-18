package com.tunisianprayertimes.ui

import kotlinx.coroutines.test.StandardTestDispatcher
import android.app.Application
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeWithVelocity
import androidx.compose.ui.unit.dp
import com.tunisianprayertimes.quran.hifz.HifzSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ar-rTN-w360dp-h480dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HifzSettingsScrollTest {
    @get:Rule val compose = createComposeRule(effectContext = StandardTestDispatcher())

    @Test
    fun fastFlickDismissesOnlyWhenItStartsAtTheTop() {
        var dismissals = 0
        compose.setContent {
            AdhkarTheme {
                HifzSettingsSheet(
                    settings = HifzSettings(quietHours = true), onChange = {},
                    onDismiss = { dismissals++ }, today = 100L,
                )
            }
        }
        val sheet = compose.onNodeWithTag("hifz_settings_sheet")
        val originalTop = sheet.fetchSemanticsNode().boundsInRoot.top
        val offset = with(compose.density) { 80.dp.toPx() }
        sheet.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, offset) }
        assertTrue("The settings must first scroll down", scrollPosition() > 0f)

        fun swipeDown(velocity: Int) {
            sheet.performTouchInput {
                swipeWithVelocity(
                    start = Offset(centerX, height * 0.1f),
                    end = Offset(centerX, height * 0.9f),
                    endVelocity = velocity.dp.toPx(),
                )
            }
            compose.waitForIdle()
        }

        swipeDown(2600)
        assertEquals(0f, scrollPosition(), 1f)
        assertEquals(originalTop, sheet.fetchSemanticsNode().boundsInRoot.top, 1f)
        assertEquals(0, dismissals)

        swipeDown(650)
        sheet.assertIsDisplayed()
        assertEquals(0, dismissals)

        swipeDown(2600)
        assertEquals(1, dismissals)
    }

    @Test
    fun draggingTheHandleStillDismissesTheSettingsSheet() {
        var dismissed = false
        compose.setContent {
            AdhkarTheme {
                HifzSettingsSheet(
                    settings = HifzSettings(), onChange = {},
                    onDismiss = { dismissed = true }, today = 100L,
                )
            }
        }
        val contentTop = compose.onNodeWithTag("hifz_settings_sheet").fetchSemanticsNode().boundsInRoot.top
        val dialog = compose.onNode(isDialog())
        val dialogTop = dialog.fetchSemanticsNode().boundsInRoot.top
        dialog.performTouchInput {
            swipe(Offset(centerX, contentTop - dialogTop - 24f), Offset(centerX, bottom - 1f), 120)
        }
        compose.waitForIdle()
        assertTrue("A deliberate drag from the handle must still dismiss the sheet", dismissed)
    }

    private fun scrollPosition(): Float = compose.onNodeWithTag("hifz_settings_sheet")
        .fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()
}
