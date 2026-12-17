package com.tunisianprayertimes

import android.app.Application
import android.content.ActivityNotFoundException
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.ResolveInfo
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class SilenceAccessSettingsTest {
    @Test fun offersBackgroundAutostartOnlyWhenTheSystemSettingsActivityResolves() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        assertNull(SilenceAccessSettings.backgroundAutostartPage(app))
        val page = Intent("miui.intent.action.OP_AUTO_START").setPackage("com.miui.securitycenter")
        val info = ActivityInfo().apply {
            packageName = "com.miui.securitycenter"
            name = "com.miui.permcenter.autostart.AutoStartManagementActivity"
            exported = true
            applicationInfo = ApplicationInfo().apply {
                packageName = "com.miui.securitycenter"
                flags = ApplicationInfo.FLAG_SYSTEM
            }
        }
        shadowOf(app.packageManager).addResolveInfoForIntent(page, ResolveInfo().apply {
            activityInfo = info
            isDefault = true
        })
        val resolved = requireNotNull(SilenceAccessSettings.backgroundAutostartPage(app))
        assertEquals(page.action, resolved.action)
        assertEquals(page.`package`, resolved.`package`)
    }

    private fun settingsAttempts(vararg failures: RuntimeException): List<String?> {
        val actions = mutableListOf<String?>()
        val context = object : ContextWrapper(ApplicationProvider.getApplicationContext<Application>()) {
            override fun startActivity(intent: Intent) {
                actions.add(intent.action)
                failures.getOrNull(actions.lastIndex)?.let { throw it }
            }
        }
        SilenceAccessSettings.openDnd(context)
        return actions
    }

    @Test fun missingDetailPageOpensThePublicDndAccessList() {
        assertEquals(
            listOf(SilenceAccessSettings.DND_ACCESS_DETAIL, Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS),
            settingsAttempts(ActivityNotFoundException()),
        )
    }

    @Test fun restrictedDetailPageAndMissingListFallBackToSystemSettings() {
        assertEquals(
            listOf(SilenceAccessSettings.DND_ACCESS_DETAIL, Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS, Settings.ACTION_SETTINGS),
            settingsAttempts(SecurityException(), ActivityNotFoundException()),
        )
    }

    @Test fun unavailableBatteryPageFallsBackToDetailsForTheSameInstallation() {
        val intents = mutableListOf<Intent>()
        val context = object : ContextWrapper(ApplicationProvider.getApplicationContext<Application>()) {
            override fun startActivity(intent: Intent) {
                intents.add(intent)
                if (intents.size == 1) throw ActivityNotFoundException()
            }
        }
        SilenceAccessSettings.openAppBattery(context)
        assertEquals(listOf(SilenceAccessSettings.APP_BATTERY_DETAIL, Settings.ACTION_APPLICATION_DETAILS_SETTINGS),
            intents.map { it.action })
        assertEquals(List(2) { "package:${context.packageName}" }, intents.map { it.dataString })
    }

    @Test fun onePlusBatteryGuidanceOpensTheBatteryMenuFirst() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        SilenceAccessSettings.openAppBattery(app, preferOnePlusManagement = true)
        assertEquals(Intent.ACTION_POWER_USAGE_SUMMARY, shadowOf(app).nextStartedActivity.action)
    }

    @Test fun blockedOnePlusMenuFallsBackToBatteryAndAppDetailsForTheSameInstallation() {
        val intents = mutableListOf<Intent>()
        val context = object : ContextWrapper(ApplicationProvider.getApplicationContext<Application>()) {
            override fun startActivity(intent: Intent) {
                intents.add(intent)
                if (intents.size < 3) throw SecurityException()
            }
        }
        SilenceAccessSettings.openAppBattery(context, preferOnePlusManagement = true)
        assertEquals(
            listOf(Intent.ACTION_POWER_USAGE_SUMMARY, SilenceAccessSettings.APP_BATTERY_DETAIL,
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS),
            intents.map { it.action },
        )
        assertEquals(listOf(null, "package:${context.packageName}", "package:${context.packageName}"),
            intents.map { it.dataString })
    }
}
