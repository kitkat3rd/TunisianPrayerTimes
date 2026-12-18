@file:Suppress("DEPRECATION") // Android Auto uses the AndroidX legacy media browse protocol.

package com.tunisianprayertimes.quran.audio

import android.content.ContentResolver
import android.content.Context
import android.media.MediaMetadata
import android.net.Uri
import android.os.Bundle
import android.support.v4.media.MediaBrowserCompat.MediaItem
import android.support.v4.media.MediaDescriptionCompat
import androidx.media.utils.MediaConstants
import com.tunisianprayertimes.R
import com.tunisianprayertimes.quran.QuranSurah
import com.tunisianprayertimes.quran.assets.QuranPackStatus
import com.tunisianprayertimes.quran.quranNameKey
import com.tunisianprayertimes.quran.quranSurahsByName
import java.util.Locale

/** Stable browsing IDs. Queue context is explicit, so Next follows the list the driver chose. */
internal object QuranAutoBrowse {
    private val cover = R.drawable.quran_auto_lit_pages
    const val ROOT_ID = "quran/root"
    const val HOME_PARENT_ID = "quran/home"
    const val FAVORITES_PARENT_ID = "quran/favorites"
    const val RESUME_PLAY_ID = "quran/resume/play"
    private const val GRID_SPACE_PREFIX = "$HOME_PARENT_ID/space/"
    const val DOWNLOAD_STATUS = "android.media.extra.DOWNLOAD_STATUS"
    private val SurahId = Regex("^quran/reciter/([a-z0-9-]+)/surah/([1-9][0-9]{0,2})$")
    private val ListId = Regex("^quran/list/(downloaded|favorites|recent)/([a-z0-9-]+)/surah/([1-9][0-9]{0,2})$")

    data class Selection(val reciterId: String, val surah: Int)
    data class Request(val selection: Selection, val source: QuranAutoSource)

    fun surahMediaId(reciterId: String, surah: Int) = "quran/reciter/$reciterId/surah/$surah"
    fun mediaId(selection: Selection, source: QuranAutoSource): String = if (source == QuranAutoSource.Catalogue)
        surahMediaId(selection.reciterId, selection.surah)
        else "quran/list/${source.id}/${selection.reciterId}/surah/${selection.surah}"

    fun request(mediaId: String): Request? {
        val canonical = SurahId.matchEntire(mediaId)
        val listed = ListId.matchEntire(mediaId)
        val reciter = canonical?.groupValues?.get(1) ?: listed?.groupValues?.get(2) ?: return null
        val number = (canonical?.groupValues?.get(2) ?: listed?.groupValues?.get(3))?.toIntOrNull() ?: return null
        if (number !in 1..114 || QuranAudioController.reciters.none { it.id == reciter }) return null
        val source = listed?.groupValues?.get(1)?.let { id -> QuranAutoSource.entries.first { it.id == id } }
            ?: QuranAutoSource.Catalogue
        return Request(Selection(reciter, number), source)
    }

    fun selectionFromMedia(mediaId: String): Selection? = request(mediaId)?.selection

    /** The recording heard in ordinary listening, also while it loads: the car's buttons stay put through a switch. */
    fun listeningSelection(state: QuranPlaybackState): Selection? = state.surah
        ?.takeIf { state.playlist == null && !state.notDownloaded && state.error == null }
        ?.let { Selection(state.reciterId, it) }

    fun rootItems(context: Context, artworkGrid: Boolean): List<MediaItem> = listOf(
        browsable(context, HOME_PARENT_ID, context.getString(R.string.quran_auto_home), R.drawable.ic_play_arrow,
            Bundle().apply {
                putInt(MediaConstants.DESCRIPTION_EXTRAS_KEY_CONTENT_STYLE_PLAYABLE,
                    if (artworkGrid) MediaConstants.DESCRIPTION_EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM
                    else MediaConstants.DESCRIPTION_EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM)
            }),
        browsable(context, QuranAutoReview.PARENT_ID, context.getString(R.string.quran_auto_review),
            R.drawable.ic_tab_quran),
        browsable(context, FAVORITES_PARENT_ID, context.getString(R.string.quran_auto_favorites),
            R.drawable.ic_quran_auto_favorite),
    )

