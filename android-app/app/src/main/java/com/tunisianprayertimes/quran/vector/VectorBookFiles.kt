package com.tunisianprayertimes.quran.vector

import android.content.Context
import com.tunisianprayertimes.quran.assets.QuranAssetSource
import com.tunisianprayertimes.quran.assets.QuranAssets
import java.util.Locale

/**
 * The vector book's files (VECTOR_BOOK_APP_PLAN_2026-12-03.md): quran/vector/shared.mv3s, the drawings every page shares;
 * pages/page_NNN.mvp3, one a page, named after the page's scan; and the verses' places on its pages (highlights.bin, the
 * places stage's highlights.json in MQP1, and headings.json; made by vector_mvp3 places, in the frame of the vector
 * page). The book is used whole or not at all: a page drawn from vectors and a page drawn from its scan place their
 * verses differently, and the app reads one set of places.
 */
internal object QuranVectorFiles {
    const val Folder = "quran/vector"
    const val Shared = "$Folder/shared.mv3s"

    /** The verses' places, MQP1 (QuranHighlightRepository.parseBinary). */
    const val Places = "$Folder/highlights.bin"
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

    /**
     * Whether this install has the whole book: its shared file and its places. Not every page's file one by one (13 Dec
     * 2026: 603 looks, half a second in a debug build, at each opening): a pack is installed whole, each file checked
     * against its SHA-256 before its folder takes its name (QuranPackInstaller), and a page's file found missing later
     * drops the pack, which is then downloaded again (QuranAssets.resolve). IO thread.
     */
    fun complete(context: Context): Boolean {
        val t0 = android.os.SystemClock.elapsedRealtime()
        val shared = QuranAssets.resolve(context, Shared) ?: return false
        checked?.let { (source, whole) -> if (source == shared) return whole }
        val whole = QuranAssets.resolve(context, Places) != null && QuranAssets.resolve(context, Headings) != null
        checked = shared to whole
        com.tunisianprayertimes.ui.QuranOpenTrace.mark("book check in ${android.os.SystemClock.elapsedRealtime() - t0} ms")
        return whole
    }

    /**
     * [complete]'s last answer in this process, without looking at a file; null before the first look. The reader's
     * first frame takes it (13 Dec 2026: it started each visit as if the book were missing, the page with its frame and
     * no size button first), then looks again.
     */
    fun lastKnown(): Boolean? = checked?.second
}
