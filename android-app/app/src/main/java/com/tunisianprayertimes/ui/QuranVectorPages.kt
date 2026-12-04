package com.tunisianprayertimes.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.RectF
import android.os.SystemClock
import android.util.Log
import android.util.LruCache
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.roundToInt
import com.tunisianprayertimes.quran.QuranHighlights
import com.tunisianprayertimes.quran.assets.QuranAssetSource
import com.tunisianprayertimes.quran.assets.QuranAssets
import com.tunisianprayertimes.quran.assets.open
import com.tunisianprayertimes.quran.vector.QuranVectorFiles
import com.tunisianprayertimes.quran.vector.VHead
import com.tunisianprayertimes.quran.vector.VectorBookArt
import com.tunisianprayertimes.quran.vector.VectorPainter
import com.tunisianprayertimes.quran.vector.readVectorPage
import com.tunisianprayertimes.quran.vector.readVectorShared
import com.tunisianprayertimes.quran.vector.vectorRowsPage

/*
 * The vector book in the app (VECTOR_BOOK_APP_PLAN_2026-12-03.md): quran/vector/shared.mv3s, the drawings every page
 * shares, beside pages/page_NNN.mvp3, one a page, named after the page's scan (FORMAT_MVP3.md, version 5), and the
 * verses' places on them. Where this install has the whole book ([QuranVectorFiles.complete]), every page is drawn from
 * it; else from the book's type, else its scan.
 */

/** A page's vector file beside its scan: quran/pages/page_042.webp → quran/vector/pages/page_042.mvp3. */
internal fun quranVectorPagePath(scanAssetPath: String): String =
    scanAssetPath.replace("quran/pages/", "${QuranVectorFiles.Folder}/pages/").substringBeforeLast('.') + ".mvp3"

/** The shared file, once read, with where it was read from: a book downloaded again is read again. */
@Volatile private var quranVectorBook: Pair<QuranAssetSource, VectorBookArt>? = null
private val quranVectorBookLock = Any()

/** Whether the vector book's shared file has been read in this process: its pages are then the ones shown. */
internal fun quranVectorBookRead(): Boolean = quranVectorBook != null

/**
 * Reads the vector book's shared file ahead, as the Quran tab opens: the first page then waits for its own file only
 * (the shared file takes about 0.8 s on a Redmi 12). IO thread.
 */
internal fun preloadQuranVectorBook(context: Context) {
    if (QuranVectorFiles.complete(context)) loadQuranVectorBook(context)
}

/** The vector book's shared drawings, where this install has the whole book; null otherwise. IO thread. */
private fun loadQuranVectorBook(context: Context): VectorBookArt? {
    if (!QuranVectorFiles.complete(context)) return null
    val file = QuranAssets.resolve(context, QuranVectorFiles.Shared) ?: return null
    quranVectorBook?.let { (source, art) -> if (source == file) return art }
    synchronized(quranVectorBookLock) {
        quranVectorBook?.let { (source, art) -> if (source == file) return art }
        val t0 = SystemClock.elapsedRealtime()
        val shared = readVectorShared(file.open(context).use { it.readBytes() })
        if (quranVectorTimed()) {
            Log.d(QuranVectorLog, "shared file read in ${SystemClock.elapsedRealtime() - t0} ms: ${shared.shapes.size} drawings")
        }
        // Pages read against another copy of the shared file name its drawings as that copy did.
        QuranVectorPageCache.evictAll()
        return VectorBookArt(shared).also { quranVectorBook = file to it }
    }
}

/**
 * The last few vector pages read, each with its bitmap once drawn: the page and its neighbours in both forms, with and
 * without the frame ([cacheKey]), sharing their drawings: a step of «حجم الخط» either way reads no file again.
 */
private val QuranVectorPageCache = LruCache<String, QuranPageArt.Vector>(6)

private fun cacheKey(scanAssetPath: String, frameless: Boolean) = if (frameless) "$scanAssetPath#frameless" else scanAssetPath

/**
 * Memory only; [loadQuranVectorPage] rechecks the book's source on the IO thread. The page in the other form, read
 * already, gives this one at once ([otherForm]): a step of «حجم الخط» shows no blank page.
 */
internal fun cachedQuranVectorPage(scanAssetPath: String, frameless: Boolean = false): QuranPageArt.Vector? =
    QuranVectorPageCache.get(cacheKey(scanAssetPath, frameless))
        ?: QuranVectorPageCache.get(cacheKey(scanAssetPath, !frameless))?.let { otherForm(scanAssetPath, it, frameless) }

/**
 * The page whose scan is at [scanAssetPath] drawn from the vector book, where this install has the whole book; null
 * otherwise. [frameless]: without its frame, cut to its text ([QuranVectorCrop]). IO thread.
 */
