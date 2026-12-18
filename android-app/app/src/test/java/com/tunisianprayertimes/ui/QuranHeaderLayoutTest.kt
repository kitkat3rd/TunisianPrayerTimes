package com.tunisianprayertimes.ui

import kotlinx.coroutines.test.StandardTestDispatcher
import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.tunisianprayertimes.quran.QuranPlayAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ar-rTN-w412dp-h880dp-xhdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class QuranHeaderLayoutTest {
    @get:Rule val compose = createComposeRule(effectContext = StandardTestDispatcher())

    private val subtitle = "صفحة\u00a0411 · الحزب 41"
    private val actions = listOf("quran_zoom", "quran_review_mode", "quran_listen", "quran_search", "quran_menu")

    @Test
    fun largeArabicText_keepsAllReaderActionsTogetherBelowTheFullLocation() {
        var zoomOpened = false
        var searchOpened = false
        show(width = 320, fontScale = 2f, onZoom = { zoomOpened = true }, onSearch = { searchOpened = true })

        val location = bounds("quran_location")
        val buttons = actions.map(::bounds)
        assertTrue(buttons.first().top >= location.bottom)
        buttons.forEach { button ->
            assertEquals(buttons.first().top, button.top)
            assertTrue(button.right - button.left >= 48.dp && button.bottom - button.top >= 48.dp)
            assertTrue(button.left >= location.left && button.right <= location.right)
        }
        buttons.zipWithNext().forEach { (right, left) -> assertTrue(left.right <= right.left) }
        assertTextFits("لقمان ▾")
        assertTextFits(subtitle)
        assertTextFits("بحث")

        compose.onNodeWithTag("quran_zoom").performClick()
        compose.onNodeWithTag("quran_search").performClick()
        assertTrue(zoomOpened && searchOpened)
    }

    @Test
    fun defaultArabicText_keepsTheLocationAndActionsInOneRow() {
        show(width = 412, fontScale = 1f)

        val location = bounds("quran_location")
        val buttons = actions.map(::bounds)
        buttons.forEach { button ->
            assertEquals(buttons.first().top, button.top)
            assertEquals((location.top + location.bottom) / 2, (button.top + button.bottom) / 2)
            assertTrue(button.right <= location.left)
        }
        assertTextFits(subtitle)
    }

    private fun show(width: Int, fontScale: Float, onZoom: () -> Unit = {}, onSearch: () -> Unit = {}) {
        RuntimeEnvironment.setFontScale(fontScale)
        compose.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                AdhkarTheme {
                    Box(Modifier.width(width.dp)) {
                        QuranHeader(
                            title = "لقمان", subtitle = subtitle, compactSubtitle = "411 · الحزب 41",
                            hifzDue = 2, keepAwake = false, reviewMode = false, onReviewMode = {}, catalogReady = true,
                            onLocation = {}, onSearch = onSearch, onKeepAwake = {}, onNight = {},
                            zoomAvailable = true, onTextSize = onZoom, onFocus = {},
                            listen = QuranPlayAction.Resume, listenBusy = false, listenLabel = "استمع", onListen = {},
                            reciterShortName = "الحصري", onReciter = {}, onDownloads = {}, onHints = {},
                            markers = false, onHifz = {}, onMarkers = {},
                        )
                    }
                }
            }
        }
    }

    private fun bounds(tag: String) = compose.onNodeWithTag(tag).getUnclippedBoundsInRoot()

    private fun assertTextFits(text: String) {
        val results = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(text, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
        val layout = results.single()
        // Robolectric reports a wider paragraph than the measured Text for some fitting RTL lines.
        assertFalse("Text must fit vertically: $text", layout.didOverflowHeight)
        assertFalse("Text must be fully visible: $text", (0 until layout.lineCount).any(layout::isLineEllipsized))
    }
}
