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
        data object Rewind : Command
        data object ReviewDaily : Command
        data object ReviewNotebook : Command
        data object ReviewContinue : Command
        data class Play(val selection: QuranAutoBrowse.Selection) : Command
        /** A reciter named without a surah: the listening goes on in that reciter's voice. */
        data class Reciter(val reciterId: String) : Command
    }

    fun command(query: String, title: String?, artist: String?, surahs: List<QuranSurah>,
        preferred: QuranAutoBrowse.Selection,
    ): Command? {
        if (title.isNullOrBlank() && artist.isNullOrBlank()) {
            val spoken = normalize(query)
            if (spoken in GeneralRequests || spoken in setOf("شغل القران", "شغل القران الكريم", "اسمع القران", "نسمع قران")) return Command.Resume
            when (spoken) {
                "شغل المراجعه", "مراجعه اليوم", "ابدا المراجعه", "ابدا مراجعه اليوم" -> return Command.ReviewDaily
                "مراجعه الدفتر", "شغل مراجعه الدفتر" -> return Command.ReviewNotebook
                "كمل المراجعه", "تابع المراجعه", "واصل المراجعه" -> return Command.ReviewContinue
                "", "كمل", "واصل", "تابع", "كمل القران", "واصل القران", "تابع القران", "كمل من وين وقفت",
                "كمل من وين حبست", "تابع من حيث توقفت", "resume", "resume quran", "continue quran" -> return Command.Resume
                "شغل المحمل", "شغل التنزيلات", "شغل الموجود علي الهاتف", "اسمع المحمل", "play downloads" -> return Command.Downloaded
                "شغل المفضله", "شغل المفضلات", "اسمع المفضله", "play favorites" -> return Command.Favorites
                "السوره التاليه", "التاليه", "السوره الجايه", "next surah" -> return Command.Next
                "السوره السابقه", "السابقه", "السوره الي قبل", "previous surah" -> return Command.Previous
                "ارجع عشر ثوان", "ارجع عشره ثواني", "رجع عشره ثواني", "rewind ten seconds", "rewind 10 seconds" -> return Command.Rewind
            }
        }
        return match(query, title, artist, surahs)?.let { (reciter, surah) ->
            if (reciter != null && surah == null) Command.Reciter(reciter.id)
            else Command.Play(QuranAutoBrowse.Selection(reciter?.id ?: preferred.reciterId, surah ?: preferred.surah))
        }
    }

    /** The reciter and the surah named, either possibly absent; null when the request names something unknown. */
    private fun match(query: String, title: String?, artist: String?, surahs: List<QuranSurah>): Pair<QuranReciter?, Int?>? {
        val spoken = normalize(query)
        val requestedTitle = normalize(title.orEmpty())
        val requestedArtist = normalize(artist.orEmpty())
        val reciterText = requestedArtist.ifEmpty { spoken }
        // The longest of the reciter's names said, so that all of it is set aside below.
        val (reciter, said) = QuranAudioController.reciters.firstNotNullOfOrNull { reciter ->
            aliases(reciter).map(::normalize).filter { contains(reciterText, it) }.maxByOrNull { it.length }?.let { reciter to it }
        } ?: (null to null)
        if (requestedArtist.isNotEmpty() && reciter == null) return null
        val chapterText = requestedTitle.ifEmpty { spoken }
        val named = surahs.sortedByDescending { normalize(it.name).length }
            .firstOrNull { contains(chapterText, normalize(it.name)) }
        // «من الآية 5» names a verse, never surah 5.
        val number = Regex("(?<!الايه|ايه|الايات|ايات|ayah|aya|verse)(?:^| )(?:سوره |surah |sura |chapter )?([0-9]{1,3})(?: |$)")
            .find(chapterText)?.groupValues?.get(1)?.toIntOrNull()
        if (number != null && number !in 1..114) return null
        val surah = named?.number ?: number?.takeIf { n -> surahs.any { it.number == n } }
        if (requestedTitle.isNotEmpty() && surah == null) return null
        if (contains(chapterText, "سوره") && surah == null) return null
        if (surah == null && reciter == null && spoken.isNotEmpty() && spoken !in GeneralRequests) return null
        // A reciter named alone: any other word, such as a surah name not known, makes the request not understood.
        if (reciter != null && surah == null && requestedArtist.isEmpty() && requestedTitle.isEmpty() &&
            " $spoken ".replace(" $said ", " ").split(' ').any { it.isNotEmpty() && it !in ReciterRequestWords }) return null
        return reciter to surah
    }

    private fun normalize(text: String): String = normalizeQuranSearch(text).map { char ->
        if (char.isDigit()) char.digitToIntOrNull()?.digitToChar() ?: char else char
    }.joinToString("")

    private fun contains(text: String, phrase: String): Boolean = phrase.isNotEmpty() && " $phrase " in " $text "

    private fun aliases(reciter: QuranReciter): List<String> {
        val names = listOf(reciter.name, reciter.shortName) + when (reciter.id) {
            "hosary-qaloun" -> listOf("حصري", "محمود الحصري", "husary", "hosary", "hussary")
            "ayoub-qaloun" -> listOf("أيوب", "الركباوي", "ayoub", "rekbaoui")
            "trabelsi-qaloun" -> listOf("الطرابلسي", "أحمد الطرابلسي", "trabelsi")
            "moudhafer-qaloun" -> listOf("منير", "مظفر", "moudhafer", "mudhaffar", "muzaffar")
            else -> emptyList()
        }
        // «للحصري», «بالحصري», «لمنير», «بمنير»: the prepositions written joined to an Arabic name.
        return names + names.filter { it.first() in '؀'..'ۿ' }.flatMap { name ->
            if (name.startsWith("ال")) listOf("ل" + name.removePrefix("ا"), "ب$name") else listOf("ل$name", "ب$name")
        }
    }

    private val GeneralRequests = setOf("", "قران", "القران", "القران الكريم", "quran", "play quran")

    /** Words a request for a reciter's voice may hold besides the name, normalised. */
    private val ReciterRequestWords = setOf(
        "شغل", "شغلي", "شغللي", "اسمع", "اسمعني", "نسمع", "استمع", "سمعني", "اقرا", "اقرالي", "رتل", "كمل", "واصل", "تابع",
        "حط", "خلي", "بدل", "غير", "حول", "القران", "قران", "الكريم", "القاري", "قاري", "للقاري", "الشيخ", "شيخ", "للشيخ",
        "بالشيخ", "تلاوه", "التلاوه", "بتلاوه", "صوت", "بصوت", "الصوت", "ب", "ل", "الي", "مع", "من", "لو", "سمحت", "فضلك",
        "play", "continue", "listen", "to", "the", "quran", "with", "by", "in", "voice", "reciter", "recitation", "sheikh",
        "shaykh", "please",
    )
}
