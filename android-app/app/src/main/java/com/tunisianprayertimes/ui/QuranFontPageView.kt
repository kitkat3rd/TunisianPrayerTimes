package com.tunisianprayertimes.ui

import android.graphics.Paint
import android.os.SystemClock
import android.util.Log
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.tunisianprayertimes.quran.QuranHighlightRect
import com.tunisianprayertimes.quran.QuranReflowPlaced
import com.tunisianprayertimes.quran.QuranReflowRow
import com.tunisianprayertimes.quran.QuranRowsPage
import com.tunisianprayertimes.quran.QuranRowsSeen
import com.tunisianprayertimes.quran.scanPixel
import com.tunisianprayertimes.quran.vector.VectorRowsPage
import com.tunisianprayertimes.quran.QuranUnitKind
import com.tunisianprayertimes.quran.QuranVerseReference
import com.tunisianprayertimes.quran.covers
import com.tunisianprayertimes.quran.distanceTo
import com.tunisianprayertimes.quran.hasTextNear
import com.tunisianprayertimes.quran.numberAt
import com.tunisianprayertimes.quran.quranReflow
import com.tunisianprayertimes.quran.rowVerses
import com.tunisianprayertimes.quran.rowsIn
import com.tunisianprayertimes.quran.span
import com.tunisianprayertimes.quran.versesUnder
import com.tunisianprayertimes.quran.vector.VectorBookArt
import com.tunisianprayertimes.quran.vector.VectorPainter
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.yield
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

/** What a mushaf page shows: the printed page drawn from the vector book ([VectorPainter]). */
internal sealed interface QuranPageArt {
    /** The page's frame in pixels: the vector page's own frame (its page px), or the part of it its crop keeps. */
    val width: Int
    val height: Int

    /**
     * A page drawn from data, its vectors: drawn once into a bitmap of its size on screen, for page turns and a cover's
     * fade, made off the main thread ([rasterize]); a zoom draws the part in view again ([render]).
     */
    sealed class Drawn : QuranPageArt {
        @Volatile private var raster: Pair<IntSize, ImageBitmap>? = null

        /**
         * The size last asked of [rasterize]. A page's box can change in steps (the day's review hides the header and
         * the bottom bar), each step making its bitmap on its own thread: one made for an earlier size, finishing
         * last, must not replace the bitmap of the size the page has now, which would then draw nothing.
         */
        @Volatile private var wanted: IntSize? = null

        fun rasterAt(size: IntSize): ImageBitmap? = raster?.takeIf { it.first == size }?.second

        /** The bitmap made last, whatever its size: drawn stretched while the one of the page's size is being made. */
        fun anyRaster(): ImageBitmap? = raster?.second

        /** A first bitmap, before any is made: the page from another of its forms ([QuranVectorCrop]), shown meanwhile. */
        fun seed(image: ImageBitmap) = synchronized(this) { if (raster == null) raster = IntSize(image.width, image.height) to image }

        /** Held while a bitmap is made: two views of one page asking for the same size at once draw it once. */
        private val rasterizing = Any()

        fun rasterize(size: IntSize): ImageBitmap {
            rasterAt(size)?.let { return it }
            wanted = size
            synchronized(rasterizing) {
                rasterAt(size)?.let { return it }
                val t0 = SystemClock.elapsedRealtime()
                val bitmap = android.graphics.Bitmap.createBitmap(size.width, size.height, android.graphics.Bitmap.Config.ARGB_8888)
                val canvas = android.graphics.Canvas(bitmap)
                canvas.drawColor(android.graphics.Color.WHITE)
                draw(canvas, Offset.Zero, size.width / width.toFloat())
                val image = quranGpuBitmap(bitmap).asImageBitmap()
                synchronized(this) { if (wanted == size || raster == null) raster = size to image }
                timed("page drawn ${size.width} x ${size.height}", t0)
                return image
            }
        }

        /** The part [region] of the page (pixels of its frame) drawn into a bitmap of [size]: the sharp view of a zoom. */
        fun render(region: Rect, size: IntSize): ImageBitmap {
            val t0 = SystemClock.elapsedRealtime()
            val bitmap = android.graphics.Bitmap.createBitmap(size.width, size.height, android.graphics.Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(bitmap)
            canvas.drawColor(android.graphics.Color.WHITE)
            val k = size.width / region.width
            draw(canvas, Offset(-region.left * k, -region.top * k), k)
            timed("part drawn ${size.width} x ${size.height} at %.2f px a pixel".format(java.util.Locale.ROOT, k), t0)
            return bitmap.asImageBitmap()
        }

        /** Draws the page with its top left at [origin], [scale] screen pixels to a pixel of its frame. Any thread. */
        abstract fun draw(canvas: android.graphics.Canvas, origin: Offset, scale: Float, alpha: Float = 1f)

        /** How long a vector page took ([quranVectorTimed]). */
        protected fun timed(what: String, t0: Long) {
            if (this is Vector && quranVectorTimed()) Log.d(QuranVectorLog, "$name: $what in ${SystemClock.elapsedRealtime() - t0} ms")
        }
    }

    /**
     * The printed page drawn from the vector book ([book], the shared drawings), in its own frame: its page px, half
     * its raster's pixels. Never drawn on the main thread: a page is thousands of curves.
     *
     * [crop]: the page without its frame, header and number, only the part of it that holds its text ([QuranVectorCrop],
     * from 0 to 1 of the page), its frame being that part: drawn to the view's width, the text fills it.
     */
    class Vector private constructor(
        val painter: VectorPainter,
        val book: VectorBookArt,
        val crop: QuranHighlightRect?,
        private val units: Units,
        /** For the timing log: the page's scan path, and the form without the frame. */
        val name: String,
    ) : Drawn() {
        constructor(painter: VectorPainter, book: VectorBookArt, crop: QuranHighlightRect? = null, name: String = "") :
            this(painter, book, crop, Units(), if (crop == null) name else "$name#frameless")

        /** The page's units for large text, shared by its forms with and without its frame. */
        private class Units {
            @Volatile var rows: QuranVectorRowsArt? = null
        }

        private val pageWidth = painter.page.head.w / 2f
        private val pageHeight = painter.page.head.h / 2f
        private val left = (crop?.left ?: 0f) * pageWidth
        private val top = (crop?.top ?: 0f) * pageHeight
        override val width = (((crop?.right ?: 1f) - (crop?.left ?: 0f)) * pageWidth).roundToInt()
        override val height = (((crop?.bottom ?: 1f) - (crop?.top ?: 0f)) * pageHeight).roundToInt()

        /** The page's units for large text, made once for both forms ([QuranVectorRowsArt]). */
        var rows: QuranVectorRowsArt?
            get() = units.rows
            set(value) { units.rows = value }

        /** The same page in another form ([crop]): its drawings and its units shared, its bitmap its own. */
        fun withCrop(crop: QuranHighlightRect?): Vector =
            Vector(painter, book, crop, units, name.removeSuffix("#frameless").let { if (crop == null) it else "$it#frameless" })

        override fun draw(canvas: android.graphics.Canvas, origin: Offset, scale: Float, alpha: Float) {
            val view = android.graphics.Matrix().apply {
                setScale(scale / 2f, scale / 2f)
                postTranslate(origin.x - left * scale, origin.y - top * scale)
            }
            // Only the drawings that reach the canvas's clip, in the raster's pixels: a zoom draws a small part.
            val clip = android.graphics.Rect()
            val visible = if (!canvas.getClipBounds(clip)) null else android.graphics.RectF(clip).also { r ->
                android.graphics.Matrix().also { view.invert(it) }.mapRect(r)
                r.inset(-8f, -8f)
            }
            val a = (alpha.coerceIn(0f, 1f) * 255).roundToInt()
            if (a < 255) canvas.saveLayerAlpha(null, a)
            painter.draw(canvas, view, visible, frame = crop == null)
            if (a < 255) canvas.restore()
        }
    }
}

/**
 * The part of a vector page that holds its text, from 0 to 1 of the page: its lines and headings on every page of the
 * book (measured by vector_mvp3 places: the text's ink from 0.0676 to 0.9315 across, 0.0568 to 0.9457 down), with a
 * little paper round it. The same on every page, so that the text keeps its size from page to page.
 */
internal val QuranVectorCrop = QuranHighlightRect(0.062f, 0.052f, 0.938f, 0.95f)

/**
 * Inside the vector page's frame, from 0 to 1 of the page: within the four rules round the text, which the crop
 * ([QuranVectorCrop]) still takes in. The frame is the same on every page measured (4, 100, 502 and 597, with
 * vector_mvp3 rowdark and coldark): its rules end at 474 across and 594 down and start again at 6135 and 9621, of the
 * page's 6608 x 10214 pixels. The text of those pages lies 19 pixels or more inside them (page 100's last line).
 */
internal val QuranVectorFrameInside = QuranHighlightRect(475f / 6608f, 595f / 10214f, 6135f / 6608f, 9621f / 10214f)

/** The size of the text on the vector page without its frame ([QuranVectorCrop]), the printed page being 1. */
internal val QuranFramelessScale = 1f / (QuranVectorCrop.right - QuranVectorCrop.left)

internal val QuranTextScaleRange = 1f..3f

/** Match the integer percentages on the slider, using the exact crop scale at its fit-width stop. */
internal fun quranSliderTextScale(value: Float): Float {
    val percent = (value.coerceIn(QuranTextScaleRange) * 100).roundToInt()
    return if (percent == (QuranFramelessScale * 100).roundToInt()) QuranFramelessScale else percent / 100f
}

/**
 * One press of «−» or «+» from [value]: the next whole percent ([stride] 1), or, a long hold having sped up, the next
 * multiple of [stride] in that direction, so that 123% goes to 125%, then 130%.
 */
internal fun quranSteppedTextScale(value: Float, larger: Boolean, stride: Int = 1): Float {
    val percent = (value * 100).roundToInt()
    val next = if (larger) (percent / stride + 1) * stride else ((percent + stride - 1) / stride - 1) * stride
    return quranSliderTextScale(next / 100f)
}

/** The reader's place in the original page and, when available, the word at the top of the reflowed view. */
internal class QuranReadingPosition {
    var pageTop = 0f
    var unit = -1

