package com.tunisianprayertimes.quran.vector

/*
 * A vector page's head and ops (MVP2's, FORMAT_MVP2.md "Page body" and "Ops list"), told with the range coder field by
 * field against guesses (MVP3 version 5: vector_mvp3_rs src/opsrc.rs). The PC tool writes and reads by one code path
 * that takes the value to write; this is that path, so that the ops of the dictionary's frame, which both sides know,
 * are taken through [Replay] exactly as the writer took them (no bits; the models learn them).
 */

/** Rectangles: x0, y0, width, height, in pixels of the page's raster (2 a page px). */
internal data class VRect(val x: Long, val y: Long, val w: Long, val h: Long)

/** A drawing's pieces moved by (dx, dy) in 1/16 page px; each piece: its coverage outlines' numbers, rising. */
internal data class VMove(val dx: Long, val dy: Long, val pieces: List<List<Long>>)

/** A 2 x 2 matrix in units of 1/2^24. */
internal data class VMat(val a: Long, val b: Long, val c: Long, val d: Long)

internal data class VPaint(val grey: Int, val r: Int, val g: Int, val b: Int)

/** The page raster's size in pixels (2 a page px) and the paints. */
internal data class VHead(val w: Long, val h: Long, val paints: List<VPaint>)

internal sealed interface VOp

/**
 * A drawing on the page or a line's layer. [idx]: index x 2 for the page's own drawings, x 2 + 1 for the shared file's.
 * Its pixel (0, 0) goes to ([ox], [oy]) of its target; its box is [w] x [h] page px. A stored point q lies at
 * M (q / 16) + t / 64 page px in the box. [kind]: 0 frame, 1 heading, 2 word, 3 marker, 4 sign, 5 page. [id]: its bytes
 * as Latin-1 (a word's "p311L04w7", a marker's number).
 */
internal data class VDraw(
    val idx: Long,
    val paint: Long,
    val ox: Long,
    val oy: Long,
    val w: Long,
    val h: Long,
    val m: VMat?,
    val tx: Long,
    val ty: Long,
    val kind: Int,
    val id: String,
    val moves: List<VMove>,
    val clip: List<VRect>?,
) : VOp

/** Its rectangles' pixels are emptied. */
internal data class VClear(val rects: List<VRect>) : VOp

/** A text line: [ops] drawn on an empty layer of [w] x [h] pixels, moved [shift] rows down, laid at ([x0], [y0]). */
internal data class VLine(val ln: Long, val x0: Long, val y0: Long, val w: Long, val h: Long, val shift: Long, val ops: List<VOp>) : VOp

/** The box of a drawing's points (1/16 px) and the mean of their heights: what ops are told against. */
internal class VFe(val x0: Long, val y0: Long, val x1: Long, val y1: Long, val fy: Long) {
    val empty: Boolean get() = x0 == 0L && y0 == 0L && x1 == 0L && y1 == 0L
}

/** The box of the coverage's points (without coverage, of the regions'), and the mean of the same points' heights. */
internal fun vectorFeat(s: VectorShape): VFe {
    var x0 = Long.MAX_VALUE
    var y0 = Long.MAX_VALUE
    var x1 = Long.MIN_VALUE
    var y1 = Long.MIN_VALUE
    var sum = 0L
    var n = 0L
    fun take(cs: Array<IntArray>) {
        for (o in cs) {
            var q = 0
            while (q < o.size) {
                val x = o[q].toLong()
                val y = o[q + 1].toLong()
                if (x < x0) x0 = x
                if (y < y0) y0 = y
                if (x > x1) x1 = x
                if (y > y1) y1 = y
                sum += y
                n++
                q += 2
            }
        }
    }
    take(s.cov)
    if (n == 0L) for (r in s.regions) take(r.outlines)
    if (n == 0L) return VFe(0, 0, 0, 0, 0)
    return VFe(x0, y0, x1, y1, Math.floorDiv(sum, n))
}

/** A clip of a shared drawing in the dictionary: a shape and its first rectangle's place from the drawing's o. */
internal class VClipRef(val shape: Int, val dx: Long, val dy: Long)

/** The ops dictionary in the shared file. */
internal class VDict(
    val head: VHead,
    val shapes: List<List<VRect>>,
    val clips: List<List<VClipRef>>,
    /** The usual line heads by line number: x0, y0, w, h, shift. */
    val lines: List<Pair<Long, LongArray>>,
    val frame: List<VOp>,
    val priors: IntArray,
) {
    /** Each shape's number (made once, for all pages). */
    val index: Map<List<VRect>, Int> by lazy {
        HashMap<List<VRect>, Int>().also { m -> shapes.forEachIndexed { i, s -> m[s] = i } }
    }
}

private val EmptyHead = VHead(0, 0, emptyList())
private val EmptyDict = VDict(EmptyHead, emptyList(), emptyList(), emptyList(), emptyList(), IntArray(0))

private const val C_OPS = 0
private const val C_RECTS = 2
private const val C_ID = 3
private const val C_DSHAPES = 4
private const val C_DCLIPS = 5
private const val C_PRIORS = 6
private const val C_DLINES = 7

