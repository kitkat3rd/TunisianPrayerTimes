@file:Suppress("DEPRECATION") // Android Auto uses the AndroidX legacy media browse protocol.

package com.tunisianprayertimes.quran.audio

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.support.v4.media.MediaBrowserCompat.MediaItem
import android.support.v4.media.MediaDescriptionCompat
import com.tunisianprayertimes.R
import com.tunisianprayertimes.quran.QuranSurah
import com.tunisianprayertimes.quran.assets.QuranPackStatus
import com.tunisianprayertimes.quran.quranNameKey
import com.tunisianprayertimes.quran.quranSurahsByName
import java.util.Locale

/** Stable browsing IDs. Queue context is explicit, so Next follows the list the driver chose. */
internal object QuranAutoBrowse {
    const val ROOT_ID = "quran/root"
    const val HOME_PARENT_ID = "quran/home"
    const val FAVORITES_PARENT_ID = "quran/favorites"
    const val RESUME_PLAY_ID = "quran/resume/play"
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

    fun listeningSelection(state: QuranPlaybackState): Selection? = state.surah
        ?.takeIf { state.playlist == null && !state.loading && !state.notDownloaded && state.error == null }
        ?.let { Selection(state.reciterId, it) }

    fun rootItems(context: Context): List<MediaItem> = listOf(
        browsable(context, HOME_PARENT_ID, context.getString(R.string.quran_auto_home), context.getString(R.string.quran_auto_home_hint), R.drawable.ic_play_arrow),
        browsable(context, QuranAutoReview.PARENT_ID, context.getString(R.string.quran_auto_review),
            context.getString(R.string.quran_auto_review_hint), R.drawable.ic_tab_quran),
        browsable(context, FAVORITES_PARENT_ID, context.getString(R.string.quran_auto_favorites),
            context.getString(R.string.quran_auto_favorites_hint), R.drawable.ic_quran_auto_favorite),
    )

    fun homeItems(context: Context, library: QuranAutoLibrary): List<MediaItem> = buildList {
        val resume = library.resume?.takeIf { it.selection in library.ready }
        if (resume != null) add(listeningItem(context, resume.selection, library, QuranAutoSource.Downloaded, resume = resume))
        addAll(catalogueItems(context, library, library.surahs))
    }

    fun searchItems(context: Context, library: QuranAutoLibrary, query: String): List<MediaItem> {
        val key = quranNameKey(query)
        val number = key.toIntOrNull()
        val matches = if (number != null) {
            library.surahs.filter { it.number == number }
        } else {
            quranSurahsByName(query, library.surahs)
        }
        return catalogueItems(context, library, matches)
    }

    private fun catalogueItems(context: Context, library: QuranAutoLibrary, surahs: List<QuranSurah>): List<MediaItem> {
        val reciterId = library.resume?.selection?.reciterId ?: QuranAudioController.DEFAULT_RECITER_ID
        return surahs.map { surah ->
            val preferred = Selection(reciterId, surah.number)
            val selection = if (preferred in library.ready) preferred else library.otherReciters(preferred).firstOrNull() ?: preferred
            listeningItem(context, selection, library, QuranAutoSource.Catalogue)
        }
    }

    fun favoriteItems(context: Context, library: QuranAutoLibrary): List<MediaItem> = library.favorites.map {
        listeningItem(context, it, library, QuranAutoSource.Favorites)
    }

    private fun listeningItem(context: Context, selection: Selection, library: QuranAutoLibrary,
        source: QuranAutoSource, resume: QuranAutoPlace? = null,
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
        val track = library.track(selection)
        val verse = resume?.ayah ?: resume?.let { track?.ayahAt(it.positionMs) }
        val name = library.name(selection)
        val title = if (resume != null) context.getString(R.string.quran_auto_resume_title, name) +
            (verse?.let { " · الآية $it" } ?: "") else context.getString(R.string.quran_auto_surah_title, name, selection.surah)
        val subtitle = listOfNotNull(
            QuranAudioController.reciter(selection.reciterId).shortName,
            availability?.let(context::getString),
            (resume?.positionMs ?: track?.durationMs)?.let(::duration),
        ).joinToString(" · ")
        val extras = Bundle().apply {
            putLong(DOWNLOAD_STATUS, if (ready) 2L else if (pack?.active == true) 1L else 0L)
        }
        return playable(context, if (resume != null) RESUME_PLAY_ID else mediaId(selection, source), title, subtitle, extras)
    }

    private fun browsable(context: Context, id: String, title: String, subtitle: String, icon: Int) =
        MediaItem(description(context, id, title, subtitle, null, icon), MediaItem.FLAG_BROWSABLE)
    fun playable(context: Context, id: String, title: String, subtitle: String, extras: Bundle? = null) =
        MediaItem(description(context, id, title, subtitle, extras), MediaItem.FLAG_PLAYABLE)

    private fun description(context: Context, id: String, title: String, subtitle: String, extras: Bundle?, icon: Int = R.drawable.ic_quran_auto_artwork) =
        MediaDescriptionCompat.Builder().setMediaId(id).setTitle(title).setSubtitle(subtitle).setExtras(extras)
            .setIconUri(iconUri(context, icon)).build()

    fun duration(ms: Long): String {
        val seconds = ms.coerceAtLeast(0) / 1000
        return if (seconds >= 3600) String.format(Locale.ROOT, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
            else String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)
    }

    fun iconUri(context: Context, resource: Int = R.drawable.ic_quran_auto_artwork): Uri {
        return Uri.Builder().scheme(ContentResolver.SCHEME_ANDROID_RESOURCE).authority(context.packageName)
            .appendPath(context.resources.getResourceTypeName(resource)).appendPath(context.resources.getResourceEntryName(resource)).build()
    }
}