    fun fromPrinted(top: Float) {
        pageTop = top
        unit = -1
    }
}

/**
 * Where the reader was in a page, kept as the tab is left or the app goes to the background (13 Dec 2026,
 * D:\MushafVectorBook\app_vector\quran_open_1213\DESIGN.md, stage 7): the page, the first word of the first row in view
 * in large text, and the top of the view on the page (0 to 1). The page composed again starts there, where it was left,
 * not at its top. In memory, and beside last_page for the next start.
 */
internal object QuranReadingPlace {
    private data class Place(val page: Int, val unit: Int, val top: Float)

    @Volatile private var known: Place? = null

    fun restore(page: Int, position: QuranReadingPosition, prefs: android.content.SharedPreferences) {
        val place = known ?: Place(prefs.getInt("reading_page", 0), prefs.getInt("reading_unit", -1), prefs.getFloat("reading_top", 0f))
            .also { known = it }
        if (place.page != page) return
        position.unit = place.unit
        position.pageTop = place.top
    }

    fun save(page: Int, position: QuranReadingPosition, prefs: android.content.SharedPreferences) {
        val place = Place(page, position.unit, position.pageTop)
        if (place == known) return
        known = place
        prefs.edit().putInt("reading_page", page).putInt("reading_unit", position.unit).putFloat("reading_top", position.pageTop).apply()
    }
}

/**
 * [page]'s reading position, from where the reader left it ([QuranReadingPlace]), kept again when the page goes while in
 * front ([active]) or the app goes to the background with it in front.
 */
@Composable
internal fun rememberQuranReadingPosition(page: Int, active: Boolean): QuranReadingPosition {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences(QuranReaderPreferences, android.content.Context.MODE_PRIVATE) }
    val position = remember(page) { QuranReadingPosition().also { QuranReadingPlace.restore(page, it, prefs) } }
    val front by rememberUpdatedState(active)
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_STOP) {
        if (front) QuranReadingPlace.save(page, position, prefs)
    }
    DisposableEffect(page) { onDispose { if (front) QuranReadingPlace.save(page, position, prefs) } }
    return position
}

/** A page whose words go into rows: its units ([page]) and how one is drawn. */
internal interface QuranRowsArt {
    val page: QuranRowsPage

    /** Draws unit [index] where the page has it, in the page's frame. */
    fun drawUnit(canvas: android.graphics.Canvas, index: Int)
}

/** The vector page's units ([vectorRowsPage]), each from its drawings. */
internal class QuranVectorRowsArt(private val painter: VectorPainter, val rows: VectorRowsPage) : QuranRowsArt {
    override val page: QuranRowsPage get() = rows

    override fun drawUnit(canvas: android.graphics.Canvas, index: Int) = painter.drawUnit(canvas, rows.units[index].draws)
}

/**
 * A page's bitmap kept on the GPU only (Bitmap.Config.HARDWARE): drawn on screen without a copy uploaded at its first
 * frame, and its pixels no longer held in the app's own memory as well. [drawn] is recycled. Where the copy cannot be
 * made, [drawn] itself. A hardware bitmap is drawn on screen only: [quranSoftwareBitmap] gives one to draw elsewhere.
 */
internal fun quranGpuBitmap(drawn: android.graphics.Bitmap): android.graphics.Bitmap =
    drawn.copy(android.graphics.Bitmap.Config.HARDWARE, false)?.also { drawn.recycle() } ?: drawn

/** [image] as a bitmap a software canvas can draw: itself, or a copy of a hardware one ([quranGpuBitmap]). */
internal fun quranSoftwareBitmap(image: android.graphics.Bitmap): android.graphics.Bitmap =
    if (image.config == android.graphics.Bitmap.Config.HARDWARE) image.copy(android.graphics.Bitmap.Config.ARGB_8888, false) else image

/** The log tag of the vector pages' timings. */
internal const val QuranVectorLog = "QuranVector"

/**
 * Whether the vector pages log their timings (reading, drawing), for the spike's numbers
 * (VECTOR_BOOK_APP_PLAN_2026-12-03.md, step 1): only when asked, `adb shell setprop log.tag.QuranVector DEBUG`, so that a
 * build timed as a release is (not debuggable) logs them too.
 */
internal fun quranVectorTimed(): Boolean = Log.isLoggable(QuranVectorLog, Log.DEBUG)

/**
 * The page art drawn into [dstSize] at [dstOffset], as [androidx.compose.ui.graphics.drawscope.DrawScope.drawImage]
 * draws an image there, at [alpha]: from its bitmap. A vector page is never drawn here, on the main thread: its bitmap
 * of another size, stretched, meanwhile.
 */
internal fun DrawScope.drawQuranArt(art: QuranPageArt, dstOffset: IntOffset, dstSize: IntSize, alpha: Float = 1f) {
    val raster = when (art) {
        is QuranPageArt.Drawn -> art.rasterAt(dstSize) ?: art.anyRaster()
    }
    if (raster != null) drawImage(raster, dstOffset = dstOffset, dstSize = dstSize, alpha = alpha)
}

/** Where a page of [art]'s size lands fitted into [box], as [androidx.compose.ui.layout.ContentScale.Fit] puts it. */
internal fun quranFitted(art: QuranPageArt, box: Size): Pair<IntOffset, IntSize> {
    val f = minOf(box.width / art.width, box.height / art.height)
    val drawn = IntSize((art.width * f).roundToInt(), (art.height * f).roundToInt())
    return IntOffset(((box.width.roundToInt() - drawn.width) / 2f).roundToInt(), ((box.height.roundToInt() - drawn.height) / 2f).roundToInt()) to drawn
}

/**
 * The vector pages in front being drawn now, and the page in front until its bitmap is drawn ([rememberQuranFrontHold]).
 * Vector pages are drawn one at a time ([VectorDrawLock]): the pages beside the one in front wait for it, so that it is
 * not drawn third.
 */
private val QuranFrontDraws = MutableStateFlow(0)

/**
 * The pages in rows in front whose first screen (all the rows in view) is not drawn yet: the pages beside them draw
 * their rows after it (see QuranReflowView, [rememberQuranFrontRowsHold]).
 */
private val QuranFrontRows = MutableStateFlow(0)

/**
 * The page in front, read in rows, holds back the rows of the pages beside it from the moment it is laid out, before
 * its file is read or its units made, until its first screen is drawn (13 Dec 2026: the neighbours' units, made first,
 * took the drawing before it). [holds]: the page is in front and read in rows. Returns what its QuranReflowView calls
 * once its first screen is drawn.
 */
