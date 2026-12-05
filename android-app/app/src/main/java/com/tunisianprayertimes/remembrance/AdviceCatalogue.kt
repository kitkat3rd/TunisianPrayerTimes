package com.tunisianprayertimes.remembrance

import android.content.Context
import com.tunisianprayertimes.adhkar.DeathRemembranceTexts

internal data class AdviceCard(val id: String, val title: String, val source: String)

/** Use the app's 0–9 citation glyphs without changing the wording or verse numbering. */
internal fun String.adviceCitation(): String = map { glyph ->
    when (glyph) {
        in '٠'..'٩' -> '0' + (glyph - '٠')
        in '۰'..'۹' -> '0' + (glyph - '۰')
        else -> glyph
    }
}.joinToString("")

/** The Android editorial catalogue. The shared readings still hold the historical source material. */
internal class AdviceCatalogue private constructor(val entries: Map<String, Entry>) {
    enum class Disposition { Featured, Active, Merged, Legacy, Excluded, Removed }

    data class Entry(val disposition: Disposition, val card: AdviceCard?)

    val featured = entries.values.filter { it.disposition == Disposition.Featured }.map { requireNotNull(it.card) }
    val regular = entries.values.filter { it.disposition == Disposition.Active }.map { requireNotNull(it.card) }
    val rotation = featured + regular

    fun forDelivery(index: Long): AdviceCard = rotation[index.mod(rotation.size)]

    fun forOriginalDay(epochDay: Long): AdviceCard? {
        val id = when (epochDay.mod(28)) {
            7 -> "surah_asr"
            25 -> "az_zumar_29_30"
            else -> DeathRemembranceTexts.forOriginalDay(epochDay).id
        }
        return forNotification(id)
    }

    fun forNotification(id: String): AdviceCard? {
        // These passages predate the CSV and were replaced in the original 28-day rotation.
        when (id) {
            "surah_asr" -> return AdviceCard(id, "استثمر وقتك", "العصر 1–3")
            "az_zumar_29_30" -> return AdviceCard(id, "إصلاح ما بيننا", "الزمر 29–30")
        }
        val entry = entries[id] ?: return null
        if (entry.disposition == Disposition.Merged) {
            return DeathRemembranceTexts.forId(id)?.let { AdviceCard(it.id, it.title, it.reference) }
        }
        return entry.card
    }

    companion object {
        private var instance: AdviceCatalogue? = null

        @Synchronized
        fun get(context: Context): AdviceCatalogue {
            instance?.let { return it }
            val entries = context.assets.open("advice_catalogue.tsv").bufferedReader(Charsets.UTF_8).useLines { lines ->
                buildMap {
                    lines.filterNot { it.isBlank() || it.startsWith('#') }.forEach { line ->
                        val fields = line.split('\t')
                        val id = fields[0]
                        val disposition = Disposition.valueOf(fields[1])
                        val card = when (disposition) {
                            Disposition.Merged, Disposition.Removed -> {
                                check(fields.size == 2) { "Unexpected advice content for $id" }
                                null
                            }
                            else -> {
                                check(fields.size == 4 && fields.none { it.isBlank() }) { "Incomplete advice for $id" }
                                AdviceCard(id, fields[2], fields[3])
                            }
                        }
                        check(put(id, Entry(disposition, card)) == null) { "Duplicate advice ID $id" }
                    }
                }
            }
            return AdviceCatalogue(entries).also { instance = it }
        }
    }
}
