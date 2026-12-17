package com.tunisianprayertimes.quran.vector

import kotlin.math.abs

/*
 * The drawings of a vector book file (FORMAT_MVP3.md "Masters", "Drawings", "A new outline", "A copy"; vector_mvp3_rs
 * src/mvp3.rs code_geo and src/rc.rs code_outline, code_point), read.
 *
 * Points are integers in 1/16 page px. An outline is an IntArray of x, y pairs: 3k + 1 points for k cubic pieces (a
 * start, then two handles and an end a piece); a closed outline's last point is its first.
 */

/** A colour region of a drawing: its colour (0 grey, 1 red, 2 pale, 3 pale_border) and its outlines. */
internal class VectorRegion(
    val colour: Int,
    /** The region is these coverage outlines ([mask]); [outlines] are the same arrays. */
    val byRef: Boolean,
    val outlines: Array<IntArray>,
    /** For a region by reference: which coverage outlines it holds. */
    val mask: BooleanArray?,
)

/** A drawing: its coverage outlines (filled even-odd) and its colour regions, in order (the last that holds wins). */
internal class VectorShape(val cov: Array<IntArray>, val regions: Array<VectorRegion>)

/** A master: a piece's outlines, moved so that the first one starts at (0, 0). */
internal typealias VectorPiece = Array<IntArray>

private val NoOutline = IntArray(0)

/** The geometry's models (rc.rs Models): one cell array for all, the shared master's tree on its own. */
private class GeoModels : Cells() {
    val head = num(8, 2)
    val xy = num(4 * 2 * 32, 4 * 2 * 9)
    val along = num(32, 2)
    val miss = num(32, 3)
    val closed = bits(1)
    val rep = bits(2)
    val cont = bits(1)
    val shared = bits(1)
    val first = bits(1)
    val byref = bits(1)
    val mask = bits(2)
    val c = IntArray(cells) { HALF }
    var sidx = IntArray(1) { HALF }

    /** The last residual of each point role, x and y. */
    val last = LongArray(8)
}

/** A copy: outline [j] of a master (shared, or the file's own) moved by (tx, ty). */
private class Cp(val shared: Boolean, val i: Int, val j: Int, val tx: Long, val ty: Long)

private class GeoReader(private val io: VectorIo) {
    private val m = GeoModels()
    private val c = m.c
    private var prevX = 0L
    private var prevY = 0L

    /** A point of an outline against its guess (pts: the outline's first i points). */
    private fun point(pts: IntArray, i: Int): Long {
        val x: Long
        val y: Long
        if (i >= 4 && i % 3 == 1 && (pts[2 * i - 2] != pts[2 * i - 4] || pts[2 * i - 1] != pts[2 * i - 3])) {
            // a smooth first handle: its step along the line from the handle before through the joint, its miss
            val jx = pts[2 * i - 2].toLong()
            val jy = pts[2 * i - 1].toLong()
            val dx = jx - pts[2 * i - 4]
            val dy = jy - pts[2 * i - 3]
            val alongX = abs(dx) >= abs(dy)
            val da = if (alongX) dx else dy
            val db = if (alongX) dy else dx
            val ea = m.along.code(io, c, 0, minOf(bitLength(abs(da)), 31), if (da < 0) 1 else 0)
            val ka = m.along.lastClass
            val miss = m.miss.code(io, c, 0, minOf(ka, 31), sgn(ea * da))
            val eb = miss + divRound(ea * db, da)
            if (alongX) {
                x = jx + ea; y = jy + eb
            } else {
                x = jx + eb; y = jy + ea
            }
        } else {
            // (an array here was one more object for each point read: some million for the shared file)
            val role = if (i == 0) 0 else when (i % 3) { 1 -> 1; 2 -> 2; else -> 3 }
            var gx = prevX
            var gy = prevY
            if (role == 2) {
                val p0x = pts[2 * i - 4].toLong()
                val p0y = pts[2 * i - 3].toLong()
                val p1x = pts[2 * i - 2].toLong()
                val p1y = pts[2 * i - 1].toLong()
                gx = p1x + (p1x - p0x)
                gy = p1y + (p1y - p0y)
            } else if (role == 3) {
                // the end of a symmetric arc: the turn from the piece's first step to its middle step, once more
                val p1x = pts[2 * i - 4].toLong()
                val p1y = pts[2 * i - 3].toLong()
                val p2x = pts[2 * i - 2].toLong()
                val p2y = pts[2 * i - 1].toLong()
                val vx = p2x - p1x
                val vy = p2y - p1y
                val ux = p1x - pts[2 * i - 6]
                val uy = p1y - pts[2 * i - 5]
                val nv = vx * vx + vy * vy
                if (nv == 0L) {
                    gx = p2x + ux; gy = p2y + uy
                } else if (ux * ux + uy * uy == 0L) {
                    gx = p2x + vx; gy = p2y + vy
                } else {
                    // (v v) conj(u)
                    val sx = vx * vx - vy * vy
                    val sy = 2 * vx * vy
                    val wx = sx * ux + sy * uy
                    val wy = sy * ux - sx * uy
                    gx = p2x + divRound(wx, nv)
                    gy = p2y + divRound(wy, nv)
                }
            }
            val tx = if (i >= 2) pts[2 * i - 2].toLong() - pts[2 * i - 4] else 0L
            val ty = if (i >= 2) pts[2 * i - 1].toLong() - pts[2 * i - 3] else 0L
            val lx = m.last[2 * role]
            val ly = m.last[2 * role + 1]
            val k = if (i >= 2) bitLength(maxOf(abs(tx), abs(ty))) else bitLength(maxOf(abs(lx), abs(ly)))
            val rx = m.xy.code(io, c, 0, role * 2 * 32 + minOf(k, 31), role * 2 * 9 + sgn(tx) * 3 + sgn(lx))
            val kx = m.xy.lastClass
            val ry = m.xy.code(io, c, 0, (role * 2 + 1) * 32 + minOf(kx, 31), (role * 2 + 1) * 9 + sgn(ty) * 3 + sgn(ly))
            m.last[2 * role] = rx
            m.last[2 * role + 1] = ry
            x = gx + rx
            y = gy + ry
        }
        require(x in Int.MIN_VALUE..Int.MAX_VALUE && y in Int.MIN_VALUE..Int.MAX_VALUE) { "a point out of range" }
        // the two halves packed: x high, y low
        return (x shl 32) or (y and 0xFFFF_FFFFL)
    }

