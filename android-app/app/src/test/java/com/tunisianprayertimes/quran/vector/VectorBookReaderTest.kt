package com.tunisianprayertimes.quran.vector

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import kotlin.math.abs

/**
 * MVP2's page body (vector_export_rs FORMAT_MVP2.md; vector_mvp3_rs src/mvp3.rs put_shapes and src/ops.rs put_ops),
 * written from what the reader read. The PC tool's fingerprints of the book (its `bodies5` command) are of these bytes.
 */
internal object Mvp2Body {
    private const val HEAD = 0
    private const val XY = 1
    private const val ALONG = 2
    private const val MISS = 3

    private fun varint(b: ByteArrayOutputStream, v0: Long) {
        var v = v0
        while (java.lang.Long.compareUnsigned(v, 0x80) >= 0) {
            b.write(((v and 0x7F) or 0x80).toInt())
            v = v ushr 7
        }
        b.write(v.toInt())
    }

    private fun sv(b: ByteArrayOutputStream, v: Long) = varint(b, (v shl 1) xor (v shr 63))

    private fun contours(s: Array<ByteArrayOutputStream>, cs: Array<IntArray>, prev: LongArray) {
        varint(s[HEAD], cs.size.toLong())
        for (pts in cs) {
            val n = pts.size / 2
            varint(s[HEAD], (maxOf(n - 1, 0) / 3).toLong())
            for (i in 0 until n) {
                val px = pts[2 * i].toLong()
                val py = pts[2 * i + 1].toLong()
                if (i >= 4 && i % 3 == 1 && (pts[2 * i - 2] != pts[2 * i - 4] || pts[2 * i - 1] != pts[2 * i - 3])) {
                    val jx = pts[2 * i - 2].toLong()
                    val jy = pts[2 * i - 1].toLong()
                    val dx = jx - pts[2 * i - 4]
                    val dy = jy - pts[2 * i - 3]
                    val ex = px - jx
                    val ey = py - jy
                    if (abs(dx) >= abs(dy)) {
                        sv(s[ALONG], ex)
                        sv(s[MISS], ey - divRound(ex * dy, dx))
                    } else {
                        sv(s[ALONG], ey)
                        sv(s[MISS], ex - divRound(ey * dx, dy))
                    }
                } else {
                    sv(s[XY], px - prev[0])
                    sv(s[XY], py - prev[1])
                }
                prev[0] = px
                prev[1] = py
            }
        }
    }

    /** The drawings block: the count, the four streams' lengths, the streams (regions by reference written out). */
    fun shapes(shapes: List<VectorShape>): ByteArray {
        val s = Array(4) { ByteArrayOutputStream() }
        for (sh in shapes) {
            val prev = LongArray(2)
            contours(s, sh.cov, prev)
            varint(s[HEAD], sh.regions.size.toLong())
            for (r in sh.regions) {
                s[HEAD].write(r.colour and 0x7F)
                contours(s, r.outlines, prev)
            }
        }
        val b = ByteArrayOutputStream()
        varint(b, shapes.size.toLong())
        for (v in s) varint(b, v.size().toLong())
        for (v in s) b.write(v.toByteArray())
        return b.toByteArray()
    }

    private fun rects(b: ByteArrayOutputStream, rs: List<VRect>) {
        varint(b, rs.size.toLong())
        var x = 0L
        var y = 0L
        for (r in rs) {
            sv(b, r.x - x)
            sv(b, r.y - y)
            varint(b, r.w)
            varint(b, r.h)
            x = r.x
            y = r.y
        }
    }

    private fun ops(b: ByteArrayOutputStream, ops: List<VOp>) {
        varint(b, ops.size.toLong())
        for (op in ops) {
            when (op) {
                is VDraw -> {
                    b.write(1)
                    varint(b, op.idx)
                    varint(b, op.paint)
                    sv(b, op.ox)
                    sv(b, op.oy)
                    varint(b, op.w)
                    varint(b, op.h)
                    val m = op.m
                    if (m == null) {
                        b.write(0)
                    } else {
                        b.write(1)
                        sv(b, m.a)
                        sv(b, m.b)
                        sv(b, m.c)
                        sv(b, m.d)
                    }
                    sv(b, op.tx)
                    sv(b, op.ty)
                    b.write(op.kind)
                    val id = op.id.toByteArray(Charsets.ISO_8859_1)
                    varint(b, id.size.toLong())
                    b.write(id)
                    varint(b, op.moves.size.toLong())
                    for (mv in op.moves) {
                        sv(b, mv.dx)
                        sv(b, mv.dy)
                        varint(b, mv.pieces.size.toLong())
                        for (p in mv.pieces) {
                            varint(b, p.size.toLong())
                            var last = 0L
                            for (k in p) {
                                varint(b, k - last)
                                last = k
                            }
                        }
                    }
                    val clip = op.clip
                    if (clip == null) {
                        b.write(0)
                    } else {
                        b.write(1)
                        rects(b, clip)
                    }
                }
                is VClear -> {
                    b.write(2)
                    rects(b, op.rects)
                }
                is VLine -> {
                    b.write(3)
                    varint(b, op.ln)
                    sv(b, op.x0)
                    sv(b, op.y0)
                    varint(b, op.w)
                    varint(b, op.h)
                    sv(b, op.shift)
                    ops(b, op.ops)
                }
            }
        }
    }