/** A page's bit models, in the writer's order (opsrc.rs Models::cells): the dictionary's starting values follow it. */
private class OpsModels : Cells() {
    val count = num(8, 8)
    val tag = bits(8 * 4)
    val shared = bits(6)
    val ownNew = bits(2)
    val sSucc = bits(1)
    val sRecent = bits(1)
    val sPos = num(1, 1)
    val kindSame = bits(4)
    val kind = bits(8)
    val paintSame = bits(2)
    val paint = num(1, 1)
    val idSame = bits(8)
    val idByte = bits(256 * 256)
    val mSame = bits(4)
    val mNone = bits(1)
    val mRecent = bits(1)
    val mPos = num(1, 1)
    val mVal = num(4, 4)
    val oSame = bits(16)
    val o = num(98, 98)
    val bx = num(10, 10)
    val tLo = bits(4)
    val t = num(32, 32)
    val moves = num(6, 6)
    val clipHas = bits(6)
    val clipEqClear = bits(1)
    val clipKnown = bits(2)
    val clipPos = num(2, 2)
    val listRecent = bits(1)
    val listPos = num(1, 1)
    val shapePage = bits(2)
    val shapePpos = num(2, 2)
    val shapeDict = bits(2)
    val shapeDidx = num(2, 2)
    val pos = num(10, 10)
    val rect = num(11, 11)
    val lineSame = bits(1)
    val line = num(12, 12)
    val head = num(3, 3)
    val headPaint = bits(1)
    val tmpl = bits(6)
    val c = IntArray(cells) { HALF }

    fun withPriors(priors: IntArray): OpsModels {
        if (priors.isNotEmpty()) System.arraycopy(priors, 0, c, 0, minOf(priors.size, c.size))
        return this
    }
}

/** The number of bit models a page's coder has. */
internal val VectorOpsCells: Int get() = OpsModels().cells

private fun unq(q: Int): Int = (q shl 4) or 8

private fun isFrame(o: VOp): Boolean = when (o) {
    is VDraw -> o.idx % 2 == 1L
    is VClear -> true
    is VLine -> false
}

private fun tagOf(o: VOp): Int = when (o) {
    is VDraw -> 1
    is VClear -> 2
    is VLine -> 3
}

private fun shapeOf(rs: List<VRect>): List<VRect> {
    val f = rs.firstOrNull() ?: return emptyList()
    return rs.map { VRect(it.x - f.x, it.y - f.y, it.w, it.h) }
}

private fun moved(rs: List<VRect>, dx: Long, dy: Long): List<VRect> = rs.map { VRect(it.x + dx, it.y + dy, it.w, it.h) }

/** Move v to the front of a list (the last used first). */
private fun <T> front(list: MutableList<T>, v: T) {
    val p = list.indexOf(v)
    if (p >= 0) list.removeAt(p)
    list.add(0, v)
}

/** Rust's i64 / u64 from a decimal text: an optional sign ('+' only for u64), then ASCII digits. */
private fun parseDecimal(s: String, signed: Boolean): Long? {
    var i = 0
    var neg = false
    if (s.isNotEmpty() && (s[0] == '+' || (signed && s[0] == '-'))) {
        neg = s[0] == '-'
        i = 1
    }
    if (i == s.length) return null
    var v = 0L
    while (i < s.length) {
        val d = s[i] - '0'
        if (d !in 0..9) return null
        v = Math.addExact(Math.multiplyExact(v, 10L), d.toLong())
        i++
    }
    return if (neg) -v else v
}

private fun parseOrNull(s: String, signed: Boolean): Long? = try {
    parseDecimal(s, signed)
} catch (_: ArithmeticException) {
    null
}

/** A decimal number in an id, one more ("78" -> "79"); else the id. */
private fun incr(id: String): String {
    val v = parseOrNull(id, signed = false)
    return if (v != null && id.isNotEmpty() && id[0] != '0') (v + 1).toString() else id
}

private fun pad(v: Long, width: Int): String =
    if (v < 0) "-" + (-v).toString().padStart(width - 1, '0') else v.toString().padStart(width, '0')

/** A drawing's points' box in its box's frame, less t (1/64 px; with a matrix: the box of its four corners moved). */
private fun relInk(fe: VFe, m: VMat?): LongArray {
    if (m == null) return longArrayOf(4 * fe.x0, 4 * fe.y0, 4 * fe.x1, 4 * fe.y1)
    val r = longArrayOf(Long.MAX_VALUE, Long.MAX_VALUE, Long.MIN_VALUE, Long.MIN_VALUE)
    for ((x, y) in listOf(fe.x0 to fe.y0, fe.x1 to fe.y0, fe.x0 to fe.y1, fe.x1 to fe.y1)) {
        val px = divRound(4 * (m.a * x + m.b * y), 1L shl 24)
        val py = divRound(4 * (m.c * x + m.d * y), 1L shl 24)
        r[0] = minOf(r[0], px); r[1] = minOf(r[1], py); r[2] = maxOf(r[2], px); r[3] = maxOf(r[3], py)
    }
    return r
}

/** What a page's ops are told against: the boxes of its drawings and of the shared ones, and the dictionary. */
internal class VCtx(val own: List<VFe>, val shared: List<VFe>, val dict: VDict) {
    val index: Map<List<VRect>, Int> get() = dict.index
}

// the keys of what came before a draw (else the draw's idx)
private const val K_PAGE = -1L
private const val K_LINE = -2L
private const val K_CLEAR = -3L
private const val K_AFTER_LINE = -4L

/** A list of ops as told so far. */
private class Ls(var key: Long, val ln: Long?) {
    var prev: VDraw? = null
    var lastClear: List<VRect>? = null
    var prevTag = 0
    var words = 0
}

