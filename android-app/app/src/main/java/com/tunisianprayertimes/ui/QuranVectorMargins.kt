package com.tunisianprayertimes.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.tunisianprayertimes.quran.assets.QuranAssetSource
import com.tunisianprayertimes.quran.assets.QuranAssets
import com.tunisianprayertimes.quran.assets.open
import com.tunisianprayertimes.quran.vector.QuranVectorFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/*
 * The vector book's outer margin (quran/vector/margins.bin): what the print has outside its frame, beside the line each
 * belongs to: the stack of each eighth of a hizb (480 on 478 pages), the 15 sajda signs and the reading notes (88), as
 * the book's margin layer draws them from the photos of the print, each drawing kept once and placed on its pages. It is
 * drawn beside the printed page with its frame only ([QuranFontCanvas]), fitted whole or filling the width of a phone on
 * its side (owner, 13 Dec 2026), not beside the page without its frame nor the rows; the page and its margin are fitted
 * together ([quranPageFit]), the margin on the page's outer side as in the print ([QuranMargins.onRight]).
 */

/** The vector book's margin, read once ([loadQuranMargins]). */
internal class QuranMargins(
    /** The vector page in its own units (page px, half its raster's pixels). */
    val pageWidth: Float,
    val pageHeight: Float,
    /**
     * How far the margin's drawings reach past the page, the most on any page of the book (page px), measured as the file
     * is read: 245 in the book of 12 Dec 2026, where the file's own room for them is 330.
     */
    val reach: Float,
    private val paints: Array<Paint>,
    /** Each drawing once: its colour (an index in [paints]) and its outlines from its first point, filled even-odd. */
    private val shapes: Array<Pair<Int, Path>>,
    /** By scan number: (drawing, x, y) for each placement on the page, x and y the drawing's first point. */
    private val pages: Map<Int, FloatArray>,
    /** The scans whose margin is on their right: the printed page odd (the file's flag). */
    private val rightPages: Set<Int>,
) {
    /** The room the margin needs beside the page, over the page's width. */
    val share: Float get() = reach / pageWidth

    fun has(scan: Int): Boolean = pages.containsKey(scan)

    /**
     * Whether the page of scan [scan] has its margin on its right: its outer side, as in the print, where a right-hand
     * page (printed page odd) has it on the right. A page without a margin follows the same rule: the printed page is the
     * scan's number plus 1 (in margins.bin, all of its 492 pages: the right on even scans).
     */
    fun onRight(scan: Int): Boolean = if (pages.containsKey(scan)) scan in rightPages else scan % 2 == 0

    /**
     * The margin of the page of scan [scan] at [scale] pixels to a page px, as pictures: one for each side of the page
     * its drawings lie on, each placed at whole pixels from the page's top left (so drawn there it is as sharp as
     * [draw] draws it). Off the main thread: drawn as paths on screen, the margin was redrawn on the GPU every frame of
     * a page turn (about 15 ms a frame on a Pixel 6). Null for a page without a margin.
     */
    fun pictures(scan: Int, scale: Float): QuranMarginPictures? {
        val placed = pages[scan] ?: return null
        val sides = arrayOf(android.graphics.RectF(), android.graphics.RectF())
        val box = android.graphics.RectF()
        var i = 0
        while (i + 2 < placed.size) {
            val path = shapes[placed[i].toInt()].second
            @Suppress("DEPRECATION") path.computeBounds(box, true)
            box.set((placed[i + 1] + box.left) * scale, (placed[i + 2] + box.top) * scale, (placed[i + 1] + box.right) * scale, (placed[i + 2] + box.bottom) * scale)
            sides[if (placed[i + 1] < pageWidth / 2f) 0 else 1].union(box)
            i += 3
        }
        val out = ArrayList<QuranMarginPicture>(2)
        for ((side, bounds) in sides.withIndex()) {
            if (bounds.isEmpty) continue
            // A pixel more on each side: the edges' smoothing.
            val x0 = kotlin.math.floor(bounds.left).toInt() - 1
            val y0 = kotlin.math.floor(bounds.top).toInt() - 1
            val w = kotlin.math.ceil(bounds.right).toInt() + 1 - x0
            val h = kotlin.math.ceil(bounds.bottom).toInt() + 1 - y0
            if (w <= 0 || h <= 0 || w.toLong() * h > 16_000_000L) continue
            val bitmap = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.translate(-x0.toFloat(), -y0.toFloat())
            var j = 0
            while (j + 2 < placed.size) {
                if ((placed[j + 1] < pageWidth / 2f) == (side == 0)) {
                    val (colour, path) = shapes[placed[j].toInt()]
                    val saved = canvas.save()
                    canvas.translate(placed[j + 1] * scale, placed[j + 2] * scale)
                    canvas.scale(scale, scale)
                    canvas.drawPath(path, paints[colour])
                    canvas.restoreToCount(saved)
                }
                j += 3
            }
            out += QuranMarginPicture(x0, y0, quranGpuBitmap(bitmap))
        }
        return QuranMarginPictures(scan, scale, out)
    }

    /** The margin of the page of scan [scan], the page's top left at ([left], [top]), [scale] pixels to a page px. */
    fun draw(canvas: Canvas, scan: Int, left: Float, top: Float, scale: Float) {
        val placed = pages[scan] ?: return
        var i = 0
        while (i + 2 < placed.size) {
            val (colour, path) = shapes[placed[i].toInt()]
            val saved = canvas.save()
            canvas.translate(left + placed[i + 1] * scale, top + placed[i + 2] * scale)
            canvas.scale(scale, scale)
            canvas.drawPath(path, paints[colour])
            canvas.restoreToCount(saved)
            i += 3
        }
    }
}

