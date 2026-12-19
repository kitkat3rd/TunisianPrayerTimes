package com.tunisianprayertimes.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The page fitted whole (quranPageFit): the page and its margin fill the view, on phones and tablets of any shape. */
class QuranPageFitTest {
    // The vector page (page px) and its margin's reach, as in the book of 12 Dec 2026.
    private val pageWidth = 3304f
    private val pageHeight = 5107f
    private val share = 245f / 3304f

    private fun check(viewWidth: Float, viewHeight: Float, gap: Float, fillsWidth: Boolean) {
        val f = quranPageFit(viewWidth, viewHeight, pageWidth, pageHeight, share, fillWidth = false, gap = gap)
        val width = pageWidth * (1f + share) * f
        val height = pageHeight * f
        assertTrue("within the width", width <= viewWidth - 2f * gap + 0.01f)
        assertTrue("within the height", height <= viewHeight - 2f * gap + 0.01f)
        if (fillsWidth) assertEquals(viewWidth - 2f * gap, width, 0.5f) else assertEquals(viewHeight - 2f * gap, height, 0.5f)
    }

    @Test fun aPhoneInPortraitFillsItsWidth() = check(1080f, 2219f, 10f, fillsWidth = true)

    @Test fun aTabletInPortraitFillsItsWidth() = check(1600f, 2460f, 8f, fillsWidth = true)

    @Test fun aSquareFoldableFillsItsHeight() = check(2208f, 1768f, 10f, fillsWidth = false)

    @Test fun aTabletOnItsSideFillsItsHeight() = check(2560f, 1500f, 8f, fillsWidth = false)

    @Test fun aPhoneOnItsSideFillsItsWidthWithThePageAndItsMargin() {
        val f = quranPageFit(2400f, 1000f, pageWidth, pageHeight, share, fillWidth = true, gap = 10f)
        assertEquals(2400f, pageWidth * (1f + share) * f, 0.01f)
        assertTrue("taller than the view: it scrolls", pageHeight * f > 1000f)
    }

    @Test fun thePageWithoutItsFrameFillsTheWidthAlone() =
        assertEquals(1080f / pageWidth, quranPageFit(1080f, 600f, pageWidth, pageHeight, 0f, fillWidth = true, gap = 10f), 1e-6f)

    @Test fun thePageLiesTowardItsInnerSide() {
        assertEquals(-50f, quranPageSideShift(1000f, 0.1f, onRight = true), 1e-4f)
        assertEquals(50f, quranPageSideShift(1000f, 0.1f, onRight = false), 1e-4f)
        assertEquals(0f, quranPageSideShift(1000f, 0f, onRight = true), 1e-4f)
    }
}
