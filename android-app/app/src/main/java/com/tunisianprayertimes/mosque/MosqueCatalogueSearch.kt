package com.tunisianprayertimes.mosque

import com.tunisianprayertimes.CitySearch
import com.tunisianprayertimes.mosque.presence.GeoPoint
import kotlin.math.cos

internal fun Mosque.displayName() = names.firstOrNull().orEmpty()

/**
 * Fold the large list once, away from composition. Never rank by the catalogue's file order.
 * A typed name finds a mosque by any of its spellings, and also by its sound: a name typed in Latin letters
 * finds a mosque that the catalogue names only in Arabic, and the reverse.
 */
internal class MosqueCatalogueSearch(sites: List<Mosque>, near: GeoPoint?) {
    private class Entry(val mosque: Mosque, val distance: Double) {
        val text = CitySearch.normalize((mosque.names + listOfNotNull(mosque.locality)).joinToString(" "))
        val name = CitySearch.normalize(mosque.displayName())
        /** Every name by its sound, for a text typed in Latin letters. */
        val sounds = mosque.names.map { NameSound(CitySearch.normalize(it)) }.filter { it.text.isNotEmpty() }
        /** The Arabic names by their own letters, for a text typed in Arabic. */
        val letters = mosque.names.filter { name -> name.any { it in 'ء'..'ۿ' } }
            .map { NameSound(CitySearch.normalize(it), exact = true) }.filter { it.text.isNotEmpty() }
    }

    private val entries: List<Entry>

    init {
        val longitudeScale = near?.let { cos(Math.toRadians(it.latitude)) } ?: 1.0
        entries = sites.asSequence().filter { it.displayName().isNotBlank() }.map { mosque ->
            val distance = if (near != null) {
                val dy = mosque.point.latitude - near.latitude
                val dx = (mosque.point.longitude - near.longitude) * longitudeScale
                dx * dx + dy * dy
            } else Double.POSITIVE_INFINITY
            Entry(mosque, distance)
        }.sortedWith(compareBy<Entry> { it.distance }.thenBy { it.name }.thenBy { it.mosque.id }).toList()
    }

    /**
     * The same name first, then the names with every typed word, then the names that are like the typed text.
     * A text typed in Arabic is compared with the Arabic names by their letters: by sound alone, «العدل» would also
     * list «دالي». A text typed in Latin letters is compared by sound.
     */
    fun search(query: String): List<Mosque> {
        val normalized = CitySearch.normalize(query)
        if (normalized.isEmpty()) return entries.map { it.mosque }
        val words = normalized.split(' ')
        val latin = normalized.any { it in 'a'..'z' }
        val sound = NameSound(normalized).text
        val letters = NameSound(normalized, exact = true).text
        val exact = mutableListOf<Mosque>()
        val matches = mutableListOf<Mosque>()
        val alike = mutableListOf<Mosque>()
        val begins = mutableListOf<Mosque>()
        for (entry in entries) {
            if (entry.name == normalized) exact.add(entry.mosque)
            else if (words.all { it in entry.text }) matches.add(entry.mosque)
            else {
                // By sound too for a mosque that has no Arabic name.
                val fit = if (latin || entry.letters.isEmpty()) entry.sounds.maxOfOrNull { it.match(sound) }
                else entry.letters.maxOfOrNull { it.match(letters) }
                when (fit) {
                    NameSound.WHOLE_WORDS -> alike.add(entry.mosque)
                    NameSound.INSIDE_A_WORD -> begins.add(entry.mosque)
                }
            }
        }
        return exact + matches + alike + begins
    }
}

/**
 * A name as the consonants that Arabic letters and their usual Latin spellings in Tunisia share. Vowels, «ع»,
 * the h sounds and the article are left out, and so are the words for "mosque" and "son of". A typed text is
 * matched as one run of sounds through the words: «عبد القادر», "Abdelkader" and "Abd el Kader" all give
 * "bdkdr". The match is by sound, so it can also give a name that only sounds like the typed one.
 * With [exact], an Arabic word keeps its own consonants: the form to compare two Arabic spellings.
 */
