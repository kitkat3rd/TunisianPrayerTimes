package com.tunisianprayertimes.quran.vector

/*
 * The vector book's files (FORMAT_MVP3.md "The files", version 5; vector_mvp3_rs src/mvp3.rs read_shared and
 * read_page): the shared file (shared.mv3s) and a page (pNNN.mvp3).
 *
 * Each file: 4 bytes of magic, the version (5), a varint G, G bytes of range-coded geometry, then a second range-coded
 * stream to the end: the shared file's ops dictionary, or the page's head and ops. A stream may stop up to 4 bytes
 * before the reader does (the writer leaves out a last run of zeros); more is an error.
 */

/** The shared file read: the shared masters, the shared drawings, their boxes (what the pages' ops are told against), the ops dictionary. */
internal class VectorShared(
    val masters: List<VectorPiece>,
    val shapes: List<VectorShape>,
    val fe: List<VFe>,
    val dict: VDict,
)

/** A page read: its head (the raster's size, the paints), its own drawings, its ops. */
internal class VectorPage(val head: VHead, val shapes: List<VectorShape>, val ops: List<VOp>)

internal const val VECTOR_VERSION = 5
private const val PAGE_MAGIC = "MVP3"
private const val SHARED_MAGIC = "MV3S"

/** Where a file's geometry stream lies: [first, last) in the file. */
private fun geoPart(f: ByteArray, magic: String): Pair<Int, Int> {
    require(f.size >= 5 && (0 until 4).all { f[it].toInt() == magic[it].code } && f[4].toInt() == VECTOR_VERSION) {
        "not a $magic v$VECTOR_VERSION file"
    }
    var at = 5
    var v = 0L
    var s = 0
    while (true) {
        require(at < f.size) { "the file ends in its geometry's length" }
        val c = f[at++].toInt() and 0xFF
        v = v or ((c and 0x7F).toLong() shl s)
        if (c < 0x80) break
        s += 7
        require(s <= 63) { "a varint too long" }
    }
    require(v >= 0 && v <= f.size - at) { "the geometry runs past the end" }
    return at to at + v.toInt()
}

private fun RangeDecoder.end(what: String) {
    require(over <= 4) { "$what ends ${over - 4} bytes early" }
}

/** Reads the shared file. */
internal fun readVectorShared(f: ByteArray): VectorShared {
    val (from, end) = geoPart(f, SHARED_MAGIC)
    val g = RangeDecoder(f, from, end)
    val (masters, shapes) = readVectorGeometry(g, null)
    g.end("the geometry")
    val fe = shapes.map(::vectorFeat)
    val d = RangeDecoder(f, end, f.size)
    val dict = readVectorDict(d, fe)
    d.end("the ops dictionary")
    return VectorShared(masters, shapes, fe, dict)
}

/** Reads a page against the shared file [sh]. */
internal fun readVectorPage(f: ByteArray, sh: VectorShared): VectorPage {
    val (from, end) = geoPart(f, PAGE_MAGIC)
    val g = RangeDecoder(f, from, end)
    val (_, shapes) = readVectorGeometry(g, sh.masters)
    g.end("the geometry")
    val d = RangeDecoder(f, end, f.size)
    val (head, ops) = readVectorOps(d, VCtx(shapes.map(::vectorFeat), sh.fe, sh.dict))
    d.end("the ops")
    return VectorPage(head, shapes, ops)
}
