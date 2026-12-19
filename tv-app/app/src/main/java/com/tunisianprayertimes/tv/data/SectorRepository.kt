package com.tunisianprayertimes.tv.data

import android.content.Context
import android.util.Log
import com.tunisianprayertimes.SectorList

/** The phone app's sectors (العمادات), from the asset the build makes (build-logic GenerateSectorList). */
object SectorRepository {
    @Volatile private var cached: SectorList? = null

    fun load(context: Context): SectorList = cached ?: synchronized(this) {
        cached ?: runCatching {
            SectorList.parse(context.assets.open("sectors.json").bufferedReader().use { it.readText() })
        }.getOrElse {
            Log.w("SectorRepository", "sectors.json", it)
            SectorList.EMPTY
        }.also { cached = it }
    }
}