internal fun loadQuranVectorPage(context: Context, scanAssetPath: String, frameless: Boolean = false): QuranPageArt.Vector? {
    val book = loadQuranVectorBook(context) ?: return null
    // One read of a page at a time: its two forms asked at once (the reader opening at a size without the frame) share it.
    synchronized(QuranVectorPageReads.computeIfAbsent(scanAssetPath) { Any() }) {
        QuranVectorPageCache.get(cacheKey(scanAssetPath, frameless))?.takeIf { it.book === book }?.let { return it }
        QuranVectorPageCache.get(cacheKey(scanAssetPath, !frameless))?.takeIf { it.book === book }?.let { return otherForm(scanAssetPath, it, frameless) }
        val file = QuranAssets.resolve(context, quranVectorPagePath(scanAssetPath)) ?: return null
        val t0 = SystemClock.elapsedRealtime()
        val bytes = file.open(context).use { it.readBytes() }
        val page = readVectorPage(bytes, book.shared)
        if (quranVectorTimed()) {
            Log.d(QuranVectorLog, "$scanAssetPath: ${bytes.size} bytes read in ${SystemClock.elapsedRealtime() - t0} ms, ${page.shapes.size} drawings, ${page.ops.size} ops")
        }
        val art = QuranPageArt.Vector(VectorPainter(book, page), book, if (frameless) QuranVectorCrop else null, scanAssetPath.substringAfterLast('/'))
        return art.also { QuranVectorPageCache.put(cacheKey(scanAssetPath, frameless), it) }
    }
}

/** A lock for each page's file, by its scan's path: at most 603. */
private val QuranVectorPageReads = java.util.concurrent.ConcurrentHashMap<String, Any>()

/**
 * The page of [other] in its other form, [frameless] or not: its drawings and its units for the rows shared, and until
 * its own bitmap is made, one from [other]'s: its text cut out of it, or put back where it lies on the page. Made at
 * once: a step of «حجم الخط» shows no blank page.
 */
private fun otherForm(scanAssetPath: String, other: QuranPageArt.Vector, frameless: Boolean): QuranPageArt.Vector {
    val art = other.withCrop(if (frameless) QuranVectorCrop else null)
    other.anyRaster()?.let { art.seed(quranVectorSeed(it.asAndroidBitmap(), frameless, other.painter.textBox, other.painter.page.head).asImageBitmap()) }
    return art.also { QuranVectorPageCache.put(cacheKey(scanAssetPath, frameless), it) }
}

/**
 * [text]: the page's lines and headings in its raster's pixels ([VectorPainter.textBox]: the lines' bands, which reach
 * over the frame's rules), [head] the raster's size.
 */
private fun quranVectorSeed(from: Bitmap, frameless: Boolean, text: RectF, head: VHead): Bitmap {
    val c = QuranVectorCrop
    if (frameless) {
        val x = (c.left * from.width).roundToInt().coerceIn(0, from.width - 1)
        val y = (c.top * from.height).roundToInt().coerceIn(0, from.height - 1)
        val w = ((c.right - c.left) * from.width).roundToInt().coerceIn(1, from.width - x)
        val h = ((c.bottom - c.top) * from.height).roundToInt().coerceIn(1, from.height - y)
        // The text alone: the rules of the frame that lie in the crop are left out, as the page without its frame is.
        // One pixel more inside: the rules' last pixels are grey where they share one with the paper.
        val kx = from.width / head.w.toFloat()
        val ky = from.height / head.h.toFloat()
        val inside = QuranVectorFrameInside
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { page ->
            Canvas(page).apply {
                drawColor(android.graphics.Color.WHITE)
                clipRect(
                    maxOf(text.left * kx, inside.left * from.width + 1f) - x, maxOf(text.top * ky, inside.top * from.height + 1f) - y,
                    minOf(text.right * kx, inside.right * from.width - 1f) - x, minOf(text.bottom * ky, inside.bottom * from.height - 1f) - y,
                )
                drawBitmap(from, Rect(x, y, x + w, y + h), Rect(0, 0, w, h), null)
            }
        }
    }
    val w = (from.width / (c.right - c.left)).roundToInt()
    val h = (from.height / (c.bottom - c.top)).roundToInt()
    return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { page ->
        Canvas(page).apply {
            drawColor(android.graphics.Color.WHITE)
            drawBitmap(from, c.left * w, c.top * h, null)
        }
    }
}

/**
 * [art]'s units for the rows of large text, their verses from [places] (the vector book's) of page [number]; made once
 * a page. Off the main thread: every drawing of the page is measured.
 */
internal fun quranVectorRows(art: QuranPageArt.Vector, places: QuranHighlights, number: Int): QuranVectorRowsArt {
    art.rows?.let { return it }
    val t0 = SystemClock.elapsedRealtime()
    val rows = QuranVectorRowsArt(art.painter, vectorRowsPage(art.painter, places, number))
    if (quranVectorTimed()) Log.d(QuranVectorLog, "page $number: ${rows.rows.units.size} units for rows in ${SystemClock.elapsedRealtime() - t0} ms")
    return rows.also { art.rows = it }
}