    /**
     * The media browser protocol reports the tab limit, not the grid span. These are the layouts
     * observed in the Desktop Head Unit. Short displays scale the compact four-column layout,
     * and wide panels move the tabs to a side rail. Avoid guessing outside these size classes.
     */
    fun gridColumns(widthDp: Int, heightDp: Int): Int? = when {
        widthDp !in 600..1279 || heightDp <= 0 -> null
        widthDp >= 1200 -> 4
        widthDp >= 1080 -> 3
        widthDp >= 1000 -> 5
        widthDp >= 800 || heightDp <= 400 -> 4
        else -> 3
    }

    // The host already provides Now Playing while a recording is in progress.
    fun listening(state: QuranPlaybackState) = state.playlist == null && (state.playing || state.loading)

    fun homeItems(context: Context, library: QuranAutoLibrary, columns: Int? = null,
        listening: Boolean = false,
    ): List<MediaItem> = buildList {
        library.resume?.takeUnless { listening }?.let { place ->
            val destination = library.resumeDestination(place).first.current
            if (destination in library.ready) {
                val complete = library.completed(place)
                val label = when {
                    !complete -> R.string.quran_auto_resume_title
                    destination == place.selection -> R.string.quran_auto_replay_title
                    else -> R.string.quran_auto_next_title
                }
                val reciter = QuranAudioController.reciter(destination.reciterId).shortName
                val verse = place.ayah ?: library.track(place.selection)?.ayahAt(place.positionMs)
                val detail = if (complete) library.track(destination)?.durationMs?.let(::duration)
                    else verse?.let { context.getString(R.string.quran_auto_resume_verse, it) } ?: duration(place.positionMs)
                add(playable(context, RESUME_PLAY_ID, context.getString(label, library.name(destination)),
                    listeningDetails(detail, reciter), Bundle().apply {
                        putInt(MediaConstants.DESCRIPTION_EXTRAS_KEY_CONTENT_STYLE_SINGLE_ITEM,
                            MediaConstants.DESCRIPTION_EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM)
                    }))
            }
        }
        val entries = catalogueItems(context, library, library.surahs, artworkGrid = columns != null)
        // Auto fills a row from the left even in Arabic. Mirror each row of complete media items
        // so the artwork stays with its play action. Resume and the playback queue keep their order.
        if (columns == null) addAll(entries)
        else entries.chunked(columns).forEach { row ->
            // The host fills the last row from the left. Reserve its unused cells before
            // placing the real surahs, keeping the rightmost one first in reading order.
            repeat(columns - row.size) { add(gridSpace(context, it)) }
            addAll(row.asReversed())
        }
    }

    private fun gridStyle() = Bundle().apply {
        putInt(MediaConstants.DESCRIPTION_EXTRAS_KEY_CONTENT_STYLE_SINGLE_ITEM,
            MediaConstants.DESCRIPTION_EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM)
    }

    // Auto opens a folder for a cell with no flags. With FLAG_PLAYABLE it opens Now Playing,
    // and the session ignores the cell so it cannot replace the recording or restart playback.
    fun isGridSpace(id: String) = id.startsWith(GRID_SPACE_PREFIX)

    private fun gridSpace(context: Context, index: Int) = MediaItem(
        MediaDescriptionCompat.Builder().setMediaId("$GRID_SPACE_PREFIX$index")
            .setExtras(gridStyle()).setIconUri(iconUri(context, R.drawable.quran_auto_space))
            .build(), MediaItem.FLAG_PLAYABLE)

    fun searchItems(context: Context, library: QuranAutoLibrary, query: String): List<MediaItem> {
        val key = quranNameKey(query)
        val number = key.toIntOrNull()
        val matches = if (number != null) {
            library.surahs.filter { it.number == number }
        } else {
            quranSurahsByName(query, library.surahs)
        }
        return catalogueItems(context, library, matches, showReciter = true)
    }

    private fun catalogueItems(context: Context, library: QuranAutoLibrary, surahs: List<QuranSurah>,
        showReciter: Boolean = false, artworkGrid: Boolean = false,
    ): List<MediaItem> {
        val reciterId = library.preferredReciter ?: library.resume?.selection?.reciterId ?: QuranAudioController.DEFAULT_RECITER_ID
        return surahs.map { surah ->
            val preferred = Selection(reciterId, surah.number)
            val selection = if (library.preferredReciter != null || preferred in library.ready) preferred
                else library.otherReciters(preferred).firstOrNull() ?: preferred
            listeningItem(context, selection, library, QuranAutoSource.Catalogue,
                showReciter = showReciter || selection.reciterId != reciterId, artworkGrid = artworkGrid)
        }
    }

