package com.tunisianprayertimes.quran.vector

import java.io.BufferedOutputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.util.IdentityHashMap
import java.util.zip.CRC32
import java.util.zip.CheckedOutputStream

/*
 * The shared file decoded, saved flat on the phone (13 Dec 2026, D:\MushafVectorBook\app_vector\quran_open_1213\
 * DESIGN.md, stage 8): the range coder's shared.mv3s took 0.9 s on a Redmi 12 at each cold start (release-like build,
 * 1.4 s and more in a debug build), on the opening's critical path. Its decoded numbers are read back here in bulk
 * instead. The file is only a copy: written once a book is decoded, keyed by that book's file, checked by a CRC32, and
 * read as missing whenever anything is off (the decoder then runs as before).
 *
 * Layout, big-endian: "MVSF", the schema, the key (writeUTF), the payload, then the payload's length (int) and CRC32
 * (long). The payload: every outline once (count, lengths, then all their ints: a region by reference keeps the same
 * arrays as its coverage), the masters and the shapes by outline numbers, the shapes' features, then the ops
 * dictionary (its head, shapes, clips, line heads, frame ops and the coder's starting values).
 */

private const val FLAT_MAGIC = 0x4D565346 // "MVSF"

/** Changes whenever the layout or what it holds changes: a file of another schema is read as missing. */
private const val FLAT_SCHEMA = 1

/** Writes [sh] to [file] (through a temporary file renamed onto it), keyed by [key]. Any thread. */
internal fun writeVectorSharedFlat(sh: VectorShared, key: String, file: File) {
    file.parentFile?.mkdirs()
    val tmp = File(file.path + ".tmp")
    val crc = CRC32()
    var payload = 0
    DataOutputStream(BufferedOutputStream(FileOutputStream(tmp), 1 shl 16)).use { head ->
        head.writeInt(FLAT_MAGIC)
        head.writeInt(FLAT_SCHEMA)
        head.writeUTF(key)
        head.flush()
        val counted = object : java.io.FilterOutputStream(CheckedOutputStream(head, crc)) {
            override fun write(b: Int) { out.write(b); payload++ }
            override fun write(b: ByteArray, off: Int, len: Int) { out.write(b, off, len); payload += len }
        }
        // Buffered before the CRC: it and the file take blocks, not each byte.
        val o = DataOutputStream(BufferedOutputStream(counted, 1 shl 16))
        writePayload(o, sh)
        o.flush()
        head.writeInt(payload)
        head.writeLong(crc.value)
    }
    if (!tmp.renameTo(file)) {
        file.delete()
        if (!tmp.renameTo(file)) { tmp.delete(); error("could not move ${tmp.name} onto ${file.name}") }
    }
}

/** [file] read back, or null where it is missing, another schema, another key ([key]), cut or damaged. Any thread. */
internal fun readVectorSharedFlat(file: File, key: String): VectorShared? {
    if (!file.isFile || file.length() < 32) return null
    return runCatching {
        RandomAccessFile(file, "r").use { raf ->
            // Read whole into memory outside the heap, not mapped: a mapping holds the file until it is collected
            // (Windows then refuses to write it), and every page is read anyway.
            val size = raf.length()
            require(size <= Int.MAX_VALUE) { "a flat file of $size bytes" }
            val buf = ByteBuffer.allocateDirect(size.toInt())
            val channel: FileChannel = raf.channel
            while (buf.hasRemaining()) if (channel.read(buf) < 0) return null
            buf.flip()
            if (buf.getInt() != FLAT_MAGIC || buf.getInt() != FLAT_SCHEMA) return null
            val keyLength = buf.getShort().toInt() and 0xFFFF
            val keyBytes = ByteArray(keyLength).also { buf.get(it) }
            if (String(keyBytes, Charsets.UTF_8) != key) return null
            val start = buf.position()
            val end = buf.limit() - 12
            if (end < start || buf.getInt(end) != end - start) return null
            val crc = CRC32()
            crc.update(buf.duplicate().apply { position(start); limit(end) })
            if (crc.value != buf.getLong(end + 4)) return null
            buf.limit(end)
            readPayload(buf)
        }
    }.getOrNull()
}

