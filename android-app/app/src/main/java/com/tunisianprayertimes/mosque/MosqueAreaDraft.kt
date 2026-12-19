package com.tunisianprayertimes.mosque

import com.tunisianprayertimes.mosque.presence.GeoPoint
import com.tunisianprayertimes.mosque.presence.SilencePolygon
import java.util.UUID

internal enum class BoundaryEditMode { VIEW, DRAW, ADJUST }

internal data class AreaDraft(
    val id: String?,
    val name: String,
    val coordinates: String,
    val enabled: Boolean = true,
    val key: String = UUID.randomUUID().toString(),
    val mode: BoundaryEditMode = BoundaryEditMode.VIEW,
    val fixedPolygons: List<SilencePolygon> = emptyList(),
    val catalogueBase: String? = null,
) {
    // Older empty and partially drawn drafts can have VIEW persisted as their mode.
    fun forEditing(): AreaDraft =
        if (mode == BoundaryEditMode.VIEW && fixedPolygons.isEmpty() &&
            coordinates.lineSequence().count { it.isNotBlank() } < 3) copy(mode = BoundaryEditMode.DRAW)
        else this

    fun withPolygons(polygons: List<SilencePolygon>): AreaDraft {
        val exterior = polygons.singleOrNull()?.takeIf { it.holes.isEmpty() }?.exterior
        return copy(mode = if (polygons.isEmpty()) BoundaryEditMode.DRAW else BoundaryEditMode.VIEW,
            coordinates = exterior?.let(::coordinateText).orEmpty(),
            fixedPolygons = if (exterior == null) polygons else emptyList())
    }
}

internal fun coordinateText(points: List<GeoPoint>) =
    points.openOutline().joinToString("\n") { "${it.latitude}, ${it.longitude}" }

internal fun List<GeoPoint>.openOutline() = if (size > 1 && first() == last()) dropLast(1) else this

internal fun insertBoundaryVertex(points: List<GeoPoint>, edge: Int, fraction: Double): List<GeoPoint>? {
    if (fraction <= 0.0 || fraction >= 1.0) return null
    val a = points[edge]
    val b = points[(edge + 1) % points.size]
    val point = GeoPoint(
        a.latitude + fraction * (b.latitude - a.latitude),
        a.longitude + fraction * (b.longitude - a.longitude),
    )
    if (point == a || point == b) return null
    return points.toMutableList().apply { add(edge + 1, point) }
}
