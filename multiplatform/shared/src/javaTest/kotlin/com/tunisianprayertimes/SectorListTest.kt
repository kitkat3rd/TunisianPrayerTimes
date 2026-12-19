package com.tunisianprayertimes

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SectorListTest {
    // Megrine's sectors as sectors.json has them, and one of another delegation.
    private val list = SectorList.parse(
        """
        { "schemaVersion": 1, "sectors": [
          { "id": "osm:relation:7174626", "name": "مقرين الرياض", "delegation": 448, "lat": 36.767638, "lng": 10.223168, "aliases": ["Megrine riadh"] },
          { "id": "osm:relation:7174627", "name": "مقرين العليا", "delegation": 448, "lat": 36.7725, "lng": 10.2372 },
          { "id": "x", "name": "بلا موقع", "delegation": 448 },
          { "id": "osm:relation:1", "name": "حيّ آخر", "delegation": 449, "lat": 36.7676, "lng": 10.2231 }
        ] }
        """.trimIndent()
    )

    @Test
    fun readsSectorsAndSkipsIncompleteRows() {
        assertEquals(listOf("مقرين الرياض", "مقرين العليا"), list.inDelegation(448).map { it.name })
        assertEquals(listOf("Megrine riadh"), list.sector("osm:relation:7174626")?.aliases)
        assertEquals(null, list.sector("x"))
    }

    @Test
    fun theNearestSectorStaysInsideTheDelegation() {
        // At Megrine Riadh, the other delegation's sector at the same spot is not offered.
        assertEquals("osm:relation:7174626", list.nearest(448, 36.7677, 10.2232)?.id)
        assertEquals("osm:relation:7174627", list.nearest(448, 36.7724, 10.2370)?.id)
        assertEquals(null, list.nearest(500, 36.7677, 10.2232))
    }

    @Test
    fun anUnknownSchemaIsRefused() {
        assertFailsWith<IllegalArgumentException> { SectorList.parse("""{ "schemaVersion": 2, "sectors": [] }""") }
    }
}
