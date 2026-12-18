package com.tunisianprayertimes.mosque

import com.tunisianprayertimes.mosque.presence.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Seven Tunisian rows copied from the app's catalogue file. A later rename there cannot break this test. */
class MosqueCatalogueSearchTest {
    private fun row(id: String, latitude: Double, longitude: Double, vararg names: String) =
        Mosque(id, names.toList(), null, GeoPoint(latitude, longitude), lazyOf(emptyList()))

    private val malek = row("TN00074", 36.8592147, 10.3286565,
        "جامع مالك بن أنس", "Malek ibn Anas Mosque", "Mosquée Mâlik ibn Anas")
    private val carthage = row("TN00071", 36.8526235, 10.3309129, "جامع قرطاج حنبعل", "Carthage Hannibal Mosque")
    private val adel = row("TN00173", 36.7756450, 10.1823039, "جامع العدل", "Adel Mosque", "Mosquée Adel")
    private val namesake = row("TN00125", 36.8008769, 10.1169102, "جامع مالك بن أنس")
    // The catalogue names these three in Arabic only.
    private val omar = row("TN00606", 36.0885836, 9.5640385, "جامع عمر بن الخطاب")
    private val nour = row("OSM-node-7026501957", 36.7649793, 10.9194801, "جامع النور")
    private val abdelkader = row("TN02792", 33.3491604, 10.4924878, "جامع سيدي عبد القادر")
    private val rows = listOf(abdelkader, nour, omar, namesake, adel, carthage, malek)
    private val atMalek = GeoPoint(36.85913452, 10.32871640)

    private fun MosqueCatalogueSearch.ids(query: String) = search(query).map { it.id }

    @Test fun aBlankQueryListsEveryMosqueNearestFirstOrByNameWithoutAPosition() {
        assertEquals(listOf(malek, carthage, adel, namesake, nour, omar, abdelkader).map { it.id },
            MosqueCatalogueSearch(rows, atMalek).ids(""))
        assertEquals(listOf(adel, nour, abdelkader, omar, carthage, malek, namesake).map { it.id },
            MosqueCatalogueSearch(rows, null).ids(""))
    }

    @Test fun arabicFrenchAndEnglishSpellingsFindTheMosque() {
        val search = MosqueCatalogueSearch(rows, atMalek)
        for (typed in listOf("Malek ibn Anas", "mosquee malik", "MOSQUÉE MÂLIK IBN ANAS", "مالك بن انس")) {
            assertEquals(typed, malek.id, search.ids(typed).first())
        }
        assertEquals(listOf(adel.id), search.ids("Mosquée Adel"))
        assertEquals(listOf(adel.id), search.ids("جامع العدل"))
        assertEquals(listOf(carthage.id), search.ids("قرطاج"))
        assertTrue(search.ids("Zitouna").isEmpty())
    }

    @Test fun aMosqueNamedExactlyAsTypedComesBeforeANearerMatch() {
        // An invented row, nearer than «جامع النور», that has the typed words and one more.
        val longer = row("X0", 36.86, 10.33, "جامع النور والهدى")
        assertEquals(listOf(nour.id, "X0"), MosqueCatalogueSearch(rows + longer, atMalek).ids("جامع النور"))
    }

    @Test fun latinLettersFindAMosqueNamedOnlyInArabic() {
        val search = MosqueCatalogueSearch(rows, atMalek)
        for (typed in listOf("omar ibn khattab", "Omar Ibn El Khattab", "Mosquée Omar ben Khattab", "omar", "khattab")) {
            assertEquals(typed, listOf(omar.id), search.ids(typed))
        }
        for (typed in listOf("ennour", "Al Nour", "mosquee nour", "Masjid Ennour")) {
            assertEquals(typed, listOf(nour.id), search.ids(typed))
        }
        for (typed in listOf("Abdelkader", "sidi abd el kader", "Sidi Abdelkader", "abdelk")) {
            assertEquals(typed, listOf(abdelkader.id), search.ids(typed))
        }
        // The spelled matches come first, then the names that only sound alike.
        assertEquals(listOf(malek.id, namesake.id), search.ids("malek"))
    }

    @Test fun frenchWordsFindAMosqueThatArabicDescribes() {
        // The Arabic name of TN02196 alone. «بنابل» is "in Nabeul", written as one word.
        val great = row("TN02196", 36.45, 10.73, "الجامع الكبير بنابل")
        val search = MosqueCatalogueSearch(rows + great, atMalek)
        for (typed in listOf("grande mosquée de nabeul", "jamaa kebir nabeul", "nabeul", "بنابل")) {
            assertTrue(typed, great.id in search.ids(typed))
        }
        assertEquals(listOf(great.id), search.ids("grande mosquée"))
    }

    @Test fun arabicLettersFindAMosqueByAnotherWordForMosqueOrALatinName() {
        val search = MosqueCatalogueSearch(rows, atMalek)
        assertEquals(listOf(omar.id), search.ids("مسجد عمر بن الخطاب"))
        val latinOnly = row("X1", 36.0, 10.0, "Mosquée Ettakwa")
        assertEquals(listOf("X1"), MosqueCatalogueSearch(rows + latinOnly, atMalek).ids("التقوى"))
    }
}
