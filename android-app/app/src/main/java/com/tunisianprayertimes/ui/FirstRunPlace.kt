package com.tunisianprayertimes.ui

import android.content.Context
import com.tunisianprayertimes.FirstRunPlaceChoice
import com.tunisianprayertimes.GouvernoratRepository
import com.tunisianprayertimes.LocalityRepository
import com.tunisianprayertimes.PlaceCatalogue
import com.tunisianprayertimes.PlaceResolution
import com.tunisianprayertimes.withAvailablePrayerSource
import java.io.Serializable

/** Keep only the selected catalogue keys in saved instance state. */
internal sealed interface FirstRunPlace : Serializable {
    val name: String?
    suspend fun resolve(context: Context): FirstRunPlaceChoice?

    data class Local(val id: String, val reference: String?, override val name: String) : FirstRunPlace {
        override suspend fun resolve(context: Context): FirstRunPlaceChoice? {
            val row = LocalityRepository.manualSelection(context, id, reference) ?: return null
            val sources = GouvernoratRepository.loadAllDelegations(context)
            return withAvailablePrayerSource(row, sources)?.let(FirstRunPlaceChoice::Local)
        }
    }

    data class City(val id: Long, override val name: String) : FirstRunPlace {
        override suspend fun resolve(context: Context): FirstRunPlaceChoice? {
            val row = PlaceCatalogue.get(context).byId(id)?.takeIf { it.listed } ?: return null
            return FirstRunPlaceChoice.Abroad(PlaceResolution.placeFromCatalogue(context, row), name, fromGps = false)
        }
    }
}
