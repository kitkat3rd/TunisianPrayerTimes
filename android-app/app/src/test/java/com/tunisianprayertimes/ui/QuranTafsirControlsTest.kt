package com.tunisianprayertimes.ui

import kotlinx.coroutines.test.StandardTestDispatcher
import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.tunisianprayertimes.quran.QuranVerseReference
import com.tunisianprayertimes.quran.tafsir.TafsirBook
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
@Config(sdk = [35], qualifiers = "ar-rTN-w360dp-h800dp-xhdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class QuranTafsirControlsTest {
    @get:Rule val compose = createComposeRule(effectContext = StandardTestDispatcher())

    private val book = TafsirBook("ashur", "التحرير والتنوير", "", "", true, setOf(2))
    private val actions = mutableListOf<String>()

    @Test fun normalPhoneKeepsTheBookAndToolsInOneRowWithRtlNavigation() {
        show(360, 1.15f)
        checkToolbar(listOf("books", "font", "share", "expand", "close"))
        assertTextFits("البقرة · الآية 286")
        checkNavigation()
        compose.onNodeWithTag("quran_tafsir_expand").performClick()
        compose.onNodeWithTag("quran_tafsir_font").performClick()
        compose.onNodeWithTag("quran_tafsir_share").performClick()
        compose.onNodeWithTag("quran_tafsir_close").performClick()
        assertEquals(listOf("previous", "next", "expand", "font", "share", "close"), actions)
    }

    @Test fun largeArabicOnANarrowPhoneKeepsTheReferenceAndSpokenDestinations() {
        show(320, 2f)
        checkToolbar(listOf("books", "font", "share", "close"))
        assertTextFits("البقرة · الآية 286")
        assertTextFits("ابن عاشور")
        checkNavigation()
        assertEquals(listOf("previous", "next"), actions)
    }

    private fun show(width: Int, fontScale: Float) {
        compose.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalDensity provides Density(LocalDensity.current.density, fontScale),
            ) {
                AdhkarTheme {
                    Column(Modifier.width(width.dp)) {
                        TafsirHeader(book, listOf(book, book.copy(id = "muyassar", title = "التفسير الميسّر")),
                            downloadSize = { null }, onSelect = {}, onSize = { actions += "font" },
                            onShare = { actions += "share" }, onClose = { actions += "close" },
                            onExpand = if (fontScale <= 1.3f) ({ actions += "expand" }) else null,
                            expanded = fontScale > 1.3f)
                        TafsirStepper(tafsirPassageLabel("البقرة", 286, 286),
                            QuranVerseReference(2, 283), 285, QuranVerseReference(3, 1), 1,
                            surahName = { if (it == 2) "البقرة" else "آل عمران" },
                            onStep = { actions += if (it) "next" else "previous" })
                    }
                }
            }
        }
    }

    private fun bounds(tag: String) = compose.onNodeWithTag("quran_tafsir_$tag").assertIsDisplayed().getUnclippedBoundsInRoot()

    private fun checkToolbar(tags: List<String>) {
        val buttons = tags.map(::bounds)
        buttons.forEachIndexed { index, button ->
            assertTrue("${tags[index]} width in $button", button.right - button.left >= 48.dp)
            assertTrue("${tags[index]} height in $button", button.bottom - button.top >= 48.dp)
            assertTrue(button.bottom <= bounds("reference").top)
        }
        buttons.zipWithNext().forEach { (right, left) -> assertTrue(left.right <= right.left) }
    }

    private fun checkNavigation() {
        val title = bounds("reference")
        assertTrue(bounds("previous").left >= title.right)
        assertTrue(bounds("next").right <= title.left)
        compose.onNodeWithContentDescription("السابق، البقرة · الآيات من 283 إلى 285").performClick()
        compose.onNodeWithContentDescription("التالي، آل عمران · الآية 1").performClick()
    }

    private fun assertTextFits(text: String) {
        val results = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(text, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
        val layout = results.single()
        assertFalse(layout.didOverflowHeight)
        assertFalse((0 until layout.lineCount).any(layout::isLineEllipsized))
    }
}
