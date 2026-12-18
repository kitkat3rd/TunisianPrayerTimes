package com.tunisianprayertimes.ui

import android.os.SystemClock
import android.util.Log
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Marks of the Quran tab's opening: from the request (a launch on the tab, a tap on it) to the front page shown in
 * each form, with counters of the work done meanwhile (D:\MushafVectorBook\app_vector\quran_open_1213\DESIGN.md, stage
 * 0). Logged under [Tag] only when asked, `adb shell setprop log.tag.QuranOpen DEBUG`, as the vector pages' timings are
 * ([quranVectorTimed]): a build timed as a release logs them too. Any thread.
 */
internal object QuranOpenTrace {
    const val Tag = "QuranOpen"

    fun on(): Boolean = Log.isLoggable(Tag, Log.DEBUG)

    @Volatile private var start = SystemClock.elapsedRealtime()
    @Volatile private var opening = 0
    private val counts = ConcurrentHashMap<String, AtomicInteger>()
    /** The forms already shown in this opening: each is marked once. */
    private val shownForms = ConcurrentHashMap.newKeySet<String>()

    /** A new opening, asked by [source] ("launch", "new intent", "tab"): the times that follow count from here. */
    fun request(source: String) {
        if (!on()) return
        start = SystemClock.elapsedRealtime()
        opening++
        counts.clear()
        shownForms.clear()
        // How long the process had been running: at a cold start, its own start before the activity's.
        log("request $source (process up ${start - android.os.Process.getStartElapsedRealtime()} ms)")
    }

    fun mark(what: String) {
        if (on()) log(what)
    }

    fun count(what: String) {
        if (on()) counts.getOrPut(what) { AtomicInteger() }.incrementAndGet()
    }

    /**
     * The front page is on screen in [form] ("printed", "frameless", "rows": all the rows in view drawn), page [page]:
     * marked the first time a form shows in an opening, with the counters so far.
     */
    fun shown(form: String, page: String) {
        if (!on()) return
        // Every time a page comes in front with its face (a page turned to, swiped to): "face".
        log("face $form $page")
        if (!shownForms.add(form)) return
        log("shown $form $page; " + counts.entries.sortedBy { it.key }.joinToString { "${it.key} ${it.value}" })
    }

    private fun log(what: String) {
        Log.d(Tag, "#$opening ${SystemClock.elapsedRealtime() - start} ms $what")
    }
}
