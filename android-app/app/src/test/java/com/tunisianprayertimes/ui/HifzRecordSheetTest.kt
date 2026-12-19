package com.tunisianprayertimes.ui

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.LayoutDirection
import com.tunisianprayertimes.quran.QuranCatalog
import com.tunisianprayertimes.quran.QuranPage
import com.tunisianprayertimes.quran.QuranSearchEntry
import com.tunisianprayertimes.quran.QuranSurah
import com.tunisianprayertimes.quran.QuranVerseReference
import com.tunisianprayertimes.quran.hifz.HifzKind
import kotlinx.coroutines.test.StandardTestDispatcher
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
@Config(sdk = [35], qualifiers = "ar-rTN-w360dp-h800dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HifzRecordSheetTest {

    @get:Rule
    val compose = createComposeRule(effectContext = StandardTestDispatcher())

    private val verse = QuranVerseReference(1, 2)
    private val catalog = QuranCatalog(
        pages = listOf(QuranPage(1, "quran/pages/1.webp", listOf("الأولى"))),
        surahs = listOf(QuranSurah(1, "الأولى", 1, 3)),
        entries = listOf(
            QuranSearchEntry(1, 1, "كلمة أولى ثانية", 1),
            QuranSearchEntry(1, 2, "إن الله يعلم غيب السماوات", 1),
            QuranSearchEntry(1, 3, "كلمة أخرى", 1),
        ),
    )

    // Pressed through their click action: pointer input does not reach the sheet's own window in this harness.

    @Test
    fun aWordSlipIsSavedWithNoWordChosen() = checkOptionalWordPicker(fontScale = 1f)

    @Test
    fun aWordSlipCanBeSavedAtLargeTextSize() = checkOptionalWordPicker(fontScale = 2f)

    private fun checkOptionalWordPicker(fontScale: Float) {
        RuntimeEnvironment.setFontScale(fontScale)
        var saved: Pair<HifzKind, Set<Int>>? = null
        compose.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                AdhkarTheme {
                    HifzRecordSheet(
                        catalog, lookAlikes = null, initialVerse = verse,
                        onSave = { _, kind, _, words, _, _ -> saved = kind to words },
                        onDismiss = {}, remind = false,
                    )
                }
            }
        }
        compose.onNodeWithTag("hifz_kind_word").performSemanticsAction(SemanticsActions.OnClick)

        compose.onNode(hasText("غيب") and hasClickAction(), useUnmergedTree = true).assertIsDisplayed()

        val saveLabel = "سجّل دون تحديد الكلمة"
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(saveLabel, useUnmergedTree = true)
            .assertIsDisplayed()
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertTrue("Missing text layout for $saveLabel", layouts.isNotEmpty())
        layouts.forEach {
            assertEquals(fontScale, it.layoutInput.density.fontScale, 0.01f)
            assertFalse("Clipped label: $saveLabel", it.hasVisualOverflow)
        }
        compose.onNodeWithTag("hifz_record_save").assertIsEnabled().performSemanticsAction(SemanticsActions.OnClick)

        assertEquals(HifzKind.Word to emptySet<Int>(), saved)
    }
}
