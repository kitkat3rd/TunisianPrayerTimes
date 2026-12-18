package com.tunisianprayertimes.quran.vector

import kotlin.math.abs

/*
 * The vector book's coder (MVP3, D:\MushafVectorBook\tools\vector_mvp3_rs\src\rc.rs and FORMAT_MVP3.md, "The range
 * coder"): LZMA's range decoder with adaptive binary models. A model is a cell of an IntArray holding the chance of a 0
 * in 1/4096. The PC tool writes and reads by one code path; this reader takes the same steps in the same order, so the
 * models move exactly as the writer's did.
 */

internal const val ONE = 1 shl 12
internal const val HALF = ONE / 2
private const val SHIFT = 5
private const val TOP = 1L shl 24

/** A model after a bit: moved 1/32 of the way toward it. */
internal fun adapt(c: IntArray, i: Int, b: Int) {
    if (b == 0) c[i] += (ONE - c[i]) ushr SHIFT else c[i] -= c[i] ushr SHIFT
}

/** Where the bits come from. Each call takes what a writer would tell (the reader ignores it) and returns the value. */
internal interface VectorIo {
    /** A bit with the model c[i]. */
    fun bit(c: IntArray, i: Int, b: Int): Int

    /** [n] bits (n < 32), each with a chance of 1/2, the highest first. */
    fun raw(v: Int, n: Int): Int

    /** A bit both sides know already (an op of the dictionary's frame): no bits; the model learns it. */
    fun known(c: IntArray, i: Int, b: Int) = adapt(c, i, b)
}

/** LZMA's range decoder over b[from, to). Past the end it reads zeros; [over] tells how many. */
internal class RangeDecoder(private val b: ByteArray, from: Int, private val to: Int) : VectorIo {
    private var at = from
    private var code = 0L
    private var range = 0xFFFF_FFFFL

    init {
        repeat(5) { code = ((code shl 8) or next().toLong()) and 0xFFFF_FFFFL }
    }

    private fun next(): Int {
        val v = if (at < to) b[at].toInt() and 0xFF else 0
        at++
        return v
    }

    /** The bytes read past the end (the writer's last 4 bytes may be cut off). */
    val over: Int get() = maxOf(0, at - to)

    override fun bit(c: IntArray, i: Int, b: Int): Int {
        val bound = (range ushr 12) * c[i]
        val bit = if (code < bound) {
            range = bound
            0
        } else {
            code -= bound
            range -= bound
            1
        }
        adapt(c, i, bit)
        while (range < TOP) {
            range = (range shl 8) and 0xFFFF_FFFFL
            code = ((code shl 8) or next().toLong()) and 0xFFFF_FFFFL
        }
        return bit
    }

    override fun raw(v: Int, n: Int): Int {
        var r = 0
        repeat(n) {
            range = range ushr 1
            val bit = if (code >= range) {
                code -= range
                1
            } else {
                0
            }
            r = (r shl 1) or bit
            while (range < TOP) {
                range = (range shl 8) and 0xFFFF_FFFFL
                code = ((code shl 8) or next().toLong()) and 0xFFFF_FFFFL
            }
        }
        return r
    }
}

/** The steps for what both sides know already: no bits; the models learn the bits as if they were told. */
internal class Replay(private val io: VectorIo) : VectorIo {
    override fun bit(c: IntArray, i: Int, b: Int): Int {
        io.known(c, i, b)
        return b
    }

    override fun raw(v: Int, n: Int): Int = v
}

/** A symbol of [nbits] bits, the highest first, each bit's model chosen by the bits before it: c[base + 1 ..]. */
internal fun tree(io: VectorIo, c: IntArray, base: Int, nbits: Int, sym: Int): Int {
    var m = 1
    for (k in nbits - 1 downTo 0) {
        val b = io.bit(c, base + m, (sym ushr k) and 1)
        m = (m shl 1) or b
    }
    return m - (1 shl nbits)
}

/** The bits needed for a number below n (n >= 1). */
internal fun bitsFor(n: Int): Int = 64 - java.lang.Long.numberOfLeadingZeros(maxOf(n, 1).toLong() - 1)

/** The bit length of m (0 for 0). */
internal fun bitLength(m: Long): Int = 64 - java.lang.Long.numberOfLeadingZeros(m)

/** a / b rounded to the nearest integer, a half away from 0. */
internal fun divRound(a: Long, b: Long): Long {
    val q = (abs(a) + abs(b) / 2) / abs(b)
    return if ((a < 0) != (b < 0)) -q else q
}

/** 0 for 0, 1 for more, 2 for less. */
internal fun sgn(v: Long): Int = if (v == 0L) 0 else if (v > 0) 1 else 2

/**
 * A group of number models at [base] in a cell array: a 5-bit class tree for each of [nctx] contexts, [nsign] sign
 * models, and for each class the models of the two bits below the leading one. The cells in this order (rc.rs
 * Num::cells).
 */
internal class Num(private val nctx: Int, private val nsign: Int, private val base: Int) {
    val size: Int get() = nctx * 32 + nsign + 32 * 4

    /** The class of the number told last. */
    var lastClass = 0
        private set

    /** A signed number (|v| < 2^31): its class, its sign, two modelled bits below its leading one, the rest raw. */
    fun code(io: VectorIo, c: IntArray, v: Long, ctx: Int, sctx: Int): Long {
        val m = abs(v)
        require(m < (1L shl 31)) { "a number too large for the coder: $v" }
        require(ctx in 0 until nctx && sctx in 0 until nsign) { "context $ctx/$sctx of $nctx/$nsign" }
        val k = tree(io, c, base + ctx * 32, 5, bitLength(m))
        lastClass = k
        if (k == 0) return 0
        val neg = io.bit(c, base + nctx * 32 + sctx, if (v < 0) 1 else 0)
        val below = k - 1
        val t = minOf(below, 2)
        var mag = 1L
        if (t > 0) {
            val top = tree(io, c, base + nctx * 32 + nsign + k * 4, t, ((m ushr (below - t)) and ((1L shl t) - 1)).toInt())
            val r = below - t
            val rest = io.raw((m and ((1L shl r) - 1)).toInt(), r)
            mag = (((mag shl t) or top.toLong()) shl r) or (rest.toLong() and 0xFFFF_FFFFL)
        }
        return if (neg == 1) -mag else mag
    }
}

/** Lays out models one after another in one cell array (for the ops coder's starting values, in the writer's order). */
internal open class Cells {
    var cells = 0
        private set

    protected fun num(nctx: Int, nsign: Int): Num = Num(nctx, nsign, cells).also { cells += it.size }

    protected fun bits(n: Int): Int = cells.also { cells += n }
}
