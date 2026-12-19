package com.tunisianprayertimes.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import android.app.Application
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.roundToInt

// Robolectric: the file holding the sizes also makes its Paints when first read.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class QuranTextScaleStepTest {
    private fun percent(scale: Float) = (scale * 100).roundToInt()

    @Test
    fun aTapMovesOnePercent() {
        assertEquals(101, percent(quranSteppedTextScale(1f, larger = true)))
        assertEquals(149, percent(quranSteppedTextScale(1.5f, larger = false)))
        assertEquals(151, percent(quranSteppedTextScale(1.5f, larger = true)))
    }

    @Test
    fun stepsThroughEveryPercentWithoutSkipping() {
        var scale = QuranTextScaleRange.start
        val seen = mutableListOf(percent(scale))
        while (scale < QuranTextScaleRange.endInclusive) {
            scale = quranSteppedTextScale(scale, larger = true)
            seen += percent(scale)
        }
        assertEquals((100..300).toList(), seen)
        while (scale > QuranTextScaleRange.start) {
            scale = quranSteppedTextScale(scale, larger = false)
            seen += percent(scale)
        }
        assertEquals((100..300).toList() + (299 downTo 100).toList(), seen)
    }

    @Test
    fun theFitWidthStopIsTheExactCropScale() {
        val stop = percent(QuranFramelessScale)
        assertEquals(QuranFramelessScale, quranSteppedTextScale((stop - 1) / 100f, larger = true), 0f)
        assertEquals(QuranFramelessScale, quranSteppedTextScale((stop + 1) / 100f, larger = false), 0f)
        assertEquals(stop + 1, percent(quranSteppedTextScale(QuranFramelessScale, larger = true)))
        assertEquals(stop - 1, percent(quranSteppedTextScale(QuranFramelessScale, larger = false)))
    }

    @Test
    fun aLongHoldGoesToTheNextMultipleOfItsStride() {
        assertEquals(125, percent(quranSteppedTextScale(1.23f, larger = true, stride = 5)))
        assertEquals(130, percent(quranSteppedTextScale(1.25f, larger = true, stride = 5)))
        assertEquals(120, percent(quranSteppedTextScale(1.23f, larger = false, stride = 5)))
        assertEquals(120, percent(quranSteppedTextScale(1.25f, larger = false, stride = 5)))
    }

    @Test
    fun staysWithinTheRange() {
        assertEquals(QuranTextScaleRange.start, quranSteppedTextScale(QuranTextScaleRange.start, larger = false), 0f)
        assertEquals(QuranTextScaleRange.endInclusive, quranSteppedTextScale(QuranTextScaleRange.endInclusive, larger = true), 0f)
        assertEquals(QuranTextScaleRange.endInclusive, quranSteppedTextScale(2.98f, larger = true, stride = 5), 0f)
    }
}