    /** A page's MVP2 body: its head (w, h, the paints), its drawings, its ops. */
    fun page(p: VectorPage): ByteArray {
        val b = ByteArrayOutputStream()
        varint(b, p.head.w)
        varint(b, p.head.h)
        varint(b, p.head.paints.size.toLong())
        for (q in p.head.paints) {
            b.write(q.grey)
            b.write(q.r)
            b.write(q.g)
            b.write(q.b)
        }
        b.write(shapes(p.shapes))
        ops(b, p.ops)
        return b.toByteArray()
    }
}

/**
 * The reader against the PC tool: every page of the book reads back to the same MVP2 body, byte for byte, as the tool
 * reads it (`vector_mvp3 bodies5`). A local check: it runs where the book and the fingerprints are (QURAN_VECTOR_BOOK,
 * QURAN_VECTOR_BODIES, else the PC's folders), and is skipped elsewhere.
 */
class VectorBookReaderTest {
    private val book = File(System.getenv("QURAN_VECTOR_BOOK") ?: "D:\\MushafVectorBook\\size_work\\vexport_1203\\mvp3_1203\\book\\out_book_T3_v5")
    private val bodies = File(System.getenv("QURAN_VECTOR_BODIES") ?: "D:\\MushafVectorBook\\app_vector\\check\\book_v5_bodies.tsv")

    private fun sha(b: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }

    @Test
    fun everyPageReadsBackAsThePcToolReadsIt() {
        assumeTrue("no vector book at $book", book.isDirectory && bodies.isFile)
        val rows = bodies.readLines().filter { it.isNotBlank() }.map { it.split('\t') }
        assertEquals("shared.mv3s", rows[0][0])
        val t0 = System.nanoTime()
        val sh = readVectorShared(File(book, "shared.mv3s").readBytes())
        val sharedMs = (System.nanoTime() - t0) / 1e6
        assertEquals(rows[0][3].toInt(), sh.shapes.size)
        assertEquals(rows[0][4].toInt(), sh.dict.frame.size)
        assertEquals("the shared drawings", rows[0][1], sha(Mvp2Body.shapes(sh.shapes)))

        val out = File("build/vector-check")
        val bad = ArrayList<String>()
        var total = 0L
        var worst = 0L
        var worstName = ""
        for (row in rows.drop(1)) {
            val name = row[0]
            val f = File(book, name).readBytes()
            val t = System.nanoTime()
            val page = try {
                readVectorPage(f, sh)
            } catch (e: Exception) {
                bad += "$name: ${e.message}"
                continue
            }
            val dt = System.nanoTime() - t
            total += dt
            if (dt > worst) {
                worst = dt
                worstName = name
            }
            val body = Mvp2Body.page(page)
            if (sha(body) != row[1] || page.shapes.size != row[3].toInt() || page.ops.size != row[4].toInt()) {
                bad += "$name: ${body.size} bytes (the tool: ${row[2]}), ${page.shapes.size} drawings (${row[3]}), ${page.ops.size} ops (${row[4]})"
                if (bad.size <= 5) {
                    out.mkdirs()
                    File(out, name.removeSuffix(".mvp3") + ".body").writeBytes(body)
                }
            }
        }
        val n = rows.size - 1
        println(
            "vector book: $n pages; the shared file read in %.0f ms; a page %.1f ms on average, %.1f ms the longest ($worstName)"
                .format(sharedMs, total / 1e6 / maxOf(n - bad.size, 1), worst / 1e6),
        )
        assertTrue("${bad.size} pages differ:\n" + bad.take(20).joinToString("\n"), bad.isEmpty())
        assertEquals(603, n)
    }
}
