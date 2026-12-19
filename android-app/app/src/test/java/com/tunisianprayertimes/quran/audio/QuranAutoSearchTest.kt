package com.tunisianprayertimes.quran.audio

import com.tunisianprayertimes.quran.QuranSurah
import com.tunisianprayertimes.quran.normalizeQuranSearch
import java.io.File
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuranAutoSearchTest {
    private val mushaf = JSONObject(File("src/main/assets/quran/index.json").readText())
    // The app's 114 surahs and their verses: any number said, or a word said that is also a surah's name, is one of them.
    private val surahs = mushaf.getJSONArray("surahs").let { rows ->
        List(rows.length()) { index -> rows.getJSONObject(index).let {
            QuranSurah(it.getInt("number"), it.getString("name"), it.getInt("page"), it.getInt("verseCount"))
        } }
    }
    private val preferred = QuranAutoBrowse.Selection("ayoub-qaloun", 2)

    private fun search(query: String, title: String? = null, artist: String? = null) =
        QuranAutoSearch.command(query, title, artist, surahs, preferred)

    private fun play(reciterId: String, surah: Int, ayah: Int? = null) =
        QuranAutoSearch.Command.Play(QuranAutoBrowse.Selection(reciterId, surah), ayah)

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

    @Test fun aSurahIsPlayedFromTheVerseSaid() {
        listOf("سورة الكهف من الآية 10", "شغّل سورة الكهف الآية العاشرة", "الكهف الآية عشرة", "الآية 10 من سورة الكهف",
            "سورة الكهف من 10", "سورة 18 الآية 10", "حطلي الكهف م الآية عشرة",
        ).forEach { assertEquals(it, play(preferred.reciterId, 18, 10), search(it)) }
        assertEquals(play("hosary-qaloun", 2, 125), search("سورة البقرة من الآية مية وخمسة وعشرين بصوت الحصري"))
        assertEquals(play(preferred.reciterId, 36, 15), search("ياسين الآية خمسطاش"))
        assertEquals(play(preferred.reciterId, 3, 21), search("آل عمران الآية الحادية والعشرين"))
        // A count is no verse; a verse the surah does not have is not understood.
        assertEquals(play(preferred.reciterId, 67), search("سورة الملك 3 مرات"))
        assertNull(search("سورة الفاتحة الآية 8"))
    }

    @Test fun aVerseKnownByItsNameIsItsNumberInTheAppsMushaf() {
        val kursi = search("شغّل آية الكرسي") as QuranAutoSearch.Command.Play
        val endings = search("خواتيم سورة البقرة بصوت الحصري") as QuranAutoSearch.Command.Play
        assertEquals(play(preferred.reciterId, 2, kursi.ayah), kursi)
        assertEquals(play("hosary-qaloun", 2, endings.ayah), endings)
        // The verses' opening words there: the numbers are the app's, not Hafs's.
        val entries = mushaf.getJSONArray("entries").let { rows -> List(rows.length(), rows::getJSONObject) }
        fun text(command: QuranAutoSearch.Command.Play) = entries
            .filter { it.getInt("surah") == command.selection.surah && it.getInt("ayah") == command.ayah }
            .joinToString(" ") { normalizeQuranSearch(it.getString("text")) }
        assertTrue(text(kursi), text(kursi).startsWith("الله لا اله الا هو الحي القيوم"))
        assertTrue(text(endings), text(endings).contains("امن الرسول"))
        val light = search("آية النور") as QuranAutoSearch.Command.Play
        val debt = search("آية الدين") as QuranAutoSearch.Command.Play
        assertTrue(text(light), light.selection.surah == 24 && text(light).startsWith("الله نور"))
        assertTrue(text(debt), debt.selection.surah == 2 && text(debt).contains("تداينتم بدين"))
        // Given apart from the surah the Assistant heard.
        assertEquals(kursi, QuranAutoSearch.command("آية الكرسي", "البقرة", null, surahs, preferred))
    }

    @Test fun theLastVersesOfASurahStartWhereTheirCountSays() {
        fun last(surah: Int, count: Int) = play(preferred.reciterId, surah, surahs[surah - 1].verseCount!! - count + 1)
        assertEquals(last(18, 10), search("آخر عشر آيات من سورة الكهف"))
        assertEquals(last(2, 1), search("آخر آية في سورة البقرة"))
        listOf("الآيتان الأخيرتان من سورة البقرة", "آخر زوز آيات م البقرة", "خواتيم البقرة", "آخر آيات سورة البقرة",
            "خاتمة سورة البقرة").forEach { assertEquals(it, last(2, 2), search(it)) }
        // The closing verses known by those words: Al-Kahf's last ten, Al-Hashr's last three.
        assertEquals(last(18, 10), search("خواتيم سورة الكهف"))
        assertEquals(last(59, 3), search("آخر سورة الحشر"))
        // Which verses are meant is not said.
        assertNull(search("خواتيم سورة يس"))
    }

    @Test fun versesAreReadAsSaidInTunisianAndInFusha() {
        listOf(
            Triple("سورة البقرة الآية مئة وأحد عشر", 2, 111), Triple("سورة البقرة الآية مية خمسة", 2, 105),
            Triple("سورة البقرة الآية الخمسة والعشرين", 2, 25), Triple("سورة الكهف الآية الحداش", 18, 11),
            Triple("سورة البقرة من الآية الخمسطاش", 2, 15),
        ).forEach { (request, surah, ayah) -> assertEquals(request, play(preferred.reciterId, surah, ayah), search(request)) }
        assertEquals(QuranAutoSearch.Command.Verse(15), search("الآية الخمسطاش"))
        // A count after the surah's name is no verse.
        listOf("سورة الإخلاص تلاثة خطرات", "سورة الإخلاص 3 مرات").forEach { assertEquals(it, play(preferred.reciterId, 112), search(it)) }
    }

    @Test fun aVerseSaidWithNoSurahIsOneOfTheSurahHeard() {
        listOf("الآية 5", "روح للآية 5", "بالآية 5", "كمل من الآية رقم 5", "الآيات من 5 إلى 10", "verses 5 to 10",
            "امشي للآية الخامسة", "انتقل إلى الآية خمسة",
        ).forEach { assertEquals(it, QuranAutoSearch.Command.Verse(5), search(it)) }
        assertEquals(QuranAutoSearch.Command.Verse(5, "hosary-qaloun"), search("بصوت الحصري من الآية 5"))
        assertEquals(QuranAutoSearch.Command.Verse(13), search("الآية تلطاش"))
        listOf("الآية عدد 9", "الآية9", "من الآية 9 في السورة نفسها", "أعد القراءة من الآية 9", "هزّني للآية تسعة",
            "من الآية 9 إلى الآية 12").forEach { assertEquals(it, QuranAutoSearch.Command.Verse(9), search(it)) }
        // A verse no surah has, a word not known, a number that may be a surah's, a part or a count: not understood.
        listOf("الآية 0", "الآية 300", "عمّ الآية 5", "18 الآية 5", "الجزء 30 الآية 5", "الآية 5 ثلاث مرات")
            .forEach { assertNull(it, search(it)) }
    }

    @Test fun aVerseOnOrBackAndTheSurahFromItsStartAreUnderstood() {
        mapOf(
            QuranAutoSearch.Command.Next to listOf("انتقل إلى السورة التالية", "السورة القادمة", "فوّت هالسورة",
                "تخطى هذه السورة", "عدّي السورة هاذي", "قدّم للسورة الجاية يعيشك", "التالي", "next surah"),
            QuranAutoSearch.Command.Previous to listOf("ارجع إلى السورة السابقة", "السورة التي قبلها", "رجّعني للسورة اللي فاتت",
                "ارجع سورة واحدة", "رجّع سورة لتالي"),
            QuranAutoSearch.Command.NextVerse to listOf("الآية التالية", "شغّل الآية اللي بعدها", "انتقل إلى الآية التالية",
                "الآية التي تليها", "فوّت ها الآية", "تقدّم آية", "آية لقدام"),
            QuranAutoSearch.Command.PreviousVerse to listOf("الآية السابقة من فضلك", "الآية الماضية", "رجّع آية",
                "ارجع آية واحدة", "عاود الآية اللي فاتت", "إذا سمحت الآية السابقة"),
            // The verse heard again, never the one before it: «الآية السابقة» is.
            QuranAutoSearch.Command.RepeatVerse to listOf("عاود الآية", "أعد هذه الآية", "أعد الآية مرة ثانية", "عاود",
                "عاود الآية من الأول", "الآية من الأول"),
            QuranAutoSearch.Command.Verse(1) to listOf("السورة من الأول", "عاود السورة من البداية", "ابدأ من جديد", "ارجع للأول",
                "start over", "أعد تشغيل السورة", "عاودلي هالسورة", "شغّل السورة من أولها", "عاودها م اللول", "م الأول",
                "أعد التشغيل"),
        ).forEach { (command, requests) -> requests.forEach { assertEquals(it, command, search(it)) } }
        // A step of several verses, no way said, or the first surah: not understood as a step.
        listOf("ارجع ثلاث آيات", "انتقل إلى السورة").forEach { assertNull(it, search(it)) }
        assertEquals(play(preferred.reciterId, 1), search("السورة رقم 1"))
        assertEquals(QuranAutoSearch.Command.Verse(1), search("الآية الأولى"))
    }

    @Test fun pauseAndResumeAreUnderstoodInFushaAndTunisian() {
        listOf("وقّف", "أوقف التلاوة مؤقتًا", "حبّس القراءة شوية", "وقف القرآن من فضلك", "pause", "وقّفو", "حبّسو يعيشك",
            "طفّي القرآن", "أوقفه الآن", "توقف عن القراءة", "انتظر لحظة", "وقّف شوية باش نهز التليفون", "يزي هكا",
            "وقّف على أوقات الصلاة تونس", "بربي حبّسها", "أرجوك وقف", "بركا",
            // What is heard, named: a pause, never that surah from its start.
            "وقّف سورة البقرة", "أوقف تلاوة سورة الكهف", "وقّف القراءة متاع سورة البقرة",
        ).forEach { assertEquals(it, QuranAutoSearch.Command.Pause, search(it)) }
        listOf("استأنف التلاوة", "كمّل القراءة", "زيد", "resume", "أكمل من حيث توقفت", "استمر في القراءة", "كمّلها يعيشك",
            "زيد كمّل", "رجّع القرآن", "حطلي السورة اللي كنت نسمع فيها", "كمّل من البلاصة اللي حبست فيها", "شغّل القرآن",
            "تشغيل", "استئناف التشغيل",
        ).forEach { assertEquals(it, QuranAutoSearch.Command.Resume, search(it)) }
        // A surah named: on from where it was left; played, or said from its start, from its start.
        listOf("كمّل سورة البقرة", "كمّللي البقرة", "نكمّلو سورة البقرة", "بالله كمّل سورة البقرة", "نحب نكمّل البقرة",
            "شغّل سورة البقرة من وين وقّفت").forEach { assertEquals(it, QuranAutoSearch.Command.Continue(2), search(it)) }
        assertEquals(QuranAutoSearch.Command.Continue(18, "hosary-qaloun"), search("تابع الكهف بصوت الحصري"))
        assertEquals(play(preferred.reciterId, 18), search("شغّل سورة الكهف"))
        assertEquals(play(preferred.reciterId, 18), search("كمّل الكهف من الأول"))
        // A verse of the surah heard, never a surah: «كمّل من 5».
        assertEquals(QuranAutoSearch.Command.Verse(5), search("كمّل من 5"))
        // A pause later, the volume, or a number with no «سورة» or «الآية»: not understood.
        listOf("وقّف بعد عشرة دقايق", "وقّف بعد سورة الملك", "زيد الصوت", "روح ل 15").forEach { assertNull(it, search(it)) }
    }

    @Test fun aPartAPageOrATimeIsNeverReadAsASurahNumber() {
        listOf("السورة التالية بصوت الحصري", "الجزء 5", "روح للجزء 30", "شغّل من الدقيقة 5").forEach { assertNull(it, search(it)) }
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
        listOf("غيّر القارئ من فضلك", "next reciter", "بصوت قارئ آخر", "نفس السورة بصوت آخر", "بدّلي الشيخ", "قارئ غيره",
            "القارئ اللي بعدو", "تغيير القارئ", "نحب نسمع شيخ آخر").forEach {
            assertEquals(it, QuranAutoSearch.Command.NextReciter, search(it))
        }
        assertEquals(QuranAutoSearch.Command.Reciter("hosary-qaloun"), search("غيّر القارئ للحصري"))
        assertNull(search("سورة الملك", artist = "قارئ آخر"))
    }

    @Test fun aStepBackIsTheTimeSaidAndANumberSaidWithATimeIsNoSurah() {
        assertEquals(QuranAutoSearch.Command.Rewind(10_000L), search("ارجع 10 ثواني"))
        assertEquals(QuranAutoSearch.Command.Rewind(60_000L), search("ارجع دقيقة"))
        assertEquals(QuranAutoSearch.Command.Rewind(30_000L), search("ارجع نص دقيقة"))
        assertEquals(QuranAutoSearch.Command.Rewind(30_000L), search("rewind 30 seconds"))
        assertEquals(QuranAutoSearch.Command.Rewind(10_000L), search("رجّع شوية من فضلك"))
        assertEquals(QuranAutoSearch.Command.Rewind(15_000L), search("عد إلى الخلف خمس عشرة ثانية"))
        assertEquals(QuranAutoSearch.Command.Rewind(5_000L), search("أعد آخر خمس ثوان"))
        listOf("ارجع للخلف", "رجّعها شوية لتالي", "ارجع بضع ثوان").forEach {
            assertEquals(it, QuranAutoSearch.Command.Rewind(10_000L), search(it))
        }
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
            "لا، غيّرها للحصري", "لا، بدّلها بالحصري", "لا، حوّلها للحصري", "لا، رجّعها للحصري", "لا، كمّل بالحصري",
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
            "play al xyz by husary").forEach { assertNull(it, search(it)) }
    }

    @Test fun aSurahIsKnownByItsOtherNamesAndItsLatinName() {
        mapOf("سورة سبحان" to 17, "نحب نسمع سورة الرحمان" to 55, "المعوذتين" to 113, "حطلي حزب سبّح" to 87, "جزء عمّ" to 78,
            "surah al kahf" to 18, "sourate yassine" to 36).forEach { (request, surah) ->
            assertEquals(request, play(preferred.reciterId, surah), search(request))
        }
        assertEquals(play("hosary-qaloun", 18), search("play al kahf by husary"))
        assertEquals(play(preferred.reciterId, 36, 10), search("surah yaseen verse 10"))
        // The verse said in the request, the surah given apart.
        assertEquals(play(preferred.reciterId, 2, 20), search("سورة البقرة من الآية 20", title = "سورة البقرة"))
    }

    @Test fun aReciterNotInTheAppIsNotUnderstood() {
        // Neither a surah taken from another reciter's name, nor another voice instead.
        listOf("بصوت محمد أيوب", "سورة الملك لمحمد أيوب", "بصوت عبد الرحمن السديس", "سورة الملك بصوت مشاري العفاسي",
            "سورة الملك للعفاسي", "شغّل محمد صديق المنشاوي", "سورة البقرة برواية حفص", "الحصري أو أيوب", "شغّل ياسين الجزائري",
            "محمد المحيسني", "سورة الملك لعبد الله بصفر",
        ).forEach { assertNull(it, search(it)) }
        assertEquals(play("hosary-qaloun", 67), search("سورة الملك من الحصري"))
    }

    @Test fun structuredMediaSelectionWinsOverAResumeCommand() {
        // The surah picked out of the request is the one gone on with, from where it was left.
        assertEquals(QuranAutoSearch.Command.Continue(67), search("واصل", "الملك"))
    }

    @Test fun reviewVoiceRequestsSelectTheExistingHifzWorkflowWithoutInferringGrades() {
        assertEquals(QuranAutoSearch.Command.ReviewDaily, search("شغّل المراجعة"))
        assertEquals(QuranAutoSearch.Command.ReviewNotebook, search("مراجعة الدفتر"))
        assertEquals(QuranAutoSearch.Command.ReviewContinue, search("كمّل المراجعة"))
        assertNull(search("تذكرتها دون مساعدة"))
    }

}