private class Pc(private val ctx: VCtx, private val m: OpsModels, private val nPaints: Long) {
    private val c = m.c
    private var ownNext = 0L
    private val hist = HashMap<Long, VDraw>()
    private val hist2 = HashMap<Long, VDraw>()
    private val succ = HashMap<Long, Long>()
    private val recent = ArrayList<Long>()
    private val lastKind = arrayOfNulls<VDraw>(8)
    private val mats = ArrayList<VMat>()
    private val margins = arrayOfNulls<LongArray>(8)
    private val pairT = HashMap<Pair<Long, Long>, LongArray>()
    private val clips = HashMap<Long, MutableList<List<VRect>>>()
    private val lists = ArrayList<List<VRect>>()
    private val shapes = ArrayList<List<VRect>>()
    private val shapeOff = HashMap<Pair<List<VRect>, Boolean>, LongArray>()
    private var lastListX = 0L
    private var lastListY = 0L
    private val lines = ArrayList<LongArray>()
    private var word: LongArray? = null
    private var firstWord: Long? = null
    private var wordY: Long? = null
    private var gap = 0L
    private var markerFirst: Long? = null
    private var tj = 0
    private var tmplLast = 0

    private fun num(io: VectorIo, n: Num, v: Long, cx: Int): Long = n.code(io, c, v, cx, cx)
    private fun flag(io: VectorIo, at: Int, b: Boolean): Boolean = io.bit(c, at, if (b) 1 else 0) == 1

    /** A list of ops (read); at the top, a draw or a clear that is the frame's next op is told by one bit. */
    fun codeOps(io: VectorIo, depth: Int, ln: Long?): List<VOp> {
        val n = num(io, m.count, 0, C_OPS + depth)
        require(n in 0..(1 shl 20)) { "$n ops" }
        val ls = Ls(if (depth == 0) K_PAGE else K_LINE, ln)
        val out = ArrayList<VOp>(n.toInt())
        val frame = if (depth == 0) ctx.dict.frame else emptyList()
        for (i in 0 until n.toInt()) {
            val tag = tree(io, c, m.tag + (ls.prevTag + 4 * minOf(depth, 1)) * 4, 2, 0)
            val t = frame.getOrNull(tj)?.takeIf { tagOf(it) == tag }
            val hit = if (t != null) {
                val h = flag(io, m.tmpl + tmplLast + 3 * (if (tag == 2) 1 else 0), false)
                tmplLast = if (h) 1 else 2
                h
            } else {
                false
            }
            val op = if (hit) {
                tj++
                codeLeaf(Replay(io), tag, t, ls, depth)
            } else {
                val op = codeOp(io, tag, ls, depth)
                // a frame op not the frame's next: the frame goes on after it (else after the next)
                if (isFrame(op) && tj < frame.size) {
                    val lo = maxOf(tj - 1, 0)
                    val hi = minOf(tj + 4, frame.size)
                    tj = (lo until hi).firstOrNull { frame[it] == op }?.let { it + 1 } ?: (tj + 1)
                }
                op
            }
            ls.prevTag = tag
            out.add(op)
        }
        return out
    }

    private fun codeOp(io: VectorIo, tag: Int, ls: Ls, depth: Int): VOp = when {
        tag == 1 || tag == 2 -> codeLeaf(io, tag, null, ls, depth)
        tag == 3 && depth == 0 -> codeLine(io).also {
            ls.key = K_AFTER_LINE
            ls.lastClear = null
        }
        else -> throw IllegalArgumentException("an op $tag at depth $depth")
    }

    /** A draw or a clear ([w]: what a writer tells; the frame's op when replayed). */
    private fun codeLeaf(io: VectorIo, tag: Int, w: VOp?, ls: Ls, depth: Int): VOp = when (tag) {
        1 -> {
            val d = codeDraw(io, w as? VDraw, ls, depth)
            if (d.kind == 2) ls.words++
            ls.key = d.idx
            ls.lastClear = null
            ls.prev = d
            d
        }
        2 -> {
            val r = codeClear(io, (w as? VClear)?.rects)
            ls.key = K_CLEAR
            ls.lastClear = r
            VClear(r)
        }
        else -> throw IllegalArgumentException("an op $tag as a draw or a clear")
    }

