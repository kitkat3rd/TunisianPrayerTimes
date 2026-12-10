package com.tunisianprayertimes.mosque

import com.tunisianprayertimes.mosque.presence.GeoPoint
import com.tunisianprayertimes.mosque.presence.SilenceArea
import com.tunisianprayertimes.mosque.presence.SilencePolygon
import org.junit.Assert.*
import org.junit.Test

class PublicBoundaryEvidenceTest {
    private val id = "TN00006"
    private val outline = rectangle(-50, -50, 50, 50)

    @Test
    fun associationRequiresTheEnabledLinkedApprovedOutline() {
        val mosque = publicMosque()
        val area = saved(mosque)
        val reference = requireNotNull(PublicBoundaryEvidence.reference(area, mosque))
        assertEquals(id, reference.catalogueId)
        assertTrue(reference.revision.matches(Regex("[0-9a-f]{16}")))
        assertNull(PublicBoundaryEvidence.reference(area, null))
        assertNull(PublicBoundaryEvidence.reference(area.copy(id = "private-local-id"), mosque))
        assertNull(PublicBoundaryEvidence.reference(area.copy(id = "catalogue:TN00043"), mosque))
        assertNull(PublicBoundaryEvidence.reference(area.copy(enabled = false), mosque))
        assertNull(PublicBoundaryEvidence.reference(area.copy(requireStrongerEvidence = true), mosque))
        assertNull(PublicBoundaryEvidence.reference(area, publicMosque(approved = false)))
        val localEdit = area.copy(polygons = listOf(SilencePolygon(rectangle(-50, -50, 51, 50))))
        assertNull(PublicBoundaryEvidence.reference(localEdit, mosque))
    }

    @Test
    fun revisionsFollowPublicGeometryIncludingHoles() {
        val original = publicMosque()
        val firstArea = saved(original)
        val first = requireNotNull(PublicBoundaryEvidence.reference(firstArea, original))
        assertEquals(first.revision, PublicBoundaryEvidence.reference(firstArea.copy(revision = 42), original)?.revision)
        val withCourtyard = publicMosque(rings = listOf(outline, rectangle(-12, -12, 12, 12)))
        assertNull(PublicBoundaryEvidence.reference(firstArea, withCourtyard))
        val revised = requireNotNull(PublicBoundaryEvidence.reference(saved(withCourtyard), withCourtyard))
        assertEquals(first.catalogueId, revised.catalogueId)
        assertNotEquals(first.revision, revised.revision)
    }

    @Test
    fun eightApproachesUseCompassDirectionFromThePublicFootprint() {
        val area = saved(publicMosque())
        val directions = mapOf(
            "n" to point(0, 50), "ne" to point(50, 50), "e" to point(50, 0), "se" to point(50, -50),
            "s" to point(0, -50), "sw" to point(-50, -50), "w" to point(-50, 0), "nw" to point(-50, 50),
        )
        directions.forEach { (expected, fix) ->
            val observation = PublicBoundaryEvidence.at(area, fix, 3.0)
            assertEquals(expected, observation.sector)
            assertEquals("edge", observation.position)
            assertEquals("le10", observation.accuracy)
        }
        assertEquals("unknown", PublicBoundaryEvidence.at(area, point(0, 0), 3.0).sector)
        assertEquals("unknown", PublicBoundaryEvidence.at(area, point(0, 1), 80.0).sector)
    }

    @Test
    fun separatedHallsUseTheSideOfTheHallAtTheFix() {
        val area = SilenceArea("catalogue:$id", 1, listOf(
            SilencePolygon(outline),
            SilencePolygon(rectangle(200, -50, 300, 50)),
        ))
        assertEquals("e", PublicBoundaryEvidence.at(area, point(50, 0), 3.0).sector)
        assertEquals("w", PublicBoundaryEvidence.at(area, point(200, 0), 3.0).sector)
    }

    @Test
    fun competingPrivateAreasNeverBecomePublicEvidenceEvenWithAConfirmedOwner() {
        val area = saved(publicMosque())
        val local = SilenceArea("local", 4, listOf(SilencePolygon(rectangle(45, -20, 70, 20))))
        assertNull(PublicBoundaryEvidence.candidate(listOf(area, local), point(48, 0), 3.0, area.id).area)
        assertNull(PublicBoundaryEvidence.candidate(listOf(area, local), point(48, 0), 3.0, null).area)
        assertTrue(PublicBoundaryEvidence.candidate(listOf(area, local), point(48, 0), 3.0, null).ambiguous)
        assertSame(area, PublicBoundaryEvidence.candidate(listOf(area, local), point(-90, 0), 3.0, area.id).area)
        assertNull(PublicBoundaryEvidence.candidate(listOf(area, local), point(-90, 0), 3.0, null).area)
        assertNull(PublicBoundaryEvidence.candidate(listOf(area), point(-90, 0), 3.0, "unknown-owner").area)
        assertSame(area, PublicBoundaryEvidence.candidate(listOf(area), point(-65, 0), 3.0, null).area)
    }

    @Test
    fun positionUsesTheErrorRadiusAndTheCourtyardBoundary() {
        val area = saved(publicMosque(rings = listOf(outline, rectangle(-12, -12, 12, 12))))
        assertEquals("outside", PublicBoundaryEvidence.at(area, point(0, 0), 2.0).position)
        assertEquals("inside", PublicBoundaryEvidence.at(area, point(31, 0), 4.0).position)
        assertEquals("outside", PublicBoundaryEvidence.at(area, point(92, 0), 4.0).position)
        for (x in listOf(10, 14, 48, 52)) {
            assertEquals("edge", PublicBoundaryEvidence.at(area, point(x, 0), 5.0).position)
        }
        assertEquals("le10", PublicBoundaryEvidence.at(area, point(0, 40), 10.0).accuracy)
        assertEquals("le30", PublicBoundaryEvidence.at(area, point(0, 40), 30.0).accuracy)
        assertEquals("gt30", PublicBoundaryEvidence.at(area, point(0, 40), 31.0).accuracy)
        for (invalid in listOf(null, 0.0, Double.NaN, Double.POSITIVE_INFINITY)) {
            val uncertain = PublicBoundaryEvidence.at(area, point(0, 40), invalid)
            assertEquals("unknown", uncertain.accuracy)
            assertEquals("unknown", uncertain.position)
            assertEquals("unknown", uncertain.sector)
        }
    }

    private fun saved(mosque: Mosque) = SilenceArea("catalogue:" + mosque.id, 1, mosque.approvedPolygons())

    private fun publicMosque(rings: List<List<GeoPoint>> = listOf(outline), approved: Boolean = true): Mosque {
        val polygon = MosquePolygon(rings.map { ring -> ring.map { MosqueCoordinate(it.longitude, it.latitude) } })
        return Mosque(id, null, null, null, null, "mapped_polygon", true, approved, "reviewed", listOf(polygon))
    }

    private fun point(eastMeters: Int, northMeters: Int) =
        GeoPoint(36.8 + northMeters / 111_000.0, 10.17 + eastMeters / 89_000.0)

    private fun rectangle(west: Int, south: Int, east: Int, north: Int) =
        listOf(point(west, south), point(east, south), point(east, north), point(west, north))
}
