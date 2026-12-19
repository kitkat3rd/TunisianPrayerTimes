package com.tunisianprayertimes.tv.remote

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.util.Log
import com.tunisianprayertimes.tv.data.PrefsManager

/** The TV's side of the phone's setup and mosque actions. */
internal class CompanionTvActions(
    private val activity: Activity,
    private val prefs: PrefsManager,
    /** Called after the mosque or the label changed, so the screen shows them at once. */
    private val screenChanged: () -> Unit = {},
    /** Shows the label on the screen. */
    private val showLabel: () -> Unit = {},
) : CompanionActions {
    override fun closeDebugging(): Boolean {
        if (activity.checkSelfPermission(WRITE_SECURE_SETTINGS) != PackageManager.PERMISSION_GRANTED) return false
        val resolver = activity.contentResolver
        return try {
            if (Build.VERSION.SDK_INT >= 30) runCatching { Settings.Global.putInt(resolver, ADB_WIFI_ENABLED, 0) }
            Settings.Global.putInt(resolver, Settings.Global.ADB_ENABLED, 0)
            Settings.Global.getInt(resolver, Settings.Global.ADB_ENABLED, 0) == 0
        } catch (e: SecurityException) {
            Log.w(TAG, "close debugging", e)
            false
        }
    }

    override fun identify() = showLabel()

    override fun saveScreen(mosque: String?, label: String?) {
        mosque?.let { prefs.mosqueId = it }
        label?.let { prefs.screenLabel = it }
        screenChanged()
    }

    private companion object {
        const val TAG = "CompanionTvActions"
        const val WRITE_SECURE_SETTINGS = Manifest.permission.WRITE_SECURE_SETTINGS
        /** Android 11+ "Wireless debugging"; not a public constant. */
        const val ADB_WIFI_ENABLED = "adb_wifi_enabled"
    }
}
