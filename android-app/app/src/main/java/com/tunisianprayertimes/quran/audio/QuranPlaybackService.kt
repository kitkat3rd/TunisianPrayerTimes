package com.tunisianprayertimes.quran.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.drawable.Icon
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.MediaPlayer
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Binder
import android.os.IBinder
import android.os.Bundle
import android.provider.MediaStore
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.widget.Toast
import androidx.annotation.VisibleForTesting
import com.tunisianprayertimes.MainActivity
import com.tunisianprayertimes.MainTabNavigation
import com.tunisianprayertimes.R
import com.tunisianprayertimes.quran.QuranRepository
import com.tunisianprayertimes.quran.QuranVerseReference
import com.tunisianprayertimes.quran.assets.QuranAssets
import com.tunisianprayertimes.quran.assets.attachTo
import com.tunisianprayertimes.quran.hifz.HifzLearning
import com.tunisianprayertimes.quran.hifz.HifzSessions
import com.tunisianprayertimes.quran.hifz.todayEpochDay
import com.tunisianprayertimes.quran.quranAyah
import com.tunisianprayertimes.quran.quranVerseLabel
import com.tunisianprayertimes.wake.AwakeCheckService
import com.tunisianprayertimes.wake.WakeAlarmQueueHolder
import com.tunisianprayertimes.setNotificationAppearance
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs

