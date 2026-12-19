package com.tunisianprayertimes.quran.audio

import android.app.Application
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Binder
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.tunisianprayertimes.R
import com.tunisianprayertimes.quran.hifz.HifzSessions
import java.lang.reflect.Proxy
import java.util.concurrent.atomic.AtomicReference
import org.junit.After
import org.junit.Before
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
@LooperMode(LooperMode.Mode.PAUSED)
class QuranAutoSessionTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val recordingOnDevice = QuranAudioController.recordingOnDevice

    @Before fun startWithAColdController() {
        androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(context)
        context.getSharedPreferences("quran_auto", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences(QuranPlaybackService.PREFERENCES, Context.MODE_PRIVATE).edit().clear().commit()
        QuranAudioController.publish(QuranPlaybackState())
        listOf("initialized", "listeningRead").forEach { name ->
            QuranAudioController::class.java.getDeclaredField(name).apply { isAccessible = true }.setBoolean(null, false)
        }
        // The places saved here were heard: their recordings are on the phone, unless a test says otherwise.
        QuranAudioController.recordingOnDevice = { _, _ -> true }
        // The review sessions belong to the process: one an earlier test left in the car made this service show the
        // review's title instead of the surah's. A test that needs the car attaches it.
        HifzSessions.get(context).leaveCar()
    }

    @After fun restoreTheRecordingsOnThePhone() { QuranAudioController.recordingOnDevice = recordingOnDevice }

    @Test fun onlyTheBrowserIsExportedAndExplicitCommandsCannotEraseTheSavedPlace() {
        val manager = context.packageManager
        assertFalse(manager.getServiceInfo(ComponentName(context, QuranPlaybackService::class.java), 0).exported)
        assertTrue(manager.getServiceInfo(ComponentName(context, QuranAutoBrowserService::class.java), 0).exported)
        val saved = context.getSharedPreferences(QuranPlaybackService.PREFERENCES, Context.MODE_PRIVATE)
        saved.edit().putInt(QuranPlaybackService.EXTRA_SURAH, 67).commit()
        val playback = Robolectric.buildService(QuranPlaybackService::class.java).create()
        shadowOf(context as Application).setComponentNameAndServiceForBindService(
            ComponentName(context, QuranPlaybackService::class.java), playback.get().onBind(Intent()),
        )
        val lifecycle = Robolectric.buildService(QuranAutoBrowserService::class.java).create()
        try {
            lifecycle.get().onStartCommand(Intent().setAction(QuranPlaybackService.ACTION_STOP), 0, 1)
            assertEquals(67, saved.getInt(QuranPlaybackService.EXTRA_SURAH, 0))
        } finally { lifecycle.destroy(); playback.destroy() }
    }

    @Test fun coldBindingRestoresPausedMetadataAndPositionWithoutAutoplayOrANotification() {
        context.getSharedPreferences(QuranPlaybackService.PREFERENCES, Context.MODE_PRIVATE).edit()
            .putInt(QuranPlaybackService.EXTRA_SURAH, 67)
            .putString(QuranPlaybackService.EXTRA_RECITER, "hosary-qaloun")
            .putLong(QuranPlaybackService.EXTRA_POSITION, 12_000L).commit()
        val lifecycle = Robolectric.buildService(QuranPlaybackService::class.java).create()
        try {
            val session = mediaSession(lifecycle.get())
            assertNotNull(playbackState(session))
            val metadata = captureMetadata(session)
            await { QuranAudioController.state.value.surah == 67 && playbackState(session)?.state == PlaybackState.STATE_PAUSED }
            // A warm timing cache can restore before the IPC capture is installed. Request its current metadata too.
            invoke(lifecycle.get(), "updateMetadata", false)
            assertEquals(QuranAutoBrowse.surahMediaId("hosary-qaloun", 67), metadata.get().getString(MediaMetadata.METADATA_KEY_MEDIA_ID))
            assertEquals(PlaybackState.STATE_PAUSED, playbackState(session)?.state)
            assertEquals(12_000L, playbackState(session)?.position)
            assertTrue(metadata.get().getString(MediaMetadata.METADATA_KEY_TITLE).contains("الملك"))
            assertFalse(QuranAudioController.state.value.playing)
            assertTrue(shadowOf(context.getSystemService(NotificationManager::class.java)).allNotifications.isEmpty())
        } finally { lifecycle.destroy() }
    }

    @Test fun displaySubtitleCarriesTheInterruptionReasonAndVoicePlaybackIsAdvertised() {
        val lifecycle = Robolectric.buildService(QuranPlaybackService::class.java).create()
        try {
            val service = lifecycle.get()
            val session = mediaSession(service)
            assertTrue(playbackState(session)!!.actions and PlaybackState.ACTION_PLAY_FROM_SEARCH != 0L)
            val metadata = captureMetadata(session)
            val notice = QuranSilenceNotice.DoNotDisturb
            QuranAudioController.publish(QuranPlaybackState(surah = 67, interruption = QuranInterruption.Silence, silence = notice))
            QuranPlaybackService::class.java.getDeclaredMethod("updateMetadata", Boolean::class.javaPrimitiveType)
                .apply { isAccessible = true }.invoke(service, false)
            assertEquals(notice.title, metadata.get().description.subtitle.toString())
            assertTrue(context.getString(R.string.quran_auto_download_required).contains("آمنًا"))
        } finally { lifecycle.destroy() }
    }

    @Test fun connectingTheCarGroupsTheTrackIdentityAndPublishesOnlyListeningActions() {
        context.getSharedPreferences(QuranPlaybackService.PREFERENCES, Context.MODE_PRIVATE).edit()
            .putInt(QuranPlaybackService.EXTRA_SURAH, 67).putString(QuranPlaybackService.EXTRA_RECITER, "ayoub-qaloun").commit()
        val lifecycle = Robolectric.buildService(QuranPlaybackService::class.java).create()
        try {
            val service = lifecycle.get()
            val session = mediaSession(service)
            await { playbackState(session)?.state == PlaybackState.STATE_PAUSED }
            val metadata = captureMetadata(session)
            QuranAudioController.publish(QuranAudioController.state.value.copy(ayah = 2))
            val binder = service.onBind(Intent()) as QuranPlaybackService.PlaybackBinder
            binder.attachCar()
            assertEquals("سورة الملك", metadata.get().description.title.toString())
            assertEquals("\u2068أيوب الركباوي\u2069", metadata.get().description.subtitle.toString())
            assertEquals("quran_auto_lit_pages", metadata.get().description.iconUri?.lastPathSegment)
            assertEquals(listOf("AUTO_FAVORITE", "AUTO_NEXT_RECITER", "AUTO_PLAYBACK_MODE"),
                playbackState(session)!!.customActions.map { it.action.substringAfterLast('.') })
            // The car library is read when the car connects. Until then the reciter button keeps its place, and a press
            // waits for it; once read, the button shows whether another recording of this surah is on the phone. The
            // read can be done already, when the pack states it needs are at hand.
            fun reciterButton() = playbackState(session)!!.customActions[1]
            val autoLibrary = QuranPlaybackService::class.java.getDeclaredField("autoLibrary").apply { isAccessible = true }
            if (autoLibrary.get(service) == null) {
                assertEquals(context.getString(R.string.quran_auto_change_reciter), reciterButton().name.toString())
                assertEquals(R.drawable.ic_quran_auto_reciter, reciterButton().icon)
            }
            await { autoLibrary.get(service) != null }
            val other = (autoLibrary.get(service) as QuranAutoLibrary).otherReciters(QuranAutoBrowse.Selection("ayoub-qaloun", 67))
            assertEquals(if (other.isEmpty()) R.drawable.ic_quran_auto_reciter_off else R.drawable.ic_quran_auto_reciter,
                reciterButton().icon)
            assertTrue(playbackState(session)!!.actions and PlaybackState.ACTION_REWIND != 0L)
            binder.detachCar()
            assertNull(autoLibrary.get(service))
            assertEquals("أيوب الركباوي", metadata.get().description.subtitle.toString())
            assertEquals("quran_auto_lit_pages", metadata.get().description.iconUri?.lastPathSegment)
        } finally { lifecycle.destroy() }
    }

    @Test fun reciterButtonStepsThroughTheRecordingsOnThePhoneAtTheSameVerse() {
        val tracks = QuranAudioController.reciters.associate { it.id to QuranRecitationTimings.load(context, it) }
        fun verse3(reciter: String) = tracks.getValue(reciter)[66].startOf(3)!!
        context.getSharedPreferences(QuranPlaybackService.PREFERENCES, Context.MODE_PRIVATE).edit()
            .putInt(QuranPlaybackService.EXTRA_SURAH, 67).putString(QuranPlaybackService.EXTRA_RECITER, "hosary-qaloun")
            .putLong(QuranPlaybackService.EXTRA_POSITION, verse3("hosary-qaloun") + 300L).commit()
        val lifecycle = Robolectric.buildService(QuranPlaybackService::class.java).create()
        try {
            val service = lifecycle.get()
            val session = mediaSession(service)
            await { playbackState(session)?.state == PlaybackState.STATE_PAUSED }
            fun field(name: String) = QuranPlaybackService::class.java.getDeclaredField(name).apply { isAccessible = true }
            (service.onBind(Intent()) as QuranPlaybackService.PlaybackBinder).attachCar()
            // The library read when the car connected gives way to one with three recordings of Al-Mulk on the phone.
            await { field("autoLibraryJob").get(service) == null }
            val surahs = listOf(com.tunisianprayertimes.quran.QuranSurah(66, "التحريم", 560),
                com.tunisianprayertimes.quran.QuranSurah(67, "الملك", 562))
            val onPhone = listOf("hosary-qaloun", "ayoub-qaloun", "trabelsi-qaloun").map { QuranAutoBrowse.Selection(it, 67) }.toSet()
            field("autoLibrary").set(service, QuranAutoLibrary(surahs, tracks, onPhone, emptyList(), emptyList(), null))
            // Heard from the favourites: the list stays the listener's, and only the recording heard changes voice.
            val favourites = QuranAutoQueue(listOf(QuranAutoBrowse.Selection("hosary-qaloun", 66),
                QuranAutoBrowse.Selection("hosary-qaloun", 67)), 1, QuranAutoSource.Favorites)
            field("autoQueue").set(service, favourites)
            updateSession(service)
            fun reciterButton() = playbackState(session)!!.customActions.single { it.action == QuranPlaybackService.ACTION_NEXT_RECITER }
            assertEquals(R.drawable.ic_quran_auto_reciter, reciterButton().icon)
            // The files are not really on this test's phone, so a load let finish would wait for a download. Reading them
            // is held back: quick presses, paused and then playing, each act on the state the last one left while that
            // recording still loads. The fourth reciter has no recording of this surah on the phone, so the round
            // returns to the first.
            QuranPlaybackService.ioDispatcher = heldDispatcher
            for (playing in listOf(false, true)) {
                field("playWhenReady").setBoolean(service, playing)
                for (expected in listOf("ayoub-qaloun", "trabelsi-qaloun", "hosary-qaloun")) {
                    invoke(service, "nextAutoReciter")
                    val state = QuranAudioController.state.value
                    assertEquals(expected, state.reciterId)
                    assertEquals(67, state.surah)
                    assertEquals(verse3(expected), state.positionMs)
                    assertEquals(playing, field("playWhenReady").getBoolean(service))
                    assertEquals(expected, QuranAutoStore.preferredReciter(context))
                    assertEquals(favourites.copy(items = listOf(favourites.items[0], QuranAutoBrowse.Selection(expected, 67))),
                        field("autoQueue").get(service))
                    assertEquals(R.drawable.ic_quran_auto_reciter, reciterButton().icon)
                }
            }
            field("autoLibrary").set(service, QuranAutoLibrary(surahs, tracks, setOf(QuranAutoBrowse.Selection("hosary-qaloun", 67)),
                emptyList(), emptyList(), null))
            updateSession(service)
            assertEquals(R.drawable.ic_quran_auto_reciter_off, reciterButton().icon)
            // The dimmed button loads nothing.
            val generation = field("generation").getLong(service)
            invoke(service, "nextAutoReciter")
            assertEquals(generation, field("generation").getLong(service))
        } finally { QuranPlaybackService.ioDispatcher = kotlinx.coroutines.Dispatchers.IO; lifecycle.destroy() }
    }

    @Test fun aReciterPressBeforeTheCarLibraryIsReadWaitsForItUnlessAnotherRequestComesFirst() {
        val tracks = QuranAudioController.reciters.associate { it.id to QuranRecitationTimings.load(context, it) }
        fun verse3(reciter: String) = tracks.getValue(reciter)[66].startOf(3)!!
        context.getSharedPreferences(QuranPlaybackService.PREFERENCES, Context.MODE_PRIVATE).edit()
            .putInt(QuranPlaybackService.EXTRA_SURAH, 67).putString(QuranPlaybackService.EXTRA_RECITER, "hosary-qaloun")
            .putLong(QuranPlaybackService.EXTRA_POSITION, verse3("hosary-qaloun") + 300L).commit()
        val lifecycle = Robolectric.buildService(QuranPlaybackService::class.java).create()
        try {
            val service = lifecycle.get()
            await { playbackState(mediaSession(service))?.state == PlaybackState.STATE_PAUSED }
            fun field(name: String) = QuranPlaybackService::class.java.getDeclaredField(name).apply { isAccessible = true }
            // Nothing read from the disk finishes: the car library stays unread until the test hands one over.
            QuranPlaybackService.ioDispatcher = heldDispatcher
            val binder = service.onBind(Intent()) as QuranPlaybackService.PlaybackBinder
            binder.attachCar()
            val onPhone = QuranAutoLibrary(listOf(com.tunisianprayertimes.quran.QuranSurah(67, "الملك", 562)), tracks,
                listOf("hosary-qaloun", "ayoub-qaloun", "trabelsi-qaloun").map { QuranAutoBrowse.Selection(it, 67) }.toSet(),
                emptyList(), emptyList(), null)
            invoke(service, "nextAutoReciter")
            assertEquals("hosary-qaloun", QuranAudioController.state.value.reciterId)
            binder.libraryReady(onPhone)
            assertEquals("ayoub-qaloun", QuranAudioController.state.value.reciterId)
            assertEquals(verse3("ayoub-qaloun"), QuranAudioController.state.value.positionMs)
            // The car gone, its controls stay on the phone with the car listening, until the phone's Play takes it back.
            binder.detachCar()
            assertNotNull(field("autoLibrary").get(service))
            invoke(service, "usePhoneMode")
            assertNull(field("autoLibrary").get(service))
            // The next drive: a press, then the listening asked for from the car, both before the library is read. The
            // press is not done on top of that request.
            binder.attachCar()
            invoke(service, "nextAutoReciter")
            invoke(service, "resumeAuto")
            binder.libraryReady(onPhone)
            assertEquals("ayoub-qaloun", QuranAudioController.state.value.reciterId)
            assertEquals(0, field("pendingReciterPresses").getInt(service))
        } finally { QuranPlaybackService.ioDispatcher = kotlinx.coroutines.Dispatchers.IO; lifecycle.destroy() }
    }

    @Test fun afterACarListeningTheReciterButtonOnThePhoneFollowsTheRecordingsOnIt() {
        val tracks = QuranAudioController.reciters.associate { it.id to QuranRecitationTimings.load(context, it) }
        context.getSharedPreferences(QuranPlaybackService.PREFERENCES, Context.MODE_PRIVATE).edit()
            .putInt(QuranPlaybackService.EXTRA_SURAH, 67).putString(QuranPlaybackService.EXTRA_RECITER, "hosary-qaloun").commit()
        val lifecycle = Robolectric.buildService(QuranPlaybackService::class.java).create()
        try {
            val service = lifecycle.get()
            val session = mediaSession(service)
            await { playbackState(session)?.state == PlaybackState.STATE_PAUSED }
            fun field(name: String) = QuranPlaybackService::class.java.getDeclaredField(name).apply { isAccessible = true }
            fun reciterButton() = playbackState(session)!!.customActions.single { it.action == QuranPlaybackService.ACTION_NEXT_RECITER }
            val binder = service.onBind(Intent()) as QuranPlaybackService.PlaybackBinder
            binder.attachCar()
            await { field("autoLibraryJob").get(service) == null }
            // A car listening, then the car gone: its controls stay on the phone. Only Hosary's Al-Mulk is on it.
            field("autoMode").setBoolean(service, true)
            binder.detachCar()
            val onlyOne = QuranAutoLibrary(listOf(com.tunisianprayertimes.quran.QuranSurah(67, "الملك", 562)), tracks,
                setOf(QuranAutoBrowse.Selection("hosary-qaloun", 67)), emptyList(), emptyList(), null)
            binder.libraryReady(onlyOne)
            assertSame(onlyOne, field("autoLibrary").get(service))
            assertEquals(R.drawable.ic_quran_auto_reciter_off, reciterButton().icon)
            // Dimmed, it does nothing and reads nothing.
            val generation = field("generation").getLong(service)
            invoke(service, "nextAutoReciter")
            assertEquals(generation, field("generation").getLong(service))
            assertNull(field("autoLibraryJob").get(service))
            // A change on the phone is read again, with no car, and the button follows it.
            QuranAutoStore.toggleFavorite(context, QuranAutoBrowse.Selection("hosary-qaloun", 67))
            await { field("autoLibrary").get(service) !== onlyOne && field("autoLibraryJob").get(service) == null }
            val other = (field("autoLibrary").get(service) as QuranAutoLibrary).otherReciters(QuranAutoBrowse.Selection("hosary-qaloun", 67))
            assertEquals(if (other.isEmpty()) R.drawable.ic_quran_auto_reciter_off else R.drawable.ic_quran_auto_reciter,
                reciterButton().icon)
            // The phone's own listening again: the car's controls go, and what they needed with them.
            invoke(service, "usePhoneMode")
            assertNull(field("autoLibrary").get(service))
        } finally { lifecycle.destroy() }
    }

    @Test fun theEndOfASurahInContinuousPlayGoesOnAsNextDoes() {
        context.getSharedPreferences(QuranPlaybackService.PREFERENCES, Context.MODE_PRIVATE).edit()
            .putInt(QuranPlaybackService.EXTRA_SURAH, 67).putString(QuranPlaybackService.EXTRA_RECITER, "hosary-qaloun").commit()
        QuranAutoStore.setSettings(context, QuranAutoSettings(continueQueue = false))
        val lifecycle = Robolectric.buildService(QuranPlaybackService::class.java).create()
        try {
            val service = lifecycle.get()
            val session = mediaSession(service)
            await { playbackState(session)?.state == PlaybackState.STATE_PAUSED }
            fun field(name: String) = QuranPlaybackService::class.java.getDeclaredField(name).apply { isAccessible = true }
            (service.onBind(Intent()) as QuranPlaybackService.PlaybackBinder).attachCar()
            val end = QuranAudioController.state.value.durationMs
            // A listening heard on the phone, put in continuous play by the car's mode button, with no list: at its end
            // the next surah is asked for, in the Qur'an's order. The files are not on this test's phone: the request is
            // held under way.
            invoke(service, "applyAutoPlaybackMode", QuranAutoSettings(continueQueue = true))
            field("playWhenReady").setBoolean(service, true)
            QuranPlaybackService.ioDispatcher = heldDispatcher
            invoke(service, "finishAutoSurah", end)
            assertNotNull(field("autoSearchJob").get(service))
            assertEquals(PlaybackState.STATE_CONNECTING, playbackState(session)!!.state)
            assertFalse(field("autoQueueFinished").getBoolean(service))
            // In the list kept from the last drive, which ends with it: the listening ends there.
            invoke(service, "cancelAutoSearch")
            QuranAutoStore.saveQueue(context, QuranAutoQueue(listOf(QuranAutoBrowse.Selection("hosary-qaloun", 2),
                QuranAutoBrowse.Selection("hosary-qaloun", 67)), 1, QuranAutoSource.Downloaded))
            field("playWhenReady").setBoolean(service, true)
            invoke(service, "finishAutoSurah", end)
            assertNull(field("autoSearchJob").get(service))
            assertTrue(field("autoQueueFinished").getBoolean(service))
            assertFalse(field("playWhenReady").getBoolean(service))
        } finally { QuranPlaybackService.ioDispatcher = kotlinx.coroutines.Dispatchers.IO; lifecycle.destroy() }
    }

    @Test fun aStepBackOnAPlaceKeptWithNoRecordingLoadedMovesItAndPlayStartsThere() {
        val saved = context.getSharedPreferences(QuranPlaybackService.PREFERENCES, Context.MODE_PRIVATE)
        saved.edit().putInt(QuranPlaybackService.EXTRA_SURAH, 67).putString(QuranPlaybackService.EXTRA_RECITER, "hosary-qaloun")
            .putLong(QuranPlaybackService.EXTRA_POSITION, 90_000L).commit()
        val lifecycle = Robolectric.buildService(QuranPlaybackService::class.java).create()
        try {
            val service = lifecycle.get()
            val session = mediaSession(service)
            await { playbackState(session)?.state == PlaybackState.STATE_PAUSED }
            (service.onBind(Intent()) as QuranPlaybackService.PlaybackBinder).attachCar()
            // Restored at the start of a drive: no recording is loaded yet.
            val job = QuranPlaybackService::class.java.getDeclaredField("autoSearchJob").apply { isAccessible = true }
            voiceRequest(service, "ارجع دقيقة")
            await { job.get(service) == null }
            val state = QuranAudioController.state.value
            assertEquals(30_000L, state.positionMs)
            assertTrue(state.restored)
            assertEquals(30_000L, playbackState(session)!!.position)
            // Where Play starts, in the car and on the phone.
            assertEquals(30_000L, QuranAutoStore.lastPlace(context)!!.positionMs)
            assertEquals(30_000L, saved.getLong(QuranPlaybackService.EXTRA_POSITION, 0))
        } finally { lifecycle.destroy() }
    }

    @Test fun aVoiceRequestDoneBeforeItsJobIsReturnedIsNotLeftUnderWay() {
        context.getSharedPreferences(QuranPlaybackService.PREFERENCES, Context.MODE_PRIVATE).edit()
            .putInt(QuranPlaybackService.EXTRA_SURAH, 67).putString(QuranPlaybackService.EXTRA_RECITER, "hosary-qaloun")
            .putLong(QuranPlaybackService.EXTRA_POSITION, 90_000L).commit()
        val lifecycle = Robolectric.buildService(QuranPlaybackService::class.java).create()
        try {
            val service = lifecycle.get()
            await { playbackState(mediaSession(service))?.state == PlaybackState.STATE_PAUSED }
            (service.onBind(Intent()) as QuranPlaybackService.PlaybackBinder).attachCar()
            // The request read on the IO thread before the main thread waits for it, as a quick read may be: the
            // request ends before its job is returned.
            QuranPlaybackService.ioDispatcher = kotlinx.coroutines.Dispatchers.Unconfined
            voiceRequest(service, "ارجع دقيقة")
            assertEquals(30_000L, QuranAudioController.state.value.positionMs)
            // Held as under way, it would keep a reciter press made before the car library is read waiting.
            assertNull(QuranPlaybackService::class.java.getDeclaredField("autoSearchJob").apply { isAccessible = true }.get(service))
        } finally { QuranPlaybackService.ioDispatcher = kotlinx.coroutines.Dispatchers.IO; lifecycle.destroy() }
    }

    @Test fun aStepBackOnAPlaceKeptWhoseRecordingIsNotOnThePhoneLeavesTheCarsResumePlace() {
        // Al-Mulk heard in Hosary's voice; then, with nothing playing, Ayoub's chosen on the phone and not downloaded.
        QuranAutoStore.remember(context, QuranPlaybackState(reciterId = "hosary-qaloun", surah = 67, positionMs = 20_000L))
        context.getSharedPreferences(QuranPlaybackService.PREFERENCES, Context.MODE_PRIVATE).edit()
            .putInt(QuranPlaybackService.EXTRA_SURAH, 67).putString(QuranPlaybackService.EXTRA_RECITER, "ayoub-qaloun")
            .putLong(QuranPlaybackService.EXTRA_POSITION, 90_000L).commit()
        QuranAudioController.recordingOnDevice = { _, track -> track.assetPath.startsWith("quran/audio/hosary/") }
        val lifecycle = Robolectric.buildService(QuranPlaybackService::class.java).create()
        try {
            val service = lifecycle.get()
            val session = mediaSession(service)
            // After a restart too, the place says that its recording is not on the phone.
            await { QuranAudioController.state.value.notDownloaded && playbackState(session)?.state == PlaybackState.STATE_ERROR }
            (service.onBind(Intent()) as QuranPlaybackService.PlaybackBinder).attachCar()
            val job = QuranPlaybackService::class.java.getDeclaredField("autoSearchJob").apply { isAccessible = true }
            voiceRequest(service, "ارجع دقيقة")
            await { job.get(service) == null }
            assertEquals(30_000L, QuranAudioController.state.value.positionMs)
            // Play in the car goes on with the last listening heard, not with a recording it cannot play.
            val resume = QuranAutoStore.lastPlace(context)!!
            assertEquals(QuranAutoBrowse.Selection("hosary-qaloun", 67), resume.selection)
            assertEquals(20_000L, resume.positionMs)
        } finally { lifecycle.destroy() }
    }

    @Test fun aDrillOnAPlaceWaitingForItsDownloadComesBackToItStillWaiting() {
        QuranAutoStore.remember(context, QuranPlaybackState(reciterId = "hosary-qaloun", surah = 67, positionMs = 20_000L))
        val saved = context.getSharedPreferences(QuranPlaybackService.PREFERENCES, Context.MODE_PRIVATE)
        saved.edit().putInt(QuranPlaybackService.EXTRA_SURAH, 67).putString(QuranPlaybackService.EXTRA_RECITER, "ayoub-qaloun")
            .putLong(QuranPlaybackService.EXTRA_POSITION, 90_000L).commit()
        QuranAudioController.recordingOnDevice = { _, track -> track.assetPath.startsWith("quran/audio/hosary/") }
        val lifecycle = Robolectric.buildService(QuranPlaybackService::class.java).create()
        try {
            val service = lifecycle.get()
            await { QuranAudioController.state.value.notDownloaded }
            val verse = QuranRepeatRange(com.tunisianprayertimes.quran.QuranVerseReference(2, 1),
                com.tunisianprayertimes.quran.QuranVerseReference(2, 1), 1)
            val drill = Intent(context, QuranPlaybackService::class.java).setAction(QuranPlaybackService.ACTION_PLAYLIST)
                .putExtra(QuranPlaybackService.EXTRA_PLAYLIST, QuranPlaylist("تدريب", listOf(verse), listOf("البقرة 1")).encode())
                .putExtra(QuranPlaybackService.EXTRA_RECITER, "hosary-qaloun")
            fun command(action: String) = Intent(context, QuranPlaybackService::class.java).setAction(action)
            fun waiting() = QuranAudioController.state.value.let { it.surah == 67 && it.notDownloaded && !it.loading && it.playlist == null }
            // A drill ended early comes back to the place, where it was, still waiting for its download.
            service.onStartCommand(drill, 0, 1)
            await { QuranAudioController.state.value.playlist != null }
            service.onStartCommand(command(QuranPlaybackService.ACTION_REPEAT_OFF), 0, 2)
            await(::waiting)
            assertEquals("ayoub-qaloun", QuranAudioController.state.value.reciterId)
            assertEquals(90_000L, QuranAudioController.state.value.positionMs)
            // A drill stopped leaves it so too.
            service.onStartCommand(drill, 0, 3)
            await { QuranAudioController.state.value.playlist != null }
            service.onStartCommand(command(QuranPlaybackService.ACTION_STOP), 0, 4)
            assertTrue(waiting())
            assertEquals(90_000L, QuranAudioController.state.value.positionMs)
            // Kept by the phone, and never the car's place to resume.
            assertEquals(67, saved.getInt(QuranPlaybackService.EXTRA_SURAH, 0))
            assertEquals("ayoub-qaloun", saved.getString(QuranPlaybackService.EXTRA_RECITER, null))
            assertEquals(QuranAutoBrowse.Selection("hosary-qaloun", 67), QuranAutoStore.lastPlace(context)!!.selection)
        } finally { lifecycle.destroy() }
    }

    @Test fun aPlaceWaitingForItsDownloadIsReadyOnceItsRecordingIsOnThePhone() {
        context.getSharedPreferences(QuranPlaybackService.PREFERENCES, Context.MODE_PRIVATE).edit()
            .putInt(QuranPlaybackService.EXTRA_SURAH, 67).putString(QuranPlaybackService.EXTRA_RECITER, "ayoub-qaloun").commit()
        QuranAudioController.recordingOnDevice = { _, _ -> false }
        QuranAudioController.initialize(context)
        assertTrue(QuranAudioController.state.value.notDownloaded)
        // Downloaded from anywhere: the downloads list, or Play in the background.
        QuranAudioController.recordingOnDevice = { _, _ -> true }
        QuranAudioController.recheckWaitingPlace(context)
        assertFalse(QuranAudioController.state.value.notDownloaded)
        assertEquals(67, QuranAudioController.state.value.surah)
    }

    @Test fun unavailableCarSelectionPreservesTheSuccessfulPlaceAndOffersResume() {
        val saved = context.getSharedPreferences(QuranPlaybackService.PREFERENCES, Context.MODE_PRIVATE)
        saved.edit().putInt(QuranPlaybackService.EXTRA_SURAH, 67)
            .putString(QuranPlaybackService.EXTRA_RECITER, "hosary-qaloun")
            .putLong(QuranPlaybackService.EXTRA_POSITION, 12_000L).commit()
        val lifecycle = Robolectric.buildService(QuranPlaybackService::class.java).create()
        try {
            val service = lifecycle.get()
            val session = mediaSession(service)
            await { playbackState(session)?.state == PlaybackState.STATE_PAUSED }
            (service.onBind(Intent()) as QuranPlaybackService.PlaybackBinder).attachCar()
            invoke(service, "playAutoMedia", QuranAutoBrowse.surahMediaId("hosary-qaloun", 2))
            await { QuranAudioController.state.value.error != null }
            assertEquals(org.robolectric.shadows.ShadowLog.getLogs().filter { it.tag == "QuranAuto" }
                .joinToString { it.msg + it.throwable?.stackTraceToString().orEmpty() },
                context.getString(R.string.quran_auto_unavailable_surah, "البقرة", "الحصري"),
                QuranAudioController.state.value.error)
            assertEquals(67, QuranAudioController.state.value.surah)
            assertEquals(12_000L, QuranAudioController.state.value.positionMs)
            assertEquals(67, saved.getInt(QuranPlaybackService.EXTRA_SURAH, 0))
            assertEquals(12_000L, saved.getLong(QuranPlaybackService.EXTRA_POSITION, 0))
            assertEquals(67, QuranAutoStore.lastPlace(context)!!.selection.surah)
            assertTrue(playbackState(session)!!.customActions.any { it.name.toString().contains("الاستماع السابق") })
            assertEquals(PlaybackState.STATE_ERROR, playbackState(session)!!.state)
            // The same request again fails the same way: the car is not left waiting for it.
            val job = QuranPlaybackService::class.java.getDeclaredField("autoSearchJob").apply { isAccessible = true }
            invoke(service, "playAutoMedia", QuranAutoBrowse.surahMediaId("hosary-qaloun", 2))
            // Connecting while the request runs, or already its error when it ran out at once.
            assertTrue(playbackState(session)!!.state in setOf(PlaybackState.STATE_CONNECTING, PlaybackState.STATE_ERROR))
            await { job.get(service) == null }
            assertEquals(PlaybackState.STATE_ERROR, playbackState(session)!!.state)
        } finally { lifecycle.destroy() }
    }

    @Test fun failedCarRequestsLeaveThePlayingRecordingAndItsControlsActive() {
        val saved = context.getSharedPreferences(QuranPlaybackService.PREFERENCES, Context.MODE_PRIVATE)
        saved.edit().putInt(QuranPlaybackService.EXTRA_SURAH, 67)
            .putString(QuranPlaybackService.EXTRA_RECITER, "hosary-qaloun")
            .putLong(QuranPlaybackService.EXTRA_POSITION, 12_000L).commit()
        val lifecycle = Robolectric.buildService(QuranPlaybackService::class.java).create()
        try {
            val service = lifecycle.get()
            val session = mediaSession(service)
            await { playbackState(session)?.state == PlaybackState.STATE_PAUSED }
            (service.onBind(Intent()) as QuranPlaybackService.PlaybackBinder).attachCar()
            val libraryJob = QuranPlaybackService::class.java.getDeclaredField("autoLibraryJob").apply { isAccessible = true }
            await { libraryJob.get(service) == null }
            val listening = QuranAudioController.state.value.copy(playing = true, positionMs = 19_000L)
            QuranAudioController.publish(listening)
            QuranPlaybackService::class.java.getDeclaredField("playWhenReady").apply { isAccessible = true }.setBoolean(service, true)
            updateSession(service)
            val before = playbackState(session)!!

            invoke(service, "playAutoMedia", QuranAutoBrowse.surahMediaId("hosary-qaloun", 2))
            assertEquals(PlaybackState.STATE_PLAYING, playbackState(session)!!.state)
            await { playbackState(session)?.errorMessage != null }
            assertEquals(context.getString(R.string.quran_auto_unavailable_surah, "البقرة", "الحصري"),
                playbackState(session)!!.errorMessage)
            assertEquals(listening, QuranAudioController.state.value)

            voiceRequest(service, "xyzzy")
            await { playbackState(session)?.errorMessage == context.getString(R.string.quran_auto_search_no_match) }
            val after = playbackState(session)!!
            assertEquals(listening, QuranAudioController.state.value)
            assertEquals(PlaybackState.STATE_PLAYING, after.state)
            assertEquals(before.actions, after.actions)
            assertEquals(19_000L, after.position)
            assertEquals(12_000L, QuranAutoStore.lastPlace(context)!!.positionMs)
            updateSession(service)
            assertNull(playbackState(session)!!.errorMessage)
        } finally { lifecycle.destroy() }
    }

    @Test fun nextAtTheEndOfTheListKeptFromTheLastDriveChangesNothing() {
        context.getSharedPreferences(QuranPlaybackService.PREFERENCES, Context.MODE_PRIVATE).edit()
            .putInt(QuranPlaybackService.EXTRA_SURAH, 67).putString(QuranPlaybackService.EXTRA_RECITER, "hosary-qaloun")
            .putLong(QuranPlaybackService.EXTRA_POSITION, 12_000L).commit()
        // The last drive's list ends with the surah kept.
        QuranAutoStore.saveQueue(context, QuranAutoQueue(listOf(QuranAutoBrowse.Selection("hosary-qaloun", 2),
            QuranAutoBrowse.Selection("hosary-qaloun", 67)), 1, QuranAutoSource.Downloaded))
        val lifecycle = Robolectric.buildService(QuranPlaybackService::class.java).create()
        try {
            val service = lifecycle.get()
            val session = mediaSession(service)
            await { playbackState(session)?.state == PlaybackState.STATE_PAUSED }
            (service.onBind(Intent()) as QuranPlaybackService.PlaybackBinder).attachCar()
            val actions = playbackState(session)!!.actions
            assertEquals(0L, actions and PlaybackState.ACTION_SKIP_TO_NEXT)
            assertNotEquals(0L, actions and PlaybackState.ACTION_SKIP_TO_PREVIOUS)
            // Asked for by voice all the same: nothing after it, and nothing goes wrong.
            val job = QuranPlaybackService::class.java.getDeclaredField("autoSearchJob").apply { isAccessible = true }
            voiceRequest(service, "السورة التالية")
            await { job.get(service) == null }
            assertNull(QuranAudioController.state.value.error)
            assertEquals(67, QuranAudioController.state.value.surah)
            assertEquals(12_000L, QuranAudioController.state.value.positionMs)
            assertEquals(PlaybackState.STATE_PAUSED, playbackState(session)!!.state)
        } finally { lifecycle.destroy() }
    }

    @Test fun aVoiceNextInADrillGoesToItsNextPassageAndKeepsTheListenersPlace() {
        context.getSharedPreferences(QuranPlaybackService.PREFERENCES, Context.MODE_PRIVATE).edit()
            .putInt(QuranPlaybackService.EXTRA_SURAH, 2).putString(QuranPlaybackService.EXTRA_RECITER, "hosary-qaloun").commit()
        val lifecycle = Robolectric.buildService(QuranPlaybackService::class.java).create()
        try {
            val service = lifecycle.get()
            await { playbackState(mediaSession(service))?.state == PlaybackState.STATE_PAUSED }
            fun field(name: String) = QuranPlaybackService::class.java.getDeclaredField(name).apply { isAccessible = true }
            fun verse(ayah: Int) = QuranRepeatRange(com.tunisianprayertimes.quran.QuranVerseReference(2, ayah),
                com.tunisianprayertimes.quran.QuranVerseReference(2, ayah), 1)
            val list = QuranPlaylist("تدريب", listOf(verse(1), verse(5)), listOf("البقرة 1", "البقرة 5"))
            val returnType = QuranPlaybackService::class.java.declaredClasses.first { it.simpleName == "QuranReturnPlace" }
            val back = returnType.declaredConstructors.first().apply { isAccessible = true }
                .newInstance("hosary-qaloun", 67, 12_000L, null, false)
            field("playlist").set(service, list)
            field("returnPlace").set(service, back)
            field("repeat").set(service, verse(1))
            QuranAudioController.publish(QuranAudioController.state.value.copy(playlist = list, repeat = verse(1)))
            (service.onBind(Intent()) as QuranPlaybackService.PlaybackBinder).attachCar()
            voiceRequest(service, "السورة التالية")
            await { field("autoSearchJob").get(service) == null }
            assertEquals(1, field("playlistIndex").getInt(service))
            assertSame(list, field("playlist").get(service))
            assertSame(back, field("returnPlace").get(service))
            assertNull(QuranAudioController.state.value.error)
        } finally { lifecycle.destroy() }
    }

    @Test fun carStopKeepsTheSharedResumePlace() {
        val saved = context.getSharedPreferences(QuranPlaybackService.PREFERENCES, Context.MODE_PRIVATE)
        saved.edit().putInt(QuranPlaybackService.EXTRA_SURAH, 67)
            .putLong(QuranPlaybackService.EXTRA_POSITION, 12_000L).commit()
        val lifecycle = Robolectric.buildService(QuranPlaybackService::class.java).create()
        try {
            val service = lifecycle.get()
            await { playbackState(mediaSession(service))?.state == PlaybackState.STATE_PAUSED }
            invoke(service, "stopAuto")
            assertEquals(67, saved.getInt(QuranPlaybackService.EXTRA_SURAH, 0))
            assertEquals(12_000L, saved.getLong(QuranPlaybackService.EXTRA_POSITION, 0))
            assertEquals(67, QuranAudioController.state.value.surah)
            assertFalse(QuranAudioController.state.value.playing)
        } finally { lifecycle.destroy() }
    }

    @Test fun stoppingAPhoneDrillFromTheCarClearsItsPrivatePlaybackContext() {
        val lifecycle = Robolectric.buildService(QuranPlaybackService::class.java).create()
        try {
            val service = lifecycle.get()
            val range = QuranRepeatRange(com.tunisianprayertimes.quran.QuranVerseReference(2, 1),
                com.tunisianprayertimes.quran.QuranVerseReference(2, 1), 1)
            val list = QuranPlaylist("تدريب", listOf(range), listOf("البقرة"))
            val returnType = QuranPlaybackService::class.java.declaredClasses.first { it.simpleName == "QuranReturnPlace" }
            val back = returnType.declaredConstructors.first().apply { isAccessible = true }
                .newInstance("hosary-qaloun", 67, 12_000L, null, false)
            fun field(name: String) = QuranPlaybackService::class.java.getDeclaredField(name).apply { isAccessible = true }
            field("playlist").set(service, list)
            field("returnPlace").set(service, back)
            field("repeat").set(service, range)
            QuranAudioController.publish(QuranPlaybackState(surah = 2, playlist = list, repeat = range))
            invoke(service, "stopAuto")
            assertEquals(67, QuranAudioController.state.value.surah)
            assertEquals(12_000L, QuranAudioController.state.value.positionMs)
            assertNull(QuranAudioController.state.value.playlist)
            assertNull(field("playlist").get(service))
            assertNull(field("returnPlace").get(service))
            assertNull(field("repeat").get(service))
        } finally { lifecycle.destroy() }
    }

    @Test fun nativeCarRepeatNeverChangesPhonePracticePreferences() {
        val before = QuranAudioController.listening.value
        QuranAudioController.updateListening(context) { it.copy(verseTimes = 3, surahTimes = 4, gapFactor = 2f) }
        val phone = QuranAudioController.listening.value
        val lifecycle = Robolectric.buildService(QuranPlaybackService::class.java).create()
        try {
            val service = lifecycle.get()
            (service.onBind(Intent()) as QuranPlaybackService.PlaybackBinder).attachCar()
            invoke(service, "toggleSurahRepeat")
            assertTrue(QuranAutoStore.settings(context).repeatSurah)
            assertEquals(phone, QuranAudioController.listening.value)
            invoke(service, "toggleSurahRepeat")
            assertFalse(QuranAutoStore.settings(context).repeatSurah)
            assertEquals(phone, QuranAudioController.listening.value)
        } finally { lifecycle.destroy(); QuranAudioController.updateListening(context) { before } }
    }

    /** Never runs what is sent to it: a disk read stays under way for the rest of the test. */
    private val heldDispatcher = object : kotlinx.coroutines.CoroutineDispatcher() {
        override fun dispatch(context: kotlin.coroutines.CoroutineContext, block: Runnable) = Unit
    }

    private fun invoke(service: QuranPlaybackService, name: String, vararg values: Any) {
        val types = values.map {
            when (it) { is Boolean -> Boolean::class.javaPrimitiveType!!; is Long -> Long::class.javaPrimitiveType!!; else -> it.javaClass }
        }.toTypedArray()
        QuranPlaybackService::class.java.getDeclaredMethod(name, *types).apply { isAccessible = true }.invoke(service, *values)
    }

    /** What the Assistant hands over for a request said aloud, with no title or artist picked out of it. */
    private fun voiceRequest(service: QuranPlaybackService, query: String) {
        QuranPlaybackService::class.java.getDeclaredMethod("playAutoSearch", String::class.java, android.os.Bundle::class.java)
            .apply { isAccessible = true }.invoke(service, query, null)
    }

    private fun updateSession(service: QuranPlaybackService) {
        QuranPlaybackService::class.java.getDeclaredMethod("updateSession", String::class.java)
            .apply { isAccessible = true }.invoke(service, null)
    }

    private fun mediaSession(service: QuranPlaybackService): MediaSession =
        QuranPlaybackService::class.java.getDeclaredField("session").apply { isAccessible = true }.get(service) as MediaSession

    // Robolectric's controller shadow isn't connected to the platform session. Inspect the real session's state
    // and capture its outgoing metadata IPC instead of mistaking a shadow's null value for an app result.
    private fun playbackState(session: MediaSession): PlaybackState? =
        MediaSession::class.java.getDeclaredField("mPlaybackState").apply { isAccessible = true }.get(session) as PlaybackState?

    private fun captureMetadata(session: MediaSession): AtomicReference<MediaMetadata> {
        val captured = AtomicReference<MediaMetadata>()
        val contract = Class.forName("android.media.session.ISession")
        val proxy = Proxy.newProxyInstance(contract.classLoader, arrayOf(contract)) { _, method, args ->
            when (method.name) {
                "setMetadata" -> { captured.set(args!![0] as MediaMetadata); null }
                "asBinder" -> Binder()
                else -> null
            }
        }
        MediaSession::class.java.getDeclaredField("mBinder").apply { isAccessible = true }.set(session, proxy)
        return captured
    }

    private fun await(condition: () -> Boolean) {
        val deadline = System.nanoTime() + 15_000_000_000L
        while (!condition() && System.nanoTime() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10L)
        }
        assertTrue("Media session did not finish restoring", condition())
    }
}
