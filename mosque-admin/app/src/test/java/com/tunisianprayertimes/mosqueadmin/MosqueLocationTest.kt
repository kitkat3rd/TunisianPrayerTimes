package com.tunisianprayertimes.mosqueadmin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MosqueLocationTest {
    private val point = MapPoint(10.33, 36.88)
    private val place = PrayerPlace(386, "المرسى", "تونس")
    private val places = mapOf(place.id to place)
    private val country = """{"polygons":[[[[10.30,36.85],[10.36,36.85],[10.36,36.91],[10.30,36.91],[10.30,36.85]]]]}"""
    private val centres = """{"gouvernorats":[{"delegations":[{"id":386,"lat":36.878,"lng":10.324}]}]}"""

    @Test fun preciseFixSelectsTheDelegationAndNearestNamedMosque() {
        val lookup = MosqueLocation(country, """
            [["جامع قريب",10.3301,36.88],["مسجد",10.33,36.88],["جامع آخر",10.3312,36.88]]
        """.trimIndent(), centres)
        val suggestion = checkNotNull(lookup.suggest(PhoneFix(point, 12.0), places))
        assertEquals(place, suggestion.place)
        assertEquals("جامع قريب", suggestion.proposedName)
        assertEquals(listOf("جامع قريب", "جامع آخر"), suggestion.nearby.map(NearbyMosque::name))
    }

    @Test fun equallyCloseNamesRemainChoicesAndAnApproximateFixOnlySuggestsTheDelegation() {
        val lookup = MosqueLocation(country, """[["جامع الشرق",10.3302,36.88],["جامع الغرب",10.3298,36.88]]""", centres)
        val ambiguous = checkNotNull(lookup.suggest(PhoneFix(point, 25.0), places))
        assertEquals("", ambiguous.proposedName)
        assertEquals(2, ambiguous.nearby.size)
        val approximate = checkNotNull(lookup.suggest(PhoneFix(point, 500.0), places))
        assertEquals(place, approximate.place)
        assertTrue(approximate.nearby.isEmpty())
    }

    @Test fun locationFallsBackWhenOutsideTunisiaOrTheTvCannotScheduleIt() {
        val lookup = MosqueLocation(country, "[]", centres)
        assertNull(lookup.suggest(PhoneFix(MapPoint(2.35, 48.86), 20.0), places))
        assertNull(lookup.suggest(PhoneFix(point, 20.0), emptyMap()))
    }

    @Test fun gpsSelectsTheNearestAvailablePrayerPlace() {
        val nearbyCentres = """{"gouvernorats":[{"delegations":[{"id":615,"lat":36.80,"lng":10.18},
            {"id":386,"lat":36.878,"lng":10.324}]}]}"""
        val lookup = MosqueLocation(country, "[]", nearbyCentres)
        val tunis = PrayerPlace(615, "مدينة تونس", "تونس")
        val fix = PhoneFix(point, 5.0)
        assertEquals(place, lookup.suggest(fix, places + (tunis.id to tunis))?.place)
        assertEquals(tunis, lookup.suggest(fix, mapOf(tunis.id to tunis))?.place)
    }

    @Test fun aFreshFixReportsTheSavedNameAndOriginalPhonePoint() {
        val lookup = MosqueLocation(country, """
            [["",10.33002,36.88,"osm/node/101"],["جامع آخر",10.3312,36.88,"osm/way/102"]]
        """.trimIndent(), centres)
        val fix = PhoneFix(point, 12.0, recent = true)
        val suggestion = checkNotNull(lookup.suggest(fix, places))
        assertEquals("", suggestion.proposedName)
        assertEquals(MosqueLocationReport("مسجد النور", point), suggestion.report(" مسجد النور "))
        assertEquals(MosqueLocationReport("جامع آخر", point), suggestion.report("جامع آخر"))
        assertNull(suggestion.report(""))
        assertNull(lookup.suggest(fix.copy(recent = false), places)?.report("مسجد النور"))
        assertNull(lookup.suggest(fix.copy(accuracyMetres = 75.0), places)?.report("مسجد النور"))
    }

    @Test fun theReportDoesNotRequireACatalogueMatch() {
        val ambiguous = MosqueLocation(country, """[["",10.33,36.88,"osm/node/101"],["",10.33004,36.88,"osm/way/102"]]""", centres)
        val unmapped = MosqueLocation(country, "[]", centres)
        val fix = PhoneFix(point, 12.0, recent = true)
        val report = MosqueLocationReport("مسجد النور", point)
        assertEquals(report, ambiguous.suggest(fix, places)?.report("مسجد النور"))
        assertEquals(report, unmapped.suggest(fix, places)?.report("مسجد النور"))
    }
}
