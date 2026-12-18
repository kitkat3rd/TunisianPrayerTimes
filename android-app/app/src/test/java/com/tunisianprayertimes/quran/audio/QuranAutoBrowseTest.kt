@file:Suppress("DEPRECATION") // Android Auto uses the AndroidX legacy media browse protocol, as QuranAutoBrowse does.
package com.tunisianprayertimes.quran.audio

import android.app.Application
import android.content.Context
import android.media.browse.MediaBrowser
import androidx.media.utils.MediaConstants
import androidx.test.core.app.ApplicationProvider
import com.tunisianprayertimes.quran.QuranRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class QuranAutoBrowseTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun rootChildrenStayBrowsableForCarTabs() {
        val items = QuranAutoBrowse.rootItems(context, artworkGrid = true)

        assertEquals(listOf(QuranAutoBrowse.HOME_PARENT_ID, QuranAutoReview.PARENT_ID, QuranAutoBrowse.FAVORITES_PARENT_ID),
            items.map { it.mediaId })
        assertTrue(items.all { it.flags and MediaBrowser.MediaItem.FLAG_BROWSABLE != 0 })
        assertTrue(items.none { it.flags and MediaBrowser.MediaItem.FLAG_PLAYABLE != 0 })
        assertTrue(items.all { it.description.subtitle == null })
        assertEquals(MediaConstants.DESCRIPTION_EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM,
            items.first().description.extras!!.getInt(MediaConstants.DESCRIPTION_EXTRAS_KEY_CONTENT_STYLE_PLAYABLE))
        assertTrue(items.drop(1).all { it.description.extras == null })
        val accessible = QuranAutoBrowse.rootItems(context, artworkGrid = false).first()
        assertEquals(MediaConstants.DESCRIPTION_EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM,
            accessible.description.extras!!.getInt(MediaConstants.DESCRIPTION_EXTRAS_KEY_CONTENT_STYLE_PLAYABLE))
    }

    @Test
    fun listeningListsSurahsAsDirectPlayableEntries() {
        val library = fixture().copy(resume = null)
        val rows = QuranAutoBrowse.homeItems(context, library)
        assertEquals(library.surahs.map { QuranAutoBrowse.surahMediaId(QuranAudioController.DEFAULT_RECITER_ID, it.number) },
            rows.map { it.mediaId })
        assertTrue(rows.all { it.isPlayable && !it.isBrowsable })
        assertTrue(rows.all { it.description.extras!!.getInt(MediaConstants.DESCRIPTION_EXTRAS_KEY_CONTENT_STYLE_SINGLE_ITEM) ==
            MediaConstants.DESCRIPTION_EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM })
        assertTrue(rows.all { it.description.iconUri == QuranAutoBrowse.iconUri(context) })
        assertEquals("الفاتحة", rows[0].description.title.toString())
        assertEquals("0:52", rows[0].description.subtitle.toString())
        assertEquals("البقرة", rows[1].description.title.toString())
        assertEquals("\u20672:55:24 · غير محمّلة\u2069", rows[1].description.subtitle.toString())
    }

    @Test fun mediaPanelSizeDeterminesTheRowLengthIndependentlyOfTheTabLimit() {
        assertEquals(4, QuranAutoBrowse.gridColumns(750, 370))
        assertEquals(4, QuranAutoBrowse.gridColumns(800, 400))
        assertEquals(4, QuranAutoBrowse.gridColumns(853, 400))
        assertEquals(4, QuranAutoBrowse.gridColumns(931, 444))
        assertEquals(3, QuranAutoBrowse.gridColumns(780, 500))
        assertEquals(3, QuranAutoBrowse.gridColumns(780, 720))
        assertEquals(5, QuranAutoBrowse.gridColumns(1024, 496))
        assertEquals(5, QuranAutoBrowse.gridColumns(1078, 526))
        assertEquals(3, QuranAutoBrowse.gridColumns(1138, 560))
        assertEquals(4, QuranAutoBrowse.gridColumns(1204, 1080))
        assertNull(QuranAutoBrowse.gridColumns(0, 0))
        assertNull(QuranAutoBrowse.gridColumns(360, 800))
    }

    @Test fun arabicGridReadsFromTheRightOnEveryRowWithoutReorderingTheQueue() {
        val library = fixture().copy(surahs = QuranRepository.load(context).surahs)
        for (columns in 3..5) {
            val home = QuranAutoBrowse.homeItems(context, library, columns)
            assertEquals(QuranAutoBrowse.RESUME_PLAY_ID, home.first().mediaId)
            val rows = home.drop(1).chunked(columns)
            assertTrue(rows.all { it.size == columns })
            assertTrue(rows.dropLast(1).flatten().none { QuranAutoBrowse.isGridSpace(it.mediaId!!) })
            val spaces = rows.last().takeWhile { QuranAutoBrowse.isGridSpace(it.mediaId!!) }
            assertEquals((columns - 114 % columns) % columns, spaces.size)
            assertTrue(spaces.none { it.isBrowsable || it.description.title != null ||
                QuranAutoBrowse.request(it.mediaId!!) != null })
            assertEquals(home.size, home.map { it.mediaId }.distinct().size)
            val readingOrder = rows.flatMap { it.asReversed() }.filterNot { QuranAutoBrowse.isGridSpace(it.mediaId!!) }
            assertEquals((1..114).toList(), readingOrder.map { item ->
                val number = QuranAutoBrowse.selectionFromMedia(item.mediaId!!)!!.surah
                assertEquals(number.toString(), item.description.iconUri!!.pathSegments[1])
                number
            })
            val first = QuranAutoBrowse.request(rows.first().last().mediaId!!)!!
            val queue = library.queue(first.selection, first.source)
            assertEquals(1, queue.current.surah)
            assertEquals(2, queue.next()!!.current.surah)
            val withoutResume = QuranAutoBrowse.homeItems(context, library.copy(resume = null), columns)
            assertEquals(home.drop(1).map { it.mediaId }, withoutResume.map { it.mediaId })
        }
    }

    @Test fun gridShowsTheNameAndTimeOnceAndKeepsTheRecordingDescription() {
        val library = fixture()
        val (resume, _, second, first) = QuranAutoBrowse.homeItems(context, library, columns = 3)
        assertEquals(QuranAutoBrowse.iconUri(context), resume.description.iconUri)
        assertEquals(QuranAutoBrowse.surahMediaId("hosary-qaloun", 1), first.mediaId)
        assertTrue(first.isPlayable && !first.isBrowsable)
        assertEquals(MediaConstants.DESCRIPTION_EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM,
            first.description.extras!!.getInt(MediaConstants.DESCRIPTION_EXTRAS_KEY_CONTENT_STYLE_SINGLE_ITEM))
        assertNull(first.description.title)
        assertNull(first.description.subtitle)
        assertTrue(first.description.description.toString().contains("الفاتحة"))
        assertTrue(first.description.description.toString().contains("0:52"))
        assertEquals(QuranAutoArtwork.uri(context, 1, 52_000), first.description.iconUri)
        assertNull(second.description.title)
        assertTrue(second.description.description.toString().contains("غير محمّلة"))
        assertTrue(second.description.description.toString().contains("2:55:24"))
        assertEquals(QuranAutoArtwork.uri(context, 2, 10_524_000, "غير محمّلة"), second.description.iconUri)
    }

    @Test fun resumeOnlyAppearsWhenThereIsListeningToContinue() {
        val library = fixture()
        val paused = QuranAutoBrowse.homeItems(context, library, columns = 4)
        val active = QuranAutoBrowse.homeItems(context, library, columns = 4, listening = true)
        assertEquals(QuranAutoBrowse.RESUME_PLAY_ID, paused.first().mediaId)
        assertEquals(paused.drop(1).map { it.mediaId }, active.map { it.mediaId })
        assertTrue(QuranAutoBrowse.listening(QuranPlaybackState(surah = 1, playing = true)))
        assertTrue(QuranAutoBrowse.listening(QuranPlaybackState(surah = 1, loading = true)))
        assertTrue(!QuranAutoBrowse.listening(QuranPlaybackState(surah = 1, playing = false)))
    }

    @Test fun gridArtworkUsesTheLengthOfTheActualRecordingIncludingFallbacks() {
        val (library, first, other) = twoVoices()
        val grid = QuranAutoBrowse.homeItems(context, library.copy(resume = null), columns = 4)
        val changed = QuranAutoBrowse.homeItems(context,
            library.copy(resume = null, ready = setOf(other)), columns = 4)
        assertEquals(first, QuranAutoBrowse.selectionFromMedia(grid.last().mediaId!!))
        assertEquals(other, QuranAutoBrowse.selectionFromMedia(changed.last().mediaId!!))
        assertEquals(QuranAutoArtwork.uri(context, 1, 25_000), grid.last().description.iconUri)
        assertEquals(QuranAutoArtwork.uri(context, 1, 30_000, "الركباوي"), changed.last().description.iconUri)
        assertNull(changed.last().description.title)
    }

    @Test
    fun surahSelectionRoundTripsThroughMediaId() {
        val expected = QuranAutoBrowse.Selection(QuranAudioController.DEFAULT_RECITER_ID, 67)

        assertEquals(expected, QuranAutoBrowse.selectionFromMedia(QuranAutoBrowse.surahMediaId(expected.reciterId, expected.surah)))
    }

    @Test
    fun malformedOrUnknownMediaIdsAreRejected() {
        val invalid = listOf(
            "",
            QuranAutoBrowse.RESUME_PLAY_ID,
            "quran/reciter/unknown/surah/1",
            "quran/reciter/hosary-qaloun/surah/0",
            "quran/reciter/hosary-qaloun/surah/115",
            "quran/reciter/hosary-qaloun/surah/1/extra",
            "quran/reciter/../surah/1",
        )

        invalid.forEach { assertNull(it, QuranAutoBrowse.selectionFromMedia(it)) }
    }
    @Test fun favoritesKeepTheirReciterAndListeningDisclosesMissingAudio() {
        val library = fixture()
        val favorite = QuranAutoBrowse.favoriteItems(context, library).single()
        assertEquals(QuranAutoBrowse.iconUri(context), favorite.description.iconUri)
        assertEquals("\u20679:55 · الحصري\u2069", favorite.description.subtitle.toString())
        assertEquals(QuranAutoBrowse.mediaId(library.favorites.single(), QuranAutoSource.Favorites), favorite.mediaId)
        assertEquals(2L, favorite.description.extras!!.getLong(QuranAutoBrowse.DOWNLOAD_STATUS))
        val catalogue = QuranAutoBrowse.homeItems(context, library.copy(resume = null))
        assertEquals(0L, catalogue[1].description.extras!!.getLong(QuranAutoBrowse.DOWNLOAD_STATUS))
    }

    @Test fun searchKeepsTheSameTitleAndIdentifiesTheRecording() {
        val library = fixture()
        val listening = QuranAutoBrowse.homeItems(context, library)[1]
        val result = QuranAutoBrowse.searchItems(context, library, "Al-Fatiha").first()
        assertEquals(listening.mediaId, result.mediaId)
        assertEquals(listening.description.title.toString(), result.description.title.toString())
        assertEquals(listening.description.iconUri, result.description.iconUri)
        assertEquals("\u20670:52 · الحصري\u2069", result.description.subtitle.toString())
    }

    @Test fun resumeShowsTheActualVerseAndSavedPosition() {
        val resume = QuranAutoBrowse.homeItems(context, fixture()).first()
        assertEquals(QuranAutoBrowse.RESUME_PLAY_ID, resume.mediaId)
        assertEquals("تابع سورة الفاتحة", resume.description.title.toString())
        assertEquals(QuranAutoBrowse.iconUri(context), resume.description.iconUri)
        assertEquals(MediaConstants.DESCRIPTION_EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM,
            resume.description.extras!!.getInt(MediaConstants.DESCRIPTION_EXTRAS_KEY_CONTENT_STYLE_SINGLE_ITEM))
        assertEquals("\u2067الآية 2 · الحصري\u2069", resume.description.subtitle.toString())
    }

    @Test fun listeningPrefersTheLastReciterAndFallsBackToDownloadedAudio() {
        val base = fixture()
        val last = QuranAutoBrowse.Selection("ayoub-qaloun", 1)
        val fallback = QuranAutoBrowse.Selection("trabelsi-qaloun", 2)
        val library = base.copy(ready = base.ready + last + fallback, resume = QuranAutoPlace(last))
        val home = QuranAutoBrowse.homeItems(context, library)
        assertEquals(QuranAutoBrowse.RESUME_PLAY_ID, home.first().mediaId)
        assertTrue(home.all { it.isPlayable })
        assertEquals(last, QuranAutoBrowse.selectionFromMedia(home[1].mediaId!!))
        assertEquals(fallback, QuranAutoBrowse.selectionFromMedia(home[2].mediaId!!))
        assertEquals(QuranAudioController.reciter(fallback.reciterId).shortName,
            home[2].description.subtitle.toString())
        assertEquals(2L, home[2].description.extras!!.getLong(QuranAutoBrowse.DOWNLOAD_STATUS))
        val preferred = library.copy(preferredReciter = last.reciterId)
        val otherChapter = QuranAutoBrowse.searchItems(context, preferred, "2").single()
        assertEquals(last.copy(surah = 2), QuranAutoBrowse.selectionFromMedia(otherChapter.mediaId!!))
        assertEquals(0L, otherChapter.description.extras!!.getLong(QuranAutoBrowse.DOWNLOAD_STATUS))
        val previous = library.queue(last, QuranAutoSource.Catalogue)
        val deferred = preferred.queueWithReciter(last, fallback.reciterId, previous)
        assertEquals(last, deferred.current)
        assertEquals(fallback, deferred.next()!!.current)
    }

    @Test fun anotherVoiceStartsTheVerseHeardOrItsOwnOpening() {
        fun recording(vararg starts: Long) = QuranSurahRecording(1, "quran/audio/test/001.mp3", starts.last() + 3_000L,
            starts.dropLast(1).mapIndexed { index, start -> QuranAyahTiming(index + 1, start, starts[index + 1]) })
        val from = QuranAutoBrowse.Selection("hosary-qaloun", 1)
        val to = from.copy(reciterId = "ayoub-qaloun")
        val library = fixture().copy(tracks = mapOf(
            from.reciterId to listOf(recording(5_000L, 10_000L, 16_000L, 22_000L)),
            to.reciterId to listOf(recording(7_000L, 13_000L, 20_000L, 27_000L)),
        ))
        fun switched(positionMs: Long, completed: Boolean = false) =
            library.switchPosition(QuranAutoPlace(from, positionMs, completed = completed), to)
        assertEquals(13_000L, switched(12_000L))
        assertEquals(13_000L, switched(10_000L))
        assertEquals(20_000L, switched(17_000L))
        assertEquals(0L, switched(2_000L))
        // Past the last verse, or heard to its end, the surah starts again in the new voice.
        assertEquals(0L, switched(24_000L))
        assertEquals(0L, switched(12_000L, completed = true))
        // A recording whose first verse is timed from 0 still gives the other voice its opening.
        val fromZero = library.copy(tracks = library.tracks + (from.reciterId to listOf(recording(0L, 10_000L, 16_000L, 22_000L))))
        assertEquals(0L, fromZero.switchPosition(QuranAutoPlace(from, 0L), to))
    }

    @Test fun aVerseAskedForStartsWhereItsRecordingRecitesIt() {
        val (library, heard, voice) = twoVoices()
        assertEquals(16_000L, library.verseStart(heard, 3))
        // The first verse with the opening before it; a verse the recording does not have, none.
        assertEquals(0L, library.verseStart(heard, 1))
        assertNull(library.verseStart(heard, 4))
        // In the list it is heard in; in the voice named, that voice's own start of the verse.
        val downloaded = library.queue(heard, QuranAutoSource.Downloaded)
        assertEquals(downloaded to 10_000L, library.verseDestination(heard, 2, null, downloaded))
        assertEquals(QuranAutoQueue(listOf(voice), 0, QuranAutoSource.Downloaded) to 13_000L,
            library.verseDestination(heard, 2, voice.reciterId, downloaded))
        assertNull(library.verseDestination(heard, 4, null, downloaded))
    }

    @Test fun aSurahGoneOnWithStartsWhereItWasLeft() {
        val (base, heard, voice) = twoVoices()
        val left = QuranAutoPlace(heard, positionMs = 12_000L, ayah = 2)
        val library = base.copy(resume = left, recent = listOf(left))
        val downloaded = QuranAutoQueue(listOf(heard, heard.copy(surah = 67)), 0, QuranAutoSource.Downloaded)
        assertEquals(downloaded to 12_000L, library.continueDestination(1, null, null, null))
        // In another voice named, at the same verse; the listening heard now before the place kept.
        assertEquals(QuranAutoQueue(listOf(voice), 0, QuranAutoSource.Downloaded) to 13_000L,
            library.continueDestination(1, voice.reciterId, null, null))
        assertEquals(QuranAutoQueue(listOf(voice), 0, QuranAutoSource.Downloaded) to 21_000L,
            library.continueDestination(1, null, QuranAutoPlace(voice, 21_000L), null))
        // Heard to its end, or never heard: from its start, in the Qur'an's order.
        val catalogue = library.queue(heard, QuranAutoSource.Catalogue)
        assertEquals(catalogue to 0L, library.copy(resume = left.copy(completed = true), recent = emptyList())
            .continueDestination(1, null, null, null))
        assertEquals(library.queue(heard.copy(surah = 67), QuranAutoSource.Catalogue) to 0L,
            library.continueDestination(67, null, null, null))
    }

    /** Al-Fatiha's three verses in two voices on the phone, Hosary's and Ayoub's. */
    private fun twoVoices(): Triple<QuranAutoLibrary, QuranAutoBrowse.Selection, QuranAutoBrowse.Selection> {
        fun recording(vararg starts: Long) = QuranSurahRecording(1, "quran/audio/test/001.mp3", starts.last() + 3_000L,
            starts.dropLast(1).mapIndexed { index, start -> QuranAyahTiming(index + 1, start, starts[index + 1]) })
        val heard = QuranAutoBrowse.Selection("hosary-qaloun", 1)
        val voice = heard.copy(reciterId = "ayoub-qaloun")
        val base = fixture()
        return Triple(base.copy(ready = base.ready + voice, tracks = mapOf(
            heard.reciterId to listOf(recording(5_000L, 10_000L, 16_000L, 22_000L)),
            voice.reciterId to listOf(recording(7_000L, 13_000L, 20_000L, 27_000L)),
        )), heard, voice)
    }

    @Test fun favouritesChangeOnlyTheRecordingHeardInItsPlace() {
        fun hosary(surah: Int) = QuranAutoBrowse.Selection("hosary-qaloun", surah)
        val heard = QuranAutoBrowse.Selection("ayoub-qaloun", 67)
        val switch = heard.copy(reciterId = "trabelsi-qaloun")
        val favourites = QuranAutoQueue(listOf(hosary(67), hosary(1), heard, hosary(2)), 2, QuranAutoSource.Favorites)
        val switched = fixture().queueWithReciter(switch, switch.reciterId, favourites)
        assertEquals(QuranAutoQueue(listOf(hosary(67), hosary(1), switch, hosary(2)), 2, QuranAutoSource.Favorites), switched)
        // Back to a recording the list already holds: the queue keeps it once, where it is heard.
        assertEquals(QuranAutoQueue(listOf(hosary(1), hosary(67), hosary(2)), 1, QuranAutoSource.Favorites),
            fixture().queueWithReciter(hosary(67), "hosary-qaloun", switched))
    }

    @Test fun aVoiceAskedForOnceAFavouriteEndedGoesOnToTheNextFavouriteInThatVoice() {
        fun hosary(surah: Int) = QuranAutoBrowse.Selection("hosary-qaloun", surah)
        fun ayoub(surah: Int) = QuranAutoBrowse.Selection("ayoub-qaloun", surah)
        val favourites = QuranAutoQueue(listOf(hosary(1), hosary(67)), 0, QuranAutoSource.Favorites)
        val finished = QuranAutoPlace(hosary(1), completed = true)
        val library = fixture().let { it.copy(ready = it.ready + ayoub(1) + ayoub(67)) }
        assertEquals(QuranAutoQueue(listOf(hosary(1), ayoub(67)), 1, QuranAutoSource.Favorites) to 0L,
            library.reciterDestination(finished, "ayoub-qaloun", favourites))
        // That voice's recording of the next favourite is not on the phone: the surah heard starts again in it.
        assertEquals(QuranAutoQueue(listOf(ayoub(1), hosary(67)), 0, QuranAutoSource.Favorites) to 0L,
            library.copy(ready = library.ready - ayoub(67)).reciterDestination(finished, "ayoub-qaloun", favourites))
    }

    @Test fun aVoiceAskedForOnceADownloadedSurahEndedListsOnlyThatVoicesRecordingsOnThePhone() {
        fun hosary(surah: Int) = QuranAutoBrowse.Selection("hosary-qaloun", surah)
        fun ayoub(surah: Int) = QuranAutoBrowse.Selection("ayoub-qaloun", surah)
        val library = fixture().let { it.copy(ready = it.ready + ayoub(67)) }
        val downloaded = library.queue(hosary(1), QuranAutoSource.Downloaded)
        // Al-Fatiha heard to its end, and Ayoub's recording of it is not on the phone: Al-Mulk follows in his voice, with
        // nothing before it that could not be played.
        assertEquals(QuranAutoQueue(listOf(ayoub(67)), 0, QuranAutoSource.Downloaded) to 0L,
            library.reciterDestination(QuranAutoPlace(hosary(1), completed = true), "ayoub-qaloun", downloaded))
    }

    @Test fun theFirstRecordingOnThePhoneIsThePreferredReciterOrElseTheFirstInTheAppsOrder() {
        fun voice(reciter: String, surah: Int) = QuranAutoBrowse.Selection(reciter, surah)
        val library = fixture().copy(ready = setOf(voice("ayoub-qaloun", 1), voice("trabelsi-qaloun", 67), voice("hosary-qaloun", 2)))
        assertEquals(voice("trabelsi-qaloun", 67), library.copy(preferredReciter = "trabelsi-qaloun").firstReady())
        assertEquals(voice("hosary-qaloun", 2), library.copy(preferredReciter = "moudhafer-qaloun").firstReady())
        assertNull(library.copy(ready = emptySet()).firstReady())
    }

    @Test fun completedRecordingOffersReadyNextInItsQueueOrReplaysAtZero() {
        val library = fixture()
        val finished = library.resume!!.copy(completed = true)
        val (next, position) = library.resumeDestination(finished)
        assertEquals(67, next.current.surah)
        assertEquals(0L, position)
        val end = finished.copy(selection = next.current)
        val replay = library.resumeDestination(end, next)
        assertEquals(next, replay.first)
        assertEquals(0L, replay.second)
        assertTrue(QuranAutoBrowse.homeItems(context, library.copy(resume = end, savedQueue = next))
            .first().description.title.toString().startsWith("أعد سورة"))
    }

    @Test fun queueFollowsItsSourceAndNeverSilentlySkipsMissingCatalogueChapters() {
        val library = fixture()
        val first = QuranAutoBrowse.Selection("hosary-qaloun", 1)
        val downloaded = library.queue(first, QuranAutoSource.Downloaded)
        assertEquals(67, downloaded.next()!!.current.surah)
        assertNull(downloaded.previous())
        assertNull(downloaded.next()!!.next())
        assertEquals(2, library.queue(first, QuranAutoSource.Catalogue).next()!!.current.surah)
        val stale = library.queue(first, QuranAutoSource.Favorites)
        assertEquals(first, stale.current)
        assertEquals(listOf(first), stale.items)
    }

    @Test fun queuedDownloadsAndWifiWaitAreVisibleWithoutBeingMarkedReady() {
        val selection = QuranAutoBrowse.Selection("hosary-qaloun", 2)
        val library = fixture().copy(packStates = mapOf(selection to com.tunisianprayertimes.quran.assets.QuranPackState(
            com.tunisianprayertimes.quran.assets.QuranPackStatus.WaitingForWifi)))
        val row = QuranAutoBrowse.homeItems(context, library.copy(resume = null))[1]
        assertEquals(1L, row.description.extras!!.getLong(QuranAutoBrowse.DOWNLOAD_STATUS))
        assertTrue(row.description.subtitle.toString().contains("Wi-Fi"))
    }

    private fun fixture(): QuranAutoLibrary {
        val ready = setOf(QuranAutoBrowse.Selection("hosary-qaloun", 1), QuranAutoBrowse.Selection("hosary-qaloun", 67))
        val reciter = QuranAudioController.reciter("hosary-qaloun")
        val tracks = mapOf(reciter.id to QuranRecitationTimings.load(context, reciter))
        return QuranAutoLibrary(listOf(com.tunisianprayertimes.quran.QuranSurah(1, "الفاتحة", 1),
            com.tunisianprayertimes.quran.QuranSurah(2, "البقرة", 2), com.tunisianprayertimes.quran.QuranSurah(67, "الملك", 562)),
            tracks, ready, listOf(QuranAutoBrowse.Selection("hosary-qaloun", 67)), emptyList(),
            QuranAutoPlace(ready.first(), positionMs = 12_000L, ayah = 2))
    }

}
