package com.tunisianprayertimes.mosqueadmin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MosquesTest {
    private fun tv(pin: String, mosque: String = "", label: String = "", name: String = "", place: String = "") =
        SavedScreen(pin, "key", Endpoint("192.168.1.2", 8443), name.ifBlank { place }, mosque = mosque, label = label,
            mosqueName = name, place = place)

    @Test fun tvsOfOneMosqueAreListedTogetherAndTwoMosquesOfOnePlaceApart() {
        val groups = mosquesOf(listOf(
            tv("a", "m1", "مصلى النساء", "مسجد عمر بن عبد العزيز", "مقرين الرياض"),
            tv("b", "m2", "", "جامع التوبة", "مقرين الرياض"),
            tv("c", "m1", "قاعة الصلاة", "مسجد عمر بن عبد العزيز", "مقرين الرياض"),
        ))
        assertEquals(listOf("جامع التوبة", "مسجد عمر بن عبد العزيز"), groups.map(MosqueGroup::title))
        val omar = groups.single { it.key == "m1" }
        assertEquals(listOf("c", "a"), omar.screens.map(SavedScreen::pin))
        assertEquals("تلفازان", omar.countText)
        assertEquals("التلفاز 3", omar.nextLabel)
    }

    @Test fun aTvWithoutAMosqueStandsAloneAndUnnamedMosquesSayIt() {
        val alone = mosquesOf(listOf(tv("x", place = "مقرين العليا"))).single()
        assertFalse(alone.joinable)
        assertEquals("مسجد دون اسم", alone.title)
        assertEquals("التلفاز 1", alone.labelOf(alone.screens.single()))
        assertTrue(mosquesOf(listOf(tv("y", "m3"))).single().joinable)
    }

    @Test fun countsFollowArabicNumberForms() {
        assertEquals(listOf("تلفاز واحد", "تلفازان", "3 تلفازات", "10 تلفازات", "11 تلفازًا"), listOf(1, 2, 3, 10, 11).map(::tvCount))
    }
}