@Composable
internal fun rememberQuranFrontRowsHold(page: String, holds: Boolean): () -> Unit {
    var drawn by remember(page) { mutableStateOf(false) }
    val holding = holds && !drawn
    DisposableEffect(holding) {
        if (holding) QuranFrontRows.update { it + 1 }
        onDispose { if (holding) QuranFrontRows.update { it - 1 } }
    }
    return remember(page) { { drawn = true } }
}

/**
 * The page in front holds back the vector pages beside it from the moment it is laid out, before its file is read,
 * until its bitmap is drawn: their files, read sooner, no longer take the drawing before it. [holds]: the page is in
 * front and is drawn from a bitmap (not in rows, not failed). Returns what its QuranFontCanvas calls once its bitmap is
 * drawn (onDrawn).
 */
@Composable
internal fun rememberQuranFrontHold(page: String, frameless: Boolean, holds: Boolean): () -> Unit {
    var drawn by remember(page, frameless) { mutableStateOf(false) }
    val holding = holds && !drawn
    DisposableEffect(holding) {
        if (holding) QuranFrontDraws.update { it + 1 }
        onDispose { if (holding) QuranFrontDraws.update { it - 1 } }
    }
    return remember(page, frameless) { { drawn = true } }
}

/**
 * The page in vectors, fitted into its box: from a bitmap of its size on screen, and once a zoom has settled ([zoomed],
 * [moved] giving where it is now) the part in view drawn again sharp from the curves, kept in [detail] for what is
 * drawn over the page too (the eraser's pieces). [onShown]: the page is on screen, from its
 * bitmap. [front]: the page in front; a vector page beside it is drawn after it. [onDrawn]: its bitmap at its size is
 * made ([rememberQuranFrontHold]). [margins]: the book's outer margin, drawn beside the page with its frame (and over its
 * paper, where a note reaches into it), for the page of scan [scan].
 */
@Composable
internal fun QuranFontCanvas(
    art: QuranPageArt.Drawn,
    label: String,
    zoomed: Boolean,
    moved: () -> Any,
    detail: MutableState<Pair<Rect, ImageBitmap>?>,
    onShown: () -> Unit,
    front: Boolean = true,
    onDrawn: () -> Unit = {},
    margins: QuranMargins? = null,
    scan: Int = 0,
) {
    var box by remember(art) { mutableStateOf(Size.Zero) }
    var rasterReady by remember(art) { mutableIntStateOf(0) }
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val currentOnShown by rememberUpdatedState(onShown)
    val currentOnDrawn by rememberUpdatedState(onDrawn)
    LaunchedEffect(art, box, front) {
        if (box.width <= 0f) return@LaunchedEffect
        val (_, drawn) = quranFitted(art, box)
        if (art.rasterAt(drawn) == null) {
            // A box changing frame by frame (the dock sliding away as the day's review starts) shows the last bitmap
            // stretched meanwhile: only the size it settles on is drawn again, not one bitmap a frame.
            if (art.anyRaster() != null) {
                currentOnShown()
                delay(QuranRasterSettleMs)
            }
            val first = front && art is QuranPageArt.Vector
            if (art is QuranPageArt.Vector && !front) {
                // The page in front, laid out in the same frame, says it is drawing first.
                yield()
                QuranFrontDraws.first { it == 0 }
            }
            if (first) QuranFrontDraws.update { it + 1 }
            val t0 = SystemClock.elapsedRealtime()
            try {
                withContext(Dispatchers.Default) { art.rasterize(drawn) }
            } finally {
                if (first) QuranFrontDraws.update { it - 1 }
            }
            QuranOpenTrace.count("page bitmaps")
            QuranOpenTrace.mark("page bitmap ${(art as? QuranPageArt.Vector)?.name ?: label} ${drawn.width} x ${drawn.height}, front $front, in ${SystemClock.elapsedRealtime() - t0} ms")
            rasterReady++
        }
        if (front) QuranOpenTrace.shown(if ((art as? QuranPageArt.Vector)?.crop != null) "frameless" else "printed", (art as? QuranPageArt.Vector)?.name ?: label)
        currentOnShown()
        currentOnDrawn()
    }
    // The book's margin beside the page as pictures of its size, made off the main thread once the page's bitmap is
    // (paths drawn on screen were drawn again on the GPU every frame of a turn); until then, and at another size, the
    // paths as before.
    val marginHeld = remember(art, margins, scan) { QuranMarginHeld() }
    LaunchedEffect(art, box, margins, scan, rasterReady) {
        if (margins == null || art !is QuranPageArt.Vector || art.crop != null || box.width <= 0f) return@LaunchedEffect
        val (_, drawn) = quranFitted(art, box)
        if (art.rasterAt(drawn) == null) return@LaunchedEffect
        val f = drawn.width / art.width.toFloat()
        if (marginHeld.pictures?.let { it.scale == f && it.scan == scan } == true) return@LaunchedEffect
        delay(QuranRasterSettleMs)
        withContext(Dispatchers.Default) { runCatching { margins.pictures(scan, f) }.getOrNull() }?.let(marginHeld::take)
    }
    LaunchedEffect(art, zoomed) {
        if (!zoomed) { detail.value = null; return@LaunchedEffect }
        // Each step of the zoom, a pan or a lift moves the page: drawn again once it has rested a moment.
        snapshotFlow(moved).collectLatest {
            delay(160)
            val c = coordinates?.takeIf { it.isAttached } ?: return@collectLatest
            val (at, drawn) = quranFitted(art, box)
            val f = drawn.width / art.width.toFloat()
            val window = c.boundsInWindow()
            if (window.width < 2f || window.height < 2f) return@collectLatest
            val a = c.windowToLocal(window.topLeft)
            val b = c.windowToLocal(window.bottomRight)
            val region = Rect(
                ((minOf(a.x, b.x) - at.x) / f).coerceIn(0f, art.width.toFloat()), ((minOf(a.y, b.y) - at.y) / f).coerceIn(0f, art.height.toFloat()),
                ((maxOf(a.x, b.x) - at.x) / f).coerceIn(0f, art.width.toFloat()), ((maxOf(a.y, b.y) - at.y) / f).coerceIn(0f, art.height.toFloat()),
            )
            if (region.width < 1f || region.height < 1f) return@collectLatest
            // As many pixels as the region takes on screen: the window's pixels over the part of the view it fills.
            val screenK = window.width / (maxOf(a.x, b.x) - minOf(a.x, b.x)) * f
            val size = IntSize((region.width * screenK).roundToInt().coerceAtLeast(1), (region.height * screenK).roundToInt().coerceAtLeast(1))
            detail.value = region to withContext(Dispatchers.Default) { art.render(region, size) }
        }
    }
    Canvas(
        Modifier.fillMaxSize().semantics { contentDescription = label }
            .onSizeChanged { box = Size(it.width.toFloat(), it.height.toFloat()) }
            .onGloballyPositioned { coordinates = it },
    ) {
        rasterReady
        val (at, drawn) = quranFitted(art, size)
        // Until the page's bitmap is made (off the main thread, a few frames), the one made for its last size,
        // stretched, and only before the first one nothing: its curves drawn here would be recorded one by one on the
        // main thread, several frames' time, for the page the pager readies beside each turn.
        (art.rasterAt(drawn) ?: art.anyRaster())?.let { drawImage(it, dstOffset = at, dstSize = drawn) }
        val sharp = detail.value
        if (zoomed && sharp != null) {
            val f = drawn.width / art.width.toFloat()
            val (r, image) = sharp
            drawImage(
                image,
                dstOffset = IntOffset((at.x + r.left * f).roundToInt(), (at.y + r.top * f).roundToInt()),
                dstSize = IntSize((r.width * f).roundToInt().coerceAtLeast(1), (r.height * f).roundToInt().coerceAtLeast(1)),
            )
        }
        // The margin once the page itself shows: from its outlines, a few drawings a page, at any zoom.
        if (margins != null && art is QuranPageArt.Vector && art.crop == null && art.anyRaster() != null) {
            val f = drawn.width / art.width.toFloat()
            val pictures = marginHeld.pictures?.takeIf { it.scale == f && it.scan == scan }
            if (pictures != null) {
                drawIntoCanvas { c ->
                    for (p in pictures.sides) c.nativeCanvas.drawBitmap(p.image, (at.x + p.left).toFloat(), (at.y + p.top).toFloat(), null)
                }
            } else {
                drawIntoCanvas { margins.draw(it.nativeCanvas, scan, at.x.toFloat(), at.y.toFloat(), f) }
            }
        }
    }
}

