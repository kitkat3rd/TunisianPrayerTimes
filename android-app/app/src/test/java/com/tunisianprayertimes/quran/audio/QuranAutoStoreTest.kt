package com.tunisianprayertimes.quran.audio

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class QuranAutoStoreTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    @Before fun clearCarPreferences() {
        context.getSharedPreferences("quran_auto", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences(QuranPlaybackService.PREFERENCES, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test fun incompleteOrMissingSelectionsCannotReplaceASuccessfulListeningPlace() {
        val good = QuranPlaybackState(surah = 67, positionMs = 12_000, ayah = 2)
        QuranAutoStore.remember(context, good)
        listOf(good.copy(surah = 2, loading = true), good.copy(surah = 2, notDownloaded = true),
            good.copy(surah = 2, error = "missing")).forEach { QuranAutoStore.remember(context, it) }
        assertEquals(67, QuranAutoStore.lastPlace(context)!!.selection.surah)
        assertEquals(12_000L, QuranAutoStore.lastPlace(context)!!.positionMs)
        assertEquals(1, QuranAutoStore.recent(context).size)
    }

    @Test fun carSettingsDoNotChangePhonePracticeSettings() {
        val before = QuranAudioController.listening.value
        QuranAutoStore.setSettings(context, QuranAutoSettings(repeatSurah = true, continueQueue = false))
        assertEquals(before, QuranAudioController.listening.value)
        val effective = QuranAutoStore.settings(context).listening()
        assertEquals(0, effective.surahTimes)
        assertEquals(1, effective.verseTimes)
        assertEquals(0f, effective.gapFactor)
        assertFalse(effective.continueAfterSurah)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test fun changingTracksSavesTheNewPlaceWithoutReloadingTheGrid() = runTest {
        val first = QuranPlaybackState(surah = 47, positionMs = 15_000, playing = true)
        QuranAutoStore.remember(context, first)
        val playback = MutableStateFlow(first)
        var reloads = 0
        backgroundScope.launch { observeListeningChanges(context, playback) { reloads++ } }
        advanceTimeBy(500)

        playback.value = first.copy(playing = false)
        QuranAutoStore.remember(context, playback.value)
        advanceTimeBy(50)
        playback.value = QuranPlaybackState(surah = 48, loading = true)
        advanceTimeBy(500)
        playback.value = QuranPlaybackState(surah = 48, playing = true)
        QuranAutoStore.remember(context, playback.value)
        advanceTimeBy(500)
        assertEquals(48, QuranAutoStore.lastPlace(context)!!.selection.surah)
        assertEquals(0, reloads)

        QuranAutoStore.toggleFavorite(context, QuranAutoStore.lastPlace(context)!!.selection)
        QuranAutoStore.setSettings(context, QuranAutoSettings(repeatSurah = true))
        advanceTimeBy(500)
        assertEquals(0, reloads)

        playback.value = playback.value.copy(playing = false, positionMs = 8_000, ayah = 2)
        QuranAutoStore.remember(context, playback.value)
        advanceTimeBy(500)
        assertEquals(1, reloads)
        assertEquals(2, QuranAutoStore.lastPlace(context)!!.ayah)
        QuranAutoStore.remember(context, playback.value)
        advanceTimeBy(500)
        assertEquals(1, reloads)
        playback.value = playback.value.copy(playing = true)
        advanceTimeBy(500)
        assertEquals(2, reloads)
        QuranAutoStore.selectReciter(context, "ayoub-qaloun")
        advanceTimeBy(500)
        assertEquals(3, reloads)
    }

    @Test fun playbackButtonCyclesThroughAllModesIncludingPreviouslySavedRepeatSettings() {
        val continuous = QuranAutoSettings()
        val repeating = continuous.nextPlaybackMode()
        assertTrue(repeating.repeatSurah)
        val single = repeating.nextPlaybackMode()
        assertFalse(single.repeatSurah)
        assertFalse(single.continueQueue)
        assertEquals(continuous, single.nextPlaybackMode())
        assertEquals(single, QuranAutoSettings(repeatSurah = true, continueQueue = false).nextPlaybackMode())
    }

    @Test fun savedQueueRetainsItsExactOrderAndIndex() {
        val items = listOf(QuranAutoBrowse.Selection("hosary-qaloun", 67), QuranAutoBrowse.Selection("ayoub-qaloun", 1))
        val queue = QuranAutoQueue(items, 1, QuranAutoSource.Favorites)
        QuranAutoStore.saveQueue(context, queue)
        assertEquals(queue, QuranAutoStore.queue(context))
        assertEquals(items[0], QuranAutoStore.queue(context)!!.previous()!!.current)
    }

    @Test fun favoritesArePerRecordingAndCanBeRemoved() {
        val first = QuranAutoBrowse.Selection("hosary-qaloun", 67)
        val other = first.copy(reciterId = "ayoub-qaloun")
        QuranAutoStore.toggleFavorite(context, first)
        QuranAutoStore.toggleFavorite(context, other)
        QuranAutoStore.toggleFavorite(context, first)
        assertEquals(listOf(other), QuranAutoStore.favorites(context))
    }
}
