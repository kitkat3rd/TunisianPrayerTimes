package com.tunisianprayertimes.quran.audio

import com.tunisianprayertimes.quran.QuranSurah
import com.tunisianprayertimes.quran.normalizeQuranSearch
import com.tunisianprayertimes.quran.quranSurahByLatinName

/** Matches spoken chapter/reciter names without changing Quran text or guessing an unknown request. */
internal object QuranAutoSearch {
    sealed interface Command {
        data object Resume : Command
        /** «وقّف», «حبّس القراءة»: what the pause button does. */
        data object Pause : Command
        data object Downloaded : Command
        data object Favorites : Command
        data object Next : Command
        data object Previous : Command
        /** «الآية التالية», «الآية السابقة»: the verse after, or before, the one heard. */
        data object NextVerse : Command
        data object PreviousVerse : Command
        /** «عاود الآية»: the verse heard again, as the previous button goes within a verse. */
        data object RepeatVerse : Command
        /** Back by the time said, «ارجع دقيقة»; by the car's own step when none is, «ارجع شوية». */
        data class Rewind(val ms: Long = StepBackMs) : Command
        data object ReviewDaily : Command
        data object ReviewNotebook : Command
        data object ReviewContinue : Command
        /** A surah from its start, or from the verse said: «سورة البقرة من الآية 20», «آية الكرسي». */
        data class Play(val selection: QuranAutoBrowse.Selection, val ayah: Int? = null) : Command
        /** «كمّل سورة البقرة»: that surah from where it was left, in [reciterId]'s voice when one is named. */
        data class Continue(val surah: Int, val reciterId: String? = null) : Command
        /** A reciter named without a surah: the listening goes on in that reciter's voice. */
        data class Reciter(val reciterId: String) : Command
        /**
         * A verse said with no surah, «روح للآية 15»: of the surah heard, or else of the last one heard, in [reciterId]'s
         * voice when one is named. «السورة من الأول» is its first verse.
         */
        data class Verse(val ayah: Int, val reciterId: String? = null) : Command
        /** «غيّر القارئ», "next reciter": what the player's reciter button does. */
        data object NextReciter : Command
    }

    private const val StepBackMs = 10_000L

    fun command(query: String, title: String?, artist: String?, surahs: List<QuranSurah>,
        preferred: QuranAutoBrowse.Selection,
    ): Command? {
        val spoken = words(query)
        if (title.isNullOrBlank() && artist.isNullOrBlank()) {
            // «لو سمحت شغّل لي السورة التالية»: the words said around a request change nothing in it.
            val forms = plainForms(spoken)
            for (form in forms) {
                Fixed[form.joinToString(" ")]?.let { return it }
                rewindMs(form)?.let { return Command.Rewind(it) }
                step(form)?.let { return it }
                if (restarts(form)) return Command.Verse(1)
                if (verbWith(form, PauseVerbs, PauseWords)) return Command.Pause
                if (verbWith(form, ResumeVerbs, ResumeWords) || heardBefore(form)) return Command.Resume
                if (otherReciter(form)) return Command.NextReciter
            }
            // «وقّف سورة البقرة»: a pause names what is heard, never something else to play; «وقّف بعد سورة الملك», a pause
            // later, is not understood.
            forms.firstOrNull { form -> PauseVerbs.any { startsAt(form, 0, it) } }?.let { form ->
                return Command.Pause.takeIf { pausesNow(form) }
            }
        }
        // «قارئ آخر» given as the reciter asked for, with nothing else asked: «سورة الملك» with it names no reciter.
        if (title.isNullOrBlank() && !artist.isNullOrBlank() &&
            (plainForms(spoken).any(::otherReciter) || spoken.isEmpty() && otherReciter(withoutPlease(words(artist))))
        ) return Command.NextReciter
        // Nor in a surah or a reciter asked for: «شغّل مريم الله يخليك».
        val request = withoutPlease(spoken)
        return match(request, title, artist, surahs)?.let { (reciter, surah, ayah) ->
            when {
                surah != null && ayah == null && goesOn(spoken) -> Command.Continue(surah, reciter?.id)
                surah != null -> Command.Play(QuranAutoBrowse.Selection(reciter?.id ?: preferred.reciterId, surah), ayah)
                ayah != null -> Command.Verse(ayah, reciter?.id)
                reciter != null -> Command.Reciter(reciter.id)
                else -> Command.Play(preferred)
            }
        }
    }

    /** The request as said; then without «من فضلك» or «الله يخليك»; then without the verb before it, «شغّل لي». */
    private fun plainForms(spoken: List<String>): List<List<String>> {
        val plain = withoutPlease(spoken)
        val bare = LeadingVerbs.filter { startsAt(plain, 0, it) }.maxByOrNull { it.size }?.let { plain.drop(it.size) }
        return listOfNotNull(spoken, plain, bare).distinct()
    }

    /**
     * [spoken] without what is said around a request, each said whole: the courtesy before and after it, «لو سمحت»,
     * «الله يرحم والديك», «باهي»; after it, the app's name, «على أوقات الصلاة تونس», or «مرة أخرى».
     */
    private fun withoutPlease(spoken: List<String>): List<String> {
        var request = spoken
        while (true) {
            val after = Afterwords.filter { startsAt(request, request.size - it.size, it) }.maxByOrNull { it.size }
            val before = Courtesies.filter { startsAt(request, 0, it) }.maxByOrNull { it.size }
            request = when {
                after != null -> request.dropLast(after.size)
                before != null -> request.drop(before.size)
                else -> return request
            }
        }
    }

    /**
     * «حبّس القراءة شوية», «كمّل التلاوة», «كمّل من وين وقّفت»: one of [verbs] first, then only [after]'s words, if any, up
     * to what is said of why or until when, or of where it stopped: «وقّف شوية باش نهز التليفون».
     */
    private fun verbWith(request: List<String>, verbs: List<List<String>>, after: Set<String>): Boolean {
        val verb = verbs.filter { startsAt(request, 0, it) }.maxByOrNull { it.size } ?: return false
        return clauseOf(request.drop(verb.size)).all { among(it, after) }
    }

    /** [rest] up to what is said of why, until when or where it stopped. */
    private fun clauseOf(rest: List<String>): List<String> =
        rest.take(rest.indices.firstOrNull { at -> ClauseStarts.any { startsAt(rest, at, it) } } ?: rest.size)

    /** After a pause verb, what is paused, «سورة البقرة», «القراءة متاع الكهف»; not when, «بعد سورة الملك», "at its end". */
    private fun pausesNow(request: List<String>): Boolean {
        val verb = PauseVerbs.filter { startsAt(request, 0, it) }.maxByOrNull { it.size } ?: return false
        return clauseOf(request.drop(verb.size)).none { among(it, LaterWords) }
    }

    /**
     * «كمّل سورة البقرة», «نكمّلو البقرة», «شغّل البقرة من وين وقّفت»: the surah named from where it was left; not «كمّل
     * الكهف من الأول».
     */
    private fun goesOn(spoken: List<String>): Boolean {
        val forms = plainForms(spoken)
        if (forms.any { form -> form.indices.any { at -> fromStartAt(form, at) != null } }) return false
        return forms.any { form -> GoOnVerbs.any { startsAt(form, 0, it) } } || spoken.any { among(it, LeftOffWords) }
    }

    /** «من الأول», «م البداية», «من جديد» said at [at]: where it ends; null when it is not. */
    private fun fromStartAt(request: List<String>, at: Int): Int? =
        (at + 2).takeIf { request.getOrNull(at) in FromWords && among(request.getOrNull(at + 1), StartWords) }

    /**
     * «عاود السورة من الأول», «ابدأ من البداية», «ارجع للأول», «من أولها»: the surah heard from its start. Not «عاود»
     * alone, which may ask for the verse again, nor «السورة الأولى», another surah.
     */
    private fun restarts(request: List<String>): Boolean {
        val verb = RestartVerbs.filter { startsAt(request, 0, it) }.maxByOrNull { it.size }
        val rest = request.drop(verb?.size ?: 0)
        if (verb == null && rest.none { among(it, FromWords) }) return false
        return rest.all { among(it, RestartWords) } && rest.any { among(it, StartWords) }
    }

    /**
     * «ارجع عشر ثوان», "rewind 30 seconds", «ارجع شوية», «عد إلى الخلف خمس عشرة ثانية», «أعد آخر خمس ثوان»: how far
     * back, in milliseconds; null for any other request.
     */
    private fun rewindMs(request: List<String>): Long? {
        val verb = RewindVerbs.filter { startsAt(request, 0, it) }.maxByOrNull { it.size } ?: return null
        val after = request.drop(verb.size)
        val rest = after.filter { it !in RewindFillers && it !in BackWords }
        // «ارجع» alone may ask for the surah before: «ارجع للخلف», or "rewind", is a step back by itself.
        if (rest.isEmpty()) return StepBackMs.takeIf { after.any { it in BackWords } || verb == listOf("rewind") }
        if (rest.all { it in LittleWords }) return StepBackMs
        val (unitMs, alone) = TimeUnits[rest.last()] ?: return null
        val amount = rest.dropLast(1)
        val count = when {
            amount.isEmpty() -> alone ?: return null
            // «بضع ثوان»: as many as «ثوان» alone.
            amount.size == 1 && amount[0] in FewWords -> alone ?: 3.0
            amount.size == 1 && amount[0] in AmountWords -> AmountWords.getValue(amount[0])
            else -> numberAt(amount, 0, ordinals = false)?.takeIf { it.second == amount.size }?.first?.toDouble() ?: return null
        }
        return (count * unitMs).toLong().takeIf { it > 0 }
    }

