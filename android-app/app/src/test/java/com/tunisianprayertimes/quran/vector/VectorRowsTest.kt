package com.tunisianprayertimes.quran.vector

import android.app.Application
import com.tunisianprayertimes.quran.QuranHighlightRepository
import com.tunisianprayertimes.quran.QuranUnitKind
import com.tunisianprayertimes.quran.QuranVerseReference
import com.tunisianprayertimes.quran.quranReflow
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * The vector pages' units for the rows of large text ([vectorRowsPage]), on the book and its places: every word drawn
 * on a line is in one unit, every unit of the text has its verse, every verse of the page has its words, every number its
 * rosette, every heading its unit, and the rows place every unit once. A sample of pages; the whole book with
 * QURAN_VECTOR_ROWS_ALL set. A local check, skipped where the book is not.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class VectorRowsTest {
    private val book = File(System.getenv("QURAN_VECTOR_BOOK") ?: "D:\\MushafVectorBook\\size_work\\vexport_1203\\mvp3_1203\\book\\out_book_T3_v5")
    private val places = File(System.getenv("QURAN_VECTOR_PLACES") ?: "D:\\MushafVectorBook\\app_vector\\places_1204")

    @Test
    fun everyWordVerseNumberAndHeadingInTheRows() {
        assumeTrue(File(book, "shared.mv3s").isFile && File(places, "highlights.json").isFile)
        val shared = readVectorShared(File(book, "shared.mv3s").readBytes())
        val art = VectorBookArt(shared)
        val highlights = QuranHighlightRepository.parse(
            File(places, "highlights.json").readText(), File(places, "headings.json").readText(), vector = true,
        )
        val numbers = if (System.getenv("QURAN_VECTOR_ROWS_ALL") != null) (1..603).toList()
            else listOf(1, 2, 3, 50, 106, 187, 255, 311, 377, 502, 553, 603)
        val faults = mutableListOf<String>()
        var units = 0
        for (n in numbers) {
            // The book's files are named after the scans: page n is p(n+1).
            val page = readVectorPage(File(book, "p%03d.mvp3".format(n + 1)).readBytes(), shared)
            val rows = vectorRowsPage(VectorPainter(art, page), highlights, n)
            units += rows.units.size
            val words = page.ops.filterIsInstance<VLine>().flatMap { l -> l.ops.filterIsInstance<VDraw>().filter { it.kind == 2 }.map { it.id } }.toSet()
            val text = rows.units.filter { it.kind == QuranUnitKind.Word || it.kind == QuranUnitKind.Sajda }
            val counts = text.groupingBy { it.id }.eachCount()
            (words - counts.keys).takeIf { it.isNotEmpty() }?.let { faults += "page $n: words in no unit: ${it.take(5)}" }
            counts.filter { it.value > 1 }.keys.takeIf { it.isNotEmpty() }?.let { faults += "page $n: words in two units: ${it.take(5)}" }
            rows.units.filter { it.kind in listOf(QuranUnitKind.Word, QuranUnitKind.Rosette, QuranUnitKind.Sajda) && it.ayah == 0 }
                .takeIf { it.isNotEmpty() }?.let { u -> faults += "page $n: ${u.size} units without a verse: ${u.take(5).map { it.id }}" }
            val verses = highlights.versesOn(n).keys
            val withWords = text.filter { it.kind == QuranUnitKind.Word }.map { QuranVerseReference(it.surah, it.ayah) }.toSet()
            (verses - withWords).takeIf { it.isNotEmpty() }?.let { faults += "page $n: verses without words: $it" }
            (withWords - verses).takeIf { it.isNotEmpty() }?.let { faults += "page $n: words of verses not on the page: $it" }
            val rosettes = rows.units.filter { it.kind == QuranUnitKind.Rosette }.groupingBy { QuranVerseReference(it.surah, it.ayah) }.eachCount()
            for (v in verses.filter { highlights.numberBox(n, it) != null }) {
                if (rosettes[v] != 1) faults += "page $n: verse $v has ${rosettes[v] ?: 0} rosettes"
            }
            val headings = rows.units.filter { it.kind == QuranUnitKind.Heading }.map { it.surah }.toSet()
            (highlights.headingsOn(n) - headings).takeIf { it.isNotEmpty() }?.let { faults += "page $n: headings without a unit: $it" }
            val placed = quranReflow(rows, rows.width / 2.4f).rows.flatMap { r -> r.placed.map { it.unit } }
            val drawn = rows.units.indices.filter { rows.units[it].drawn }
            if (placed.sorted() != drawn) faults += "page $n: rows place ${placed.size} units of ${drawn.size}"
        }
        println("vector rows: ${numbers.size} pages, $units units, ${faults.size} faults")
        faults.take(40).forEach(::println)
        assertTrue(faults.take(10).joinToString("\n"), faults.isEmpty())
    }
}
