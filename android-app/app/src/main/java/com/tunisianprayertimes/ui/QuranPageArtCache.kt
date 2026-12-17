package com.tunisianprayertimes.ui

import android.content.Context
import java.util.concurrent.ConcurrentHashMap

/** A test's own pages, by asset path, drawn in place of the vector book's. Always empty in the app. */
internal val QuranTestPages = ConcurrentHashMap<String, QuranPageArt>()

/**
 * Memory only: the last page can be drawn in the first frame of a return to the Quran tab. [frameless]: the vector page
 * without its frame ([loadQuranVectorPage]).
 */
internal fun cachedQuranPageArt(assetPath: String, frameless: Boolean = false): QuranPageArt? =
    QuranTestPages[assetPath] ?: cachedQuranVectorPage(assetPath, frameless)

/**
 * IO thread. The page drawn from the vector book; null while this install does not have the whole book (the page waits
 * for its pack). [frameless]: the vector page without its frame.
 */
internal fun loadQuranPageArt(context: Context, assetPath: String, frameless: Boolean = false): QuranPageArt? =
    QuranTestPages[assetPath] ?: loadQuranVectorPage(context, assetPath, frameless)
