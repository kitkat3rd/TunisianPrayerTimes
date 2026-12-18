package com.tunisianprayertimes.ui

import kotlinx.coroutines.test.StandardTestDispatcher
import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.tunisianprayertimes.quran.QuranHighlightRect
import com.tunisianprayertimes.quran.QuranPage
import com.tunisianprayertimes.quran.vector.VDict
import com.tunisianprayertimes.quran.vector.VHead
import com.tunisianprayertimes.quran.vector.VectorBookArt
import com.tunisianprayertimes.quran.vector.VectorPage
import com.tunisianprayertimes.quran.vector.VectorPainter
import com.tunisianprayertimes.quran.vector.VectorShared
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class QuranPageOverlayScrollTest {
    @get:Rule val compose = createComposeRule(effectContext = StandardTestDispatcher())
    @get:Rule val folder = TemporaryFolder()

    @Before fun preparePageAssets() {
        // The fitted page also checks for the downloaded mushaf margins.
        WorkManagerTestInitHelper.initializeTestWorkManager(ApplicationProvider.getApplicationContext<Application>())
    }

    @After fun forgetThePage() = QuranTestPages.clear()

    private val overlayOpen = mutableStateOf(true)
    private val eraserOn = mutableStateOf(false)
    private var tappedY = Float.NaN
    private var zoomed = false
    private var erased = false

    private fun show(erasing: Boolean = false, onTafsirPage: (() -> Unit)? = null) {
        eraserOn.value = erasing
        // A blank vector page 360 by 600 (its raster twice that): the page's place and touch need its size only.
        val assetPath = "overlay-scroll-${folder.root.name}/page_001.webp"
        val shared = VectorShared(emptyList(), emptyList(), emptyList(),
            VDict(VHead(0, 0, emptyList()), emptyList(), emptyList(), emptyList(), emptyList(), IntArray(0)))
        val book = VectorBookArt(shared)
        QuranTestPages[assetPath] = QuranPageArt.Vector(VectorPainter(book, VectorPage(VHead(720, 1200, emptyList()), emptyList(), emptyList())), book)
        checkNotNull(loadQuranPageArt(ApplicationProvider.getApplicationContext<Application>(), assetPath))
        compose.setContent {
            Box(Modifier.fillMaxSize()) {
                QuranPageImage(
                    page = QuranPage(1, assetPath, emptyList()), active = true, pagesReady = true,
                    marks = QuranPageMarks(
                        hiddenRects = if (eraserOn.value) listOf(QuranHighlightRect(0f, 0f, 1f, 1f)) else emptyList(),
                    ),
                    keepVisible = emptyList(), scrollBehindOverlay = overlayOpen.value,
                    bottomInsetPx = { if (overlayOpen.value) 400 else 0 },
                    verseAt = { _, y -> tappedY = y; null }, rectsOf = { emptyList() },
                    erasing = eraserOn.value, lineAt = { _, _ -> QuranHighlightRect(0f, 0f, 1f, 1f) },
                    onTafsirPage = onTafsirPage,
                    onErased = { erased = true },
                    onTap = {}, onZoomChanged = { zoomed = it }, onSettled = {},
                )
                if (overlayOpen.value) Box(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(400.dp).background(Color.White).testTag("popup"),
                )
            }
        }
    }

    @Test
    fun printedPageOffersTheTafsirVersePickerToTalkBack() {
        var opened = false
        show(onTafsirPage = { opened = true })
        compose.openTafsirAccessibilityAction()
        assertTrue(opened)
    }

    private fun tapY(): Float {
        compose.onRoot().performTouchInput { click(Offset(centerX, 200f)) }
        compose.waitForIdle()
        return tappedY
    }

    private fun swipeUp() {
        compose.onRoot().performTouchInput { swipe(Offset(centerX, 340f), Offset(centerX, 140f), 300) }
        compose.waitForIdle()
    }

    @Test
    fun theFittedPageScrollsWithoutZoomingOrMovingThePopup() {
        show()
        val popup = compose.onNodeWithTag("popup").getUnclippedBoundsInRoot()
        val before = tapY()
        swipeUp()
        assertTrue("the page scrolled beneath the same screen position", tapY() > before + 0.1f)
        assertTrue("scrolling did not zoom", !zoomed)
        compose.onNodeWithTag("popup").assertIsDisplayed()
        assertEquals(popup, compose.onNodeWithTag("popup").getUnclippedBoundsInRoot())
        // The reverse drag brings the earlier lines back without dismissing the card.
        compose.onRoot().performTouchInput { swipe(Offset(centerX, 140f), Offset(centerX, 340f), 300) }
        compose.waitForIdle()
        assertEquals(before, tapY(), 0.02f)
    }

    @Test
    fun verticalDragsScrollCoveredTextInsteadOfErasingIt() {
        show(erasing = true)
        compose.runOnIdle { eraserOn.value = false }
        val before = tapY()
        compose.runOnIdle { eraserOn.value = true }
        swipeUp()
        assertTrue("vertical navigation must not reveal an answer", !erased)
        compose.runOnIdle { eraserOn.value = false }
        assertTrue("the covered page scrolled", tapY() > before + 0.1f)
        compose.onNodeWithTag("popup").assertIsDisplayed()
    }

    @Test
    fun closingThePopupRestoresTheFittedPage() {
        show()
        val before = tapY()
        swipeUp()
        compose.runOnIdle { overlayOpen.value = false }
        compose.waitForIdle()
        assertEquals(before, tapY(), 0.02f)
    }

    @Test
    fun withoutThePopupTheWholePageKeepsItsExistingFitBehavior() {
        overlayOpen.value = false
        show()
        val before = tapY()
        swipeUp()
        assertEquals(before, tapY(), 0.02f)
        assertTrue(!zoomed)
    }
}
