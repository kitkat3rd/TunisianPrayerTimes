package com.tunisianprayertimes.quran

/**
 * A page's numbered verses in the mushaf's order, and where each ends: what the reader's header and its covers need of a
 * page. The whole text ([QuranCatalog]) knows it, and so do the vector book's places, read in a fraction of the time: the
 * reader takes the places' until the text is read (13 Dec 2026: with a review point due, or in «مراجعة», the page stayed
 * under a spinner until the 2.5 MB of the text was read, after the page itself). The two agree on all 603 pages of the
 * book (QuranChaptersTest); the basmalas, never covered, are not numbered.
 */
internal interface QuranPageVerses {
    fun numbered(page: Int): List<QuranVerseReference>

    /** Whether [verse] ends on [page]: its number is there. */
    fun endsOn(page: Int, verse: QuranVerseReference): Boolean
}

internal class QuranCatalogPageVerses(private val catalog: QuranCatalog) : QuranPageVerses {
    override fun numbered(page: Int): List<QuranVerseReference> =
        catalog.versesOnPage(page).filter { it.ayah > 0 }.map { it.reference }

    override fun endsOn(page: Int, verse: QuranVerseReference): Boolean =
        catalog.verse(verse)?.pages?.lastOrNull() == page
}

/** The vector book's places only: the scan-era ones were not checked against the text. */
internal class QuranPlacesPageVerses(private val places: QuranHighlights) : QuranPageVerses {
    private val pages = java.util.concurrent.ConcurrentHashMap<Int, List<QuranVerseReference>>()

    init {
        require(places.vector) { "Only the vector book's places list a page's verses" }
    }

    override fun numbered(page: Int): List<QuranVerseReference> = pages.getOrPut(page) {
        places.versesOn(page).keys.filter { it.ayah > 0 }.sorted()
    }

    override fun endsOn(page: Int, verse: QuranVerseReference): Boolean = places.numberBox(page, verse) != null
}

/** The text's when it is read, else the vector book's places; null while neither can say. */
internal fun quranPageVerses(catalog: QuranCatalog?, places: QuranHighlights?): QuranPageVerses? =
    catalog?.let(::QuranCatalogPageVerses) ?: places?.takeIf { it.vector }?.let(::QuranPlacesPageVerses)
