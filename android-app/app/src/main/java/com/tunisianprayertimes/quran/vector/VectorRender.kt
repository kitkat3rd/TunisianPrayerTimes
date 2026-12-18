package com.tunisianprayertimes.quran.vector

import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.os.Build

/*
 * A vector page drawn with android.graphics as the PC chain draws it (vector_export_rs FORMAT_MVP2.md "Drawing a
 * drawing", src/raster.rs render): a drawing's coverage filled even-odd in its paint's black, its colour regions over
 * the covered part only, the last region on top; a drawing goes over its target through its box and its clip; a clear
 * empties pixels; a text line is drawn on a layer of its own, moved by its shift, then laid over the page. The page
 * shows on white.
 *
 * Coordinates: the page's raster has 2 pixels a page px (6608 x 10214). The chain's raster pixel c of a drawing holds
 * the box's page px [(c - 1) / 2, c / 2), so a drawing whose pixel (0, 0) goes to (ox, oy) has its box's origin at
 * raster (ox + 1, oy + 1), and a stored point q (1/16 page px) lies at raster (ox + 1, oy + 1) + 2 (M q / 16 + t / 64).
 *
 * Colour. The chain colours each sample of the ink by the last region that holds it. Laying a region over the ink
 * (SRC_ATOP) multiplies two partial coverages where the region's edge is the ink's own (every region by reference and
 * many others): those pixels turn part black, a dark rim round every red, grey and pale part. Two ways round it here:
 * - a drawing whose regions are all by reference, with no two outlines of two colours near each other, is drawn as one
 *   path a colour ([colourAreas]): exact, and no layer;
 * - any other takes, in each pixel, the share of the ink that a region holds as the region's coverage over the ink's
 *   (COLOR_DODGE: b / (1 - s)), at most all of it: right where the edges are one (the dark rim), and inside the ink;
 *   off only in a pixel where a region's edge crosses the ink's. Cutting the paths instead (Path.op) is exact on paper,
 *   but edges that nearly coincide, as a region's and the ink's do, make it drop or add whole pieces (24 drawings of
 *   the book, checked).
 * Before API 29 (no COLOR_DODGE) the regions are laid over the ink as they are.
 */

/** A drawing's paths in its stored units (1/16 page px): its coverage and each colour region, filled even-odd. */
internal class VectorPaths(val shape: VectorShape) {
    val cov: Path = outlinesPath(shape.cov)
    val bounds: RectF = boundsOf(cov)
    val regions: Array<Path> = Array(shape.regions.size) { outlinesPath(shape.regions[it].outlines) }
    val regionBounds: Array<RectF> = Array(regions.size) { boundsOf(regions[it]) }
    val classes = IntArray(shape.regions.size) { shape.regions[it].colour }

    /** Its outlines' numbers (each two of them a point), for [VectorBookArt]'s budget. */
    val weight: Long = shape.cov.sumOf { it.size.toLong() } + shape.regions.sumOf { r -> r.outlines.sumOf { it.size.toLong() } }

    init {
        for (r in shape.regions) require(r.colour in 0..3) { "a region colour ${r.colour}" }
    }

    /** The coverage in its colours, one path each ([colourAreas]), when it can be; made when first drawn. */
    val areas: Array<ColourArea>? by lazy(LazyThreadSafetyMode.NONE) { colourAreas(shape, IntArray(shape.cov.size) { it }) }
}

/** A drawing's ink in one colour: a region colour class (0 grey, 1 red, 2 pale, 3 pale_border) or -1, black. */
internal class ColourArea(val colourClass: Int, val path: Path)

/** An outline's box from its points (handles included): x0, y0, x1, y1; null for an outline with no points. */
private fun outlineBox(o: IntArray): IntArray? {
    if (o.size < 8) return null
    var x0 = Int.MAX_VALUE
    var y0 = Int.MAX_VALUE
    var x1 = Int.MIN_VALUE
    var y1 = Int.MIN_VALUE
    var i = 0
    while (i < o.size) {
        x0 = minOf(x0, o[i]); x1 = maxOf(x1, o[i]); y0 = minOf(y0, o[i + 1]); y1 = maxOf(y1, o[i + 1])
        i += 2
    }
    return intArrayOf(x0, y0, x1, y1)
}

