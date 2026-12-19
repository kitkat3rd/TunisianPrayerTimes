package com.tunisianprayertimes.mosqueadmin

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resumeWithException

internal data class HotspotCredentials(val name: String, val password: String)

internal fun hotspotPermissions(): Array<String> = if (Build.VERSION.SDK_INT >= 33) {
    arrayOf(Manifest.permission.NEARBY_WIFI_DEVICES)
} else {
    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
}

internal fun Context.hasHotspotPermission(): Boolean =
    checkSelfPermission(hotspotPermissions().first()) == PackageManager.PERMISSION_GRANTED

@OptIn(ExperimentalCoroutinesApi::class)
@SuppressLint("MissingPermission")
internal suspend fun startSetupHotspot(
    context: Context,
    onStopped: () -> Unit,
): WifiManager.LocalOnlyHotspotReservation = suspendCancellableCoroutine { result ->
    val wifi = context.getSystemService(WifiManager::class.java)
    if (wifi == null || !context.hasHotspotPermission()) {
        result.resumeWithException(SetupFailure("اسمح بإنشاء نقطة اتصال أو استخدم شبكة مشتركة."))
        return@suspendCancellableCoroutine
    }
    val callback = object : WifiManager.LocalOnlyHotspotCallback() {
        override fun onStarted(reservation: WifiManager.LocalOnlyHotspotReservation) {
            result.resume(reservation) { reservation.close() }
        }

        override fun onStopped() {
            onStopped.invoke()
        }

        override fun onFailed(reason: Int) {
            val message = if (reason == ERROR_INCOMPATIBLE_MODE) {
                "أوقف نقطة الاتصال الأخرى، ثم حاول مجددًا."
            } else {
                "تعذّر إنشاء نقطة الاتصال. حاول مجددًا أو استخدم شبكة مشتركة."
            }
            result.resumeWithException(SetupFailure(message))
        }
    }
    wifi.startLocalOnlyHotspot(callback, Handler(Looper.getMainLooper()))
}

@Suppress("DEPRECATION")
internal fun WifiManager.LocalOnlyHotspotReservation.credentials(): HotspotCredentials? {
    val (name, password) = if (Build.VERSION.SDK_INT >= 30) {
        val config = softApConfiguration
        config.ssid to config.passphrase
    } else {
        wifiConfiguration?.let { it.SSID to it.preSharedKey } ?: return null
    }
    if (name.isNullOrBlank() || password.isNullOrBlank()) return null
    return HotspotCredentials(name.removeSurrounding("\""), password.removeSurrounding("\""))
}