/**
 * How much larger than the page fitted to the screen's width the rewrapped words are drawn: as much as the phone's own
 * text is enlarged past its stable size (font size times display size), within reason.
 */
@Composable
internal fun quranReflowMagnification(): Float =
    (LocalDensity.current.fontScale * LocalConfiguration.current.densityDpi / android.util.DisplayMetrics.DENSITY_DEVICE_STABLE)
        .coerceIn(1.4f, 3f)

/**
 * The size the Qur'an's text is read at: the reader's own choice in the tab ([chosen]), else the phone's: the printed
 * page, or with the phone's text large ([largeText]) its words rewrapped as much larger as the phone's text is. Above 1
 * the words are rewrapped into rows ([QuranReflowView]).
 */
@Composable
internal fun quranTextScale(chosen: Float?): Float {
    // The phone's size is read whether a size is chosen or not: composables called on one branch only change the
    // reader's composition when a size is chosen (the phone recomposed the reader into a crash).
    val large = largeText()
    val phone = quranReflowMagnification()
    return chosen ?: if (large) phone else 1f
}

/**
 * The page rewrapped for large text ([quranReflow]): its rows in a column that scrolls, the same verse colours as the
 * page (selected, recited, found, a hifz point, the surah whose card is open), a tap on a word giving its verse, on a
 * heading its surah and on the side margins paper. The rows holding [keepVisible] are kept in view, clear of the
 * header and of what covers the foot, as long as they are asked for and as that cover comes or grows; those holding
 * [bringIntoView] are scrolled to the top of the view once each time they change, when one of them is out of it. Each
 * row is drawn once into its own layer, which scrolling only moves. [magnification]: how much larger than the page
 * fitted to the width the words are drawn ([quranTextScale]); the word at the top of the view stays there as it changes.
 *
 * «مراجعة» as on the printed page: the words of covered verses under an opaque colour, their numbers in view, and with
 * [erasing] the finger erasing the cover a finger wide, row by row (see quranEraserTouch).
 */