private fun meets(a: IntArray, b: IntArray): Boolean = a[0] <= b[2] && b[0] <= a[2] && a[1] <= b[3] && b[1] <= a[3]

/**
 * The coverage outlines [part] of [shape] (their numbers in its coverage) in their colours, one path a colour, when
 * every region is by reference (whole outlines of the coverage) and no two outlines of two colours have boxes that
 * meet: each outline then takes the colour of the region that holds it (else black), and the paths neither overlap nor
 * touch, so drawn one by one they are the chain's picture. Null otherwise (two colours' outlines may overlap: even-odd
 * leaves no ink where they do, two paths would).
 */
internal fun colourAreas(shape: VectorShape, part: IntArray): Array<ColourArea>? {
    val cov = shape.cov
    val regions = shape.regions
    if (regions.any { !it.byRef }) return null
    // the region holding each coverage outline by reference (they share no outline: checked on the book)
    val owner = IntArray(cov.size) { -1 }
    for ((k, r) in regions.withIndex()) r.mask?.forEachIndexed { i, b -> if (b) owner[i] = k }
    val boxes = arrayOfNulls<IntArray>(part.size)
    for (i in part.indices) boxes[i] = outlineBox(cov[part[i]])
    for (i in part.indices) {
        val a = boxes[i] ?: continue
        for (j in i + 1 until part.size) {
            val b = boxes[j] ?: continue
            if (owner[part[i]] != owner[part[j]] && meets(a, b)) return null
        }
    }
    val byColour = arrayOfNulls<Path>(5)
    for (i in part.indices) {
        if (boxes[i] == null) continue
        val k = owner[part[i]]
        val c = (if (k >= 0) regions[k].colour else -1) + 1
        val to = byColour[c] ?: Path().apply { fillType = Path.FillType.EVEN_ODD }.also { byColour[c] = it }
        val o = cov[part[i]]
        to.moveTo(o[0].toFloat(), o[1].toFloat())
        var j = 2
        while (j + 5 < o.size) {
            to.cubicTo(o[j].toFloat(), o[j + 1].toFloat(), o[j + 2].toFloat(), o[j + 3].toFloat(), o[j + 4].toFloat(), o[j + 5].toFloat())
            j += 6
        }
        to.close()
    }
    return byColour.withIndex().mapNotNull { (i, p) -> p?.let { ColourArea(i - 1, it) } }.toTypedArray()
}

/** The book's shared drawings, their paths made when first drawn. Drawn only under [VectorDrawLock]. */
internal class VectorBookArt(val shared: VectorShared) {
    /**
     * The shared drawings' paths, made when first drawn and kept within [PathsBudget] of their outlines' numbers (13 Dec
     * 2026: every path ever made stayed, so the native heap grew with each page read, up to the whole book's). Looked up
     * by number as before, each drawing stamped when drawn; past the budget, the least recently drawn are let go of
     * down to three quarters of it, now and then. Only under [VectorDrawLock], as all drawing is.
     */
    private val paths = arrayOfNulls<VectorPaths>(shared.shapes.size)
    private val drawn = LongArray(shared.shapes.size)
    private var clock = 0L
    private var held = 0L

    fun paths(i: Int): VectorPaths {
        drawn[i] = ++clock
        return paths[i] ?: adopt(i, VectorPaths(shared.shapes[i]))
    }

    /** Lets go of every path (the phone asks for memory, the app out of sight); they are made again when next drawn. */
    fun trim() = synchronized(VectorDrawLock) {
        paths.fill(null)
        held = 0L
    }

    /**
     * Drawing [i]'s paths made ahead, built outside [VectorDrawLock], which is taken only to keep them: a page drawn
     * meanwhile does not wait for them. Off the main thread.
     */
    fun prepare(i: Int) {
        if (synchronized(VectorDrawLock) { paths[i] != null }) return
        val made = VectorPaths(shared.shapes[i])
        synchronized(VectorDrawLock) {
            if (paths[i] == null) {
                drawn[i] = ++clock
                adopt(i, made)
            }
        }
    }

