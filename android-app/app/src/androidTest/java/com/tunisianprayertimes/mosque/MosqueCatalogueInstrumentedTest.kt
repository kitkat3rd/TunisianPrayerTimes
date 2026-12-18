package com.tunisianprayertimes.mosque

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Read only the installed assets. No location permissions or real silence windows are needed. */
@RunWith(AndroidJUnit4::class)
class MosqueCatalogueInstrumentedTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun installedCatalogueGivesEveryMosqueItsOutlineAndHasNoPointOnlyEntry() {
        val catalog = MosqueRepository.load(context)
        val index = requireNotNull(MosqueCoverage.load(context))
        assertEquals(catalog.mosques.size, index.size)
        for (mosque in catalog.mosques) {
            val area = requireNotNull(index.area("catalogue:" + mosque.id)) { mosque.id }
            assertEquals(mosque.id, mosque.polygons, area.polygons)
        }
        // Two point-only entries of the review record.
        assertTrue(catalog.mosques.none { it.id == "osm/way/1373020064" || it.id == "osm/node/3070856806" })
    }

    @Test fun namedSearchResultsSurviveArabicAndFrenchLookups() {
        val sites = MosqueRepository.load(context).mosques
        val adel = sites.single { it.id == "TN00173" }
        val search = MosqueCatalogueSearch(sites, adel.point)
        assertEquals(adel.id, search.search(adel.displayName()).first().id)
        assertEquals(adel.id, search.search("mosquée adel").first().id)
    }
}