@Composable
internal fun QuranReflowView(
    art: QuranRowsArt,
    label: String,
    active: Boolean,
    /** The pager rests on this page. Neither this nor [active], the page is off the screen: its rows go back to the top. */
    settled: Boolean = active,
    magnification: Float,
    revealCard: QuranRevealCard? = null,
    highlightRects: List<QuranHighlightRect>,
    foundRects: List<QuranHighlightRect>,
    hifzRects: List<QuranHighlightRect>,
    selectedRects: List<QuranHighlightRect>,
    keepVisible: List<QuranHighlightRect> = emptyList(),
    bringIntoView: List<QuranHighlightRect>,
    /** Changes when the same [bringIntoView] is asked for again (a surah opened again from the index). */
    bringKey: Int = 0,
    topInsetPx: () -> Int,
    bottomInsetPx: () -> Int,
    /** «مراجعة»: the verses covered; a tap on a verse's number opens it. */
    hiddenRects: List<QuranHighlightRect> = emptyList(),
    /** The day's review: the verse asked, among [hiddenRects], covered in the points' colour with a fine outline. */
    askedRects: List<QuranHighlightRect> = emptyList(),
    erasing: Boolean = false,
    /** «مراجعة»: the verses whose words a stroke of the eraser went over. */
    onErased: (Set<QuranVerseReference>) -> Unit = {},
    mushafReview: QuranMushafReviewControls = QuranMushafReviewControls(),
    /** «مراجعة»: a fast swipe over the cover, for the pages to follow. */
    onSwipePages: (moves: ReceiveChannel<Float>, release: Deferred<Float>) -> Unit = { _, _ -> },
    /** The rows in view count toward [onRead]: the page is in front of the reader, nothing over it. */
    counting: Boolean = false,
    /** Verses read, each once a visit: every row holding their words in view for [QuranPageSeenMs] in all. */
    onRead: (Set<QuranVerseReference>) -> Unit = {},
    onTap: (QuranVerseReference?) -> Unit,
    onHeading: (Int) -> Unit,
    /** The surahs whose heading on this page opens their card, with their names: TalkBack reaches them as actions. */
    headingNames: Map<Int, String> = emptyMap(),
    onTafsirPage: (() -> Unit)? = null,
    readingPosition: QuranReadingPosition? = null,
    /** In front, all the rows in view are drawn ([rememberQuranFrontRowsHold]). */
    onFirstScreen: () -> Unit = {},
) {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    // The rows' kept pictures go when the phone asks for memory.
    val appContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
    LaunchedEffect(appContext) { QuranKeptRows.watch(appContext) }
    // The rows' touch outlives recompositions: it must see what is covered now, and call the newest callbacks.
    val currentErasing by rememberUpdatedState(erasing)
    val currentOnErased by rememberUpdatedState(onErased)
    val currentMushafReview by rememberUpdatedState(mushafReview)
    val currentOnSwipePages by rememberUpdatedState(onSwipePages)
    val currentOnRead by rememberUpdatedState(onRead)
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnHeading by rememberUpdatedState(onHeading)
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.White).semantics {
        contentDescription = label
        // A double tap lands where TalkBack puts it, not on a heading: each one is an action of the page, as printed.
        customActions = headingNames.map { (surah, name) ->
            CustomAccessibilityAction("الاستماع إلى سورة $name أو تكرارها") { currentOnHeading(surah); true }
        } + listOfNotNull(tafsirPageAction(onTafsirPage))
    }) {
        val widthPx = constraints.maxWidth.toFloat()
        val margin = with(density) { 14.dp.toPx() }
        val rowPad = with(density) { 5.dp.toPx() }
        val page = art.page
        // Screen pixels to a pixel of the page's frame: the page fitted to the width, enlarged.
        val k = widthPx / page.width * magnification
        val reflow = remember(art, widthPx, magnification) { quranReflow(page, (widthPx - 2 * margin) / k) }
        /** How far from a unit's ink, in the page's frame, a touch on a row still reaches it. */
        val rowReach = QuranRowReach * page.scanPixel
        // The verses the page's rectangles cover, read off the words they hold; a unit is coloured by its own verse:
        // a rosette and a sajda sign with the verse they end, a hizb ring never (it starts an eighth, not a verse).
        fun versesIn(rects: List<QuranHighlightRect>): Set<QuranVerseReference> = if (rects.isEmpty()) emptySet()
            else page.units.filter { u ->
                u.kind == QuranUnitKind.Word && run {
                    val x = (u.left + u.right) / 2f / page.width
                    val y = (u.top + u.bottom) / 2f / page.height
                    rects.any { x in it.left..it.right && y in it.top..it.bottom }
                }
            }.map { QuranVerseReference(it.surah, it.ayah) }.toSet()
        val selectedVerses = remember(page, selectedRects) { versesIn(selectedRects) }
        val recitedVerses = remember(page, highlightRects) { versesIn(highlightRects) }
        val foundVerses = remember(page, foundRects) { versesIn(foundRects) }
        val hifzVerses = remember(page, hifzRects) { versesIn(hifzRects) }
        val hiddenVerses = remember(page, hiddenRects) { versesIn(hiddenRects) }
        val askedVerses = remember(page, askedRects) { versesIn(askedRects) }
        val covers = remember(reflow, hiddenVerses, askedVerses) { reflow.rows.map { it.covers(page, hiddenVerses, askedVerses) } }
        val mask = if (!erasing && mushafReview.covered.isNotEmpty()) QuranMushafReadingMask else QuranReviewMask
        val currentCovers by rememberUpdatedState(covers)
        // The heading whose surah's card is open, coloured as a verse selected is.
        val selectedHeadings = remember(page, selectedRects) {
            if (selectedRects.isEmpty()) emptySet() else page.units.indices.filter { i ->
                val u = page.units[i]
                u.kind == QuranUnitKind.Heading && run {
                    val x = (u.left + u.right) / 2f / page.width
                    val y = (u.top + u.bottom) / 2f / page.height
                    selectedRects.any { x in it.left..it.right && y in it.top..it.bottom }
                }
            }.toSet()
        }
        val keptRows = remember(reflow, keepVisible) { reflow.rowsIn(page, keepVisible) }
        val broughtRows = remember(reflow, bringIntoView) { reflow.rowsIn(page, bringIntoView) }
        fun inside(i: Int, verses: Set<QuranVerseReference>): Boolean {
            val u = page.units[i]
            return (u.kind == QuranUnitKind.Word || u.kind == QuranUnitKind.Rosette || u.kind == QuranUnitKind.Sajda) &&
                QuranVerseReference(u.surah, u.ayah) in verses
        }
        fun covered(i: Int) = page.units[i].kind == QuranUnitKind.Word && inside(i, hiddenVerses)
        val topUnit = remember {
            intArrayOf(readingPosition?.let { position ->
                if (position.unit >= 0) position.unit
                else page.units.indexOfFirst { it.drawn && it.bottom > position.pageTop * page.height }
            } ?: -1)
        }
        fun rowForUnit(unit: Int) = reflow.rows.indexOfFirst { row -> row.placed.any { it.unit == unit } }
        val list = remember { LazyListState(rowForUnit(topUnit[0]).coerceAtLeast(0)) }
        // The rows whose pictures are made: once all those in view are, the page in front has its first screen, and the
        // pages beside it draw theirs (QuranFrontRows).
        val pictured = remember(art) { java.util.concurrent.ConcurrentHashMap.newKeySet<Int>() }
        var firstScreen by remember(art) { mutableStateOf(false) }
        // Read by the rows' drawing, which outlives a swipe: a page beside, waiting, that comes in front draws at once.
        val activeNow by rememberUpdatedState(active)
        val currentOnFirstScreen by rememberUpdatedState(onFirstScreen)
        // Come in front with its rows already drawn (beside the page before): its first screen is whole at once.
        LaunchedEffect(active) {
            if (!active || firstScreen) return@LaunchedEffect
            val laidOut = withTimeoutOrNull(1_000L) { snapshotFlow { list.layoutInfo.visibleItemsInfo }.first { it.isNotEmpty() } }
            if (laidOut == null || laidOut.all { it.index in pictured }) {
                firstScreen = true
                currentOnFirstScreen()
                QuranOpenTrace.shown("rows", label)
            }
        }
        fun mushafPosition() = QuranMushafPosition(
            rowUnit = reflow.rows.getOrNull(list.firstVisibleItemIndex)?.placed?.firstOrNull()?.unit ?: -1,
            rowOffset = list.firstVisibleItemScrollOffset,
        )
        LaunchedEffect(active, settled, mushafReview.restore, reflow) {
            val restore = mushafReview.restore ?: return@LaunchedEffect
            if (!active || !settled) return@LaunchedEffect
            withFrameMillis { }
            list.scrollToItem(rowForUnit(restore.rowUnit).coerceAtLeast(0), restore.rowOffset)
            currentMushafReview.onRestore()
        }
        /**
         * The rows wholly in view, clear of the header and of what covers the foot (the column's padding); a row taller
         * than that room while its box fills it (the phone on its side at the largest sizes), at the page's ends too.
         */
        fun rowsInView(): List<Int> {
            val info = list.layoutInfo
            val end = info.viewportSize.height - info.beforeContentPadding - info.afterContentPadding
            return info.visibleItemsInfo.filter {
                (it.offset + rowPad >= 0 && it.offset + it.size - rowPad <= end) || (it.offset <= 0 && it.offset + it.size >= end)
            }.map { it.index }
        }
        // The room left between the header and what covers the foot (a card, the player, the dock), read here so that
        // a verse kept in view is looked at again as it changes.
        val topRoom = topInsetPx()
        val footRoom = bottomInsetPx()
        LaunchedEffect(revealCard, revealCard?.room, reflow, topRoom, footRoom) {
            val card = revealCard ?: return@LaunchedEffect
            val room = card.room ?: return@LaunchedEffect
            // Include the rosette even if it wraps onto a separate row. Work out the full
            // extent from one laid-out row, including words beyond the current viewport.
            val info = snapshotFlow { list.layoutInfo }.first { it.visibleItemsInfo.isNotEmpty() }
            val anchor = info.visibleItemsInfo.first()
            val edges = IntArray(reflow.rows.size + 1)
            var start = -1
            var end = -1
            reflow.rows.forEachIndexed { index, row ->
                edges[index + 1] = edges[index] + ((row.bottom - row.top) * k + 2 * rowPad).roundToInt()
                if (row.placed.any { p ->
                    val u = page.units[p.unit]
                    u.surah == card.verse.surah && u.ayah == card.verse.ayah && u.kind != QuranUnitKind.HizbRing
                }) {
                    if (start < 0) start = index
                    end = index + 1
                }
            }
            if (start < 0 || anchor.index >= reflow.rows.size) {
                card.place(room, room.head.toFloat(), room.head.toFloat(), 0f)
                return@LaunchedEffect
            }
            val origin = anchor.offset - info.viewportStartOffset - edges[anchor.index]
            val numbers = info.visibleItemsInfo.flatMap { item ->
                val row = reflow.rows[item.index]
                val y = item.offset - info.viewportStartOffset + rowPad
                row.placed.mapNotNull { p ->
                    val u = page.units[p.unit]
                    if (u.kind != QuranUnitKind.Rosette) null else {
                        val top = y + (u.top + p.dy - row.top) * k
                        top.toInt()..(top + (u.bottom - u.top) * p.scale * k).roundToInt()
                    }
                }
            }
            val by = card.place(room, origin + edges[start] + rowPad, origin + edges[end] - rowPad,
                (edges[end] - edges[start]).toFloat() / (end - start), numbers)
            if (abs(by) >= 1f) list.animateScrollBy(-by, androidx.compose.animation.core.tween(QuranCardMillis))
        }
        LaunchedEffect(active, keptRows, topRoom, footRoom) {
            if (!active || keptRows.isEmpty()) return@LaunchedEffect
            // Judged on the layout that has the new room, a frame later.
            withFrameMillis { }
            val shown = rowsInView()
            if (keptRows.any { it !in shown }) list.animateScrollToItem(keptRows.first())
        }
        // Brought into view once each time it changes (the verse recited while followed, a surah's heading just opened),
        // then the reader's own scrolling stands; a verse kept in view comes first. [bringKey]: the same asked again.
        LaunchedEffect(active, broughtRows, bringKey) {
            if (!active || revealCard != null || broughtRows.isEmpty() || keptRows.isNotEmpty()) return@LaunchedEffect
            withFrameMillis { }
            val shown = rowsInView()
            if (broughtRows.any { it !in shown }) list.animateScrollToItem(broughtRows.first())
        }
        // The verse found: brought into view once a visit, as on the page filling the width, and not again when the
        // recitation followed meanwhile pauses; by its verses, so that another size is not another find.
        val foundRows = remember(reflow, foundRects) { reflow.rowsIn(page, foundRects) }
        val foundShown = remember { arrayOfNulls<Any>(1) }
        LaunchedEffect(active, foundVerses) {
            if (!active || revealCard != null || foundVerses.isEmpty() || foundShown[0] == foundVerses || keptRows.isNotEmpty() || broughtRows.isNotEmpty()) {
                return@LaunchedEffect
            }
            withFrameMillis { }
            foundShown[0] = foundVerses
            val shown = rowsInView()
            if (foundRows.any { it !in shown }) list.animateScrollToItem(foundRows.first())
        }
        // Off the screen, the page goes back to its top for its next visit, as the printed page goes back to rest.
        LaunchedEffect(active, settled) {
            if (!active && !settled) {
                foundShown[0] = null
                list.scrollToItem(0)
            }
        }
        // The words at the top of the view stay there when the rows are made again (another size, another width): the
        // first unit of the first row in view, looked for in the new rows. Unless a verse is kept in view, which decides.
        val rowsShown = remember { arrayOfNulls<Any>(1) }
        LaunchedEffect(reflow, active) {
            val before = rowsShown[0]
            rowsShown[0] = reflow
            val unit = topUnit[0]
            if (before != null && before !== reflow && unit >= 0 && keptRows.isEmpty()) {
                val row = rowForUnit(unit)
                if (row >= 0) list.scrollToItem(row)
            }
            // Then the anchor follows the reader's scrolling: kept while the top row still holds it, so that each step
            // of the size starts from the same word, not from its row's first one.
            snapshotFlow { list.firstVisibleItemIndex }.collect { index ->
                val row = reflow.rows.getOrNull(index) ?: return@collect
                if (row.placed.none { it.unit == topUnit[0] }) {
                    topUnit[0] = row.placed.firstOrNull()?.unit ?: -1
                }
                val position = readingPosition?.takeIf { active } ?: return@collect
                val word = page.units.getOrNull(topUnit[0]) ?: return@collect
                position.unit = topUnit[0]
                position.pageTop = word.top.toFloat() / page.height
            }
        }
        // Read in rows: a verse counts once the rows holding its words have been in view a while (QuranRowsSeen), from
        // the time the page comes in front of the reader again, a sheet closed, as the printed page counts from then.
        val rowVerses = remember(reflow, hiddenVerses) { reflow.rowVerses(page, hiddenVerses) }
        val currentRowVerses by rememberUpdatedState(rowVerses)
        val seen = remember(reflow, active, counting) { QuranRowsSeen(reflow.rows.size, QuranPageSeenMs) }
        LaunchedEffect(seen, counting) {
            if (!counting) return@LaunchedEffect
            while (true) {
                // The rows in view now are counted the time of a look, no more than has gone by.
                delay(QuranRowsLookMs)
                seen.shown(rowsInView(), QuranRowsLookMs)
                seen.read(currentRowVerses).takeIf { it.isNotEmpty() }?.let { currentOnRead(it) }
            }
        }
        // «مراجعة»: what the finger erased, and the piece under it while it rests there, which waits for it to leave.
        // Read only while drawing: erasing redraws the rows without recomposing anything.
        val erased = remember(reflow) { mutableStateListOf<QuranRowErased>() }
        var erasingUnder by remember(reflow) { mutableStateOf<QuranRowErased?>(null) }
        val eraseClock = remember { mutableLongStateOf(0L) }
        // A stroke under way on one row holds every other finger off every row until it lifts, as on the printed
        // page, where each finger reaches the one eraser.
        val stroking = remember(reflow) { booleanArrayOf(false) }
        val reach = with(density) { QuranEraserWidth.toPx() } / 2f / k
        /** The row under [point], on the view of row [from], and how far across it (scan pixels); null off the rows. */
        fun rowAt(from: Int, point: Offset): Pair<Int, Float>? {
            val items = list.layoutInfo.visibleItemsInfo
            val y = (items.firstOrNull { it.index == from } ?: return null).offset + point.y
            val item = items.firstOrNull { y >= it.offset && y < it.offset + it.size } ?: return null
            return item.index to (point.x - margin) / k
        }
        /** «مراجعة»: the piece of [row] at [x] a finger wide; null off its text. */
        fun erasedAt(row: Int, x: Float, at: Long): QuranRowErased? =
            if (reflow.rows[row].hasTextNear(page, x, rowReach)) QuranRowErased(row, x - reach, x + reach, at) else null
        fun report(piece: QuranRowErased) {
            reflow.rows[piece.row].versesUnder(page, piece.left, piece.right).takeIf { it.isNotEmpty() }?.let { currentOnErased(it) }
        }
        /**
         * «مراجعة»: adds [piece], cut out of the older pieces it overlaps, so that each point fades on its own clock. The
         * pieces of one moment ([QuranEraseJoinMs]) make one: a stroke leaves a few pieces, not one a move.
         */
        fun addErased(piece: QuranRowErased) {
            report(piece)
            val moment = piece.at / QuranEraseJoinMs
            val joined = erased.filter { it.row == piece.row && it.left <= piece.right && piece.left <= it.right && it.at / QuranEraseJoinMs == moment }
            erased.removeAll(joined)
            val whole = if (joined.isEmpty()) piece else QuranRowErased(
                piece.row, minOf(piece.left, joined.minOf { it.left }), maxOf(piece.right, joined.maxOf { it.right }),
                maxOf(piece.at, joined.maxOf { it.at }),
            )
            val under = erased.filter { it.row == whole.row && it.left < whole.right && whole.left < it.right }
            if (under.isNotEmpty()) {
                erased.removeAll(under)
                under.forEach { old ->
                    if (old.left < whole.left) erased += QuranRowErased(old.row, old.left, whole.left, old.at)
                    if (old.right > whole.right) erased += QuranRowErased(old.row, whole.right, old.right, old.at)
                }
            }
            erased += whole
        }
        /** «مراجعة»: erases every row the finger crossed from [from] to [to], on the view of row [origin]. */
        fun eraseAlong(origin: Int, from: Offset, to: Offset) {
            if (to == from) return
            val now = SystemClock.uptimeMillis()
            val step = with(density) { QuranEraserWidth.toPx() } / 4f
            val steps = ((to - from).getDistance() / step).toInt().coerceAtLeast(1)
            // Each row crossed becomes one piece, as wide as the way across it.
            (0 until steps).mapNotNull { s -> rowAt(origin, from + (to - from) * (s / steps.toFloat()))?.let { (row, x) -> erasedAt(row, x, now) } }
                .groupBy { it.row }
                .forEach { (row, pieces) -> addErased(QuranRowErased(row, pieces.minOf { it.left }, pieces.maxOf { it.right }, now)) }
            erasingUnder = rowAt(origin, to)?.let { (row, x) -> erasedAt(row, x, now) }
        }
        fun releaseEraser() {
            erasingUnder?.let { addErased(QuranRowErased(it.row, it.left, it.right, SystemClock.uptimeMillis())) }
            erasingUnder = null
        }
        // «مراجعة»: erased pieces fade back, each on its own clock, in real time. Until the first starts to fade nothing
        // changes, and the rows are not drawn again for the clock.
        LaunchedEffect(erased) {
            snapshotFlow { erased.isNotEmpty() }.collect {
                while (erased.isNotEmpty()) {
                    val wait = erased.minOf { it.at } + QuranErasedMs - SystemClock.uptimeMillis()
                    if (wait > 0) {
                        delay(wait)
                        continue
                    }
                    withFrameMillis { }
                    val now = SystemClock.uptimeMillis()
                    eraseClock.longValue = now
                    erased.removeAll { now - it.at >= QuranErasedMs + QuranEraseFadeMs }
                }
            }
        }
        LaunchedEffect(erasing, mushafReview.reviewing) {
            erased.clear()
            erasingUnder = null
        }
        LazyColumn(
            Modifier.fillMaxSize().semantics {
                if (active) customActions = mushafReview.accessibilityActions(::mushafPosition) { currentOnTap(it) }
            },
            state = list,
            contentPadding = with(density) { PaddingValues(top = topInsetPx().toDp(), bottom = bottomInsetPx().toDp()) },
        ) {
            itemsIndexed(reflow.rows) { index, row ->
                val heightPx = (row.bottom - row.top) * k + 2 * rowPad
                // The row's words drawn once, off the main thread, as the printed page is drawn: into a picture of the
                // row's own pixels, those in view, and those under a cover (for the pieces the finger erases). The
                // row then draws pictures and needs no layer of its own: each row's layer held its whole width, and
                // each coloured word drawn in it took layers of its own on the GPU (on the Pixel 6 at the phone's
                // large text, 158 MB of the GPU's memory for the three pages the pager holds). Until they are made,
                // the row shows its tints and covers only: drawing the words here, on the main thread, waited for the
                // drawing lock while a page was drawn behind (frames of 70 to 150 ms as the pages turned).
                val coveredHere = remember(row, hiddenVerses) { row.placed.mapNotNullTo(HashSet()) { p -> p.unit.takeIf { covered(it) } } }
                // Held so that they go once the row is forgotten (or others replace them), not when the collector next
                // runs: the GPU memory of the pages turned past comes back at once. A draw after that finds none.
                // Kept from before (the tab left and come back to, a page turned past and back), else made now.
                val pictures = remember(art, row, k, widthPx, heightPx, coveredHere) {
                    val key = QuranRowKey(art, index, k, widthPx.roundToInt(), ceil(heightPx).toInt(), coveredHere)
                    QuranRowPictures(key, QuranKeptRows.take(key))
                }
                LaunchedEffect(pictures) {
                    if (pictures.words == null) {
                        // A page beside the one in front draws its rows once the front page's first screen is drawn:
                        // the words in view no longer wait behind a neighbour's on the drawing lock (13 Dec 2026).
                        if (!activeNow) {
                            yield()
                            combine(QuranFrontRows, snapshotFlow { activeNow }) { holding, front -> front || holding == 0 }.first { it }
                        }
                        val made = withContext(Dispatchers.Default) {
                            quranRowWords(art, row, coveredHere, k, margin, rowPad, widthPx.roundToInt(), ceil(heightPx).toInt())
                        }
                        pictures.take(made)
                        QuranOpenTrace.count("row pictures")
                    } else {
                        QuranOpenTrace.count("row pictures kept")
                    }
                    pictured += index
                    if (activeNow && !firstScreen) {
                        val inView = list.layoutInfo.visibleItemsInfo
                        if (inView.isEmpty() || inView.all { it.index in pictured }) {
                            firstScreen = true
                            currentOnFirstScreen()
                            QuranOpenTrace.shown("rows", label)
                        }
                    }
                }
                Canvas(
                    Modifier.fillMaxWidth().height(with(density) { heightPx.toDp() })
                        // Cut to the row: the covers reach past it (see below).
                        .clipToBounds()
                        .pointerInput(row) {
                            detectTapGestures { at ->
                                if (stroking[0]) return@detectTapGestures
                                // The side margins are paper at any size, as the printed page's margin is: a tap
                                // there brings the tools back or closes a card, and never opens the nearest verse.
                                if (at.x < margin || at.x > size.width - margin) {
                                    currentOnTap(null)
                                    return@detectTapGestures
                                }
                                val x = (at.x - margin) / k
                                val hit = row.placed.minByOrNull { it.distanceTo(page, x) }?.takeIf { it.distanceTo(page, x) < rowReach }
                                val u = hit?.let { page.units[it.unit] }
                                val numbered = row.numberAt(page, x, QuranNumberTouchSlop * page.width)
                                val covered = numbered ?: u?.let { QuranVerseReference(it.surah, it.ayah) }
                                if (covered != null && covered in currentMushafReview.covered) {
                                    currentOnTap(covered)
                                    return@detectTapGestures
                                }
                                if (currentErasing) {
                                    // «مراجعة»: a tap on a verse's number opens that verse; on the text it erases
                                    // there, and only there; off the text it is a tap on paper.
                                    val piece = if (numbered == null) erasedAt(index, x, SystemClock.uptimeMillis()) else null
                                    if (piece != null) addErased(piece) else currentOnTap(numbered)
                                    return@detectTapGestures
                                }
                                when (u?.kind) {
                                    null, QuranUnitKind.Basmala -> currentOnTap(null)
                                    QuranUnitKind.Heading -> currentOnHeading(u.surah)
                                    else -> currentOnTap(QuranVerseReference(u.surah, u.ayah))
                                }
                            }
                        }
                        // Innermost: the eraser's touch (see quranEraserTouch).
                        .pointerInput(row) {
                            quranEraserTouch(object : QuranEraserTarget {
                                // Not for a finger that comes down while another row's stroke goes on.
                                override val erasing get() = (currentErasing || currentMushafReview.covered.isNotEmpty()) && !stroking[0]
                                // The column catches a touch that stops its fling: it comes down consumed.
                                override val stopped get() = false
                                override fun onCover(point: Offset) =
                                    ((point.x - margin) / k).let { x -> currentCovers[index].any { x in it.left..it.right } }
                                override fun onNumber(point: Offset) = row.numberAt(page, (point.x - margin) / k, QuranNumberTouchSlop * page.width)
                                    ?.let { currentErasing || it in currentMushafReview.covered } == true
                                // A drag up or down before the hold scrolls the rows.
                                override fun leavesDrag(way: Offset) = abs(way.y) > abs(way.x)
                                override fun start(point: Offset): Boolean {
                                    if (stroking[0]) return false
                                    val piece = erasedAt(index, (point.x - margin) / k, 0L) ?: return false
                                    stroking[0] = true
                                    erasingUnder = piece
                                    report(piece)
                                    return true
                                }
                                override fun along(from: Offset, to: Offset) = eraseAlong(index, from, to)
                                override fun release() {
                                    releaseEraser()
                                    stroking[0] = false
                                }
                                override fun swipePages(moves: ReceiveChannel<Float>, release: Deferred<Float>) =
                                    currentOnSwipePages(moves, release)
                            }, haptics)
                        },
                ) {
                    val rowCovers = covers[index]
                    // Only a row with covers reads the eraser's pieces, and only one with pieces the clock: the others
                    // never draw again for a stroke.
                    val pieces = if (rowCovers.isEmpty()) emptyList() else erased.filter { it.row == index }
                    val under = if (rowCovers.isEmpty()) null else erasingUnder?.takeIf { it.row == index }
                    val now = if (pieces.isEmpty()) 0L else eraseClock.longValue
                    val outline = 1.dp.toPx() / k
                    val corner = 3.dp.toPx() / k
                    // A verse's colour reaches a little past its words' ink, rounded (8 and 6 of a scan's pixels).
                    val tintPad = 8f * page.scanPixel
                    val tintCorner = 6f * page.scanPixel
                    drawIntoCanvas { c ->
                        val canvas = c.nativeCanvas
                        canvas.save()
                        canvas.translate(margin, rowPad - row.top * k)
                        canvas.scale(k, k)
                        // read here, as the row is drawn: once the row is forgotten its pictures read as none
                        val made = pictures.words
                        /** [image], a picture of the row in its own pixels ([quranRowWords]), drawn here in the page's units. */
                        fun picture(image: android.graphics.Bitmap) {
                            canvas.save()
                            canvas.scale(1f / k, 1f / k)
                            canvas.translate(-margin, -(rowPad - row.top * k))
                            canvas.drawBitmap(image, 0f, 0f, null)
                            canvas.restore()
                        }
                        // The covers reach past the row, which cuts them: the covers of rows one under the
                        // other meet with no seam, as a verse's lines do on the printed page.
                        val top = row.top - (rowPad + 1f) / k
                        val bottom = row.top + (size.height - rowPad + 1f) / k
                        // The verse colours behind the words, as on the page: one band for words side by side in
                        // the same colour, the spaces between them included.
                        fun tintOf(p: QuranReflowPlaced): Color? = when {
                            inside(p.unit, hiddenVerses) -> null
                            inside(p.unit, selectedVerses) || p.unit in selectedHeadings -> Color(0x5200695C)
                            inside(p.unit, recitedVerses) -> Color(0x5266BB6A)
                            inside(p.unit, foundVerses) -> QuranFoundColor
                            inside(p.unit, hifzVerses) -> QuranHifzViolet.copy(alpha = 0.16f)
                            else -> null
                        }
                        var k0 = 0
                        while (k0 < row.placed.size) {
                            val tint = tintOf(row.placed[k0])
                            var k1 = k0
                            while (k1 + 1 < row.placed.size && tintOf(row.placed[k1 + 1]) == tint) k1++
                            if (tint != null) {
                                var l = Float.MAX_VALUE
                                var r = -Float.MAX_VALUE
                                for (p in row.placed.subList(k0, k1 + 1)) {
                                    val span = p.span(page)
                                    r = maxOf(r, span.endInclusive)
                                    l = minOf(l, span.start)
                                }
                                tintPaint.color = tint.toArgb()
                                canvas.drawRoundRect(l - tintPad, row.top - rowPad / k, r + tintPad, row.bottom + rowPad / k, tintCorner, tintCorner, tintPaint)
                            }
                            k0 = k1 + 1
                        }
                        // A visible verse's tint can extend into a cover's padding. Draw the covers above it.
                        for (cover in rowCovers) {
                            coverPaint.color = (if (cover.asked) QuranAskedMask else mask).toArgb()
                            canvas.drawRect(cover.left, top, cover.right, bottom, coverPaint)
                        }
                        made?.let { picture(it.shown) }
                        // Where the finger erased: the row as it is uncovered, clear until the piece's time is up, then
                        // fading back. The piece under the finger waits for it to leave. The clear pieces are drawn
                        // together, through one clip (not smoothed, as the covers), a fading one at its own alpha.
                        fun clipOf(piece: QuranRowErased, into: android.graphics.Path = android.graphics.Path()) = into.apply {
                            for (cover in rowCovers) {
                                val l = maxOf(piece.left, cover.left)
                                val r = minOf(piece.right, cover.right)
                                if (l < r) addRect(l, top, r, bottom, android.graphics.Path.Direction.CW)
                            }
                        }
                        fun uncovered(clip: android.graphics.Path, alpha: Float) {
                            if (clip.isEmpty) return
                            val bounds = android.graphics.RectF().also { clip.computeBounds(it, true) }
                            canvas.save()
                            canvas.clipPath(clip)
                            if (alpha < 1f) canvas.saveLayerAlpha(bounds, (alpha * 255).roundToInt())
                            canvas.drawColor(android.graphics.Color.WHITE)
                            // The covered words, from their picture.
                            made?.covered?.let { picture(it) }
                            if (alpha < 1f) canvas.restore()
                            canvas.restore()
                        }
                        val clear = android.graphics.Path()
                        under?.let { clipOf(it, clear) }
                        pieces.forEach { piece ->
                            val amount = 1f - ((now - piece.at - QuranErasedMs).toFloat() / QuranEraseFadeMs).coerceIn(0f, 1f)
                            if (amount >= 1f) clipOf(piece, clear) else if (amount > 0f) uncovered(clipOf(piece), amount)
                        }
                        uncovered(clear, 1f)
                        // The verse asked: its covers outlined by a fine solid line, a cover, not a selection.
                        for (cover in rowCovers) if (cover.asked) {
                            outlinePaint.strokeWidth = outline
                            canvas.drawRoundRect(
                                cover.left + outline / 2f, row.top - rowPad / k + outline / 2f, cover.right - outline / 2f,
                                row.bottom + rowPad / k - outline / 2f, corner, corner, outlinePaint,
                            )
                        }
                        canvas.restore()
                    }
                }
            }
        }
        if (active) QuranMushafReviewButtons(
            mushafReview.offers, Modifier.matchParentSize(), topInsetPx, bottomInsetPx,
            coversFor = { verse ->
                val info = list.layoutInfo
                info.visibleItemsInfo.mapNotNull { item ->
                    val pieces = reflow.rows[item.index].placed.filter { placed ->
                        page.units[placed.unit].let { it.kind == QuranUnitKind.Word && it.surah == verse.surah && it.ayah == verse.ayah }
                    }
                    if (pieces.isEmpty()) return@mapNotNull null
                    val y = (item.offset - info.viewportStartOffset).toFloat()
                    Rect(margin + pieces.minOf { it.span(page).start } * k, y,
                        margin + pieces.maxOf { it.span(page).endInclusive } * k, y + item.size)
                }
            },
            onReview = { currentMushafReview.onReview(it, mushafPosition()) },
        )
    }
}

