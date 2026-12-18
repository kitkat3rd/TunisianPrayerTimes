package com.tunisianprayertimes.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** How long after launch the Adhkar tab's scenes are decoded. */
private const val ADHKAR_SCENES_WARM_DELAY_MS = 4_000L

/** After the Adhkar scenes: the two do not share the first seconds' processor. */
private const val QURAN_BOOK_WARM_DELAY_MS = 5_000L

@Composable
internal fun MainTabWarmUp(destination: MainDestination) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentDestination by rememberUpdatedState(destination)
    // The Adhkar tab's two scenes, decoded once the launch has settled, so its first visit shows them at once.
    LaunchedEffect(Unit) {
        delay(ADHKAR_SCENES_WARM_DELAY_MS)
        withContext(Dispatchers.IO) { runCatching { AdhkarScenes.warm(context, AdhkarScenes.cardWidthPx(context)) } }
    }
    // The vector book's shared drawings and its margin, read once the launch has settled, where this install has the
    // book (a reader's: the book comes when the Quran tab is first opened): the tab then opens on its page as soon as
    // that page is drawn (the shared file was a third of a second of the opening on a Pixel 6, more on slower phones).
    LaunchedEffect(Unit) {
        delay(QURAN_BOOK_WARM_DELAY_MS)
        // The front page too, with the verses' places, the pages' list and its rows (QuranOpening, 13 Dec 2026): the
        // tab's first visit then finds them read. Readers only: nothing where the book is not on the device.
        QuranOpening.prefetch(context, warmUp = true)
        withContext(Dispatchers.IO) {
            runCatching { loadQuranMargins(context) }
        }
    }
    // Back in front after Android asked for memory (QuranMemorySignal let go of what the two warm-ups above had read):
    // they run again, at once (the launch is long over), so a tab's next opening finds its book or its scenes read, as
    // before the signal. Not for the tab in view: it kept what it shows, and a second copy would be read beside it.
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            if (QuranMemorySignal.takeLetGo()) {
                QuranOpenTrace.mark("memory: back in front after a let-go, the warm-ups run again")
                if (!QuranOpening.tabShown) QuranOpening.prefetch(context, warmUp = true)
                if (currentDestination != MainDestination.Adhkar) {
                    withContext(Dispatchers.IO) {
                        runCatching { AdhkarScenes.warm(context, AdhkarScenes.cardWidthPx(context)) }
                    }
                }
            }
        }
    }
}
