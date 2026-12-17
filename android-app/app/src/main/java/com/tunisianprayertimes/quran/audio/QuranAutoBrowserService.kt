@file:Suppress("DEPRECATION") // Android Auto uses the AndroidX legacy media browse protocol.

package com.tunisianprayertimes.quran.audio

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.ApplicationInfo
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.os.IBinder
import android.os.Process
import android.support.v4.media.MediaBrowserCompat.MediaItem
import android.support.v4.media.session.MediaSessionCompat
import android.util.Log
import android.view.accessibility.AccessibilityManager
import androidx.media.MediaBrowserServiceCompat
import androidx.media.utils.MediaConstants
import com.tunisianprayertimes.quran.assets.QuranAssets
import com.tunisianprayertimes.quran.hifz.HifzSessions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Public browsing endpoint. App commands remain on the non-exported playback service. */
open class QuranAutoBrowserService : MediaBrowserServiceCompat() {
    class Blue : QuranAutoBrowserService()
    class Rose : QuranAutoBrowserService()
    class Lilac : QuranAutoBrowserService()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var bound = false
    private var playback: QuranPlaybackService.PlaybackBinder? = null
    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            playback = binder as QuranPlaybackService.PlaybackBinder
            playback?.attachCar()
            setSessionToken(requireNotNull(MediaSessionCompat.Token.fromToken(binder.sessionToken)))
        }

        override fun onServiceDisconnected(name: ComponentName) { playback = null }
    }

    override fun onCreate() {
        super.onCreate()
        bound = bindService(Intent(this, QuranPlaybackService::class.java), connection, BIND_AUTO_CREATE)
        scope.launch {
            observeListeningChanges(this@QuranAutoBrowserService, QuranAudioController.state) {
                notifyChildrenChanged(QuranAutoBrowse.HOME_PARENT_ID)
            }
        }
        scope.launch {
            QuranAutoStore.changes.map { QuranAutoStore.favorites(this@QuranAutoBrowserService) }
                .distinctUntilChanged().drop(1).collect { notifyChildrenChanged(QuranAutoBrowse.FAVORITES_PARENT_ID) }
        }
        scope.launch {
            val sessions = HifzSessions.get(this@QuranAutoBrowserService)
            sessions.initialize()
            sessions.changes.collect { notifyChildrenChanged(QuranAutoReview.PARENT_ID) }
        }
        scope.launch {
            val source = withContext(Dispatchers.IO) { QuranAssets.source(applicationContext) } ?: return@launch
            source.states.map { packs -> packs.mapValues { it.value.status } }
                .distinctUntilChanged().collect { refreshLibrary() }
        }
    }

    // An exported browser can receive explicit start intents, but they never become playback commands.
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        stopSelf(startId)
        return START_NOT_STICKY
    }

    override fun onGetRoot(clientPackageName: String, clientUid: Int, rootHints: Bundle?): BrowserRoot? {
        if (!isAllowedBrowser(clientPackageName, clientUid)) {
            Log.w("QuranAuto", "Rejected media browser $clientPackageName/$clientUid")
            return null
        }
        if (clientPackageName == ANDROID_AUTO) {
            grantUriPermission(clientPackageName, QuranAutoArtwork.baseUri(this),
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PREFIX_URI_PERMISSION)
        }
        return BrowserRoot(QuranAutoBrowse.ROOT_ID, Bundle().apply {
            putBoolean(MediaConstants.BROWSER_SERVICE_EXTRAS_KEY_SEARCH_SUPPORTED, true)
        })
    }

    private fun isAllowedBrowser(clientPackageName: String, clientUid: Int): Boolean {
        if (clientUid == Process.myUid() || clientUid == Process.SYSTEM_UID) return true
        if (packageManager.getPackagesForUid(clientUid)?.contains(clientPackageName) != true) return false
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) return true
        if (clientPackageName in RELEASE_BROWSER_PACKAGES) return true
        return runCatching {
            packageManager.getApplicationInfo(clientPackageName, 0).flags and
                (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
        }.getOrDefault(false)
    }

    private fun listeningGridColumns(): Int? {
        // Auto projects a separate display for its media window. The phone and the map can both
        // be wider than that window. Use a labelled list if the host doesn't expose it.
        val media = getSystemService(DisplayManager::class.java).displays.firstOrNull {
            it.name.contains("$ANDROID_AUTO/$ANDROID_AUTO.media.")
        } ?: return null
        val config = createDisplayContext(media).resources.configuration
        return QuranAutoBrowse.gridColumns(config.screenWidthDp, config.screenHeightDp)
    }

    override fun onLoadChildren(parentId: String, result: Result<MutableList<MediaItem>>) {
        // Auto can fetch the tabs before the media display exists. Measure it only when Auto
        // requests the contents of Listening, while the browser connection is still available.
        val artworkGrid = currentBrowserInfo.packageName == ANDROID_AUTO &&
            !getSystemService(AccessibilityManager::class.java).isTouchExplorationEnabled
        if (parentId == QuranAutoBrowse.ROOT_ID) {
            result.sendResult(QuranAutoBrowse.rootItems(this, artworkGrid).toMutableList())
            return
        }
        val columns = if (artworkGrid && parentId == QuranAutoBrowse.HOME_PARENT_ID) listeningGridColumns() else null
        loadItems(result, "Cannot load browser node $parentId") {
            if (parentId == QuranAutoReview.PARENT_ID) {
                val sessions = HifzSessions.get(this)
                sessions.initialize()
                QuranAutoReview.choices(this, sessions)
            } else withContext(Dispatchers.IO) { loadChildren(parentId, columns) }
        }
    }

    override fun onSearch(query: String, extras: Bundle?, result: Result<MutableList<MediaItem>>) {
        if (query.isBlank()) {
            result.sendResult(mutableListOf())
            return
        }
        loadItems(result, "Cannot search the surah catalogue") {
            withContext(Dispatchers.IO) {
                QuranAutoBrowse.searchItems(this@QuranAutoBrowserService, loadLibrary(), query)
            }
        }
    }

    /** [load] gives null for a node this browser does not have, e.g. one a car kept from an older version. */
    private fun loadItems(result: Result<MutableList<MediaItem>>, errorMessage: String, load: suspend () -> List<MediaItem>?) {
        result.detach()
        scope.launch {
            val items = try {
                load()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e("QuranAuto", errorMessage, error)
                emptyList()
            }
            result.sendResult(items?.toMutableList())
        }
    }

    override fun onLoadItem(itemId: String, result: Result<MediaItem>) {
        val request = QuranAutoBrowse.request(itemId)
        if (request == null) { result.sendResult(null); return }
        result.detach()
        scope.launch {
            val item = try {
                withContext(Dispatchers.IO) {
                    QuranAutoBrowse.listeningItem(this@QuranAutoBrowserService, request.selection,
                        QuranAutoLibrary.load(this@QuranAutoBrowserService), request.source)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e("QuranAuto", "Cannot load browser item $itemId", error)
                null
            }
            result.sendResult(item)
        }
    }

    private fun loadChildren(parentId: String, columns: Int?): List<MediaItem>? {
        if (parentId != QuranAutoBrowse.HOME_PARENT_ID && parentId != QuranAutoBrowse.FAVORITES_PARENT_ID) return null
        val library = loadLibrary()
        return if (parentId == QuranAutoBrowse.HOME_PARENT_ID)
            QuranAutoBrowse.homeItems(this, library, columns, QuranAutoBrowse.listening(QuranAudioController.state.value))
            else QuranAutoBrowse.favoriteItems(this, library)
    }

    private fun loadLibrary(): QuranAutoLibrary {
        val library = QuranAutoLibrary.load(this)
        scope.launch { playback?.libraryReady(library) }
        return library
    }

    private fun refreshLibrary() {
        notifyChildrenChanged(QuranAutoBrowse.HOME_PARENT_ID)
        notifyChildrenChanged(QuranAutoBrowse.FAVORITES_PARENT_ID)
    }

    override fun onDestroy() {
        playback?.detachCar()
        playback = null
        if (bound) unbindService(connection)
        scope.cancel()
        super.onDestroy()
    }

    private companion object {
        const val ANDROID_AUTO = "com.google.android.projection.gearhead"
        val RELEASE_BROWSER_PACKAGES = setOf(
            ANDROID_AUTO,
            "com.google.android.gms",
            "com.google.android.googlequicksearchbox",
            "com.google.android.apps.googleassistant",
        )
    }
}

/**
 * Reloading Listening makes Auto lose the driver's row. While audio is playing the visible
 * catalogue depends on the reciter, not the current surah or position. Keep saving both.
 */
internal suspend fun observeListeningChanges(
    context: Context,
    playback: StateFlow<QuranPlaybackState>,
    onChange: () -> Unit,
) {
    fun content(listening: Boolean): Pair<String?, QuranAutoPlace?> {
        val place = QuranAutoStore.lastPlace(context)
        val reciter = QuranAutoStore.preferredReciter(context) ?: place?.selection?.reciterId
        return reciter to place?.takeUnless { listening }?.copy(savedAtMs = 0)
    }

    var previous = content(QuranAutoBrowse.listening(playback.value))
    val listening = playback.map(QuranAutoBrowse::listening).distinctUntilChanged()
    combine(QuranAutoStore.changes, listening) { _, active -> active }.collectLatest { active ->
        // A track switch briefly pauses the old recording before the new one is ready.
        // Publish a real pause once its saved verse is available.
        delay(300)
        val current = content(active)
        if (previous != current) {
            previous = current
            onChange()
        }
    }
}
