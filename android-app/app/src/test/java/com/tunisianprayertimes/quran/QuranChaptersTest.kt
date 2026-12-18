package com.tunisianprayertimes.quran

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.zip.ZipFile

/**
 * What the reader's header names a page by before the whole text is read (13 Dec 2026): the chapters read from the head
 * of index.json, and the first numbered verse of each page from the vector book's places, are the catalog's.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class QuranChaptersTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test
    fun theChaptersReadFromTheHeadOfTheIndexAreTheCatalogs() {
        assertEquals(QuranRepository.load(context).surahs, QuranRepository.readChapters(context))
    }

    /**
     * What the header and the covers need of a page before the whole text is read: its numbered verses, in order (the
     * first names the page), and where each ends.
     */
    @Test
    fun thePlacesListEachPagesNumberedVersesAsTheCatalogDoes() {
        val places = QuranPlacesPageVerses(bookPlaces())
        val catalog = QuranRepository.load(context)
        val text = QuranCatalogPageVerses(catalog)
        assertEquals(603, catalog.pages.size)
        for (page in 1..catalog.pages.size) {
            assertEquals("page $page", text.numbered(page), places.numbered(page))
            assertEquals("page $page ends", text.numbered(page).filter { text.endsOn(page, it) },
                places.numbered(page).filter { places.endsOn(page, it) })
        }
    }

    /** The book's own places, from the pack built in this checkout; skipped where there is none. */
    private fun bookPlaces(): QuranHighlights {
        val zip = File("../quran-assets/build").listFiles { f -> f.name.startsWith("quran_vector-") && f.name.endsWith(".zip") }
            ?.maxByOrNull { it.lastModified() }
        assumeTrue("no vector pack in quran-assets/build", zip != null)
        return ZipFile(zip!!).use { f ->
            val bin = f.getInputStream(f.getEntry("quran/vector/highlights.bin")).readBytes()
            val headings = f.getInputStream(f.getEntry("quran/vector/headings.json")).bufferedReader().readText()
            QuranHighlightRepository.parseBinary(bin, headings, vector = true)
        }
    }
}
