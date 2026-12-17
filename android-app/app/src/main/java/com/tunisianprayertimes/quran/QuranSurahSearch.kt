package com.tunisianprayertimes.quran

import java.lang.Character.UnicodeScript
import java.text.Normalizer

/** Chapter-name search shared by the phone reader and Android Auto. */
internal fun quranSurahsByName(query: String, surahs: List<QuranSurah>): List<QuranSurah> {
    val key = quranNameKey(query)
    val letters = key.filter(Char::isLetter)
    if (letters.isEmpty() || key.any(Char::isDigit)) return emptyList()
    val latin = letters.all { UnicodeScript.of(it.code) == UnicodeScript.LATIN }
    val needle = if (latin) latinSurahKey(key) else key
    if (needle.isEmpty()) return emptyList()

    val candidates = surahs.map { surah ->
        val names = if (latin) latinSurahKeys.getOrNull(surah.number - 1).orEmpty() else {
            val name = quranNameKey(surah.name)
            setOf(name, name.removePrefix("ال").trimStart())
        }
        surah to names
    }
    fun rankedBy(score: (String) -> Int?): List<QuranSurah> = candidates.mapNotNull { (surah, names) ->
        names.mapNotNull(score).minOrNull()?.let { surah to it }
    }.sortedBy { it.second }.map { it.first }

    val direct = rankedBy { name ->
        when {
            name == needle -> 0
            name.startsWith(needle) -> 1
            needle in name -> 2
            else -> null
        }
    }
    // Keep approximate results for queries without a direct match. Short inputs are too ambiguous.
    if (direct.isNotEmpty() || needle.length < 3) return direct
    val limit = maxOf(1, allowedEdits(needle.length))
    return rankedBy { withinEdits(it, needle, limit) }
}

/** The surah whose Latin name, as Tanzil writes it or as commonly spelled, is [name] whole: «Al-Kahf», «kahf», «yaseen». */
internal fun quranSurahByLatinName(name: String): Int? {
    val key = latinSurahKey(name).takeIf { it.length > 2 } ?: return null
    return latinSurahKeys.indexOfFirst { key in it }.takeIf { it >= 0 }?.plus(1)
}

private val latinSurahLabel = Regex("^(?:surah|sura|surat|soura|sourat|sourate)\\b[\\s:.-]*")
private val repeatedLatinLetter = Regex("([a-z])\\1+")
private val latinArticles = setOf("Al", "Ad", "Adh", "An", "Ar", "As", "Ash", "At", "Az")
private val commonLatinNames = mapOf(
    1 to listOf("Al-Fatihah"),
    2 to listOf("Al-Baqarah"),
    3 to listOf("Imran", "Ali Imran"),
    36 to listOf("Yassine"),
    55 to listOf("Ar-Rahmane"),
    74 to listOf("Al-Muddathir"),
    94 to listOf("Al-Inshirah"),
)

private fun latinSurahKey(name: String): String = Normalizer.normalize(name.lowercase(), Normalizer.Form.NFD)
    .replace(latinSurahLabel, "")
    .filter { it in 'a'..'z' }
    .replace("ee", "i").replace("oo", "u").replace("ou", "u")
    .replace(repeatedLatinLetter, "\$1")

private val latinSurahKeys by lazy {
    latinNames.lineSequence().mapIndexed { index, name ->
        val spellings = listOf(name) + commonLatinNames[index + 1].orEmpty()
        spellings.flatMapTo(mutableSetOf()) { spelling ->
            if (spelling.substringBefore('-') !in latinArticles) {
                listOf(latinSurahKey(spelling))
            } else {
                val bareName = spelling.substringAfter('-')
                listOf(spelling, bareName, "Al-$bareName").map(::latinSurahKey)
            }
        }
    }.toList()
}

// Tanzil Quran Metadata v1.0, sura tname fields in chapter order, © 2008–2009 Tanzil.info (CC BY).
// https://tanzil.net/res/text/metadata/quran-data.xml
private val latinNames = """
    Al-Faatiha
    Al-Baqara
    Aal-i-Imraan
    An-Nisaa
    Al-Maaida
    Al-An'aam
    Al-A'raaf
    Al-Anfaal
    At-Tawba
    Yunus
    Hud
    Yusuf
    Ar-Ra'd
    Ibrahim
    Al-Hijr
    An-Nahl
    Al-Israa
    Al-Kahf
    Maryam
    Taa-Haa
    Al-Anbiyaa
    Al-Hajj
    Al-Muminoon
    An-Noor
    Al-Furqaan
    Ash-Shu'araa
    An-Naml
    Al-Qasas
    Al-Ankaboot
    Ar-Room
    Luqman
    As-Sajda
    Al-Ahzaab
    Saba
    Faatir
    Yaseen
    As-Saaffaat
    Saad
    Az-Zumar
    Al-Ghaafir
    Fussilat
    Ash-Shura
    Az-Zukhruf
    Ad-Dukhaan
    Al-Jaathiya
    Al-Ahqaf
    Muhammad
    Al-Fath
    Al-Hujuraat
    Qaaf
    Adh-Dhaariyat
    At-Tur
    An-Najm
    Al-Qamar
    Ar-Rahmaan
    Al-Waaqia
    Al-Hadid
    Al-Mujaadila
    Al-Hashr
    Al-Mumtahana
    As-Saff
    Al-Jumu'a
    Al-Munaafiqoon
    At-Taghaabun
    At-Talaaq
    At-Tahrim
    Al-Mulk
    Al-Qalam
    Al-Haaqqa
    Al-Ma'aarij
    Nooh
    Al-Jinn
    Al-Muzzammil
    Al-Muddaththir
    Al-Qiyaama
    Al-Insaan
    Al-Mursalaat
    An-Naba
    An-Naazi'aat
    Abasa
    At-Takwir
    Al-Infitaar
    Al-Mutaffifin
    Al-Inshiqaaq
    Al-Burooj
    At-Taariq
    Al-A'laa
    Al-Ghaashiya
    Al-Fajr
    Al-Balad
    Ash-Shams
    Al-Lail
    Ad-Dhuhaa
    Ash-Sharh
    At-Tin
    Al-Alaq
    Al-Qadr
    Al-Bayyina
    Az-Zalzala
    Al-Aadiyaat
    Al-Qaari'a
    At-Takaathur
    Al-Asr
    Al-Humaza
    Al-Fil
    Quraish
    Al-Maa'un
    Al-Kawthar
    Al-Kaafiroon
    An-Nasr
    Al-Masad
    Al-Ikhlaas
    Al-Falaq
    An-Naas
""".trimIndent()