internal class NameSound(normalized: String, exact: Boolean = false) {
    /** The sound of each word, in order. */
    private val words: List<String>
    /** A word that a match may pass over: the «بـ» ("in") that Arabic writes on the front of a place name. */
    private val passable: BooleanArray
    /** The sounds joined: the form of a typed text. */
    val text: String

    init {
        val sounds = ArrayList<String>()
        val skips = ArrayList<Boolean>()
        for (word in normalized.split(' ')) {
            if (word in GENERIC) continue
            val sound = if (word.any { it in 'ء'..'ۿ' }) {
                // «والمروة»: "and" on the front of the article.
                var letters = if (word.length > 5 && word.startsWith("وال")) word.substring(1) else word
                // «بالقيروان», «بنابل». The first word of a name is never a place with "in" on it.
                if (sounds.isNotEmpty() && letters.length > 4 && letters[0] == 'ب') {
                    sounds.add(if (exact) "ب" else "b")
                    skips.add(true)
                    letters = letters.substring(1)
                }
                arabic(letters, exact)
            } else MEANING[word] ?: latin(word)
            if (sound.isEmpty()) continue
            sounds.add(sound)
            skips.add(false)
        }
        words = sounds
        passable = skips.toBooleanArray()
        text = sounds.joinToString("")
    }

    /** How the typed sound fits this name, from the start of one of its words. */
    fun match(typed: String): Int {
        if (typed.isEmpty()) return NO_MATCH
        var best = NO_MATCH
        for (first in words.indices) {
            best = maxOf(best, run(typed, 0, first))
            if (best == WHOLE_WORDS) break
        }
        return best
    }

    private fun run(typed: String, at: Int, word: Int): Int {
        if (at == typed.length) return WHOLE_WORDS
        if (word == words.size) return NO_MATCH
        val sound = words[word]
        val left = typed.length - at
        var best = when {
            typed.startsWith(sound, at) -> run(typed, at + sound.length, word + 1)
            // One consonant alone is the start of too many words.
            typed.length > 1 && left < sound.length && sound.regionMatches(0, typed, at, left) -> INSIDE_A_WORD
            else -> NO_MATCH
        }
        if (best != WHOLE_WORDS && passable[word]) best = maxOf(best, run(typed, at, word + 1))
        return best
    }