    private fun dictLine(l: Long): LongArray? {
        if (l < 0) return null
        val dl = ctx.dict.lines
        var lo = 0
        var hi = dl.size - 1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            val k = dl[mid].first
            if (k < l) lo = mid + 1 else if (k > l) hi = mid - 1 else return dl[mid].second
        }
        return null
    }

    private fun codeLine(io: VectorIo): VOp {
        val lp = lines.lastOrNull()
        val lpp = if (lines.size >= 2) lines[lines.size - 2] else null
        val gLn = lp?.let { it[0] + 1 } ?: 1L
        val ln = if (flag(io, m.lineSame, false)) gLn else gLn + num(io, m.line, 0, 0)
        // the guess: the dictionary's head for this line number, moved as the line before is from its own; else from
        // the lines before
        val d = dictLine(ln)
        val g: LongArray
        val base: Int
        if (d != null) {
            val e = lp?.let { a -> dictLine(a[0]) }
            g = if (lp != null && e != null) {
                LongArray(5) { j -> d[j] + lp[j + 1] - e[j] }
            } else {
                d
            }
            base = 6
        } else {
            g = when {
                lp != null && lpp != null -> longArrayOf(lp[1], 2 * lp[2] - lpp[2], lp[3], lp[4], lp[5])
                lp != null -> longArrayOf(lp[1], lp[2] + 2 * lp[4] / 3, lp[3], lp[4], lp[5])
                else -> LongArray(5)
            }
            base = 0
        }
        val v = longArrayOf(ln, 0, 0, 0, 0, 0)
        for (j in 1 until 6) v[j] = g[j - 1] + num(io, m.line, 0, base + j)
        require(v[0] >= 0 && v[3] >= 0 && v[4] >= 0) { "a line ${v.toList()}" }
        lines.add(v)
        val ops = codeOps(io, 1, v[0])
        return VLine(v[0], v[1], v[2], v[3], v[4], v[5], ops)
    }

    /** Which drawing: own or shared; own: the next not told before, or its number; shared: the one that came after the op
     *  before last time, one of the page's recent ones, or its number. */
    private fun codeIdx(io: VectorIo, want: Long, depth: Int, prev: VDraw?, key: Long): Long {
        val pctx = (prev?.let { 1 + (it.idx % 2).toInt() } ?: 0) + 3 * minOf(depth, 1)
        if (!flag(io, m.shared + pctx, want % 2 == 1L)) {
            val nOwn = ctx.own.size.toLong()
            val k = if (ownNext < nOwn && flag(io, m.ownNew + minOf(depth, 1), want / 2 == ownNext)) {
                ownNext
            } else {
                io.raw((want / 2).toInt(), bitsFor(nOwn.toInt())).toLong()
            }
            require(k < nOwn) { "own drawing $k of $nOwn" }
            ownNext = maxOf(ownNext, k + 1)
            return 2 * k
        }
        val nSh = ctx.shared.size.toLong()
        val g = succ[key]?.takeIf { it % 2 == 1L }
        val i = if (g != null && flag(io, m.sSucc, want == g)) {
            g / 2
        } else {
            val list = recent.filter { it != g }
            val pos = list.indexOf(want)
            if (list.isNotEmpty() && flag(io, m.sRecent, pos >= 0)) {
                val p = num(io, m.sPos, maxOf(pos, 0).toLong(), 0)
                require(p in list.indices) { "recent drawing $p of ${list.size}" }
                list[p.toInt()] / 2
            } else {
                io.raw((want / 2).toInt(), bitsFor(nSh.toInt())).toLong()
            }
        }
        require(i < nSh) { "shared drawing $i of $nSh" }
        return 2 * i + 1
    }

    private fun guessId(k: Int, idx: Long, prev: VDraw?, h1: VDraw?, ls: Ls): String = when (k) {
        // a word: "...L{line}w{word}", the next word of the line, or the first of a new line
        2 -> run {
            val s = lastKind[2]?.id ?: return@run ""
            val wp = s.lastIndexOf('w')
            if (wp < 0) return@run s
            val lp = s.substring(0, wp).lastIndexOf('L')
            if (lp < 0) return@run s
            val l = parseOrNull(s.substring(lp + 1, wp), signed = true)
            val wn = parseOrNull(s.substring(wp + 1), signed = true)
            if (l == null || wn == null) return@run s
            val width = wp - lp - 1
            val (l2, wn2) = if (ls.words > 0) l to wn + 1 else (ls.ln ?: (l + 1)) to 0L
            s.substring(0, lp + 1) + pad(l2, width) + "w" + wn2
        }
        // a marker: the layers and digits of one marker share its number; a new marker: the number after
        3 -> if (prev != null && prev.kind == 3 && idx != markerFirst) prev.id else lastKind[3]?.let { incr(it.id) } ?: ""
        else -> (h1 ?: lastKind[k])?.id ?: ""
    }

    private fun codeBytes(io: VectorIo, want: String?): String {
        val n = num(io, m.count, want?.length?.toLong() ?: 0, C_ID)
        require(n in 0..4096) { "an id of $n bytes" }
        val out = StringBuilder(n.toInt())
        var pb = 0
        for (i in 0 until n.toInt()) {
            val b = tree(io, c, m.idByte + pb * 256, 8, want?.get(i)?.code ?: 0)
            out.append(b.toChar())
            pb = b
        }
        return out.toString()
    }

    private fun codeDraw(io: VectorIo, w: VDraw?, ls: Ls, depth: Int): VDraw {
        require(w == null || w.kind < 8) { "kind ${w?.kind}" }
        val prev = ls.prev
        val idx = codeIdx(io, w?.idx ?: 0, depth, prev, ls.key)
        val shared = idx % 2 == 1L
        val fe = if (shared) ctx.shared[(idx / 2).toInt()] else ctx.own[(idx / 2).toInt()]
        val h1 = hist[idx]
        val h2 = hist2[idx]

        // the kind: as this drawing's last draw, else as the draw before
        val gk: Int
        val kc: Int
        when {
            h1 != null -> { gk = h1.kind; kc = 0 }
            prev != null -> { gk = prev.kind; kc = 1 + if (shared) 1 else 0 }
            else -> { gk = if (depth == 1) 2 else 0; kc = 3 }
        }
        val kind = if (flag(io, m.kindSame + kc, w != null && w.kind == gk)) gk else tree(io, c, m.kind, 3, w?.kind ?: 0)
        val k = kind

        // the paint: as this drawing's last draw, else as the kind's last draw
        val gp = (h1 ?: lastKind[k])?.paint ?: 0L
        val paint = if (flag(io, m.paintSame + if (h1 != null) 1 else 0, w != null && w.paint == gp)) {
            gp
        } else {
            gp + num(io, m.paint, if (w != null) w.paint - gp else 0, 0)
        }
        require(paint in 0 until nPaints) { "paint $paint of $nPaints" }

        // the id
        val gid = guessId(k, idx, prev, h1, ls)
        val id = if (flag(io, m.idSame + k, w != null && w.id == gid)) gid else codeBytes(io, w?.id)

        // the matrix: as this drawing's last draw; else none, a recent one, or its four numbers
        val gm = h1?.m
        val wm = w?.m
        val mat = if (flag(io, m.mSame + (if (gm != null) 1 else 0) + 2 * (if (shared) 1 else 0), w != null && w.m == gm)) {
            gm
        } else if (gm != null && flag(io, m.mNone, wm == null)) {
            null
        } else {
            val list = mats.filter { it != gm }
            val pos = wm?.let { list.indexOf(it) }?.takeIf { it >= 0 }
            if (list.isNotEmpty() && flag(io, m.mRecent, pos != null)) {
                val p = num(io, m.mPos, (pos ?: 0).toLong(), 0)
                require(p in list.indices) { "recent matrix $p of ${list.size}" }
                list[p.toInt()]
            } else {
                val x = wm ?: VMat(0, 0, 0, 0)
                val a = num(io, m.mVal, x.a, 0)
                val b = num(io, m.mVal, x.b, 1)
                val cc = num(io, m.mVal, x.c, 2)
                val d = num(io, m.mVal, x.d, 3)
                VMat(a, b, cc, d)
            }
        }
        if (mat != null) front(mats, mat)

        // the same o as the draw before?
        val sameO = if (prev != null) {
            flag(io, m.oSame + k * 2 + (if (prev.kind == kind) 1 else 0), w != null && w.ox == prev.ox && w.oy == prev.oy)
        } else {
            false
        }

        val rel = relInk(fe, mat)
        val bw: Long
        val bh: Long
        val tx: Long
        val ty: Long
        val ox: Long
        val oy: Long
        if (k == 2 && depth == 1 && mat == null && !sameO) {
            val r = codeWordPlace(io, w, ls, prev, fe, rel, shared)
            bw = r[0]; bh = r[1]; tx = r[2]; ty = r[3]; ox = r[4]; oy = r[5]
        } else {
            // the box: as the draw before (the same o), as this drawing's last draw, or the points' box and the kind's
            // last margins
            val gw: Long
            val gh: Long
            val bc: Int
            if (sameO && prev != null) {
                gw = prev.w; gh = prev.h; bc = 0
            } else if (h1 != null) {
                gw = h1.w; gh = h1.h; bc = 1
            } else {
                val mg = margins[k] ?: Margins768
                gw = divRound(mg[0] + rel[2] - rel[0] + mg[2], 64)
                gh = if (depth == 1 && prev != null) prev.h else divRound(mg[1] + rel[3] - rel[1] + mg[3], 64)
                bc = 2 + if (margins[k] == null) 1 else 0
            }
            bw = gw + num(io, m.bx, if (w != null) w.w - gw else 0, bc * 2)
            bh = gh + num(io, m.bx, if (w != null) w.h - gh else 0, bc * 2 + 1)
            require(bw >= 0 && bh >= 0) { "a box $bw x $bh" }

            // t: the draw before's and the offset these two drawings had last; this drawing's last t; or the kind's
            // last margins. A page's own drawing without a matrix: t is 2 more than a multiple of 4.
            val pair = if (sameO && prev != null) pairT[prev.idx to idx]?.let { d -> longArrayOf(prev.tx + d[0], prev.ty + d[1]) } else null
            val gt: LongArray
            val tc: Int
            if (pair != null) {
                gt = pair; tc = 0
            } else if (h1 != null) {
                gt = longArrayOf(h1.tx, h1.ty); tc = 1
            } else {
                val mg = margins[k] ?: Margins768
                gt = longArrayOf(mg[0] - rel[0], mg[1] - rel[1])
                tc = 2 + if (margins[k] == null) 1 else 0
            }
            val once = !shared && mat == null
            val wt = if (w != null) longArrayOf(w.tx, w.ty) else LongArray(2)
            val t = LongArray(2)
            for (a in 0 until 2) {
                val cx = (tc * 2 + a) * 2 + if (once) 1 else 0
                t[a] = if (once) {
                    val v = wt[a] - 2
                    val lo = tree(io, c, m.tLo, 2, Math.floorMod(v, 4L).toInt()).toLong()
                    val ghi = Math.floorDiv(gt[a] - 2, 4L)
                    val hi = ghi + num(io, m.t, Math.floorDiv(v, 4L) - ghi, cx)
                    4 * hi + lo + 2
                } else {
                    gt[a] + num(io, m.t, wt[a] - gt[a], cx)
                }
            }
            tx = t[0]
            ty = t[1]

            // o: a word: where the word before ends, less the last gap between two words (the first word of a line:
            // where the first word of the line before ends); else this drawing's last two places, its last, the draw
            // before's
            if (sameO && prev != null) {
                ox = prev.ox; oy = prev.oy
            } else {
                val right = t[0] + rel[2]
                val isWord = k == 2 && depth == 1
                val wk = word
                val fr = firstWord
                val gx: Long
                val gy: Long
                val src: Int
                if (isWord && ls.words > 0 && wk != null) {
                    gx = divRound(wk[0] - gap - right, 64); gy = prev?.oy ?: 0; src = 0
                } else if (isWord && ls.words == 0 && fr != null) {
                    gx = divRound(fr - right, 64); gy = prev?.oy ?: 0; src = 1
                } else if (h1 != null && h2 != null) {
                    gx = 2 * h1.ox - h2.ox; gy = 2 * h1.oy - h2.oy; src = 2
                } else if (h1 != null) {
                    gx = h1.ox; gy = h1.oy; src = 3
                } else if (prev != null) {
                    gx = prev.ox; gy = prev.oy; src = 4
                } else {
                    gx = 0; gy = 0; src = 5
                }
                val cx = (src * 8 + k) * 2
                ox = gx + num(io, m.o, if (w != null) w.ox - gx else 0, cx)
                oy = gy + num(io, m.o, if (w != null) w.oy - gy else 0, cx + 1)
            }
        }

        // the moves
        val nmv = num(io, m.moves, w?.moves?.size?.toLong() ?: 0, 0)
        require(nmv in 0..(1 shl 16)) { "$nmv moves" }
        val moves = ArrayList<VMove>(nmv.toInt())
        for (j in 0 until nmv.toInt()) {
            val wmv = w?.moves?.getOrNull(j)
            val dx = num(io, m.moves, wmv?.dx ?: 0, 1)
            val dy = num(io, m.moves, wmv?.dy ?: 0, 2)
            val np = num(io, m.moves, wmv?.pieces?.size?.toLong() ?: 0, 3)
            require(np in 0..(1 shl 20)) { "$np pieces" }
            val pieces = ArrayList<List<Long>>(np.toInt())
            for (pi in 0 until np.toInt()) {
                val wp = wmv?.pieces?.getOrNull(pi)
                val cnt = num(io, m.moves, wp?.size?.toLong() ?: 0, 4)
                require(cnt in 0..(1 shl 20)) { "a piece of $cnt outlines" }
                var last = 0L
                val ks = ArrayList<Long>(cnt.toInt())
                for (q in 0 until cnt.toInt()) {
                    val d = num(io, m.moves, if (wp != null) wp[q] - last else 0, 5)
                    require(d >= 0) { "a piece's outlines not rising" }
                    last += d
                    ks.add(last)
                }
                pieces.add(ks)
            }
            moves.add(VMove(dx, dy, pieces))
        }

        // the clip
        val hc = (h1?.let { 1 + if (it.clip != null) 1 else 0 } ?: 0) + 3 * (if (shared) 1 else 0)
        val clip = if (flag(io, m.clipHas + hc, w?.clip != null)) codeClip(io, w?.clip, idx, ox, oy, ls.lastClear) else null

        val d = VDraw(idx, paint, ox, oy, bw, bh, mat, tx, ty, kind, id, moves, clip)
        // what the next draws are told against
        if (!fe.empty) margins[k] = longArrayOf(tx + rel[0], ty + rel[1], 64 * bw - (tx + rel[2]), 64 * bh - (ty + rel[3]))
        if (sameO && prev != null) pairT[prev.idx to idx] = longArrayOf(tx - prev.tx, ty - prev.ty)
        if (k == 2 && depth == 1) {
            val left = 64 * ox + tx + rel[0]
            val right = 64 * ox + tx + rel[2]
            if (ls.words > 0) {
                word?.let { gap = it[0] - right }
            } else {
                firstWord = right
            }
            word = longArrayOf(left, right)
            if (mat == null) wordY = 64 * oy + ty + 4 * fe.fy
        }
        if (k == 3 && !(prev != null && prev.kind == 3 && prev.id == d.id)) markerFirst = idx
        hist.put(idx, d)?.let { hist2[idx] = it }
        lastKind[k] = d
        succ[ls.key] = idx
        if (shared) front(recent, idx)
        return d
    }

    /**
     * A word on a line (no matrix, not at the draw before's o): its place first (64 o + t, 1/64 px): its points' right
     * where the word before ends less the last gap between two words (a line's first word: where the first word of the
     * line before ends), its height as the last word's; then o and the box by the last word's margins.
     * Returns box w, h, t x, y, o x, y.
     */
    private fun codeWordPlace(io: VectorIo, w: VDraw?, ls: Ls, prev: VDraw?, fe: VFe, rel: LongArray, shared: Boolean): LongArray {
        val fyr = 4 * fe.fy
        val wk = word
        val fr = firstWord
        val gx: Long
        val sx: Int
        if (ls.words > 0 && wk != null) {
            gx = wk[0] - gap - rel[2]; sx = 0
        } else if (ls.words == 0 && fr != null) {
            gx = fr - rel[2]; sx = 1
        } else {
            gx = 0; sx = 2
        }
        val gy = wordY?.let { it - fyr } ?: 0L
        val once = !shared
        val wv = if (w != null) longArrayOf(64 * w.ox + w.tx, 64 * w.oy + w.ty) else LongArray(2)
        val v = LongArray(2)
        for (a in 0 until 2) {
            val g = if (a == 0) gx else gy
            val cx = 16 + sx * 4 + a * 2 + if (once) 1 else 0
            v[a] = if (once) {
                val lo = tree(io, c, m.tLo, 2, Math.floorMod(wv[a] - 2, 4L).toInt()).toLong()
                val ghi = Math.floorDiv(g - 2, 4L)
                4 * (ghi + num(io, m.t, Math.floorDiv(wv[a] - 2, 4L) - ghi, cx)) + lo + 2
            } else {
                g + num(io, m.t, wv[a] - g, cx)
            }
        }
        val mg = margins[2] ?: Margins768
        val gox = divRound(v[0] + rel[0] - mg[0], 64)
        val ox = gox + num(io, m.o, if (w != null) w.ox - gox else 0, 96)
        val goy = prev?.oy ?: 0L
        val oy = goy + num(io, m.o, if (w != null) w.oy - goy else 0, 97)
        val gw = divRound(v[0] + rel[2] + mg[2], 64) - ox
        val lw = lastKind[2]
        val gh = when {
            prev != null -> prev.h
            lw != null -> lw.h
            else -> divRound(v[1] + rel[3] + mg[3], 64) - oy
        }
        val bw = gw + num(io, m.bx, if (w != null) w.w - gw else 0, 8)
        val bh = gh + num(io, m.bx, if (w != null) w.h - gh else 0, 9)
        require(bw >= 0 && bh >= 0) { "a box $bw x $bh" }
        return longArrayOf(bw, bh, v[0] - 64 * ox, v[1] - 64 * oy, ox, oy)
    }

    /** A clip: the clear just before it; one of the drawing's clips (on this page, the last first, then the
     *  dictionary's) from its o; else a shape and its place. */
    private fun codeClip(io: VectorIo, want: List<VRect>?, idx: Long, ox: Long, oy: Long, lastClear: List<VRect>?): List<VRect> {
        val r = run {
            if (lastClear != null && flag(io, m.clipEqClear, want == lastClear)) return@run lastClear
            val cands = ArrayList<List<VRect>>(clips[idx] ?: emptyList())
            val nPage = cands.size
            if (idx % 2 == 1L) {
                ctx.dict.clips.getOrNull((idx / 2).toInt())?.forEach { cands.add(moved(ctx.dict.shapes[it.shape], it.dx, it.dy)) }
            }
            if (cands.isNotEmpty()) {
                val wrel = want?.let { moved(it, -ox, -oy) }
                val pos = wrel?.let { cands.indexOf(it) }?.takeIf { it >= 0 }
                val pg = if (nPage > 0) 1 else 0
                if (flag(io, m.clipKnown + pg, pos != null)) {
                    val p = num(io, m.clipPos, (pos ?: 0).toLong(), pg)
                    require(p in cands.indices) { "clip $p of ${cands.size}" }
                    return@run moved(cands[p.toInt()], ox, oy)
                }
            }
            codeShape(io, want, ox, oy, true)
        }
        front(clips.getOrPut(idx) { ArrayList() }, moved(r, -ox, -oy))
        noteList(r)
        return r
    }

    /** A clear: one of the page's lists (the last first); else a shape and its place from the list before. */
    private fun codeClear(io: VectorIo, want: List<VRect>?): List<VRect> {
        val r = run {
            if (lists.isNotEmpty()) {
                val pos = want?.let { w -> lists.indexOfFirst { it == w } }?.takeIf { it >= 0 }
                if (flag(io, m.listRecent, pos != null)) {
                    val p = num(io, m.listPos, (pos ?: 0).toLong(), 0)
                    require(p in lists.indices) { "list $p of ${lists.size}" }
                    return@run lists[p.toInt()]
                }
            }
            codeShape(io, want, lastListX, lastListY, false)
        }
        noteList(r)
        return r
    }

    private fun noteList(r: List<VRect>) {
        r.firstOrNull()?.let {
            lastListX = it.x
            lastListY = it.y
        }
        front(lists, r)
    }

    /** A rectangle list's shape (one the page used before, the last first; one of the dictionary's; else rectangle by
     *  rectangle), then its first rectangle's place from (rx, ry), against the shape's last place from its reference. */
    private fun codeShape(io: VectorIo, want: List<VRect>?, rx: Long, ry: Long, clip: Boolean): List<VRect> {
        val ci = if (clip) 1 else 0
        val wshape = want?.let { shapeOf(it) }
        val wf = want?.firstOrNull()
        val wfx = wf?.x ?: 0L
        val wfy = wf?.y ?: 0L
        val ppos = wshape?.let { s -> shapes.indexOfFirst { it == s } }?.takeIf { it >= 0 }
        val known: List<VRect>? = if (shapes.isNotEmpty() && flag(io, m.shapePage + ci, ppos != null)) {
            val p = num(io, m.shapePpos, (ppos ?: 0).toLong(), ci)
            require(p in shapes.indices) { "shape $p of ${shapes.size}" }
            shapes[p.toInt()]
        } else {
            val dpos = wshape?.let { ctx.index[it] }
            if (ctx.dict.shapes.isNotEmpty() && flag(io, m.shapeDict + ci, dpos != null)) {
                val p = num(io, m.shapeDidx, (dpos ?: 0).toLong(), 0)
                require(p in ctx.dict.shapes.indices) { "dictionary shape $p of ${ctx.dict.shapes.size}" }
                ctx.dict.shapes[p.toInt()]
            } else {
                null
            }
        }
        val g = known?.let { shapeOff[it to clip] }
        val pc = ci * 2 + if (g != null) 1 else 0
        val gx = g?.get(0) ?: 0L
        val gy = g?.get(1) ?: 0L
        val offX = gx + num(io, m.pos, wfx - rx - gx, pc * 2)
        val offY = gy + num(io, m.pos, wfy - ry - gy, pc * 2 + 1)
        val shape = known ?: run {
            val n = num(io, m.count, want?.size?.toLong() ?: 0, C_RECTS)
            require(n in 0..(1 shl 20)) { "a list of $n rectangles" }
            codeRectBody(io, m.rect, c, wshape, n.toInt(), 0, 0)
        }
        shapeOff[shape to clip] = longArrayOf(offX, offY)
        val r = moved(shape, rx + offX, ry + offY)
        front(shapes, shape)
        return r
    }
}