/** How long a page's box keeps one size before its bitmap is made again at it (see QuranFontCanvas). */
private const val QuranRasterSettleMs = 120L

/** «مراجعة»: a piece of a row the finger has erased, from [left] to [right] across it, from [at] on (as QuranErased). */
private class QuranRowErased(val row: Int, val left: Float, val right: Float, val at: Long)

/** How far from a unit's ink, in a scan's pixels, a touch on a row still reaches it. */
private const val QuranRowReach = 30f

/** How often the rows in view are looked at, to add up their time. */
private const val QuranRowsLookMs = 250L

/** «مراجعة»: pieces erased within one such moment are one piece, fading on its last touch's clock: no eye tells. */
private const val QuranEraseJoinMs = 200L

private val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG)
/** Not smoothed: a cover's edges are whole pixels, as are the erased pieces cut out of it. */
private val coverPaint = Paint()
private val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    color = QuranHifzViolet.copy(alpha = 0.8f).toArgb()
}

/** A row's words as pictures of the row's own pixels ([quranRowWords]): those in view, and those under a cover (null: none). */
private class QuranRowWords(val shown: android.graphics.Bitmap, val covered: android.graphics.Bitmap?) {
    /** What the pictures hold, on the GPU: four bytes a pixel. */
    val bytes: Long = 4L * (shown.width * shown.height + (covered?.let { it.width * it.height } ?: 0))