/** A side of a page's margin drawn ([QuranMargins.pictures]): its top left in whole pixels from the page's top left. */
internal class QuranMarginPicture(val left: Int, val top: Int, val image: android.graphics.Bitmap)

/** A page's margin as pictures, for the page of scan [scan] at [scale] pixels to a page px. */
internal class QuranMarginPictures(val scan: Int, val scale: Float, val sides: List<QuranMarginPicture>) {
    fun recycle() = sides.forEach { it.image.recycle() }
}

/**
 * margins.bin (S32's pack_margins.py, little endian; a varint is LEB128, a signed one zigzag): "MQM1", u16 version 1,
 * u16 grid (its units a page px), u16 page width, u16 page height, u16 margin (page px), u8 colours, each (r, g, b);
 * then its drawings, each: u8 colour, varint contours, each contour a varint count of cubic segments and its 1 + 3 x
 * count points, each a signed (dx, dy) from the point before (the first from the drawing's first point); then its pages,
 * each: u16 scan, u8 odd, varint items, each item: u8 kind, u8 line, varint placements, each: varint drawing, signed x,
 * signed y.
 */
internal fun readQuranMargins(bytes: ByteArray): QuranMargins {
    var pos = 0
    fun u8(): Int = bytes[pos++].toInt() and 0xFF
    fun u16(): Int = u8() or (u8() shl 8)
    fun varint(): Long {
        var n = 0L
        var shift = 0
        while (true) {
            val b = u8()
            n = n or ((b and 0x7F).toLong() shl shift)
            if (b and 0x80 == 0) return n
            shift += 7
        }
    }
    fun signed(): Long = varint().let { (it ushr 1) xor -(it and 1) }
    require(bytes.size > 4 && String(bytes, 0, 4, Charsets.US_ASCII) == "MQM1") { "not a margins file" }
    pos = 4
    val version = u16()
    require(version == 1) { "margins version $version" }
    val grid = u16().toFloat()
    val pageWidth = u16().toFloat()
    val pageHeight = u16().toFloat()
    u16() // the file's own room for the margin (page px): wider than its drawings reach (see reach below)
    val paints = Array(u8()) {
        val r = u8()
        val g = u8()
        val b = u8()
        Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = android.graphics.Color.rgb(r, g, b) }
    }
    val shapes = Array(varint().toInt()) {
        val colour = u8()
        val path = Path().apply { fillType = Path.FillType.EVEN_ODD }
        var x = 0L
        var y = 0L
        repeat(varint().toInt()) {
            val segments = varint().toInt()
            x += signed(); y += signed()
            path.moveTo(x / grid, y / grid)
            repeat(segments) {
                val x1 = x + signed()
                val y1 = y + signed()
                val x2 = x1 + signed()
                val y2 = y1 + signed()
                x = x2 + signed(); y = y2 + signed()
                path.cubicTo(x1 / grid, y1 / grid, x2 / grid, y2 / grid, x / grid, y / grid)
            }
            path.close()
        }
        colour to path
    }
    val pages = HashMap<Int, FloatArray>()
    val rightPages = HashSet<Int>()
    repeat(varint().toInt()) {
        val scan = u16()
        if (u8() != 0) rightPages += scan
        val placed = ArrayList<Float>()
        repeat(varint().toInt()) {
            u8(); u8()
            repeat(varint().toInt()) {
                val shape = varint().toFloat()
                val x = signed() / grid
                val y = signed() / grid
                placed += shape; placed += x; placed += y
            }
        }
        pages[scan] = placed.toFloatArray()
    }
    require(pos == bytes.size) { "margins file: ${bytes.size - pos} bytes left over" }
    // How far the drawings reach past the page's edge, on the side each lies on (as QuranMargins.pictures sorts them),
    // their outlines' points included: the room the page is fitted with.
    val bounds = shapes.map { (_, path) -> android.graphics.RectF().also { @Suppress("DEPRECATION") path.computeBounds(it, true) } }
    var reach = 0f
    for (placed in pages.values) {
        var i = 0
        while (i + 2 < placed.size) {
            val box = bounds[placed[i].toInt()]
            val x = placed[i + 1]
            reach = maxOf(reach, if (x < pageWidth / 2f) -(x + box.left) else x + box.right - pageWidth)
            i += 3
        }
    }
    return QuranMargins(pageWidth, pageHeight, reach, paints, shapes, pages, rightPages)
}