    /** Where a step goes: on, back, or the same again. */
    private enum class Way { On, Back, Again }

    /**
     * «انتقل إلى السورة التالية», «فوّت هالآية», «رجّع آية لتالي», «عاود الآية», «الآية اللي فاتت», "next verse": the
     * surah or the verse after, before, or again, its words said in any order. With no surah or verse said, «التالي» or
     * «فوّت» is the surah after, and «عاود» the verse again; «عاود الآية من الأول», the verse again from its start. Null
     * when a word is none of these, or no way is said: «انتقل إلى السورة», «ارجع» alone, which may be a step back in time.
     */
    private fun step(request: List<String>): Command? {
        val verb = StepVerbs.keys.filter { startsAt(request, 0, it) }.maxByOrNull { it.size }
        var verse: Boolean? = null
        var said: Way? = null
        var shift: Way? = null
        var fromStart = false
        var at = verb?.size ?: 0
        while (at < request.size) {
            val way = StepWays.keys.filter { startsAt(request, at, it) }.maxByOrNull { it.size }
            if (way != null) {
                said = StepWays.getValue(way)
                at += way.size
                continue
            }
            val start = fromStartAt(request, at)
            if (start != null) {
                fromStart = true
                at = start
                continue
            }
            val word = request[at]
            when {
                word in Shifts -> shift = Shifts.getValue(word)
                among(word, VerseNouns) -> if (verse == false) return null else verse = true
                among(word, SurahNouns) -> if (verse == true) return null else verse = false
                !among(word, StepFillers) -> return null
            }
            at++
        }
        val going = said ?: shift ?: verb?.let { StepVerbs[it] }
        // From its start: the verse heard again; a surah from its start is a restart's, said by itself.
        if (fromStart) return Command.RepeatVerse.takeIf { verse == true && said == null && going != Way.On }
        return when (verse) {
            true -> when (going) {
                Way.On -> Command.NextVerse
                Way.Back -> Command.PreviousVerse
                Way.Again -> Command.RepeatVerse
                null -> null
            }
            false -> when (going) {
                Way.On -> Command.Next
                Way.Back -> Command.Previous
                Way.Again -> Command.Verse(1)
                null -> null
            }
            null -> when {
                said != null -> if (said == Way.On) Command.Next else Command.Previous
                shift == null && going == Way.On -> Command.Next
                shift == null && going == Way.Again && verb?.size == 1 -> Command.RepeatVerse
                else -> null
            }
        }
    }

    /** «غيّر الشيخ», «قارئ آخر», «نفس السورة بصوت آخر», "another reciter": the next reciter, with no name said. */
    private fun otherReciter(request: List<String>): Boolean {
        val verb = ChangeVerbs.filter { startsAt(request, 0, it) }.maxByOrNull { it.size }
        var voice = false
        var other = false
        var at = verb?.size ?: 0
        while (at < request.size) {
            val phrase = OtherOnes.filter { startsAt(request, at, it) }.maxByOrNull { it.size }
            if (phrase != null) {
                other = true
                at += phrase.size
                continue
            }
            val word = request[at]
            when {
                among(word, ReciterNouns) -> voice = true
                !among(word, OtherFillers) -> return false
            }
            at++
        }
        return voice && (verb != null || other)
    }

    /** «حطلي السورة اللي كنت نسمع فيها», «اللي كنت نسمع»: what was heard last, gone on with. */
    private fun heardBefore(request: List<String>): Boolean {
        val at = request.indexOfFirst { it in Relatives }
        return (at == 0 || at == 1 && among(request[0], HeardNouns)) && request.getOrNull(at + 1) in WasWords
    }

    /** A reciter's name said in a request, or, with no [reciter], a recitation the app does not have. */
    private data class Said(val reciter: QuranReciter?, val start: Int, val end: Int)

    /** A verse said, «الآية العاشرة», and the words it is said in. */
    private data class VerseSaid(val ayah: Int, val start: Int, val end: Int)

    /** What a request names: a reciter, a surah, a verse, each maybe not. */
    private data class Asked(val reciter: QuranReciter?, val surah: Int?, val ayah: Int?)

    /**
     * The reciter, the surah and the verse named, any of them maybe absent. Null for what the car cannot play: a surah or
     * a reciter not known («بصوت عبد الرحمن السديس», «للعفاسي», «ياسين الجزائري»), another reciter's name («محمد أيوب»),
     * two reciters, a verse the surah does not have, or a part, a page or a time with no surah. A reciter or a verse
     * named with no surah takes only the words such a request is said with: any other, «عمّ بصوت الحصري», «عمّ الآية 5»,
     * may be a surah not known, and the request is not understood.
     */
    private fun match(spoken: List<String>, title: String?, artist: String?, surahs: List<QuranSurah>): Asked? {
        val requestedTitle = words(title.orEmpty())
        val requestedArtist = words(artist.orEmpty())
        val reciterWords = requestedArtist.ifEmpty { spoken }
        val said = saidIn(reciterWords)
        if (said.any { it.reciter == null }) return null
        val reciters = said.mapNotNull { it.reciter }.distinct()
        if (reciters.size > 1) return null
        val reciter = reciters.singleOrNull()
        if (reciter == null && requestedArtist.isNotEmpty()) return null
        val names = surahNames(surahs, OtherSurahNames)
        val afterKeyword = surahNames(surahs, OtherSurahNames + AfterSurahWord)
        if (said.isEmpty() && namesSomeone(spoken, names)) return null
        // The names said are no surah's: «بصوت محمد …» does not ask for surah 47; nor is «السورة نفسها».
        val chapter = withoutThisSurah(requestedTitle.ifEmpty {
            spoken.mapIndexed { index, word -> if (requestedArtist.isEmpty() && said.any { index in it.start until it.end }) "" else word }
        })
        if (requestedTitle.isEmpty() && namesAPerson(chapter, names)) return null
        // «آخر عشر آيات من سورة الكهف», «خواتيم سورة الكهف»; «خواتيم سورة يس», whose verses are not said, is not understood.
        val ending = ending(chapter, surahs, afterKeyword)
        if (ending != null && ending.ayah == null) return null
        val named = ending?.let { it.surah to it.ayah!! } ?: namedVerse(chapter)
        val verse = verseIn(chapter) ?: fromNumber(chapter)
        val passage = chapter.any(::isPassage)
        fun known(number: Int) = number.takeIf { n -> surahs.any { it.number == n } }
        // «سورة …», or a part known by the surah it starts with: «حزب سبّح», «جزء عمّ».
        val keyword = chapter.indices.firstOrNull { at ->
            isSurahWord(chapter[at]) || among(chapter[at], PartWords) && nameSpan(chapter, at + 1, afterKeyword) != null
        } ?: -1
        // The surah, and where the words said after its name start: a number there is a verse.
        val found: Pair<Int, Int?>? = when {
            named != null -> named.first to null
            keyword >= 0 -> {
                // The surah named after «سورة», whatever follows: «سورة الكهف يوم الجمعة», «سورة عمّ».
                val at = if (chapter.getOrNull(keyword + 1) in NumberWords) keyword + 2 else keyword + 1
                nameSpan(chapter, at, afterKeyword)
                    ?: chapter.getOrNull(at)?.toIntOrNull()?.let(::known)?.let { it to at + 1 } ?: return null
            }
            // The name said first, whole: «الكهف تاع الجمعة». After «عبد» or «يوم», a person's name or a day's.
            else -> chapter.indices.firstNotNullOfOrNull { at -> nameSpan(chapter, at, names)?.takeIf { chapter.getOrNull(at - 1) !in NamePrefixes } }
                // «من الآية 5», «كمّل من 5», «الجزء 30», «3 مرات», "go back 30": with a verse, a part, a page, a time or a
                // step back, a number is no surah's.
                ?: chapter.takeUnless { passage || verse != null || it.any { word -> among(word, StepBackWords) } }
                    ?.indexOfFirst { it.toIntOrNull() != null }?.takeIf { it >= 0 }?.let { at ->
                        // «روح ل 15»: a surah's or a verse's, not said.
                        if (chapter.getOrNull(at - 1) in ToWords) return null
                        val number = chapter[at].toInt()
                        if (number !in 1..114) return null
                        known(number)?.let { it to null }
                    }
        }
        val surah = found?.first
        // With the surah given apart, «سورة البقرة», the verse said in the request: «سورة البقرة من الآية 20», «آية الكرسي».
        val asked = if (requestedTitle.isEmpty() || surah == null || named != null || verse != null) null
            else (ending(spoken, surahs, afterKeyword)?.takeIf { it.surah == surah }?.ayah
                ?: namedVerse(spoken)?.takeIf { it.first == surah }?.second ?: (verseIn(spoken) ?: fromNumber(spoken))?.ayah)
        val ayah = named?.second ?: verse?.ayah ?: found?.second?.let { verseAfterName(chapter, it) } ?: asked
        if (ayah != null) {
            val count = surah?.let { n -> surahs.firstOrNull { it.number == n }?.verseCount } ?: surahs.mapNotNull { it.verseCount }.maxOrNull()
            if (ayah < 1 || count != null && ayah > count) return null
        }
        if (surah == null && passage && ayah == null) return null
        // A verse with no surah, said with a part, a page or a time: «الجزء 30 الآية 5», «الآية 5 ثلاث مرات».
        if (surah == null && ayah != null && chapter.indices.any { at -> isPassage(chapter[at]) && at !in verse!!.start until verse.end }) return null
        if (requestedTitle.isNotEmpty() && surah == null && ayah == null) return null
        if (surah == null && reciter == null && ayah == null && spoken.isNotEmpty() && spoken.joinToString(" ") !in GeneralRequests) return null
        // A reciter or a verse named with no surah: every other word is one such a request is said with, the reciter's
        // names and the verse's words aside. A number besides, «18 الآية 5», may be a surah's: not understood.
        if (surah == null && (reciter != null || ayah != null) && requestedTitle.isEmpty() && requestedArtist.isEmpty()) {
            val allowed = if (ayah != null) VerseRequestWords else ReciterRequestWords
            if (spoken.indices.any { at ->
                    said.none { at in it.start until it.end } && (verse == null || at !in verse.start until verse.end) &&
                        !among(spoken[at], allowed)
                }) return null
        }
        return Asked(reciter, surah, ayah)
    }