    fun recycle() {
        shown.recycle()
        covered?.recycle()
    }
}

/**
 * A row's pictures: [key]'s, as [QuranKeptRows] kept them ([first]) or once made. Once the row is forgotten (scrolled
 * far away, its page turned, the tab left) they go back to [QuranKeptRows], which recycles them in its own time;
 * pictures made after that go there too.
 */
private class QuranRowPictures(private val key: QuranRowKey, first: QuranRowWords?) : androidx.compose.runtime.RememberObserver {
    var words: QuranRowWords? by mutableStateOf(first)
        private set
    private var gone = false

    fun take(made: QuranRowWords) {
        if (gone) QuranKeptRows.keep(key, made) else words = made
    }

    override fun onRemembered() {}

    override fun onForgotten() {
        gone = true
        val made = words
        words = null
        made?.let { QuranKeptRows.keep(key, it) }
    }

    override fun onAbandoned() = onForgotten()
}

/** What a row's pictures are made from: the rows' art, the row, its pixels' scale and size, and the words covered. */
private data class QuranRowKey(val art: QuranRowsArt, val row: Int, val k: Float, val width: Int, val height: Int, val covered: Set<Int>)

/**
 * The rows' pictures let go of by their rows (13 Dec 2026, D:\MushafVectorBook\app_vector\quran_open_1213\DESIGN.md,
 * stage 7): coming back to the tab, or to a page turned past, the rows show at once instead of being drawn again. The
 * covered words are part of the key: a picture is never shown under covers it was not made for. Within
 * [QuranKeptRowsBytes] of the GPU's memory, the oldest recycled first; all recycled when the phone runs short of memory.
 * Main thread.
 */
