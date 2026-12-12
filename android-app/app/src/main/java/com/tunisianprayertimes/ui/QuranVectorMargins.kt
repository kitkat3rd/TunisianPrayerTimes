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
 * drawn beside the page in the whole-page view only ([QuranFontCanvas]); there the page is fitted to leave room for it on
 * both sides ([quranMarginFitWidth]), so that a page keeps its size and place from an odd page to an even one.
 */

/** The vector book's margin, read once ([loadQuranMargins]). */
internal class QuranMargins(
    /** The vector page in its own units (page px, half its raster's pixels): its size, and how far the margin reaches past it. */
    val pageWidth: Float,
    val pageHeight: Float,
    val margin: Float,
    private val paints: Array<Paint>,
    /** Each drawing once: its colour (an index in [paints]) and its outlines from its first point, filled even-odd. */
    private val shapes: Array<Pair<Int, Path>>,
    /** By scan number: (drawing, x, y) for each placement on the page, x and y the drawing's first point. */
    private val pages: Map<Int, FloatArray>,
) {
    /** The room the margin needs on each side of the page, over the page's width. */
    val share: Float get() = margin / pageWidth

    fun has(scan: Int): Boolean = pages.containsKey(scan)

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
    val margin = u16().toFloat()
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
    repeat(varint().toInt()) {
        val scan = u16()
        u8()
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
    return QuranMargins(pageWidth, pageHeight, margin, paints, shapes, pages)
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

/** The book's margin: the one read already at once, then the file's, read off the main thread. */
@Composable
internal fun rememberQuranMargins(): QuranMargins? {
    val context = LocalContext.current
    var margins by remember { mutableStateOf(quranMarginsRead?.second) }
    LaunchedEffect(Unit) { margins = withContext(Dispatchers.IO) { loadQuranMargins(context) } }
    return margins
}

/**
 * The width a page fitted whole is fitted to, of [width]: room left on both sides for the margin ([QuranMargins.share]
 * of the page's width each side). A page the height already holds narrower is not made smaller.
 */
internal fun quranMarginFitWidth(width: Float, share: Float): Float = width / (1f + 2f * share)

/**
 * The margin's room on each side ([QuranMargins.share]) where [art] is the vector page with its frame fitted whole: not
 * filling the width, at a text size under the page without its frame (no rows); 0 elsewhere, the page as before.
 */
internal fun quranPageMarginShare(margins: QuranMargins?, art: QuranPageArt?, fillWidth: Boolean, textScale: Float): Float =
    if (margins != null && !fillWidth && textScale < QuranFramelessScale && art is QuranPageArt.Vector && art.crop == null) {
        margins.share
    } else {
        0f
    }