    private fun normalize(text: String): String = normalizeQuranSearch(text).map { char ->
        if (char.isDigit()) char.digitToIntOrNull()?.digitToChar() ?: char else char
    }.joinToString("")

    /** The words said, as normalized; digits written against letters are a word of their own: «الآية15». */
    private fun words(text: String): List<String> = normalize(text).replace(DigitsAgainstLetters, " ").split(' ').filter { it.isNotEmpty() }

    private val DigitsAgainstLetters = Regex("(?<=\\p{L})(?=\\d)|(?<=\\d)(?=\\p{L})")

    private fun startsAt(words: List<String>, at: Int, phrase: List<String>): Boolean =
        at >= 0 && at + phrase.size <= words.size && phrase.indices.all { words[at + it] == phrase[it] }

    /**
     * A word, and the word without a preposition, «و» or «ها» written joined to it: «للحصري» «الحصري», «بمنير» «منير»,
     * «والعفاسي» «العفاسي», «هالسورة» «السورة».
     */
    private fun bases(word: String): List<String> {
        if (word.length < 4) return listOf(word)
        return when {
            word.startsWith("لل") -> listOf(word, "ال" + word.drop(2))
            word[0] in "لبوف" -> listOf(word, word.drop(1))
            word.startsWith("كال") -> listOf(word, word.drop(1))
            word.startsWith("هال") && word.length > 5 -> listOf(word, word.drop(1))
            else -> listOf(word)
        }
    }

    private fun among(word: String?, set: Set<String>) = word != null && bases(word).any { it in set }

    private fun isSurahWord(word: String) = among(word, SurahWords)

    private fun isVoice(word: String) = among(word, VoiceWords) || among(word, ReadingWords)

    /** Where [phrase] is first said in [request], its first word maybe with a preposition joined. */
    private fun findIn(request: List<String>, phrase: List<String>): Int? = request.indices.firstOrNull { at ->
        startsAt(request, at + 1, phrase.drop(1)) && phrase[0] in bases(request[at])
    }

    /**
     * Each reciter named, where his name is first said, all of it; and each recitation the app does not have. A first
     * name before a reciter's, not one of his own, is another person's: «محمد أيوب».
     */
    private fun saidIn(request: List<String>): List<Said> {
        val inApp = QuranAudioController.reciters.mapNotNull { reciter ->
            aliases(reciter).mapNotNull { alias ->
                val name = words(alias)
                findIn(request, name)?.let { at -> Said(reciter, at, at + name.size) }
            }.minWithOrNull(compareBy<Said> { it.start }.thenByDescending { it.end })?.let { anotherPerson(request, it) ?: it }
        }
        return inApp + OtherReciters.mapNotNull { name ->
            findIn(request, name)?.let { at -> Said(null, at, at + name.size) }
        }
    }

    /** «محمد أيوب», «لأحمد الحصري»: before a reciter's name, a first name that is not his own. */
    private fun anotherPerson(request: List<String>, said: Said): Said? {
        val own = said.reciter?.let(::givenNames) ?: return null
        var at = said.start - 1
        while (at >= 0 && (request[at] in TitleWords || request[at] in own)) at--
        if (!among(request.getOrNull(at), FirstNames)) return null
        return Said(null, at, said.end)
    }

    /** «آية الكرسي», «خواتيم سورة البقرة»: a verse known by its name; its surah and its number in the app's mushaf. */
    private fun namedVerse(request: List<String>): Pair<Int, Int>? =
        NamedVerses.firstNotNullOfOrNull { (name, verse) -> verse.takeIf { findIn(request, name) != null } }

    /**
     * «الآية 20», «من الآية العاشرة», «للآية رقم مية وخمسة», "verse 20": the verse said first, and the words it is said in;
     * with the last verse of a range said, «الآيات من 5 إلى 10», which the listening reaches on from the first. A word for
     * a verse with no number after it, «آيات من سورة الكهف», says none.
     */
    private fun verseIn(request: List<String>): VerseSaid? = request.indices.firstNotNullOfOrNull { at ->
        if (!among(request[at], VerseWords)) return@firstNotNullOfOrNull null
        var next = at + 1
        while (next < request.size && (request[next] in NumberWords || request[next] in FromWords)) next++
        // «الآية الخامسة», «الآية الخمسطاش»: an ordinal names one verse; not after «الآيات», «الآيات العشر», which counts
        // them, nor after «من»: «الآية من الأول» is the verse from its start.
        val ordinals = !among(request[at], VersesWords) && (at + 1 until next).none { request[it] in FromWords }
        val (ayah, end) = numberAt(request, next, ordinals) ?: return@firstNotNullOfOrNull null
        VerseSaid(ayah, at, rangeEnd(request, end))
    }

    /**
     * Where a verse said at [end]'s left ends: with the last verse of a range said after it, «من الآية 5 إلى الآية 10»,
     * «من 5 حتى 10», where that one ends; else [end].
     */
    private fun rangeEnd(request: List<String>, end: Int): Int {
        if (request.getOrNull(end) !in RangeWords) return end
        // The word for a verse may be said again before the last.
        val last = if (among(request.getOrNull(end + 1), VerseWords)) end + 2 else end + 1
        return numberAt(request, last)?.second ?: end
    }

    /** «كمّل من 5», «ابدأ من عشرين»: a number after «من», no word for a verse said, is a verse's, never a surah's. */
    private fun fromNumber(request: List<String>): VerseSaid? = request.indices.firstNotNullOfOrNull { at ->
        if (request[at] !in FromWords) return@firstNotNullOfOrNull null
        val (ayah, end) = numberAt(request, at + 1, ordinals = false) ?: return@firstNotNullOfOrNull null
        // «من 3 مرات», «من الدقيقة 5»: not a verse.
        if (request.getOrNull(end)?.let(::isPassage) == true) return@firstNotNullOfOrNull null
        VerseSaid(ayah, at, rangeEnd(request, end))
    }

    /**
     * The last verses of a surah asked for: «آخر عشر آيات من سورة الكهف», «الآيتان الأخيرتان من البقرة», «آخر زوز آيات
     * من البقرة», «آخر آية في سورة البقرة»: the surah and the first of them. Said with no count, «خواتيم سورة البقرة»,
     * «أواخر الكهف»: the verses the app knows that name for, else a null verse, for which ones are meant is not said.
     */
    private data class Ending(val surah: Int, val ayah: Int?)

    private fun ending(request: List<String>, surahs: List<QuranSurah>, names: List<Pair<List<String>, Int>>): Ending? =
        request.indices.firstNotNullOfOrNull { at ->
            var next = at + 1
            val count: Int?
            when {
                // «آخر عشر آيات», «آخر آيتين», «خواتيم البقرة»
                request[at] in EndWords -> {
                    val number = countAt(request, next)?.also { next = it.second }
                    val noun = request.getOrNull(next)
                    count = when {
                        noun != null && noun in VerseCounts -> { next++; number?.first ?: VerseCounts.getValue(noun) }
                        number != null -> return@firstNotNullOfOrNull null
                        else -> null
                    }
                }
                // «الآية الأخيرة», «الآيات العشر الأخيرة»
                request[at] in VerseCounts -> {
                    val number = countAt(request, next)?.also { next = it.second }
                    if (request.getOrNull(next) !in LastWords) return@firstNotNullOfOrNull null
                    next++
                    count = number?.first ?: VerseCounts.getValue(request[at])
                }
                else -> return@firstNotNullOfOrNull null
            }
            if (request.getOrNull(next) in OfWords) next++
            if (request.getOrNull(next)?.let(::isSurahWord) == true) next++
            val surah = nameSpan(request, next, names)?.first ?: return@firstNotNullOfOrNull null
            val verses = surahs.firstOrNull { it.number == surah }?.verseCount
            Ending(surah, when {
                count == null -> KnownEndings[surah]
                verses == null || count !in 1..verses -> null
                else -> verses - count + 1
            })
        }

    /** A count said at [at], «عشر», «زوز», «10», also with «ال», «العشر»; and where it ends. */
    private fun countAt(request: List<String>, at: Int): Pair<Int, Int>? = numberAt(request, at, ordinals = false)
        ?: request.getOrNull(at)?.takeIf { it.startsWith("ال") }?.let { CardinalWords[it.drop(2)] }?.let { it.value to at + 1 }

    /** [request] with the surah heard, «السورة نفسها», «هذه السورة», «هالسورة», said as no word: it names no surah. */
    private fun withoutThisSurah(request: List<String>): List<String> {
        val plain = request.toMutableList()
        var at = 0
        while (at < plain.size) {
            val phrase = ThisSurah.filter { startsAt(plain, at, it) }.maxByOrNull { it.size }
            if (phrase == null) at++ else repeat(phrase.size) { plain[at++] = "" }
        }
        return plain
    }

