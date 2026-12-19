package com.tunisianprayertimes.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuranRevealCardTest {
    private val page = QuranCardRoom(head = 0, foot = 982, height = 194, gap = 13)

    @Test fun ghafir74KeepsTheLastWordAndNextNumberVisible() {
        val card = page.placeVerse(706f, 827f, 61f, null)
        assertEquals(0f, card.movePageBy)
        assertTrue(card.y > page.head && card.y + page.height + 61 <= 706)
        assertEquals(card, page.placeVerse(768f, 889f, 61f, card.y))
    }

    @Test fun upperVerseReturnsTheCardToTheFoot() {
        val card = page.placeVerse(275f, 410f, 60f, previous = 285)
        assertEquals(QuranCardPosition(page.bottom, 0f), card)
    }

    @Test fun avoidSlicingANumberAtTheEdgeOfTheCard() {
        val ideal = page.placeVerse(706f, 827f, 61f, null)
        val number = (ideal.y + 3)..(ideal.y + 24)
        val card = page.placeVerse(706f, 827f, 61f, null, listOf(number))
        assertTrue(card.y + page.gap !in number)
        assertEquals(0f, card.movePageBy)
    }

    @Test fun onlyScrollWhenNeededAndLeaveLongVersesAtTheirBeginning() {
        val room = QuranCardRoom(head = 120, foot = 800, height = 210, gap = 10)
        assertEquals(-30f, room.placeVerse(200f, 610f, 60f, null).movePageBy)
        assertEquals(270f, room.placeVerse(-150f, 650f, 80f, null).movePageBy)
    }

    @Test fun stationaryWhenEitherSideFitsAcrossPageAndCardSizes() {
        for (height in listOf(96, 155, 260)) for (head in listOf(0, 115)) {
            val room = QuranCardRoom(head, 830, height, 8)
            for (top in head..790 step 7) for (bottom in top + 40..830 step 31) {
                val card = room.placeVerse(top.toFloat(), bottom.toFloat(), 40f, null)
                assertTrue(card.y in head..room.bottom)
                if (bottom + 8 <= room.bottom || top >= head + height + 8) {
                    assertEquals(0f, card.movePageBy)
                    assertTrue(card.y >= bottom + 8 || card.y + height + 8 <= top)
                }
            }
        }
    }
}