private val Margins768 = longArrayOf(768, 768, 768, 768)

/** A rectangle list's rectangles after the first one's place: the first one's size, then each against the one before
 *  and the band (the rectangles of one row) before. */
private fun codeRectBody(io: VectorIo, m: Num, c: IntArray, want: List<VRect>?, n: Int, fx: Long, fy: Long): List<VRect> {
    fun num(v: Long, cx: Int): Long = m.code(io, c, v, cx, cx)
    val out = ArrayList<VRect>(minOf(n, 1 shl 12))
    var bandPrev: MutableList<VRect> = ArrayList()
    var band: MutableList<VRect> = ArrayList()
    for (i in 0 until n) {
        val w = want?.getOrNull(i) ?: VRect(0, 0, 0, 0)
        val r = if (i == 0) {
            val rw = num(w.w, 0)
            val rh = num(w.h, 1)
            VRect(fx, fy, rw, rh)
        } else {
            val p = out[i - 1]
            val dy = num(w.y - p.y, 2 + if (p.h == 1L) 1 else 0)
            if (dy != 0L) {
                bandPrev = band
                band = ArrayList()
            }
            val k = band.size
            val x: Long
            val wd: Long
            if (k > 0) {
                x = p.x + p.w + num(w.x - (p.x + p.w), 4)
                val q = bandPrev.getOrNull(k)
                wd = if (q != null) q.w + num(w.w - q.w, 5) else num(w.w, 6)
            } else {
                val q = bandPrev.firstOrNull() ?: p
                x = q.x + num(w.x - q.x, 7)
                wd = q.w + num(w.w - q.w, 8)
            }
            val h = num(w.h, 9 + if (p.h == 1L) 1 else 0)
            VRect(x, p.y + dy, wd, h)
        }
        require(r.w >= 0 && r.h >= 0) { "a rectangle $r" }
        band.add(r)
        out.add(r)
    }
    return out
}

