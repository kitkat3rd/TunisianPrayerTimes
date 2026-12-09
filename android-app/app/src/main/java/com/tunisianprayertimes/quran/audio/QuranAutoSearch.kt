package com.tunisianprayertimes.quran.audio

import com.tunisianprayertimes.quran.QuranSurah
import com.tunisianprayertimes.quran.normalizeQuranSearch

/** Matches spoken chapter/reciter names without changing Quran text or guessing an unknown request. */
internal object QuranAutoSearch {
    sealed interface Command {
        data object Resume : Command
        data object Downloaded : Command
        data object Favorites : Command
        data object Next : Command
        data object Previous : Command
        /** Back by the time said, «ارجع دقيقة»; by the car's own step when none is, «ارجع شوية». */
        data class Rewind(val ms: Long = StepBackMs) : Command
        data object ReviewDaily : Command
        data object ReviewNotebook : Command
        data object ReviewContinue : Command
        data class Play(val selection: QuranAutoBrowse.Selection) : Command
        /** A reciter named without a surah: the listening goes on in that reciter's voice. */
        data class Reciter(val reciterId: String) : Command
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
            for (form in plainForms(spoken)) {
                Fixed[form.joinToString(" ")]?.let { return it }
                rewindMs(form)?.let { return Command.Rewind(it) }
            }
        }
        // Nor in a surah or a reciter asked for: «شغّل مريم الله يخليك».
        return match(withoutPlease(spoken), title, artist, surahs)?.let { (reciter, surah) ->
            if (reciter != null && surah == null) Command.Reciter(reciter.id)
            else Command.Play(QuranAutoBrowse.Selection(reciter?.id ?: preferred.reciterId, surah ?: preferred.surah))
        }
    }

    /** The request as said; then without «من فضلك» or «الله يخليك»; then without the verb before it, «شغّل لي». */
    private fun plainForms(spoken: List<String>): List<List<String>> {
        val plain = withoutPlease(spoken)
        val bare = LeadingVerbs.filter { startsAt(plain, 0, it) }.maxByOrNull { it.size }?.let { plain.drop(it.size) }
        return listOfNotNull(spoken, plain, bare).distinct()
    }

    /** [spoken] without the courtesy said after it and before it, «لو سمحت», «الله يرحم والديك»: each said whole. */
    private fun withoutPlease(spoken: List<String>): List<String> {
        val after = Courtesies.filter { startsAt(spoken, spoken.size - it.size, it) }.maxByOrNull { it.size }
        val request = after?.let { spoken.dropLast(it.size) } ?: spoken
        val before = Courtesies.filter { startsAt(request, 0, it) }.maxByOrNull { it.size }
        return before?.let { request.drop(it.size) } ?: request
    }

    /** «ارجع عشر ثوان», "rewind 30 seconds", «ارجع شوية»: how far back, in milliseconds; null for any other request. */
    private fun rewindMs(request: List<String>): Long? {
        val verb = RewindVerbs.filter { startsAt(request, 0, it) }.maxByOrNull { it.size } ?: return null
        val rest = request.drop(verb.size).filter { it !in RewindFillers }
        // «ارجع» alone may ask for the surah before: only "rewind" is a step back by itself.
        if (rest.isEmpty()) return StepBackMs.takeIf { verb == listOf("rewind") }
        if (rest.all { it in LittleWords }) return StepBackMs
        val (unitMs, alone) = TimeUnits[rest.last()] ?: return null
        val amount = rest.dropLast(1)
        val count = when (amount.size) {
            0 -> alone ?: return null
            1 -> amount[0].toIntOrNull()?.toDouble() ?: AmountWords[amount[0]] ?: return null
            else -> return null
        }
        return (count * unitMs).toLong().takeIf { it > 0 }
    }

    /** A reciter's name said in a request, or, with no [reciter], a recitation the app does not have. */
    private data class Said(val reciter: QuranReciter?, val start: Int, val end: Int, val joined: Boolean)

    /**
     * The reciter and the surah named, either possibly absent. Null for what the car cannot play: a surah or a reciter not
     * known («بصوت عبد الرحمن السديس», «للعفاسي», «ياسين الجزائري»), another reciter's name («محمد أيوب»), only a reciter
     * not wanted («غير الحصري»), two reciters, or a verse, a part, a page or a time with no surah. A reciter named alone
     * takes only the words a request for a voice is said with: any other, «عمّ بصوت الحصري», is not understood.
     */
    private fun match(spoken: List<String>, title: String?, artist: String?, surahs: List<QuranSurah>): Pair<QuranReciter?, Int?>? {
        val requestedTitle = words(title.orEmpty())
        val requestedArtist = words(artist.orEmpty())
        val reciterWords = requestedArtist.ifEmpty { spoken }
        val said = saidIn(reciterWords)
        val wanted = said.filter { !excluded(reciterWords, it, said) }
        if (wanted.any { it.reciter == null }) return null
        val reciters = wanted.mapNotNull { it.reciter }.distinct()
        if (reciters.size > 1) return null
        val reciter = reciters.singleOrNull()
        if (reciter == null && (said.isNotEmpty() || requestedArtist.isNotEmpty())) return null
        val names = surahNames(surahs, OtherSurahNames)
        if (said.isEmpty() && namesSomeone(spoken, names)) return null
        // The names said are no surah's: «بصوت محمد …» does not ask for surah 47.
        val chapter = requestedTitle.ifEmpty {
            spoken.mapIndexed { index, word -> if (requestedArtist.isEmpty() && said.any { index in it.start until it.end }) "" else word }
        }
        if (requestedTitle.isEmpty() && namesAPerson(chapter, names)) return null
        val passage = chapter.any(::isPassage)
        fun known(number: Int) = number.takeIf { n -> surahs.any { it.number == n } }
        val keyword = chapter.indexOfFirst(::isSurahWord)
        val surah = if (keyword >= 0) {
            // The surah named after «سورة», whatever follows: «سورة الكهف يوم الجمعة», «سورة عمّ».
            val at = if (chapter.getOrNull(keyword + 1) in NumberWords) keyword + 2 else keyword + 1
            nameAt(chapter, at, surahNames(surahs, OtherSurahNames + AfterSurahWord))
                ?: chapter.getOrNull(at)?.toIntOrNull()?.let(::known) ?: return null
        } else {
            // The name said first, whole: «الكهف تاع الجمعة». After «عبد» or «يوم», a person's name or a day's.
            chapter.indices.firstNotNullOfOrNull { at -> nameAt(chapter, at, names)?.takeIf { chapter.getOrNull(at - 1) !in NamePrefixes } }
                // «من الآية 5», «الجزء 30», «3 مرات», "go back 30": with a verse, a part, a page, a time or a step back, a
                // number is no surah's.
                ?: chapter.takeUnless { passage || it.any { word -> among(word, StepBackWords) } }
                    ?.firstNotNullOfOrNull { it.toIntOrNull() }?.let { number ->
                        if (number !in 1..114) return null
                        known(number)
                    }
        }
        if (surah == null && passage) return null
        if (requestedTitle.isNotEmpty() && surah == null) return null
        if (surah == null && reciter == null && spoken.isNotEmpty() && spoken.joinToString(" ") !in GeneralRequests) return null
        // A reciter named with a surah: a word not known before his name may refuse him in words not known here, «سورة
        // الملك ماشي بالحصري»; not understood, rather than his voice played.
        if (reciter != null && surah != null && requestedArtist.isEmpty() &&
            wanted.any { !askedFor(spoken, it, said, surahNames(surahs, OtherSurahNames + AfterSurahWord)) }) return null
        // A reciter named alone: every other word is one a request for a voice is said with, its names aside, those of
        // a reciter not wanted too («بدّل الحصري بأيوب»).
        if (reciter != null && surah == null && requestedTitle.isEmpty() && requestedArtist.isEmpty() &&
            spoken.indices.any { at -> said.none { at in it.start until it.end } && !among(spoken[at], ReciterRequestWords) }) return null
        return reciter to surah
    }

    private fun normalize(text: String): String = normalizeQuranSearch(text).map { char ->
        if (char.isDigit()) char.digitToIntOrNull()?.digitToChar() ?: char else char
    }.joinToString("")

    private fun words(text: String): List<String> = normalize(text).split(' ').filter { it.isNotEmpty() }

    private fun startsAt(words: List<String>, at: Int, phrase: List<String>): Boolean =
        at >= 0 && at + phrase.size <= words.size && phrase.indices.all { words[at + it] == phrase[it] }

    /**
     * A word, and the word without a preposition or «و» written joined to it: «للحصري» «الحصري», «بمنير» «منير»,
     * «والعفاسي» «العفاسي». True with «لـ» or «بـ», which say the reciter asked for: «غيّر القارئ للحصري».
     */
    private fun bases(word: String): List<Pair<String, Boolean>> {
        if (word.length < 4) return listOf(word to false)
        return when {
            word.startsWith("لل") -> listOf(word to false, "ال" + word.drop(2) to true)
            word[0] in "لبوف" -> listOf(word to false, word.drop(1) to (word[0] in "لب"))
            word.startsWith("كال") -> listOf(word to false, word.drop(1) to false)
            else -> listOf(word to false)
        }
    }

    private fun among(word: String?, set: Set<String>) = word != null && bases(word).any { it.first in set }

    private fun isSurahWord(word: String) = among(word, SurahWords)

    private fun isVoice(word: String) = among(word, VoiceWords) || among(word, ReadingWords)

    /** Where [phrase] is first said in [request], its first word maybe with a preposition joined; and if «لـ» or «بـ» is. */
    private fun findIn(request: List<String>, phrase: List<String>): Pair<Int, Boolean>? {
        for (at in request.indices) {
            if (!startsAt(request, at + 1, phrase.drop(1))) continue
            bases(request[at]).firstOrNull { it.first == phrase[0] }?.let { return at to it.second }
        }
        return null
    }

    /**
     * Each reciter named, where his name is first said, all of it; and each recitation the app does not have. A first
     * name before a reciter's, not one of his own, is another person's: «محمد أيوب».
     */
    private fun saidIn(request: List<String>): List<Said> {
        val inApp = QuranAudioController.reciters.mapNotNull { reciter ->
            aliases(reciter).mapNotNull { alias ->
                val name = words(alias)
                findIn(request, name)?.let { (at, joined) -> Said(reciter, at, at + name.size, joined) }
            }.minWithOrNull(compareBy<Said> { it.start }.thenByDescending { it.end })?.let { anotherPerson(request, it) ?: it }
        }
        return inApp + OtherReciters.mapNotNull { name ->
            findIn(request, name)?.let { (at, joined) -> Said(null, at, at + name.size, joined) }
        }
    }

    /** «محمد أيوب», «لأحمد الحصري»: before a reciter's name, a first name that is not his own. */
    private fun anotherPerson(request: List<String>, said: Said): Said? {
        val own = said.reciter?.let(::givenNames) ?: return null
        var at = said.start - 1
        while (at >= 0 && (request[at] in TitleWords || request[at] in own)) at--
        val first = request.getOrNull(at)?.let { word -> bases(word).firstOrNull { it.first in FirstNames } } ?: return null
        return Said(null, at, said.end, first.second)
    }

    /**
     * «غير الحصري», «بدلاً من الشيخ الحصري», «ما تشغلش الحصري», «موش بالحصري», "anything but husary": not the reciter
     * [name] said. A «لـ» or «بـ» on his name or on the word for his voice says the reciter asked for after a verb asking
     * for one, «غيّر القارئ للحصري», «لا، بدّلها بالحصري», or after another's name, «موش الحصري، بأيوب».
     */
    private fun excluded(request: List<String>, name: Said, said: List<Said>): Boolean {
        val at = wordBefore(request, name.start)
        val before = request.getOrNull(at) ?: return false
        val changedTo = name.joined || (at + 1 until name.start).any { word ->
            bases(request[word]).any { (base, prefixed) -> prefixed && (base in VoiceWords || base in ReadingWords) }
        }
        if (changedTo && (among(before, RequestVerbs) || said.any { at in it.start until it.end })) return false
        val earlier = request.getOrNull(at - 1)
        return among(before, Exclusions) || among(earlier, ExclusionLeads) && before in ExclusionTails ||
            // A verb said not to be done: «ماتشغلش», «متشغلش», «لا تشغّل», «موش مع الحصري», "don't play".
            before.length > 3 && before.endsWith("ش") && (before.startsWith("ما") || before[0] == 'م' && before[1] in "تين") ||
            among(earlier, Negations) || earlier == "t" && request.getOrNull(at - 2) in setOf("don", "won", "didn")
    }

    /** Where the word before a name said at [start] is, past his titles and the words for a voice; -1 for none. */
    private fun wordBefore(request: List<String>, start: Int): Int {
        var at = start - 1
        while (at >= 0 && (request[at] in TitleWords || isVoice(request[at]))) at--
        return at
    }

    /**
     * Before the reciter's [name], past his titles, the words for a voice and the small words joining them («من», «مع»):
     * nothing, the surah, a number, another reciter's name, or a word a request is said with. Any other word may refuse
     * him in words not known here: «ماشي بالحصري», «بعيد عن الحصري».
     */
    private fun askedFor(request: List<String>, name: Said, said: List<Said>, names: List<Pair<List<String>, Int>>): Boolean {
        var at = wordBefore(request, name.start)
        while (at >= 0 && among(request[at], Joining)) at--
        val word = request.getOrNull(at) ?: return true
        return word.toIntOrNull() != null || said.any { at in it.start until it.end } || names.any { word in it.first } ||
            isSurahWord(word) || among(word, NumberWords) || isPassage(word) || among(word, RequestVerbs) ||
            among(word, SaidAround) || among(word, ReciterRequestWords) && !among(word, Refusals)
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
        !isSurahWord(word) && word !in VoiceAdjectives && !(reading && nameAt(request, next, names) != null)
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
            !isPassage(family) && nameAt(request, at + 1, names) == null
    }

    /** «للآية», «بالجزء», «الدقيقة»: a verse, a part, a page or a time, a preposition or «ال» joined or not. */
    private fun isPassage(word: String): Boolean = bases(word).any { (base, _) ->
        listOf(base, base.removePrefix("ال")).any { it in PassageWords || it in TimeWords }
    }

    /** The surah whose name starts at [at], its longest name there; also with «و» joined, «والعصر». */
    private fun nameAt(request: List<String>, at: Int, names: List<Pair<List<String>, Int>>): Int? {
        val word = request.getOrNull(at)?.takeIf { it.isNotEmpty() } ?: return null
        names.firstOrNull { (name, _) -> startsAt(request, at, name) }?.let { return it.second }
        if (word.length < 5 || !word.startsWith("وال")) return null
        val plain = request.toMutableList().apply { this[at] = word.drop(1) }
        return names.firstOrNull { (name, _) -> startsAt(plain, at, name) }?.second
    }

    private fun aliases(reciter: QuranReciter): List<String> = listOf(reciter.name, reciter.shortName) + when (reciter.id) {
        "hosary-qaloun" -> listOf("حصري", "محمود الحصري", "husary", "hosary", "hussary")
        "ayoub-qaloun" -> listOf("أيوب", "ayoub", "rekbaoui")
        "trabelsi-qaloun" -> listOf("أحمد الطرابلسي", "trabelsi")
        "moudhafer-qaloun" -> listOf("منير", "مظفر", "moudhafer", "mudhaffar", "muzaffar")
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

    private val GeneralRequests = phrases("", "قرآن", "القرآن", "القرآن الكريم", "quran", "the quran", "holy quran", "play quran")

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
        say(Command.Next, "السورة التالية", "التالية", "السورة الجاية", "السورة الموالية", "الموالية", "السورة اللي بعدها",
            "اللي بعدها", "السورة اللي بعد", "السورة إلي بعدها", "إلي بعدها", "next surah", "the next surah", "next chapter")
        say(Command.Previous, "السورة السابقة", "السابقة", "السورة إلي قبل", "السورة اللي قبل", "السورة اللي قبلها",
            "اللي قبلها", "السورة إلي قبلها", "إلي قبلها", "previous surah", "the previous surah", "previous chapter")
        say(Command.NextReciter, "غيّر القارئ", "بدّل القارئ", "القارئ التالي", "قارئ آخر", "قارئ ثاني", "غيّر الصوت",
            "صوت آخر", "next reciter", "change reciter", "change the reciter", "another reciter", "other reciter",
            "different reciter", "switch reciter")
    }

    /** Said before a request, «شغّل لي», "play": the request is what follows. */
    private val LeadingVerbs = wordLists("شغّل", "شغّلي", "شغّللي", "شغّل لي", "شغّلنا", "شغّل لنا", "حط", "حطلي", "حط لي",
        "اسمع", "نسمع", "نحب نسمع", "أريد", "نريد", "بغيت", "play", "play the", "go to", "go to the", "skip to", "skip to the")
    private val Please = wordLists("من فضلك", "لو سمحت", "يعيشك", "عافاك", "please")
    /** Said for «من فضلك», before or after a request only: said elsewhere, «الله» may be a name's, «عبد الله». */
    private val Blessings = wordLists("الله يخليك", "الله يرحم والديك", "يرحم والديك", "الله يعطيك الصحة", "يعطيك الصحة")
    private val Courtesies = Please + Blessings

    private val RewindVerbs = wordLists("ارجع", "رجّع", "رجّعني", "ارجعني", "رجّعها", "rewind", "back", "go back", "skip back",
        "jump back")
    private val RewindFillers = phrases("للوراء", "لوراء", "لورا", "للخلف", "الوراء", "ورا", "إلى", "back", "by", "a", "an", "the", "for")
    private val LittleWords = phrases("شوية", "شوي", "قليلا", "قليل", "bit", "little")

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

    /** A time or a number of times: a number said with one is no surah's. */
    private val TimeWords = TimeUnits.keys + phrases("ساعة", "مرة", "مرات", "مرتين", "hour", "hours", "times", "twice", "once")

    /** Names a surah is also called by, as spoken, and its opening words, said anywhere in a request. */
    private val OtherSurahNames = listOf(
        "براءة" to 9, "بني إسرائيل" to 17, "طاها" to 20, "الملائكة" to 35, "ياسين" to 36, "صاد" to 38, "المؤمن" to 40,
        "القتال" to 47, "قاف" to 50, "تبارك" to 67, "نون" to 68, "الدهر" to 76, "التطفيف" to 83, "الانشراح" to 94,
        "الزلزال" to 99, "تبت" to 111, "اللهب" to 111,
        "عم يتساءلون" to 78, "إذا الشمس كورت" to 81, "إذا السماء انفطرت" to 82, "إذا السماء انشقت" to 84,
        "سبح اسم ربك" to 87, "هل أتاك حديث الغاشية" to 88, "لا أقسم بهذا البلد" to 90, "ألم نشرح" to 94,
        "اقرأ باسم ربك" to 96, "إنا أنزلناه" to 97, "لم يكن الذين كفروا" to 98, "إذا زلزلت" to 99, "ألهاكم التكاثر" to 102,
        "ويل لكل همزة" to 104, "ألم تر كيف" to 105, "لإيلاف قريش" to 106, "إنا أعطيناك" to 108, "قل يا أيها الكافرون" to 109,
        "إذا جاء نصر الله" to 110, "قل هو الله أحد" to 112, "قل هو الله" to 112, "قل أعوذ برب الفلق" to 113,
        "قل أعوذ برب الناس" to 114,
    )

    /** Opening words too short to be a surah's name but right after «سورة»: «سورة عمّ», «سورة سبّح». */
    private val AfterSurahWord = listOf(
        "عم" to 78, "سبح" to 87, "هل أتاك" to 88, "اقرأ" to 96, "لم يكن" to 98, "ألم تر" to 105, "أرأيت" to 107, "إذا جاء" to 110,
    )

    /** Before a surah's number or name. */
    private val SurahWords = phrases("سورة", "surah", "sura", "chapter")
    private val NumberWords = phrases("رقم", "number", "no")

    /** A verse, a part, a page, the surah next or before: none of them is a surah named. */
    private val PassageWords = phrases(
        "آية", "الآية", "آيات", "الآيات", "جزء", "الجزء", "حزب", "الحزب", "ربع", "الربع", "صفحة", "الصفحة",
        "التالية", "السابقة", "الجاية", "الموالية", "بعدها", "قبلها",
        "verse", "verses", "ayah", "aya", "ayat", "juz", "hizb", "page", "next", "previous",
    )

    /** «ارجع», «رجّعني», "go back": a number said with them is how far, never a surah. */
    private val StepBackWords: Set<String> = RewindVerbs.mapTo(HashSet()) { it.last() }

    /** Right before a surah's name, a person's name or a day's: «عبد الرحمن», «يوم الجمعة», «صلاة الفجر». */
    private val NamePrefixes = phrases("عبد", "يوم", "ليلة", "صلاة", "خطبة", "أذان", "دعاء", "قيام", "abd", "abdul")

    /** Right before a reciter's name, another person's first name: «محمد أيوب». */
    private val FirstNames = phrases("محمد", "أحمد", "محمود", "عبد", "أبو", "muhammad", "mohammed", "mohamed", "mohammad",
        "ahmed", "ahmad", "mahmoud", "mahmud", "abd", "abdul", "abu")

    /** First names that are also surahs' names: before a family name, a person's. */
    private val GivenNames = FirstNames + phrases("يونس", "هود", "يوسف", "إبراهيم", "مريم", "طه", "طاها", "لقمان", "ياسين", "نوح")

    /** Right before a reciter's name, past his titles: a reciter not wanted. «غيّر» is said as «غير». */
    private val Exclusions = phrases("غير", "بدل", "بدون", "دون", "بلاش", "سوى", "عدا", "ماعدا", "إلا", "خلاف", "لا", "ليس",
        "مش", "موش", "مو", "مب", "موب", "ماشي", "مهوش", "ماهوش", "مكان", "بلاصة", "عوض", "حوّل", "not", "except", "without",
        "but", "besides", "than", "instead")
    /** Verbs asking for a reciter: with «لـ» or «بـ» on his name, a «لا» before them is a «no» said first. */
    private val RequestVerbs = phrases("غيّر", "غيّرها", "بدّل", "بدّلها", "حوّل", "حوّلها", "رجّع", "رجّعها", "كمّل", "كمّلها",
        "واصل", "تابع", "خلّي", "خلّيها", "شغّل", "شغّلها", "switch", "change", "continue", "play", "put", "go")
    private val ExclusionLeads = phrases("بدلاً", "بدل", "عوضاً", "عوض", "يزّي")
    private val ExclusionTails = phrases("من", "عن")
    /** Before the word before a reciter's name: «لا تشغّل الحصري», «ما تحطش الحصري», «موش مع الحصري». */
    private val Negations = phrases("لا", "ما", "مش", "موش", "مو", "مب", "موب", "ماشي", "ليس", "بلاش", "not", "never", "dont")
    private val Refusals = Exclusions + ExclusionLeads + Negations
    /** Small words between a reciter's name and what is said before it. */
    private val Joining = phrases("من", "عن", "مع", "على", "إلى", "في", "عند", "with", "from", "in", "on", "at")
    /** Said around a request: «بس بصوت الحصري», «لو سمحت». */
    private val SaidAround = phrases("بس", "فقط", "يا", "only", "just") + Courtesies.flatten()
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
        "اسمعني", "استمع", "سمّعني", "اقرأ", "اقرألي", "رتّل", "كمّل", "واصل", "تابع", "ابدأ", "خلّي", "بدّل", "بدّلها", "غيّر",
        "غيّرها", "حوّل", "حوّلها", "أبغى", "عايز", "بدّي", "حابب", "ب", "ل", "مع", "من", "إلى", "على", "نفس", "السورة", "هذه", "هذي",
        "هاذي", "الآن", "الحين", "توّا", "دابا", "دلوقتي", "هلّق", "هلأ", "هسّه",
        "play", "continue", "listen", "start", "begin", "with", "in", "on", "now", "switch", "change", "use", "put", "same",
        "this", "it", "me", "let", "hear", "i", "want", "would", "like", "holy", "go", "back",
    ) + LeadingVerbs.flatten() + Please.flatten() + GeneralRequests.flatMap { it.split(' ') }.filter { it.isNotEmpty() } +
        StepBackWords + TitleWords + VoiceWords + ReadingWords + VoiceAdjectives + RequestVerbs + Exclusions + ExclusionLeads +
        ExclusionTails + Negations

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
