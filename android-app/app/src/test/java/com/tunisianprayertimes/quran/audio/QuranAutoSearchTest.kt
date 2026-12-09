package com.tunisianprayertimes.quran.audio

import com.tunisianprayertimes.quran.QuranSurah
import java.io.File
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuranAutoSearchTest {
    // The app's 114 surahs: any number said, or a word said that is also a surah's name, is one of them.
    private val surahs = JSONObject(File("src/main/assets/quran/index.json").readText()).getJSONArray("surahs").let { rows ->
        List(rows.length()) { index -> rows.getJSONObject(index).let { QuranSurah(it.getInt("number"), it.getString("name"), it.getInt("page")) } }
    }
    private val preferred = QuranAutoBrowse.Selection("ayoub-qaloun", 2)

    private fun search(query: String, title: String? = null, artist: String? = null) =
        QuranAutoSearch.command(query, title, artist, surahs, preferred)

    private fun play(reciterId: String, surah: Int) = QuranAutoSearch.Command.Play(QuranAutoBrowse.Selection(reciterId, surah))

    @Test fun spokenArabicNamesIgnoreDiacriticsAndMatchTheReciter() {
        assertEquals(play("hosary-qaloun", 67), search("سورة المُلْك بصوت الحُصري"))
        assertEquals(play("hosary-qaloun", 67), search("سورة الملك للحصري"))
        assertEquals(play("moudhafer-qaloun", 67), search("سورة الملك لمنير"))
        // A surah's other name, and the surah named after «سورة» rather than a longer name said later.
        assertEquals(play("hosary-qaloun", 36), search("شغّل ياسين بصوت الحصري"))
        assertEquals(play("ayoub-qaloun", 67), search("سورة تبارك بصوت أيوب"))
        assertEquals(play(preferred.reciterId, 18), search("سورة الكهف يوم الجمعة"))
    }

    @Test fun theSurahNamedFirstOrByItsOpeningWordsIsTheOneAskedFor() {
        assertEquals(play(preferred.reciterId, 18), search("الكهف تاع الجمعة"))
        assertEquals(play(preferred.reciterId, 2), search("سورة البقرة بصوت جميل"))
        assertEquals(play(preferred.reciterId, 18), search("قراءة الكهف"))
        assertEquals(play(preferred.reciterId, 103), search("سورة والعصر"))
        assertEquals(play(preferred.reciterId, 112), search("قل هو الله أحد"))
        assertEquals(play(preferred.reciterId, 78), search("سورة عمّ"))
        listOf("عم", "خطبة الجمعة").forEach { assertNull(it, search(it)) }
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
    }

    @Test fun aVersePartOrPageIsNeverReadAsASurahNumber() {
        listOf("الآية 5", "بصوت الحصري من الآية 5", "الآيات من 5 إلى 10", "كمل من الآية رقم 5", "verses 5 to 10",
            "السورة التالية بصوت الحصري", "الجزء 5", "روح للآية 10", "بالآية 5", "روح للجزء 30", "شغّل من الدقيقة 5",
        ).forEach { assertNull(it, search(it)) }
        assertEquals(play(preferred.reciterId, 5), search("سورة 5 الآية 10"))
        assertEquals(play(preferred.reciterId, 5), search("سورة المائدة من الآية 10"))
    }

    @Test fun naturalArabicAndTunisianCommandsAreExplicit() {
        listOf("", "القرآن الكريم", "كمّل من وين وقّفت", "واصل القرآن", "كمل من وين حبست", "شغّل القرآن").forEach {
            assertEquals(it, QuranAutoSearch.Command.Resume, search(it))
        }
        assertEquals(QuranAutoSearch.Command.Downloaded, search("شغّل المحمّل"))
        assertEquals(QuranAutoSearch.Command.Favorites, search("شغل المفضلة"))
        assertEquals(QuranAutoSearch.Command.Next, search("السورة الجاية"))
        assertEquals(QuranAutoSearch.Command.Rewind(10_000L), search("رجّع عشرة ثواني"))
        assertNull(search("كمل كتاب غير معروف"))
    }

    @Test fun aRequestIsUnderstoodWithTheWordsSaidAroundIt() {
        assertEquals(QuranAutoSearch.Command.Next, search("السورة التالية من فضلك"))
        assertEquals(QuranAutoSearch.Command.Next, search("شغّل لي السورة اللي بعدها"))
        assertEquals(QuranAutoSearch.Command.Next, search("السورة الموالية"))
        assertEquals(QuranAutoSearch.Command.Previous, search("لو سمحت اللي قبلها"))
        assertEquals(QuranAutoSearch.Command.Favorites, search("حط لي المفضلة"))
        // A blessing said for «من فضلك», or «الآن», is no family name after a surah named as a person is.
        assertEquals(play(preferred.reciterId, 19), search("شغّل مريم الله يرحم والديك"))
        assertEquals(play(preferred.reciterId, 19), search("شغّل مريم الله يعيشك"))
        assertEquals(play("hosary-qaloun", 19), search("شغّل مريم الله يخليك بصوت الحصري"))
        assertEquals(play(preferred.reciterId, 12), search("شغّل يوسف الحين"))
        // The reciter button, said: the reciter named stays a request for that reciter.
        assertEquals(QuranAutoSearch.Command.NextReciter, search("غيّر القارئ من فضلك"))
        assertEquals(QuranAutoSearch.Command.NextReciter, search("next reciter"))
        assertEquals(QuranAutoSearch.Command.Reciter("hosary-qaloun"), search("غيّر القارئ للحصري"))
    }

    @Test fun aStepBackIsTheTimeSaidAndANumberSaidWithATimeIsNoSurah() {
        assertEquals(QuranAutoSearch.Command.Rewind(10_000L), search("ارجع 10 ثواني"))
        assertEquals(QuranAutoSearch.Command.Rewind(60_000L), search("ارجع دقيقة"))
        assertEquals(QuranAutoSearch.Command.Rewind(30_000L), search("ارجع نص دقيقة"))
        assertEquals(QuranAutoSearch.Command.Rewind(30_000L), search("rewind 30 seconds"))
        assertEquals(QuranAutoSearch.Command.Rewind(10_000L), search("رجّع شوية من فضلك"))
        listOf("10 ثواني", "ارجع 10", "الحصري 3 مرات", "go back 30", "رجّعني 10", "jump back 15").forEach { assertNull(it, search(it)) }
        // Back to a surah named is that surah, and back to a reciter that reciter.
        assertEquals(play(preferred.reciterId, 18), search("ارجع لسورة الكهف"))
        assertEquals(QuranAutoSearch.Command.Reciter("hosary-qaloun"), search("go back to husary"))
    }

    @Test fun aReciterNamedAloneChangesTheVoiceOfTheListeningHoweverItIsAsked() {
        listOf("الحصري", "كمّل بصوت الشيخ محمود خليل الحصري", "نفس السورة بصوت الحصري", "شغل لي الحصري",
            "استمع لتلاوة الحصري", "الصوت متاع الحصري", "غيّر القارئ للحصري", "play quran in the voice of al husary",
            "switch to husary", "غيّر القارئ للشيخ الحصري", "بدّل بصوت الحصري", "حوّل للحصري",
            // A «no» said first, then the reciter asked for.
            "لا، غيّرها للحصري", "لا، بدّلها بالحصري", "لا، حوّلها للحصري", "لا، رجّعها للحصري", "لا، كمّل بالحصري", "موش أيوب، بالحصري",
        ).forEach { assertEquals(it, QuranAutoSearch.Command.Reciter("hosary-qaloun"), search(it)) }
        assertEquals(QuranAutoSearch.Command.Reciter("trabelsi-qaloun"), search("بصوت الطرابلسي"))
        assertEquals(QuranAutoSearch.Command.Reciter("moudhafer-qaloun"), search("شغّل القرآن بصوت منير"))
        assertEquals(QuranAutoSearch.Command.Reciter("moudhafer-qaloun"), search("بمنير"))
        assertEquals(QuranAutoSearch.Command.Reciter("trabelsi-qaloun"), search("الطرابلسي", artist = "أحمد خضر الطرابلسي"))
        assertEquals(play("moudhafer-qaloun", 67), search("سورة الملك للمظفر"))
        assertEquals(play(preferred.reciterId, 12), search("سورة يوسف الكاملة"))
    }

    @Test fun aReciterNamedWithAWordNotUnderstoodIsNotAVoiceChange() {
        // A surah, a list or a review not known beside the name: not the surah heard in that voice instead.
        listOf("عمّ بصوت الحصري", "سبّح بصوت الحصري", "المراجعة بصوت الحصري", "المفضلة بصوت الحصري",
            "play al kahf by husary").forEach { assertNull(it, search(it)) }
    }

    @Test fun aReciterExcludedOrNotInTheAppIsNotUnderstood() {
        // Neither the reciter excluded, nor a surah taken from another reciter's name, nor another voice instead.
        listOf("غير الحصري", "قارئ غير الحصري", "بدل الحصري", "anything but husary", "غير الشيخ الحصري", "بدلاً من الحصري",
            "ما تشغلش الحصري", "متشغلش الحصري", "يزّي من الحصري", "don't play husary", "بصوت محمد أيوب",
            "سورة الملك لمحمد أيوب", "بصوت عبد الرحمن السديس", "سورة الملك بصوت مشاري العفاسي", "سورة الملك للعفاسي",
            "شغّل محمد صديق المنشاوي", "سورة البقرة برواية حفص", "الحصري أو أيوب", "شغّل ياسين الجزائري", "محمد المحيسني",
            "سورة الملك لعبد الله بصفر", "موش بالحصري", "لا للحصري", "شغّل القرآن موش بالحصري", "سورة الملك موش بالحصري",
            "ما تشغلش بصوت الحصري", "لا تغيّرها للحصري", "لا أريد بصوت الحصري", "لا الحصري ولا أيوب",
            // With a surah, refused in the words of other countries, or in words not known.
            "شغّل سورة الملك بس مو بصوت الحصري", "سورة الملك ماشي بالحصري", "سورة الملك ليس بصوت الحصري", "سورة الملك مب بالحصري",
            "سورة الملك متشغلش الحصري", "سورة الملك بلاش تشغل الحصري", "سورة الملك يزّي من الحصري", "سورة الملك منغير الحصري",
            "سورة الملك بعيد عن الحصري",
        ).forEach { assertNull(it, search(it)) }
        // The reciter wanted, said with one who is not.
        assertEquals(QuranAutoSearch.Command.Reciter("ayoub-qaloun"), search("بدّل الحصري بأيوب"))
        assertEquals(QuranAutoSearch.Command.Reciter("ayoub-qaloun"), search("موش الحصري، بأيوب"))
        assertEquals(play("hosary-qaloun", 67), search("سورة الملك بصوت الحصري بدل الطرابلسي"))
        assertEquals(play("ayoub-qaloun", 67), search("سورة الملك بصوت أيوب مو الحصري"))
        assertEquals(play("hosary-qaloun", 67), search("سورة الملك من الحصري"))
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
