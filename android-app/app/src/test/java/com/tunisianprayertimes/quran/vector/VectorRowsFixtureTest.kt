package com.tunisianprayertimes.quran.vector

import android.app.Application
import com.tunisianprayertimes.quran.QuranHighlightRepository
import com.tunisianprayertimes.quran.QuranRowsFixture
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * The rows' tests read page 603 from a fixture (QuranRowsFixture): it must be the page as vectorRowsPage makes it from
 * the book quran_vector carries. A local check, skipped where the book is not (QURAN_VECTOR_ASSETS, else the PC's
 * folder). The page as made now is written to build/quran-rows, to put in the fixture's place when the rows change.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class VectorRowsFixtureTest {
    private val folder = File(System.getenv("QURAN_VECTOR_ASSETS") ?: "D:\\MushafVectorBook\\app_vector\\whole_book_assets\\quran\\vector")

    @Test
    fun theFixtureIsPage603AsTheBookMakesIt() {
        assumeTrue("no vector book at $folder", File(folder, "shared.mv3s").isFile)
        val shared = readVectorShared(File(folder, "shared.mv3s").readBytes())
        // A pack's places: MQP1 since 12 Dec 2026, JSON before.
        val headings = File(folder, "headings.json").readText()
        val places = File(folder, "highlights.bin").takeIf { it.isFile }
            ?.let { QuranHighlightRepository.parseBinary(it.readBytes(), headings, vector = true) }
            ?: QuranHighlightRepository.parse(File(folder, "highlights.json").readText(), headings, vector = true)
        val page = readVectorPage(File(folder, "pages/page_603.mvp3").readBytes(), shared)
        val made = QuranRowsFixture.write(vectorRowsPage(VectorPainter(VectorBookArt(shared), page), places, 603))
        File("build/quran-rows/page_603.tsv").apply { parentFile?.mkdirs() }.writeText(made)
        val fixture = javaClass.classLoader?.getResourceAsStream(QuranRowsFixture.RESOURCE)?.use { it.readBytes().decodeToString() }
        assertEquals("the fixture differs from the page made now (build/quran-rows/page_603.tsv)", made, fixture)
    }
}
