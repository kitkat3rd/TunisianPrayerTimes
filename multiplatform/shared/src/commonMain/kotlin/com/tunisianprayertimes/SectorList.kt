package com.tunisianprayertimes

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sqrt
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * The sectors (العمادات) the phone app's place picker offers, names only: `sectors.json`, which the build makes
 * from the phone app's own place files (build-logic GenerateSectorList). The TV and the admin app read it, so a
 * mosque in «مقرين الرياض» is found and named as in the phone app. Its prayer times stay its delegation's.
 */
class SectorList(val sectors: List<Sector>) {
    data class Sector(
        val id: String,
        val name: String,
        val delegationId: Int,
        val lat: Double,
        val lng: Double,
        val aliases: List<String> = emptyList(),
    )

    private val byId = sectors.associateBy { it.id }
    private val byDelegation = sectors.groupBy { it.delegationId }

    fun sector(id: String): Sector? = byId[id]

    /** The delegation's sectors by name. */
    fun inDelegation(delegationId: Int): List<Sector> = byDelegation[delegationId].orEmpty()

    /** The delegation's sector whose centre is nearest to the point: a proposal, for the admin to confirm. */
    fun nearest(delegationId: Int, lat: Double, lng: Double): Sector? = inDelegation(delegationId).minByOrNull { sector ->
        val dx = (sector.lng - lng) * cos(lat * PI / 180)
        val dy = sector.lat - lat
        sqrt(dx * dx + dy * dy)
    }

    companion object {
        val EMPTY = SectorList(emptyList())

        fun parse(text: String): SectorList {
            val root = Json.parseToJsonElement(text).jsonObject
            require(root["schemaVersion"]?.jsonPrimitive?.intOrNull == 1)
            return SectorList(root.getValue("sectors").jsonArray.mapNotNull { element ->
                val row = element as? JsonObject ?: return@mapNotNull null
                fun text(key: String) = (row[key] as? JsonPrimitive)?.contentOrNull
                Sector(
                    id = text("id") ?: return@mapNotNull null,
                    name = text("name") ?: return@mapNotNull null,
                    delegationId = (row["delegation"] as? JsonPrimitive)?.intOrNull ?: return@mapNotNull null,
                    lat = (row["lat"] as? JsonPrimitive)?.doubleOrNull ?: return@mapNotNull null,
                    lng = (row["lng"] as? JsonPrimitive)?.doubleOrNull ?: return@mapNotNull null,
                    aliases = (row["aliases"]?.jsonArray ?: emptyList()).mapNotNull { (it as? JsonPrimitive)?.contentOrNull },
                )
            })
        }
    }
}