    /**
     * «البقرة 20», «سورة البقرة من 20», «سورة البقرة م عشرين»: the verse said right after a surah's name, which ends at
     * [after]. Not a count or a time: «سورة الملك 3 مرات».
     */
    private fun verseAfterName(request: List<String>, after: Int): Int? {
        val at = if (request.getOrNull(after) in FromWords) after + 1 else after
        val (number, end) = numberAt(request, at, ordinals = false) ?: return null
        return number.takeUnless { request.getOrNull(end)?.let(::isPassage) == true }
    }

    /**
     * The number said from [at], and where it ends: digits, or words, Fusha or Tunisian, «مية وخمسة وعشرين», «إحدى عشرة»,
     * «خمسطاش»; ordinals too when [ordinals] is, «الخامسة والعشرين», and as Tunisian says them, a number with «ال»:
     * «الخمسطاش», «الخمسة والعشرين». Null when no number is said there.
     */
    private fun numberAt(request: List<String>, at: Int, ordinals: Boolean = true): Pair<Int, Int>? {
        request.getOrNull(at)?.toIntOrNull()?.let { return it to at + 1 }
        fun word(text: String) = CardinalWords[text] ?: OrdinalWords[text]?.takeIf { ordinals }
            ?: text.takeIf { ordinals && it.length > 3 && it.startsWith("ال") }?.let { CardinalWords[it.drop(2)] }
        // Each number word with where it ends in [request]; null for «و», also written joined: «وخمسين».
        val parts = ArrayList<Pair<NumberWord?, Int>>()
        for (index in at until request.size) {
            val text = request[index]
            val whole = word(text)
            val joined = if (text.length > 2 && text[0] == 'و') word(text.drop(1)) else null
            when {
                // «مئة وأحد عشر»: after a number, «وأحد» is «و» and «أحد», not «واحد».
                parts.isNotEmpty() && joined != null -> { parts += null to index; parts += joined to index + 1 }
                whole != null -> parts += whole to index + 1
                parts.isEmpty() -> break
                text == "و" -> parts += null to index + 1
                else -> break
            }
        }
        fun part(index: Int) = parts.getOrNull(index)?.first
        fun and(index: Int) = index < parts.size && parts[index].first == null
        var first = 0
        var total = 0
        // «مية», «ميتين و...»: the hundreds first, the rest after «و», or right after: «مية خمسة».
        part(0)?.takeIf { it.order == NumberOrder.Hundreds }?.let { hundreds ->
            total = hundreds.value
            first = when {
                and(1) && part(2)?.order?.takeIf { it != NumberOrder.Hundreds } != null -> 2
                part(1)?.order?.takeIf { it != NumberOrder.Hundreds } != null -> 1
                else -> return total to parts[0].second
            }
        }
        val number = part(first) ?: return null
        total += number.value
        var end = parts[first].second
        when (number.order) {
            NumberOrder.Hundreds -> return null
            NumberOrder.Ones -> when {
                // «خمسة عشر», «الحادية عشرة»
                part(first + 1)?.value == 10 -> { total += 10; end = parts[first + 1].second }
                // «خمسة وعشرين», «الخامسة والعشرين»
                and(first + 1) && part(first + 2)?.order == NumberOrder.Tens -> { total += part(first + 2)!!.value; end = parts[first + 2].second }
            }
            else -> Unit
        }
        return total to end
    }

    /**
     * «بصوت عبد الرحمن السديس», "by Sudais": after a word for a reciter's voice, a name the app does not know. Not how it
     * is recited, «بصوت جميل», nor, after «قراءة» or «تلاوة», the surah read: «قراءة الكهف».
     */
    private fun namesSomeone(request: List<String>, names: List<Pair<List<String>, Int>>): Boolean = request.indices.any { at ->
        val reading = among(request[at], ReadingWords)
        if (!reading && !among(request[at], VoiceWords)) return@any false
        val next = (at + 1 until request.size).firstOrNull { request[it] !in TitleWords && !isVoice(request[it]) }
            ?: return@any false
        val word = request[next]
        // A word said in a request, a verse or a number is no name: «أعد القراءة من الآية 25».
        if (among(word, ReciterRequestWords) || isPassage(word) || word.toIntOrNull() != null) return@any false
        !isSurahWord(word) && word !in VoiceAdjectives && !(reading && nameSpan(request, next, names) != null)
    }

    /**
     * «ياسين الجزائري», «محمد المحيسني»: a first name, a surah's name too, then a family name: a person the app does
     * not have. Not after «سورة», «سورة يوسف الكاملة», nor before a word said in a request or another surah's name.
     */
    private fun namesAPerson(request: List<String>, names: List<Pair<List<String>, Int>>): Boolean = request.indices.any { at ->
        val family = request.getOrNull(at + 1)?.takeIf { it.length > 3 && it.startsWith("ال") } ?: return@any false
        // «الله» ends a name only after «عبد»: in «شغّل مريم الله يخليك», a blessing.
        if (family == "الله" && !among(request[at], Servant)) return@any false
        among(request[at], GivenNames) && !isSurahWord(request.getOrNull(at - 1).orEmpty()) &&
            !among(family, ReciterRequestWords) && family.removePrefix("ال") !in ReciterRequestWords &&
            !isPassage(family) && nameSpan(request, at + 1, names) == null
    }

    /** «للآية», «بالجزء», «الدقيقة»: a verse, a part, a page or a time, a preposition or «ال» joined or not. */
    private fun isPassage(word: String): Boolean = bases(word).any { base ->
        listOf(base, base.removePrefix("ال")).any { it in PassageWords || it in TimeWords }
    }

    /**
     * The surah whose name starts at [at], its longest name there, and where the name ends; also with «و» joined,
     * «والعصر», or in Latin letters, «al kahf».
     */
    private fun nameSpan(request: List<String>, at: Int, names: List<Pair<List<String>, Int>>): Pair<Int, Int>? {
        val word = request.getOrNull(at)?.takeIf { it.isNotEmpty() } ?: return null
        names.firstOrNull { (name, _) -> startsAt(request, at, name) }?.let { (name, number) -> return number to at + name.size }
        if (word.all { it in 'a'..'z' }) return latinName(request, at)
        if (word.length < 5 || !word.startsWith("وال")) return null
        val plain = request.toMutableList().apply { this[at] = word.drop(1) }
        return names.firstOrNull { (name, _) -> startsAt(plain, at, name) }?.let { (name, number) -> number to at + name.size }
    }

    /** «al kahf», «yasin»: the surah whose Latin name starts at [at], its longest there; not the words a request is said with. */
    private fun latinName(request: List<String>, at: Int): Pair<Int, Int>? = (minOf(3, request.size - at) downTo 1).firstNotNullOfOrNull { size ->
        val span = request.subList(at, at + size)
        span.takeIf { words -> words.all { it.isNotEmpty() && it.all { char -> char in 'a'..'z' } && it !in LatinWords } }
            ?.let { quranSurahByLatinName(it.joinToString(" ")) }?.let { it to at + size }
    }

    private fun aliases(reciter: QuranReciter): List<String> = listOf(reciter.name, reciter.shortName) + when (reciter.id) {
        // As a recognizer may write them: «الحسري», «المضفر».
        "hosary-qaloun" -> listOf("حصري", "محمود الحصري", "الحسري", "حسري", "husary", "hosary", "hussary")
        "ayoub-qaloun" -> listOf("أيوب", "ركباوي", "ayoub", "rekbaoui")
        "trabelsi-qaloun" -> listOf("أحمد الطرابلسي", "طرابلسي", "trabelsi")
        "moudhafer-qaloun" -> listOf("منير", "مظفر", "المضفر", "مضفر", "moudhafer", "mudhaffar", "muzaffar")
        else -> emptyList()
    }

    /** A reciter's own names before the one he is known by: «محمود خليل» for «الحصري». */
    private fun givenNames(reciter: QuranReciter): Set<String> = (words(reciter.name).dropLast(1) + when (reciter.id) {
        "hosary-qaloun" -> listOf("mahmoud", "mahmud", "khalil")
        "ayoub-qaloun" -> listOf("ayoub")
        "trabelsi-qaloun" -> listOf("ahmed", "ahmad")
        "moudhafer-qaloun" -> listOf("mounir", "munir")
        else -> emptyList()
    }).toSet()

    /** The surahs' names and the other names they are known by, longest first, so that «آل عمران» is found whole. */
    private fun surahNames(surahs: List<QuranSurah>, other: List<Pair<String, Int>>): List<Pair<List<String>, Int>> =
        (surahs.map { words(it.name) to it.number } + other.mapNotNull { (name, number) ->
            (words(name) to number).takeIf { surahs.any { it.number == number } }
        }).sortedWith(compareByDescending<Pair<List<String>, Int>> { it.first.size }.thenByDescending { it.first.sumOf(String::length) })

    private fun phrases(vararg values: String): Set<String> = values.mapTo(HashSet()) { words(it).joinToString(" ") }

    private fun wordLists(vararg values: String): List<List<String>> = values.map(::words)

    /** The Quran, or something, asked for: the listening goes on. */
    private val GeneralRequests = phrases("", "قرآن", "القرآن", "القرآن الكريم", "قرآن كريم", "التلاوة", "تلاوة", "القراءة", "القراية",
        "حاجة", "شي", "شيء", "أي حاجة", "أي شيء", "quran", "the quran", "holy quran", "play quran", "something", "anything")

