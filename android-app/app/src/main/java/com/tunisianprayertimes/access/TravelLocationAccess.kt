package com.tunisianprayertimes.access

import android.content.Context
import android.location.LocationManager
import androidx.core.location.LocationManagerCompat
import com.tunisianprayertimes.DelegationLocator

internal enum class TravelLocationAccess {
    ForegroundPermission, DeviceLocation, BackgroundPermission, Ready,
}

internal fun travelLocationAccess(context: Context): TravelLocationAccess = when {
    !DelegationLocator.hasLocationPermission(context) -> TravelLocationAccess.ForegroundPermission
    !LocationManagerCompat.isLocationEnabled(context.getSystemService(LocationManager::class.java)) ->
        TravelLocationAccess.DeviceLocation
    !DelegationLocator.hasBackgroundLocationPermission(context) -> TravelLocationAccess.BackgroundPermission
    else -> TravelLocationAccess.Ready
}
