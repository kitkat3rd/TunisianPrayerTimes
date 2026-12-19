package com.tunisianprayertimes.mosque

import android.app.Application
import android.location.Location
import android.os.SystemClock
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import com.tunisianprayertimes.mosque.presence.*
import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class MosqueCoverageTest {
    /** The app's file against the review record that it is made from: read here with JSON, not with the app's reader. */
    @Test fun theCatalogueFileHasEveryApprovedMosqueOfTheReviewRecordAndNoOther() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val coverage = requireNotNull(MosqueCoverage.load(app))
        val mosques = MosqueRepository.load(app).mosques.associateBy { it.id }
        val record = JSONObject(File("src/main/assets/mosques/tunisia-mosques.geojson").readText()).getJSONArray("features")
        var approved = 0
        for (index in 0 until record.length()) {
            val feature = record.getJSONObject(index)
            val key = feature.getString("id")
            val id = "catalogue:$key"
            val properties = feature.getJSONObject("properties")
            if (properties.opt("automaticSilencingEligible") != true) {
                assertNull(key, mosques[key])
                assertNull(key, coverage.area(id))
                continue
            }
            approved++
            val mosque = requireNotNull(mosques[key]) { key }
            val area = requireNotNull(coverage.area(id)) { key }
            assertEquals(key, area.polygons, mosque.polygons)
            // The file rounds a corner to 1e-7 degree: every corner stays within 1 cm, in both directions.
            val geometry = feature.getJSONObject("geometry")
            val parts = geometry.getJSONArray("coordinates").let { if (geometry.getString("type") == "Polygon") JSONArray().put(it) else it }
            assertEquals(key, parts.length(), area.polygons.size)
            for (part in 0 until parts.length()) {
                val rings = parts.getJSONArray(part)
                val polygon = area.polygons[part]
                val read = listOf(polygon.exterior) + polygon.holes
                assertEquals(key, rings.length(), read.size)
                for (ring in 0 until rings.length()) {
                    val corners = rings.getJSONArray(ring)
                    val expected = List(corners.length()) { GeoPoint(corners.getJSONArray(it).getDouble(1), corners.getJSONArray(it).getDouble(0)) }
                    assertTrue(key, expected.all { corner -> read[ring].any { it.distanceFrom(corner) < 0.01 } })
                    assertTrue(key, read[ring].all { corner -> expected.any { it.distanceFrom(corner) < 0.01 } })
                }
                val point = polygon.exterior.first()
                assertTrue(key, area in coverage.nearby(point, emptySet()))
                assertFalse(key, area in coverage.nearby(point, setOf(id)))
                assertTrue(key, mosque.point.distanceFrom(point) < 2_000)
            }
            // Every name of the record is still a spelling of the mosque, and the name shown is Arabic.
            val names = listOf("nameAr", "name", "nameFr").mapNotNull { name -> properties.optString(name).takeIf { !properties.isNull(name) } } +
                (properties.optJSONArray("searchAliases")?.let { aliases -> List(aliases.length()) { aliases.getString(it) } }.orEmpty())
            // The record gives a mosque with no name its identifier in brackets; the app does not show it.
            for (name in names.map { it.trim().removeSuffix("($key)").trim().split(Regex("\\s+")).joinToString(" ") }) {
                if (name.isNotEmpty()) assertTrue("$key $name", name in mosque.names)
            }
            val shown = mosque.displayName()
            if (names.isNotEmpty()) assertTrue(key, shown.any { it in 'ء'..'ي' })
            assertTrue("$key $shown", shown.none { it in 'a'..'z' || it in 'A'..'Z' })
        }
        assertEquals(approved, coverage.size)
        assertEquals(approved, mosques.size)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class, shadows = [AvailablePlayServices::class],
    instrumentedPackages = ["com.google.android.gms.common"])
class NationwideMosqueVisitTest : MosqueGraceFixture() {
    private val point = GeoPoint(36.85913452, 10.32871640)
    private val id = "catalogue:TN00074"

    private fun reading(seconds: Long, where: GeoPoint = point) {
        at(seconds)
        val active = requireNotNull(plan())
        AdaptiveMosqueMonitor.accepted(context, token, active.generation)
        val location = Location("gps").apply {
            latitude = where.latitude
            longitude = where.longitude
            accuracy = 4f
            elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
            time = wall.toEpochMilli()
        }
        MosqueSilenceMonitor.onLocation(context, token, location, active.generation)
    }

    @Test fun publicVisitNeedsNoPersonalDataAndSurvivesProcessRecovery() {
        Settings.Global.putInt(context.contentResolver, Settings.Global.BOOT_COUNT, 7)
        PrivateSilenceAreaStore.delete(context, "hall")
        assertTrue(MosqueReadiness.ready(context))
        begin(secondsBeforeEnd = 180)
        reading(-180, GeoPoint(48.85, 2.35))
        assertFalse(requested())
        assertTrue(requireNotNull(plan()).areas.isEmpty())
        reading(-110)
        reading(-102)
        reading(-94)
        assertTrue(requested())
        assertEquals(PresenceState.VISIT_CONFIRMED, requireNotNull(plan()).state)
        assertTrue(requireNotNull(plan()).areas.any { it.id == id })
        val checkpoint = requireNotNull(MosqueVisitCheckpoint.load(context))
        assertEquals(id, checkpoint.areaId)
        assertTrue(PrivateSilenceAreaStore.read(context).areas.isEmpty())
        AdaptiveMosqueMonitor.stop(context, barrier = false)
        assertTrue(AdaptiveMosqueMonitor.recoverVisit(context, interrupted = false))
        token = requireNotNull(AdaptiveMosqueMonitor.reconcile(context, canStart = true)).token
        reading(-88)
        assertTrue(requested())
        assertEquals(PresenceState.VISIT_CONFIRMED, requireNotNull(plan()).state)
        reading(-78, GeoPoint(36.88, 10.31))
        reading(-68, GeoPoint(36.88, 10.31))
        reading(-58, GeoPoint(36.88, 10.31))
        reading(-48, GeoPoint(36.88, 10.31))
        assertFalse(requested())
    }

    @Test fun disabledPersonalOverrideCannotReenterThroughThePublicIndex() {
        val public = requireNotNull(MosqueCoverage.load(context)?.area(id))
        PrivateSilenceAreaStore.save(context, AreaDraft(id, "مسجد", "", enabled = false), public.polygons)
        begin()
        reading(-20)
        reading(-10)
        reading(-2)
        assertFalse(requested())
        assertFalse(requireNotNull(plan()).areas.any { it.id == id })
    }
}
