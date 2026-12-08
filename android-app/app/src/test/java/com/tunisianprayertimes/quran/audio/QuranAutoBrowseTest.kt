package com.tunisianprayertimes.quran.audio

import android.app.Application
import android.content.Context
import android.media.browse.MediaBrowser
import androidx.test.core.app.ApplicationProvider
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
        val items = QuranAutoBrowse.rootItems(context)

        assertEquals(listOf(QuranAutoBrowse.HOME_PARENT_ID, QuranAutoReview.PARENT_ID, QuranAutoBrowse.FAVORITES_PARENT_ID),
            items.map { it.mediaId })
        assertTrue(items.all { it.flags and MediaBrowser.MediaItem.FLAG_BROWSABLE != 0 })
        assertTrue(items.none { it.flags and MediaBrowser.MediaItem.FLAG_PLAYABLE != 0 })
    }

    @Test
    fun listeningListsSurahsAsDirectPlayableEntries() {
        val library = fixture().copy(resume = null)
        val rows = QuranAutoBrowse.homeItems(context, library)
        assertEquals(library.surahs.map { QuranAutoBrowse.surahMediaId(QuranAudioController.DEFAULT_RECITER_ID, it.number) },
            rows.map { it.mediaId })
        assertTrue(rows.all { it.isPlayable && !it.isBrowsable })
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
        assertEquals(QuranAutoBrowse.mediaId(library.favorites.single(), QuranAutoSource.Favorites), favorite.mediaId)
        assertEquals(2L, favorite.description.extras!!.getLong(QuranAutoBrowse.DOWNLOAD_STATUS))
        val catalogue = QuranAutoBrowse.homeItems(context, library.copy(resume = null))
        assertEquals(0L, catalogue[1].description.extras!!.getLong(QuranAutoBrowse.DOWNLOAD_STATUS))
        assertTrue(catalogue[1].description.subtitle.toString().contains("تحتاج تنزيلًا"))
    }

    @Test fun resumeShowsTheActualVerseAndSavedPosition() {
        val resume = QuranAutoBrowse.homeItems(context, fixture()).first()
        assertEquals(QuranAutoBrowse.RESUME_PLAY_ID, resume.mediaId)
        assertEquals("تابع سورة الفاتحة", resume.description.title.toString())
        assertEquals("محمود خليل الحصري · الآية 2", resume.description.subtitle.toString())
    }

    @Test fun listeningPrefersTheLastReciterAndFallsBackToDownloadedAudio() {
        val base = fixture()
        val last = QuranAutoBrowse.Selection("ayoub-qaloun", 1)
        val fallback = QuranAutoBrowse.Selection("trabelsi-qaloun", 2)
        val library = base.copy(ready = base.ready + last + fallback, resume = QuranAutoPlace(last))
        val home = QuranAutoBrowse.homeItems(context, library)
        assertEquals(QuranAutoBrowse.RESUME_PLAY_ID, home.first().mediaId)
        assertTrue(home.all { it.isPlayable })
        val voices = QuranAutoBrowse.voices(context, library)
        assertEquals(QuranAudioController.reciters.map { it.name }, voices.map { it.description.title })
        assertEquals("القارئ المحدّد", voices[1].description.subtitle)
        assertEquals("من بداية السورة", voices.first().description.subtitle)
        assertEquals(QuranAutoBrowse.VoiceChoice(last, false), QuranAutoBrowse.voiceChoice(voices[1].mediaId!!))
        assertTrue(QuranAutoBrowse.voiceChoice(voices.first().mediaId!!)!!.fromStart)
        assertEquals(last, QuranAutoBrowse.selectionFromMedia(home[1].mediaId!!))
        assertEquals(fallback, QuranAutoBrowse.selectionFromMedia(home[2].mediaId!!))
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
            .first().description.title.toString().startsWith("أعد الاستماع"))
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
        return QuranAutoLibrary(listOf(com.tunisianprayertimes.quran.QuranSurah(1, "الفاتحة", 1),
            com.tunisianprayertimes.quran.QuranSurah(2, "البقرة", 2), com.tunisianprayertimes.quran.QuranSurah(67, "الملك", 562)),
            emptyMap(), ready, listOf(QuranAutoBrowse.Selection("hosary-qaloun", 67)), emptyList(),
            QuranAutoPlace(ready.first(), positionMs = 12_000L, ayah = 2))
    }

}
