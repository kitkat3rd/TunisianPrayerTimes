package com.tunisianprayertimes.quran.audio

import com.tunisianprayertimes.quran.QuranSurah
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuranAutoSearchTest {
    private val surahs = listOf(
        QuranSurah(1, "الفاتحة", 1), QuranSurah(2, "البقرة", 2),
        QuranSurah(36, "يس", 440), QuranSurah(67, "الملك", 562), QuranSurah(114, "الناس", 604),
    )
    private val preferred = QuranAutoBrowse.Selection("ayoub-qaloun", 2)

    private fun search(query: String, title: String? = null, artist: String? = null) =
        QuranAutoSearch.command(query, title, artist, surahs, preferred)

    private fun play(reciterId: String, surah: Int) = QuranAutoSearch.Command.Play(QuranAutoBrowse.Selection(reciterId, surah))

    @Test fun spokenArabicNamesIgnoreDiacriticsAndMatchTheReciter() {
        assertEquals(play("hosary-qaloun", 67), search("سورة المُلْك بصوت الحُصري"))
        assertEquals(play("hosary-qaloun", 67), search("سورة الملك للحصري"))
        assertEquals(play("moudhafer-qaloun", 67), search("سورة الملك لمنير"))
    }

    @Test fun structuredAssistantFieldsTakePrecedenceOverTheQuery() {
        assertEquals(play("trabelsi-qaloun", 67), search("البقرة", title = "الملك", artist = "أحمد خضر الطرابلسي"))
    }

    @Test fun chapterNumbersAcceptArabicAndPersianDigits() {
        listOf("سورة ٦٧", "سورة ۶۷", "chapter 67").forEach { query ->
            assertEquals(QuranAutoSearch.Command.Play(preferred.copy(surah = 67)), search(query))
        }
    }

    @Test fun unknownContentIsRejectedInsteadOfPlayingAnUnrelatedChapter() {
        assertNull(search("طلب غير معروف"))
        assertNull(search("سورة غير معروفة بصوت الحصري"))
        assertNull(search("سورة 200"))
        assertNull(search("الملك", artist = "قارئ غير معروف"))
        assertNull(search("الحصري", title = "سورة غير معروفة"))
        // A surah name not known, or a verse number, beside a reciter: not a request for the voice alone.
        assertNull(search("شغّل ياسين بصوت الحصري"))
        assertNull(search("بصوت الحصري من الآية 5"))
        assertNull(search("الآية 5"))
    }

    @Test fun naturalArabicAndTunisianCommandsAreExplicit() {
        listOf("", "القرآن الكريم", "كمّل من وين وقّفت", "واصل القرآن", "كمل من وين حبست", "شغّل القرآن").forEach {
            assertEquals(it, QuranAutoSearch.Command.Resume, search(it))
        }
        assertEquals(QuranAutoSearch.Command.Downloaded, search("شغّل المحمّل"))
        assertEquals(QuranAutoSearch.Command.Favorites, search("شغل المفضلة"))
        assertEquals(QuranAutoSearch.Command.Next, search("السورة الجاية"))
        assertEquals(QuranAutoSearch.Command.Rewind, search("رجّع عشرة ثواني"))
        assertNull(search("كمل كتاب غير معروف"))
    }

    @Test fun aReciterNamedAloneChangesTheVoiceOfTheListening() {
        assertEquals(QuranAutoSearch.Command.Reciter("hosary-qaloun"), search("الحصري"))
        assertEquals(QuranAutoSearch.Command.Reciter("trabelsi-qaloun"), search("بصوت الطرابلسي"))
        assertEquals(QuranAutoSearch.Command.Reciter("hosary-qaloun"), search("كمّل بصوت الشيخ محمود خليل الحصري"))
        assertEquals(QuranAutoSearch.Command.Reciter("moudhafer-qaloun"), search("شغّل القرآن بصوت منير"))
        assertEquals(QuranAutoSearch.Command.Reciter("moudhafer-qaloun"), search("بمنير"))
        assertEquals(QuranAutoSearch.Command.Reciter("trabelsi-qaloun"), search("الطرابلسي", artist = "أحمد خضر الطرابلسي"))
        assertEquals(play("moudhafer-qaloun", 67), search("سورة الملك للمظفر"))
    }

    @Test fun structuredMediaSelectionWinsOverAResumeCommand() {
        assertEquals(QuranAutoSearch.Command.Play(preferred.copy(surah = 67)), search("واصل", "الملك"))
    }

    @Test fun reviewVoiceRequestsSelectTheExistingHifzWorkflowWithoutInferringGrades() {
        assertEquals(QuranAutoSearch.Command.ReviewDaily, search("شغّل المراجعة"))
        assertEquals(QuranAutoSearch.Command.ReviewNotebook, search("مراجعة الدفتر"))
        assertEquals(QuranAutoSearch.Command.ReviewContinue, search("كمّل المراجعة"))
        assertNull(search("تذكرتها دون مساعدة"))
    }

}