    companion object {
        const val NO_MATCH = 0
        const val INSIDE_A_WORD = 1
        const val WHOLE_WORDS = 2

        private val GENERIC = setOf(
            "جامع", "مسجد", "الجامع", "المسجد", "بن", "ابن", "بنت",
            "mosque", "mosquee", "mosqee", "mosqe", "moske", "moquee", "mousque", "mousquee", "masjid", "masjed", "masjd",
            "jamaa", "jemaa", "jami", "jamia", "djemaa", "cite", "citee", "quartier",
            "of", "the", "and", "de", "du", "des", "d", "la", "le", "les", "et", "ibn", "ibnou", "ben", "bin", "bent", "bint",
            // The article, alone and as it is said before the letter that follows it: "Ar-Rahma", "En Nour".
            "el", "al", "il", "l", "ar", "as", "an", "ad", "at", "az", "ach", "ash", "adh", "ath",
            "er", "es", "en", "ed", "ez", "ech", "esh", "edh", "eth",
        )
        /** French and English words of mosque names, as the sound of «كبير», «قديم», «جديد» and «صغير». */
        private val MEANING = mapOf(
            "grand" to "kbr", "grande" to "kbr", "great" to "kbr", "big" to "kbr",
            "ancien" to "kdm", "ancienne" to "kdm", "vieux" to "kdm", "vieille" to "kdm", "old" to "kdm", "ancient" to "kdm",
            "nouveau" to "jdd", "nouvelle" to "jdd", "new" to "jdd",
            "petit" to "skr", "petite" to "skr", "small" to "skr",
        )
        private val ARABIC = mapOf(
            'ب' to 'b', 'پ' to 'b', 'ت' to 't', 'ث' to 't', 'ط' to 't', 'ج' to 'j', 'خ' to 'k', 'غ' to 'k', 'ق' to 'k',
            'ك' to 'k', 'ڨ' to 'k', 'گ' to 'k', 'د' to 'd', 'ذ' to 'd', 'ض' to 'd', 'ظ' to 'd', 'ر' to 'r', 'ز' to 'z',
            'س' to 's', 'ش' to 's', 'ص' to 's', 'ف' to 'f', 'ڤ' to 'f', 'ل' to 'l', 'م' to 'm', 'ن' to 'n',
        )
        private val LATIN = mapOf(
            'b' to "b", 'p' to "b", 't' to "t", 'd' to "d", 'j' to "j", 'k' to "k", 'q' to "k", 'r' to "r",
            'z' to "z", 's' to "s", 'f' to "f", 'v' to "f", 'l' to "l", 'm' to "m", 'n' to "n", 'x' to "ks",
            // Digits that stand for Arabic letters in chat spelling: 9 is «ق», 5 is «خ».
            '9' to "k", '5' to "k",
        )
        /** Two Latin letters for one Arabic consonant. */
        private val PAIRS = mapOf(
            "kh" to "k", "gh" to "k", "ch" to "s", "sh" to "s", "dh" to "d", "th" to "t", "ph" to "f", "dj" to "j",
        )
        /** "Abdel", "Abdal", "Abdul", "Abdoul": the servant-of names carry the article inside the word. */
        private val ABD = Regex("^abd(?:ou|[aeiu])l")
        private val WEAK = setOf('ا', 'و', 'ي', 'ء')
        private val VOWELS = setOf('a', 'e', 'i', 'o', 'u', 'y')
        /** A "c" before one of these is an s sound, and a "g" is a j sound: "Cité", "Regim". */
        private val SOFT = setOf('e', 'i', 'y')
        private val CHAT_DIGITS = setOf('2', '3', '5', '7', '9')

        private fun arabic(word: String, exact: Boolean): String {
            val letters = if (word.length > 3 && word.startsWith("ال")) word.substring(2) else word
            return buildString {
                var before = '\u0000'
                for ((place, letter) in letters.withIndex()) {
                    // «عبدالله»: the article's lam and the lam after it are one sound. Arabic writes no other consonant twice for one.
                    if (letter != 'ل' || before != 'ل') {
                        if (exact) {
                            // The long vowels and the last «ه» of a word change from one spelling to another.
                            if (letter !in WEAK && (letter != 'ه' || place != letters.lastIndex)) append(letter)
                        } else {
                            val sound = ARABIC[letter]
                            if (sound != null) append(sound) else if (letter.isDigit()) append(letter)
                        }
                    }
                    before = letter
                }
            }
        }

        private fun latin(word: String): String {
            if (word.all(Char::isDigit)) return word
            var letters = ABD.replaceFirst(word, "abd")
            if (letters.length >= 5 && (letters.startsWith("al") || letters.startsWith("el") || letters.startsWith("il"))) {
                letters = letters.substring(2)
            } else if (letters.length >= 4 && letters[0] == 'l' && letters[1] !in VOWELS) {
                // "Lgantra", "Lhanin": the article as it is said, on the front of the word.
                letters = letters.substring(1)
            }
            return buildString {
                var before = ""
                var index = 0
                while (index < letters.length) {
                    val pair = if (index + 1 < letters.length) letters.substring(index, index + 2) else ""
                    val unit = if (pair in PAIRS) pair else letters[index].toString()
                    index += unit.length
                    val letter = unit[0]
                    val next = letters.getOrNull(index)
                    val sound = when {
                        unit.length == 2 -> PAIRS.getValue(unit)
                        letter == 'c' -> if (next in SOFT) "s" else "k"
                        letter == 'g' -> if (next in SOFT) "j" else "k"
                        // 3, 7 and 2 inside a word stand for «ع», «ح» and the hamza, which have no consonant here.
                        letter.isDigit() && (next == null || letter !in CHAT_DIGITS) -> unit
                        else -> LATIN[letter].orEmpty()
                    }
                    // A consonant written twice is one: "Ennour", "Mohammed", "Fatth".
                    if (sound != before) append(sound)
                    before = sound
                }
            }
        }
    }
}
