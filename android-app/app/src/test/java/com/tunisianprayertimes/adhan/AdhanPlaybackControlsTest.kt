package com.tunisianprayertimes.adhan

import kotlinx.coroutines.test.StandardTestDispatcher
import android.app.Application
import android.os.SystemClock
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import com.tunisianprayertimes.Prayer
import com.tunisianprayertimes.R
import com.tunisianprayertimes.ui.AppFontFamily
import com.tunisianprayertimes.ui.theme.TunisianPrayerTimesTheme
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ar-rTN-w360dp-h800dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AdhanPlaybackControlsTest {
    @get:Rule val compose = createComposeRule(effectContext = StandardTestDispatcher())

    @Test
    fun openingMidFajrFollowsTheRecordingAndLetsTheReaderScrollBack() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val alert = AdhanAlert(
            AdhanScheduler.Occurrence(Prayer.FAJR, LocalDate.now(), System.currentTimeMillis()),
            sounding = true, voice = AdhanVoice.FAJR_ALI_MULLA,
            startedAtUptimeMillis = SystemClock.uptimeMillis() - 202_000,
            volume = AdhanSettings.DEFAULT_STARTING_VOLUME,
            onVolumeChange = {},
        )
        compose.setContent {
            TunisianPrayerTimesTheme(fontFamily = AppFontFamily) {
                CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Rtl,
                    LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f),
                ) {
                    AdhanAlertScreen(alert) {}
                }
            }
        }
        val current = compose.onNode(isSelected() and hasText(context.getString(R.string.adhan_line_fajr)))
        current.assertIsDisplayed()
        compose.onNode(hasScrollAction()).performTouchInput { swipeDown() }
        val follow = compose.onNodeWithText(context.getString(R.string.adhan_resume_following))
        follow.assertIsDisplayed().performClick()
        follow.assertDoesNotExist()
        current.assertIsDisplayed()
        compose.onNodeWithContentDescription(context.getString(R.string.adhan_notification_stop)).assertIsDisplayed()
    }

    @Test
    fun theSilentWaveShowsTheReasonWithoutTheLargeCloseButton() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        compose.mainClock.autoAdvance = false
        val alert = AdhanAlert(
            AdhanScheduler.Occurrence(Prayer.ASR, LocalDate.now(), System.currentTimeMillis()),
            sounding = false, voice = AdhanVoice.ADHAN_MADINAH_MARWAN_QASSAS,
            startedAtUptimeMillis = SystemClock.uptimeMillis(), countingDown = false,
            quietReasonResId = R.string.adhan_quiet_silent_phone, canResume = true,
        )
        compose.setContent {
            TunisianPrayerTimesTheme(fontFamily = AppFontFamily) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    AdhanAlertScreen(alert) { error("The quiet screen has no close button") }
                }
            }
        }
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText(context.getString(R.string.adhan_quiet_silent_phone)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.adhan_close)).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "ar-rTN-w320dp-h800dp-mdpi")
    fun theNarrowArabicScreenKeepsVolumeBesideTheTranscriptAndStopBelowIt() {
        compose.mainClock.autoAdvance = false
        val volume = mutableFloatStateOf(AdhanSettings.DEFAULT_STARTING_VOLUME)
        var stopped = false
        val alert = AdhanAlert(
            AdhanScheduler.Occurrence(Prayer.FAJR, LocalDate.now(), System.currentTimeMillis()),
            sounding = true, voice = AdhanVoice.FAJR_MARWAN_QASSAS, startedAtUptimeMillis = SystemClock.uptimeMillis() - 12_000,
            onVolumeChange = { volume.floatValue = it },
        )
        compose.setContent {
            TunisianPrayerTimesTheme(fontFamily = AppFontFamily) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    AdhanAlertScreen(alert.copy(volume = volume.floatValue)) { stopped = true }
                }
            }
        }
        compose.mainClock.advanceTimeByFrame()
        val slider = compose.onNodeWithContentDescription("مستوى صوت الأذان").assertIsDisplayed()
        val stop = compose.onNodeWithContentDescription("إيقاف").assertIsDisplayed()
        val sliderBounds = slider.fetchSemanticsNode().boundsInRoot
        val stopBounds = stop.fetchSemanticsNode().boundsInRoot
        val transcriptBounds = compose.onNode(hasScrollAction()).fetchSemanticsNode().boundsInRoot
        assertTrue(sliderBounds.height > sliderBounds.width)
        assertTrue(sliderBounds.right <= transcriptBounds.left)
        assertTrue(sliderBounds.top >= transcriptBounds.top && sliderBounds.bottom <= transcriptBounds.bottom)
        assertEquals(sliderBounds.center.x, stopBounds.center.x, 0.01f)
        assertTrue(stopBounds.top >= sliderBounds.bottom && stopBounds.bottom <= transcriptBounds.bottom)
        slider.performTouchInput { click(center) }
        compose.mainClock.advanceTimeBy(300)
        compose.waitForIdle()
        assertTrue("Volume after tapping the middle: ${volume.floatValue}", volume.floatValue in 0.4f..0.6f)
        slider.performTouchInput { swipe(center, center.copy(y = height * 0.25f)) }
        compose.mainClock.advanceTimeBy(300)
        compose.waitForIdle()
        assertTrue("Volume after dragging up: ${volume.floatValue}", volume.floatValue in 0.6f..0.9f)
        slider.performTouchInput { swipe(center.copy(y = height * 0.25f), bottomCenter) }
        compose.mainClock.advanceTimeBy(300)
        compose.waitForIdle()
        assertEquals(0f, volume.floatValue, 0f)
        slider.performSemanticsAction(SemanticsActions.SetProgress) { it(1f) }
        assertEquals(1f, volume.floatValue, 0f)
        assertFalse(stopped)
        stop.performClick()
        assertTrue(stopped)
    }

    @Test
    fun theVerticalSliderRaisesVolumeUpwardAndSitsAboveStopInArabic() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        compose.mainClock.autoAdvance = false
        val volume = mutableFloatStateOf(0.5f)
        val alert = AdhanAlert(
            AdhanScheduler.Occurrence(Prayer.FAJR, LocalDate.now(), System.currentTimeMillis()),
            sounding = true, voice = AdhanVoice.FAJR_MARWAN_QASSAS,
            startedAtUptimeMillis = SystemClock.uptimeMillis() - 12_000,
            onVolumeChange = { volume.floatValue = it },
        )
        compose.setContent {
            TunisianPrayerTimesTheme(fontFamily = AppFontFamily) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    AdhanAlertScreen(alert.copy(volume = volume.floatValue)) {}
                }
            }
        }
        compose.mainClock.advanceTimeByFrame()
        val slider = compose.onNodeWithContentDescription(context.getString(R.string.adhan_playback_volume)).assertIsDisplayed()
        val stop = compose.onNodeWithContentDescription(context.getString(R.string.adhan_notification_stop)).assertIsDisplayed()
        val sliderBounds = slider.fetchSemanticsNode().boundsInRoot
        val stopBounds = stop.fetchSemanticsNode().boundsInRoot
        assertTrue(sliderBounds.height > sliderBounds.width)
        assertEquals(48f, sliderBounds.width, 0.01f)
        assertEquals(sliderBounds.center.x, stopBounds.center.x, 0.01f)
        assertTrue(sliderBounds.bottom <= stopBounds.top)

        slider.performTouchInput { swipe(center, topCenter) }
        compose.mainClock.advanceTimeBy(300)
        compose.waitForIdle()
        assertEquals(1f, volume.floatValue, 0f)
        slider.performTouchInput { swipe(topCenter, bottomCenter) }
        compose.mainClock.advanceTimeBy(300)
        compose.waitForIdle()
        assertEquals(0f, volume.floatValue, 0f)
        slider.performSemanticsAction(SemanticsActions.SetProgress) { it(0.5f) }
        assertEquals(0.5f, volume.floatValue, 0f)
    }
}