private fun codeHead(io: VectorIo, m: OpsModels, d: VHead): VHead {
    fun num(cx: Int): Long = m.head.code(io, m.c, 0, cx, cx)
    val w = d.w + num(0)
    val h = d.h + num(1)
    val np = d.paints.size + num(2)
    require(w >= 0 && h >= 0 && np in 0..4096) { "a head $w x $h, $np paints" }
    val paints = ArrayList<VPaint>(np.toInt())
    for (i in 0 until np.toInt()) {
        val same = if (i < d.paints.size) io.bit(m.c, m.headPaint, 0) == 1 else false
        paints.add(if (same) d.paints[i] else VPaint(io.raw(0, 8), io.raw(0, 8), io.raw(0, 8), io.raw(0, 8)))
    }
    return VHead(w, h, paints)
}

/** The dictionary (in the shared file, after its geometry; [shared]: the boxes of the shared file's drawings). */
internal fun readVectorDict(io: VectorIo, shared: List<VFe>): VDict {
    val m = OpsModels()
    val c = m.c
    fun count(cx: Int): Long = m.count.code(io, c, 0, cx, cx)
    val head = codeHead(io, m, EmptyHead)
    val ns = count(C_DSHAPES)
    require(ns in 0..(1 shl 20)) { "$ns shapes" }
    val shapes = ArrayList<List<VRect>>(ns.toInt())
    for (i in 0 until ns.toInt()) {
        val n = count(C_RECTS)
        require(n in 1..(1 shl 20)) { "a shape of $n rectangles" }
        shapes.add(codeRectBody(io, m.rect, c, null, n.toInt(), 0, 0))
    }
    val clips = ArrayList<List<VClipRef>>(shared.size)
    for (i in shared.indices) {
        val n = count(C_DCLIPS)
        require(n in 0..(1 shl 20)) { "$n clips" }
        clips.add(List(n.toInt()) {
            val s = m.shapeDidx.code(io, c, 0, 1, 1)
            require(s in 0 until ns) { "a clip of shape $s" }
            val dx = m.pos.code(io, c, 0, 8, 8)
            val dy = m.pos.code(io, c, 0, 9, 9)
            VClipRef(s.toInt(), dx, dy)
        })
    }
    // the usual line heads: each against the one before
    val nl = count(C_DLINES)
    require(nl in 0..(1 shl 16)) { "$nl line heads" }
    val lines = ArrayList<Pair<Long, LongArray>>(nl.toInt())
    var lpLn = 0L
    var lpV = LongArray(5)
    for (i in 0 until nl.toInt()) {
        val ln = lpLn + m.line.code(io, c, 0, 0, 0)
        val v = LongArray(5)
        for (j in 0 until 5) v[j] = lpV[j] + m.line.code(io, c, 0, 1 + j, 1 + j)
        require(ln >= 0 && v[2] >= 0 && v[3] >= 0) { "a line head $ln ${v.toList()}" }
        lines.add(ln to v)
        lpLn = ln
        lpV = v
    }
    // the frame: told as a page's top-level ops (no own drawings, no frame of its own)
    val fc = VCtx(emptyList(), shared, EmptyDict)
    val frame = Pc(fc, OpsModels(), head.paints.size.toLong()).codeOps(io, 0, null)
    require(frame.all(::isFrame)) { "a frame op that is not a shared draw or a clear" }
    // the starting values: none, or each one: at 1/2 or not (by the one before), then its 8 bits
    val np = count(C_PRIORS)
    val cells = VectorOpsCells
    require(np == 0L || np == cells.toLong()) { "$np starting values, not $cells" }
    val priors = IntArray(np.toInt())
    val fl = IntArray(2) { HALF }
    val tr = IntArray(256) { HALF }
    var before = 0
    for (i in 0 until np.toInt()) {
        val set = io.bit(fl, before, 0) == 1
        before = if (set) 1 else 0
        priors[i] = if (set) unq(tree(io, tr, 0, 8, 0)) else HALF
    }
    return VDict(head, shapes, clips, lines, frame, priors)
}

/** A page's head and ops, against its drawings' boxes, the shared ones and the dictionary. */
internal fun readVectorOps(io: VectorIo, ctx: VCtx): Pair<VHead, List<VOp>> {
    val m = OpsModels().withPriors(ctx.dict.priors)
    val head = codeHead(io, m, ctx.dict.head)
    val ops = Pc(ctx, m, head.paints.size.toLong()).codeOps(io, 0, null)
    return head to ops
}
