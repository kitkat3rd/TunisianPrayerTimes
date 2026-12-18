package com.tunisianprayertimes.quran.vector

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNotNull
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.zip.ZipFile

/**
 * The book read from its flat copy (VectorSharedFlat) draws every page as the decoded book does, pixel for pixel; and
 * so it does again after many other pages have pushed the first ones' paths out of VectorBookArt's budget (13 Dec 2026,
 * memory: the paths are no longer kept for ever). On the pack built in this checkout; skipped where there is none.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class VectorFlatBookRenderTest {
    private val zip: File? = System.getenv("QURAN_VECTOR_ZIP")?.let(::File)
        ?: File("../quran-assets/build").listFiles { f -> f.name.startsWith("quran_vector-") && f.name.endsWith(".zip") }
            ?.maxByOrNull { it.lastModified() }

    private fun render(p: VectorPainter): IntArray {
        val w = (p.page.head.w / 4).toInt()
        val h = (p.page.head.h / 4).toInt()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.WHITE)
        p.draw(c, Matrix().apply { setScale(0.25f, 0.25f) })
        val px = IntArray(w * h)
        bmp.getPixels(px, 0, w, 0, 0, w, h)
        bmp.recycle()
        return px
    }

    @Test
    fun pagesDrawnFromTheFlatBookAreTheDecodedBooksPixelForPixel() {
        assumeTrue("no vector pack in quran-assets/build", zip?.isFile == true)
        ZipFile(zip!!).use { z ->
            fun bytes(path: String) = z.getInputStream(z.getEntry(path)).readBytes()
            val decoded = readVectorShared(bytes("quran/vector/shared.mv3s"))
            val file = File.createTempFile("shared", ".flat").apply { deleteOnExit() }
            writeVectorSharedFlat(decoded, "key-1", file)
            val flatBook = readVectorSharedFlat(file, "key-1")
            assertNotNull(flatBook)
            val a = VectorBookArt(decoded)
            val b = VectorBookArt(flatBook!!)
            fun page(n: Int) = "quran/vector/pages/page_%03d.mvp3".format(n)
            val checked = listOf(1, 2, 187, 438, 603)
            val first = checked.associateWith { n -> render(VectorPainter(a, readVectorPage(bytes(page(n)), decoded))) }
            for (n in checked) {
                assertArrayEquals("page $n", first[n], render(VectorPainter(b, readVectorPage(bytes(page(n)), flatBook))))
            }
            // Many other pages through the flat book: the checked pages' paths leave its budget, then are made again.
            for (n in 3..80) render(VectorPainter(b, readVectorPage(bytes(page(n)), flatBook)))
            for (n in checked) {
                assertArrayEquals("page $n again", first[n], render(VectorPainter(b, readVectorPage(bytes(page(n)), flatBook))))
            }
        }
    }
}
