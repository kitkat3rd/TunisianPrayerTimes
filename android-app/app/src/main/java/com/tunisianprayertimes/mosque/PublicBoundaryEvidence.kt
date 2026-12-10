package com.tunisianprayertimes.mosque

import android.content.Context
import com.tunisianprayertimes.mosque.presence.GeoPoint
import com.tunisianprayertimes.mosque.presence.SilenceArea
import com.tunisianprayertimes.mosque.presence.SilencePolygon
import com.tunisianprayertimes.mosque.presence.project
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.security.MessageDigest
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.floor
import kotlin.math.hypot

internal data class PublicBoundaryReference(val catalogueId: String, val revision: String)
internal data class BoundaryPosition(val sector: String, val position: String, val accuracy: String)
internal data class BoundaryCandidate(val area: SilenceArea? = null, val ambiguous: Boolean = false)

/** An edited local copy retains its catalogue prefix. Compare the geometry actually used by the detector. */
internal object PublicBoundaryEvidence {
    private const val PREFIX = "catalogue:"
    private val sectors = listOf("n", "ne", "e", "se", "s", "sw", "w", "nw")

    fun reference(area: SilenceArea, publicMosque: Mosque?): PublicBoundaryReference? {
        if (!area.enabled || area.requireStrongerEvidence || publicMosque == null || area.id != PREFIX + publicMosque.id)
            return null
        val approved = publicMosque.approvedPolygons()
        if (approved.isEmpty() || approved != area.polygons) return null
        return PublicBoundaryReference(publicMosque.id, revision(approved))
    }

    /** Lazy proofs are resolved by reporting workers, keeping catalogue parsing off the detector callback. */
    fun proof(context: Context, area: SilenceArea): Lazy<PublicBoundaryReference?>? {
        if (!area.enabled || area.requireStrongerEvidence || !area.id.startsWith(PREFIX)) return null
        val app = context.applicationContext
        val publicId = area.id.removePrefix(PREFIX)
        return lazy {
            runCatching { reference(area, MosqueRepository.load(app).mosques.firstOrNull { it.id == publicId }) }
                .getOrNull()
        }
    }

    // Hash the approved GeoJSON order after approvedPolygons() removes closure and consecutive duplicates.
    // Explicit ring/part lengths distinguish holes and parts. DataOutputStream uses big-endian IEEE doubles.
    private fun revision(polygons: List<SilencePolygon>): String {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { output ->
            output.writeInt(polygons.size)
            for (polygon in polygons) {
                val rings = listOf(polygon.exterior) + polygon.holes
                output.writeInt(rings.size)
                for (ring in rings) {
                    output.writeInt(ring.size)
                    for (point in ring) {
                        output.writeDouble(point.longitude)
                        output.writeDouble(point.latitude)
                    }
                }
            }
        }
        return MessageDigest.getInstance("SHA-256").digest(bytes.toByteArray()).take(8)
            .joinToString("") { "%02x".format(it) }
    }

    private fun signedDistance(polygon: SilencePolygon, point: GeoPoint): Double {
        val edge = polygon.boundaryDistance(point)
        return if (polygon.contains(point)) -edge else edge
    }

    /** Includes private/edited competitors when deciding ambiguity. The returned shape still needs proof. */
    fun candidate(areas: List<SilenceArea>, fix: GeoPoint, accuracy: Double?, owner: String?): BoundaryCandidate {
        if (!fix.isValid() || accuracy == null || !accuracy.isFinite() || accuracy <= 0.0) return BoundaryCandidate()
        if (owner == null && accuracy > 30.0) return BoundaryCandidate()
        val reach = if (owner == null) maxOf(30.0, accuracy) else accuracy
        var candidate: SilenceArea? = null
        for (area in areas) {
            if (!area.enabled) continue
            val matches = area.id == owner || area.polygons.any { signedDistance(it, fix) <= reach }
            if (!matches) continue
            if (candidate != null) return BoundaryCandidate(ambiguous = true)
            candidate = area
        }
        return BoundaryCandidate(candidate?.takeIf { owner == null || it.id == owner })
    }

    /** Compass side of the nearest component, with uncertain bearings explicitly unknown. */
    fun at(area: SilenceArea, point: GeoPoint, accuracy: Double?): BoundaryPosition {
        if (accuracy == null || !accuracy.isFinite() || accuracy <= 0.0 || !point.isValid())
            return BoundaryPosition("unknown", "unknown", "unknown")
        val distances = area.polygons.map { signedDistance(it, point) }
        val component = distances.indices.minBy { distances[it] }
        val distance = distances[component]
        val position = when {
            abs(distance) <= accuracy -> "edge"
            distance < 0 -> "inside"
            else -> "outside"
        }
        val accuracyBand = when {
            accuracy <= 10 -> "le10"
            accuracy <= 30 -> "le30"
            else -> "gt30"
        }
        val ring = area.polygons[component].exterior
        val center = GeoPoint((ring.minOf { it.latitude } + ring.maxOf { it.latitude }) / 2,
            (ring.minOf { it.longitude } + ring.maxOf { it.longitude }) / 2)
        val (east, north) = project(point, center)
        val radius = hypot(east, north)
        var sector = "unknown"
        if (radius > accuracy && distances.indices.none { it != component && distances[it] - distance <= 2 * accuracy }) {
            val angle = (atan2(east, north) + 2 * PI) % (2 * PI)
            val octant = PI / 4
            val index = floor(angle / octant + 0.5).toInt()
            val margin = octant / 2 - abs(angle - index * octant)
            if (asin(accuracy / radius) < margin) sector = sectors[index % sectors.size]
        }
        return BoundaryPosition(sector, position, accuracyBand)
    }
}
