package com.tunisianprayertimes.ui

import kotlinx.coroutines.test.StandardTestDispatcher
import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.inspector.WindowInspector
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.tunisianprayertimes.quran.QuranHighlightRect
import com.tunisianprayertimes.quran.QuranPage
import com.tunisianprayertimes.quran.QuranRowsFixture
import com.tunisianprayertimes.quran.QuranRowsPage
import com.tunisianprayertimes.quran.QuranUnitKind
import com.tunisianprayertimes.quran.QuranVerseReference
import com.tunisianprayertimes.quran.vector.VDict
import com.tunisianprayertimes.quran.vector.VHead
import com.tunisianprayertimes.quran.vector.VectorBookArt
import com.tunisianprayertimes.quran.vector.VectorPage
import com.tunisianprayertimes.quran.vector.VectorPainter
import com.tunisianprayertimes.quran.vector.VectorShared
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ar-rTN-w360dp-h800dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class QuranReviewHighlightsTest {
    @get:Rule val compose = createComposeRule(effectContext = StandardTestDispatcher())
    @get:Rule val folder = TemporaryFolder()

    @After fun forgetThePage() = QuranTestPages.clear()

    @Test
    fun printedPageKeepsTheCoverAndVerseNumberFreeOfReaderHighlights() {
        // The printed reader also checks the downloadable book for its optional margin artwork.
        WorkManagerTestInitHelper.initializeTestWorkManager(ApplicationProvider.getApplicationContext<Application>())
        val answer = listOf(QuranHighlightRect(0.1f, 0.4f, 0.9f, 0.5f))
        val cue = listOf(QuranHighlightRect(0.1f, 0.28f, 0.9f, 0.38f))
        val number = QuranHighlightRect(0.11f, 0.42f, 0.22f, 0.48f)
        val marks = mutableStateOf(QuranPageMarks(
            hiddenRects = answer, askedRects = answer, numberHoles = mapOf(QuranVerseReference(112, 2) to number),
        ))

        val assetPath = "review-highlights-${folder.root.name}/page_603.webp"
        val shared = VectorShared(emptyList(), emptyList(), emptyList(),
            VDict(VHead(0, 0, emptyList()), emptyList(), emptyList(), emptyList(), emptyList(), IntArray(0)))
        val book = VectorBookArt(shared)
        val page = VectorPage(VHead(720, 1200, emptyList()), emptyList(), emptyList())
        val art = QuranPageArt.Vector(VectorPainter(book, page), book)
        art.rasterize(IntSize(360, 600))
        QuranTestPages[assetPath] = art
        checkNotNull(loadQuranPageArt(ApplicationProvider.getApplicationContext<Application>(), assetPath))
        compose.setContent {
            QuranPageImage(
                page = QuranPage(603, assetPath, listOf("الإخلاص")), active = true, pagesReady = true,
                marks = marks.value, erasing = marks.value.hiddenRects.isNotEmpty(),
                keepVisible = emptyList(), bottomInsetPx = { 0 },
                verseAt = { _, _ -> null }, rectsOf = { emptyList() }, onTap = {}, onZoomChanged = {}, onSettled = {},
            )
        }
        assertOnlyVisibleVersesAreHighlighted(marks, cue)
    }

    @Test
    fun enlargedPageKeepsTheCoverAndVerseNumberFreeOfReaderHighlights() {
        val fixture = QuranRowsFixture.page603()
        fun wordBoxes(ayah: Int) = fixture.units.filter {
            it.kind == QuranUnitKind.Word && it.surah == 112 && it.ayah == ayah
        }.map {
            QuranHighlightRect(
                it.left / fixture.width.toFloat(), it.top / fixture.height.toFloat(),
                it.right / fixture.width.toFloat(), it.bottom / fixture.height.toFloat(),
            )
        }
        val answer = wordBoxes(2)
        val marks = mutableStateOf(QuranPageMarks(hiddenRects = answer, askedRects = answer))
        val art = object : QuranRowsArt {
            override val page: QuranRowsPage = fixture
            override fun drawUnit(canvas: Canvas, index: Int) = Unit
        }
        compose.setContent {
            val pageMarks = marks.value
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                QuranReflowView(
                    art = art, label = "الإخلاص", active = true, magnification = 2f,
                    highlightRects = pageMarks.highlightRects, foundRects = pageMarks.foundRects,
                    hifzRects = pageMarks.hifzRects, selectedRects = pageMarks.selectedRects,
                    bringIntoView = emptyList(), topInsetPx = { 0 }, bottomInsetPx = { 0 },
                    hiddenRects = pageMarks.hiddenRects, askedRects = pageMarks.askedRects,
                    erasing = pageMarks.hiddenRects.isNotEmpty(), onTap = {}, onHeading = {},
                )
            }
        }
        assertOnlyVisibleVersesAreHighlighted(marks, wordBoxes(1))
    }

    private fun assertOnlyVisibleVersesAreHighlighted(marks: MutableState<QuranPageMarks>, cue: List<QuranHighlightRect>) {
        val cover = marks.value
        val answer = cover.askedRects
        val baseline = pixels()
        val coverColor = QuranAskedMask.toArgb()
        assertTrue("The answer cover is visible", baseline.any { it == coverColor })

        for (highlight in listOf(
            cover.copy(highlightRects = answer), cover.copy(foundRects = answer),
            cover.copy(selectedRects = answer), cover.copy(hifzRects = answer),
        )) {
            compose.runOnIdle { marks.value = highlight }
            assertArrayEquals("A hidden verse's marks cannot alter the page", baseline, pixels())
        }

        compose.runOnIdle { marks.value = cover.copy(highlightRects = cue) }
        val playingCue = pixels()
        assertTrue("Playback colors the visible cue", playingCue.any(::isGreen))
        assertTrue("The cue's tint leaves the cover intact", baseline.indices.all {
            baseline[it] != coverColor || playingCue[it] == coverColor
        })

        compose.runOnIdle { marks.value = QuranPageMarks(highlightRects = answer) }
        val revealed = pixels()
        assertTrue("Playback colors the answer once it is shown", baseline.indices.any {
            baseline[it] == coverColor && isGreen(revealed[it])
        })
    }

    private fun isGreen(pixel: Int): Boolean = Color.green(pixel) - maxOf(Color.red(pixel), Color.blue(pixel)) > 16

    private fun pixels(): IntArray = compose.runOnIdle {
        val window = WindowInspector.getGlobalWindowViews().last { it.isAttachedToWindow && it.width > 0 && it.height > 0 }
        val image = Bitmap.createBitmap(window.width, window.height, Bitmap.Config.ARGB_8888)
        window.draw(Canvas(image))
        val result = IntArray(image.width * image.height)
        image.getPixels(result, 0, image.width, 0, 0, image.width, image.height)
        image.recycle()
        result
    }
}
