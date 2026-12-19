package com.tunisianprayertimes.ui

import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.Configuration
import com.tunisianprayertimes.quran.audio.QuranRecitationTimings

/**
 * Android's signal that it wants memory back, the app out of sight (TRIM_MEMORY_BACKGROUND, or low memory), answered
 * (13 Dec 2026; the owner: "we should respect that signal"). What can be made again goes: the pages kept for a turn back
 * and the book's drawings' paths, the excerpts' pictures, the recitations' timings, the Adhkar scenes; and, the Quran
 * tab not open, the decoded book itself. What an open Quran tab holds stays (its pages, rows, book): coming back shows
 * the page at once. Large text's kept rows answer it themselves (QuranKeptRows). Registered once a process, by the
 * first of these caches filled. The app back in front, the launch's warm-ups run again ([takeLetGo], MainScreen): a
 * tab's next opening is as fast as before the signal.
 */
internal object QuranMemorySignal {
    @Volatile private var watching = false

    /** Something was let go of, and the warm-ups have not run again since. */
    @Volatile private var letGoSince = false

    /** True once after a let-go: the caller then runs the warm-ups again. Main thread, as the signal is. */
    fun takeLetGo(): Boolean = letGoSince.also { letGoSince = false }

    fun watch(context: Context) {
        if (watching) return
        synchronized(this) {
            if (watching) return
            watching = true
        }
        context.applicationContext.registerComponentCallbacks(object : ComponentCallbacks2 {
            override fun onTrimMemory(level: Int) {
                @Suppress("DEPRECATION")
                if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) letGo()
            }

            override fun onConfigurationChanged(newConfig: Configuration) {}

            @Deprecated("Deprecated in Java")
            override fun onLowMemory() = letGo()
        })
    }

    private fun letGo() {
        trimQuranVectorPages()
        if (!QuranOpening.tabShown) dropQuranVectorBook()
        trimQuranExcerpts()
        QuranRecitationTimings.clear()
        AdhkarScenes.clear()
        letGoSince = true
        QuranOpenTrace.mark("memory: let go at Android's signal (Quran tab open: ${QuranOpening.tabShown})")
    }
}
