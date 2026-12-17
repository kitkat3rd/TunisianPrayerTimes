package com.tunisianprayertimes.mosque

import android.content.Context
import android.util.Log
import com.tunisianprayertimes.BuildConfig
import com.tunisianprayertimes.mosque.presence.GeoPoint
import com.tunisianprayertimes.mosque.presence.SilenceArea
import com.tunisianprayertimes.mosque.presence.SilencePolygon
import java.nio.ByteBuffer
import kotlin.math.floor

/** The app's mosque catalogue: one generated file with the names and the outline of every mosque
 * (scripts/mosques/build_detection_index.py gives the layout). The detector decodes only the outlines
 * in cells touched by a valid reading. A personal copy (even disabled) overrides its public ID. */
internal class MosqueCoverage(bytes: ByteArray) {
    private val source = ByteBuffer.wrap(bytes).asReadOnlyBuffer()
    private val revision: Long
    private val entries = ArrayList<Entry>()
    private val byId = HashMap<String, Entry>()
    private val cells = HashMap<Int, MutableList<Entry>>()
    val size get() = entries.size

    private inner class Entry(val key: String, val names: Int, val namesLength: Int, val outline: Int, val point: GeoPoint) {
        val areaId = PREFIX + key
        val area by lazy {
            val data = source.duplicate().apply { position(outline) }
            var latitude = 0L
            var longitude = 0L
            val polygons = List(data.count()) {
                val rings = List(data.count()) {
                    List(data.count()) {
                        latitude += data.step()
                        longitude += data.step()
                        GeoPoint(latitude / UNIT, longitude / UNIT)
                    }
                }
                SilencePolygon(rings.first(), rings.drop(1))
            }
            SilenceArea(areaId, revision, polygons)
        }
    }

    private fun cell(value: Double) = floor(value * 200).toInt()
    private fun key(lat: Int, lon: Int) = lat * 100_000 + lon

    init {
        require(source.int == 0x54505433) // TPT3
        val digest = source.long
        require(digest.toULong() == BuildConfig.MOSQUE_CATALOG_VERSION.toULong(16))
        revision = digest ushr 1
        val count = source.int
        require(count > 0)
        repeat(count) {
            val id = ByteArray(source.count()).also { source.get(it) }.decodeToString()
            val namesLength = source.count()
            val names = source.position()
            source.position(names + namesLength)
            val outlineLength = source.count()
            val outline = source.position()
            // One pass over the corners gives the bounds. No point is kept until the mosque is asked for.
            var latitude = 0L
            var longitude = 0L
            var south = Long.MAX_VALUE
            var north = Long.MIN_VALUE
            var west = Long.MAX_VALUE
            var east = Long.MIN_VALUE
            repeat(source.count()) {
                repeat(source.count()) {
                    repeat(source.count()) {
                        latitude += source.step()
                        longitude += source.step()
                        south = minOf(south, latitude)
                        north = maxOf(north, latitude)
                        west = minOf(west, longitude)
                        east = maxOf(east, longitude)
                    }
                }
            }
            require(south <= north && source.position() == outline + outlineLength)
            val entry = Entry(id, names, namesLength, outline, GeoPoint((south + north) / 2 / UNIT, (west + east) / 2 / UNIT))
            entries.add(entry)
            require(byId.put(entry.areaId, entry) == null)
            // Expand by a cell in every direction (over 430 m in Tunisia). This includes
            // the entire approach, not just the building's centre.
            for (lat in cell(south / UNIT) - 1..cell(north / UNIT) + 1) {
                for (lon in cell(west / UNIT) - 1..cell(east / UNIT) + 1) {
                    cells.getOrPut(key(lat, lon)) { mutableListOf() }.add(entry)
                }
            }
        }
        check(!source.hasRemaining())
    }

    fun area(id: String): SilenceArea? = byId[id]?.area

    fun nearby(point: GeoPoint, excluded: Set<String>): List<SilenceArea> =
        cells[key(cell(point.latitude), cell(point.longitude))].orEmpty()
            .mapNotNull { if (it.areaId in excluded) null else it.area }

    /** Every mosque with its names, for the screens that list or search the catalogue. */
    fun mosques(): List<Mosque> = entries.map { entry ->
        val lines = ByteArray(entry.namesLength).also { source.duplicate().apply { position(entry.names) }.get(it) }
            .decodeToString().split('\n')
        Mosque(entry.key, lines.drop(1), lines[0].ifEmpty { null }, entry.point, lazy { entry.area.polygons })
    }

    companion object {
        const val ASSET = "mosques/catalogue.bin"
        private const val PREFIX = "catalogue:"
        /** Steps of the file in one degree; a step is about 1 cm. */
        private const val UNIT = 1e7
        @Volatile private var cached: MosqueCoverage? = null

        fun load(context: Context): MosqueCoverage? = cached ?: synchronized(this) {
            cached ?: try {
                context.applicationContext.assets.open(ASSET).use { MosqueCoverage(it.readBytes()) }
                    .also { cached = it }
            } catch (failure: Exception) {
                Log.e("MosqueCoverage", "Could not read the offline mosque catalogue", failure)
                null
            }
        }

        private fun ByteBuffer.varint(): Long {
            var value = 0L
            var shift = 0
            while (true) {
                val byte = get().toLong()
                value = value or ((byte and 0x7F) shl shift)
                if (byte >= 0) return value
                shift += 7
                require(shift < 64)
            }
        }

        private fun ByteBuffer.count(): Int = varint().also { require(it in 0..Int.MAX_VALUE) }.toInt()

        /** A zigzag step: the sign is in the lowest bit. */
        private fun ByteBuffer.step(): Long = varint().let { (it ushr 1) xor -(it and 1) }
    }
}

internal fun SilenceAreaRead.containsVisit(context: Context, checkpoint: MosqueVisitCheckpoint): Boolean {
    val personal = areas.firstOrNull { it.geometry.id == checkpoint.areaId }?.geometry
    val area = personal ?: MosqueCoverage.load(context)?.area(checkpoint.areaId) ?: return false
    return available && checkpoint.matches(area)
}
