package com.tunisianprayertimes

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import okhttp3.OkHttpClient
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.module.http.HttpRequestUtil

internal const val OPEN_FREE_MAP_STYLE = "https://tiles.openfreemap.org/styles/positron"

// MapLibre's HTTP configuration is process-wide. Opening one map must not change
// the provider, headers or cache behaviour of another.
private val mapHttpClient by lazy {
    OkHttpClient.Builder().addNetworkInterceptor { chain ->
        val request = chain.request().newBuilder()
            .header("User-Agent", "TunisianPrayerTimes/${BuildConfig.VERSION_NAME} (Android)")
            .build()
        chain.proceed(request)
    }.build()
}

internal fun openFreeMapOptions(context: Context, center: LatLng, zoom: Double): MapLibreMapOptions {
    MapLibre.getInstance(context.applicationContext)
    HttpRequestUtil.setOkHttpClient(mapHttpClient)
    return MapLibreMapOptions.createFromAttributes(context)
        .textureMode(true).logoEnabled(false).attributionEnabled(false)
        .camera(CameraPosition.Builder().target(center).zoom(zoom).build())
}

@Composable
internal fun MapViewLifecycle(view: MapView) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(view, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> view.onStart()
                Lifecycle.Event.ON_RESUME -> view.onResume()
                Lifecycle.Event.ON_PAUSE -> view.onPause()
                Lifecycle.Event.ON_STOP -> view.onStop()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) view.onPause()
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) view.onStop()
            view.onDestroy()
        }
    }
}