private fun writePayload(o: DataOutputStream, sh: VectorShared) {
    // Every outline once, by identity: a region by reference holds its coverage's own arrays.
    val numbers = IdentityHashMap<IntArray, Int>()
    val pool = ArrayList<IntArray>()
    fun number(a: IntArray): Int = numbers.getOrPut(a) { pool.add(a); pool.size - 1 }
    val masterNumbers = sh.masters.map { m -> IntArray(m.size) { number(m[it]) } }
    val shapeNumbers = sh.shapes.map { s ->
        IntArray(s.cov.size) { number(s.cov[it]) } to s.regions.map { r -> IntArray(r.outlines.size) { number(r.outlines[it]) } }
    }
    o.writeInt(pool.size)
    for (a in pool) o.writeInt(a.size)
    for (a in pool) for (v in a) o.writeInt(v)
    o.writeInt(masterNumbers.size)
    for (m in masterNumbers) o.writeIntArray(m)
    o.writeInt(sh.shapes.size)
    sh.shapes.forEachIndexed { i, s ->
        val (cov, regions) = shapeNumbers[i]
        o.writeIntArray(cov)
        o.writeInt(s.regions.size)
        s.regions.forEachIndexed { j, r ->
            o.writeInt(r.colour)
            o.writeBoolean(r.byRef)
            o.writeIntArray(regions[j])
            val mask = r.mask
            if (mask == null) o.writeInt(-1) else {
                o.writeInt(mask.size)
                for (b in mask) o.writeBoolean(b)
            }
        }
    }
    o.writeInt(sh.fe.size)
    for (f in sh.fe) { o.writeLong(f.x0); o.writeLong(f.y0); o.writeLong(f.x1); o.writeLong(f.y1); o.writeLong(f.fy) }
    val d = sh.dict
    o.writeLong(d.head.w)
    o.writeLong(d.head.h)
    o.writeInt(d.head.paints.size)
    for (p in d.head.paints) { o.writeInt(p.grey); o.writeInt(p.r); o.writeInt(p.g); o.writeInt(p.b) }
    o.writeInt(d.shapes.size)
    for (s in d.shapes) o.writeRects(s)
    o.writeInt(d.clips.size)
    for (cs in d.clips) {
        o.writeInt(cs.size)
        for (c in cs) { o.writeInt(c.shape); o.writeLong(c.dx); o.writeLong(c.dy) }
    }
    o.writeInt(d.lines.size)
    for ((ln, v) in d.lines) {
        o.writeLong(ln)
        o.writeInt(v.size)
        for (x in v) o.writeLong(x)
    }
    o.writeOps(d.frame)
    o.writeIntArray(d.priors)
}

private fun readPayload(b: ByteBuffer): VectorShared {
    val n = b.getInt()
    val lengths = IntArray(n)
    b.asIntBuffer().get(lengths)
    b.position(b.position() + 4 * n)
    val ints = b.asIntBuffer()
    var total = 0L
    val pool = Array(n) { i -> IntArray(lengths[i]).also { ints.get(it); total += it.size } }
    b.position(b.position() + (4 * total).toInt())
    val masters = List(b.getInt()) { b.getIntArray().let { idx -> Array(idx.size) { pool[idx[it]] } } }
    val shapes = List(b.getInt()) {
        val cov = b.getIntArray().let { idx -> Array(idx.size) { pool[idx[it]] } }
        val regions = Array(b.getInt()) {
            val colour = b.getInt()
            val byRef = b.get().toInt() != 0
            val outlines = b.getIntArray().let { idx -> Array(idx.size) { pool[idx[it]] } }
            val maskSize = b.getInt()
            val mask = if (maskSize < 0) null else BooleanArray(maskSize) { b.get().toInt() != 0 }
            VectorRegion(colour, byRef, outlines, mask)
        }
        VectorShape(cov, regions)
    }
    val fe = List(b.getInt()) { VFe(b.getLong(), b.getLong(), b.getLong(), b.getLong(), b.getLong()) }
    val head = VHead(b.getLong(), b.getLong(), List(b.getInt()) { VPaint(b.getInt(), b.getInt(), b.getInt(), b.getInt()) })
    val dictShapes = List(b.getInt()) { b.getRects() }
    val clips = List(b.getInt()) { List(b.getInt()) { VClipRef(b.getInt(), b.getLong(), b.getLong()) } }
    val lines = List(b.getInt()) { b.getLong() to LongArray(b.getInt()) { b.getLong() } }
    val frame = b.getOps()
    val priors = b.getIntArray()
    require(!b.hasRemaining()) { "${b.remaining()} bytes past the dictionary" }
    return VectorShared(masters, shapes, fe, VDict(head, dictShapes, clips, lines, frame, priors))
}

