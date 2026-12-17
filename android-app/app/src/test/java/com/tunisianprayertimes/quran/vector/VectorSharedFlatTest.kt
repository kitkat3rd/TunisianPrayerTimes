package com.tunisianprayertimes.quran.vector

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.zip.ZipFile

/**
 * The decoded shared file saved flat and read back (VectorSharedFlat) equals the decoded one, number for number; a file
 * of another key, or with one byte changed, reads as missing. On the book's own shared.mv3s, from the pack built in
 * this checkout (QURAN_VECTOR_ZIP to name another); skipped where there is none.
 */
class VectorSharedFlatTest {
    private val zip: File? = System.getenv("QURAN_VECTOR_ZIP")?.let(::File)
        ?: File("../quran-assets/build").listFiles { f -> f.name.startsWith("quran_vector-") && f.name.endsWith(".zip") }
            ?.maxByOrNull { it.lastModified() }

    private fun shared(): ByteArray? = zip?.takeIf { it.isFile }?.let { z ->
        ZipFile(z).use { f -> f.getEntry("quran/vector/shared.mv3s")?.let { e -> f.getInputStream(e).readBytes() } }
    }

    @Test
    fun readsBackWhatItWrote() {
        val bytes = shared()
        assumeTrue("no vector pack in quran-assets/build", bytes != null)
        val decoded = readVectorShared(bytes!!)
        val file = File.createTempFile("shared", ".flat").apply { deleteOnExit() }
        writeVectorSharedFlat(decoded, "key-1", file)
        val kept = readVectorSharedFlat(file, "key-1")
        assertNotNull(kept)
        val read = kept!!

        assertEquals(decoded.masters.size, read.masters.size)
        decoded.masters.zip(read.masters).forEach { (a, b) -> assertOutlines(a, b) }
        assertEquals(decoded.shapes.size, read.shapes.size)
        decoded.shapes.zip(read.shapes).forEach { (a, b) ->
            assertOutlines(a.cov, b.cov)
            assertEquals(a.regions.size, b.regions.size)
            a.regions.zip(b.regions).forEach { (ra, rb) ->
                assertEquals(ra.colour, rb.colour)
                assertEquals(ra.byRef, rb.byRef)
                assertOutlines(ra.outlines, rb.outlines)
                assertEquals(ra.mask?.toList(), rb.mask?.toList())
                // A region by reference keeps its coverage's own arrays, as decoded.
                ra.outlines.forEachIndexed { i, o ->
                    val k = a.cov.indexOfFirst { it === o }
                    if (k >= 0) assertSame(b.cov[k], rb.outlines[i])
                }
            }
        }
        assertEquals(decoded.fe.size, read.fe.size)
        decoded.fe.zip(read.fe).forEach { (a, b) ->
            assertEquals(listOf(a.x0, a.y0, a.x1, a.y1, a.fy), listOf(b.x0, b.y0, b.x1, b.y1, b.fy))
        }
        val da = decoded.dict
        val db = read.dict
        assertEquals(da.head, db.head)
        assertEquals(da.shapes, db.shapes)
        assertEquals(da.clips.map { cs -> cs.map { Triple(it.shape, it.dx, it.dy) } }, db.clips.map { cs -> cs.map { Triple(it.shape, it.dx, it.dy) } })
        assertEquals(da.lines.map { it.first to it.second.toList() }, db.lines.map { it.first to it.second.toList() })
        assertEquals(da.frame, db.frame)
        assertArrayEquals(da.priors, db.priors)
    }

    @Test
    fun anotherKeyOrADamagedFileReadsAsMissing() {
        val bytes = shared()
        assumeTrue("no vector pack in quran-assets/build", bytes != null)
        val decoded = readVectorShared(bytes!!)
        val file = File.createTempFile("shared", ".flat").apply { deleteOnExit() }
        writeVectorSharedFlat(decoded, "key-1", file)
        assertNull(readVectorSharedFlat(file, "key-2"))
        val damaged = file.readBytes().also { it[it.size / 2] = (it[it.size / 2].toInt() xor 1).toByte() }
        file.writeBytes(damaged)
        assertNull(readVectorSharedFlat(file, "key-1"))
        file.writeBytes(damaged.copyOf(damaged.size - 5))
        assertNull(readVectorSharedFlat(file, "key-1"))
    }

    private fun assertOutlines(a: Array<IntArray>, b: Array<IntArray>) {
        assertEquals(a.size, b.size)
        a.zip(b).forEach { (x, y) -> assertArrayEquals(x, y) }
    }
}
