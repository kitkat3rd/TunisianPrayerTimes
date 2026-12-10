package com.tunisianprayertimes.remembrance

import android.content.Context
import com.tunisianprayertimes.adhkar.DeathRemembranceTexts
import com.tunisianprayertimes.adhkar.MushafPassages
import com.tunisianprayertimes.quran.QuranRepository

internal data class AdviceEvidence(val text: String, val citation: String, val quran: Boolean)

internal data class AdviceNotificationHadith(val report: String, val excerpt: String)

internal data class AdviceNotificationQuran(val verses: String, val excerpt: String)

/** The offline sources shown with editorial cards. */
internal object AdviceEvidenceIndex {
    private data class Link(
        val kind: String,
        val value: String,
        val citation: String?,
        val notificationExcerpt: String?,
    ) {
        val quran: Boolean get() = kind == "passage" || kind == "verses"
    }
    private val verseMedallion = Regex("\u00A0۝[0-9]+")
    private var links: Map<String, List<Link>>? = null

    @Synchronized
    private fun links(context: Context): Map<String, List<Link>> {
        links?.let { return it }
        return context.assets.open("advice_evidence.tsv").bufferedReader(Charsets.UTF_8).useLines { rows ->
            rows.filterNot { it.isBlank() || it.startsWith('#') }.map { row -> row.split('\t') }
                .groupBy({ it[0] }, {
                    Link(it[1], it[2], it.getOrNull(3)?.takeIf(String::isNotBlank), it.getOrNull(4))
                })
        }.also { links = it }
    }

    fun notificationHadith(context: Context, card: AdviceCard): AdviceNotificationHadith? {
        val link = links(context)[card.id]?.firstOrNull { it.kind == "hadith" } ?: return null
        val excerpt = link.notificationExcerpt ?: link.value.substringAfter('«').substringBefore('»')
        return AdviceNotificationHadith(link.value, excerpt)
    }

    fun notificationSaying(context: Context, card: AdviceCard): String? =
        links(context)[card.id]?.firstOrNull { it.kind == "shared" }?.notificationExcerpt

    fun notificationQuran(context: Context, card: AdviceCard): AdviceNotificationQuran? {
        val link = links(context)[card.id]?.firstOrNull { it.quran } ?: return null
        val passage = quranEvidenceText(context, link)
            ?.replace(verseMedallion, "")?.replace('\n', ' ') ?: return null
        // The advice card may cite only part of a verse. Recover the complete cited verses from the reader.
        val verses = if (link.kind == "passage") completePassage(context, link.value) ?: passage else passage
        return AdviceNotificationQuran(verses, link.notificationExcerpt ?: passage)
    }

    fun forCard(context: Context, card: AdviceCard): List<AdviceEvidence> =
        links(context)[card.id].orEmpty().mapNotNull { link ->
            val text = when (link.kind) {
                "passage", "verses" -> quranEvidenceText(context, link)
                "shared" -> DeathRemembranceTexts.forId(link.value)?.takeUnless { it.quran }?.text
                    ?.takeIf(String::isNotBlank)?.let { "«${it.trimEnd('.').removeSurrounding("«", "»")}»" }
                "hadith" -> link.value
                else -> error("Unknown advice evidence kind: ${link.kind}")
            }
            text?.takeIf(String::isNotBlank)?.let {
                AdviceEvidence(it, link.citation ?: card.source, link.quran)
            }
        }

    private fun quranEvidenceText(context: Context, link: Link): String? =
        if (link.kind == "passage") MushafPassages.verses(link.value) else verseRange(context, link.value)

    private fun completePassage(context: Context, id: String): String? {
        val spans = MushafPassages.SOURCES[id]?.split(' ') ?: return null
        return spans.map { it.substringBeforeLast(':') }.distinct()
            .map { verseRange(context, it) ?: return null }.joinToString(" ")
    }

    private fun verseRange(context: Context, reference: String): String? {
        val surah = reference.substringBefore(':').toInt()
        val range = reference.substringAfter(':')
        val start = range.substringBefore('-').toInt()
        val end = range.substringAfter('-', range).toInt()
        val quran = QuranRepository.load(context)
        val verses = (start..end).map { number -> quran.verse(surah, number) ?: return null }
        return verses.joinToString(" ") { it.mushafText }
    }
}
