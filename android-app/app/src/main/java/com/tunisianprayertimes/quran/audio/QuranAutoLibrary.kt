package com.tunisianprayertimes.quran.audio

import android.content.Context
import com.tunisianprayertimes.quran.QuranRepository
import com.tunisianprayertimes.quran.QuranSurah
import com.tunisianprayertimes.quran.assets.QuranAssets
import com.tunisianprayertimes.quran.assets.QuranPackState

internal data class QuranAutoLibrary(
    val surahs: List<QuranSurah>,
    val tracks: Map<String, List<QuranSurahRecording>>,
    val ready: Set<QuranAutoBrowse.Selection>,
    val favorites: List<QuranAutoBrowse.Selection>,
    val recent: List<QuranAutoPlace>,
    val resume: QuranAutoPlace?,
    val packStates: Map<QuranAutoBrowse.Selection, QuranPackState> = emptyMap(),
    val savedQueue: QuranAutoQueue? = null,
    val preferredReciter: String? = null,
) {
    fun track(selection: QuranAutoBrowse.Selection) = tracks[selection.reciterId]?.getOrNull(selection.surah - 1)
    fun name(selection: QuranAutoBrowse.Selection) = surahs.getOrNull(selection.surah - 1)?.name.orEmpty()

    fun completed(place: QuranAutoPlace): Boolean = place.completed ||
        track(place.selection)?.let { place.positionMs >= it.durationMs } == true

    /** The browser row and Play must agree about the next recording, even after a process restart. */
    fun resumeDestination(place: QuranAutoPlace, activeQueue: QuranAutoQueue? = savedQueue): Pair<QuranAutoQueue, Long> {
        val original = activeQueue?.takeIf { it.current == place.selection } ?: queue(place.selection, QuranAutoSource.Downloaded)
        if (!completed(place)) return original to place.positionMs
        val next = original.next()?.takeIf { it.current in ready }
        return (next ?: original) to 0L
    }

    /**
     * Where [target]'s recording starts the verse heard at [place]. From its opening before the first verse, and once
     * the surah was heard past its last verse: the new voice recites it from the start, as the same voice would.
     */
    fun switchPosition(place: QuranAutoPlace, target: QuranAutoBrowse.Selection): Long {
        val timings = track(place.selection)?.timings?.takeIf { it.isNotEmpty() } ?: return 0L
        if (place.completed || place.positionMs <= 0L || place.positionMs >= timings.last().endMs) return 0L
        val verse = timings.lastOrNull { it.startMs <= place.positionMs }?.ayah ?: return 0L
        return track(target)?.startOf(verse) ?: 0L
    }

    fun firstReady(): QuranAutoBrowse.Selection? = ready.filter { preferredReciter == null || it.reciterId == preferredReciter }.minWithOrNull(
        compareBy<QuranAutoBrowse.Selection> { it.reciterId }.thenBy { it.surah },
    )

    fun queueWithReciter(current: QuranAutoBrowse.Selection, reciterId: String, previous: QuranAutoQueue?): QuranAutoQueue {
        val source = previous?.source ?: QuranAutoSource.Downloaded
        fun chosen(surah: Int) = if (surah == current.surah) current else QuranAutoBrowse.Selection(reciterId, surah)
        val items = when (source) {
            QuranAutoSource.Catalogue -> surahs.map { chosen(it.number) }
            QuranAutoSource.Downloaded -> surahs.map { chosen(it.number) }.filter { it == current || it in ready }
            // A favourite or a recent entry is a recording chosen by the listener: only the one heard changes voice, in
            // its place in the list. Another entry of that same recording goes, as a queue holds each recording once.
            QuranAutoSource.Favorites, QuranAutoSource.Recent -> previous!!.items.mapIndexedNotNull { index, item ->
                if (index == previous.index) current else item.takeIf { it != current }
            }
        }
        return QuranAutoQueue(items, items.indexOf(current), source)
    }

    fun otherReciters(current: QuranAutoBrowse.Selection): List<QuranAutoBrowse.Selection> {
        val reciters = QuranAudioController.reciters
        val index = reciters.indexOfFirst { it.id == current.reciterId }
        if (index < 0) return emptyList()
        return (reciters.drop(index + 1) + reciters.take(index))
            .map { current.copy(reciterId = it.id) }
            .filter { it in ready }
    }

    fun queue(selection: QuranAutoBrowse.Selection, source: QuranAutoSource): QuranAutoQueue {
        val items = when (source) {
            QuranAutoSource.Catalogue -> surahs.map { QuranAutoBrowse.Selection(selection.reciterId, it.number) }
            QuranAutoSource.Downloaded -> surahs.map { QuranAutoBrowse.Selection(selection.reciterId, it.number) }.filter { it in ready }
            QuranAutoSource.Favorites -> favorites.filter { it in ready }
            QuranAutoSource.Recent -> recent.map { it.selection }.filter { it in ready }
        }.let { if (selection in it) it else listOf(selection) }
        return QuranAutoQueue(items, items.indexOf(selection), source)
    }

    companion object {
        /** Disk reads stay off the service's main thread. Resolve actual files, including partial debug bundles. */
        fun load(context: Context): QuranAutoLibrary {
            val tracks = QuranAudioController.reciters.associate { it.id to QuranRecitationTimings.load(context, it) }
            val layout = QuranAssets.layout(context)
            val states = QuranAssets.source(context)?.states?.value.orEmpty()
            val packStates = buildMap {
                tracks.forEach { (reciter, recordings) -> recordings.forEach { track ->
                    layout?.packOf(track.assetPath)?.name?.let(states::get)?.let {
                        put(QuranAutoBrowse.Selection(reciter, track.number), it)
                    }
                } }
            }
            val ready = buildSet {
                tracks.forEach { (reciter, recordings) ->
                    recordings.forEach { recording ->
                        if (QuranAssets.resolve(context, recording.assetPath) != null) add(QuranAutoBrowse.Selection(reciter, recording.number))
                    }
                }
            }
            return QuranAutoLibrary(QuranRepository.load(context).surahs, tracks, ready,
                QuranAutoStore.favorites(context), QuranAutoStore.recent(context), QuranAutoStore.lastPlace(context),
                packStates, QuranAutoStore.queue(context), QuranAutoStore.preferredReciter(context))
        }
    }
}
