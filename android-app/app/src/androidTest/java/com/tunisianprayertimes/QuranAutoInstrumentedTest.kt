package com.tunisianprayertimes

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.browse.MediaBrowser
import android.media.session.MediaController
import android.media.session.PlaybackState
import android.os.SystemClock
import android.os.Handler
import android.os.Looper
import android.service.media.MediaBrowserService
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tunisianprayertimes.quran.audio.QuranAudioController
import com.tunisianprayertimes.quran.audio.QuranAutoBrowse
import com.tunisianprayertimes.quran.audio.QuranAutoLibrary
import com.tunisianprayertimes.quran.audio.QuranAutoReview
import com.tunisianprayertimes.quran.audio.QuranAutoStore
import com.tunisianprayertimes.quran.audio.QuranPlaybackService
import com.tunisianprayertimes.quran.assets.QuranAssets
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class QuranAutoInstrumentedTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext

    @Test fun androidAutoCanPlayEverySurahFromListeningAndBrowseFavorites() = withBrowser { browser ->
        val root = awaitChildren(browser, QuranAutoBrowse.ROOT_ID)
        assertEquals(listOf(QuranAutoBrowse.HOME_PARENT_ID, QuranAutoReview.PARENT_ID, QuranAutoBrowse.FAVORITES_PARENT_ID),
            root.map { it.mediaId })
        assertTrue(root.all { it.flags and MediaBrowser.MediaItem.FLAG_PLAYABLE == 0 })
        val surahs = awaitChildren(browser, QuranAutoBrowse.HOME_PARENT_ID).filter { it.isPlayable && it.mediaId != QuranAutoBrowse.RESUME_PLAY_ID }
        assertEquals((1..114).toList(), surahs.map { QuranAutoBrowse.selectionFromMedia(it.mediaId!!)!!.surah })
        assertTrue(surahs.all { it.isPlayable && !it.isBrowsable })
        val favorites = awaitChildren(browser, QuranAutoBrowse.FAVORITES_PARENT_ID)
        assertTrue(favorites.all { it.isPlayable && QuranAutoBrowse.request(it.mediaId!!)!!.source.id == "favorites" })
    }

    @Test fun reciterButtonKeepsAyahAndPausedOrPlayingState() = withBrowser { browser ->
        val library = QuranAutoLibrary.load(context)
        val voices = library.ready.filter { it.surah == 1 }
        org.junit.Assume.assumeTrue("Two offline voices for Al-Fatihah required", voices.size >= 2)
        val first = voices[0]
        val second = library.otherReciters(first).first()
        val third = library.otherReciters(second).first()
        val controller = MediaController(context, browser.sessionToken)
        val controls = controller.transportControls
        // The car's own choice of reciter comes back after the test; meanwhile only the press can make one.
        val chosenBefore = QuranAutoStore.preferredReciter(context)
        QuranAutoStore.selectReciter(context, null)
        try {
            controls.playFromMediaId(QuranAutoBrowse.surahMediaId(first.reciterId, 1), null)
            await { QuranAudioController.state.value.let { it.reciterId == first.reciterId && it.playing && !it.loading } }
            controls.pause()
            await { !QuranAudioController.state.value.playing }
            controls.seekTo(library.track(first)!!.startOf(3)!! + 300L)
            await { QuranAudioController.state.value.ayah == 3 }
            controls.sendCustomAction(QuranPlaybackService.ACTION_NEXT_RECITER, null)
            await { QuranAudioController.state.value.let { it.reciterId == second.reciterId && it.ayah == 3 && !it.loading } }
            assertFalse(QuranAudioController.state.value.playing)
            assertEquals(second.reciterId, QuranAutoStore.preferredReciter(context))
            assertTrue(kotlin.math.abs(QuranAudioController.state.value.positionMs - library.track(second)!!.startOf(3)!!) < 500L)
            controls.play()
            await { QuranAudioController.state.value.playing }
            controls.sendCustomAction(QuranPlaybackService.ACTION_NEXT_RECITER, null)
            await { QuranAudioController.state.value.let { it.reciterId == third.reciterId && it.playing && !it.loading } }
        } finally {
            controls.pause()
            QuranAutoStore.selectReciter(context, chosenBefore)
        }
    }

    @Test fun voiceRequestForAReciterGoesOnAtTheSameVerse() = withBrowser { browser ->
        val library = QuranAutoLibrary.load(context)
        val voices = library.ready.filter { it.surah == 1 }
        org.junit.Assume.assumeTrue("Two offline voices for Al-Fatihah required", voices.size >= 2)
        val first = voices[0]
        val second = library.otherReciters(first).first()
        val controls = MediaController(context, browser.sessionToken).transportControls
        val chosenBefore = QuranAutoStore.preferredReciter(context)
        QuranAutoStore.selectReciter(context, null)
        try {
            controls.playFromMediaId(QuranAutoBrowse.surahMediaId(first.reciterId, 1), null)
            await { QuranAudioController.state.value.let { it.reciterId == first.reciterId && it.playing && !it.loading } }
            controls.pause()
            await { !QuranAudioController.state.value.playing }
            controls.seekTo(library.track(first)!!.startOf(3)!! + 300L)
            await { QuranAudioController.state.value.ayah == 3 }
            controls.playFromSearch("بصوت ${QuranAudioController.reciter(second.reciterId).shortName}", null)
            await { QuranAudioController.state.value.let { it.reciterId == second.reciterId && it.playing && !it.loading } }
            assertEquals(3, QuranAudioController.state.value.ayah)
            assertEquals(second.reciterId, QuranAutoStore.preferredReciter(context))
        } finally {
            controls.pause()
            QuranAutoStore.selectReciter(context, chosenBefore)
        }
    }

    @Test fun voicePlaybackSelectsTheRequestedReciterAndSurah() = withBrowser { browser ->
        val controller = MediaController(context, browser.sessionToken)
        val initial = requireNotNull(controller.playbackState)
        assertTrue(initial.actions and PlaybackState.ACTION_PLAY_FROM_SEARCH != 0L)
        val available = QuranAssets.resolve(context, "quran/audio/hosary/067.mp3") != null
        accepted(controller) { controller.transportControls.playFromSearch("سورة الملك بصوت الحصري", null) }
        try {
            if (available) {
                await {
                    val state = QuranAudioController.state.value
                    !state.loading && state.surah == 67 && (state.playing || state.interruption != null)
                }
                val state = QuranAudioController.state.value
                assertEquals(67, state.surah)
                assertEquals("hosary-qaloun", state.reciterId)
                assertNull(state.error)
            } else {
                val expectedError = context.getString(
                    R.string.quran_auto_unavailable_surah, "الملك", QuranAudioController.reciter("hosary-qaloun").shortName,
                )
                await {
                    val state = controller.playbackState
                    state?.state == PlaybackState.STATE_ERROR && state.errorMessage.toString() == expectedError
                }
                val state = QuranAudioController.state.value
                assertFalse(state.playing)
                assertFalse(state.loading)
            }
        } finally { controller.transportControls.pause() }
    }

    /** Run with two verified offline recordings in the preview APK, or downloaded on the device. */
    @Test fun carQueueAndRewindUseWholeSurahsAndRepeatLeavesPhoneSettingsAlone() = withBrowser { browser ->
        requirePreviewAudio()
        val controller = MediaController(context, browser.sessionToken)
        val phone = QuranAudioController.listening.value
        val beforeCar = QuranAutoStore.settings(context)
        try {
            accepted(controller) { controller.transportControls.playFromMediaId("quran/list/downloaded/hosary-qaloun/surah/1", null) }
            await { QuranAudioController.state.value.surah == 1 && QuranAudioController.state.value.playing && !QuranAudioController.state.value.loading }
            accepted(controller) { controller.transportControls.skipToNext() }
            await { QuranAudioController.state.value.surah == 67 && QuranAudioController.state.value.playing && !QuranAudioController.state.value.loading }
            assertTrue(controller.queue.isNullOrEmpty())
            assertEquals(0L, controller.playbackState!!.actions and PlaybackState.ACTION_SKIP_TO_QUEUE_ITEM)
            controller.transportControls.seekTo(20_000L)
            await { QuranAudioController.state.value.positionMs in 19_900L..23_000L && QuranAudioController.state.value.playing && !QuranAudioController.state.value.loading }
            controller.transportControls.rewind()
            await { QuranAudioController.state.value.positionMs in 9_500L..14_000L }
            controller.transportControls.sendCustomAction("com.tunisianprayertimes.quran.TOGGLE_REPEAT", null)
            await { QuranAutoStore.settings(context).repeatSurah != beforeCar.repeatSurah }
            assertEquals(phone, QuranAudioController.listening.value)
            accepted(controller) { controller.transportControls.skipToPrevious() }
            await { QuranAudioController.state.value.surah == 1 && QuranAudioController.state.value.playing && !QuranAudioController.state.value.loading }
        } finally {
            controller.transportControls.pause()
            QuranAutoStore.setSettings(context, beforeCar)
        }
    }

    @Test fun missingSelectionUnknownVoiceAndStopKeepTheSuccessfulListeningPlace() = withBrowser { browser ->
        requirePreviewAudio()
        val controller = MediaController(context, browser.sessionToken)
        try {
            accepted(controller) { controller.transportControls.playFromMediaId("quran/list/downloaded/hosary-qaloun/surah/67", null) }
            await { QuranAudioController.state.value.surah == 67 && QuranAudioController.state.value.playing && !QuranAudioController.state.value.loading }
            controller.transportControls.seekTo(25_000L)
            await { QuranAudioController.state.value.positionMs in 24_900L..28_000L && QuranAudioController.state.value.playing && !QuranAudioController.state.value.loading }
            controller.transportControls.pause()
            await { !QuranAudioController.state.value.playing }
            await { !QuranAudioController.state.value.playing && !QuranAudioController.state.value.loading &&
                QuranAutoStore.lastPlace(context)?.positionMs == QuranAudioController.state.value.positionMs }
            val saved = QuranAutoStore.lastPlace(context)!!
            accepted(controller) { controller.transportControls.playFromMediaId(QuranAutoBrowse.surahMediaId("hosary-qaloun", 2), null) }
            await { QuranAudioController.state.value.error != null }
            assertEquals(67, QuranAudioController.state.value.surah)
            assertTrue(kotlin.math.abs(saved.positionMs - QuranAutoStore.lastPlace(context)!!.positionMs) < 500L)
            controller.transportControls.playFromSearch("طلب غير معروف", null)
            await { QuranAudioController.state.value.error?.contains("لم نعثر") == true }
            assertEquals(saved.selection, QuranAutoStore.lastPlace(context)!!.selection)
            controller.transportControls.stop()
            await { !QuranAudioController.state.value.playing }
            assertEquals(saved.selection, QuranAutoStore.lastPlace(context)!!.selection)
            assertTrue(kotlin.math.abs(saved.positionMs - QuranAutoStore.lastPlace(context)!!.positionMs) < 500L)
            accepted(controller) { controller.transportControls.play() }
            await { QuranAudioController.state.value.surah == 67 && !QuranAudioController.state.value.loading && QuranAudioController.state.value.error == null }
            assertTrue(QuranAudioController.state.value.positionMs >= saved.positionMs - 500L)
        } finally { controller.transportControls.pause() }
    }

    @Test fun downloadedQueueAdvancesOnCompletionAndStopsAtItsEnd() = withBrowser { browser ->
        requirePreviewAudio()
        val controller = MediaController(context, browser.sessionToken)
        val settings = QuranAutoStore.settings(context)
        QuranAutoStore.setSettings(context, settings.copy(repeatSurah = false, continueQueue = true))
        try {
            accepted(controller) { controller.transportControls.playFromMediaId("quran/list/downloaded/hosary-qaloun/surah/1", null) }
            await { QuranAudioController.state.value.surah == 1 && QuranAudioController.state.value.playing }
            controller.transportControls.seekTo(QuranAudioController.state.value.durationMs - 1_100L)
            await { QuranAudioController.state.value.surah == 67 && QuranAudioController.state.value.playing }
            assertEquals(0L, controller.playbackState!!.actions and PlaybackState.ACTION_SKIP_TO_NEXT)
            controller.transportControls.seekTo(QuranAudioController.state.value.durationMs - 1_100L)
            await { !QuranAudioController.state.value.playing && controller.metadata?.description?.subtitle?.contains("انتهت قائمة") == true }
            assertEquals(67, QuranAudioController.state.value.surah)
            assertEquals(PlaybackState.STATE_PAUSED, controller.playbackState!!.state)
            val endPosition = QuranAudioController.state.value.positionMs
            controller.transportControls.skipToNext()
            Thread.sleep(400L)
            assertFalse(QuranAudioController.state.value.playing)
            assertEquals(endPosition, QuranAudioController.state.value.positionMs)
        } finally {
            controller.transportControls.pause()
            QuranAutoStore.setSettings(context, settings)
        }
    }

    private fun accepted(controller: MediaController, action: () -> Unit) {
        val accepted = CountDownLatch(1)
        val callback = object : MediaController.Callback() {
            override fun onPlaybackStateChanged(state: PlaybackState?) {
                if (state?.state == PlaybackState.STATE_CONNECTING) accepted.countDown()
            }
        }
        instrumentation.runOnMainSync { controller.registerCallback(callback, Handler(Looper.getMainLooper())) }
        try {
            action()
            assertTrue("Car command was not accepted", accepted.await(10, TimeUnit.SECONDS))
        } finally { instrumentation.runOnMainSync { controller.unregisterCallback(callback) } }
    }

    private fun requirePreviewAudio() {
        org.junit.Assume.assumeTrue("Offline preview recordings 001 and 067 are required",
            QuranAssets.resolve(context, "quran/audio/hosary/001.mp3") != null &&
                QuranAssets.resolve(context, "quran/audio/hosary/067.mp3") != null)
    }

    private fun await(condition: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + 15_000L
        while (!condition() && SystemClock.elapsedRealtime() < deadline) Thread.sleep(30L)
        assertTrue("Timed out: " + QuranAudioController.state.value, condition())
    }

    private fun withBrowser(block: (MediaBrowser) -> Unit) {
        val connected = CountDownLatch(1)
        val connectionError = AtomicReference<String>()
        lateinit var browser: MediaBrowser
        instrumentation.runOnMainSync {
            browser = MediaBrowser(context, findQuranAutoBrowser(context),
                object : MediaBrowser.ConnectionCallback() {
                    override fun onConnected() { connected.countDown() }
                    override fun onConnectionFailed() { connectionError.set("connection failed"); connected.countDown() }
                }, null)
            browser.connect()
        }
        try {
            assertTrue("Media browser did not connect", connected.await(15, TimeUnit.SECONDS))
            assertNull(connectionError.get())
            assertNotNull(browser.sessionToken)
            block(browser)
        } finally { instrumentation.runOnMainSync { browser.disconnect() } }
    }

    private fun awaitChildren(browser: MediaBrowser, parentId: String): List<MediaBrowser.MediaItem> {
        val loaded = CountDownLatch(1)
        val items = AtomicReference<List<MediaBrowser.MediaItem>>()
        instrumentation.runOnMainSync {
            browser.subscribe(parentId, object : MediaBrowser.SubscriptionCallback() {
                override fun onChildrenLoaded(parentId: String, children: List<MediaBrowser.MediaItem>) {
                    items.set(children)
                    loaded.countDown()
                }
            })
        }
        assertTrue("No children loaded for $parentId", loaded.await(15, TimeUnit.SECONDS))
        return items.get()
    }
}

internal fun findQuranAutoBrowser(context: Context): ComponentName {
    val intent = Intent(MediaBrowserService.SERVICE_INTERFACE).setPackage(context.packageName)
    val service = context.packageManager.queryIntentServices(intent, 0).single().serviceInfo
    return ComponentName(service.packageName, service.name)
}
