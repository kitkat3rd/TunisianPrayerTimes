package com.tunisianprayertimes.ui

import kotlinx.coroutines.test.StandardTestDispatcher
import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.swipe
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.tunisianprayertimes.quran.QuranPage
import com.tunisianprayertimes.quran.vector.VDict
import com.tunisianprayertimes.quran.vector.VHead
import com.tunisianprayertimes.quran.vector.VectorBookArt
import com.tunisianprayertimes.quran.vector.VectorPage
import com.tunisianprayertimes.quran.vector.VectorPainter
import com.tunisianprayertimes.quran.vector.VectorShared
import kotlinx.coroutines.channels.ReceiveChannel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Zoomed in, a swipe across toward a side of the page already in view turns the page; short of it, the swipe pans. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class QuranZoomedSwipeTest {
    @get:Rule val compose = createComposeRule(effectContext = StandardTestDispatcher())
    @get:Rule val folder = TemporaryFolder()

    @After fun forgetThePage() = QuranTestPages.clear()

    private var zoomed = false
    /** The horizontal moves of each swipe handed to the pages, in order. */
    private val swipes = mutableListOf<ReceiveChannel<Float>>()

    private fun show() {
        // The page checks for the downloaded mushaf margins even with a test image.
        WorkManagerTestInitHelper.initializeTestWorkManager(ApplicationProvider.getApplicationContext<Application>())
        // A blank vector page 360 by 600 (its raster twice that): the page's place and touch need its size only.
        val assetPath = "zoomed-swipe-${folder.root.name}/page_001.webp"
        val shared = VectorShared(emptyList(), emptyList(), emptyList(),
            VDict(VHead(0, 0, emptyList()), emptyList(), emptyList(), emptyList(), emptyList(), IntArray(0)))
        val book = VectorBookArt(shared)
        QuranTestPages[assetPath] = QuranPageArt.Vector(VectorPainter(book, VectorPage(VHead(720, 1200, emptyList()), emptyList(), emptyList())), book)
        checkNotNull(loadQuranPageArt(ApplicationProvider.getApplicationContext<Application>(), assetPath))
        compose.setContent {
            Box(Modifier.fillMaxSize()) {
                QuranPageImage(
                    page = QuranPage(1, assetPath, emptyList()), active = true, pagesReady = true,
                    marks = QuranPageMarks(), keepVisible = emptyList(), scrollBehindOverlay = false, bottomInsetPx = { 0 },
                    verseAt = { _, _ -> null }, rectsOf = { emptyList() },
                    onSwipePages = { moves, _ -> swipes += moves },
                    onTap = {}, onZoomChanged = { zoomed = it }, onSettled = {},
                )
            }
        }
        compose.waitForIdle()
    }

    private fun zoomIn() {
        compose.onRoot().performTouchInput {
            pinch(
                Offset(centerX, centerY - 40f), Offset(centerX, centerY - 200f),
                Offset(centerX, centerY + 40f), Offset(centerX, centerY + 200f),
            )
        }
        compose.waitForIdle()
        assertTrue("the pinch zoomed the page in", zoomed)
    }

    private fun swipeRight() {
        compose.onRoot().performTouchInput { swipe(Offset(60f, centerY), Offset(300f, centerY), 300) }
        compose.waitForIdle()
    }

    /** Everything the swipe handed to the pages moved them: summed, its way across. */
    private fun ReceiveChannel<Float>.total(): Float {
        var sum = 0f
        while (true) sum += tryReceive().getOrNull() ?: return sum
    }

    @Test
    fun atRestASwipeAcrossIsThePagesOwn() {
        show()
        swipeRight()
        assertEquals(0, swipes.size)
    }

    @Test
    fun zoomedASwipePansUpToTheSideThenTurnsThePage() {
        show()
        zoomIn()
        // Zoomed about its middle, neither side of the page is in view: the first swipe pans toward one.
        swipeRight()
        assertEquals("a swipe short of the side pans the page", 0, swipes.size)
        // Pinched to more than twice its width, a few swipes bring its left side into view; the next one turns it.
        repeat(6) { if (swipes.isEmpty()) swipeRight() }
        assertEquals("a swipe toward the side in view goes on to the pages", 1, swipes.size)
        assertTrue("the pages follow the finger to the right", swipes.single().total() > 100f)
        assertTrue("the page is still zoomed until the pages turn", zoomed)
    }

    @Test
    fun zoomedAtTheSideASwipeTheOtherWayStillPans() {
        show()
        zoomIn()
        repeat(8) { if (swipes.isEmpty()) swipeRight() }
        assertEquals(1, swipes.size)
        compose.onRoot().performTouchInput { swipe(Offset(300f, centerY), Offset(60f, centerY), 300) }
        compose.waitForIdle()
        assertEquals("away from the side in view, the swipe pans back", 1, swipes.size)
    }

    @Test
    fun zoomedAnUpAndDownSwipeAtTheSidePans() {
        show()
        zoomIn()
        repeat(8) { if (swipes.isEmpty()) swipeRight() }
        assertEquals(1, swipes.size)
        compose.onRoot().performTouchInput { swipe(Offset(200f, centerY + 150f), Offset(230f, centerY - 150f), 300) }
        compose.waitForIdle()
        assertEquals("a swipe more up than across is the zoom's pan", 1, swipes.size)
    }
}
