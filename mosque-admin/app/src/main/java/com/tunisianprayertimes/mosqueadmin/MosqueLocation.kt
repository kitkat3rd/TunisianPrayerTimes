package com.tunisianprayertimes.mosqueadmin

import com.tunisianprayertimes.SectorList
import com.tunisianprayertimes.haversineKm
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

internal data class MapPoint(val longitude: Double, val latitude: Double) {
    val valid: Boolean get() = latitude in -90.0..90.0 && longitude in -180.0..180.0
    fun distanceTo(other: MapPoint): Double = 1000 * haversineKm(latitude, longitude, other.latitude, other.longitude)
}

internal data class PhoneFix(val point: MapPoint, val accuracyMetres: Double?, val recent: Boolean = false)
/** A delegation the TV offers, with the sector ids it knows (none on a TV made before sectors). */
internal data class PrayerPlace(val id: Int, val name: String, val governorate: String, val sectorIds: Set<String> = emptySet())
internal data class NearbyMosque(val name: String, val distanceMetres: Int)
internal data class MosqueLocationReport(val name: String, val point: MapPoint)

internal data class LocationSuggestion(
    val place: PrayerPlace,
    val nearby: List<NearbyMosque>,
    val proposedName: String,
    val canApplyAutomatically: Boolean,
    val setupPoint: MapPoint? = null,
    /** The sector (العمادة) nearest to the phone, when the TV knows sectors: it names the place, the times stay the delegation's. */
    val sector: SectorList.Sector? = null,
    /** The named mosques the admin picks from, nearest first. */
    val choices: List<NearbyMosque> = emptyList(),
    /** True when [choices] are measured from the phone, which stands at the mosque: their distances mean something. */
    val fromPhone: Boolean = false,
) {
    /** The place as the admin reads it: the sector when there is one, then the delegation and the governorate. */
    val placeLine: String get() = listOfNotNull(sector?.name, place.name, place.governorate).joinToString(" · ")

    fun report(name: String): MosqueLocationReport? {
        val trimmed = name.trim()
        if (trimmed.length !in 2..MOSQUE_NAME_MAX || trimmed.any(Char::isISOControl)) return null
        return setupPoint?.let { MosqueLocationReport(trimmed, it) }
    }
}

internal const val MOSQUE_NAME_MAX = 60

internal fun prayerPlaces(text: String): Map<Int, PrayerPlace> =
    Json.parseToJsonElement(text).jsonArray.flatMap { governorate ->
        val fields = governorate.jsonObject
        val governorateName = fields.getValue("name").jsonPrimitive.content
        fields.getValue("delegations").jsonArray.map { delegation ->
            val place = delegation.jsonObject
            PrayerPlace(
                place.getValue("id").jsonPrimitive.int, place.getValue("name").jsonPrimitive.content, governorateName,
                (place["sectors"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonObject)?.get("id")?.jsonPrimitive?.contentOrNull }.toSet(),
            )
        }
    }.associateBy(PrayerPlace::id)