    /** The requests said in so many words, as said once normalized. */
    private val Fixed: Map<String, Command> = buildMap {
        fun say(command: Command, vararg values: String) = phrases(*values).forEach { put(it, command) }
        GeneralRequests.forEach { put(it, Command.Resume) }
        say(Command.Resume, "كمّل", "واصل", "تابع", "كمّل القرآن", "واصل القرآن", "تابع القرآن", "كمّل من وين وقّفت",
            "كمّل من وين حبست", "تابع من حيث توقفت", "resume", "continue", "resume quran", "continue quran")
        say(Command.ReviewDaily, "المراجعة", "مراجعة اليوم", "ابدأ المراجعة", "ابدأ مراجعة اليوم")
        say(Command.ReviewNotebook, "مراجعة الدفتر")
        say(Command.ReviewContinue, "كمّل المراجعة", "تابع المراجعة", "واصل المراجعة")
        say(Command.Downloaded, "المحمّل", "التنزيلات", "الموجود على الهاتف", "downloads")
        say(Command.Favorites, "المفضلة", "المفضلات", "favorites", "favourites")
        say(Command.Pause, "يزي", "يزي هكا", "يزي هكاكا", "بركا", "باركا", "باستا", "كفى", "يكفي", "هذا يكفي", "خلاص", "سكوت",
            "enough", "that's enough", "silence", "quiet")
        say(Command.Next, "السورة التالية", "التالية", "السورة الجاية", "السورة الموالية", "الموالية", "السورة اللي بعدها",
            "اللي بعدها", "السورة اللي بعد", "السورة إلي بعدها", "إلي بعدها", "next surah", "the next surah", "next chapter")
        say(Command.Previous, "السورة السابقة", "السابقة", "السورة إلي قبل", "السورة اللي قبل", "السورة اللي قبلها",
            "اللي قبلها", "السورة إلي قبلها", "إلي قبلها", "previous surah", "the previous surah", "previous chapter")
        say(Command.NextVerse, "الآية التالية", "الآية الجاية", "الآية الموالية", "الآية اللي بعدها", "الآية إلي بعدها",
            "next verse", "the next verse", "next ayah")
        say(Command.PreviousVerse, "الآية السابقة", "الآية اللي قبلها", "الآية إلي قبلها", "الآية اللي فاتت", "الآية إلي فاتت",
            "previous verse", "the previous verse", "previous ayah")
        say(Command.RepeatVerse, "عاود الآية", "أعد الآية", "كرّر الآية", "repeat the verse", "repeat verse", "repeat the ayah")
        say(Command.Verse(1), "السورة من الأول", "السورة من البداية", "من الأول", "من البداية", "من جديد", "من أول السورة",
            "من بداية السورة", "م الأول", "م البداية", "من أولها", "عاود السورة", "أعد السورة", "أعد التشغيل", "إعادة التشغيل",
            "restart", "restart the surah", "start over", "start again", "from the beginning", "from the start")
        say(Command.NextReciter, "غيّر القارئ", "بدّل القارئ", "القارئ التالي", "قارئ آخر", "قارئ ثاني", "غيّر الصوت",
            "صوت آخر", "next reciter", "change reciter", "change the reciter", "another reciter", "other reciter",
            "different reciter", "switch reciter")
    }

    /** Said before a request, «شغّل لي», «عطيني», «اقرأ لي», "play": the request is what follows. */
    private val LeadingVerbs = wordLists("شغّل", "شغّلي", "شغّللي", "شغّل لي", "شغّلنا", "شغّل لنا", "حط", "حطلي", "حط لي",
        "اسمع", "نسمع", "نحب نسمع", "حبيت نسمع", "نحب", "أريد", "نريد", "بغيت", "خلّي", "خلّيني نسمع", "عطيني", "أعطني",
        "اعطيني", "جيبلي", "جيب لي", "هات", "هاتلي", "هات لي", "سمّعني", "أسمعني", "سمّعنا", "أسمعنا", "اقرأ", "اقرأ لي",
        "اقرألي", "اقرأ لنا", "استمع", "استمع إلى", "استمع ل", "أريد أن أسمع", "أريد الاستماع", "أريد الاستماع إلى",
        "أود الاستماع", "أود الاستماع إلى", "أود سماع", "تنجم تشغّل", "تنجم تشغّلي", "ممكن تشغّل", "ممكن تشغّلي",
        "هل يمكنك تشغيل", "يمكنك تشغيل", "قم بتشغيل", "تشغيل", "افتح", "افتحلي",
        "play", "play the", "go to", "go to the", "skip to", "skip to the")
    private val Please = wordLists("من فضلك", "من فضلكم", "لو سمحت", "لو سمحتم", "لو تسمح", "إذا سمحت", "إذا سمحتم",
        "إن سمحت", "رجاء", "أرجوك", "أرجوكم", "يعيشك", "يعيشكم", "عيشك", "بالله", "بربي", "عافاك", "please")
    /** Said for «من فضلك», before or after a request only: said elsewhere, «الله» may be a name's, «عبد الله». */
    private val Blessings = wordLists("الله يخليك", "الله يرحم والديك", "يرحم والديك", "الله يعطيك الصحة", "يعطيك الصحة",
        "الله يحفظك", "ربي يحفظك", "الله يبارك فيك", "بارك الله فيك", "جزاك الله خيرا", "تعيش")
    /** Said before a request to start it: «باهي، وقّف». */
    private val Openers = wordLists("باهي", "أوكي", "طيب", "يلا", "هيا", "ok", "okay")
    private val Courtesies = Please + Blessings + Openers
    /** The app's name, said after a request: «شغّل الكهف على أوقات الصلاة تونس». */
    private val AppNames = listOf("أوقات الصلاة تونس", "أوقات الصلاة", "تطبيق أوقات الصلاة تونس", "تطبيق أوقات الصلاة",
        "التطبيق", "prayer times tunisia", "tunisian prayer times", "prayer times").flatMap { name ->
        listOf("", "على ", "في ", "من ", "عبر ", "ب", "on ", "in ", "with ", "from ").map { words(it + name) }
    }
    /** «أعد الآية مرة أخرى»: said again, it asks for nothing else. */
    private val AgainWords = wordLists("مرة أخرى", "مرة ثانية", "مرة زادة", "again", "once again", "one more time")
    private val Afterwords = Courtesies + AppNames + AgainWords

    /** What is said after a pause or a resume of why, until when, or of where it stopped: none of it changes the request. */
    private val ClauseStarts = wordLists("باش", "بش", "لكي", "حتى", "لأن", "على خاطر", "خاطر", "من حيث", "من وين", "من البلاصة",
        "من المكان", "من النقطة", "من الموضع", "وين", "حيث", "because", "so", "until", "from where", "where")

    /**
     * The verbs said, as normalized, and the same with "it" or "for me" joined, as Tunisian says them: «وقّفو», «حبّسها»,
     * «كمّللي», «وقّفهالي».
     */
    private fun withObject(vararg verbs: String): List<List<String>> =
        verbs.flatMap { verb -> listOf("", "ه", "ها", "و", "لي", "ي", "هالي", "هولي").map { words(verb + it) } }

    /** The pause button, said: «وقّف», «حبّسو», «أوقف التلاوة مؤقتًا», «طفّي القرآن», «استنّى لحظة». */
    private val PauseVerbs = wordLists("توقّف", "قف", "إيقاف", "استنّى", "انتظر", "اسكت", "pause", "stop", "hold on", "wait") +
        withObject("وقّف", "أوقف", "حبّس", "طفّي", "سكّت")
    private val PauseWords = phrases("مؤقتا", "مؤقت", "القرآن", "القراءة", "القراية", "التلاوة", "السورة", "الصوت", "التشغيل",
        "المراجعة", "القارئ", "الشيخ", "عن", "شوية", "شويا", "شوي", "قليلا", "لحظة", "لحظات", "دقيقة", "ثواني", "هنا", "هكا", "توا",
        "الآن", "it", "the", "quran", "playback", "recitation", "for", "a", "moment", "here", "now")
    /** A pause later, not now: «وقّف بعد سورة الملك», «وقّف كي توفى السورة», "stop at the end". */
    private val LaterWords = phrases("بعد", "عند", "عندما", "كي", "كيف", "لما", "حين", "وقت", "مع", "قبل", "إذا", "after",
        "at", "in", "when", "once", "before")
    /** Go on, said: «كمّل», «كمّلها», «نكمّلو», «واصل», «استأنف». With a surah named, that surah from where it was left. */
    private val GoOnVerbs = wordLists("استأنف", "استئناف", "استمر", "زيد", "نكمّل", "نكمّلو", "خلّي نكمّلو", "خلّينا نكمّلو",
        "نواصل", "نواصلو", "نتابع", "نتابعو", "لنكمل", "لنواصل", "نستأنف", "resume", "continue", "go on", "keep going") +
        withObject("كمّل", "أكمل", "واصل", "تابع")
    /** Play, said: «كمّل», «واصل التلاوة», «شغّلها», «رجّع القرآن», «عاود شغّل القرآن». */
    private val ResumeVerbs = GoOnVerbs + withObject("شغّل") + wordLists("رجّع القرآن", "رجّعلي القرآن", "ارجع للقرآن",
        "ارجع إلى القرآن", "عاود شغّل", "عاود تشغيل", "أعد تشغيل", "إعادة تشغيل")
    private val ResumeWords = phrases("القرآن", "القراءة", "القراية", "التلاوة", "السورة", "الاستماع", "السماع", "التشغيل", "في",
        "توّا", "الآن", "the", "quran", "playback", "recitation", "playing", "now") + ResumeVerbs.filter { it.size == 1 }.flatten()
    /** «من وين وقّفت», "where I left off": where the listening was left. */
    private val LeftOffWords = phrases("وقّفت", "وقّفنا", "وقّفتها", "حبّست", "حبّسنا", "حبّستها", "توقّفت", "توقّفنا", "وصلت",
        "وصلنا", "left", "stopped")