    private fun adopt(i: Int, made: VectorPaths): VectorPaths {
        paths[i] = made
        held += made.weight
        if (held > PathsBudget) {
            for (k in paths.indices.filter { paths[it] != null && it != i }.sortedBy { drawn[it] }) {
                if (held <= PathsBudget * 3 / 4) break
                held -= paths[k]!!.weight
                paths[k] = null
            }
        }
        return made
    }

    private companion object {
        /**
         * About 900 drawings (of the book's 1,878; a page draws 100 to 250 of them): the pages in the pager, their rows
         * and the pages just turned past draw without making paths again; only reading on far stops the growth.
         */
        const val PathsBudget = 1_000_000L
    }
}

/**
 * All vector drawing takes this lock: the shared drawings' paths are made once and drawn by every page, and a Path is
 * not made to be read by two threads at once.
 */
internal val VectorDrawLock = Any()

/**
 * The paints of every vector drawing, made once: all drawing holds [VectorDrawLock], so one set serves every pass, as a
 * page's pass already used one set for all its drawings (13 Dec 2026: a word drawn into a row of large text made a set
 * of its own, nine Paint objects a word). Read only under the lock.
 */
private var lockedPaints: Paints? = null

private fun paints(): Paints = lockedPaints ?: Paints().also { lockedPaints = it }

internal fun outlinesPath(cs: Array<IntArray>): Path {
    val p = Path()
    p.fillType = Path.FillType.EVEN_ODD
    for (o in cs) {
        if (o.size < 8) continue
        p.moveTo(o[0].toFloat(), o[1].toFloat())
        var i = 2
        while (i + 5 < o.size) {
            p.cubicTo(o[i].toFloat(), o[i + 1].toFloat(), o[i + 2].toFloat(), o[i + 3].toFloat(), o[i + 4].toFloat(), o[i + 5].toFloat())
            i += 6
        }
        p.close()
    }
    return p
}

@Suppress("DEPRECATION")
private fun boundsOf(p: Path): RectF = RectF().also { p.computeBounds(it, true) }

/** The region colours: grey (the paint's), red, pale, pale_border (the paint's black). */
private fun regionColour(k: Int, grey: Int, black: Int): Int = when (k) {
    0 -> Color.rgb(grey, grey, grey)
    1 -> Color.rgb(221, 83, 79)
    2 -> Color.rgb(228, 200, 196)
    else -> black
}

/** The paints of one drawing pass (a pass is one thread's). */
private class Paints {
    val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    val atop = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP) }

    /** The chain adds a drawing's moved pieces into one layer (PLUS); before API 29 PorterDuff's ADD is the same. */
    val plusFill = Paint(Paint.ANTI_ALIAS_FLAG).also(::plus)
    val plusLayer = Paint().also(::plus)
    val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    val black = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }
    val clear = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) }

    /** A share layer goes over the drawing's layer (SRC_ATOP) as the colour [tint], its red the share. */
    val share = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP) }
    private val tints = HashMap<Int, ColorMatrixColorFilter>()

    fun tint(colour: Int) {
        share.colorFilter = tints.getOrPut(colour) {
            ColorMatrixColorFilter(
                floatArrayOf(
                    0f, 0f, 0f, 0f, Color.red(colour).toFloat(),
                    0f, 0f, 0f, 0f, Color.green(colour).toFloat(),
                    0f, 0f, 0f, 0f, Color.blue(colour).toFloat(),
                    1f, 0f, 0f, 0f, 0f,
                ),
            )
        }
    }

    /** The ink's complement dodged onto the region's coverage: min(1, region / ink). Null before API 29. */
    val dodge: Paint? = if (Build.VERSION.SDK_INT >= 29) Paint().apply { blendMode = BlendMode.COLOR_DODGE } else null

    private fun plus(p: Paint) {
        if (Build.VERSION.SDK_INT >= 29) p.blendMode = BlendMode.PLUS else p.xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
    }
}