private fun DataOutputStream.writeIntArray(a: IntArray) {
    writeInt(a.size)
    for (v in a) writeInt(v)
}

private fun ByteBuffer.getIntArray(): IntArray {
    val a = IntArray(getInt())
    asIntBuffer().get(a)
    position(position() + 4 * a.size)
    return a
}

private fun DataOutputStream.writeRects(rs: List<VRect>) {
    writeInt(rs.size)
    for (r in rs) { writeLong(r.x); writeLong(r.y); writeLong(r.w); writeLong(r.h) }
}

private fun ByteBuffer.getRects(): List<VRect> = List(getInt()) { VRect(getLong(), getLong(), getLong(), getLong()) }

private fun DataOutputStream.writeOps(ops: List<VOp>) {
    writeInt(ops.size)
    for (op in ops) when (op) {
        is VDraw -> {
            writeInt(1)
            writeLong(op.idx); writeLong(op.paint); writeLong(op.ox); writeLong(op.oy); writeLong(op.w); writeLong(op.h)
            val m = op.m
            writeBoolean(m != null)
            if (m != null) { writeLong(m.a); writeLong(m.b); writeLong(m.c); writeLong(m.d) }
            writeLong(op.tx); writeLong(op.ty)
            writeInt(op.kind)
            writeUTF(op.id)
            writeInt(op.moves.size)
            for (mv in op.moves) {
                writeLong(mv.dx); writeLong(mv.dy)
                writeInt(mv.pieces.size)
                for (pc in mv.pieces) {
                    writeInt(pc.size)
                    for (k in pc) writeLong(k)
                }
            }
            val clip = op.clip
            writeBoolean(clip != null)
            if (clip != null) writeRects(clip)
        }
        is VClear -> {
            writeInt(2)
            writeRects(op.rects)
        }
        is VLine -> {
            writeInt(3)
            writeLong(op.ln); writeLong(op.x0); writeLong(op.y0); writeLong(op.w); writeLong(op.h); writeLong(op.shift)
            writeOps(op.ops)
        }
    }
}

private fun ByteBuffer.getUtf(): String {
    val bytes = ByteArray(getShort().toInt() and 0xFFFF).also { get(it) }
    // writeUTF's modified UTF-8 equals UTF-8 for the ids (Latin-1 bytes, no NUL).
    return String(bytes, Charsets.UTF_8)
}

private fun ByteBuffer.getOps(): List<VOp> = List(getInt()) {
    when (val tag = getInt()) {
        1 -> {
            val idx = getLong(); val paint = getLong(); val ox = getLong(); val oy = getLong(); val w = getLong(); val h = getLong()
            val m = if (get().toInt() != 0) VMat(getLong(), getLong(), getLong(), getLong()) else null
            val tx = getLong(); val ty = getLong()
            val kind = getInt()
            val id = getUtf()
            val moves = List(getInt()) { VMove(getLong(), getLong(), List(getInt()) { List(getInt()) { getLong() } }) }
            val clip = if (get().toInt() != 0) getRects() else null
            VDraw(idx, paint, ox, oy, w, h, m, tx, ty, kind, id, moves, clip)
        }
        2 -> VClear(getRects())
        3 -> VLine(getLong(), getLong(), getLong(), getLong(), getLong(), getLong(), getOps())
        else -> error("op tag $tag")
    }
}