    /** A new outline: its pieces, whether it ends on its first point, its points. */
    private fun outline(): IntArray {
        val k = m.head.code(io, c, 0, 1, 0)
        if (k == 0L) return NoOutline
        require(k > 0 && k < (1 shl 24)) { "an outline of $k pieces" }
        val n = 3 * k.toInt() + 1
        val closed = io.bit(c, m.closed, 0) == 1
        val pts = IntArray(2 * n)
        for (i in 0 until n) {
            if (closed && i == n - 1) {
                pts[2 * i] = pts[0]
                pts[2 * i + 1] = pts[1]
                prevX = pts[0].toLong()
                prevY = pts[1].toLong()
                break
            }
            val p = point(pts, i)
            val x = (p shr 32).toInt()
            val y = p.toInt()
            pts[2 * i] = x
            pts[2 * i + 1] = y
            prevX = x.toLong()
            prevY = y.toLong()
        }
        return pts
    }

    private var shared: List<VectorPiece> = emptyList()
    private var local: List<VectorPiece> = emptyList()
    private var sbits = 0
    private var used = 0

    private fun piece(shared: Boolean, i: Int): VectorPiece = if (shared) this.shared[i] else local[i]

    /** A list of outlines: each new, or a copy of a master's outline; [last] the copy told just before, if any. */
    private fun list(lastIn: Cp?): Pair<Array<IntArray>, Cp?> {
        var last = lastIn
        val n = m.head.code(io, c, 0, 0, 0)
        require(n in 0..(1 shl 20)) { "$n outlines" }
        val out = arrayOfNulls<IntArray>(n.toInt())
        for (ci in 0 until n.toInt()) {
            val rep = io.bit(c, m.rep + if (last != null) 1 else 0, 0)
            if (rep == 0) {
                out[ci] = outline()
                last = null
                continue
            }
            var cont = false
            val l = last
            if (l != null && l.j + 1 < piece(l.shared, l.i).size) cont = io.bit(c, m.cont, 0) == 1
            val cp = if (cont && l != null) {
                Cp(l.shared, l.i, l.j + 1, l.tx, l.ty)
            } else {
                val ns = shared.size
                val nl = local.size
                val isShared = if (ns > 0 && nl > 0) io.bit(c, m.shared, 0) == 1 else ns > 0
                require(isShared || nl > 0) { "a copy with no masters" }
                val i = if (isShared) {
                    tree(io, m.sidx, 0, sbits, 0).also { require(it < ns) { "shared master $it of $ns" } }
                } else {
                    val first = if (used == 0) true else if (used >= nl) false else io.bit(c, m.first, 0) == 1
                    if (first) {
                        used++
                        used - 1
                    } else {
                        io.raw(0, bitsFor(used)).also { require(it < used) { "page master $it of $used" } }
                    }
                }
                val p = piece(isShared, i)
                val j = if (p.size > 1) io.raw(0, bitsFor(p.size)) else 0
                require(j < p.size) { "outline $j of a master of ${p.size}" }
                // where the outline starts: told as a start point
                val s = point(NoOutline, 0)
                Cp(isShared, i, j, (s shr 32) - p[j][0], s.toInt() - p[j][1].toLong())
            }
            val src = piece(cp.shared, cp.i)[cp.j]
            val pts = IntArray(src.size)
            val tx = cp.tx.toInt()
            val ty = cp.ty.toInt()
            var q = 0
            while (q < src.size) {
                pts[q] = src[q] + tx
                pts[q + 1] = src[q + 1] + ty
                q += 2
            }
            if (pts.isNotEmpty()) {
                prevX = pts[pts.size - 2].toLong()
                prevY = pts[pts.size - 1].toLong()
            }
            out[ci] = pts
            last = cp
        }
        @Suppress("UNCHECKED_CAST")
        return (out as Array<IntArray>) to last
    }

