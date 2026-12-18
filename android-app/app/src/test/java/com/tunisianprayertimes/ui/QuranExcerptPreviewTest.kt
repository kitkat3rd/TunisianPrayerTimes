package com.tunisianprayertimes.ui

import kotlinx.coroutines.test.StandardTestDispatcher
import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.view.View
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.tunisianprayertimes.quran.QuranCatalog
import com.tunisianprayertimes.quran.QuranHighlightRect
import com.tunisianprayertimes.quran.QuranHighlights
import com.tunisianprayertimes.quran.QuranPage
import com.tunisianprayertimes.quran.QuranSearchEntry
import com.tunisianprayertimes.quran.QuranSurah
import com.tunisianprayertimes.quran.QuranVerseReference
import com.tunisianprayertimes.quran.assets.QuranAssets
import com.tunisianprayertimes.quran.hifz.HifzGrade
import com.tunisianprayertimes.quran.hifz.HifzKind
import com.tunisianprayertimes.quran.hifz.HifzMistake
import com.tunisianprayertimes.quran.hifz.HifzPoint
import com.tunisianprayertimes.quran.vector.VDict
import com.tunisianprayertimes.quran.vector.VDraw
import com.tunisianprayertimes.quran.vector.VHead
import com.tunisianprayertimes.quran.vector.VPaint
import com.tunisianprayertimes.quran.vector.VectorBookArt
import com.tunisianprayertimes.quran.vector.VectorPage
import com.tunisianprayertimes.quran.vector.VectorPainter
import com.tunisianprayertimes.quran.vector.VectorShape
import com.tunisianprayertimes.quran.vector.VectorShared
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.roundToInt

private val previewBoxes = listOf(
    QuranHighlightRect(0.72f, 0.4f, 0.94f, 0.5f),
    QuranHighlightRect(0.39f, 0.4f, 0.72f, 0.5f),
    QuranHighlightRect(0.08f, 0.4f, 0.39f, 0.5f),
)

/**
 * A small vector page, 500 by 800 (its raster twice that), with a black bar in each verse's box, a quarter of the box's
 * height in from its top and its bottom: three verses' ink on one line.
 */
private fun previewPage(): QuranPageArt.Vector {
    val shared = VectorShared(emptyList(), emptyList(), emptyList(),
        VDict(VHead(0, 0, emptyList()), emptyList(), emptyList(), emptyList(), emptyList(), IntArray(0)))
    val book = VectorBookArt(shared)
    val w = 1000
    val h = 1600
    val bars = previewBoxes.map { r ->
        val inset = (r.bottom - r.top) * h / 4f
        Rect((r.left * w).roundToInt(), (r.top * h + inset).roundToInt(), (r.right * w).roundToInt(), (r.bottom * h - inset).roundToInt())
    }
    // A bar's outline in stored units (an eighth of a raster pixel), its sides straight cubics, from its corner.
    fun outline(bw: Int, bh: Int): IntArray {
        val corners = listOf(0 to 0, bw to 0, bw to bh, 0 to bh, 0 to 0)
        return (listOf(0, 0) + corners.zipWithNext { (ax, ay), (bx, by) -> listOf(ax, ay, bx, by, bx, by) }.flatten()).toIntArray()
    }
    val shapes = bars.map { VectorShape(arrayOf(outline(it.width() * 8, it.height() * 8)), emptyArray()) }
    // A drawing's corner lands a raster pixel past (ox, oy); its box is in page px, two raster pixels each.
    val ops = bars.mapIndexed { i, b ->
        VDraw(2L * i, 0, b.left - 1L, b.top - 1L, b.width() / 2L + 2, b.height() / 2L + 2, null, 0, 0, 1, "", emptyList(), null)
    }
    val page = VectorPage(VHead(w.toLong(), h.toLong(), listOf(VPaint(128, 0, 0, 0))), shapes, ops)
    return QuranPageArt.Vector(VectorPainter(book, page), book)
}

