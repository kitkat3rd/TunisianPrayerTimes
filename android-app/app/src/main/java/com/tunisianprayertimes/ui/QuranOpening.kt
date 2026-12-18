package com.tunisianprayertimes.ui

import android.content.Context
import android.content.SharedPreferences
import android.util.DisplayMetrics
import com.tunisianprayertimes.quran.QuranHighlightRepository
import com.tunisianprayertimes.quran.QuranRepository
import com.tunisianprayertimes.quran.vector.QuranVectorFiles
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * The Quran tab's opening, asked before the reader is composed (13 Dec 2026, D:\MushafVectorBook\app_vector\
 * quran_open_1213\DESIGN.md, stage 6, first part): by a launch on the tab, a new intent for it, a tap on it, or the
 * warm-up a few seconds after a launch (run again at a return after Android's memory signal, QuranMemorySignal). Off
 * the main thread it reads what the front page needs: the book's shared drawings with, beside them, the verses' places; the pages' list, the saved page's file and, read in rows, its units;
 * and beside all these the chapters and the hizbs, for the header. The reader then finds them read, and its first frames lay the page out instead of waiting for its effects to
 * start the reads one after the other. Safe to repeat: a request while one runs joins it. Where the book is not on the
 * device it does nothing.
 */
internal object QuranOpening {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var job: Job? = null

    /** The Quran tab is composed (QuranScreen): MainActivity saves it with its state, for a re-creation on the tab. */
    @Volatile var tabShown = false

    /**
     * [warmUp]: the read a few seconds after any launch, for readers only: nothing where the book is not on the device
     * (it comes at the tab's first visit), so that no Quran work runs for those who do not read in the app.
     */
    fun prefetch(context: Context, warmUp: Boolean = false) {
        if (job?.isActive == true) return
        val app = context.applicationContext
        job = scope.launch {
            // Never thrown out of here: a failure in this scope would end the process. A book that cannot be checked
            // counts as absent.
            if (warmUp && !runCatching { QuranVectorFiles.complete(app) }.getOrDefault(false)) return@launch
            // The review notebook: the reader waits for it, as the covers do (a page shows nothing it must hide).
            launch { runCatching { com.tunisianprayertimes.quran.hifz.HifzRepository.load(app) } }
            // What the header names the page by, beside the page and not before it: the chapters (the head of
            // index.json) and the hizbs.
            launch {
                runCatching { QuranRepository.loadChapters(app) }
                runCatching { com.tunisianprayertimes.quran.QuranDivisionsRepository.load(app) }
            }
            runCatching { prepare(app) }.onFailure { QuranOpenTrace.mark("opening: ${it.javaClass.simpleName} ${it.message}") }
        }
    }

    private suspend fun prepare(context: Context) = coroutineScope {
        if (!QuranVectorFiles.complete(context)) return@coroutineScope
        // The verses' places beside the shared drawings, not after them: the covers, the header and the rows wait for
        // them, the page's drawing does not.
        val placesRead = async { QuranHighlightRepository.load(context) }
        preloadQuranVectorBook(context)
        val pages = QuranRepository.loadPages(context)
        val places = placesRead.await()
        if (pages.isEmpty()) return@coroutineScope
        val prefs = context.getSharedPreferences(QuranReaderPreferences, Context.MODE_PRIVATE)
        val page = pages[prefs.getInt("last_page", 1).coerceIn(1, pages.size) - 1]
        val scale = quranTextScaleOf(context, prefs)
        val art = loadQuranPageArt(context, page.assetPath, frameless = scale == QuranFramelessScale) as? QuranPageArt.Vector
            ?: return@coroutineScope
        if (art.crop == null && scale > QuranFramelessScale && places.vector) quranVectorRows(art, places, page.number)
        // Its drawings' paths too: the first rows then draw without making them.
        art.painter.prepare()
        QuranOpenTrace.mark("opening: page ${page.number} read ahead")
    }
}

/**
 * [quranTextScale] outside composition: the reader's own size in the tab, else the phone's (its text and display sizes
 * together, as [largeText] and [quranReflowMagnification] read them).
 */
internal fun quranTextScaleOf(context: Context, prefs: SharedPreferences): Float {
    prefs.getFloat("text_scale", 0f).takeIf { it.isFinite() && it > 0f }?.let { return quranSliderTextScale(it) }
    val configuration = context.resources.configuration
    val phone = configuration.fontScale * configuration.densityDpi / DisplayMetrics.DENSITY_DEVICE_STABLE
    return if (phone > 1.3f) phone.coerceIn(1.4f, 3f) else 1f
}