    /**
     * A file's geometry: its own masters, then its drawings, copies telling the shared masters ([sharedMasters]; null:
     * the masters stored here are the shared ones) or its own.
     */
    fun read(sharedMasters: List<VectorPiece>?): Pair<List<VectorPiece>, List<VectorShape>> {
        val n = m.head.code(io, c, 0, 7, 0)
        require(n in 0..(1 shl 24)) { "$n masters" }
        val stored = ArrayList<VectorPiece>(n.toInt())
        for (pi in 0 until n.toInt()) {
            val nc = m.head.code(io, c, 0, 0, 0)
            require(nc in 1..(1 shl 20)) { "master $pi: $nc outlines" }
            prevX = 0
            prevY = 0
            val piece = Array(nc.toInt()) { outline() }
            require(piece.none { it.isEmpty() }) { "master $pi: an empty outline" }
            stored.add(piece)
        }
        if (sharedMasters != null) {
            shared = sharedMasters
            local = stored
        } else {
            shared = stored
            local = emptyList()
        }
        sbits = bitsFor(shared.size)
        m.sidx = IntArray(1 shl sbits) { HALF }
        val ns = m.head.code(io, c, 0, 7, 0)
        require(ns in 0..(1 shl 24)) { "$ns drawings" }
        val shapes = ArrayList<VectorShape>(ns.toInt())
        for (si in 0 until ns.toInt()) {
            prevX = 0
            prevY = 0
            var (cov, last) = list(null)
            val nr = m.head.code(io, c, 0, 2, 0)
            require(nr in 0..(1 shl 16)) { "drawing $si: $nr regions" }
            val regions = Array(nr.toInt()) {
                // a region by reference: a bit for each coverage outline
                val byref = io.bit(c, m.byref, 0) == 1
                val cl = m.head.code(io, c, 0, 3, 0)
                require(cl in 0 until 0x80) { "region colour $cl" }
                if (byref) {
                    val mask = BooleanArray(cov.size)
                    var before = 0
                    for (i in cov.indices) {
                        val b = io.bit(c, m.mask + before, 0)
                        mask[i] = b == 1
                        before = b
                    }
                    val cs = cov.filterIndexed { i, _ -> mask[i] }.toTypedArray()
                    require(cs.isNotEmpty()) { "drawing $si: a region by reference of no outlines" }
                    VectorRegion(cl.toInt(), true, cs, mask)
                } else {
                    val (cs, l2) = list(last)
                    last = l2
                    VectorRegion(cl.toInt(), false, cs, null)
                }
            }
            shapes.add(VectorShape(cov, regions))
        }
        require(local.isEmpty() || used == local.size) { "$used of the ${local.size} page masters used" }
        return stored to shapes
    }
}

/** A file's geometry stream read: its masters and its drawings (see [GeoReader.read]). */
internal fun readVectorGeometry(io: VectorIo, sharedMasters: List<VectorPiece>?): Pair<List<VectorPiece>, List<VectorShape>> =
    GeoReader(io).read(sharedMasters)
