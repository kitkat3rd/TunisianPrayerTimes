package com.tunisianprayertimes.quran.vector

import com.tunisianprayertimes.quran.QuranHighlightRect
import com.tunisianprayertimes.quran.QuranHighlights
import com.tunisianprayertimes.quran.QuranRowUnit
import com.tunisianprayertimes.quran.QuranRowsPage
import com.tunisianprayertimes.quran.QuranUnitKind
import com.tunisianprayertimes.quran.QuranVerseReference

/** A drawing of a vector unit: [op] on its target, the target lying at ([offX], [offY]) of the page's raster. */
internal class VectorRowDraw(val op: VDraw, val offX: Long, val offY: Long)

/** A unit of a vector page in rows: what it is, its verse, its ink's box in the page's raster, its drawings. */
internal class VectorRowUnit(
    override val kind: QuranUnitKind,
    override val surah: Int,
    override val ayah: Int,
    override val line: Int,
    override val tied: Boolean,
    override val left: Int,
    override val top: Int,
    override val right: Int,
    override val bottom: Int,
    val draws: List<VectorRowDraw>,
    /** A word's id ("p311L04w7"), a number's digits, a sign's name. */
    val id: String,
) : QuranRowUnit {
    override val drawn: Boolean get() = draws.isNotEmpty()
}

/**
 * A vector page for the rows of large text, in the frame of its raster (2 pixels a page px). A line's "baseline" is the
 * middle of its layer: every line of a page is laid on its layer alike, so its words keep their heights on a row.
 */
internal class VectorRowsPage(
    override val width: Int,
    override val height: Int,
    override val units: List<VectorRowUnit>,
    private val baselines: Map<Int, Float>,
) : QuranRowsPage {
    override fun baseline(line: Int): Float? = baselines[line]
}

/**
 * [painter]'s page as units for the rows, their verses from [places] (the vector book's) of page [number]: each word
 * (its drawings by id), each verse's number (a marker's stacked drawings, or the "end" sign of a surah's last verse),
 * each sajda sign (with the word some pages draw on it) and hizb ring (with the label drawn in it), each surah heading
 * (its frame and what is drawn in it) and its basmala. Left out: the frame, the header, the page's number and the
 * margins' labels, as the rows have no margin; and the clears under a sign, which cut the words it sits on in print,
 * where in rows it sits on paper.
 */