/** The margin file last read, with where it was read from: a book downloaded again is read again. */
@Volatile private var quranMarginsRead: Pair<QuranAssetSource, QuranMargins?>? = null

/** The vector book's margin, where its pack has one; null otherwise (an older pack, or a file that would not read). IO thread. */
internal fun loadQuranMargins(context: Context): QuranMargins? {
    val file = QuranAssets.resolve(context, QuranVectorFiles.Margins) ?: return null
    quranMarginsRead?.let { (source, margins) -> if (source == file) return margins }
    val margins = runCatching { readQuranMargins(file.open(context).use { it.readBytes() }) }
        .onFailure { Log.w(QuranVectorLog, "margins.bin not read", it) }
        .getOrNull()
    quranMarginsRead = file to margins
    return margins
}

/**
 * The book's margin: the one read already at once, then the file's, read off the main thread. Read again when the book's
 * pack arrives or goes ([pagesReady]): a page shown while its pack downloads found no file, and kept no margin until the
 * app started again (17 Dec 2026).
 */
@Composable
internal fun rememberQuranMargins(pagesReady: Boolean): QuranMargins? {
    val context = LocalContext.current
    var margins by remember { mutableStateOf(quranMarginsRead?.second) }
    LaunchedEffect(pagesReady) { margins = withContext(Dispatchers.IO) { loadQuranMargins(context) } }
    return margins
}

/**
 * The page fitted whole, its 100% (owner, 13 Dec 2026: the page "as in the real mushaf", filling the screen with its
 * frame and its margin's marks in view, on every phone and tablet): screen pixels to a pixel of the page
 * ([pageWidth] by [pageHeight]), the page and its margin ([share] of its width, on its outer side) as large as the view
 * ([viewWidth] by [viewHeight], the reader's whole height: the header, the bars and the cards come over the page) holds
 * them, [gap] clear of its edges. [fillWidth]: the page and its margin fill the width, edge to edge as before, and scroll
 * (a phone on its side; the page without its frame, which has no margin).
 */
internal fun quranPageFit(viewWidth: Float, viewHeight: Float, pageWidth: Float, pageHeight: Float, share: Float, fillWidth: Boolean, gap: Float): Float =
    if (fillWidth) viewWidth / (pageWidth * (1f + share))
    else minOf((viewWidth - 2f * gap) / (pageWidth * (1f + share)), (viewHeight - 2f * gap) / pageHeight).coerceAtLeast(0f)

/**
 * How far across a page fitted with its margin ([quranPageFit]) lies from the middle of the two, [pageWidth] being its
 * width on screen: half the margin's room, toward its inner side, the page and its margin being in the middle together.
 * Negative (to the left) for a page with its margin on its right ([QuranMargins.onRight]).
 */
internal fun quranPageSideShift(pageWidth: Float, share: Float, onRight: Boolean): Float =
    (if (onRight) -1f else 1f) * share * pageWidth / 2f

/**
 * The margin's room beside the page ([QuranMargins.share]) where [art] is the vector page with its frame, fitted whole or
 * filling the width of a phone on its side, at a text size under the page without its frame (no rows); 0 elsewhere, the
 * page alone.
 */
internal fun quranPageMarginShare(margins: QuranMargins?, art: QuranPageArt?, textScale: Float): Float =
    if (margins != null && textScale < QuranFramelessScale && art is QuranPageArt.Vector && art.crop == null) {
        margins.share
    } else {
        0f
    }

/**
 * A page's margin pictures while its canvas remembers them: once forgotten they are let go of (read as none from then
 * on) and recycled, and pictures made after that are recycled at once; pictures replaced are recycled too.
 */
internal class QuranMarginHeld : androidx.compose.runtime.RememberObserver {
    var pictures: QuranMarginPictures? by androidx.compose.runtime.mutableStateOf(null)
        private set
    private var gone = false

    fun take(made: QuranMarginPictures) {
        if (gone) {
            made.recycle()
            return
        }
        val old = pictures
        pictures = made
        old?.recycle()
    }

    override fun onRemembered() {}

    override fun onForgotten() {
        gone = true
        val old = pictures
        pictures = null
        old?.recycle()
    }

    override fun onAbandoned() = onForgotten()
}