/** Offline spoken-audio playback with a platform media session and verified verse intervals. */
class QuranPlaybackService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioManager by lazy { getSystemService(AudioManager::class.java) }
    private val notifications by lazy { getSystemService(NotificationManager::class.java) }
    private val preferences by lazy { getSharedPreferences(PREFERENCES, MODE_PRIVATE) }
    private val audioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()
    private lateinit var session: MediaSession
    private lateinit var focusRequest: AudioFocusRequest
    private var player: MediaPlayer? = null
    private var prepared = false
    private var seeking = false
    private var playWhenReady = false
    /** Check once per listening session, not after every seek, repeated verse or chapter change. */
    private var volumeReminderChecked = false
    private var resumeAfterFocusGain = false
    private var hasFocus = false
    private var focusRequested = false
    private var foreground = false
    private var loadJob: Job? = null
    private var autoSearchJob: Job? = null
    private var carClients = 0
    private var carSkipSlotsReserved = false
    private var autoMode = false
    private var autoQueue: QuranAutoQueue? = null
    private var autoSettings = QuranAutoSettings()
    private var autoQueueFinished = false
    /**
     * What is on the phone, for the reciter button: held while the car's controls are shown, with a car connected or
     * for a car listening, and read again whenever what it holds changes (see [carLibraryChanged]).
     */
    private var autoLibrary: QuranAutoLibrary? = null
    /** Reads the car library again; see [refreshAutoLibrary]. */
    private var autoLibraryJob: Job? = null
    /** Presses of the reciter button made before the car library was read: done in turn once it is; see [useAutoLibrary]. */
    private var pendingReciterPresses = 0
    /** The [generation] the first of those presses was made on. */
    private var pressedGeneration = 0L
    private val listening: QuranListening
        get() = if (reviewControls) QuranListening(continueAfterSurah = false)
            else if (autoMode) autoSettings.listening() else QuranAudioController.listening.value
    private val hifzSessions by lazy { HifzSessions.get(this) }
    private val reviewControls get() = (carClients > 0 || hifzSessions.carActive) && autoReview.active
    private val hasOngoingPlayback: Boolean
        get() {
            val current = QuranAudioController.state.value
            return current.playing || resumeAfterFocusGain || playWhenReady && (current.loading || gapUntil > 0L)
        }
    private val autoReview by lazy { QuranAutoReview(this, hifzSessions, scope, object : QuranAutoReview.Player {
        override fun foreground() = ensureForeground()
        override fun idle() = leaveForeground()
        override fun pause() = pausePlayback(userInitiated = true)
        override fun resume() { ensureForeground(); resumePlayback() }
        override fun play(list: QuranPlaylist, reciter: String, index: Int, round: Int, position: Long?, surah: Int?) {
            val command = Intent(this@QuranPlaybackService, QuranPlaybackService::class.java).setAction(ACTION_PLAYLIST)
                .putExtra(EXTRA_PLAYLIST, list.encode()).putExtra(EXTRA_RECITER, reciter)
                .putExtra(EXTRA_PLAYLIST_INDEX, index).putExtra(EXTRA_PLAYLIST_ROUND, round)
            position?.let { command.putExtra(EXTRA_POSITION, it) }
            surah?.let { command.putExtra(EXTRA_SURAH, it) }
            onStartCommand(command, 0, 0)
        }
        override fun restore(place: String?) = restoreReviewListening(place)
        override fun refresh() { updateMetadata(postNotification = foreground); updateSession() }
    }) }
    private val playbackBinder = PlaybackBinder()
    private var generation = 0L
    private var recording: QuranSurahRecording? = null
    private var recordings = emptyList<QuranSurahRecording>()
    private var surahNames = emptyList<String>()
    private var pendingSeekMs: Long? = null
    /** The verse whose end the previous service had handled where it stopped, for a resume from there. */
    private var restoredEndHandled: Int? = null
    /** Every seek queued behind the one under way was quiet. */
    private var pendingSeekQuiet = true
    private var explicitStop = false
    private var lastPersistedSecond = -1L
    private var lastSessionSecond = -1L
    private var notificationKey: String? = null
    /** Refresh heard times during playback and after a long pause without writing on every position poll. */
    private val learningExposure = QuranLearningExposureTracker()
    private var repeat: QuranRepeatRange? = null
    /** The one-based pass over [repeat] being recited. */
    private var repeatRound = 1
    /** The verse heard now, kept through the silence after it, and its one-based recitation. */
    private var currentVerse: Int? = null
    private var verseRound = 1
    /** The verse whose end was already handled, so its trailing silence does not handle it again. */
    private var verseEndHandled: Int? = null
    /** While a silent pause after a verse runs: when it ends, as elapsed realtime; 0 otherwise. */
    private var gapUntil = 0L
    /** Separate passages recited in turn; [repeat] holds the current one. */
    private var playlist: QuranPlaylist? = null
    private var playlistIndex = 0
    private var playlistRound = 1
    /** The playlist just recited to its end, for «انتهى التدريب»; see [QuranPlaybackState.finishedPlaylist]. */
    private var finishedList: QuranPlaylist? = null
    /** The counted repetition just recited to its end; see [QuranPlaybackState.finishedRepeat]. */
    private var finishedRange: QuranRepeatRange? = null
    /**
     * The listener's own place when a playlist took over, a drill or a listening to points: the playlist comes back
     * to it when it ends or is stopped, and it is what stays saved meanwhile, so that «درّب» never erases the wird.
     */
    private var returnPlace: QuranReturnPlace? = null
    /** The playlist ended back on [returnPlace]: the place in view is the listener's own again. */
    private var backHome = false
    /** Ends the slow idle wait of the position poll as soon as audio starts. */
    private val pollWake = Channel<Unit>(Channel.CONFLATED)

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) pausePlayback(userInitiated = true)
        }
    }

    /** The phone going silent, e.g. the app's own silence at prayer time, or media turned off in DND: see [pauseForSilence]. */
    private val silenceReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (playWhenReady && silenced()) pauseForSilence()
            // Paused for it already: the silence over, its reason goes and a play is heard; still on, its cause is said anew.
            else refreshSilence()
        }
    }
    private val silenceChanges = quranSilenceChanges()

    override fun onCreate() {
        super.onCreate()
        QuranAudioController.serviceRunning = true
        // Started alone, from the notification of a process gone, it plays with the listener's own speed, repeats,
        // silences and «بعد السورة», not the defaults.
        QuranAudioController.readListening(this)
        autoSettings = QuranAutoStore.settings(this)
        notifications.createNotificationChannel(NotificationChannel(CHANNEL_ID, "تلاوة القرآن", NotificationManager.IMPORTANCE_LOW).apply {
            description = "التحكّم في تلاوة القرآن الكريم"
            setSound(null, null)
            enableVibration(false)
        })
        session = MediaSession(this, "QuranRecitation").apply {
            setSessionActivity(openReaderIntent())
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    cancelAutoSearch()
                    if (!resumeAsPlay()) playAutoSearch("", null)
                }
                override fun onPlayFromMediaId(mediaId: String, extras: Bundle?) {
                    if (QuranAutoBrowse.isGridSpace(mediaId)) return
                    cancelAutoSearch()
                    playAutoMedia(mediaId)
                }
                override fun onPlayFromSearch(query: String, extras: Bundle?) = playAutoSearch(query, extras)
                override fun onPause() { if (reviewControls) autoReview.pauseAudio() else pausePlayback(userInitiated = true) }
                override fun onStop() { if (reviewControls) autoReview.stop() else if (autoMode || carClients > 0) stopAuto() else stopPlayback() }
                override fun onSeekTo(pos: Long) { cancelAutoSearch(); seek(pos) }
                override fun onSkipToNext() { cancelAutoSearch(); if (reviewControls) autoReview.next() else if (autoReview.listeningOnly || playlist != null) adjacentVerse(true) else if (autoMode || carClients > 0) adjacentAuto(true) else adjacentVerse(true) }
                override fun onSkipToPrevious() { cancelAutoSearch(); if (reviewControls) autoReview.previous() else if (autoReview.listeningOnly || playlist != null) adjacentVerse(false) else if (autoMode || carClients > 0) adjacentAuto(false) else adjacentVerse(false) }
                override fun onRewind() { cancelAutoSearch(); rewindAuto() }
                override fun onCustomAction(action: String, extras: android.os.Bundle?) {
                    cancelAutoSearch()
                    if (autoReview.customAction(action) || reviewControls) return
                    when (action) {
                        ACTION_NEXT_RECITER -> nextAutoReciter()
                        ACTION_PLAYBACK_MODE -> if ((autoMode || carClients > 0) && playlist == null && QuranAudioController.state.value.surah != null) {
                            applyAutoPlaybackMode(autoSettings.nextPlaybackMode())
                        }
                        ACTION_TOGGLE_REPEAT -> toggleSurahRepeat()
                        ACTION_REWIND -> rewindAuto()
                        ACTION_FAVORITE -> toggleAutoFavorite()
                        ACTION_CONTINUE -> toggleAutoContinue()
                        ACTION_AUTO_RESUME -> resumeAuto()
                        ACTION_STOP -> if (autoMode || carClients > 0) stopAuto() else stopPlayback()
                    }
                }
            }, Handler(Looper.getMainLooper()))
            isActive = true
        }
        updateSession()
        focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(audioAttributes)
            .setWillPauseWhenDucked(true)
            .setOnAudioFocusChangeListener({ change -> onFocusChanged(change) }, Handler(Looper.getMainLooper()))
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(noisyReceiver, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), RECEIVER_NOT_EXPORTED)
            registerReceiver(silenceReceiver, silenceChanges, RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(noisyReceiver, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(silenceReceiver, silenceChanges)
        }
        // Its first check waits for a command: the tick below starts within onCreate, before any place is held.
        nextSilenceCheck = SystemClock.elapsedRealtime() + SilenceCheckMs
        scope.launch {
            while (isActive) {
                // The app's alarm player does not request audio focus, so its active
                // state must also interrupt recitation independently of focus callbacks.
                if (playWhenReady && alarmIsActive()) pauseForAlarm()
                // The app hands its silence from one cause to another, or past the time said, without any broadcast.
                if (QuranAudioController.state.value.interruption == QuranInterruption.Silence &&
                    SystemClock.elapsedRealtime() >= nextSilenceCheck) refreshSilence()
                if (prepared && !seeking) refreshPosition(checkRepeat = true)
                withTimeoutOrNull(pollDelayMs()) { pollWake.receive() }
            }
        }
        restoreSession()
        hifzSessions.carAudio = autoReview
        scope.launch {
            hifzSessions.initialize()
            hifzSessions.changes.collect {
                updateMetadata(postNotification = foreground)
                updateSession()
            }
        }
        // The reciter button follows what is on the phone, with a car connected or not: a car choice, and which
        // recordings are there, not each step of a download.
        scope.launch { QuranAutoStore.changes.drop(1).collect { carLibraryChanged() } }
        scope.launch {
            val source = withContext(ioDispatcher) {
                runCatching { QuranAssets.source(applicationContext) }
                    .onFailure { android.util.Log.w("QuranAuto", "Cannot follow the recordings on the phone", it) }.getOrNull()
            } ?: return@launch
            source.states.map { states -> states.mapValues { it.value.available } }.distinctUntilChanged().drop(1)
                .collect { recordingsChanged() }
        }
    }

    /**
     * The recordings on the phone changed, by a download or a removal from anywhere: a place waiting for its download
     * may have it now, and the car's library follows.
     */
    private suspend fun recordingsChanged() {
        withContext(ioDispatcher) { QuranAudioController.recheckWaitingPlace(applicationContext) }
        val held = QuranAudioController.state.value
        // The place this service rests at, waiting, with no recording loaded or loading.
        val track = recording?.takeIf { held.notDownloaded && !held.restored && it.number == held.surah && player == null && loadJob?.isActive != true }
        val arrived = track != null && withContext(ioDispatcher) { QuranAssets.resolve(applicationContext, track.assetPath) != null }
        if (arrived && QuranAudioController.state.value == held) publish(held.copy(notDownloaded = false))
        updateMetadata(postNotification = false)
        updateSession()
        carLibraryChanged()
    }

    /** Wake exactly at the end of a repeated range, so the following verse is not heard before the loop. */
    private fun pollDelayMs(): Long {
        val current = QuranAudioController.state.value
        if (gapUntil > 0L) return (gapUntil - QuranAudioController.elapsedNow()).coerceIn(10L, 100L)
        if (!current.playing) return 500L
        val listening = this@QuranPlaybackService.listening
        val speed = (playlist?.speed ?: listening.speed).coerceAtLeast(0.25f)
        // A verse whose stop was handled, or is too far behind to be, plays on to its end, e.g. through its pause: nothing
        // to wake early for until the next verse.
        val verseEnd = currentVerse?.takeIf {
            it != verseEndHandled &&
                (playlist != null || listening.verseTimes != 1 || listening.gapFactor > 0f || listening.sleep != null)
        }
            ?.let { recording?.stopOf(it) }
            ?.takeIf { it + LateVerseEndMs > current.positionMs }
        val end = listOfNotNull(
            current.repeatWindow?.endMs?.takeIf { current.surah == repeat?.to?.surah },
            verseEnd,
        ).minOrNull() ?: return 100L
        // Wake inside the early window before the boundary: one verse's end is the next one's start.
        return ((end - VerseEndEarlyMs / 2 - current.positionMs) / speed).toLong().coerceIn(10L, 100L)
    }

    private fun playAutoMedia(mediaId: String) {
        if (QuranAutoReview.handles(mediaId)) { autoReview.start(mediaId); return }
        if (mediaId == QuranAutoBrowse.RESUME_PLAY_ID) return resumeAuto()
        val request = QuranAutoBrowse.request(mediaId) ?: return autoFailure(getString(R.string.quran_auto_search_no_match))
        prepareAuto { library -> library.queue(request.selection, request.source) to 0L }
    }

    /** Resolve and validate a whole car request before changing the playing track or its saved place. */
    private fun prepareAuto(
        emptyMessage: Int = R.string.quran_auto_no_downloads,
        onReady: (QuranAutoLibrary, QuranAutoQueue) -> Unit = { _, _ -> },
        choose: (QuranAutoLibrary) -> Pair<QuranAutoQueue, Long>?,
    ) {
        cancelAutoSearch()
        ensureForeground()
        val request = generation
        val listening = hasOngoingPlayback
        if (!listening) showAutoConnecting()
        // Held before it starts: started on the main thread, it may end before launch returns, when its read on the IO
        // thread is quicker; it must not stay held then as a request under way.
        val job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                val (library, choice) = withContext(ioDispatcher) {
                    QuranAutoLibrary.load(applicationContext).let { it to choose(it) }
                }
                autoSearchJob = null
                if (request != generation) { updateSession(); return@launch }
                // Held for the reciter button while the car's controls are shown.
                if (autoMode || carClients > 0) autoLibrary = library
                if (choice == null) { autoFailure(getString(emptyMessage)); return@launch }
                val (queue, position) = choice
                val selection = queue.current
                if (selection !in library.ready) {
                    autoFailure(getString(R.string.quran_auto_unavailable_surah, library.name(selection),
                        QuranAudioController.reciter(selection.reciterId).shortName))
                    return@launch
                }
                pausePlayback(userInitiated = true)
                if (listening) showAutoConnecting()
                // A car listening starts: its controls are shown, on the phone too once the car has gone.
                autoLibrary = library
                onReady(library, queue)
                startAutoPlayback(queue, autoPlay = true, positionMs = position)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                autoSearchJob = null
                android.util.Log.e("QuranAuto", "Cannot prepare car playback", error)
                autoFailure(getString(R.string.quran_auto_search_failed))
            }
        }
        autoSearchJob = job; job.start()
    }

    private fun showAutoConnecting() {
        session.setPlaybackState(PlaybackState.Builder()
            .setActions(PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_STOP)
            .setState(PlaybackState.STATE_CONNECTING, QuranAudioController.state.value.positionMs, 0f).build())
    }

    private fun startAutoPlayback(queue: QuranAutoQueue, autoPlay: Boolean, positionMs: Long) {
        autoReview.leaveForListening()
        autoMode = true
        autoSettings = QuranAutoStore.settings(this)
        autoQueue = queue
        autoQueueFinished = false
        playlist = null
        returnPlace = null
        backHome = false
        finishedList = null
        repeat = null
        repeatRound = 1
        preferences.edit().remove(KEY_FINISHED_SURAH).apply()
        load(queue.current.reciterId, queue.current.surah, null, autoPlay, positionMs)
    }

    /** The player's reciter button: the same verse in the next reciter's recording of this surah on the phone. */
    private fun nextAutoReciter() {
        if (QuranAutoBrowse.listeningSelection(QuranAudioController.state.value) == null) return
        val library = autoLibrary ?: run {
            // Pressed before the car library was read, just after the car connected, or asked for by voice with no car
            // listening: done once it is, unless another request comes first.
            if (pendingReciterPresses++ == 0) pressedGeneration = generation
            if (autoLibraryJob == null) refreshAutoLibrary()
            return
        }
        val place = heardPlace(library) ?: return
        val target = library.otherReciters(place.selection).firstOrNull() ?: return
        val previous = (autoQueue ?: library.savedQueue)?.takeIf { it.current == place.selection }
        persistPosition()
        keepAutoReciter(library, target.reciterId)
        // Acts at once on the state the last press left, so quick presses step through the reciters in turn.
        startAutoPlayback(library.queueWithReciter(target, target.reciterId, previous), autoPlay = playWhenReady,
            positionMs = library.switchPosition(place, target))
    }

    /**
     * «بصوت الحصري»: the listening goes on in that reciter's voice from where Play would take it (see
     * [QuranAutoLibrary.reciterDestination]): the surah heard, or else the last one. With no listening yet, that
     * reciter's first recording on the phone starts.
     */
    private fun playAutoReciter(reciterId: String) {
        val heard = heardPlace(autoLibrary)
        val active = autoQueue
        prepareAuto(onReady = { library, _ -> keepAutoReciter(library, reciterId) }) { library ->
            val place = heard ?: library.resume ?: QuranAutoPlace(library.ready.filter { it.reciterId == reciterId }
                .minByOrNull { it.surah } ?: QuranAutoBrowse.Selection(reciterId, 1))
            library.reciterDestination(place, reciterId, active ?: library.savedQueue)
        }
    }

    /** «سورة البقرة من الآية 20», «آية الكرسي»: the surah from that verse, as the surah alone is played. */
    private fun playAutoVerse(selection: QuranAutoBrowse.Selection, ayah: Int) = prepareAuto(R.string.quran_auto_search_no_match) { library ->
        library.verseStart(selection, ayah)?.let { library.queue(selection, QuranAutoSource.Catalogue) to it }
    }

    /**
     * «روح للآية 15»: that verse of the surah heard, or else of the last one heard, in the list it is heard in; in
     * [reciterId]'s voice when one is named, kept for the surahs that follow as «بصوت …» is.
     */
    private fun playAutoVerseHeard(ayah: Int, reciterId: String?) {
        val heard = heardPlace(autoLibrary)
        val active = autoQueue
        prepareAuto(R.string.quran_auto_search_no_match, onReady = { library, _ -> reciterId?.let { keepAutoReciter(library, it) } }) { library ->
            val place = heard ?: library.resume ?: return@prepareAuto null
            library.verseDestination(place.selection, ayah, reciterId, active ?: library.savedQueue)
        }
    }

    /** «كمّل سورة البقرة»: that surah from where the listener left it (see [QuranAutoLibrary.continueDestination]). */
    private fun continueAutoSurah(surah: Int, reciterId: String?) {
        val heard = heardPlace(autoLibrary)
        val active = autoQueue
        prepareAuto(onReady = { library, _ -> reciterId?.let { keepAutoReciter(library, it) } }) { library ->
            library.continueDestination(surah, reciterId, heard, active ?: library.savedQueue)
        }
    }

    /**
     * The car listening and where it is heard. While its recording loads, where it is going to start: the place asked
     * for, or the start of the verse asked for in [library]'s timings.
     */
    private fun heardPlace(library: QuranAutoLibrary?): QuranAutoPlace? {
        refreshPosition()
        val state = QuranAudioController.state.value
        val selection = QuranAutoBrowse.listeningSelection(state) ?: return null
        val position = if (!state.loading || prepared) state.positionMs
            else pendingSeekMs ?: currentVerse?.let { library?.track(selection)?.startOf(it) } ?: state.positionMs
        return QuranAutoPlace(selection, position, completed = state.durationMs > 0 && position >= state.durationMs)
    }

    /** The car keeps the reciter chosen for the surahs that follow and for the next drive. */
    private fun keepAutoReciter(library: QuranAutoLibrary, reciterId: String) {
        QuranAutoStore.selectReciter(this, reciterId)
        if (autoLibrary != null) autoLibrary = library.copy(preferredReciter = reciterId)
    }

    /**
     * What Play does: a review's own; points heard in turn go on where they are; a car listening goes on in the car, and a
     * listening on the phone there. False, with nothing done, when nothing was heard yet.
     */
    private fun resumeAsPlay(): Boolean {
        when {
            reviewControls -> autoReview.onPlay()
            autoReview.listeningOnly -> { ensureForeground(); resumePlayback() }
            carClients > 0 -> resumeAuto()
            QuranAudioController.state.value.surah != null || preferences.getInt(EXTRA_SURAH, 0) in 1..114 -> {
                usePhoneMode()
                ensureForeground()
                resumePlayback()
            }
            else -> return false
        }
        return true
    }

    private fun resumeAuto() {
        val heard = heardPlace(autoLibrary)
        // The recording still loading counts too: Play just after a reciter press goes on in the new voice.
        val currentQueue = autoQueue?.takeIf {
            autoMode && (prepared || QuranAudioController.state.value.loading) && it.current == heard?.selection
        }
        prepareAuto { library ->
            if (currentQueue != null && heard != null && currentQueue.current in library.ready) {
                return@prepareAuto library.resumeDestination(heard, currentQueue)
            }
            val place = library.resume ?: library.firstReady()?.let { QuranAutoPlace(it) } ?: return@prepareAuto null
            library.resumeDestination(place)
        }
    }

    private fun finishAutoSurah(durationMs: Long) {
        publish(QuranAudioController.state.value.copy(playing = false, positionMs = durationMs))
        persistPosition()
        // Goes on as Next does: in the list the surah is heard in, else in the Qur'an's order; a listening started on the
        // phone and put in continuous play by the car's mode button too.
        if (playWhenReady && autoSettings.continueQueue && adjacentAuto(true)) return
        val current = QuranAudioController.state.value
        val list = current.surah?.let { carList(QuranAutoBrowse.Selection(current.reciterId, it)) }
        playWhenReady = false
        // «انتهت قائمة الاستماع» only where Next has nothing after it.
        autoQueueFinished = if (list != null) list.next() == null else current.surah == 114
        updateMetadata()
        updateSession()
        abandonFocus()
        leaveForeground()
    }

    /**
     * The surah after or before the one heard, in its list, from its start; with [atLastVerse], from its last verse, as
     * «الآية السابقة» said at a surah's first verse goes. False when there is none, and nothing changed.
     */
    private fun adjacentAuto(next: Boolean, atLastVerse: Boolean = false): Boolean {
        val current = QuranAudioController.state.value
        val selection = current.surah?.let { QuranAutoBrowse.Selection(current.reciterId, it) } ?: return false
        fun start(library: QuranAutoLibrary, queue: QuranAutoQueue): Long = if (!atLastVerse) 0L
            else library.track(queue.current)?.timings?.lastOrNull()?.let { library.verseStart(queue.current, it.ayah) } ?: 0L
        carList(selection)?.let { list ->
            val queue = (if (next) list.next() else list.previous()) ?: return false
            prepareAuto { library -> queue to start(library, queue) }
            return true
        }
        if (next && selection.surah == 114 || !next && selection.surah == 1) return false
        prepareAuto { library ->
            val queue = library.queueWithReciter(selection, library.preferredReciter ?: selection.reciterId,
                library.queue(selection, QuranAutoSource.Catalogue))
            (if (next) queue.next() else queue.previous())?.let { it to start(library, it) }
        }
        return true
    }

    /**
     * The list the car hears [selection] in: the one playing, or else the one kept from the last drive, after a restart
     * or a listening started on the phone. The car's next and previous buttons follow it, and end where it ends.
     */
    private fun carList(selection: QuranAutoBrowse.Selection): QuranAutoQueue? =
        autoQueue?.takeIf { it.current == selection } ?: QuranAutoStore.queue(this)?.takeIf { it.current == selection }

    private fun rewindAuto(ms: Long = 10_000L) = seek((QuranAudioController.state.value.positionMs - ms).coerceAtLeast(0L))

    private fun toggleAutoFavorite() {
        val current = QuranAudioController.state.value
        current.surah?.let { QuranAutoStore.toggleFavorite(this, QuranAutoBrowse.Selection(current.reciterId, it)) }
        updateSession()
    }

    private fun toggleAutoContinue() {
        autoSettings = autoSettings.copy(continueQueue = !autoSettings.continueQueue)
        QuranAutoStore.setSettings(this, autoSettings)
        updateSession()
    }

    private fun autoFailure(message: String) {
        if (hasOngoingPlayback) {
            updateSession(requestError = message)
            return
        }
        // A paused place remains recoverable by Play, including after an unknown voice request.
        pausePlayback(userInitiated = true)
        publish(QuranAudioController.state.value.copy(playing = false, loading = false, error = message))
        updateMetadata(postNotification = false)
        // The same failure twice publishes the same state: the car, left waiting by the request, is told all the same.
        updateSession()
        leaveForeground()
    }

    private fun usePhoneMode() {
        if (!autoMode) return
        autoMode = false
        autoQueue = null
        autoQueueFinished = false
        // The car's controls go with the car listening, unless a car is connected.
        if (carClients == 0) dropAutoLibrary()
        repeat = recording?.let(::surahRepeat)
        repeatRound = 1
        publish(QuranAudioController.state.value.copy(error = null))
        refreshSpeed()
    }

    private fun stopAuto() {
        cancelAutoSearch()
        pausePlayback(userInitiated = true)
        explicitStop = true
        ++generation
        loadJob?.cancel()
        releasePlayer()
        val restored = restoredState()
        // The recording of the place shown, the listener's own after a drill: a seek on it moves it.
        recording = restored.surah?.let { surah -> recording?.takeIf { it.number == surah } ?: recordings.getOrNull(surah - 1) }
        playlist = null
        returnPlace = null
        finishedList = null
        finishedRange = null
        backHome = false
        repeat = restored.repeat
        repeatRound = restored.repeatRound.coerceAtLeast(1)
        QuranAudioController.publish(restored)
        updateMetadata(postNotification = false)
        updateSession()
        stopForeground(STOP_FOREGROUND_REMOVE)
        foreground = false
        notifications.cancel(NOTIFICATION_ID)
        stopSelf()
    }

    private fun restoreReviewListening(place: String?) {
        pausePlayback(userInitiated = true)
        val parts = place?.split('|')?.takeIf { it.size == 5 }
        val surah = parts?.get(1)?.toIntOrNull()?.takeIf { it in 1..114 }
        playlist = null
        returnPlace = null
        finishedList = null
        finishedRange = null
        repeat = parts?.get(3)?.let(::decodeQuranRepeat)?.first
        repeatRound = parts?.get(3)?.let(::decodeQuranRepeat)?.second ?: 1
        if (parts != null && surah != null) {
            load(parts[0], surah, null, autoPlay = false, positionMs = parts[2].toLongOrNull() ?: 0L)
        } else {
            ++generation
            loadJob?.cancel()
            releasePlayer()
            QuranAudioController.publish(QuranPlaybackState(reciterId = QuranAudioController.state.value.reciterId))
            updateMetadata(postNotification = false)
            updateSession()
            stopForeground(STOP_FOREGROUND_REMOVE)
            foreground = false
            notifications.cancel(NOTIFICATION_ID)
            stopSelf()
        }
    }

    /** Only the in-process browser binds here; this service is not exported. */
    internal inner class PlaybackBinder : Binder() {
        val sessionToken: MediaSession.Token get() = session.sessionToken
        fun attachCar() {
            carClients++
            if (carClients == 1) {
                updateMetadata(postNotification = false)
                // Each drive reads what is on the phone now, so the reciter button is right from the start.
                refreshAutoLibrary()
            }
            updateSession()
        }
        fun detachCar() {
            carClients = (carClients - 1).coerceAtLeast(0)
            if (carClients == 0) {
                // A press made in the car is not done once it has gone.
                pendingReciterPresses = 0
                // A car listening keeps the car's controls on the phone, its reciter button with them.
                if (!autoMode) dropAutoLibrary()
                autoReview.detach()
                if (autoMode) pausePlayback(userInitiated = true)
                updateMetadata(postNotification = false)
                updateSession()
            }
        }
        fun libraryReady(library: QuranAutoLibrary) = useAutoLibrary(library)
    }

    /** A download, a deleted recording or a car choice changed what the car library holds: read again while it is used. */
    private fun carLibraryChanged() { if (autoMode || carClients > 0) refreshAutoLibrary() }

    /** The car's controls are gone: nothing needs what is on the phone until they come back. */
    private fun dropAutoLibrary() {
        autoLibraryJob?.cancel()
        autoLibraryJob = null
        pendingReciterPresses = 0
        autoLibrary = null
    }

    /** Reads the car library again off the main thread; a newer read replaces one still under way. */
    private fun refreshAutoLibrary() {
        autoLibraryJob?.cancel()
        // Held before it starts, as a car request is (see prepareAuto).
        val job = scope.launch(start = CoroutineStart.LAZY) {
            val library = try {
                withContext(ioDispatcher) { QuranAutoLibrary.load(applicationContext) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                android.util.Log.w("QuranAuto", "Cannot read the car library", error)
                null
            }
            autoLibraryJob = null
            if (library != null) useAutoLibrary(library)
            else { pendingReciterPresses = 0; updateSession() }
        }
        autoLibraryJob = job; job.start()
    }

    private fun useAutoLibrary(library: QuranAutoLibrary) {
        autoLibrary = library
        val presses = pendingReciterPresses
        pendingReciterPresses = 0
        // Presses made before the library was read are done now, unless another request came after them: a recording
        // loaded, a car request still under way, or a review.
        if (generation == pressedGeneration && autoSearchJob == null && !reviewControls) repeat(presses) { nextAutoReciter() }
        // Read for a press with no car listening, which did not start one.
        if (!autoMode && carClients == 0) autoLibrary = null
        updateSession()
    }

    override fun onBind(intent: Intent?): IBinder = playbackBinder

    /** Restore a paused session without starting audio or posting a notification just for browsing. */
    private fun restoreSession() {
        scope.launch {
            try {
                val (tracks, names) = withContext(ioDispatcher) {
                    QuranAudioController.initialize(applicationContext)
                    val current = QuranAudioController.state.value
                    val tracks = if (current.surah == null) emptyList()
                        else QuranRecitationTimings.load(applicationContext, QuranAudioController.reciter(current.reciterId))
                    tracks to QuranRepository.load(applicationContext).surahs.map { it.name }
                }
                // A play/stop issued while disk reads ran owns the newer state.
                if (generation != 0L || player != null || loadJob?.isActive == true) return@launch
                recordings = tracks
                surahNames = names
                val current = QuranAudioController.state.value
                recording = current.surah?.let { tracks.getOrNull(it - 1) }
                repeat = current.repeat
                repeatRound = current.repeatRound.coerceAtLeast(1)
                updateMetadata(postNotification = false)
                updateSession()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                android.util.Log.w("QuranAuto", "Cannot restore paused media session", error)
            }
        }
    }

    private fun cancelAutoSearch() {
        if (autoSearchJob == null) return
        autoSearchJob?.cancel()
        autoSearchJob = null
        updateSession()
    }

    private fun playAutoSearch(query: String, extras: Bundle?) {
        cancelAutoSearch()
        // Kept running while the request is read, should the Assistant let go of the service meanwhile.
        ensureForeground()
        val request = generation
        val title = extras?.getString(MediaStore.EXTRA_MEDIA_TITLE)
        val artist = extras?.getString(MediaStore.EXTRA_MEDIA_ARTIST)
        // What the assistant sent, word for word, to tune the requests understood: in a debuggable build only.
        if (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            val sent = extras?.let { bundle ->
                bundle.keySet().sorted().joinToString(prefix = "{", postfix = "}") { "$it=${bundle.getString(it)}" }
            }
            android.util.Log.d("QuranAuto", "Voice request \"$query\" $sent")
        }
        // Held before it starts (see prepareAuto).
        val job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                val command = withContext(ioDispatcher) {
                    val last = QuranAutoStore.lastPlace(applicationContext)?.selection
                    val preferred = QuranAutoBrowse.Selection(QuranAutoStore.preferredReciter(applicationContext)
                        ?: last?.reciterId ?: QuranAudioController.DEFAULT_RECITER_ID, last?.surah ?: 1)
                    QuranAutoSearch.command(query, title, artist, QuranRepository.load(applicationContext).surahs, preferred)
                }
                autoSearchJob = null
                if (request != generation) { updateSession(); return@launch }
                // The transport actions keep the existing playing or paused state.
                val step = command == QuranAutoSearch.Command.Next || command == QuranAutoSearch.Command.Previous ||
                    command == QuranAutoSearch.Command.NextVerse || command == QuranAutoSearch.Command.PreviousVerse ||
                    command == QuranAutoSearch.Command.RepeatVerse || command == QuranAutoSearch.Command.NextReciter ||
                    command == QuranAutoSearch.Command.Pause || command is QuranAutoSearch.Command.Rewind
                // A review, or points heard in turn, keep their own place: a verse of the surah heard is not theirs.
                val passages = reviewControls || playlist != null
                when (command) {
                    null -> autoFailure(getString(R.string.quran_auto_search_no_match))
                    // As the play button; the car's last listening when nothing was heard yet.
                    QuranAutoSearch.Command.Resume -> if (!resumeAsPlay()) resumeAuto()
                    // As the pause button.
                    QuranAutoSearch.Command.Pause -> if (reviewControls) autoReview.pauseAudio() else pausePlayback(userInitiated = true)
                    QuranAutoSearch.Command.ReviewDaily -> autoReview.start(QuranAutoReview.DAILY_ID)
                    QuranAutoSearch.Command.ReviewNotebook -> autoReview.start(QuranAutoReview.NOTEBOOK_ID)
                    QuranAutoSearch.Command.ReviewContinue -> autoReview.start(QuranAutoReview.CONTINUE_ID)
                    QuranAutoSearch.Command.Downloaded -> prepareAuto { library ->
                        library.firstReady()?.let { library.queue(it, QuranAutoSource.Downloaded) to 0L }
                    }
                    QuranAutoSearch.Command.Favorites -> prepareAuto(R.string.quran_auto_no_favorites) { library ->
                        library.favorites.firstOrNull { it in library.ready }?.let { library.queue(it, QuranAutoSource.Favorites) to 0L }
                    }
                    // In a review, its own next and previous; in points heard in turn or a drill, the next or previous
                    // passage; at the end of the list, nothing changes.
                    QuranAutoSearch.Command.Next, QuranAutoSearch.Command.Previous -> {
                        val next = command == QuranAutoSearch.Command.Next
                        if (reviewControls) { if (next) autoReview.next() else autoReview.previous() }
                        else if (autoReview.listeningOnly || playlist != null) adjacentVerse(next)
                        else adjacentAuto(next)
                    }
                    // The verse after or before the one heard; «الآية السابقة» said is never the same verse again, as the
                    // button may be. In a review, its own next and previous.
                    QuranAutoSearch.Command.NextVerse, QuranAutoSearch.Command.PreviousVerse -> {
                        val next = command == QuranAutoSearch.Command.NextVerse
                        if (reviewControls) { if (next) autoReview.next() else autoReview.previous() }
                        else adjacentVerse(next, restartAfterMs = null)
                    }
                    // The verse heard again, as the previous button within a verse; points heard in turn, or a review's
                    // passage, the one heard; never another question.
                    QuranAutoSearch.Command.RepeatVerse -> when {
                        playlist != null -> playItem(playlistIndex, playlistRound, quiet = false)
                        reviewControls -> autoReview.onPlay()
                        else -> adjacentVerse(false)
                    }
                    is QuranAutoSearch.Command.Rewind -> rewindAuto(command.ms)
                    // As the reciter button, which a review does not have.
                    QuranAutoSearch.Command.NextReciter -> if (!reviewControls) nextAutoReciter()
                    is QuranAutoSearch.Command.Play -> if (command.ayah != null) playAutoVerse(command.selection, command.ayah)
                        else playAutoMedia(QuranAutoBrowse.surahMediaId(command.selection.reciterId, command.selection.surah))
                    is QuranAutoSearch.Command.Continue -> continueAutoSurah(command.surah, command.reciterId)
                    // «من الأول» there hears the passage again from its start.
                    is QuranAutoSearch.Command.Verse -> if (!passages) playAutoVerseHeard(command.ayah, command.reciterId)
                        else if (command.ayah == 1 && command.reciterId == null && playlist != null) playItem(playlistIndex, playlistRound, quiet = false)
                        else autoFailure(getString(R.string.quran_auto_search_no_match))
                    is QuranAutoSearch.Command.Reciter -> playAutoReciter(command.reciterId)
                }
                // Held for the request only: with nothing to play or to prepare, it is left as a paused listening is.
                if (step && autoSearchJob == null && !playWhenReady) leaveForeground()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                autoSearchJob = null
                android.util.Log.e("QuranAuto", "Cannot resolve voice playback", error)
                autoFailure(getString(R.string.quran_auto_search_failed))
            }
        }
        autoSearchJob = job; job.start()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // A killed service never restarts playback on its own.
        if (intent == null) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        if (intent.action != null) cancelAutoSearch()
        val requestedList = if (intent.action == ACTION_PLAYLIST) QuranPlaylist.decode(intent.getStringExtra(EXTRA_PLAYLIST)) else null
        val sharedReviewAudio = requestedList?.let { autoReview.owns(it.requestId) } == true
        if (intent.action in setOf(ACTION_PLAY, ACTION_PLAYLIST, ACTION_RECITER, ACTION_REPEAT_OFF, ACTION_REPEAT_HERE) && !sharedReviewAudio) {
            autoReview.leaveForListening()
            usePhoneMode()
        }
        when (intent.action) {
            ACTION_PLAY -> {
                ensureForeground(startRequested = startId != 0)
                val surah = intent.getIntExtra(EXTRA_SURAH, 1)
                val ayah = intent.getIntExtra(EXTRA_AYAH, 0).takeIf { it > 0 }
                val position = if (intent.hasExtra(EXTRA_POSITION)) intent.getLongExtra(EXTRA_POSITION, 0L) else null
                // Listening from a chosen place replaces any earlier repetition or drill, and the place it left; a surah
                // started anew repeats again as chosen.
                playlist = null
                returnPlace = null
                backHome = false
                finishedList = null
                preferences.edit().remove(KEY_FINISHED_SURAH).apply()
                repeat = repeatRange(intent, intent.getIntExtra(EXTRA_REPEAT_FROM_SURAH, surah), ayah)
                repeatRound = if (repeat != null) intent.getIntExtra(EXTRA_REPEAT_ROUND, 1).coerceAtLeast(1) else 1
                load(
                    intent.getStringExtra(EXTRA_RECITER) ?: QuranAudioController.DEFAULT_RECITER_ID,
                    surah,
                    if (position != null) null else ayah,
                    autoPlay = intent.getBooleanExtra(EXTRA_AUTOPLAY, true),
                    positionMs = position,
                )
            }
            ACTION_PLAYLIST -> requestedList?.let { list ->
                ensureForeground(startRequested = startId != 0)
                // The listener's own place, kept to come back to: never a drill's, nor the rest after one. A place waiting
                // for its download is theirs too, and still waits after the drill.
                val current = QuranAudioController.state.value
                val own = playlist == null && (finishedList == null || backHome)
                if (own && returnPlace == null && current.surah != null) {
                    if (prepared && !seeking) refreshPosition()
                    val now = QuranAudioController.state.value
                    returnPlace = QuranReturnPlace(now.reciterId, current.surah, now.positionMs, now.repeat?.encode(now.repeatRound.coerceAtLeast(1)),
                        current.notDownloaded)
                }
                backHome = false
                finishedList = null
                playlist = list
                playlistIndex = intent.getIntExtra(EXTRA_PLAYLIST_INDEX, 0).coerceIn(0, list.items.lastIndex)
                playlistRound = list.roundWithin(intent.getIntExtra(EXTRA_PLAYLIST_ROUND, 1))
                repeat = list.items[playlistIndex]
                repeatRound = 1
                val first = list.items[playlistIndex].from
                val restoredSurah = intent.getIntExtra(EXTRA_SURAH, first.surah).takeIf {
                    it in list.items[playlistIndex].from.surah..list.items[playlistIndex].to.surah
                } ?: first.surah
                val restoredPosition = intent.takeIf { it.hasExtra(EXTRA_POSITION) }?.getLongExtra(EXTRA_POSITION, 0L)
                load(intent.getStringExtra(EXTRA_RECITER) ?: QuranAudioController.state.value.reciterId, restoredSurah,
                    first.ayah.takeIf { restoredPosition == null }, autoPlay = intent.getBooleanExtra(EXTRA_AUTOPLAY, true), positionMs = restoredPosition)
            }
            ACTION_REPEAT_OFF -> cancelRepeat()
            ACTION_REPEAT_HERE -> repeatRange(intent, intent.getIntExtra(EXTRA_SURAH, 0), intent.getIntExtra(EXTRA_AYAH, 0).takeIf { it > 0 })
                ?.let { repeatHere(it, intent.getIntExtra(EXTRA_REPEAT_ROUND, 1)) }
            ACTION_SETTINGS -> applySettings()
            ACTION_REFRESH_SILENCE -> refreshSilence()
            ACTION_DISMISS -> dismiss()
            ACTION_RESUME -> {
                val wasForeground = foreground
                ensureForeground(startRequested = startId != 0)
                when {
                    reviewControls -> {
                        autoReview.onPlay()
                        // Play can retry saving an answer or leave a review waiting for input.
                        if (!wasForeground && foreground && !playWhenReady && !autoReview.isPreparingAudio) {
                            leaveForeground()
                        }
                    }
                    autoMode -> resumeAuto()
                    else -> resumePlayback()
                }
            }
            ACTION_PAUSE -> pausePlayback(userInitiated = true)
            ACTION_STOP -> if (reviewControls) autoReview.stop() else if (autoMode) stopAuto() else stopPlayback()
            ACTION_SEEK -> seek(intent.getLongExtra(EXTRA_POSITION, 0L), quiet = intent.getBooleanExtra(EXTRA_QUIET, false) && playWhenReady)
            ACTION_SEEK_VERSE -> seekVerse(intent.getIntExtra(EXTRA_SURAH, 1), intent.getIntExtra(EXTRA_AYAH, 1))
            ACTION_NEXT -> if (reviewControls) autoReview.next() else if (autoReview.listeningOnly || playlist != null) adjacentVerse(true) else if (autoMode) adjacentAuto(true) else adjacentVerse(true)
            ACTION_PREVIOUS -> if (reviewControls) autoReview.previous() else if (autoReview.listeningOnly || playlist != null) adjacentVerse(false) else if (autoMode) adjacentAuto(false) else adjacentVerse(false)
            ACTION_SKIP_DRILL_PAUSE -> {
                val current = QuranAudioController.state.value
                // A tap racing the timer, or delivered twice, must not skip the following passage or question.
                if (gapUntil > 0L && current.drillPauseStep() != null &&
                    playlist == QuranPlaylist.decode(intent.getStringExtra(EXTRA_PLAYLIST)) &&
                    playlistIndex == intent.getIntExtra(EXTRA_PLAYLIST_INDEX, -1) &&
                    playlistRound == intent.getIntExtra(EXTRA_PLAYLIST_ROUND, -1)) endGap()
            }
            ACTION_RECITER -> intent.getStringExtra(EXTRA_RECITER)?.let { id ->
                val current = QuranAudioController.state.value
                current.surah?.let { surah -> load(id, surah, current.ayah, autoPlay = playWhenReady) }
            }
        }
        if (player == null && loadJob?.isActive != true && QuranAudioController.state.value.surah == null) stopSelf(startId)
        return START_NOT_STICKY
    }

    private fun repeatRange(intent: Intent, surah: Int, ayah: Int?): QuranRepeatRange? {
        val toSurah = intent.getIntExtra(EXTRA_REPEAT_TO_SURAH, 0)
        if (toSurah == 0 || ayah == null) return null
        return QuranRepeatRange(
            QuranVerseReference(surah, ayah),
            QuranVerseReference(toSurah, intent.getIntExtra(EXTRA_REPEAT_TO_AYAH, 0)),
            intent.getIntExtra(EXTRA_REPEAT_TIMES, 0).takeIf { it > 0 },
        ).takeIf { it.isValid }
    }

    private fun load(reciterId: String, surah: Int, ayah: Int?, autoPlay: Boolean, positionMs: Long? = null) {
        cancelAutoSearch()
        val reciter = QuranAudioController.reciters.firstOrNull { it.id == reciterId }
        if (reciter == null || surah !in 1..114) {
            fail("هذه التلاوة غير متاحة.")
            return
        }
        explicitStop = false
        finishedList = null
        finishedRange = null
        clearGap()
        currentVerse = ayah
        verseRound = 1
        verseEndHandled = null
        val request = ++generation
        loadJob?.cancel()
        releasePlayer()
        // Keep the same focus grant between chapters; returning it briefly can restart
        // another app's music during our asynchronous preparation of the next recording.
        if (!autoPlay || !focusRequested) abandonFocus()
        recording = null
        pendingSeekMs = positionMs
        if (!playWhenReady || !autoPlay) volumeReminderChecked = false
        playWhenReady = autoPlay
        if (!autoPlay) resumeAfterFocusGain = false
        publish(QuranPlaybackState(reciterId = reciterId, surah = surah, loading = true, positionMs = positionMs ?: 0L))
        if (autoPlay) ensureForeground()
        loadJob = scope.launch {
            try {
                val (allRecordings, names, audio) = withContext(ioDispatcher) {
                    val timings = QuranRecitationTimings.load(applicationContext, reciter)
                    val chapters = QuranRepository.load(applicationContext).surahs
                    require(chapters.size == timings.size && chapters.zip(timings).all { (chapter, track) ->
                        chapter.verseCount == track.timings.size
                    }) { "Mushaf and recitation numbering differ" }
                    val path = timings[surah - 1].assetPath
                    // Null until the chapter's pack is downloaded; a recording no pack holds cannot come at all.
                    val audio = QuranAssets.resolve(applicationContext, path)
                    require(audio != null || QuranAssets.downloadable(applicationContext, path)) { "No source for $path" }
                    Triple(timings, chapters.map { it.name }, audio)
                }
                if (request != generation) return@launch
                recordings = allRecordings
                surahNames = names
                val track = allRecordings[surah - 1]
                // «سورة … كلها» is kept for every surah listened to, unless chosen verses or a drill are recited, or this
                // surah's counted passes are over: its rest goes on as ordinary recitation, after a restart too.
                if (repeat == null && playlist == null && (autoMode || preferences.getInt(KEY_FINISHED_SURAH, 0) != surah)) {
                    surahRepeat(track)?.let { repeat = it; repeatRound = 1 }
                }
                if (audio == null) {
                    recording = track
                    // Resuming after the download starts from the verse that was asked for.
                    awaitDownload(track, pendingSeekMs ?: ayah?.let(track::startOf) ?: 0L)
                    return@launch
                }
                repeat?.let { range ->
                    requireNotNull(allRecordings[range.from.surah - 1].startOf(range.from.ayah)) { "Unknown verse" }
                    requireNotNull(allRecordings[range.to.surah - 1].endOf(range.to.ayah)) { "Unknown verse" }
                }
                recording = track
                // A repetition asked from its first verse starts where its pass starts: a whole surah, at its opening.
                val passStart = repeat?.takeIf { it.from == QuranVerseReference(surah, ayah ?: 0) }?.let(track::repeatWindow)?.startMs
                if (ayah != null && pendingSeekMs == null) pendingSeekMs = passStart ?: requireNotNull(track.startOf(ayah)) { "Unknown verse" }
                publish(QuranAudioController.state.value.copy(durationMs = track.durationMs, introEndMs = track.timings.first().startMs))
                val media = MediaPlayer()
                player = media
                media.setAudioAttributes(audioAttributes)
                media.setWakeMode(applicationContext, PowerManager.PARTIAL_WAKE_LOCK)
                audio.attachTo(media, applicationContext)
                media.setOnPreparedListener { loaded ->
                    if (player !== loaded || request != generation) return@setOnPreparedListener
                    prepared = true
                    val actualDuration = loaded.duration.toLong()
                    if (abs(actualDuration - track.durationMs) > 2_000L) {
                        fail("ملف التلاوة لا يطابق توقيت الآيات.")
                        return@setOnPreparedListener
                    }
                    publish(QuranAudioController.state.value.copy(durationMs = actualDuration, loading = false))
                    // A repeated range never starts outside its verses, even from a saved or queued position of 0.
                    val window = repeat?.let(track::repeatWindow)
                    // A passage saved at the end of its last verse finished that pass: count it, then start the next.
                    val savedTarget = pendingSeekMs
                    if (window != null && savedTarget != null && savedTarget >= window.endMs - VerseEndEarlyMs - 1L) {
                        when (val step = repeat!!.afterPass(repeatRound)) {
                            is QuranRepeatStep.Again -> repeatRound = step.round
                            QuranRepeatStep.Finished -> repeatRound = 1
                        }
                        pendingSeekMs = window.startMs
                        restoredEndHandled = null
                    }
                    val target = (pendingSeekMs ?: window?.startMs)?.let { window?.clamp(it) ?: it }
                        // A place past the last verse recites the chapter, or the passage, again; a place inside
                        // the last verse plays what is left of it, as a running service would.
                        ?.let { if (it >= (window?.endMs?.minus(1L) ?: track.timings.last().endMs)) window?.startMs ?: 0L else it }
                    pendingSeekMs = null
                    if (target != null && target > 0L) {
                        // Moving to the place restored is no new choice: a drill just ended stays shown as ended.
                        val ended = finishedList
                        seek(target)
                        finishedList = ended
                        publish(QuranAudioController.state.value)
                        // seek() starts the verse's count afresh; a verse end handled before a restart is not handled twice.
                        restoredEndHandled?.takeIf { it == track.ayahAt(target) }?.let { verse ->
                            currentVerse = verse
                            verseEndHandled = verse
                        }
                        restoredEndHandled = null
                    }
                    else if (playWhenReady) startPrepared()
                    else {
                        refreshPosition()
                        if (autoMode) persistPosition()
                        leaveForeground()
                    }
                }
                media.setOnSeekCompleteListener { loaded ->
                    if (player !== loaded || request != generation) return@setOnSeekCompleteListener
                    seeking = false
                    val queuedTarget = pendingSeekMs
                    val queuedQuiet = pendingSeekQuiet && playWhenReady
                    pendingSeekMs = null
                    pendingSeekQuiet = true
                    if (queuedTarget != null) {
                        seek(queuedTarget, quiet = queuedQuiet)
                        return@setOnSeekCompleteListener
                    }
                    publish(QuranAudioController.state.value.copy(loading = false))
                    refreshPosition()
                    // A paused seek is where a later resume starts, e.g. the rewind after the last counted pass.
                    if (playWhenReady) startPrepared() else { persistPosition(); leaveForeground() }
                }
                media.setOnCompletionListener { loaded ->
                    if (player !== loaded || request != generation) return@setOnCompletionListener
                    // A seek already under way supersedes the end of the file; a repeated pass is counted once.
                    if (seeking) return@setOnCompletionListener
                    val range = repeat
                    // The last verse can run to the very end of the file, before a poll sees its end: its repeats and
                    // the sleep timer are handled here then. A repeat recites it again; the timer stops at its end.
                    if (range == null) {
                        val last = track.timings.last().ayah
                        if (currentVerse == last && verseEndHandled != last) {
                            val listening = this@QuranPlaybackService.listening
                            val sleep = listening.sleep
                            val sleepHere = sleep != null && when (sleep.kind) {
                                QuranSleep.Kind.Minutes -> QuranAudioController.elapsedNow() >= sleep.untilElapsedMs
                                else -> sleep.verse == QuranVerseReference(track.number, last)
                            }
                            verseEndHandled = last
                            // No silence after it: the file has ended, and the next chapter or the stop follows.
                            when (val step = quranVerseEnd(if (playlist != null) 1 else listening.verseTimes, verseRound, sleepHere, 0f, 0L, 1f)) {
                                is QuranVerseEnd.Again -> {
                                    verseRound = step.round
                                    seek(track.startOf(last) ?: 0L, quiet = true)
                                    currentVerse = last
                                    verseEndHandled = null
                                    publish(QuranAudioController.state.value)
                                    return@setOnCompletionListener
                                }
                                QuranVerseEnd.Sleep -> {
                                    if (sleepHere) QuranAudioController.clearSleep()
                                    verseRound = 1
                                    // Rest on the last verse, its end handled, as at any verse end: a later play goes on
                                    // to the next chapter rather than reciting this one again.
                                    pausePlayback(userInitiated = true)
                                    track.endOf(last)?.let { seek(minOf(it, loaded.duration.toLong()) - 1L, quiet = true) }
                                    currentVerse = last
                                    verseEndHandled = last
                                    return@setOnCompletionListener
                                }
                                else -> verseRound = 1
                            }
                        }
                    }
                    // A drill's passage can end with the file too: its one silence still comes, and the pass ends with
                    // it; one a poll began just before the file ended goes on.
                    if (range != null && playlist != null && track.number == range.to.surah) {
                        if (gapUntil > 0L) return@setOnCompletionListener
                        if (verseEndHandled != range.to.ayah) {
                            currentVerse = range.to.ayah
                            if (handleVerseEnd(track, range.to.ayah)) return@setOnCompletionListener
                        }
                    }
                    // The range's last verse can run to the very end of the file.
                    if (range != null && surah >= range.to.surah) finishRepeatPass()
                    // A passage that goes on into the next chapter goes on, whatever «بعد السورة» says.
                    else if (autoMode) finishAutoSurah(loaded.duration.toLong())
                    else if (surah < 114 && playWhenReady && (range != null || listening.continueAfterSurah)) {
                        load(reciterId, surah + 1, null, autoPlay = true)
                    }
                    else {
                        playWhenReady = false
                        publish(QuranAudioController.state.value.copy(playing = false, ayah = null, positionMs = loaded.duration.toLong()))
                        persistPosition()
                        abandonFocus()
                        leaveForeground()
                    }
                }
                media.setOnErrorListener { loaded, _, _ ->
                    if (player === loaded && request == generation) fail("تعذّر قراءة ملف التلاوة. أعد المحاولة.")
                    true
                }
                media.prepareAsync()
                updateMetadata()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (request == generation) {
                    android.util.Log.e("QuranPlayback", "Cannot load recitation $reciterId/$surah", error)
                    fail("تعذّر تجهيز التلاوة وتوقيت الآيات. أعد المحاولة.")
                }
            }
        }
    }

    private fun resumePlayback() {
        if (!playWhenReady) volumeReminderChecked = false
        if (player != null || loadJob?.isActive == true) {
            playWhenReady = true
            resumeAfterFocusGain = false
            if (prepared && !seeking) {
                val current = QuranAudioController.state.value
                if (current.durationMs > 0L && current.positionMs >= current.durationMs) seek(0L)
                else startPrepared()
            }
        } else {
            val current = QuranAudioController.state.value
            val surah = current.surah ?: preferences.getInt(EXTRA_SURAH, 0).takeIf { it in 1..114 }
            if (surah == null) { stopPlayback(); return }
            // A new service instance continues the repetition the previous one was reciting.
            val saved = if (current.surah != null) current.repeat?.let { it to current.repeatRound }
                else decodeQuranRepeat(preferences.getString(KEY_REPEAT, null))
            repeat = saved?.first
            repeatRound = saved?.second?.coerceAtLeast(1) ?: 1
            val reciterId = if (current.surah != null) current.reciterId else preferences.getString(EXTRA_RECITER, null)
            val position = if (current.surah != null) current.positionMs else preferences.getLong(EXTRA_POSITION, 0L)
            restoredEndHandled = preferences.getInt(KEY_END_HANDLED, 0).takeIf { it > 0 }
            load(reciterId ?: QuranAudioController.DEFAULT_RECITER_ID, surah, null, autoPlay = true, positionMs = position)
        }
    }

    private fun startPrepared() {
        val media = player ?: return
        if (!prepared || seeking || !playWhenReady || resumeAfterFocusGain) return
        if (alarmIsActive()) {
            pauseForAlarm()
            return
        }
        // In total silence nothing would be heard, and the recitation would be heard later, when the silence ends.
        if (silenced()) {
            pauseForSilence()
            return
        }
        ensureForeground()
        if (!hasFocus) {
            focusRequested = true
            hasFocus = audioManager.requestAudioFocus(focusRequest) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
        if (!hasFocus) {
            abandonFocus()
            playWhenReady = false
            publish(QuranAudioController.state.value.copy(playing = false, loading = false, error = "الصوت مشغول الآن بمكالمة أو بتطبيق آخر. أعد المحاولة."))
            leaveForeground()
            return
        }
        try {
            media.start()
            // Silence and alarms were checked above: only the media volume needs the listener's attention now.
            if (!volumeReminderChecked) {
                volumeReminderChecked = true
                if (audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) == 0 ||
                    audioManager.isStreamMute(AudioManager.STREAM_MUSIC)) {
                    Toast.makeText(this, R.string.quran_media_muted_reminder, Toast.LENGTH_LONG).show()
                }
            }
            finishedList = null
            finishedRange = null
            applySpeed(media)
            publish(QuranAudioController.state.value.copy(playing = true, loading = false, error = null, interruption = null))
            refreshPosition()
            persistPosition()
            // The end of a repeated range may be milliseconds away.
            pollWake.trySend(Unit)
        } catch (error: IllegalStateException) {
            fail("تعذّر تشغيل التلاوة. أعد المحاولة.")
        }
    }

    private fun pausePlayback(userInitiated: Boolean, temporaryFocusLoss: Boolean = false) {
        cancelAutoSearch()
        if (userInitiated || !temporaryFocusLoss) {
            playWhenReady = false
            resumeAfterFocusGain = false
        }
        // Pausing during the silence after a verse rests at that verse's end; play goes on from there.
        if (gapUntil > 0L) clearGap()
        if (prepared) runCatching { player?.let { if (it.isPlaying) it.pause() } }
        if (!seeking) refreshPosition()
        publish(QuranAudioController.state.value.copy(playing = false))
        persistPosition()
        if (!temporaryFocusLoss) {
            abandonFocus()
            leaveForeground()
        }
    }

    private fun alarmIsActive(): Boolean = WakeAlarmQueueHolder.queue.current != null || AwakeCheckService.isRunning.value

    private fun pauseForAlarm() {
        // Require an explicit play action once the alarm ends; never resume over it.
        pausePlayback(userInitiated = true)
        publish(QuranAudioController.state.value.copy(interruption = QuranInterruption.Alarm))
    }

    private fun silenced(): Boolean = quranPhoneSilenced(this)

    /** When the place paused for the silence was last said again: see [refreshSilence]. */
    private var nextSilenceCheck = 0L

    /** The place paused for the silence says it again: cleared once the phone is heard, its cause anew while silent. */
    private fun refreshSilence() {
        nextSilenceCheck = SystemClock.elapsedRealtime() + SilenceCheckMs
        val refreshed = quranSilenceRefreshed(this, QuranAudioController.state.value) ?: return
        // Holding no place yet, just created: its own empty repetition must not replace the one kept.
        if (player == null && loadJob?.isActive != true) QuranAudioController.publish(refreshed) else publish(refreshed)
    }

    /**
     * The phone went silent: muted, the recitation would go on unheard, and a loop would be heard again when the silence
     * ends, maybe still in the prayer. It stops at its place instead, with its repetition, and waits for the listener's
     * play, as after an alarm.
     */
    private fun pauseForSilence() {
        pausePlayback(userInitiated = true)
        publish(QuranAudioController.state.value.copy(interruption = QuranInterruption.Silence, silence = quranSilenceNotice(this)))
    }

    private fun onFocusChanged(change: Int) {
        // Ignore queued focus callbacks after an explicit pause/stop abandoned this request.
        if (!focusRequested) return
        when (change) {
            AudioManager.AUDIOFOCUS_GAIN -> {
                hasFocus = true
                if (resumeAfterFocusGain && playWhenReady) {
                    resumeAfterFocusGain = false
                    startPrepared()
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                hasFocus = false
                resumeAfterFocusGain = playWhenReady
                pausePlayback(userInitiated = false, temporaryFocusLoss = true)
            }
            AudioManager.AUDIOFOCUS_LOSS -> {
                hasFocus = false
                pausePlayback(userInitiated = false)
                publish(QuranAudioController.state.value.copy(interruption = QuranInterruption.OtherAudio))
            }
        }
    }

    /** [quiet] keeps the controls steady while a repeated range silently returns to its start. */
    private fun seek(positionMs: Long, quiet: Boolean = false) {
        finishedList = null
        finishedRange = null
        val current = QuranAudioController.state.value
        val held = recording?.takeIf { it.number == current.surah }
        if (player == null && loadJob?.isActive != true && !playWhenReady && held != null) {
            // No recording loaded or loading, and none to play: a place restored, left by the car's Stop, or waiting for
            // its download. The place shown moves, and Play starts from there.
            val duration = current.durationMs.takeIf { it > 0L } ?: held.durationMs
            val bounded = positionMs.coerceIn(0L, (duration - 1L).coerceAtLeast(0L))
            val target = current.repeatWindow?.clamp(bounded) ?: bounded
            verseEndHandled = null
            val moved = current.copy(positionMs = target, ayah = held.ayahAt(target))
            if (current.restored) {
                // Still the place kept, as after the car's Stop: the reader goes on showing it as one.
                QuranAudioController.publish(moved)
                updateMetadata(postNotification = false)
                updateSession()
            } else publish(moved)
            persistPosition(held = true)
            return
        }
        // Read by the load under way, once its recording is ready.
        if (!prepared) { pendingSeekMs = positionMs.coerceAtLeast(0L); return }
        val media = player ?: return
        // The silence after a verse ends with any move; the state is read once it is cleared.
        val pausedAfter = QuranAudioController.state.value.gapAfter.takeIf { gapUntil > 0L }
        if (gapUntil > 0L) clearGap()
        val now = QuranAudioController.state.value
        val bounded = positionMs.coerceIn(0L, (now.durationMs - 1L).coerceAtLeast(0L))
        val target = now.repeatWindow?.clamp(bounded) ?: bounded
        val targetVerse = recording?.ayahAt(target)
        // Another verse starts its own count of recitations.
        if (targetVerse != currentVerse) verseRound = 1
        // Back before the verse's stop, e.g. a skip back from its pause, its end comes again.
        val beforeStop = targetVerse?.let { recording?.stopOf(it) }?.let { target < it - VerseEndEarlyMs } == true
        if (!quiet || targetVerse != currentVerse || beforeStop) verseEndHandled = null
        if (pausedAfter != null && targetVerse == pausedAfter) {
            // Back into the verse whose silence was under way: its end brings the silence again,
            // not another round of its repetitions.
            verseEndHandled = null
            val times = if (playlist != null) 1 else listening.verseTimes
            if (times > 0) verseRound = times
        }
        currentVerse = targetVerse ?: currentVerse.takeIf { quiet }
        if (seeking) {
            // MediaPlayer may queue native seeks. Keep only the newest target ourselves,
            // so an earlier completion cannot restart audio at an obsolete position.
            pendingSeekQuiet = (pendingSeekMs == null || pendingSeekQuiet) && quiet
            pendingSeekMs = target
            publish(now.copy(positionMs = target, ayah = if (quiet) targetVerse else null))
            return
        }
        try {
            // pause() is invalid in Prepared; initial verse playback seeks before start().
            if (media.isPlaying) media.pause()
            seeking = true
            publish(
                if (quiet) now.copy(positionMs = target, ayah = targetVerse)
                else now.copy(playing = false, loading = true, positionMs = target, ayah = null),
            )
            media.seekTo(target, MediaPlayer.SEEK_CLOSEST)
        } catch (error: IllegalStateException) {
            fail("تعذّر الانتقال داخل التلاوة.")
        }
    }

    private fun seekVerse(surah: Int, ayah: Int, quiet: Boolean = false) {
        if (surah !in 1..114 || ayah < 1) return
        // Going to a verse outside the repeated range ends the repetition, and a drill with it: the reader chose a new
        // place, which the drill's old one no longer replaces.
        if (repeat?.contains(QuranVerseReference(surah, ayah)) == false) {
            repeat = null
            repeatRound = 1
            if (playlist != null) returnPlace = null
            playlist = null
        }
        val current = QuranAudioController.state.value
        val track = recording
        verseRound = 1
        if (current.surah == surah && track != null) {
            // Refresh the range's bounds before seek() reads them.
            publish(current)
            track.startOf(ayah)?.let {
                seek(it, quiet)
                currentVerse = ayah
                verseEndHandled = null
            }
        } else load(current.reciterId, surah, ayah, autoPlay = playWhenReady)
    }

    /**
     * The verse after or before the one heard. Back, past [restartAfterMs] of a verse, the same verse again, as the
     * button goes; with none, always the verse before, as «الآية السابقة» said asks.
     */
    private fun adjacentVerse(next: Boolean, restartAfterMs: Long? = QuranRestartVerseAfterMs) {
        // In a drill, previous and next move between its passages, from the lock screen too.
        playlist?.let { list ->
            val step = if (next) list.after(playlistIndex, playlistRound) else list.before(playlistIndex, playlistRound)
            if (step is QuranPlaylistStep.Item) playItem(step.index, step.round, quiet = false)
            return
        }
        val track = recording ?: return
        val current = QuranAudioController.state.value
        val position = current.positionMs
        val verse = if (next) {
            val target = track.timings.firstOrNull { it.startMs > position }
            when {
                target != null -> QuranVerseReference(track.number, target.ayah)
                track.number < 114 -> QuranVerseReference(track.number + 1, 1)
                else -> QuranVerseReference(track.number, track.timings.last().ayah)
            }
        } else when (val previous = track.previousTarget(position, pausedAfter = current.gapAfter, restartAfterMs = restartAfterMs)) {
            // Within the first moments of a verse it goes to the one before; later, it hears the same verse again.
            is QuranPreviousTarget.Verse -> QuranVerseReference(track.number, previous.ayah)
            QuranPreviousTarget.PreviousChapter -> {
                val before = recordings.getOrNull(track.number - 2)
                if (before != null) QuranVerseReference(before.number, before.timings.last().ayah)
                else QuranVerseReference(track.number, track.timings.first().ayah)
            }
        }
        // Skipping stays inside a repeated range: past its end the pass is over, counted as one; before its start it
        // starts again, a whole surah from its opening.
        repeat?.takeIf { verse !in it }?.let { range ->
            if (verse > range.to) finishRepeatPass() else seekRangeStart(range, quiet = false)
            return
        }
        // A car listening goes past the surah in its own list, as Next and Previous do: never to a recording outside it or
        // not on the phone.
        if (autoMode && verse.surah != track.number) {
            adjacentAuto(verse.surah > track.number, atLastVerse = verse.surah < track.number)
            return
        }
        seekVerse(verse.surah, verse.ayah)
    }

    /** One pass over the repeated range ended, at its last verse's boundary or at the end of the file. */
    private fun finishRepeatPass() {
        playlist?.let { list ->
            when (val step = list.afterPass(playlistIndex, playlistRound, repeatRound)) {
                // The same passage again, «اسمع كل موضع 3 مرات»: its recitations are counted as a repeat's passes.
                is QuranPlaylistStep.Item -> if (step.pass > 1) repeat?.let { range ->
                    repeatRound = step.pass
                    seekRangeStart(range, quiet = playWhenReady)
                } else playItem(step.index, step.round, quiet = playWhenReady)
                QuranPlaylistStep.Finished -> {
                    // Over: back to the listener's own place, paused, «انتهى التدريب» said with it.
                    returnPlace?.let { back ->
                        goBack(back, ended = list)
                        return
                    }
                    // With no place to go back to, it rests after its last verse, that verse's end handled, and play goes
                    // on from there as ordinary recitation; «أعده» recites the list again. Never the whole list again on a play.
                    val last = list.items.last().to
                    playlist = null
                    repeat = null
                    repeatRound = 1
                    pausePlayback(userInitiated = true)
                    recording?.takeIf { it.number == last.surah }?.stopOf(last.ayah)?.let { stop ->
                        seek(stop - 1L, quiet = true)
                        currentVerse = last.ayah
                        verseEndHandled = last.ayah
                    }
                    finishedList = list
                    publish(QuranAudioController.state.value)
                    persistPosition()
                }
            }
            return
        }
        val range = repeat ?: return
        when (val step = range.afterPass(repeatRound)) {
            is QuranRepeatStep.Again -> {
                repeatRound = step.round
                seekRangeStart(range, quiet = playWhenReady)
            }
            QuranRepeatStep.Finished -> {
                // Over: it rests after the last verse, that verse's end handled, «انتهى التكرار» said with it. Play goes on
                // from there as ordinary recitation, and «أعِده» recites the passes again.
                repeat = null
                repeatRound = 1
                pausePlayback(userInitiated = true)
                recording?.takeIf { it.number == range.to.surah }?.stopOf(range.to.ayah)?.let { stop ->
                    seek(stop - 1L, quiet = true)
                    currentVerse = range.to.ayah
                    verseEndHandled = range.to.ayah
                }
                finishedRange = range
                // A whole surah repeated by «سورة … كلها» is not repeated again by loading it once more.
                if (range.isWholeSurah(verseCountOf(range.from.surah))) preferences.edit().putInt(KEY_FINISHED_SURAH, range.from.surah).apply()
                publish(QuranAudioController.state.value)
                persistPosition()
            }
        }
    }

    /** Where a pass over [range] starts: its window's start, which keeps a whole surah's opening, or its first verse. */
    private fun seekRangeStart(range: QuranRepeatRange, quiet: Boolean) {
        val track = recording
        val start = track?.takeIf { it.number == range.from.surah }?.repeatWindow(range)?.startMs
        if (track == null || start == null) {
            seekVerse(range.from.surah, range.from.ayah, quiet)
            return
        }
        verseRound = 1
        seek(start, quiet)
        currentVerse = track.ayahAt(start)
        verseEndHandled = null
    }

    /** «سورة … كلها» chosen: the surah [track] repeats as a whole, as often as chosen; null when it is recited once. */
    private fun surahRepeat(track: QuranSurahRecording): QuranRepeatRange? {
        val times = listening.surahTimes
        if (times == 1) return null
        val first = track.timings.firstOrNull()?.ayah ?: return null
        val last = track.timings.last().ayah
        return QuranRepeatRange(QuranVerseReference(track.number, first), QuranVerseReference(track.number, last), times.takeIf { it > 0 })
            .takeIf { it.isValid }
    }

    /**
     * The lock screen's repeat button, where no choice can be shown: it repeats the surah being recited, or ends any
     * repetition of the listener's own.
     */
    private fun toggleSurahRepeat() {
        if (playlist != null) return
        if (autoMode || carClients > 0) {
            applyAutoPlaybackMode(autoSettings.copy(repeatSurah = !autoSettings.repeatSurah))
            return
        }
        val listening = this@QuranPlaybackService.listening
        if (repeat != null || listening.verseTimes != 1 || listening.surahTimes != 1) {
            QuranAudioController.updateListening(this) { it.copy(surahTimes = 1, verseTimes = 1) }
            cancelRepeat()
        } else {
            QuranAudioController.updateListening(this) { it.copy(surahTimes = 0) }
            recording?.let(::surahRepeat)?.let { repeatHere(it, 1) }
        }
        updateSession()
    }

    private fun applyAutoPlaybackMode(settings: QuranAutoSettings) {
        autoMode = true
        val repeatChanged = autoSettings.repeatSurah != settings.repeatSurah
        autoSettings = settings
        QuranAutoStore.setSettings(this, settings)
        if (repeatChanged) {
            if (settings.repeatSurah) recording?.let(::surahRepeat)?.let { repeatHere(it, 1) }
            else cancelRepeat()
        }
        updateMetadata(postNotification = foreground)
        updateSession()
    }

    /** Goes to the playlist's passage [index] of round [round]. */
    private fun playItem(index: Int, round: Int, quiet: Boolean) {
        val item = playlist?.items?.getOrNull(index) ?: return
        playlistIndex = index
        playlistRound = round
        repeat = item
        repeatRound = 1
        seekVerse(item.from.surah, item.from.ayah, quiet = quiet && item.from.surah == recording?.number)
    }

    private fun cancelRepeat() {
        if (repeat == null) return
        // A drill ended early goes back to the listener's own place, as when it ends by itself.
        if (playlist != null) returnPlace?.let { back ->
            goBack(back, ended = null)
            return
        }
        playlist = null
        repeat = null
        repeatRound = 1
        refreshSpeed()
        publish(QuranAudioController.state.value)
        persistPosition()
    }

    /**
     * Repeats [range] from where the recitation is, without starting it again: a place outside it goes to its start.
     * [round] is the pass under way, kept when only the count changes.
     */
    private fun repeatHere(range: QuranRepeatRange, round: Int) {
        val track = recording ?: return
        if (track.number !in range.from.surah..range.to.surah) return
        finishedList = null
        finishedRange = null
        playlist = null
        preferences.edit().remove(KEY_FINISHED_SURAH).apply()
        repeat = range
        repeatRound = round.coerceIn(1, range.times ?: Int.MAX_VALUE)
        refreshSpeed()
        val current = QuranAudioController.state.value
        publish(current)
        val window = QuranAudioController.state.value.repeatWindow
        // A place resting at the very end of the range, e.g. after passes just finished, would end a first pass at once.
        if (window != null && (current.positionMs !in window.startMs until window.endMs - VerseEndEarlyMs)) {
            seekRangeStart(range, quiet = playWhenReady)
        }
        persistPosition()
    }

    private fun applySettings() {
        refreshSpeed()
        // A cancelled pause takes effect now; a drill keeps its own pause.
        if (gapUntil > 0L && (playlist?.gapFactor ?: listening.gapFactor) == 0f) endGap()
    }

    /** The speed in force changes at once while playing, e.g. when a drill with its own speed ends. */
    private fun refreshSpeed() {
        val media = player ?: return
        if (prepared && runCatching { media.isPlaying }.getOrDefault(false)) applySpeed(media)
    }

    private fun applySpeed(media: MediaPlayer) {
        val speed = playlist?.speed ?: listening.speed
        runCatching {
            if (media.playbackParams.speed != speed) media.playbackParams = media.playbackParams.setSpeed(speed)
        }
    }

    /** The notification was swiped away while paused: the place is kept, shown in the reader as a saved place. */
    private fun dismiss() {
        if (playWhenReady || QuranAudioController.state.value.playing) return
        if (prepared && !seeking) refreshPosition()
        persistPosition()
        recording?.let(QuranAudioController::rememberTrack)
        QuranAudioController.publish(restoredState())
        explicitStop = true
        ++generation
        loadJob?.cancel()
        releasePlayer()
        abandonFocus()
        stopForeground(STOP_FOREGROUND_REMOVE)
        foreground = false
        notifications.cancel(NOTIFICATION_ID)
        stopSelf()
    }

    /**
     * The place as it stays once no service runs: shown paused, moved verse by verse, resumed by a new
     * service. A drill does not outlive its service, since a new one could recite only its current passage.
     */
    private fun restoredState(): QuranPlaybackState {
        returnPlace?.takeIf { playlist != null }?.let { return returnState(it) }
        val current = QuranAudioController.state.value.copy(playing = false, loading = false, restored = true, finishedRepeat = null)
        return if (current.playlist == null) current.copy(finishedPlaylist = null)
        else current.copy(playlist = null, playlistIndex = 0, playlistRound = 0, repeat = null, repeatRound = 0, repeatWindow = null, finishedPlaylist = null)
    }

    /**
     * The verse being recited reached its stop, before the next one is heard: it is recited again, the sleep timer ends
     * here, a silent pause starts, or the recitation goes on. True when nothing else should act on this poll.
     */
    private fun handleVerseEnd(track: QuranSurahRecording, verse: Int, overshot: Boolean = false): Boolean {
        if (verseEndHandled == verse) return false
        val start = track.startOf(verse) ?: return false
        val end = track.endOf(verse) ?: return false
        val stop = track.stopOf(verse) ?: end
        val listening = this@QuranPlaybackService.listening
        val sleep = listening.sleep
        val sleepHere = sleep != null && when (sleep.kind) {
            QuranSleep.Kind.Minutes -> QuranAudioController.elapsedNow() >= sleep.untilElapsedMs
            else -> sleep.verse == QuranVerseReference(track.number, verse)
        }
        verseEndHandled = verse
        // A drill recites each verse once, with its own speed, and its silence once, after the whole passage.
        val drill = playlist
        val times = if (drill != null) 1 else listening.verseTimes
        val span = repeat?.takeIf { drill != null }?.let { track.drillPauseSpan(it, verse) }
        // After a look-alike, the right passage is said from memory: the silence is long enough for it.
        val answer = drill?.answer?.takeIf { span != 0L && it != repeat }
            ?.let { a -> recordings.getOrNull(a.from.surah - 1)?.drillPauseSpan(a, a.to.ayah) } ?: 0L
        val gap = if (span == 0L) 0f else drill?.gapFactor ?: listening.gapFactor
        val step = quranVerseEnd(times, verseRound, sleepHere, gap, maxOf(span?.takeIf { it > 0L } ?: (end - start), answer), drill?.speed ?: listening.speed)
        return when (step) {
            is QuranVerseEnd.Again -> {
                verseRound = step.round
                seek(start, quiet = true)
                currentVerse = verse
                verseEndHandled = null
                publish(QuranAudioController.state.value)
                true
            }
            QuranVerseEnd.Sleep -> {
                // The listener's own timer ends here.
                if (sleepHere) QuranAudioController.clearSleep()
                verseRound = 1
                pausePlayback(userInitiated = true)
                // Rest on the verse that ended, not on the first moments of the next one, with its end
                // already handled: play goes on to the next verse instead of hearing this end again.
                if (overshot) seek(stop - 1L, quiet = true)
                currentVerse = verse
                verseEndHandled = verse
                true
            }
            is QuranVerseEnd.Pause -> {
                verseRound = 1
                startGap(verse, step.durationMs)
                true
            }
            QuranVerseEnd.Continue -> {
                verseRound = 1
                false
            }
        }
    }

    private fun startGap(verse: Int, durationMs: Long) {
        val media = player ?: return
        runCatching { if (media.isPlaying) media.pause() }
        gapUntil = QuranAudioController.elapsedNow() + durationMs
        val current = QuranAudioController.state.value
        publish(current.copy(ayah = verse, gapAfter = verse, gapRemainingMs = durationMs, gapTotalMs = durationMs))
    }

    private fun tickGap() {
        val left = gapUntil - QuranAudioController.elapsedNow()
        if (left <= 0L) endGap()
        else publish(QuranAudioController.state.value.copy(gapRemainingMs = left))
    }

    /** The listener's timer is set to end after [verse], its page or its surah, rather than after some minutes. */
    private fun sleepNames(track: QuranSurahRecording, verse: Int): Boolean =
        listening.sleep
            ?.let { it.kind != QuranSleep.Kind.Minutes && it.verse == QuranVerseReference(track.number, verse) } == true

    /** The silence after a verse ended: the passage starts again at its end, otherwise recitation goes on. */
    private fun endGap() {
        val verse = QuranAudioController.state.value.gapAfter
        clearGap()
        val range = repeat
        val track = recording
        // A timer set for this verse during its silence, after its end was handled: it ends here.
        if (track != null && verse != null && sleepNames(track, verse)) {
            QuranAudioController.clearSleep()
            pausePlayback(userInitiated = true)
            return
        }
        if (range != null && track != null && verse != null && track.number == range.to.surah && verse == range.to.ayah) {
            finishRepeatPass()
            return
        }
        if (playWhenReady) startPrepared()
    }

    private fun clearGap() {
        if (gapUntil == 0L && QuranAudioController.state.value.gapAfter == null) return
        gapUntil = 0L
        val current = QuranAudioController.state.value
        publish(current.copy(gapAfter = null, gapRemainingMs = 0L, gapTotalMs = 0L))
    }

    private fun refreshPosition(checkRepeat: Boolean = false) {
        val media = player ?: return
        if (!prepared || seeking) return
        if (gapUntil > 0L) {
            if (checkRepeat) tickGap()
            return
        }
        val actual = runCatching { media.currentPosition.toLong() }.getOrNull() ?: return
        val track = recording
        if (checkRepeat && track != null && QuranAudioController.state.value.playing) {
            // Before following the verse now heard: a poll that lands just past a verse's stop, possibly already in
            // the next verse, still handles that end once.
            val verse = currentVerse
            val stop = verse?.let(track::stopOf)
            if (verse != null && stop != null && actual >= stop - VerseEndEarlyMs && actual < stop + LateVerseEndMs &&
                handleVerseEnd(track, verse, overshot = actual >= stop)) return
            // A timer set for this verse once its stop was handled, e.g. while its pause plays: it ends here.
            if (verse != null && stop != null && verseEndHandled == verse && actual >= stop - VerseEndEarlyMs && sleepNames(track, verse)) {
                QuranAudioController.clearSleep()
                verseRound = 1
                pausePlayback(userInitiated = true)
                return
            }
        }
        track?.ayahAt(actual)?.let { heard ->
            if (heard != currentVerse) {
                currentVerse = heard
                verseEndHandled = null
            }
        }
        val current = QuranAudioController.state.value
        val window = current.repeatWindow
        if (checkRepeat && current.playing && window != null && actual >= window.endMs - VerseEndEarlyMs && current.surah == repeat?.to?.surah) {
            finishRepeatPass()
            return
        }
        // A verse outside the repeated range is never shown as the one being recited.
        val position = window?.clamp(actual) ?: actual
        publish(current.copy(positionMs = position, ayah = recording?.ayahAt(position)))
        if (position / 10_000L != lastPersistedSecond) {
            lastPersistedSecond = position / 10_000L
            persistPosition()
        }
    }

    /** Every published state carries the service's own repetition, whatever state it was copied from. */
    private fun publish(value: QuranPlaybackState) {
        val range = repeat
        val listening = this@QuranPlaybackService.listening
        val list = playlist
        val state = value.copy(
            restored = false,
            verseRound = if (listening.verseTimes == 1 || value.surah == null || list != null) 0 else verseRound,
            playlist = list,
            playlistIndex = if (list == null) 0 else playlistIndex,
            playlistRound = if (list == null) 0 else playlistRound,
            repeat = range,
            repeatRound = if (range == null) 0 else repeatRound,
            repeatWindow = range?.let { recording?.takeIf { track -> track.number == value.surah }?.repeatWindow(it) },
            finishedPlaylist = finishedList,
            finishedRepeat = finishedRange,
        )
        // Quiet seeks and pause/gap transitions can still carry the old playing flag. Only the player actually
        // running may expose an answer; the same verse is refreshed every minute, also after a long paused clip.
        if (list != null) {
            val today = todayEpochDay()
            learningExposure.heard(
                state, prepared, seeking, runCatching { player?.isPlaying == true }.getOrDefault(false),
                today, SystemClock.elapsedRealtime(),
            )?.let { HifzLearning.recordExposure(applicationContext, it, today) }
        }
        hifzSessions.notePlayback(state)
        QuranAudioController.publish(state)
        val key = "${state.reciterId}:${state.surah}:${state.ayah}:${state.playing}:${state.loading}:${state.error}:${state.notDownloaded}:$range:$repeatRound:${state.interruption}:${state.silence}:${list?.title}:$playlistIndex:$playlistRound:${finishedList?.title}" +
            ":$finishedRange:${state.verseRound}:${listening.verseTimes}:${listening.surahTimes}"
        if (key != notificationKey) {
            notificationKey = key
            // The lock screen's player reads the session: the verse and the repetition go there, with the notification.
            if (state.surah != null) updateMetadata()
            updateSession()
        } else if (state.positionMs / 1_000L != lastSessionSecond) updateSession()
    }

    private fun surahNameOf(surah: Int): String = surahNames.getOrNull(surah - 1).orEmpty()

    private fun verseCountOf(surah: Int): Int? = recordings.getOrNull(surah - 1)?.timings?.lastOrNull()?.ayah

    /** «تتكرّر سورة الملك بلا توقّف», or why the recitation stopped; null when there is nothing to say. */
    private fun repeatLine(current: QuranPlaybackState): String? =
        current.finishedRepeat?.let { quranRepeatEnded(it, ::surahNameOf, ::verseCountOf) }
            ?: quranRepeatSentence(current, listening, ::surahNameOf, ::verseCountOf)

    private fun updateSession(requestError: String? = null) {
        val current = QuranAudioController.state.value
        val review = reviewControls
        val reserveSlots = carClients > 0 && !review && current.surah != null && current.error == null && !current.notDownloaded
        if (reserveSlots != carSkipSlotsReserved) {
            carSkipSlotsReserved = reserveSlots
            session.setExtras(if (reserveSlots) Bundle().apply {
                putBoolean("android.media.playback.ALWAYS_RESERVE_SPACE_FOR.ACTION_SKIP_TO_PREVIOUS", true)
                putBoolean("android.media.playback.ALWAYS_RESERVE_SPACE_FOR.ACTION_SKIP_TO_NEXT", true)
            } else Bundle.EMPTY)
        }
        if (review) {
            val state = autoReview.playbackState()
            session.setPlaybackState(if (requestError == null) state else PlaybackState.Builder(state).setErrorMessage(requestError).build())
            return
        }
        val car = autoMode || carClients > 0
        val empty = car && autoLibrary?.ready?.isEmpty() == true && current.surah == null
        lastSessionSecond = current.positionMs / 1_000L
        val status = when {
            current.error != null || current.notDownloaded || empty -> PlaybackState.STATE_ERROR
            current.loading -> PlaybackState.STATE_BUFFERING
            current.playing -> PlaybackState.STATE_PLAYING
            current.surah != null -> PlaybackState.STATE_PAUSED
            else -> PlaybackState.STATE_NONE
        }
        var actions = PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or
            PlaybackState.ACTION_PLAY_FROM_MEDIA_ID or PlaybackState.ACTION_PLAY_FROM_SEARCH or PlaybackState.ACTION_STOP
        if (current.surah != null) {
            actions = actions or PlaybackState.ACTION_SEEK_TO
            if (car) {
                actions = actions or PlaybackState.ACTION_REWIND
                // Points heard in turn, started in the car or on the phone, move from point to point there too. A
                // surah moves in its list, as the buttons do, and else in the Qur'an's order.
                val list = playlist
                val queue = if (list == null) carList(QuranAutoBrowse.Selection(current.reciterId, current.surah)) else null
                if (if (list != null) list.after(playlistIndex, playlistRound) is QuranPlaylistStep.Item
                    else queue?.next() != null || queue == null && current.surah < 114) actions = actions or PlaybackState.ACTION_SKIP_TO_NEXT
                if (if (list != null) playlistIndex > 0 || playlistRound > 1
                    else queue?.previous() != null || queue == null && current.surah > 1) actions = actions or PlaybackState.ACTION_SKIP_TO_PREVIOUS
            } else actions = actions or PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS
        }
        val builder = PlaybackState.Builder().setActions(actions)
            .setState(status, current.positionMs, if (current.playing) 1f else 0f)
        if (car) {
            QuranAutoBrowse.listeningSelection(current)?.let { addCarListeningActions(builder, it) }
        } else if (current.surah != null) {
            if (playlist == null) {
                val repeating = repeat != null || listening.verseTimes != 1 || listening.surahTimes != 1
                builder.addCustomAction(PlaybackState.CustomAction.Builder(ACTION_TOGGLE_REPEAT,
                    if (repeating) "أوقف التكرار" else "كرّر السورة", R.drawable.ic_quran_repeat).build())
            }
            builder.addCustomAction(PlaybackState.CustomAction.Builder(ACTION_STOP, "إيقاف الاستماع", R.drawable.ic_stop).build())
        }
        val errorMessage = current.error ?: when {
            current.notDownloaded -> getString(R.string.quran_auto_download_required)
            empty -> getString(R.string.quran_auto_no_downloads)
            else -> null
        }
        (requestError ?: errorMessage)?.let(builder::setErrorMessage)
        errorMessage?.let {
            if (car && QuranAutoStore.lastPlace(this) != null) builder.addCustomAction(PlaybackState.CustomAction.Builder(
                ACTION_AUTO_RESUME, getString(R.string.quran_auto_resume_previous), android.R.drawable.ic_media_play).build())
        }
        session.setPlaybackState(builder.build())
    }

    private fun addCarListeningActions(builder: PlaybackState.Builder, selection: QuranAutoBrowse.Selection) {
        val favorite = selection in QuranAutoStore.favorites(this)
        builder.addCustomAction(ACTION_FAVORITE,
            getString(if (favorite) R.string.quran_auto_favorite_remove else R.string.quran_auto_favorite_add),
            if (favorite) R.drawable.ic_quran_auto_favorite else R.drawable.ic_quran_auto_favorite_outline)
        // Kept in its place: dimmed, and doing nothing, while no other recording of this surah is on the phone.
        val library = autoLibrary
        val next = library?.otherReciters(selection)?.firstOrNull()
        when {
            next != null -> builder.addCustomAction(ACTION_NEXT_RECITER, getString(R.string.quran_auto_next_reciter,
                QuranAudioController.reciter(next.reciterId).shortName), R.drawable.ic_quran_auto_reciter)
            // Not read yet, just after the car connected: a press waits for it, then acts.
            library == null -> builder.addCustomAction(ACTION_NEXT_RECITER, getString(R.string.quran_auto_change_reciter),
                R.drawable.ic_quran_auto_reciter)
            else -> builder.addCustomAction(ACTION_NEXT_RECITER, getString(R.string.quran_auto_no_other_reciter),
                R.drawable.ic_quran_auto_reciter_off)
        }
        val (label, icon) = when {
            autoSettings.repeatSurah -> R.string.quran_auto_mode_repeat to R.drawable.ic_quran_auto_repeat_one
            autoSettings.continueQueue -> R.string.quran_auto_mode_queue to R.drawable.ic_quran_auto_queue
            else -> R.string.quran_auto_mode_single to R.drawable.ic_quran_auto_single
        }
        builder.addCustomAction(ACTION_PLAYBACK_MODE, getString(label), icon)
    }

    private fun updateMetadata(postNotification: Boolean = true) {
        if (reviewControls) {
            session.setMetadata(autoReview.metadata())
            if (postNotification) notifications.notify(NOTIFICATION_ID, buildNotification())
            return
        }
        val current = QuranAudioController.state.value
        val reciter = QuranAudioController.reciters.firstOrNull { it.id == current.reciterId }
        val verse = current.ayah?.takeIf { it > 0 && current.surah != null }
        val title = verse?.let { quranVerseLabel(surahNameOf(current.surah ?: 0), it) } ?: surahTitle(current.surah)
        val mediaId = current.surah?.let { QuranAutoBrowse.surahMediaId(current.reciterId, it) }
        val carListening = carClients > 0 && current.surah != null && current.playlist == null
        val status = current.error ?: if (autoQueueFinished) getString(R.string.quran_auto_queue_finished)
            else quranStopReason(current) ?: repeatLine(current) ?: current.playlistProgress()
        val displayTitle = if (carListening) surahTitle(current.surah) else title
        val subtitle = status ?: reciter?.name
        session.setMetadata(MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_MEDIA_ID, mediaId)
            // «الملك · الآية 8» and the repetition under the title, where the lock screen shows them.
            .putString(MediaMetadata.METADATA_KEY_TITLE, title)
            .setQuranPresentation(this, displayTitle, subtitle, inCar = carClients > 0)
            .putString(MediaMetadata.METADATA_KEY_DISPLAY_DESCRIPTION, if (autoMode) autoQueue?.let { "${it.index + 1} / ${it.items.size} · ${reciter?.shortName.orEmpty()}" }
                ?: reciter?.riwaya else reciter?.riwaya)
            // Why it stopped first: the lock screen shows no notification text, and its play is refused while silent.
            .putString(MediaMetadata.METADATA_KEY_ARTIST, if (carListening) reciter?.name else subtitle)
            .putString(MediaMetadata.METADATA_KEY_ALBUM, "القرآن الكريم · ${reciter?.riwaya.orEmpty()}")
            .putLong(MediaMetadata.METADATA_KEY_DURATION, current.durationMs)
            .build())
        if (postNotification) notifications.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun ensureForeground(startRequested: Boolean = false) {
        if (foreground && !startRequested) return
        if (!startRequested) {
            // Auto can begin from a bound-only service. Keep it alive if the browser disconnects.
            startService(Intent(this, QuranPlaybackService::class.java))
        }
        // A new foreground start request can arrive while a different recitation is already playing.
        startForeground(NOTIFICATION_ID, buildNotification())
        foreground = true
    }

    private fun leaveForeground() {
        if (foreground) {
            stopForeground(STOP_FOREGROUND_DETACH)
            foreground = false
        }
        if (QuranAudioController.state.value.surah != null) notifications.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun buildNotification(): Notification {
        val current = QuranAudioController.state.value
        val reciter = QuranAudioController.reciters.firstOrNull { it.id == current.reciterId }
        val active = current.playing || (current.loading && playWhenReady)
        val round = current.playlistProgress() ?: quranRepeatSentence(current, listening, ::surahNameOf, ::verseCountOf)
        // Points heard in turn move from point to point, from the earphones and the steering wheel too.
        val points = current.playlist?.isPointListening == true
        val detail = listOfNotNull(reciter?.name, current.ayah?.let { "الآية $it" }, round).joinToString(" · ")
        return Notification.Builder(this, CHANNEL_ID)
            .setNotificationAppearance(this, R.drawable.ic_tab_quran)
            .setContentTitle(surahTitle(current.surah))
            .setContentText(current.error ?: when {
                current.notDownloaded -> getString(R.string.quran_auto_download_required)
                current.interruption == QuranInterruption.Silence -> (current.silence ?: QuranSilenceNotice.DoNotDisturb).sentence
                current.interruption != null -> "${quranInterruptionText(current.interruption, null)}. اضغط «تشغيل» للمتابعة."
                // Said where the reader may be, the phone in a pocket: why it stopped, and what to do.
                !active && current.finishedPlaylist != null -> "${quranPlaylistEnded(current.finishedPlaylist.title)}. " + when {
                    backHome -> "اضغط «تشغيل» لتتابع استماعك" + (current.ayah?.let { " من ${quranAyah(it)}." } ?: ".")
                    else -> current.ayah?.let { "اضغط «تشغيل» للمتابعة بعد ${quranAyah(it)}." } ?: "اضغط «تشغيل» للمتابعة."
                }
                !active && current.finishedRepeat != null ->
                    "${quranRepeatEnded(current.finishedRepeat, ::surahNameOf, ::verseCountOf)}. اضغط «تشغيل» للمتابعة."
                else -> detail
            })
            .setContentIntent(openReaderIntent())
            .setDeleteIntent(actionIntent(ACTION_DISMISS))
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setOngoing(active)
            .setCategory(Notification.CATEGORY_TRANSPORT)
            .addAction(notificationAction(android.R.drawable.ic_media_previous,
                if (points) "الموضع السابق" else if (autoMode) "السورة السابقة" else "الآية السابقة", ACTION_PREVIOUS))
            .addAction(notificationAction(
                if (active) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (active) "إيقاف مؤقّت" else "تشغيل",
                if (active) ACTION_PAUSE else ACTION_RESUME,
            ))
            .addAction(notificationAction(android.R.drawable.ic_media_next,
                if (points) "الموضع التالي" else if (autoMode) "السورة التالية" else "الآية التالية", ACTION_NEXT))
            .addAction(notificationAction(android.R.drawable.ic_menu_close_clear_cancel, "إيقاف الاستماع", ACTION_STOP))
            .setStyle(Notification.MediaStyle().setMediaSession(session.sessionToken).setShowActionsInCompactView(0, 1, 2))
            .build()
    }

    private fun surahTitle(surah: Int?): String = surah?.let { surahNames.getOrNull(it - 1)?.let { name -> "سورة $name" } } ?: "القرآن الكريم"

    private fun openReaderIntent(): PendingIntent = PendingIntent.getActivity(this, NOTIFICATION_ID,
        Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(MainTabNavigation.EXTRA_DESTINATION, MainTabNavigation.DESTINATION_QURAN),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun actionIntent(action: String): PendingIntent {
        val intent = Intent(this, QuranPlaybackService::class.java).setAction(action)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return if (action == ACTION_RESUME) PendingIntent.getForegroundService(this, 0, intent, flags)
        else PendingIntent.getService(this, 0, intent, flags)
    }

    /** A button of the playback notification that sends [action] to this service. */
    private fun notificationAction(icon: Int, title: String, action: String): Notification.Action =
        Notification.Action.Builder(Icon.createWithResource(this, icon), title, actionIntent(action)).build()

    /** [held]: a place shown with no recording loaded, moved by a seek: kept as a loaded one would be. */
    private fun persistPosition(held: Boolean = false) {
        // During a drill the listener's own place is the one kept, should the service end before it does. One waiting
        // for its download is kept as below: by the phone, never by the car.
        returnPlace?.takeIf { playlist != null }?.let { back ->
            if (back.notDownloaded && (autoMode || carClients > 0)) return
            preferences.edit().putString(EXTRA_RECITER, back.reciterId).putInt(EXTRA_SURAH, back.surah)
                .putLong(EXTRA_POSITION, back.positionMs).putString(KEY_REPEAT, back.repeat).putInt(KEY_END_HANDLED, 0)
                .putLong(KEY_SAVED_AT, System.currentTimeMillis()).apply()
            return
        }
        val state = QuranAudioController.state.value
        val surah = state.surah ?: return
        if (hifzSessions.hasSession && hifzSessions.reviewPlayed.value) return
        val successful = (prepared || held) && !state.loading && !state.notDownloaded && state.error == null
        if ((autoMode || carClients > 0) && !successful) return
        if (autoMode) autoQueue?.takeIf { it.current == QuranAutoBrowse.Selection(state.reciterId, surah) }
            ?.let { QuranAutoStore.saveQueue(this, it) }
        if (playlist == null && successful) QuranAutoStore.remember(this, state)
        preferences.edit().putString(EXTRA_RECITER, state.reciterId).putInt(EXTRA_SURAH, surah)
            .putLong(EXTRA_POSITION, state.positionMs).putString(KEY_REPEAT, repeat?.takeIf { playlist == null && !autoMode }?.encode(repeatRound))
            .putInt(KEY_END_HANDLED, verseEndHandled?.takeIf { it == recording?.ayahAt(state.positionMs) } ?: 0)
            .putLong(KEY_SAVED_AT, System.currentTimeMillis()).apply()
    }

    private fun abandonFocus() {
        focusRequested = false
        audioManager.abandonAudioFocusRequest(focusRequest)
        hasFocus = false
        resumeAfterFocusGain = false
    }

    private fun releasePlayer() {
        prepared = false
        seeking = false
        player?.let { old ->
            old.setOnPreparedListener(null)
            old.setOnSeekCompleteListener(null)
            old.setOnCompletionListener(null)
            old.setOnErrorListener(null)
            old.release()
        }
        player = null
    }

    /**
     * The chapter's recording is not on this device yet. Playback rests, paused, at the chapter so that
     * the reader can download it and resume; the notification stays to say why the recitation stopped.
     */
    private fun awaitDownload(track: QuranSurahRecording, positionMs: Long) {
        playWhenReady = false
        pendingSeekMs = null
        releasePlayer()
        abandonFocus()
        publish(QuranAudioController.state.value.copy(
            playing = false, loading = false, error = null, notDownloaded = true, positionMs = positionMs,
            durationMs = track.durationMs, introEndMs = track.timings.first().startMs,
        ))
        updateMetadata()
        persistPosition()
        leaveForeground()
    }

    private fun fail(message: String) {
        playWhenReady = false
        releasePlayer()
        abandonFocus()
        publish(QuranAudioController.state.value.copy(playing = false, loading = false, error = message))
        stopForeground(STOP_FOREGROUND_REMOVE)
        foreground = false
        notifications.cancel(NOTIFICATION_ID)
        stopSelf()
    }

    /** Back to the listener's own place, paused: after a drill ([ended], said as «انتهى التدريب»), or one ended early. */
    private fun goBack(back: QuranReturnPlace, ended: QuranPlaylist?) {
        returnPlace = null
        playlist = null
        val saved = decodeQuranRepeat(back.repeat)
        repeat = saved?.first
        repeatRound = saved?.second?.coerceAtLeast(1) ?: 1
        pausePlayback(userInitiated = true)
        load(back.reciterId, back.surah, null, autoPlay = false, positionMs = back.positionMs)
        finishedList = ended
        backHome = true
        publish(QuranAudioController.state.value)
        persistPosition()
    }

    /** The place [back] as shown with no service: paused, saved, resumed by a new service. */
    private fun returnState(back: QuranReturnPlace): QuranPlaybackState {
        val track = recordings.getOrNull(back.surah - 1)
        val saved = decodeQuranRepeat(back.repeat)
        track?.let(QuranAudioController::rememberTrack)
        return QuranPlaybackState(
            reciterId = back.reciterId, surah = back.surah, ayah = track?.ayahAt(back.positionMs), positionMs = back.positionMs,
            durationMs = track?.durationMs ?: 0L, introEndMs = track?.timings?.firstOrNull()?.startMs ?: 0L,
            repeat = saved?.first, repeatRound = saved?.second ?: 0, notDownloaded = back.notDownloaded, restored = true,
            savedAtMs = System.currentTimeMillis(),
        )
    }

    private fun stopPlayback() {
        cancelAutoSearch()
        // A drill or a listening to points stopped: the recitation ends, and the listener's own place stays saved, as
        // after a dismiss, rather than going with it.
        returnPlace?.takeIf { playlist != null }?.let { back ->
            persistPosition()
            returnPlace = null
            playlist = null
            finishedList = null
            repeat = null
            repeatRound = 1
            explicitStop = true
            ++generation
            loadJob?.cancel()
            gapUntil = 0L
            playWhenReady = false
            releasePlayer()
            abandonFocus()
            QuranAudioController.publish(returnState(back))
            stopForeground(STOP_FOREGROUND_REMOVE)
            foreground = false
            notifications.cancel(NOTIFICATION_ID)
            stopSelf()
            return
        }
        explicitStop = true
        ++generation
        loadJob?.cancel()
        gapUntil = 0L
        playWhenReady = false
        playlist = null
        finishedList = null
        repeat = null
        repeatRound = 1
        releasePlayer()
        abandonFocus()
        preferences.edit().clear().apply()
        publish(QuranPlaybackState(reciterId = QuranAudioController.state.value.reciterId))
        stopForeground(STOP_FOREGROUND_REMOVE)
        foreground = false
        notifications.cancel(NOTIFICATION_ID)
        stopSelf()
    }

    override fun onDestroy() {
        hifzSessions.notePlayback(QuranAudioController.state.value, force = true)
        autoReview.detach()
        hifzSessions.persistAsync()
        if (hifzSessions.carAudio === autoReview) hifzSessions.carAudio = null
        if (!explicitStop) {
            if (prepared && !seeking) refreshPosition()
            persistPosition()
        }
        ++generation
        scope.cancel()
        releasePlayer()
        abandonFocus()
        unregisterReceiver(noisyReceiver)
        unregisterReceiver(silenceReceiver)
        session.isActive = false
        session.release()
        stopForeground(STOP_FOREGROUND_REMOVE)
        notifications.cancel(NOTIFICATION_ID)
        QuranAudioController.serviceRunning = false
        val current = QuranAudioController.state.value
        // Stopped by the system while paused: the place stays usable without a service, as after a dismiss.
        if (!explicitStop && current.surah != null) {
            recording?.let(QuranAudioController::rememberTrack)
            QuranAudioController.publish(restoredState())
        } else QuranAudioController.publish(current.copy(playing = false, loading = false))
        super.onDestroy()
    }

    /** The listener's place a playlist will come back to; see [returnPlace]. [notDownloaded]: it waits for its download. */
    private data class QuranReturnPlace(val reciterId: String, val surah: Int, val positionMs: Long, val repeat: String?, val notDownloaded: Boolean)

    companion object {
        /** Where the service reads from disk: recordings, timings and the car library. A test holds it back to keep a read under way. */
        @VisibleForTesting internal var ioDispatcher: CoroutineDispatcher = Dispatchers.IO
        internal const val PREFERENCES = "quran_recitation_resume"
        internal const val ACTION_PLAY = "com.tunisianprayertimes.quran.PLAY"
        internal const val ACTION_RESUME = "com.tunisianprayertimes.quran.RESUME"
        internal const val ACTION_PAUSE = "com.tunisianprayertimes.quran.PAUSE"
        internal const val ACTION_STOP = "com.tunisianprayertimes.quran.STOP"
        internal const val ACTION_SEEK = "com.tunisianprayertimes.quran.SEEK"
        internal const val ACTION_SEEK_VERSE = "com.tunisianprayertimes.quran.SEEK_VERSE"
        internal const val ACTION_NEXT = "com.tunisianprayertimes.quran.NEXT"
        internal const val ACTION_PREVIOUS = "com.tunisianprayertimes.quran.PREVIOUS"
        internal const val ACTION_SKIP_DRILL_PAUSE = "com.tunisianprayertimes.quran.SKIP_DRILL_PAUSE"
        internal const val ACTION_RECITER = "com.tunisianprayertimes.quran.RECITER"
        internal const val ACTION_REPEAT_OFF = "com.tunisianprayertimes.quran.REPEAT_OFF"
        internal const val ACTION_REPEAT_HERE = "com.tunisianprayertimes.quran.REPEAT_HERE"
        /** The lock screen's repeat button: a session custom action, never an intent. */
        private const val ACTION_REWIND = "com.tunisianprayertimes.quran.AUTO_REWIND"
        private const val ACTION_FAVORITE = "com.tunisianprayertimes.quran.AUTO_FAVORITE"
        private const val ACTION_PLAYBACK_MODE = "com.tunisianprayertimes.quran.AUTO_PLAYBACK_MODE"
        internal const val ACTION_NEXT_RECITER = "com.tunisianprayertimes.quran.AUTO_NEXT_RECITER"
        private const val ACTION_CONTINUE = "com.tunisianprayertimes.quran.AUTO_CONTINUE"
        private const val ACTION_AUTO_RESUME = "com.tunisianprayertimes.quran.AUTO_RESUME"
        private const val ACTION_TOGGLE_REPEAT = "com.tunisianprayertimes.quran.TOGGLE_REPEAT"
        internal const val ACTION_SETTINGS = "com.tunisianprayertimes.quran.SETTINGS"
        internal const val ACTION_REFRESH_SILENCE = "com.tunisianprayertimes.quran.REFRESH_SILENCE"
        /** How often a place paused for the silence says it again, for the changes no broadcast reports. */
        private const val SilenceCheckMs = 15_000L
        internal const val ACTION_DISMISS = "com.tunisianprayertimes.quran.DISMISS"
        internal const val ACTION_PLAYLIST = "com.tunisianprayertimes.quran.PLAYLIST"
        internal const val EXTRA_PLAYLIST = "playlist"
        internal const val EXTRA_PLAYLIST_INDEX = "playlistIndex"
        internal const val EXTRA_PLAYLIST_ROUND = "playlistRound"
        internal const val EXTRA_QUIET = "quiet"
        internal const val EXTRA_AUTOPLAY = "autoPlay"
        internal const val EXTRA_RECITER = "reciter"
        internal const val EXTRA_SURAH = "surah"
        internal const val EXTRA_AYAH = "ayah"
        internal const val EXTRA_POSITION = "position"
        internal const val EXTRA_REPEAT_TO_SURAH = "repeatToSurah"
        internal const val EXTRA_REPEAT_TO_AYAH = "repeatToAyah"
        internal const val EXTRA_REPEAT_TIMES = "repeatTimes"
        internal const val EXTRA_REPEAT_FROM_SURAH = "repeatFromSurah"
        internal const val EXTRA_REPEAT_ROUND = "repeatRound"
        internal const val KEY_REPEAT = "repeat"
        internal const val KEY_SAVED_AT = "savedAt"
        internal const val KEY_END_HANDLED = "endHandled"
        /** The surah whose counted «سورة … كلها» passes are over; see [finishRepeatPass]. */
        internal const val KEY_FINISHED_SURAH = "finishedSurah"
        /** A verse end is handled this much early, so none of the next verse is heard before a repeat or pause. */
        internal const val VerseEndEarlyMs = 40L
        /** A verse end noticed this late is still handled; later than that, playback jumped elsewhere. */
        private const val LateVerseEndMs = 1_500L
        private const val CHANNEL_ID = "quran_recitation"
        private const val NOTIFICATION_ID = 740_001
    }
}