    /** Said to hear the surah again from its start, with [StartWords]: «عاود», «ابدأ», «ارجع», «شغّلها». */
    private val RestartVerbs = wordLists("عاود", "عاودها", "عاودلي", "عاودهالي", "أعد", "أعدها", "ابدأ", "ارجع", "رجّع",
        "رجّعها", "رجّعني", "ارجعني", "رجّعلي", "عاود شغّل", "أعد تشغيل", "إعادة", "شغّل", "شغّله", "شغّلها", "حطّها", "حطّه")
    /** Where it starts again: «ارجع للسورة» alone may ask for the surah heard before. */
    private val StartWords = phrases("الأول", "الأولى", "أول", "اللول", "البداية", "بداية", "جديد", "أولها")
    private val RestartWords = StartWords + phrases("السورة", "من", "م", "إلى", "هذه", "هذي", "هاذي")

    private val RewindVerbs = wordLists("ارجع", "رجّع", "رجّعني", "ارجعني", "رجّعها", "رجّعلي", "ارجعلي", "عد", "رجوع",
        "الرجوع", "أعد آخر", "عاود آخر", "كرّر آخر", "rewind", "back", "go back", "skip back", "jump back")
    private val RewindFillers = phrases("إلى", "by", "a", "an", "the", "for")
    /** Backwards: «للوراء», «لتالي» in Tunisian. */
    private val BackWords = phrases("للوراء", "لوراء", "لورا", "للخلف", "الخلف", "الوراء", "ورا", "لتالي", "back", "backward",
        "backwards")
    private val LittleWords = phrases("شوية", "شويا", "شوي", "قليلا", "قليل", "bit", "little")
    private val FewWords = phrases("بضع", "بعض", "few", "some")

    /** Verbs for a step, and where they go when nothing else says it; no way of their own: «انتقل», «روح». */
    private val StepVerbs: Map<List<String>, Way?> = buildMap {
        fun way(way: Way?, vararg verbs: String) = verbs.forEach { put(words(it), way) }
        way(Way.On, "فوّت", "فوّتها", "فوّتلي", "تخطّى", "تخطي", "تخطّ", "تجاوز", "عدّي", "عدّيها", "قدّم", "قدّملي", "تقدّم",
            "skip", "go forward", "move forward")
        way(Way.Back, "ارجع", "رجّع", "رجّعني", "ارجعني", "رجّعلي", "ارجعلي", "رجّعنا", "رجوع", "الرجوع", "عد", "العودة",
            "عودة", "go back", "back", "move back")
        way(Way.Again, "عاود", "عاودها", "عاودلي", "عاودهالي", "أعد", "أعدها", "أعدلي", "أعد لي", "كرّر", "كرّرها", "كرّرلي",
            "أعد تشغيل", "عاود شغّل", "عاود تشغيل", "إعادة", "إعادة تشغيل", "repeat", "replay")
        way(null, "انتقل", "اذهب", "روح", "امشي", "هزّني", "خوذني", "ودّيني", "خذني", "تابع", "كمّل", "واصل", "go", "go to",
            "jump", "jump to", "move", "move to")
    }
    /** «التالية», «اللي فاتت», "next": the way said. */
    private val StepWays: Map<List<String>, Way> = buildMap {
        fun way(way: Way, vararg phrases: String) = phrases.forEach { put(words(it), way) }
        way(Way.On, "التالية", "التالي", "القادمة", "القادم", "الجاية", "الجاي", "اللي جاية", "إلي جاية", "اللي جاي", "إلي جاي",
            "الموالية", "الموالي", "اللي بعدها", "اللي بعدو",
            "اللي بعده", "إلي بعدها", "إلي بعدو", "التي بعدها", "التي تليها", "اللي تليها", "التي بعد هذه", "اللي بعد هاذي",
            "اللي بعد هذي", "اللي بعد", "إلي بعد", "التي بعد", "بعدها", "next", "following")
        way(Way.Back, "السابقة", "السابق", "الماضية", "الماضي", "الفايتة", "الفايت", "اللي فاتت", "إلي فاتت", "اللي فات", "إلي فات",
            "التي قبلها", "اللي قبلها", "إلي قبلها", "التي تسبقها", "اللي تسبقها", "التي قبل هذه", "اللي قبل هاذي", "اللي قبل هذي",
            "اللي قبل", "إلي قبل", "التي قبل", "قبلها", "previous", "preceding")
    }
    /** «لتالي», «لقدام»: backwards, forwards. */
    private val Shifts: Map<String, Way> = BackWords.associateWith { Way.Back } +
        phrases("لقدام", "للقدام", "قدام", "للأمام", "الأمام", "forward", "forwards", "ahead").associateWith { Way.On }
    private val VerseNouns = phrases("آية", "الآية", "verse", "ayah", "aya")
    private val SurahNouns = phrases("سورة", "السورة", "سورت", "surah", "sura", "chapter")
    /** Said with a step and changing nothing: «إلى», «هذه», «ها», «واحدة», «الحالية». */
    private val StepFillers = phrases("إلى", "ل", "لل", "لي", "لنا", "على", "هذه", "هذي", "هاذي", "هادي", "ها", "هاد", "الحالية", "الحالي",
        "واحدة", "وحدة", "واحد", "زادة", "the", "to", "this", "a", "one", "current")

    /** «غيّر», «بدّلي», «اختر»: said to change the reciter. */
    private val ChangeVerbs = wordLists("غيّر", "غيّرلي", "غيّرها", "بدّل", "بدّلي", "بدّللي", "بدّلها", "بدّلنا", "حوّل",
        "حوّللي", "تغيير", "تبديل", "اختر", "اختار", "انتقل", "انتقل إلى", "change", "switch", "swap")
    /** «آخر», «ثاني», «غيره», «اللي بعدو»: another reciter than the one heard. */
    private val OtherOnes = wordLists("آخر", "أخرى", "ثاني", "ثانية", "غيره", "التالي", "الجاي", "الموالي", "اللي بعدو",
        "إلي بعدو", "اللي بعده", "جديد", "مختلف", "another", "other", "next", "different", "new", "else")
    private val ReciterNouns = phrases("القارئ", "قارئ", "قارئا", "الشيخ", "شيخ", "المقرئ", "مقرئ", "الصوت", "صوت", "reciter",
        "voice", "sheikh", "qari")
    private val OtherFillers = phrases("نفس", "السورة", "هذه", "هذي", "هاذي", "إلى", "ل", "the", "a", "an", "to", "with", "in",
        "same", "surah", "for", "this")

    /** «السورة اللي كنت نسمع فيها»: what was heard. */
    private val Relatives = phrases("اللي", "إلي", "التي", "الذي")
    private val HeardNouns = phrases("السورة", "القرآن", "التلاوة", "القراءة", "القراية", "الآية")
    private val WasWords = phrases("كنت", "كنا", "كانت", "سمعت", "سمعتها", "سمعناها", "وقّفت", "حبست", "توقفت", "خليتها")

    /** A unit of time: its length, and how many are meant when no number is said («ثانيتين», «ثوانٍ»: ten). */
    private val TimeUnits: Map<String, Pair<Long, Double?>> = listOf(
        "ثانية" to (1_000L to 1.0), "ثوان" to (1_000L to 10.0), "ثواني" to (1_000L to 10.0), "ثانيتين" to (1_000L to 2.0),
        "دقيقة" to (60_000L to 1.0), "دقائق" to (60_000L to null), "دقايق" to (60_000L to null), "دقيقتين" to (60_000L to 2.0),
        "second" to (1_000L to 1.0), "sec" to (1_000L to 1.0), "seconds" to (1_000L to 10.0), "secs" to (1_000L to 10.0),
        "minute" to (60_000L to 1.0), "min" to (60_000L to 1.0), "minutes" to (60_000L to null), "mins" to (60_000L to null),
    ).associate { (word, unit) -> normalize(word) to unit }

    private val AmountWords: Map<String, Double> = listOf(
        "واحد" to 1.0, "واحدة" to 1.0, "اثنين" to 2.0, "اثنتين" to 2.0, "زوز" to 2.0, "ثلاث" to 3.0, "ثلاثة" to 3.0,
        "تلاتة" to 3.0, "أربع" to 4.0, "أربعة" to 4.0, "خمس" to 5.0, "خمسة" to 5.0, "ست" to 6.0, "ستة" to 6.0, "سبع" to 7.0,
        "سبعة" to 7.0, "ثمان" to 8.0, "ثماني" to 8.0, "ثمانية" to 8.0, "تمنية" to 8.0, "تسع" to 9.0, "تسعة" to 9.0,
        "عشر" to 10.0, "عشرة" to 10.0, "خمسطاش" to 15.0, "عشرين" to 20.0, "ثلاثين" to 30.0, "تلاتين" to 30.0,
        "أربعين" to 40.0, "خمسين" to 50.0, "ستين" to 60.0, "نص" to 0.5, "نصف" to 0.5, "ربع" to 0.25,
        "one" to 1.0, "two" to 2.0, "three" to 3.0, "four" to 4.0, "five" to 5.0, "six" to 6.0, "seven" to 7.0,
        "eight" to 8.0, "nine" to 9.0, "ten" to 10.0, "fifteen" to 15.0, "twenty" to 20.0, "thirty" to 30.0,
        "forty" to 40.0, "fifty" to 50.0, "sixty" to 60.0, "half" to 0.5, "quarter" to 0.25,
    ).associate { (word, count) -> normalize(word) to count }

