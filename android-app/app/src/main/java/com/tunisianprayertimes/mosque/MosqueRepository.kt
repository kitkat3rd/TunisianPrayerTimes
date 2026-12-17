package com.tunisianprayertimes.mosque

import android.content.Context
import com.tunisianprayertimes.mosque.presence.GeoPoint
import com.tunisianprayertimes.mosque.presence.SilencePolygon

/** One mosque of the catalogue. Every mosque in the app has a reviewed outline. */
class Mosque internal constructor(
    val id: String,
    /** The Arabic name first, then the other spellings that the search accepts. */
    internal val names: List<String>,
    /** Town or commune, when the catalogue gives one. */
    internal val locality: String?,
    /** A point of the outline (the middle of its bounds): for distances and for where a map opens. */
    internal val point: GeoPoint,
    outline: Lazy<List<SilencePolygon>>,
) {
    /** The outline, read from the catalogue file on first use. */
    internal val polygons: List<SilencePolygon> by outline
}

class MosqueCatalog internal constructor(val mosques: List<Mosque>)

/** Offline data only; this object neither requests location nor changes phone audio. */
object MosqueRepository {
    @Volatile private var cachedCatalog: MosqueCatalog? = null

    /** First load reads the catalogue file; call from a worker/IO dispatcher. */
    fun load(context: Context): MosqueCatalog = cachedCatalog ?: synchronized(this) {
        cachedCatalog ?: MosqueCatalog(checkNotNull(MosqueCoverage.load(context)).mosques())
            .also { cachedCatalog = it }
    }
}
