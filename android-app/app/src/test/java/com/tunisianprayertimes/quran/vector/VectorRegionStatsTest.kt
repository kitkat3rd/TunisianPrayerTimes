package com.tunisianprayertimes.quran.vector

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs

/**
 * The coloured drawings of the book: how many are drawn as one path a colour ([colourAreas]) and how many in layers,
 * and, for the first, whether the paths still are the ink: the coverage and the paths added up (PLUS) are drawn, each
 * at most 256 px on its longer side and never finer than the page's raster, and their pixels compared (a patch of 3 x 3
 * pixels off by more than 24 levels is a fault; lone pixels at the edges are counted, not faults). A local check,
 * skipped where the book is not.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class VectorRegionStatsTest {
    private val book = File(System.getenv("QURAN_VECTOR_BOOK") ?: "D:\\MushafVectorBook\\size_work\\vexport_1203\\mvp3_1203\\book\\out_book_T3_v5")

    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }
    private val plus = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; blendMode = BlendMode.PLUS }

    /**
     * The pixels where the coverage and the paths drawn differ by more than 24 levels, and of them those whose 8
     * neighbours all differ too: a lone pixel is the edges' anti-aliasing, a patch is ink lost or added.
     */
    private fun inkDiff(p: VectorPaths, areas: Array<ColourArea>): Pair<Int, Int> {
        val b = p.bounds
        val s = minOf(0.125f, 256f / maxOf(b.width(), b.height(), 1f))
        val w = (b.width() * s).toInt() + 3
        val h = (b.height() * s).toInt() + 3
        val m = Matrix().apply { setTranslate(-b.left, -b.top); postScale(s, s); postTranslate(1f, 1f) }
        val one = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val two = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        Canvas(one).apply { concat(m); drawPath(p.cov, ink) }
        Canvas(two).apply { concat(m); for (a in areas) drawPath(a.path, plus) }
        val x = IntArray(w * h)
        val y = IntArray(w * h)
        one.getPixels(x, 0, w, 0, 0, w, h)
        two.getPixels(y, 0, w, 0, 0, w, h)
        one.recycle()
        two.recycle()
        val big = BooleanArray(w * h) { abs((x[it] ushr 24) - (y[it] ushr 24)) > 24 }
        var thick = 0
        for (j in 1 until h - 1) for (i in 1 until w - 1) {
            var all = true
            for (dj in -1..1) for (di in -1..1) if (!big[(j + dj) * w + i + di]) all = false
            if (all) thick++
        }
        return big.count { it } to thick
    }

    @Test
    fun colouredDrawings() {
        assumeTrue(book.isDirectory)
        val sh = readVectorShared(File(book, "shared.mv3s").readBytes())
        var coloured = 0
        var paths = 0
        var layered = 0
        var byRefOnly = 0
        val faults = ArrayList<String>()
        val edges = ArrayList<String>()
        fun look(s: VectorShape, what: String) {
            if (s.regions.isEmpty()) return
            coloured++
            if (s.regions.all { it.byRef }) byRefOnly++
            val p = VectorPaths(s)
            val a = p.areas
            if (a == null) {
                layered++
                return
            }
            paths++
            if (p.cov.isEmpty) return
            val (px, thick) = inkDiff(p, a)
            if (thick > 0) faults += "$what: $thick px in patches" else if (px > 0) edges += "$what: $px px"
        }
        for ((i, s) in sh.shapes.withIndex()) look(s, "shared $i")
        val names = book.list()!!.filter { it.endsWith(".mvp3") }.sorted()
        for (name in names) {
            val page = readVectorPage(File(book, name).readBytes(), sh)
            for ((i, s) in page.shapes.withIndex()) look(s, "$name $i")
        }
        println(
            "${names.size} pages and the shared file: $coloured coloured drawings ($byRefOnly with regions by reference only): " +
                "$paths drawn as one path a colour, $layered in layers; ${faults.size} faults ${faults.take(10)}; " +
                "${edges.size} with lone pixels at their edges ${edges.take(10)}",
        )
        assertEquals("one path a colour, not the ink", 0, faults.size)
    }
}