/**
 * A page of the book ready to draw: its drawings' paths are made when first drawn. The page is checked when made, so
 * that drawing it cannot fail: every drawing, paint and moved outline it names exists.
 */
internal class VectorPainter(val book: VectorBookArt, val page: VectorPage) {
    private val own = arrayOfNulls<VectorPaths>(page.shapes.size)

    /** The rectangle paths of the clears and the clips, made once. */
    private val rectPaths = java.util.IdentityHashMap<List<VRect>, Path>()

    init {
        fun check(ops: List<VOp>, depth: Int) {
            for (op in ops) when (op) {
                is VDraw -> {
                    val i = op.idx / 2
                    val shape = if (op.idx % 2 == 1L) book.shared.shapes.getOrNull(i.toInt()) else page.shapes.getOrNull(i.toInt())
                    requireNotNull(shape) { "drawing ${op.idx} of ${page.shapes.size} and ${book.shared.shapes.size} shared" }
                    require(op.paint in 0 until page.head.paints.size) { "paint ${op.paint} of ${page.head.paints.size}" }
                    require(op.w >= 0 && op.h >= 0 && op.w < 1 shl 20 && op.h < 1 shl 20) { "a box ${op.w} x ${op.h}" }
                    for (mv in op.moves) for (pc in mv.pieces) for (k in pc) require(k in 0 until shape.cov.size) { "moved outline $k of ${shape.cov.size}" }
                    for (r in shape.regions) require(r.colour in 0..3) { "a region colour ${r.colour}" }
                }
                is VClear -> {}
                is VLine -> {
                    require(depth == 0) { "a line in a line" }
                    check(op.ops, depth + 1)
                }
            }
        }
        check(page.ops, 0)
    }

    private fun paths(idx: Long): VectorPaths {
        val i = (idx / 2).toInt()
        if (idx % 2 == 1L) return book.paths(i)
        return own[i] ?: VectorPaths(page.shapes[i]).also { own[i] = it }
    }

    /** [prepare] has run: a second read-ahead of the page (a tap on the tab after the warm-up) does nothing. */
    @Volatile private var prepared = false

    /**
     * The paths of every drawing on the page made ahead (13 Dec 2026), as the Quran tab opens: its first rows then draw
     * without making them. Built outside the drawing lock, taken only to keep them. Once a page: again, it would take
     * the lock some hundreds of times beside the rows being drawn (a tab switch 9 ms slower). Off the main thread.
     */
    fun prepare() {
        if (prepared) return
        prepared = true
        fun take(ops: List<VOp>) {
            for (op in ops) when (op) {
                is VDraw -> {
                    val i = (op.idx / 2).toInt()
                    if (op.idx % 2 == 1L) book.prepare(i)
                    else if (synchronized(VectorDrawLock) { own[i] } == null) {
                        val made = VectorPaths(page.shapes[i])
                        synchronized(VectorDrawLock) { if (own[i] == null) own[i] = made }
                    }
                }
                is VLine -> take(op.ops)
                is VClear -> {}
            }
        }
        take(page.ops)
    }

    private fun rects(rs: List<VRect>): Path = rectPaths.getOrPut(rs) {
        Path().apply { for (r in rs) addRect(r.x.toFloat(), r.y.toFloat(), (r.x + r.w).toFloat(), (r.y + r.h).toFloat(), Path.Direction.CW) }
    }

    /**
     * The box of the page's lines and headings, in its raster's pixels: all the page draws without its frame lies in it,
     * the frame's lines outside it. Made once.
     */
    val textBox: RectF by lazy {
        val box = RectF()
        fun add(d: VDraw, offX: Long, offY: Long) = box.union(
            (d.ox + offX).toFloat(), (d.oy + offY).toFloat(), (d.ox + offX + 2 * d.w).toFloat(), (d.oy + offY + 2 * d.h).toFloat(),
        )
        for (op in page.ops) when (op) {
            // Kind 5: a drawing of the whole page, if any; it would make the box the page.
            is VDraw -> if (op.kind != 0 && op.kind != 5) add(op, 0, 0)
            is VLine -> for (o in op.ops) if (o is VDraw) add(o, op.x0, op.y0 + op.shift)
            is VClear -> {}
        }
        box
    }

