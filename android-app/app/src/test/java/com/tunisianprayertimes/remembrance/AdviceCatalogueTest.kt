package com.tunisianprayertimes.remembrance

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.tunisianprayertimes.adhkar.DeathRemembranceTexts
import com.tunisianprayertimes.adhkar.MushafPassages
import com.tunisianprayertimes.quran.QuranRepository
import com.tunisianprayertimes.remembrance.AdviceCatalogue.Disposition
import java.text.Normalizer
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
    fun sharingReligiousLearningAdviceKeepsItsStableCardAndHadith() {
        val card = AdviceCard("C242", "اجعل لغيرك نصيبًا ممّا تعلّمتَ من دينك", "صحيح البخاري ٣٤٦١")
        assertEquals(card, catalogue.regular.single { it.source == card.source })
        assertEquals(card, catalogue.forNotification(card.id))
        val evidence = AdviceEvidenceIndex.forCard(context, card).single()
        assertTrue(evidence.text.contains("بَلِّغُوا عَنِّي وَلَوْ آيَةً"))
        assertEquals("صحيح البخاري 3461", evidence.citation.adviceCitation())
        assertFalse(evidence.quran)
    }

    @Test
    fun unityAdviceKeepsItsStableCardAndQalounExcerpt() {
        val card = AdviceCard("C364", "كُن سببًا في وحدة المسلمين، لا في تفرّقهم", "سورة آل عمران، الآية ١٠٣")
        assertEquals(card, catalogue.regular.single { it.source == card.source })
        assertEquals(card, catalogue.forNotification(card.id))
        assertEquals("3:103:0-5", MushafPassages.SOURCES.getValue(card.id))
        val excerpt = requireNotNull(MushafPassages.verses(card.id))
        assertEquals(
            AdviceEvidence(excerpt, card.source, true),
            AdviceEvidenceIndex.forCard(context, card).single(),
        )
        val verse = requireNotNull(QuranRepository.load(context).verse(3, 103))
        assertEquals(AdviceNotificationQuran(verse.mushafText, excerpt), AdviceEvidenceIndex.notificationQuran(context, card))
    }

    @Test
    fun altruismAdviceKeepsItsStableCardAndQalounVerse() {
        val card = AdviceCard("C200", "آثِر غيرك، ولو كنتَ محتاجًا", "سورة الحشر، الآية ٩")
        assertEquals(card, catalogue.regular.single { it.source == card.source })
        assertEquals(card, catalogue.forNotification(card.id))
        assertEquals("59:9:0-30", MushafPassages.SOURCES.getValue(card.id))
        assertEquals(
            AdviceEvidence(requireNotNull(MushafPassages.verses(card.id)), card.source, true),
            AdviceEvidenceIndex.forCard(context, card).single(),
        )
    }

    @Test
    fun respiteForTheWrongdoerIsActiveWithExactOfflineEvidence() {
        val expected = AdviceCard("bukhari_4686", "الله يُمهل الظالم، ولا يغفل عن ظلمه", "صحيح البخاري 4686")
        val active = catalogue.regular.single { it.source.adviceCitation() == expected.source }
        assertEquals(expected, active)
        assertEquals(expected, catalogue.forNotification(expected.id))
        val evidence = AdviceEvidenceIndex.forCard(context, active).single()
        assertEquals(expected.source, evidence.citation)
        assertFalse(evidence.quran)
        val text = evidence.text.withoutVowels()
        assertTrue(text.startsWith("عن أبي موسى"))
        assertTrue(text.contains("إن الله ليملي للظالم، حتى إذا أخذه لم يفلته"))
        assertTrue(text.endsWith("إن أخذه أليم شديد﴾."))
    }

    @Test
    fun forgivenessAdviceShowsJundubsFullNarrationWithInnerQuotationMarks() {
        val expected = AdviceCard("muslim_2621", "لا تقل: لن يغفر الله لفلان", "صحيح مسلم 2621")
        val active = catalogue.regular.single { it.source.adviceCitation() == expected.source }
        assertEquals(expected, active)
        assertEquals(expected, catalogue.forNotification(active.id))
        val evidence = AdviceEvidenceIndex.forCard(context, active).single()
        assertEquals(expected.source, evidence.citation)
        assertFalse(evidence.quran)
        val text = evidence.text.withoutVowels()
        assertTrue(text.startsWith("عن جندب، أن رسول الله ﷺ حدث أن رجلا قال: «والله لا يغفر الله لفلان»"))
        assertTrue(text.endsWith("وأحبطت عملك». أو كما قال."))
    }

    @Test
    fun quranSupplicationAdviceUsesAhmadsReportAndCompactExcerpt() {
        val card = AdviceCard("ahmad_3712", "اسأل الله أن يجعل القرآن ربيع قلبك", "رواه أحمد (3712)")
        assertEquals(listOf(card), catalogue.rotation.filter { "3712" in it.source.adviceCitation() })
        assertEquals(card, catalogue.regular.single { it.id == card.id })
        assertEquals(card, catalogue.forNotification(card.id))
        assertNull(DeathRemembranceTexts.forId(card.id))
        val evidence = AdviceEvidenceIndex.forCard(context, card).single()
        assertEquals(card.source, evidence.citation)
        assertFalse(evidence.quran)
        val text = evidence.text.withoutVowels()
        assertTrue(text.startsWith("عن عبد الله، قال: قال رسول الله ﷺ: «ما أصاب أحدا قط هم ولا حزن، فقال: اللهم إني عبدك، ابن عبدك، ابن أمتك"))
        assertTrue(text.contains("أو علمته أحدا من خلقك، أو أنزلته في كتابك"))
        assertTrue(text.contains("إلا أذهب الله همه وحزنه، وأبدله مكانه فرحا"))
        assertTrue(text.endsWith("ألا نتعلمها؟ فقال: «بلى، ينبغي لمن سمعها أن يتعلمها»."))
        val excerpt = "أن تجعل القرآن ربيع قلبي، ونور صدري، وجلاء حزني، وذهاب همّي"
        assertTrue(text.contains(excerpt.withoutVowels()))
        assertEquals(AdviceNotificationHadith(evidence.text, excerpt), AdviceEvidenceIndex.notificationHadith(context, card))
    }

    @Test
    fun adviceFromBothPartsOfMuslim2699ShowsTheCompleteReport() {
        val expected = AdviceCard("C315", "استر عيبَ أخيك، يسترك الله", "صحيح مسلم 2699")
        assertEquals(expected, catalogue.regular.single { it.id == expected.id })
        assertEquals(expected, catalogue.forNotification(expected.id))
        val evidence = AdviceEvidenceIndex.forCard(context, expected).single()
        assertEquals(expected.source, evidence.citation)
        assertFalse(evidence.quran)
        val text = evidence.text.withoutVowels()
        assertTrue(text.contains("من نفس عن مؤمن كربة"))
        assertTrue(text.contains("ومن ستر مسلما ستره الله في الدنيا والآخرة"))
        assertTrue(text.endsWith("ومن بطأ به عمله لم يسرع به نسبه»."))
        val relievingHardship = catalogue.regular.single { it.id == "C184" }
        assertEquals("خفّف عن غيرك شدّته", relievingHardship.title)
        assertEquals(expected.source, relievingHardship.source.adviceCitation())
        assertEquals(evidence.text, AdviceEvidenceIndex.forCard(context, relievingHardship).single().text)
    }

    @Test
    fun kinshipAdviceKeepsItsStableIdAndExactOfflineEvidence() {
        val expected = AdviceCard("A022", "صِلْ أقاربك وإن قطعوك", "صحيح البخاري 5991")
        assertEquals(expected, catalogue.regular.single { it.id == expected.id })
        assertEquals(listOf(expected), catalogue.rotation.filter { "5991" in it.source.adviceCitation() })
        assertEquals(expected, catalogue.forNotification(expected.id))
        val evidence = AdviceEvidenceIndex.forCard(context, expected).single()
        assertEquals(expected.source, evidence.citation)
        assertFalse(evidence.quran)
        assertEquals("«لَيْسَ الْوَاصِلُ بِالْمُكَافِئِ، وَلَكِنِ الْوَاصِلُ الَّذِي إِذَا قُطِعَتْ رَحِمُهُ وَصَلَهَا»"
            .let { Normalizer.normalize(it, Normalizer.Form.NFC) }, evidence.text)
    }

    @Test
    fun mosqueWalkingAdviceReusesItsStableIdForMuslim666() {
        val expected = AdviceCard("yasin_11", "امشِ إلى المسجد، فخُطاك ترفع درجاتك", "صحيح مسلم 666")
        assertEquals(expected, catalogue.forNotification(expected.id))
        assertEquals(listOf(expected), catalogue.rotation.filter { it.source.adviceCitation() == expected.source })
        val report = "عَنْ أَبِي هُرَيْرَةَ، قَالَ: قَالَ رَسُولُ اللهِ ﷺ: «مَن تطهَّر في بيتِه، ثم مشى إلى بيتٍ من بيوتِ الله ليقضيَ فريضةً من فرائضِ الله، كانت خُطوتاه: إحداهما تحطُّ خطيئةً، والأخرى ترفعُ درجةً»."
        assertEquals(listOf(AdviceEvidence(report, expected.source, false)), AdviceEvidenceIndex.forCard(context, expected))
    }

    @Test
    fun mosqueWalkingAtNightAdviceIncludesTheFullHadithInNotificationEvidence() {
        val card = AdviceCard("abudawud_561", "لا تُفوِّت أجر صلاة الفجر في المسجد", "سنن أبي داود 561")
        assertEquals(card, catalogue.rotation.single { it.id == card.id })
        assertEquals(card, catalogue.forNotification(card.id))
        val hadith = "بَشِّرْ الْمَشَّائِينَ فِي الظُّلَمِ إِلَى الْمَسَاجِدِ بِالنُّورِ التَّامِّ يَوْمَ الْقِيَامَةِ"
        val report = "عَنْ بُرَيْدَةَ، عَنِ النَّبِيِّ ﷺ قَالَ: «$hadith»."
        assertEquals(listOf(AdviceEvidence(report, card.source, false)), AdviceEvidenceIndex.forCard(context, card))
        assertEquals(AdviceNotificationHadith(report, hadith), AdviceEvidenceIndex.notificationHadith(context, card))
    }

    @Test
    fun startingTheDayWithFajrUsesMuslim657AndItsOpeningLine() {
        val card = AdviceCard("muslim_657", "ابدأ يومك بصلاة الفجر", "صحيح مسلم 657")
        assertEquals(card, catalogue.rotation.single { it.id == card.id })
        assertEquals(card, catalogue.forNotification(card.id))
        val evidence = AdviceEvidenceIndex.forCard(context, card).single()
        assertEquals(card.source, evidence.citation)
        assertFalse(evidence.quran)
        val opening = "مَنْ صَلَّى الصُّبْحَ فَهُوَ فِي ذِمَّةِ اللَّهِ"
        assertTrue(evidence.text.startsWith("عَنْ جُنْدَبِ بْنِ عَبْدِ اللَّهِ، قَالَ: قَالَ رَسُولُ اللَّهِ ﷺ: «$opening،"))
        assertTrue(evidence.text.endsWith("فَيُدْرِكَهُ فَيَكُبَّهُ فِي نَارِ جَهَنَّمَ»."))
        assertEquals(AdviceNotificationHadith(evidence.text, opening), AdviceEvidenceIndex.notificationHadith(context, card))
    }

    @Test
    fun adviceCitationConvertsOnlyDigitGlyphs() {
        assertEquals("سورة البقرة، الآية 152 · البخاري 2227 · ص 433",
            "سورة البقرة، الآية ١٥٢ · البخاري ۲۲۲۷ · ص 433".adviceCitation())
    }

    @Test
    fun everyQuranNotificationExcerptQuotesTheCitedVerses() {
        val quranCards = catalogue.rotation.filter { card -> AdviceEvidenceIndex.forCard(context, card).any { it.quran } }
        assertTrue(quranCards.isNotEmpty())
        quranCards.forEach { card ->
            val quran = requireNotNull(AdviceEvidenceIndex.notificationQuran(context, card)) { card.id }
            assertTrue("${card.id}: ${quran.excerpt} must occur in ${quran.verses}",
                quran.excerpt.isNotBlank() && " ${quran.verses} ".contains(" ${quran.excerpt} "))
        }
    }

    @Test
    fun everyReachableCardHasEvidenceAndCorrectionsUseTheCitedText() {
        val legacyAliases = listOf("surah_asr", "az_zumar_29_30")
        val reachable = (catalogue.entries.keys + legacyAliases)
            .mapNotNull(catalogue::forNotification)
        val expectedCount = catalogue.entries.count { it.value.disposition != Disposition.Removed } + legacyAliases.size
        assertEquals(expectedCount, reachable.size)
        val evidence = reachable.associate { it.id to AdviceEvidenceIndex.forCard(context, it) }
        assertEquals(emptyList<String>(), evidence.filterValues { it.isEmpty() }.keys.toList())
        val anger = evidence.getValue("A030").single()
        assertEquals("صحيح البخاري، ٦١١٦", anger.citation)
        assertTrue(anger.text.withoutVowels().endsWith("أوصني. قال: «لا تغضب». فردد مرارا، قال: «لا تغضب»."))
        val trials = evidence.getValue("T009").single().text.withoutVowels()
        assertTrue(trials.contains("أي الناس أشد بلاء؟"))
        assertTrue(trials.contains("فيبتلى الرجل على حسب دينه"))
        assertTrue(trials.endsWith("حتى يتركه يمشي على الأرض ما عليه خطيئة»."))
        assertEquals(AdviceEvidence(requireNotNull(MushafPassages.verses("C141")), "سورة البقرة، الآية ١٥٢", true),
            evidence.getValue("C141").single())
        assertTrue(evidence.getValue("C304").single().text.withoutVowels().endsWith("أخذ من سيئات صاحبه فحمل عليه»."))
        assertEquals(listOf("جامع الترمذي، ٢٣٠٧", "سورة الحشر، الآية ١٨"),
            evidence.getValue("tirmidhi_2307").map { it.citation })
        assertEquals(listOf(false, true), evidence.getValue("tirmidhi_2307").map { it.quran })
        val workerCard = catalogue.featured.single { it.id == "C288" }
        assertEquals(AdviceCard("C288", "أعطِ العامل أجره كاملًا", "صحيح البخاري ٢٢٢٧"), workerCard)
        assertTrue(evidence.getValue("C288").single().text.withoutVowels().endsWith("ولم يعط أجره»."))
    }

    @Test
    fun allSignedOffIdsAreAccountedForAndOnlyEligibleCardsRotate() {
        val fullDeletes = setOf("C409", "C430", "C436")
        val current = DeathRemembranceTexts.ALL.map { it.id }.toSet()
        val historical = setOf("tirmidhi_2307")
        val newEditorialCards = setOf("muslim_2621", "bukhari_4686", "ahmad_3712", "abudawud_561", "muslim_657")
        assertEquals(501, catalogue.entries.size)
        assertEquals(current + historical + fullDeletes + newEditorialCards, catalogue.entries.keys)
        assertEquals(
            mapOf(
                Disposition.Featured to 30,
                Disposition.Active to 285,
                Disposition.Merged to 84,
                Disposition.Excluded to 2,
                Disposition.Removed to 100,
            ),
            catalogue.entries.values.groupingBy { it.disposition }.eachCount(),
        )
        assertEquals(315, catalogue.rotation.map { it.id }.toSet().size)
        assertEquals(315, catalogue.rotation.map { it.title }.toSet().size)
        listOf("C127", "C154", "C397", "C414").forEach { id ->
            assertEquals(Disposition.Removed, catalogue.entries.getValue(id).disposition)
        }
        val eligible = catalogue.rotation.map { it.id }.toSet()
        assertEquals(eligible, catalogue.entries.filterValues {
            it.disposition in setOf(Disposition.Featured, Disposition.Active)
        }.keys)
        val bordering = listOf(
            AdviceCard("C402", "تصدّق عن والديك بعد وفاتهما", "صحيح البخاري، ١٣٨٨"),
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

    private fun String.withoutVowels() = replace(Regex("[\\u064B-\\u0652]"), "")
}