internal fun vectorRowsPage(painter: VectorPainter, places: QuranHighlights, number: Int): VectorRowsPage {
    val page = painter.page
    val shared = painter.book.shared
    val w = page.head.w.toFloat()
    val h = page.head.h.toFloat()

    fun feat(op: VDraw): VFe {
        val i = (op.idx / 2).toInt()
        return if (op.idx % 2 == 1L) shared.fe[i] else vectorFeat(page.shapes[i])
    }

    /** One drawing's ink box in the raster: its points' box placed as the painter places it, cut to its box. */
    fun ink(d: VectorRowDraw): FloatArray? {
        val f = feat(d.op)
        if (f.empty) return null
        val op = d.op
        val tx = op.ox + 1 + op.tx / 32.0
        val ty = op.oy + 1 + op.ty / 32.0
        var l = Double.MAX_VALUE
        var t = Double.MAX_VALUE
        var r = -Double.MAX_VALUE
        var b = -Double.MAX_VALUE
        for (qx in longArrayOf(f.x0, f.x1)) for (qy in longArrayOf(f.y0, f.y1)) {
            val m = op.m
            val x = if (m == null) tx + qx / 8.0 else tx + (m.a.toDouble() * qx + m.b.toDouble() * qy) / (1L shl 27)
            val y = if (m == null) ty + qy / 8.0 else ty + (m.c.toDouble() * qx + m.d.toDouble() * qy) / (1L shl 27)
            l = minOf(l, x); r = maxOf(r, x); t = minOf(t, y); b = maxOf(b, y)
        }
        l = maxOf(l, op.ox.toDouble())
        t = maxOf(t, op.oy.toDouble())
        r = minOf(r, (op.ox + 2 * op.w).toDouble())
        b = minOf(b, (op.oy + 2 * op.h).toDouble())
        if (r <= l || b <= t) return null
        return floatArrayOf((l + d.offX).toFloat(), (t + d.offY).toFloat(), (r + d.offX).toFloat(), (b + d.offY).toFloat())
    }

    class Group(val kind: Int, val id: String, val ln: Int, val key: List<Long>) {
        val draws = mutableListOf<VectorRowDraw>()
        var box: FloatArray? = null
        val cx get() = box!!.let { (it[0] + it[2]) / 2f }
        fun meets(o: Group) = box!!.let { a -> o.box!!.let { c -> a[0] < c[2] && c[0] < a[2] && a[1] < c[3] && c[1] < a[3] } }
        fun take(d: VectorRowDraw, inkBox: FloatArray?) {
            draws += d
            if (inkBox == null) return
            box = box?.let { floatArrayOf(minOf(it[0], inkBox[0]), minOf(it[1], inkBox[1]), maxOf(it[2], inkBox[2]), maxOf(it[3], inkBox[3])) } ?: inkBox
        }
    }

    // The lines: their drawings grouped into units (a word by its id; a marker's or a sign's stacked drawings by their
    // box), each line's middle.
    val lines = page.ops.filterIsInstance<VLine>().sortedBy { it.ln }
    val mids = HashMap<Int, Float>()
    val lineGroups = mutableListOf<Pair<VLine, List<Group>>>()
    for (l in lines) {
        val offY = l.y0 + l.shift
        mids[l.ln.toInt()] = offY + l.h / 2f
        val groups = mutableListOf<Group>()
        val words = HashMap<String, Group>()
        var last: Group? = null
        for (op in l.ops) {
            if (op !is VDraw) continue
            val d = VectorRowDraw(op, l.x0, offY)
            val g = when (op.kind) {
                2 -> words.getOrPut(op.id) { Group(2, op.id, l.ln.toInt(), emptyList()).also { groups += it } }
                3, 4 -> {
                    val key = listOf(op.ox, op.oy, op.w, op.h)
                    last?.takeIf { it.kind == op.kind && it.id == op.id && it.key == key }
                        ?: Group(op.kind, op.id, l.ln.toInt(), key).also { groups += it }
                }
                else -> null
            } ?: continue
            g.take(d, ink(d))
            last = g
        }
        lineGroups += l to groups.filter { it.box != null }
    }

    val versesHere = places.versesOn(number)
    fun normal(x: Float, y: Float) = x / w to y / h
    fun inRect(r: QuranHighlightRect, x: Float, y: Float) = x >= r.left && x <= r.right && y >= r.top && y <= r.bottom
    /** The verse a number's ink is: the verse whose number box holds its middle. */
    fun numberVerse(g: Group, mid: Float): QuranVerseReference? {
        val (x, y) = normal(g.cx, (g.box!![1] + g.box!![3]) / 2f)
        val (_, ym) = normal(g.cx, mid)
        return versesHere.keys.firstOrNull { v -> places.numberBox(number, v)?.let { inRect(it, x, y) || inRect(it, x, ym) } == true }
    }
    /** The verse whose piece of the line holds [g]'s middle (on the line's middle). */
    fun wordVerse(g: Group, mid: Float): QuranVerseReference? {
        val (x, y) = normal(g.cx, mid)
        return places.verseAt(number, x, y)
    }

    val tied = places.tiedWords(number)
    // (sort keys, unit): down the page, then from the right along a line.
    val placed = mutableListOf<Triple<Float, Float, VectorRowUnit>>()
    fun unit(kind: QuranUnitKind, verse: QuranVerseReference?, line: Int, g: List<Group>, id: String, tiedOn: Boolean = false): VectorRowUnit {
        val l = g.minOf { it.box!![0] }
        val t = g.minOf { it.box!![1] }
        val r = g.maxOf { it.box!![2] }
        val b = g.maxOf { it.box!![3] }
        return VectorRowUnit(
            kind, verse?.surah ?: 0, verse?.ayah ?: 0, line, tiedOn,
            kotlin.math.floor(l).toInt(), kotlin.math.floor(t).toInt(), kotlin.math.ceil(r).toInt(), kotlin.math.ceil(b).toInt(),
            g.flatMap { it.draws }, id,
        )
    }
    for ((l, groups) in lineGroups) {
        val ln = l.ln.toInt()
        val mid = mids.getValue(ln)
        val sajdas = groups.filter { it.kind == 4 && it.id == "sajda" }
        val rings = groups.filter { it.kind == 4 && it.id == "hizb" }
        // A label or box of a sign goes with the ring it is drawn in; one in the margin is the margin's.
        val withRing = HashMap<Group, MutableList<Group>>()
        rings.forEach { withRing[it] = mutableListOf(it) }
        val units = mutableListOf<Pair<Group, VectorRowUnit?>>()
        var previous: QuranVerseReference? = null
        val inOrder = groups.sortedByDescending { it.cx }
        for (g in inOrder) {
            if (g.kind == 4 && g.id != "hizb" && g.id != "sajda" && g.id != "end") {
                rings.firstOrNull { it.meets(g) }?.let { withRing.getValue(it) += g }
                continue
            }
            val onSajda = g.kind == 2 && sajdas.any { s ->
                val over = minOf(s.box!![2], g.box!![2]) - maxOf(s.box!![0], g.box!![0])
                over > 0.5f * (g.box!![2] - g.box!![0])
            }
            val u = when {
                g.kind == 3 || g.id == "end" -> (numberVerse(g, mid) ?: previous).let { v -> unit(QuranUnitKind.Rosette, v, ln, listOf(g), g.id) }
                g.id == "sajda" || onSajda -> (numberVerse(g, mid) ?: previous).let { v -> unit(QuranUnitKind.Sajda, v, ln, listOf(g), g.id) }
                g.id == "hizb" -> null // placed below, with its label
                else -> (wordVerse(g, mid) ?: previous).let { v -> unit(QuranUnitKind.Word, v, ln, listOf(g), g.id, g.id in tied) }
            }
            if (u != null && u.ayah > 0) previous = QuranVerseReference(u.surah, u.ayah)
            units += g to u
        }
        // A ring takes the verse of the word after it, the eighth it starts (never coloured: see the rows' tints).
        units.forEachIndexed { k, (g, u) ->
            if (u != null) placed += Triple(l.y0.toFloat(), -g.cx, u)
            else {
                val next = units.drop(k + 1).firstNotNullOfOrNull { it.second }?.takeIf { it.ayah > 0 }
                val v = next?.let { QuranVerseReference(it.surah, it.ayah) } ?: previous
                placed += Triple(l.y0.toFloat(), -g.cx, unit(QuranUnitKind.HizbRing, v, ln, withRing.getValue(g), "hizb"))
            }
        }
    }

    // The headings: the page's own drawings of kind 1. Each surah's heading is the drawings whose middle lies in its frame
    // (the places' heading); the others are basmalas, each under the nearest heading above it.
    val tops = page.ops.filterIsInstance<VDraw>().filter { it.kind == 1 }
    if (tops.isNotEmpty()) {
        val frames = places.headingsOn(number).mapNotNull { s -> places.heading(number, s)?.let { s to it } }.sortedBy { it.second.top }
        val heads = HashMap<Int, Group>()
        val basmalas = HashMap<Int, Group>()
        for (op in tops) {
            val d = VectorRowDraw(op, 0, 0)
            val box = ink(d) ?: continue
            val (x, y) = normal((box[0] + box[2]) / 2f, (box[1] + box[3]) / 2f)
            val own = frames.firstOrNull { inRect(it.second, x, y) }
            if (own != null) {
                heads.getOrPut(own.first) { Group(1, "heading", -1, emptyList()) }.take(d, box)
                continue
            }
            val above = frames.lastOrNull { it.second.bottom <= y } ?: frames.firstOrNull() ?: continue
            basmalas.getOrPut(above.first) { Group(1, "basmala", -1, emptyList()) }.take(d, box)
        }
        for ((surah, g) in heads) placed += Triple(g.box!![1], 0f, unit(QuranUnitKind.Heading, QuranVerseReference(surah, 0), -1, listOf(g), "heading"))
        for ((surah, g) in basmalas) placed += Triple(g.box!![1], 0f, unit(QuranUnitKind.Basmala, QuranVerseReference(surah, 0), -1, listOf(g), "basmala"))
    }
    val units = placed.sortedWith(compareBy({ it.first }, { it.second })).map { it.third }
    return VectorRowsPage(page.head.w.toInt(), page.head.h.toInt(), units, mids)
}