    /**
     * Draws the page on [c] (which the caller has made white): [view] takes the page's raster pixels to the canvas's.
     * [visible]: the part of the raster in view, to skip what lies outside it; null for all. [frame]: with the page's
     * frame, its header and its number (the page's own drawings of kind 0, and the clears that cut them); without it,
     * only the text and the surah headings. Takes [VectorDrawLock].
     */
    fun draw(c: Canvas, view: Matrix, visible: RectF? = null, frame: Boolean = true) = synchronized(VectorDrawLock) {
        val p = paints()
        c.save()
        c.concat(view)
        for (op in page.ops) when (op) {
            is VDraw -> if (frame || op.kind != 0) drawing(c, p, op, 0, 0, visible)
            is VClear -> if (frame) c.drawPath(rects(op.rects), p.white)
            is VLine -> line(c, p, op, visible)
        }
        c.restore()
    }

    /**
     * Draws [draws] alone on [c], in the page's raster pixels (the caller's matrix places them): a unit of the page (a
     * word, a verse's number, a heading) moved into a row of large text. Each drawing is where its target puts it: a
     * line's at the line's place ([VectorRowDraw.offX], [VectorRowDraw.offY]). Takes [VectorDrawLock].
     */
    fun drawUnit(c: Canvas, draws: List<VectorRowDraw>) = synchronized(VectorDrawLock) {
        val p = paints()
        for (d in draws) {
            c.save()
            c.translate(d.offX.toFloat(), d.offY.toFloat())
            drawing(c, p, d.op, d.offX, d.offY, null)
            c.restore()
        }
    }

    private fun line(c: Canvas, p: Paints, l: VLine, visible: RectF?) {
        // The layer [0, w) x [0, h) moves shift rows down; the rows it leaves are empty, the rows past its end lost.
        val top = l.y0 + maxOf(l.shift, 0)
        val bottom = l.y0 + l.h + minOf(l.shift, 0)
        if (bottom <= top || l.w <= 0) return
        val r = RectF(l.x0.toFloat(), top.toFloat(), (l.x0 + l.w).toFloat(), bottom.toFloat())
        if (visible != null && !RectF.intersects(r, visible)) return
        val dy = l.y0 + l.shift
        c.save()
        c.clipRect(r)
        c.saveLayer(r, null)
        c.translate(l.x0.toFloat(), dy.toFloat())
        for (op in l.ops) when (op) {
            is VDraw -> drawing(c, p, op, l.x0, dy, visible)
            is VClear -> c.drawPath(rects(op.rects), p.clear)
            is VLine -> {}
        }
        c.restore()
        c.restore()
    }

    /**
     * One drawing on its target, the canvas's units being the target's pixels ([offX], [offY]: where the target lies in
     * the page's raster, for [visible]).
     */
    private fun drawing(c: Canvas, p: Paints, d: VDraw, offX: Long, offY: Long, visible: RectF?) {
        val box = RectF(d.ox.toFloat(), d.oy.toFloat(), (d.ox + 2 * d.w).toFloat(), (d.oy + 2 * d.h).toFloat())
        if (visible != null && !RectF.intersects(RectF(box).apply { offset(offX.toFloat(), offY.toFloat()) }, visible)) return
        val sp = paths(d.idx)
        if (sp.cov.isEmpty) return
        val paint = page.head.paints[d.paint.toInt()]
        val black = Color.rgb(paint.r, paint.g, paint.b)
        c.save()
        c.clipRect(box)
        d.clip?.let { c.clipPath(rects(it)) }
        val place = placement(d)
        if (d.moves.isEmpty()) {
            c.concat(place)
            fill(c, p, sp, sp.cov, sp.bounds, if (sp.regions.isEmpty()) null else sp.areas, black, paint.grey, plus = false)
        } else {
            // The coverage less every moved outline, then each moved piece with all the regions moved alike: added
            // into one layer of the box, which then goes over the target.
            c.saveLayer(box, null)
            val moved = HashSet<Long>()
            for (mv in d.moves) for (pc in mv.pieces) moved.addAll(pc)
            val restIdx = sp.shape.cov.indices.filter { it.toLong() !in moved }.toIntArray()
            val rest = outlinesPath(Array(restIdx.size) { sp.shape.cov[restIdx[it]] })
            c.save()
            c.concat(place)
            fill(c, p, sp, rest, boundsOf(rest), partAreas(sp, restIdx), black, paint.grey, plus = true)
            c.restore()
            for (mv in d.moves) {
                val m = Matrix(place)
                m.postTranslate(mv.dx / 8f, mv.dy / 8f)
                c.save()
                c.concat(m)
                for (pc in mv.pieces) {
                    val idx = IntArray(pc.size) { pc[it].toInt() }
                    val piece = outlinesPath(Array(idx.size) { sp.shape.cov[idx[it]] })
                    fill(c, p, sp, piece, boundsOf(piece), partAreas(sp, idx), black, paint.grey, plus = true)
                }
                c.restore()
            }
            c.restore()
        }
        c.restore()
    }

