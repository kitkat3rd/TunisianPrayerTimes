package com.tunisianprayertimes.mosque.replay

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class SelectedWalkReplayTest {
    private fun footprint(north: Double): JSONObject {
        val ring = listOf(
            listOf(10.0, 36.0), listOf(10.0005, 36.0), listOf(10.0005, north),
            listOf(10.0, north), listOf(10.0, 36.0),
        )
        return JSONObject().put("type", "Polygon").put("coordinates", JSONArray(listOf(ring)))
    }

    private fun passingWalk(): JSONObject {
        // A public pavement lies north of the actual building. The old rectangle includes it.
        val points = JSONArray()
        for (i in 0..95) {
            points.put(JSONArray(listOf(i * 1000, 9.9998 + i * 0.000012, 36.00055, 3.0, "used")))
        }
        return JSONObject()
            .put("selection", "field_sample")
            .put("points", points)
            .put("events", JSONArray(listOf(listOf(26000, "manual_pass"), listOf(28000, "activation"))))
            .put("boundaries", JSONArray().put(footprint(36.00082)))
    }

    @Test fun labeledPassEntersOldFootprintAndStaysOutsideCorrectedBuilding() {
        val walk = SelectedWalk.read(JSONObject().put("payload", passingWalk()))
        assertEquals(96, walk.fixes.size)
        assertTrue(walk.events.any { it.kind == "manual_pass" })
        assertTrue(walk.replay(walk.captured).any { it.kind == "arrival" })
        val proposal = JSONObject().put("type", "Feature").put("geometry", footprint(36.0003))
        assertFalse(walk.replay(walk.corrected(proposal, null)).any { it.kind == "arrival" })
    }

    @Test fun independentRouteAndRejectedFixesDoNotBecomeDetectorInputs() {
        val f = passingWalk()
        val possible = f.getJSONArray("points")
        for (i in 0 until possible.length()) possible.getJSONArray(i).put(4, if (i % 2 == 0) "route" else "rejected")
        val walk = SelectedWalk.read(f)
        assertTrue(walk.fixes.isEmpty())
        assertTrue(walk.replay(walk.captured).isEmpty())
        assertEquals(96, walk.recordedPoints)
    }

    @Test fun replacingOneOfSeveralOutlinesRequiresExplicitIndexAndKeepsTheOthers() {
        val f = passingWalk()
        f.getJSONArray("boundaries").put(footprint(36.00085))
        val walk = SelectedWalk.read(f)
        assertThrows(IllegalStateException::class.java) { walk.corrected(footprint(36.0003), null) }
        val corrected = walk.corrected(footprint(36.0003), 2)
        assertSame(walk.captured[0], corrected[0])
        assertNotEquals(walk.captured[1], corrected[1])
    }
}
