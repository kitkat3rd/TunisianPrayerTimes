package com.tunisianprayertimes.remembrance

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.tunisianprayertimes.adhkar.DeathRemembranceTexts
import com.tunisianprayertimes.adhkar.MushafPassages
import com.tunisianprayertimes.remembrance.AdviceCatalogue.Disposition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class AdviceCatalogueTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val catalogue = AdviceCatalogue.get(context)

    @Test
    fun adviceCitationConvertsOnlyDigitGlyphs() {
        assertEquals("سورة البقرة، الآية 152 · البخاري 2227 · ص 433",
            "سورة البقرة، الآية ١٥٢ · البخاري ۲۲۲۷ · ص 433".adviceCitation())
    }

    @Test
    fun everyReachableCardHasEvidenceAndCorrectionsUseTheCitedText() {
        val reachable = (catalogue.entries.keys + listOf("surah_asr", "az_zumar_29_30"))
            .mapNotNull(catalogue::forNotification)
        assertEquals(406, reachable.size)
        val evidence = reachable.associate { it.id to AdviceEvidenceIndex.forCard(context, it) }
        assertEquals(emptyList<String>(), evidence.filterValues { it.isEmpty() }.keys.toList())
        assertEquals(AdviceEvidence("«لا تغضب»", "صحيح البخاري، ٦١١٦", false), evidence.getValue("A030").single())
        assertEquals(AdviceEvidence(requireNotNull(MushafPassages.verses("C141")), "سورة البقرة، الآية ١٥٢", true),
            evidence.getValue("C141").single())
        assertTrue(evidence.getValue("C304").single().text.contains("فَلْيَتَحَلَّلْهُ"))
        assertEquals(listOf("جامع الترمذي، ٢٣٠٧", "سورة الحشر، الآية ١٨"),
            evidence.getValue("tirmidhi_2307").map { it.citation })
        assertEquals(listOf(false, true), evidence.getValue("tirmidhi_2307").map { it.quran })
        val workerCard = catalogue.featured.single { it.id == "C288" }
        assertEquals(AdviceCard("C288", "أعطِ العامل أجره كاملًا", "صحيح البخاري ٢٢٢٧"), workerCard)
        assertTrue(evidence.getValue("C288").single().text.contains("ولم يعطه أجره"))
    }

    @Test
    fun allSignedOffIdsAreAccountedForAndOnlyEligibleCardsRotate() {
        val fullDeletes = setOf("C430", "C436")
        val current = DeathRemembranceTexts.ALL.map { it.id }.toSet()
        val historical = setOf("tirmidhi_2307")
        assertEquals(496, catalogue.entries.size)
        assertEquals(current + historical + fullDeletes, catalogue.entries.keys)
        assertEquals(
            mapOf(
                Disposition.Featured to 30,
                Disposition.Active to 288,
                Disposition.Merged to 84,
                Disposition.Excluded to 2,
                Disposition.Removed to 92,
            ),
            catalogue.entries.values.groupingBy { it.disposition }.eachCount(),
        )
        assertEquals(318, catalogue.rotation.map { it.id }.toSet().size)
        assertEquals(318, catalogue.rotation.map { it.title }.toSet().size)
        val eligible = catalogue.rotation.map { it.id }.toSet()
        assertEquals(eligible, catalogue.entries.filterValues {
            it.disposition in setOf(Disposition.Featured, Disposition.Active)
        }.keys)
        val bordering = listOf(
            AdviceCard("C402", "تصدّق عن والديك بعد وفاتهما", "صحيح البخاري، ١٣٨٨"),
            AdviceCard("C409", "اشرح مظلمتك لمن يقدر على إنصافك", "صحيح البخاري، ٥٣٦٤"),
            AdviceCard("C413", "الصبر لا يعني كتمان الألم", "صحيح البخاري، ٥٦٦٦"),
        )
        bordering.forEach { assertEquals(it, catalogue.rotation.single { card -> card.id == it.id }) }
        val approvedFeatured = listOf(
            AdviceCard("tirmidhi_2307", "تذكّر الموت، واستعدّ للقاء الله", "جامع الترمذي، ٢٣٠٧ · سورة الحشر، الآية ١٨"),
            AdviceCard("muslim_2999", "اشكر عند النعمة، واصبر عند الشدّة", "صحيح مسلم، ٢٩٩٩"),
        )
        approvedFeatured.forEach { assertEquals(it, catalogue.featured.single { card -> card.id == it.id }) }
        listOf("tabarani_5941", "C208").forEach {
            assertEquals(Disposition.Merged, catalogue.entries.getValue(it).disposition)
        }
        assertEquals(setOf("muslim_976b", "C394"), catalogue.entries.filterValues {
            it.disposition == Disposition.Excluded
        }.keys)
        fullDeletes.forEach {
            assertNull(DeathRemembranceTexts.forId(it))
            assertNull(catalogue.forNotification(it))
        }
        catalogue.entries.forEach { (id, entry) ->
            assertEquals(id.takeUnless { entry.disposition == Disposition.Removed }, catalogue.forNotification(id)?.id)
        }
    }

    @Test
    fun browsingMigratesOldOrderAndEventuallyShowsEveryCardWithRemindersOff() {
        context.getSharedPreferences("death_remembrance", Context.MODE_PRIVATE).edit()
            .putBoolean("enabled", false).putString("frequency", "weekly").commit()
        val day = 20_000L
        context.getSharedPreferences("advice_browsing", Context.MODE_PRIVATE).edit()
            .putLong("day", day).putInt("position", 0).putString("order", "C430,C436").commit()

        val first = AdviceBrowsingSession(context, day)
        val firstCard = first.current
        val seen = mutableListOf(firstCard)
        assertEquals(firstCard, AdviceBrowsingSession(context, day).current)
        val second = AdviceBrowsingSession(context, day + 1)
        assertNotEquals(firstCard, second.current)
        assertEquals(second.current, first.current)
        seen += second.current
        repeat(catalogue.rotation.size - seen.size) { seen += second.advance() }
        assertEquals(catalogue.featured.toSet(), seen.take(30).toSet())
        assertEquals(catalogue.rotation.toSet(), seen.toSet())
        assertNotEquals(seen.last(), second.advance())
        assertFalse(DeathReminder.isEnabled(context))
        assertEquals(DeathReminder.Frequency.WEEKLY, DeathReminder.frequency(context))
    }

    @Test
    fun deliveriesStartWithFeaturedAndReachEveryActiveCardBeforeRepeating() {
        val cycle = catalogue.rotation.indices.map { catalogue.forDelivery(it.toLong()) }
        assertEquals(catalogue.featured.toSet(), cycle.take(30).toSet())
        assertEquals(catalogue.rotation.toSet(), cycle.toSet())
        assertEquals(cycle.first(), catalogue.forDelivery(cycle.size.toLong()))
    }
}