    private fun partAreas(sp: VectorPaths, part: IntArray): Array<ColourArea>? =
        if (sp.regions.isEmpty()) null else colourAreas(sp.shape, part)

    /**
     * A drawing's ink [path] (its coverage, or a part of it), coloured by the drawing's regions: added ([plus]) into the
     * drawing's layer, or over the target. [areas]: the path in its colours ([colourAreas]), drawn as they are. Else the
     * ink goes black into a layer, and each region, the last on top, takes its share of each pixel's ink (see the head
     * of this file): a layer of the region's coverage (red) dodged by the ink's complement, laid over the drawing's
     * layer as the region's colour, the share as its alpha (SRC_ATOP keeps the ink's alpha).
     */
    private fun fill(c: Canvas, p: Paints, sp: VectorPaths, path: Path, bounds: RectF, areas: Array<ColourArea>?, black: Int, grey: Int, plus: Boolean) {
        if (sp.regions.isEmpty()) {
            val f = if (plus) p.plusFill else p.fill
            f.color = black
            c.drawPath(path, f)
            return
        }
        if (areas != null) {
            val f = if (plus) p.plusFill else p.fill
            for (a in areas) {
                f.color = if (a.colourClass < 0) black else regionColour(a.colourClass, grey, black)
                c.drawPath(a.path, f)
            }
            return
        }
        c.saveLayer(bounds, if (plus) p.plusLayer else null)
        p.fill.color = black
        c.drawPath(path, p.fill)
        val dodge = p.dodge
        for (k in sp.regions.indices) {
            if (!RectF.intersects(sp.regionBounds[k], bounds)) continue
            val colour = regionColour(sp.classes[k], grey, black)
            if (dodge == null) {
                p.atop.color = colour
                c.drawPath(sp.regions[k], p.atop)
                continue
            }
            p.tint(colour)
            c.saveLayer(bounds, p.share)
            c.drawColor(Color.BLACK)
            c.drawPath(sp.regions[k], p.white)
            c.saveLayer(bounds, dodge)
            c.drawColor(Color.WHITE)
            c.drawPath(path, p.black)
            c.restore()
            c.restore()
        }
        c.restore()
    }

    /** Stored points to the target's pixels: (ox + 1, oy + 1) + 2 (M q / 16 + t / 64). */
    private fun placement(d: VDraw): Matrix {
        val m = d.m
        val tx = (d.ox + 1 + d.tx / 32.0).toFloat()
        val ty = (d.oy + 1 + d.ty / 32.0).toFloat()
        val s = 1.0 / (1L shl 27)
        val v = if (m == null) {
            floatArrayOf(0.125f, 0f, tx, 0f, 0.125f, ty, 0f, 0f, 1f)
        } else {
            floatArrayOf((m.a * s).toFloat(), (m.b * s).toFloat(), tx, (m.c * s).toFloat(), (m.d * s).toFloat(), ty, 0f, 0f, 1f)
        }
        return Matrix().apply { setValues(v) }
    }
}