    /** A time or a number of times, «3 مرات», «تلاثة خطرات», «40 يوم»: a number said with one is no surah's, no verse's. */
    private val TimeWords = TimeUnits.keys + phrases("ساعة", "مرة", "مرات", "مرتين", "خطرة", "خطرات", "خطرتين", "نوبة", "نوبات",
        "نوبتين", "يوم", "أيام", "ليلة", "ليالي", "أسبوع", "أسابيع", "hour", "hours", "times", "twice", "once", "day", "days",
        "week", "weeks")

    private enum class NumberOrder { Ones, Teens, Tens, Hundreds }
    private data class NumberWord(val value: Int, val order: NumberOrder)

    /** Numbers said in words, in Fusha and in Tunisian, as normalized: «مئتين» and «ميتين» are one word. */
    private val CardinalWords: Map<String, NumberWord> = buildMap {
        fun add(value: Int, order: NumberOrder, vararg forms: String) = forms.forEach { put(normalize(it), NumberWord(value, order)) }
        add(1, NumberOrder.Ones, "واحد", "واحدة", "أحد", "إحدى")
        add(2, NumberOrder.Ones, "اثنين", "اثنان", "اثنتين", "اثنتان", "اتنين", "زوز", "اثنا", "اثني", "اثنتا", "اثنتي")
        add(3, NumberOrder.Ones, "ثلاث", "ثلاثة", "تلاث", "تلاتة", "تلاثة")
        add(4, NumberOrder.Ones, "أربع", "أربعة", "ربعة")
        add(5, NumberOrder.Ones, "خمس", "خمسة")
        add(6, NumberOrder.Ones, "ست", "ستة")
        add(7, NumberOrder.Ones, "سبع", "سبعة")
        add(8, NumberOrder.Ones, "ثمان", "ثماني", "ثمانية", "ثمنية", "تمنية", "تمانية")
        add(9, NumberOrder.Ones, "تسع", "تسعة")
        add(10, NumberOrder.Teens, "عشر", "عشرة")
        add(11, NumberOrder.Teens, "حداش", "احداش", "حداشر", "احداشر", "احدعش", "حدعش", "حداعش")
        add(12, NumberOrder.Teens, "طناش", "اطناش", "اثناش", "اتناش", "اتناشر", "اثنعش", "اتنعش", "اطنعش", "اتناعش")
        add(13, NumberOrder.Teens, "تلطاش", "ثلطاش", "تلتاش", "تلتاشر", "ثلاثطاش", "تلتعش", "ثلثعش")
        add(14, NumberOrder.Teens, "أربعطاش", "ربعطاش", "أربعتاش", "أربعتاشر")
        add(15, NumberOrder.Teens, "خمسطاش", "خمستاش", "خمستاشر")
        add(16, NumberOrder.Teens, "سطاش", "ستاش", "ستاشر")
        add(17, NumberOrder.Teens, "سبعطاش", "سبعتاش", "سبعتاشر")
        add(18, NumberOrder.Teens, "ثمنطاش", "تمنطاش", "تمنتاش", "تمنتاشر")
        add(19, NumberOrder.Teens, "تسعطاش", "تسعتاش", "تسعتاشر")
        add(20, NumberOrder.Tens, "عشرين", "عشرون")
        add(30, NumberOrder.Tens, "ثلاثين", "ثلاثون", "تلاثين", "تلاتين")
        add(40, NumberOrder.Tens, "أربعين", "أربعون")
        add(50, NumberOrder.Tens, "خمسين", "خمسون")
        add(60, NumberOrder.Tens, "ستين", "ستون")
        add(70, NumberOrder.Tens, "سبعين", "سبعون")
        add(80, NumberOrder.Tens, "ثمانين", "ثمانون", "تمانين")
        add(90, NumberOrder.Tens, "تسعين", "تسعون")
        add(100, NumberOrder.Hundreds, "مئة", "مائة", "مية", "ماية")
        add(200, NumberOrder.Hundreds, "مئتين", "مئتان", "مائتين", "مائتان", "ميتين")
    }

    /** «الآية العاشرة», «الحادية عشرة», «الخامسة والعشرين»: ordinals, by the words they are said with. */
    private val OrdinalWords: Map<String, NumberWord> = buildMap {
        fun add(value: Int, order: NumberOrder, vararg forms: String) = forms.forEach { put(normalize(it), NumberWord(value, order)) }
        add(1, NumberOrder.Ones, "الأول", "الأولى", "الحادي", "الحادية")
        add(2, NumberOrder.Ones, "الثاني", "الثانية")
        add(3, NumberOrder.Ones, "الثالث", "الثالثة")
        add(4, NumberOrder.Ones, "الرابع", "الرابعة")
        add(5, NumberOrder.Ones, "الخامس", "الخامسة")
        add(6, NumberOrder.Ones, "السادس", "السادسة")
        add(7, NumberOrder.Ones, "السابع", "السابعة")
        add(8, NumberOrder.Ones, "الثامن", "الثامنة")
        add(9, NumberOrder.Ones, "التاسع", "التاسعة")
        add(10, NumberOrder.Teens, "العاشر", "العاشرة")
        CardinalWords.forEach { (word, number) -> if (number.order == NumberOrder.Tens) put("ال$word", number) }
    }

    /** As the app's mushaf numbers them (later Madani), not Hafs's: Ayat al-Kursi is 2:253 there. */
    private val NamedVerses: List<Pair<List<String>, Pair<Int, Int>>> = buildList {
        fun name(surah: Int, ayah: Int, vararg names: String) = names.forEach { add(words(it) to (surah to ayah)) }
        name(2, 253, "آية الكرسي", "الآية الكرسي", "آيت الكرسي", "سورة الكرسي")
        name(2, 281, "آية الدين", "آية المداينة")
        name(2, 284, "آمن الرسول")
        name(24, 35, "آية النور")
    }

    /**
     * «خواتيم البقرة», «آخر الكهف», «أواخر سورة آل عمران»: where the closing verses known by those words start, as the app
     * numbers them: Al-Baqara's last two, Al Imran's from «إن في خلق السماوات», Al-Kahf's last ten, Al-Hashr's last three.
     */
    private val KnownEndings = mapOf(2 to 284, 3 to 190, 18 to 96, 59 to 22)
    /** «آخر», «أواخر», «خواتيم», «خاتمة»: the last verses of a surah, its name after them. */
    private val EndWords = phrases("آخر", "أواخر", "خواتيم", "خواتم", "خاتمة", "last", "final")
    /** A word for a verse, and how many it says with no number: «آيتين», two; «آيات», as many as said. */
    private val VerseCounts: Map<String, Int?> = listOf(
        "آية" to 1, "الآية" to 1, "آيتين" to 2, "آيتان" to 2, "الآيتين" to 2, "الآيتان" to 2, "آيات" to null, "الآيات" to null,
        "verse" to 1, "ayah" to 1, "verses" to null, "ayat" to null,
    ).associate { (word, count) -> normalize(word) to count }
    /** «الآية الأخيرة», «الآيتان الأخيرتان». */
    private val LastWords = phrases("الأخيرة", "الأخير", "الأخيرتين", "الأخيرتان", "الأخيرات", "last")
    /** «من سورة», «م البقرة», «في سورة», «متاع سورة»: the surah the verses are of. */
    private val OfWords = phrases("من", "م", "في", "متاع", "تاع", "نتاع", "of", "from", "in")

    /** The surah heard, named as such: no surah named. */
    private val ThisSurah = wordLists("السورة نفسها", "نفس السورة", "السورة ذاتها", "ذات السورة", "السورة الحالية",
        "هذه السورة", "السورة هذه", "هذي السورة", "السورة هذي", "هاذي السورة", "السورة هاذي", "هالسورة", "this surah",
        "the same surah", "same surah", "the current surah", "current surah")

    /** A part known by the surah it starts with: «حزب سبّح», «جزء عمّ». */
    private val PartWords = phrases("حزب", "الحزب", "جزء", "الجزء")

    /** Names a surah is also called by, as spoken, and its opening words, said anywhere in a request. */
    private val OtherSurahNames = listOf(
        "براءة" to 9, "بني إسرائيل" to 17, "طاها" to 20, "الملائكة" to 35, "ياسين" to 36, "صاد" to 38, "المؤمن" to 40,
        "القتال" to 47, "قاف" to 50, "الرحمان" to 55, "تبارك" to 67, "نون" to 68, "الدهر" to 76, "التطفيف" to 83,
        "الانشراح" to 94, "الزلزال" to 99, "تبت" to 111, "اللهب" to 111, "المعوذات" to 112, "المعوذتين" to 113,
        "المعوذتان" to 113,
        "عم يتساءلون" to 78, "إذا الشمس كورت" to 81, "إذا السماء انفطرت" to 82, "إذا السماء انشقت" to 84,
        "سبح اسم ربك" to 87, "هل أتاك حديث الغاشية" to 88, "لا أقسم بهذا البلد" to 90, "ألم نشرح" to 94,
        "اقرأ باسم ربك" to 96, "إنا أنزلناه" to 97, "لم يكن الذين كفروا" to 98, "إذا زلزلت" to 99, "ألهاكم التكاثر" to 102,
        "ويل لكل همزة" to 104, "ألم تر كيف" to 105, "لإيلاف قريش" to 106, "إنا أعطيناك" to 108, "قل يا أيها الكافرون" to 109,
        "إذا جاء نصر الله" to 110, "قل هو الله أحد" to 112, "قل هو الله" to 112, "قل أعوذ برب الفلق" to 113,
        "قل أعوذ برب الناس" to 114,
    )

