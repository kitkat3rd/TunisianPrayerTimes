package com.tunisianprayertimes.mosqueadmin

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

internal fun Context.hasSetupLocationPermission(): Boolean =
    hasPreciseLocationPermission() || checkSelfPermission(ACCESS_COARSE_LOCATION) == PERMISSION_GRANTED

private fun Context.hasPreciseLocationPermission(): Boolean = checkSelfPermission(ACCESS_FINE_LOCATION) == PERMISSION_GRANTED

private const val LOCATION_TIMEOUT_MS = 8_000L
private const val FRESH_FIX_MS = 30_000L
private const val MAX_FIX_AGE_MS = 5 * 60_000L
private const val GPS_GRACE_MS = 2_000L
private enum class LocationSource { GPS, PASSIVE, OTHER }

/** Match DelegationLocator's foreground locate flow. */
@SuppressLint("MissingPermission")
internal suspend fun readPhoneLocation(context: Context): PhoneFix? = coroutineScope {
    if (!context.hasSetupLocationPermission()) return@coroutineScope null
    val manager = context.getSystemService(LocationManager::class.java) ?: return@coroutineScope null
    val precise = context.hasPreciseLocationPermission()
    val providers = buildList {
        if (precise) add(LocationManager.GPS_PROVIDER)
        add(LocationManager.NETWORK_PROVIDER)
        add(LocationManager.PASSIVE_PROVIDER)
    }.filter { runCatching { manager.isProviderEnabled(it) }.getOrDefault(false) }
    val known = bestLocation(providers.mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() })
    val requests = mutableListOf(LocationSource.OTHER to async { currentFusedLocation(context, precise) })
    providers.forEach { provider ->
        val source = when (provider) {
            LocationManager.GPS_PROVIDER -> LocationSource.GPS
            LocationManager.PASSIVE_PROVIDER -> LocationSource.PASSIVE
            else -> LocationSource.OTHER
        }
        requests += source to async { currentProviderLocation(manager, provider) }
    }
    awaitPreciseEnough(requests, known)?.let { fix ->
        val age = SystemClock.elapsedRealtimeNanos() - fix.elapsedRealtimeNanos
        PhoneFix(MapPoint(fix.longitude, fix.latitude), fix.accuracy.toDouble().takeIf { fix.hasAccuracy() },
            recent = precise && fix.elapsedRealtimeNanos > 0 && age in 0..(FRESH_FIX_MS * 1_000_000L))
    }
}

private suspend fun awaitPreciseEnough(
    requests: List<Pair<LocationSource, Deferred<Location?>>>,
    known: Location?,
): Location? = coroutineScope {
    val pending = requests.toMutableList()
    var grace: Deferred<Unit>? = null
    var best = known
    var bestLive: Location? = null
    try {
        val early = withTimeoutOrNull(LOCATION_TIMEOUT_MS) {
            while (pending.isNotEmpty()) {
                val finished = select<Pair<Pair<LocationSource, Deferred<Location?>>, Location?>?> {
                    pending.forEach { request -> request.second.onAwait { request to it } }
                    grace?.onAwait { null }
                } ?: return@withTimeoutOrNull bestLive
                val (request, fix) = finished
                pending.remove(request)
                if (fix != null && fix.usable()) {
                    best = bestLocation(listOfNotNull(best, fix))
                    if (System.currentTimeMillis() - fix.time <= FRESH_FIX_MS) {
                        bestLive = bestLocation(listOfNotNull(bestLive, fix))
                        if (request.first == LocationSource.GPS || fix.reportedAccuracy() <= 30f) {
                            return@withTimeoutOrNull bestLive
                        }
                    }
                }
                if (grace == null && (bestLive?.reportedAccuracy() ?: Float.POSITIVE_INFINITY) <= 100f &&
                    pending.none { it.first == LocationSource.OTHER }
                ) grace = async { delay(GPS_GRACE_MS) }
            }
            null
        }
        early ?: best
    } finally {
        pending.forEach { it.second.cancel() }
        grace?.cancel()
    }
}

@SuppressLint("MissingPermission")
private suspend fun currentFusedLocation(context: Context, precise: Boolean): Location? {
    val token = CancellationTokenSource()
    val request = CurrentLocationRequest.Builder()
        .setPriority(if (precise) Priority.PRIORITY_HIGH_ACCURACY else Priority.PRIORITY_BALANCED_POWER_ACCURACY)
        .setMaxUpdateAgeMillis(FRESH_FIX_MS)
        .setDurationMillis(LOCATION_TIMEOUT_MS)
        .build()
    return try {
        withTimeoutOrNull(LOCATION_TIMEOUT_MS) {
            suspendCancellableCoroutine { result ->
                val task = runCatching {
                    LocationServices.getFusedLocationProviderClient(context).getCurrentLocation(request, token.token)
                }.getOrNull()
                if (task == null) {
                    result.resume(null)
                } else {
                    task.addOnSuccessListener { if (result.isActive) result.resume(it) }
                        .addOnFailureListener { if (result.isActive) result.resume(null) }
                }
            }
        }
    } finally {
        token.cancel()
    }
}

@SuppressLint("MissingPermission")
private suspend fun currentProviderLocation(manager: LocationManager, provider: String): Location? =
    withTimeoutOrNull(LOCATION_TIMEOUT_MS) {
        suspendCancellableCoroutine { result ->
            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    if (!location.usable()) return
                    runCatching { manager.removeUpdates(this) }
                    if (result.isActive) result.resume(location)
                }

                override fun onProviderDisabled(provider: String) {
                    runCatching { manager.removeUpdates(this) }
                    if (result.isActive) result.resume(null)
                }

                override fun onProviderEnabled(provider: String) = Unit

                @Deprecated("Compatibility with Android 8 and 9")
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
            }
            val started = runCatching { manager.requestLocationUpdates(provider, 0, 0f, listener, Looper.getMainLooper()) }
            if (started.isSuccess) {
                result.invokeOnCancellation { runCatching { manager.removeUpdates(listener) } }
            } else {
                result.resume(null)
            }
        }
    }

private fun Location.reportedAccuracy(): Float = if (hasAccuracy()) accuracy else Float.POSITIVE_INFINITY

private fun Location.usable(now: Long = System.currentTimeMillis()): Boolean =
    MapPoint(longitude, latitude).valid && time > 0 && now - time in 0..MAX_FIX_AGE_MS &&
        (!hasAccuracy() || accuracy.isFinite() && accuracy > 0)

private fun bestLocation(fixes: List<Location>): Location? =
    fixes.filter { it.usable() }.minWithOrNull(compareBy<Location> { it.reportedAccuracy() }.thenByDescending { it.time })
