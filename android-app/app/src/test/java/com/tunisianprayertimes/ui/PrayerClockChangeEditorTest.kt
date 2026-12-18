package com.tunisianprayertimes.ui

import kotlinx.coroutines.test.StandardTestDispatcher
import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.inspector.WindowInspector
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.test.core.app.ApplicationProvider
import com.tunisianprayertimes.Prayer
import com.tunisianprayertimes.PrayerSilenceConfig
import com.tunisianprayertimes.R
import com.tunisianprayertimes.ui.theme.TunisianPrayerTimesTheme
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ar-rTN-w412dp-h900dp-mdpi", application = Application::class)
class PrayerClockChangeEditorTest {
    @get:Rule val compose = createComposeRule(effectContext = StandardTestDispatcher())
    private val context: Application get() = ApplicationProvider.getApplicationContext()
    private val zone = ZoneId.of("America/New_York")
    // 01:50 EDT plus twenty elapsed minutes is 01:10 EST on the same calendar date.
    private val anchor = PrayerTimelineAnchor(
        Prayer.FAJR, LocalDate.of(2026, 11, 1), Instant.parse("2026-11-01T05:50:00Z"), zone,
        inm = false, displayZone = zone,
    )
    private val config = PrayerSilenceConfig(delayMinutes = 0, endOffsetMinutes = 20)

    @Test
    @Config(qualifiers = "ar-rTN-w320dp-h700dp-mdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun anExplicitIshaEndCanReturnToDefaultFromTheArabicEditorAtLargeText() {
        RuntimeEnvironment.setFontScale(2f)
        val date = LocalDate.of(2026, 3, 1)
        val tunis = ZoneId.of("Africa/Tunis")
        val isha = PrayerTimelineAnchor(Prayer.ISHA, date, date.atTime(20, 0).atZone(tunis).toInstant(), tunis, inm = true)
        var resets = 0
        compose.setContent {
            TunisianPrayerTimesTheme {
                PrayerSilenceEditorSheet(
                    prayer = Prayer.ISHA, prayerName = context.getString(R.string.prayer_isha),
                    anchor = isha, config = PrayerSilenceConfig(afterMinutes = 42), endpoint = SilenceEndpoint.END,
                    onDismiss = {}, onSave = { false }, onUseDefaultEnd = { resets++ },
                )
            }
        }
        val label = context.getString(R.string.prayer_isha_default_end)
        val button = compose.onNodeWithText(label).performScrollTo().assertIsDisplayed()
        val result = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(label, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(result) }
        val layout = result.single()
        assertEquals(label.length, layout.getLineEnd(layout.lineCount - 1))
        assertFalse(layout.didOverflowHeight)
        compose.runOnIdle {
            val view = WindowInspector.getGlobalWindowViews().last { it.isAttachedToWindow && it.width > 0 && it.height > 0 }
            val output = File("build/outputs/ramadan-date-preview/isha-end-reset-2x.png")
            requireNotNull(output.parentFile).mkdirs()
            val image = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(image))
            output.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
            image.recycle()
        }
        button.performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(1, resets)
    }

    @Test fun repeatedHourKeepsBothOffsetLabelledEndpointsEditable() {
        val opened = mutableListOf<SilenceEndpoint>()
        compose.setContent {
            TunisianPrayerTimesTheme {
                PrayerSilenceSection(
                    prayer = anchor.prayer,
                    prayerName = context.getString(R.string.prayer_fajr),
                    anchor = anchor,
                    config = config,
                    window = resolvePrayerTimelineWindow(anchor, config),
                    scale = PrayerTimelineScale(-15, 60),
                    enabled = true,
                    showSwitch = true,
                    isNextPrayer = false,
                    onEnabledChange = {},
                    onPreviewWindow = {},
                    onCommitWindow = {},
                    onEditEndpoint = { opened.add(it) },
                    onPrayerTimeClick = null,
                )
            }
        }
        compose.onNodeWithTag("prayer_silence_slider_FAJR").assertDoesNotExist()
        compose.onNodeWithText(context.resources.getQuantityString(R.plurals.prayer_silence_duration_minutes, 20, 20))
            .assertIsDisplayed()
        compose.onNode(hasClickAction() and hasText("01:50", substring = true) and hasText("UTC-04:00", substring = true))
            .assertIsDisplayed().performClick()
        compose.onNode(hasClickAction() and hasText("01:10", substring = true) and hasText("UTC-05:00", substring = true))
            .assertIsDisplayed().performClick()
        assertEquals(listOf(SilenceEndpoint.START, SilenceEndpoint.END), opened)
    }

    @Test fun endEditorRetainsTwentyMinutesAfterAdhanDuringTheRepeatedHour() {
        var saved: PrayerSilenceConfig? = null
        compose.setContent {
            TunisianPrayerTimesTheme {
                PrayerSilenceEditorSheet(
                    prayer = anchor.prayer,
                    prayerName = context.getString(R.string.prayer_fajr),
                    anchor = anchor,
                    config = config,
                    endpoint = SilenceEndpoint.END,
                    onDismiss = {},
                    onSave = { saved = it; true },
                )
            }
        }
        compose.onNodeWithText(context.getString(R.string.prayer_silence_direction_after)).assertIsSelected()
        compose.onNodeWithContentDescription(context.getString(R.string.prayer_editor_minutes_unit)).assertTextContains("20")
        compose.onNodeWithText(context.getString(R.string.prayer_editor_apply)).assertIsEnabled()
            .performSemanticsAction(SemanticsActions.OnClick)
        compose.runOnIdle {
            assertEquals(20, saved?.endOffsetMinutes)
            assertEquals(20, saved?.afterMinutes)
        }
    }
}
