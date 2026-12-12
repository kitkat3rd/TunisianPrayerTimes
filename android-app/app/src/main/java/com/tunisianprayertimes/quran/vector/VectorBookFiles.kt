package com.tunisianprayertimes.quran.vector

import android.content.Context
import com.tunisianprayertimes.quran.assets.QuranAssetSource
import com.tunisianprayertimes.quran.assets.QuranAssets
import java.util.Locale

/**
 * The vector book's files (VECTOR_BOOK_APP_PLAN_2026-12-03.md): quran/vector/shared.mv3s, the drawings every page shares;
 * pages/page_NNN.mvp3, one a page, named after the page's scan; and the verses' places on its pages (highlights.json,
 * headings.json, made by vector_mvp3 places, in the frame of the vector page). The book is used whole or not at all: a
 * page drawn from vectors and a page drawn from its scan place their verses differently, and the app reads one set of
 * places.
 */
internal object QuranVectorFiles {
    const val Folder = "quran/vector"
    const val Shared = "$Folder/shared.mv3s"
    const val Places = "$Folder/highlights.json"
    const val Headings = "$Folder/headings.json"

    /**
     * What the print has in the outer margin, beside its line: each eighth's stack, the sajda signs, the reading notes
     * (QuranMargins). Not part of [complete]: a book without it is drawn without its margin.
     */
    const val Margins = "$Folder/margins.bin"

    /** The book's pages: 1 to 603, as the scans number them. */
    const val Pages = 603

    fun page(number: Int): String = String.format(Locale.ROOT, "$Folder/pages/page_%03d.mvp3", number)

    /** The answer for the shared file last looked at: a book downloaded again is looked at again. */
    @Volatile private var checked: Pair<QuranAssetSource, Boolean>? = null

    /** Whether this install has the whole book: its shared file, its places and every page's file. IO thread. */
    fun complete(context: Context): Boolean {
        val shared = QuranAssets.resolve(context, Shared) ?: return false
        checked?.let { (source, whole) -> if (source == shared) return whole }
        val whole = QuranAssets.resolve(context, Places) != null && QuranAssets.resolve(context, Headings) != null &&
            (1..Pages).all { QuranAssets.resolve(context, page(it)) != null }
        checked = shared to whole
        return whole
    }
}
