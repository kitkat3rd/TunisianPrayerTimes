package com.tunisianprayertimes.quran.vector

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs

/**
 * The renderer against the PC chain's picture of the same page (`vector_mvp3 pic5 BOOK TAG OUT 4 8`: the page's raster
 * drawn with 8 x 8 samples a pixel, each 4 x 4 pixels averaged: half a pixel a page px). The rule of the M1b check:
 * a mean difference of 3 levels at most, and no patch of 65 levels or more thicker than 2 px (the edges' anti-aliasing
 * differs, the drawing must not). The same picture drawn one raster pixel to each side must differ more: that proves
 * where a drawing's pixel lands (FORMAT_MVP2.md, "Drawing a drawing"). A local check, skipped where the book is not.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class VectorPageRenderTest {
    private val book = File(System.getenv("QURAN_VECTOR_BOOK") ?: "D:\\MushafVectorBook\\size_work\\vexport_1203\\mvp3_1203\\book\\out_book_T3_v5")
    private val refs = File(System.getenv("QURAN_VECTOR_CHECK") ?: "D:\\MushafVectorBook\\app_vector\\check")
    private val out = File("build/vector-check")

    private class Diff(val mean: Double, val over: Int, val thick: Int) {
        override fun toString() = "mean %.2f, %d px of 65+, %d of them in patches over 2 px".format(mean, over, thick)
    }

    private fun render(p: VectorPainter, w: Int, h: Int, dx: Float, dy: Float): IntArray {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.WHITE)
        p.draw(c, Matrix().apply { setScale(0.25f, 0.25f); preTranslate(dx, dy) })
        val px = IntArray(w * h)
        bmp.getPixels(px, 0, w, 0, 0, w, h)
        bmp.recycle()
        return px
    }

    private fun diff(a: IntArray, b: IntArray, w: Int, h: Int, picture: File? = null): Diff {
        var sum = 0L
        val big = BooleanArray(w * h)
        val pic = picture?.let { IntArray(w * h) }
        for (i in a.indices) {
            val dr = abs((a[i] shr 16 and 0xFF) - (b[i] shr 16 and 0xFF))
            val dg = abs((a[i] shr 8 and 0xFF) - (b[i] shr 8 and 0xFF))
            val db = abs((a[i] and 0xFF) - (b[i] and 0xFF))
            sum += dr + dg + db
            val d = maxOf(dr, dg, db)
            big[i] = d >= 65
            if (pic != null) pic[i] = if (big[i]) 0xFF0000 else (255 - minOf(255, 4 * d)) * 0x010101
        }
        var thick = 0
        for (y in 1 until h - 1) for (x in 1 until w - 1) {
            var all = true
            for (yy in -1..1) for (xx in -1..1) if (!big[(y + yy) * w + x + xx]) all = false
            if (all) thick++
        }
        if (picture != null && pic != null) png(picture, pic, w, h)
        return Diff(sum / (3.0 * a.size), big.count { it }, thick)
    }

    private fun png(f: File, px: IntArray, w: Int, h: Int) {
        f.parentFile?.mkdirs()
        val bmp = Bitmap.createBitmap(IntArray(px.size) { px[it] or (0xFF shl 24) }, w, h, Bitmap.Config.ARGB_8888)
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
    }

    private fun maxDiff(a: Int, b: Int): Int = maxOf(
        abs((a shr 16 and 0xFF) - (b shr 16 and 0xFF)),
        abs((a shr 8 and 0xFF) - (b shr 8 and 0xFF)),
        abs((a and 0xFF) - (b and 0xFF)),
    )

    /** The spots of 65 levels or more (8-connected), the largest first; the four largest written enlarged: the PC's | Android's | the difference. */
    private fun spots(tag: String, got: IntArray, want: IntArray, w: Int, h: Int) {
        val big = BooleanArray(w * h) { maxDiff(got[it], want[it]) >= 65 }
        val seen = BooleanArray(w * h)
        val stack = IntArray(w * h)
        val found = ArrayList<IntArray>()
        for (i in big.indices) {
            if (!big[i] || seen[i]) continue
            var sp = 0
            stack[sp++] = i
            seen[i] = true
            var n = 0
            var x0 = w
            var y0 = h
            var x1 = -1
            var y1 = -1
            while (sp > 0) {
                val j = stack[--sp]
                n++
                val x = j % w
                val y = j / w
                x0 = minOf(x0, x); y0 = minOf(y0, y); x1 = maxOf(x1, x); y1 = maxOf(y1, y)
                for (dy in -1..1) for (dx in -1..1) {
                    val xx = x + dx
                    val yy = y + dy
                    if (xx < 0 || yy < 0 || xx >= w || yy >= h) continue
                    val k = yy * w + xx
                    if (big[k] && !seen[k]) {
                        seen[k] = true
                        stack[sp++] = k
                    }
                }
            }
            found += intArrayOf(n, x0, y0, x1, y1)
        }
        found.sortByDescending { it[0] }
        println("$tag: ${found.size} spots of 65+; the largest: " + found.take(10).joinToString { "${it[0]} px at x ${it[1]}-${it[3]}, y ${it[2]}-${it[4]}" })
        val cw = 80
        val ch = 50
        val z = 6
        for ((k, c) in found.take(4).withIndex()) {
            val left = ((c[1] + c[3]) / 2 - cw / 2).coerceIn(0, w - cw)
            val top = ((c[2] + c[4]) / 2 - ch / 2).coerceIn(0, h - ch)
            val ow = 3 * cw * z + 8
            val px = IntArray(ow * ch * z) { 0x808080 }
            for (panel in 0..2) for (y in 0 until ch * z) for (x in 0 until cw * z) {
                val i = (top + y / z) * w + left + x / z
                px[y * ow + panel * (cw * z + 4) + x] = when (panel) {
                    0 -> want[i]
                    1 -> got[i]
                    else -> maxDiff(got[i], want[i]).let { d -> if (d >= 65) 0xFF0000 else (255 - minOf(255, 4 * d)) * 0x010101 }
                }
            }
            png(File(out, "${tag}_spot$k.png"), px, ow, ch * z)
        }
    }

    private fun check(tag: String) {
        val ref = File(refs, "${tag}_ref_b4_s8.png")
        assumeTrue("no vector book here", book.isDirectory && ref.isFile)
        val t0 = System.nanoTime()
        val sh = readVectorShared(File(book, "shared.mv3s").readBytes())
        val page = readVectorPage(File(book, "$tag.mvp3").readBytes(), sh)
        val painter = VectorPainter(VectorBookArt(sh), page)
        val t1 = System.nanoTime()
        val img = checkNotNull(BitmapFactory.decodeFile(ref.path)) { "cannot read $ref" }
        val w = img.width
        val h = img.height
        val want = IntArray(w * h).also { img.getPixels(it, 0, w, 0, 0, w, h) }
        img.recycle()
        val t2 = System.nanoTime()
        val got = render(painter, w, h, 0f, 0f)
        val t3 = System.nanoTime()
        png(File(out, "${tag}_android.png"), got, w, h)
        val d0 = diff(got, want, w, h, File(out, "${tag}_diff.png"))
        spots(tag, got, want, w, h)
        val shifted = listOf(-1f to 0f, 1f to 0f, 0f to -1f, 0f to 1f).associateWith { (dx, dy) -> diff(render(painter, w, h, dx, dy), want, w, h) }
        println("$tag: read %.0f ms, drawn %d x %d in %.0f ms (the first time: paths made); %s".format((t1 - t0) / 1e6, w, h, (t3 - t2) / 1e6, d0))
        for ((s, d) in shifted) println("$tag moved ${s.first.toInt()}, ${s.second.toInt()} raster px: $d")
        assertTrue("$tag: $d0", d0.mean <= 3.0 && d0.thick == 0)
        for ((s, d) in shifted) assertTrue("$tag moved $s: ${d.mean} not above ${d0.mean}", d.mean > d0.mean)
    }

    @Test fun page311() = check("p311")

    @Test fun page597() = check("p597")
}
