package com.tunisianprayertimes

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import com.tunisianprayertimes.mosque.MosqueSettingsActivity
import com.tunisianprayertimes.mosque.SilenceOwner

internal object SilenceAccessSettings {
    // Android Settings supports this per-app page on some devices. The public action opens the access list.
    internal const val DND_ACCESS_DETAIL = "android.settings.NOTIFICATION_POLICY_ACCESS_DETAIL_SETTINGS"
    // Android's per-app power page is optional. The public app-details screen also leads to Battery.
    internal const val APP_BATTERY_DETAIL = "android.settings.VIEW_ADVANCED_POWER_USAGE_DETAIL"

    fun backgroundAutostartPage(context: Context): Intent? {
        val intent = Intent("miui.intent.action.OP_AUTO_START").setPackage("com.miui.securitycenter")
        val flags = PackageManager.MATCH_DEFAULT_ONLY or PackageManager.MATCH_SYSTEM_ONLY
        return intent.takeIf { context.packageManager.resolveActivity(it, flags)?.activityInfo?.exported == true }
    }

    fun openDnd(context: Context) = open(
        context,
        Intent(DND_ACCESS_DETAIL, Uri.fromParts("package", context.packageName, null)),
        fallback = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS),
    )

    fun openExactAlarms(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            openAppSettingsPage(context, Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.fromParts("package", context.packageName, null)))
        }
    }

    fun openAppSettingsPage(context: Context, intent: Intent) {
        val details = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
        open(context, intent, fallback = details.takeUnless { it.filterEquals(intent) })
    }

    fun usesOnePlusBatteryManagement(manufacturer: String = Build.MANUFACTURER): Boolean =
        manufacturer.equals("OnePlus", ignoreCase = true)

    fun openAppBattery(context: Context, preferOnePlusManagement: Boolean = false) {
        val app = Uri.fromParts("package", context.packageName, null)
        val battery = Intent(APP_BATTERY_DETAIL, app)
        val details = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app)
        if (preferOnePlusManagement) {
            // OxygenOS exposes Battery, but its App battery management activity is system-only.
            open(context, Intent(Intent.ACTION_POWER_USAGE_SUMMARY), battery, details)
        } else {
            open(context, battery, details)
        }
    }

    fun openRules(context: Context, owner: SilenceOwner) = open(context, MosqueSettingsActivity.setupIntent(context, owner))

    fun openDisabledRule(context: Context, id: String) {
        val sound = Intent(Settings.ACTION_SOUND_SETTINGS)
        if (Build.VERSION.SDK_INT >= 35) {
            open(context, Intent(Settings.ACTION_AUTOMATIC_ZEN_RULE_SETTINGS)
                .putExtra(Settings.EXTRA_AUTOMATIC_ZEN_RULE_ID, id), fallback = sound)
        } else {
            open(context, sound)
        }
    }

    private fun open(context: Context, intent: Intent, fallback: Intent? = null, secondFallback: Intent? = null) {
        fun launch(target: Intent): Boolean {
            if (context !is Activity) target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return try {
                context.startActivity(target)
                true
            } catch (_: ActivityNotFoundException) {
                false
            } catch (_: SecurityException) {
                false
            }
        }
        if (!launch(intent) && fallback?.let(::launch) != true &&
            secondFallback?.let(::launch) != true && !launch(Intent(Settings.ACTION_SETTINGS))
        ) {
            Toast.makeText(context, R.string.manual_settings_unavailable, Toast.LENGTH_LONG).show()
        }
    }
}
