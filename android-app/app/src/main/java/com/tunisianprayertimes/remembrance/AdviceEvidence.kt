package com.tunisianprayertimes.remembrance

import android.content.Context
import com.tunisianprayertimes.adhkar.DeathRemembranceTexts
import com.tunisianprayertimes.adhkar.MushafPassages
import com.tunisianprayertimes.quran.QuranRepository

internal data class AdviceEvidence(val text: String, val citation: String, val quran: Boolean)

internal data class AdviceNotificationHadith(val report: String, val excerpt: String)

/** The offline sources shown with editorial cards. */
internal object AdviceEvidenceIndex {
    private data class Link(
        val kind: String,
        val value: String,
        val citation: String?,
        val notificationExcerpt: String?,
    )
    private var links: Map<String, List<Link>>? = null

    @Synchronized
    private fun links(context: Context): Map<String, List<Link>> {
        links?.let { return it }
        return context.assets.open("advice_evidence.tsv").bufferedReader(Charsets.UTF_8).useLines { rows ->
            rows.filterNot { it.isBlank() || it.startsWith('#') }.map { row -> row.split('\t') }
                .groupBy({ it[0] }, { Link(it[1], it[2], it.getOrNull(3), it.getOrNull(4)) })
        }.also { links = it }
    }

    fun notificationHadith(context: Context, card: AdviceCard): AdviceNotificationHadith? {
        val link = links(context)[card.id]?.firstOrNull { it.kind == "hadith" } ?: return null
        val excerpt = link.notificationExcerpt ?: link.value.substringAfter('«').substringBefore('»')
        return AdviceNotificationHadith(link.value, excerpt)
    }

    fun forCard(context: Context, card: AdviceCard): List<AdviceEvidence> =
        links(context)[card.id].orEmpty().mapNotNull { link ->
            val quran = link.kind == "passage" || link.kind == "verses"
            val text = when (link.kind) {
                "passage" -> MushafPassages.verses(link.value)
                "verses" -> verseRange(context, link.value)
                "shared" -> DeathRemembranceTexts.forId(link.value)?.takeUnless { it.quran }?.text
                    ?.takeIf(String::isNotBlank)?.let { "«${it.trimEnd('.').removeSurrounding("«", "»")}»" }
                "hadith" -> link.value
                else -> error("Unknown advice evidence kind: ${link.kind}")
            }
            text?.takeIf(String::isNotBlank)?.let {
                AdviceEvidence(it, link.citation ?: card.source, quran)
            }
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