    fun favoriteItems(context: Context, library: QuranAutoLibrary): List<MediaItem> = library.favorites.map {
        listeningItem(context, it, library, QuranAutoSource.Favorites)
    }

    fun listeningItem(context: Context, selection: Selection, library: QuranAutoLibrary,
        source: QuranAutoSource, showReciter: Boolean = true, artworkGrid: Boolean = false,
    ): MediaItem {
        val ready = selection in library.ready
        val pack = library.packStates[selection]
        val availability = when {
            ready -> null
            pack?.status == QuranPackStatus.WaitingForWifi -> R.string.quran_auto_waiting_wifi
            pack?.status == QuranPackStatus.NeedsConfirmation -> R.string.quran_auto_confirm_download
            pack?.active == true -> R.string.quran_auto_downloading
            else -> R.string.quran_auto_missing
        }
        val durationMs = library.track(selection)?.durationMs
        val reciter = QuranAudioController.reciter(selection.reciterId).shortName.takeIf { showReciter }
        val status = availability?.let(context::getString)
        val duration = durationMs?.let(::duration)
        val id = mediaId(selection, source)
        val name = library.name(selection)
        if (artworkGrid && durationMs != null) {
            // Auto prints the title, subtitle and download badge below the artwork. The tile
            // already contains them, so keep the full text in the non-caption description.
            return MediaItem(MediaDescriptionCompat.Builder()
                .setMediaId(id)
                .setDescription(listeningDetails(name, duration, status, reciter))
                .setExtras(gridStyle())
                .setIconUri(QuranAutoArtwork.uri(context, selection.surah, durationMs, status ?: reciter))
                .build(), MediaItem.FLAG_PLAYABLE)
        }
        val extras = Bundle().apply {
            putInt(MediaConstants.DESCRIPTION_EXTRAS_KEY_CONTENT_STYLE_SINGLE_ITEM,
                MediaConstants.DESCRIPTION_EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM)
            putLong(DOWNLOAD_STATUS, if (ready) 2L else if (pack?.active == true) 1L else 0L)
        }
        return playable(context, id, name, listeningDetails(duration, status, reciter), extras)
    }

    // Keep the first field first in Arabic even when the head unit lays out the row left to right.
    private fun listeningDetails(vararg fields: String?): String? {
        val parts = fields.filterNotNull()
        return when (parts.size) {
            0 -> null
            1 -> parts.single()
            else -> "\u2067${parts.joinToString(" · ")}\u2069"
        }
    }

    private fun browsable(context: Context, id: String, title: String, icon: Int, extras: Bundle? = null) =
        MediaItem(description(context, id, title, null, extras, icon), MediaItem.FLAG_BROWSABLE)
    fun playable(context: Context, id: String, title: String, subtitle: String?, extras: Bundle? = null,
        icon: Int = cover,
    ) = MediaItem(description(context, id, title, subtitle, extras, icon), MediaItem.FLAG_PLAYABLE)

    private fun description(context: Context, id: String, title: String, subtitle: String?, extras: Bundle?, icon: Int) =
        MediaDescriptionCompat.Builder().setMediaId(id).setTitle(title).setSubtitle(subtitle).setExtras(extras)
            .setIconUri(iconUri(context, icon)).build()

    fun duration(ms: Long): String {
        val seconds = ms.coerceAtLeast(0) / 1000
        return if (seconds >= 3600) String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
            else String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)
    }

    fun iconUri(context: Context, resource: Int = cover): Uri {
        return Uri.Builder().scheme(ContentResolver.SCHEME_ANDROID_RESOURCE).authority(context.packageName)
            .appendPath(context.resources.getResourceTypeName(resource)).appendPath(context.resources.getResourceEntryName(resource)).build()
    }
}

/** Auto chooses different artwork fields for its full player and compact dashboard card. */
internal fun MediaMetadata.Builder.setQuranPresentation(
    context: Context, title: String, subtitle: String?, inCar: Boolean,
): MediaMetadata.Builder {
    val artwork = QuranAutoBrowse.iconUri(context).toString()
    // Isolate Arabic within the host's layout so the subtitle aligns with the title.
    val displaySubtitle = if (inCar && !subtitle.isNullOrEmpty()) "\u2068$subtitle\u2069" else subtitle
    return putString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE, title)
        .putString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE, displaySubtitle)
        .putString(MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI, artwork)
        .putString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI, artwork)
}