private object QuranKeptRows {
    private val kept = LinkedHashMap<QuranRowKey, QuranRowWords>(16, 0.75f, true)
    private var bytes = 0L
    private var watching = false

    @Synchronized
    fun take(key: QuranRowKey): QuranRowWords? = kept.remove(key)?.also { bytes -= it.bytes }

    @Synchronized
    fun keep(key: QuranRowKey, words: QuranRowWords) {
        kept.remove(key)?.let { bytes -= it.bytes; it.recycle() }
        kept[key] = words
        bytes += words.bytes
        val oldest = kept.entries.iterator()
        while (bytes > QuranKeptRowsBytes && oldest.hasNext()) {
            val (_, gone) = oldest.next()
            oldest.remove()
            bytes -= gone.bytes
            gone.recycle()
        }
    }

    @Synchronized
    fun clear() {
        kept.values.forEach { it.recycle() }
        kept.clear()
        bytes = 0L
    }

    /** Let go of everything when the phone asks for memory. Once a process. */
    @Synchronized
    fun watch(context: android.content.Context) {
        if (watching) return
        watching = true
        context.applicationContext.registerComponentCallbacks(object : android.content.ComponentCallbacks2 {
            override fun onTrimMemory(level: Int) {
                @Suppress("DEPRECATION")
                if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) clear()
            }
            override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {}
            @Deprecated("Deprecated in Java")
            override fun onLowMemory() = clear()
        })
    }
}

/** About two screens of rows at the largest size. */
private const val QuranKeptRowsBytes = 24L * 1024 * 1024

/**
 * The words of [row] drawn into pictures of [w] x [h] pixels, on clear paper, as the row's canvas places them ([k]
 * pixels a unit of the page, [margin] and [rowPad] round them): one of the words not in [covered], one of those in it.
 * Off the main thread ([VectorPainter.drawUnit] takes the drawing lock). Each picture is kept on the GPU ([quranGpuBitmap]).
 */
private fun quranRowWords(art: QuranRowsArt, row: QuranReflowRow, covered: Set<Int>, k: Float, margin: Float, rowPad: Float, w: Int, h: Int): QuranRowWords {
    fun picture(take: (QuranReflowPlaced) -> Boolean): android.graphics.Bitmap {
        val bitmap = android.graphics.Bitmap.createBitmap(w.coerceAtLeast(1), h.coerceAtLeast(1), android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        canvas.translate(margin, rowPad - row.top * k)
        canvas.scale(k, k)
        for (p in row.placed) if (take(p)) drawUnit(canvas, art, p)
        return quranGpuBitmap(bitmap)
    }
    return QuranRowWords(picture { it.unit !in covered }, if (covered.isEmpty()) null else picture { it.unit in covered })
}

/** One placed unit: drawn as its page draws it, scaled about its top right corner when shrunk, then moved (see [QuranReflowPlaced]). */
private fun drawUnit(canvas: android.graphics.Canvas, art: QuranRowsArt, p: QuranReflowPlaced) {
    val u = art.page.units[p.unit]
    canvas.save()
    canvas.translate(u.right + p.dx, u.top + p.dy)
    canvas.scale(p.scale, p.scale)
    canvas.translate(-u.right.toFloat(), -u.top.toFloat())
    art.drawUnit(canvas, p.unit)
    canvas.restore()
}