    /**
     * Opening words or names too short or too common to be a surah's name but right after «سورة»: «سورة عمّ», «سورة سبّح»,
     * «سورة سبحان».
     */
    private val AfterSurahWord = listOf(
        "عم" to 78, "سبح" to 87, "هل أتاك" to 88, "اقرأ" to 96, "لم يكن" to 98, "ألم تر" to 105, "أرأيت" to 107, "إذا جاء" to 110,
        "سبحان" to 17,
    )

    /** Before a surah's number or name. */
    private val SurahWords = phrases("سورة", "سورت", "surah", "sura", "surat", "sourate", "sourat", "chapter")
    private val NumberWords = phrases("رقم", "عدد", "نمرو", "نومرو", "نمرة", "number", "no")

    /** English words said in a request, none of them a surah's Latin name. */
    private val LatinWords = phrases("play", "the", "surah", "sura", "surat", "sourate", "sourat", "chapter", "verse", "verses",
        "verset", "versets", "ayah", "aya", "ayat", "by", "from", "to", "of", "in", "on", "with", "voice", "reciter", "sheikh",
        "shaykh", "qari", "imam", "next", "previous", "please", "quran", "holy", "recitation", "reading", "start", "starting",
        "at", "number", "no", "and", "again", "times", "once", "twice", "go", "back", "skip", "jump", "listen", "hear", "me",
        "i", "want", "would", "like", "put", "use", "switch", "change", "it", "this", "same", "now", "resume", "continue",
        "pause", "stop", "rewind", "last", "first", "end")

    /** A verse, a part, a page, the surah next or before: none of them is a surah named. */
    private val PassageWords = phrases(
        "آية", "الآية", "آيات", "الآيات", "جزء", "الجزء", "أجزاء", "حزب", "الحزب", "أحزاب", "ربع", "الربع", "صفحة", "الصفحة",
        "صفحات", "التالية", "السابقة", "الجاية", "الموالية", "بعدها", "قبلها",
        "verse", "verses", "verset", "versets", "ayah", "aya", "ayat", "juz", "hizb", "page", "pages", "next", "previous",
    )
    /** A verse, or verses: a number after one is the verse's. */
    private val VerseWords = phrases("آية", "الآية", "آيات", "الآيات", "verse", "verses", "verset", "versets", "ayah", "aya", "ayat")
    /** Verses: «الآيات العشر» counts them, it names none. */
    private val VersesWords = phrases("آيات", "الآيات", "verses", "versets", "ayat")
    /** «سورة البقرة من 20», «الآيات من 5»: «من» before a verse's number. */
    private val FromWords = phrases("من", "م", "from")
    /** «الآيات من 5 إلى 10», «من 5 حتى 10», "verses 5 to 10": before the last verse of a range. */
    private val RangeWords = phrases("إلى", "حتى", "لين", "ل", "to", "through", "till", "until")
    /** «روح ل 15»: to a number, with no «سورة» or «الآية» said. */
    private val ToWords = phrases("ل", "لل", "إلى", "to")

    /** «ارجع», «رجّعني», "go back": a number said with them is how far, never a surah. */
    private val StepBackWords: Set<String> = RewindVerbs.mapTo(HashSet()) { it.last() }

    /** Right before a surah's name, a person's name or a day's: «عبد الرحمن», «يوم الجمعة», «صلاة الفجر». */
    private val NamePrefixes = phrases("عبد", "يوم", "ليلة", "صلاة", "خطبة", "أذان", "دعاء", "قيام", "abd", "abdul")

    /** Right before a reciter's name, another person's first name: «محمد أيوب». */
    private val FirstNames = phrases("محمد", "أحمد", "محمود", "عبد", "أبو", "muhammad", "mohammed", "mohamed", "mohammad",
        "ahmed", "ahmad", "mahmoud", "mahmud", "abd", "abdul", "abu")

    /** First names that are also surahs' names: before a family name, a person's. */
    private val GivenNames = FirstNames + phrases("يونس", "هود", "يوسف", "إبراهيم", "مريم", "طه", "طاها", "لقمان", "ياسين", "نوح")

    /** «عبد الله»: the name «الله» ends. */
    private val Servant = phrases("عبد", "abd", "abdul")

    /** Words for a reciter's voice: a name after them is a reciter's. */
    private val VoiceWords = phrases("صوت", "الصوت", "الشيخ", "شيخ", "القارئ", "قارئ", "by", "voice", "reciter", "sheikh", "shaykh")
    /** A recitation: a reciter's, or a surah's. */
    private val ReadingWords = phrases("قراءة", "القراءة", "تلاوة", "التلاوة", "recitation", "reading")

    /** Titles and small words said around a reciter's name, not a name. */
    private val TitleWords = phrases(
        "المقرئ", "مقرئ", "الإمام", "إمام", "الحافظ", "فضيلة", "القرآن", "قرآن", "الكريم", "متاع", "نتاع", "ديال", "تاع", "قالون",
        "نافع", "of", "the", "al", "el", "a", "an", "to", "for", "qari", "imam", "quran", "please", "qalun", "qaloun",
    )

    /** How a voice is: «بصوت جميل» names no one. */
    private val VoiceAdjectives = phrases(
        "جميل", "جميلة", "هادئ", "هادئة", "حزين", "حزينة", "خاشع", "عذب", "رائع", "مريح", "واضح", "مؤثر", "ندي", "شجي", "رخيم",
        "قوي", "حلو", "باهي", "مزيان", "عالي", "مرتفع", "منخفض", "خافت", "واطي", "جدا", "شوية", "كاملة", "كامل",
        "beautiful", "calm", "soft", "slow", "clear", "nice", "relaxing", "sad", "emotional", "loud", "low", "quiet", "good",
        "best", "very",
    )

    /** The words a request for a reciter's voice is said with, besides his name: any other makes it not understood. */
    private val ReciterRequestWords: Set<String> = phrases(
        "اسمعني", "استمع", "سمّعني", "اقرأ", "اقرألي", "رتّل", "كمّل", "كمّلها", "واصل", "تابع", "ابدأ", "خلّي", "خلّيها", "بدّل",
        "بدّلها", "غيّر", "غيّرها", "حوّل", "حوّلها", "رجّع", "رجّعها", "شغّلها", "أبغى", "عايز", "بدّي", "حابب", "ب", "ل", "مع",
        "من", "إلى", "على", "نفس", "السورة", "هذه", "هذي", "هاذي", "الآن", "الحين", "توّا", "دابا", "دلوقتي", "هلّق", "هلأ", "هسّه",
        "لا", "اختر", "اختار", "الاستماع", "استماع", "السماع", "يقرأ", "يقرالي", "يقرأ لي", "يرتّل", "بس", "فقط", "برك",
        "نفسها", "ذاتها", "play", "continue", "listen", "start", "begin", "with", "in", "on", "now", "switch", "change", "use",
        "put", "same", "this", "it", "me", "let", "hear", "i", "want", "would", "like", "holy", "go", "back", "only", "just",
    ) + LeadingVerbs.flatten() + Please.flatten() + Openers.flatten() + GeneralRequests.flatMap { it.split(' ') }.filter { it.isNotEmpty() } +
        ResumeVerbs.flatten() + ChangeVerbs.flatten() + StepBackWords + TitleWords + VoiceWords + ReadingWords + VoiceAdjectives

    /** The words a request for a verse of the surah heard is said with, besides the verse's: «روح للآية 15». */
    private val VerseRequestWords: Set<String> = ReciterRequestWords + phrases(
        "روح", "امشي", "اذهب", "انتقل", "ارجع", "رجّعني", "ارجعني", "عاود", "أعد", "ابدا", "نبدا", "ابتداء", "بداية", "بدءا", "م",
        "هزّني", "خوذني", "ودّيني", "خذني", "قدّم", "قدّملي", "حتى", "في", "الحالية", "اللي", "إلي", "التي", "jump", "skip",
        "to", "from", "at", "of", "surah", "number",
    ) + NumberWords

    /** Reciters and recitations well known that the app does not have: asked for, nothing else is played instead. */
    private val OtherReciters = wordLists(
        "العفاسي", "مشاري", "السديس", "الشريم", "الباسط", "عبدالباسط", "المنشاوي", "الطبلاوي", "البنا", "المعيقلي", "ماهر",
        "الغامدي", "الدوسري", "القطامي", "العجمي", "الحذيفي", "الشاطري", "جبريل", "اللحيدان", "رفعت", "البراق", "القزابري",
        "الأخضر", "الجهني", "الرفاعي", "أبكر", "الكلباني", "الشحات", "مصطفى إسماعيل", "فارس عباد", "خالد الجليل", "محمد صديق",
        "ورش", "حفص",
        "alafasy", "afasy", "mishary", "mishari", "sudais", "shuraim", "minshawi", "minshawy", "menshawi", "basit",
        "abdulbasit", "tablawi", "banna", "muaiqly", "maher", "ghamdi", "dosari", "dossary", "qatami", "ajmi", "ajamy",
        "hudhaify", "shatri", "jibreel", "jibril", "luhaidan", "rifaat", "barraq", "qazabri", "akhdar", "juhany", "rifai",
        "abkar", "kalbani", "basfar", "warsh", "hafs",
    )
}
