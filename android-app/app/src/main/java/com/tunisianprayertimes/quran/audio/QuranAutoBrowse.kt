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
    const val VOICES_ID = "quran/voices"
    // androidx.car.app.mediaextensions.MetadataExtras, also understood by legacy media browsers.
    const val SUBTITLE_LINK = "androidx.car.app.mediaextensions.KEY_SUBTITLE_LINK_MEDIA_ID"
    private const val CHANGE_VOICE = "quran/change-voice/"
    fun voicesFolder(context: Context) = browsable(context, VOICES_ID,
        context.getString(R.string.quran_auto_change_voice), "", R.drawable.ic_quran_headphones)
    data class VoiceChoice(val target: Selection, val fromStart: Boolean, val futureOnly: Boolean = false)
    data class VoiceOption(val choice: VoiceChoice, val name: String, val detail: String, val selected: Boolean)

    fun voiceChoice(id: String): VoiceChoice? {
        if (!id.startsWith(CHANGE_VOICE)) return null
        val choice = id.removePrefix(CHANGE_VOICE)
        val fromStart = choice.startsWith("start/")
        val futureOnly = choice.startsWith("future/")
        val selection = selectionFromMedia(choice.removePrefix("start/").removePrefix("future/")) ?: return null
        return VoiceChoice(selection, fromStart, futureOnly)
    }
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
        library.resume?.let { place ->
            val destination = library.resumeDestination(place).first.current
            if (destination in library.ready) {
                val complete = library.completed(place)
                val label = when {
                    !complete -> R.string.quran_auto_resume_title
                    destination == place.selection -> R.string.quran_auto_replay_title
                    else -> R.string.quran_auto_next_title
                }
                val reciter = QuranAudioController.reciter(destination.reciterId).name
                val verse = place.ayah ?: library.track(place.selection)?.ayahAt(place.positionMs)
                val position = verse?.let { "الآية $it" } ?: duration(place.positionMs)
                add(playable(context, RESUME_PLAY_ID, context.getString(label, library.name(destination)),
                    if (complete) reciter else "$reciter · $position"))
            }
        }
        addAll(catalogueItems(context, library, library.surahs))
    }

    fun voices(context: Context, library: QuranAutoLibrary): List<MediaItem> {
        val place = library.resume ?: return emptyList()
        val surah = place.selection.surah
        return QuranAudioController.reciters.map { reciter ->
            val option = voiceOption(context, library, place, reciter)
            val mode = when {
                option.choice.futureOnly -> "future/"
                option.choice.fromStart -> "start/"
                else -> ""
            }
            val id = CHANGE_VOICE + mode + surahMediaId(reciter.id, surah)
            MediaItem(description(context, id, option.name, option.detail, null,
                if (option.selected) R.drawable.ic_quran_auto_selected_voice else R.drawable.ic_quran_headphones), MediaItem.FLAG_PLAYABLE)
        }
    }

    fun voiceOption(context: Context, library: QuranAutoLibrary, place: QuranAutoPlace, reciter: QuranReciter): VoiceOption {
        val target = place.selection.copy(reciterId = reciter.id)
        val selected = reciter.id == (library.preferredReciter ?: place.selection.reciterId)
        val fromStart = target != place.selection && target in library.ready && library.switchPosition(place, target) == null
        val detail = when {
            target !in library.ready -> context.getString(R.string.quran_auto_voice_future)
            selected -> context.getString(R.string.quran_auto_selected_voice)
            fromStart -> context.getString(R.string.quran_auto_from_start)
            else -> ""
        }
        return VoiceOption(VoiceChoice(target, fromStart, target !in library.ready), reciter.name, detail, selected)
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
        val reciterId = library.preferredReciter ?: library.resume?.selection?.reciterId ?: QuranAudioController.DEFAULT_RECITER_ID
        return surahs.map { surah ->
            val preferred = Selection(reciterId, surah.number)
            val selection = if (library.preferredReciter != null || preferred in library.ready) preferred
                else library.otherReciters(preferred).firstOrNull() ?: preferred
            listeningItem(context, selection, library, QuranAutoSource.Catalogue)
        }
    }

    fun favoriteItems(context: Context, library: QuranAutoLibrary): List<MediaItem> = library.favorites.map {
        listeningItem(context, it, library, QuranAutoSource.Favorites)
    }

    fun listeningItem(context: Context, selection: Selection, library: QuranAutoLibrary,
        source: QuranAutoSource,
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
        val name = library.name(selection)
        val title = context.getString(R.string.quran_auto_surah_title, name, selection.surah)
        val subtitle = listOfNotNull(
            QuranAudioController.reciter(selection.reciterId).shortName,
            availability?.let(context::getString),
            track?.durationMs?.let(::duration),
        ).joinToString(" · ")
        val extras = Bundle().apply {
            putString(SUBTITLE_LINK, VOICES_ID)
            putLong(DOWNLOAD_STATUS, if (ready) 2L else if (pack?.active == true) 1L else 0L)
        }
        return playable(context, mediaId(selection, source), title, subtitle, extras)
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