internal class MosqueLocation(
    countryJson: String,
    mosquesJson: String,
    centresJson: String,
    private val sectors: SectorList = SectorList.EMPTY,
) {
    private val country = Json.parseToJsonElement(countryJson).jsonObject.getValue("polygons").jsonArray.map { polygon ->
        polygon.jsonArray.map { ring ->
            ring.jsonArray.map { coordinate ->
                val pair = coordinate.jsonArray
                MapPoint(pair[0].jsonPrimitive.double, pair[1].jsonPrimitive.double)
            }
        }
    }
    private val centres = Json.parseToJsonElement(centresJson).jsonObject.getValue("gouvernorats").jsonArray.flatMap { governorate ->
        governorate.jsonObject.getValue("delegations").jsonArray.mapNotNull { item ->
            val place = item.jsonObject
            val longitude = place["lng"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            val latitude = place["lat"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            val point = MapPoint(longitude, latitude)
            if (!point.valid || longitude == 0.0 || latitude == 0.0) return@mapNotNull null
            place.getValue("id").jsonPrimitive.int to point
        }
    }.toMap()
    private val mosques = Json.parseToJsonElement(mosquesJson).jsonArray.mapNotNull { item ->
        val fields = item.jsonArray
        val name = fields[0].jsonPrimitive.content.trim()
            .takeIf { it.length in 2..MOSQUE_NAME_MAX && it.lowercase() !in GENERIC_NAMES }.orEmpty()
        val point = MapPoint(fields[1].jsonPrimitive.double, fields[2].jsonPrimitive.double)
        if (!point.valid) return@mapNotNull null
        CatalogueMosque(name, point, fields.getOrNull(3)?.jsonPrimitive?.content?.takeIf { PUBLIC_REFERENCE.matches(it) })
    }

    fun suggest(fix: PhoneFix, places: Map<Int, PrayerPlace>): LocationSuggestion? {
        val point = fix.point
        if (!point.valid || country.none { rings ->
                rings.isNotEmpty() && insideRing(point, rings.first()) && rings.drop(1).none { insideRing(point, it) }
            }
        ) return null
        // Match the Android app's GPS prayer-place rule using the delegations offered by this TV.
        val accuracy = fix.accuracyMetres?.takeIf { it.isFinite() && it > 0 } ?: Double.POSITIVE_INFINITY
        val rankedPlaces = centres.asSequence().filter { it.key in places }
            .map { (id, centre) -> id to point.distanceTo(centre) }
            .sortedWith(compareBy<Pair<Int, Double>> { it.second }.thenBy { it.first })
            .take(2).toList()
        val (placeId, distance) = rankedPlaces.firstOrNull() ?: return null
        val nextPlaceDistance = rankedPlaces.getOrNull(1)?.second ?: Double.POSITIVE_INFINITY
        // The nearest centre should stay nearest throughout the phone's reported uncertainty.
        val canApplyAutomatically = accuracy.isFinite() && nextPlaceDistance - distance > 2 * accuracy
        val matches = if (accuracy > 150) emptyList() else mosques.asSequence()
            .map { mosque -> mosque to point.distanceTo(mosque.point) }
            .filter { it.second <= 500 }
            .sortedBy { it.second }
            .toList()
        val nearby = matches.filter { it.first.name.isNotEmpty() }.groupBy { it.first.name.lowercase() }.values.take(4).map { group ->
            val (mosque, distance) = group.first()
            NearbyMosque(mosque.name, distance.toInt())
        }
        val nearest = nearby.firstOrNull()
        val second = nearby.getOrNull(1)
        val nextDistance = matches.getOrNull(1)?.second ?: Double.POSITIVE_INFINITY
        val observed = matches.firstOrNull()?.takeIf { (_, distance) ->
            fix.recent && accuracy <= 50 && distance <= max(30.0, accuracy) && nextDistance - distance >= max(accuracy, 20.0)
        }?.first
        val proposed = nearest?.takeUnless { observed?.publicReference != null && observed.name.isEmpty() }?.takeIf {
            it.distanceMetres <= 200 && (second == null || second.distanceMetres - it.distanceMetres >= max(accuracy, 20.0))
        }?.name.orEmpty()
        val place = places.getValue(placeId)
        // Only a sector this TV knows: an older TV would refuse the whole change.
        val sector = sectors.nearest(placeId, point.latitude, point.longitude)?.takeIf { it.id in place.sectorIds }
        // At the mosque the phone itself is the best centre; from afar, the sector's or the delegation's.
        val fromPhone = accuracy <= 150
        val choices = if (fromPhone) mosquesAround(point, PHONE_RADIUS) else mosquesOf(placeId, sector?.id)
        return LocationSuggestion(place, nearby, proposed, canApplyAutomatically, point.takeIf { fix.recent && accuracy <= 50 }, sector,
            choices, fromPhone)
    }

    /** The place chosen by hand: its mosques around its sector, else around its delegation's centre. */
    fun forPlace(place: PrayerPlace, sectorId: String?): LocationSuggestion {
        val sector = sectorId?.let(sectors::sector)?.takeIf { it.delegationId == place.id }
        return LocationSuggestion(place, emptyList(), "", false, sector = sector, choices = mosquesOf(place.id, sector?.id))
    }

    private fun mosquesOf(placeId: Int, sectorId: String?): List<NearbyMosque> {
        val centre = sectorId?.let(sectors::sector)?.let { MapPoint(it.lng, it.lat) } ?: centres[placeId] ?: return emptyList()
        return mosquesAround(centre, PLACE_RADIUS)
    }

    /** Named mosques within [radius] metres of [point], nearest first, one per name. */
    private fun mosquesAround(point: MapPoint, radius: Double): List<NearbyMosque> = mosques.asSequence()
        .filter { it.name.isNotEmpty() }
        .map { it to point.distanceTo(it.point) }
        .filter { it.second <= radius }
        .sortedBy { it.second }
        .distinctBy { it.first.name.lowercase() }
        .take(CHOICES)
        .map { (mosque, distance) -> NearbyMosque(mosque.name, distance.toInt()) }
        .toList()

    private data class CatalogueMosque(val name: String, val point: MapPoint, val publicReference: String?)

    companion object {
        private val GENERIC_NAMES = setOf("مسجد", "جامع", "mosquée", "mosquee", "mosque")
        private val PUBLIC_REFERENCE = Regex("osm/(node|way|relation)/[1-9][0-9]{0,15}")
        private const val EDGE_TOLERANCE = 1e-10
        private const val PHONE_RADIUS = 1500.0
        private const val PLACE_RADIUS = 2500.0
        private const val CHOICES = 6

        /** GeoJSON rings use longitude followed by latitude. A polygon can have interior holes. */
        private fun insideRing(point: MapPoint, ring: List<MapPoint>): Boolean {
            if (ring.size < 3) return false
            var inside = false
            var previous = ring.last()
            for (next in ring) {
                val dx = next.longitude - previous.longitude
                val dy = next.latitude - previous.latitude
                val cross = (point.longitude - previous.longitude) * dy - (point.latitude - previous.latitude) * dx
                if (point.longitude in minOf(previous.longitude, next.longitude) - EDGE_TOLERANCE..maxOf(previous.longitude, next.longitude) + EDGE_TOLERANCE &&
                    point.latitude in minOf(previous.latitude, next.latitude) - EDGE_TOLERANCE..maxOf(previous.latitude, next.latitude) + EDGE_TOLERANCE &&
                    abs(cross) <= EDGE_TOLERANCE * hypot(dx, dy)
                ) return true
                if ((previous.latitude > point.latitude) != (next.latitude > point.latitude)) {
                    val crossing = dx * (point.latitude - previous.latitude) / dy + previous.longitude
                    if (point.longitude < crossing) inside = !inside
                }
                previous = next
            }
            return inside
        }
    }
}

/** What the TV's settings get for the suggested place: the delegation, and the sector when one was found. */
internal fun LocationSuggestion.placeFields(): Map<String, Any> = buildMap {
    put("delegation", place.id)
    sector?.let { put("sector", it.id) }
}