/** A real review card with a small, locally installed page: earlier ink, the cue, then the covered answer. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ar-rTN-w360dp-h800dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class QuranExcerptPreviewTest {
    @get:Rule val compose = createComposeRule(effectContext = StandardTestDispatcher())

    private val refs = (1..3).map { QuranVerseReference(1, it) }
    private val boxes = previewBoxes
    private val highlights = QuranHighlights(mapOf(1 to refs.zip(boxes).associate { it.first to listOf(it.second) }))
    private val exposed = mutableSetOf<QuranVerseReference>()
    private lateinit var assetPath: String
    private lateinit var view: View

    @Before fun installPage() {
        WorkManagerTestInitHelper.initializeTestWorkManager(ApplicationProvider.getApplicationContext<Application>())
        assetPath = "quran/pages/page_001.webp"
        QuranTestPages[assetPath] = previewPage()
    }

    @After fun removePage() = QuranTestPages.clear()

    private fun catalog(path: String) = QuranCatalog(
        listOf(QuranPage(1, path, emptyList())), listOf(QuranSurah(1, "test", 1)),
        listOf("earlier-one", "cue-two", "answer-three").mapIndexed { i, text -> QuranSearchEntry(1, i + 1, text, 1) },
    )

    private fun showCard(path: String = assetPath, protected: Set<QuranVerseReference> = emptySet()) {
        val catalog = catalog(path)
        val point = HifzPoint(id = 3L, verse = refs[2], mistakes = listOf(HifzMistake(HifzKind.Word)), dueDay = 0L, createdAt = 0L)
        val queue = listOf(point)
        val state = HifzReviewState()
        val actions = object : HifzReviewActions {
            override fun grade(point: HifzPoint, grade: HifzGrade) {}
            override fun listenBefore(point: HifzPoint) {}
            override fun listen(point: HifzPoint) {}
            override fun drill(point: HifzPoint) {}
            override fun leaveCard() {}
            override fun more() {}
            override fun listenTo(ids: List<Long>) {}
            override fun dismiss() {}
        }
        state.follow(queue, actions)
        compose.setContent {
            view = LocalView.current
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalQuranHighlights provides highlights,
                LocalQuranExposure provides { exposed.addAll(it) },
            ) {
                AdhkarTheme {
                    HifzReviewCard(
                        state, catalog, queue, null, HifzAudioControls({}, {}, {}), emptySet(), 1L, actions,
                        maxHeight = 500.dp, beforeHidden = true, pointInView = true,
                        protectedVerses = protected,
                    )
                }
            }
        }
    }

    private fun waitForBand() {
        compose.waitUntil(15_000) { compose.onAllNodesWithTag("quran_excerpt_band", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
    }

    private fun inkAt(
        box: QuranHighlightRect, protected: Set<QuranVerseReference> = emptySet(), verticalFraction: Float = 0.5f,
    ): Int {
        val band = quranExcerpts(
            highlights, catalog(assetPath), refs[1], mark = QuranExcerptMark.None, showPrevious = true, protectedVerses = protected,
        ).single()
        val bounds = compose.onNodeWithTag("quran_excerpt_band", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val bitmap = compose.runOnIdle { Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) } }
        val x = (bounds.left + (box.left + box.right) / 2f * bounds.width).roundToInt()
        val y = (bounds.top + (box.top + (box.bottom - box.top) * verticalFraction - band.top) / (band.bottom - band.top) * bounds.height).roundToInt()
        return bitmap.getPixel(x, y).also { bitmap.recycle() }
    }

    @Test fun earlierInkIsVisibleInTheCard_andTheAnswerStaysCovered() {
        showCard()
        waitForBand()
        assertTrue("earlier verse is visible", Color.red(inkAt(boxes[0])) < 40)
        // Paper above and below each earlier verse's ink: no tint, so no underline either (a mark draws both). Not the
        // line's last rows: the band ends with its last line, and its frame is there.
        for ((i, box) in boxes.take(2).withIndex()) {
            for (fraction in listOf(0.15f, 0.85f)) {
                val paper = inkAt(box, verticalFraction = fraction)
                assertTrue(
                    "previous verses have no tint or underline: verse ${i + 1} at $fraction of its box is " +
                        "${Color.red(paper)},${Color.green(paper)},${Color.blue(paper)}",
                    Color.red(paper) > 245 && Color.green(paper) > 245 && Color.blue(paper) > 245,
                )
            }
        }
        assertTrue("the answer stays covered", Color.red(inkAt(boxes[2])) > 100)
        assertTrue(exposed.containsAll(refs.take(2)))
        assertFalse(refs[2] in exposed)

        compose.onNodeWithTag("quran_excerpt").performClick()
        compose.onNodeWithTag("quran_excerpt_text").performClick()
        compose.onNodeWithText("earlier-one", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("cue-two", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("answer-three", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test fun anEarlierUnansweredVerseIsNeitherShownNorCountedAsSeen() {
        val protected = setOf(refs[0])
        showCard(protected = protected)
        waitForBand()
        assertTrue("the protected verse stays covered", Color.red(inkAt(boxes[0], protected)) > 100)
        assertFalse(refs[0] in exposed)
        assertTrue(refs[1] in exposed)
        assertFalse(refs[2] in exposed)

        compose.onNodeWithTag("quran_excerpt").performClick()
        compose.onNodeWithTag("quran_excerpt_text").performClick()
        compose.onNodeWithText("earlier-one", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("cue-two", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("answer-three", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test fun aMissingPageFallbackDoesNotCountUnshownContextAsSeen() {
        showCard(path = "quran/pages/not-installed.webp")
        compose.waitUntil(15_000) { compose.onAllNodesWithTag("quran_excerpt", useUnmergedTree = true).fetchSemanticsNodes().isEmpty() }
        // Looking up a missing page starts the pack queries. Finish their first read before
        // Robolectric closes WorkManager's database underneath the next reader test. The source is
        // the process's: one an earlier test made reads that test's closed database and never
        // answers, and then there is nothing to finish.
        QuranAssets.source(ApplicationProvider.getApplicationContext<Application>())?.let { source ->
            runCatching { compose.waitUntil(15_000) { source.states.value.isNotEmpty() } }
        }
        compose.waitForIdle()
        assertTrue(refs[1] in exposed)
        assertFalse(refs[0] in exposed)
        assertFalse(refs[2] in exposed)
    }
}
