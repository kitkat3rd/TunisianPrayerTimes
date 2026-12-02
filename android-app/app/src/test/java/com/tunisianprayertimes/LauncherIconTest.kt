package com.tunisianprayertimes

import android.app.Application
import android.app.Notification
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ShortcutManager
import android.service.media.MediaBrowserService
import androidx.core.app.NotificationCompat
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class)
class LauncherIconTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val packages: PackageManager = context.packageManager

    @Test fun eachPhoneAndCarEntryUsesItsOwnArtwork() {
        assertEquals(R.mipmap.ic_launcher, context.applicationInfo.icon)
        val expectedIcons = mapOf(
            LauncherIcon.Teal to R.mipmap.ic_launcher,
            LauncherIcon.Blue to R.mipmap.ic_launcher_blue,
            LauncherIcon.Rose to R.mipmap.ic_launcher_rose,
            LauncherIcon.Lilac to R.mipmap.ic_launcher_lilac,
        )
        for (icon in LauncherIcon.entries) {
            val entry = packages.getActivityInfo(icon.component(context), PackageManager.MATCH_DISABLED_COMPONENTS)
            assertEquals(MainActivity::class.java.name, entry.targetActivity)
            assertEquals(expectedIcons.getValue(icon), entry.iconResource)
            assertEquals(icon == LauncherIcon.Teal, entry.enabled)
            val service = packages.getServiceInfo(icon.androidAutoComponent(context), PackageManager.MATCH_DISABLED_COMPONENTS)
            assertEquals(expectedIcons.getValue(icon), service.icon)
            assertEquals(icon == LauncherIcon.Teal, service.enabled)
        }
    }

    @Test fun bothNotificationBuildersUseTheSelectedAccentAndKeepTheStandardGlyph() {
        val expectedColors = mapOf(
            LauncherIcon.Teal to R.color.green_primary,
            LauncherIcon.Blue to R.color.blue_primary,
            LauncherIcon.Rose to R.color.rose_primary,
            LauncherIcon.Lilac to R.color.lilac_primary,
        )
        val alarmIcon = android.R.drawable.ic_lock_idle_alarm
        for (icon in LauncherIcon.entries) {
            LauncherIcon.choose(context, icon)
            val notifications = listOf(
                Notification.Builder(context, "test").setNotificationAppearance(context, alarmIcon).build(),
                NotificationCompat.Builder(context, "test").setNotificationAppearance(context, alarmIcon).build(),
            )
            for (notification in notifications) {
                assertEquals(context.getColor(expectedColors.getValue(icon)), notification.color)
                assertEquals(alarmIcon, notification.smallIcon.resId)
            }
        }
    }

    @Test fun theChosenColourBecomesTheOnlyPhoneAndCarEntryAndTakesTheShortcuts() {
        val shortcuts = context.getSystemService(ShortcutManager::class.java)
        LauncherShortcuts.refresh(context)
        assertEquals(LauncherIcon.Teal, LauncherIcon.current(context))
        assertOnlyCarEntry(LauncherIcon.Teal)

        for (chosen in (LauncherIcon.entries - LauncherIcon.Teal) + LauncherIcon.Teal) {
            LauncherIcon.choose(context, chosen)

            assertEquals(chosen, LauncherIcon.current(context))
            for (icon in LauncherIcon.entries) {
                assertEquals(
                    if (icon == chosen) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                    else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    packages.getComponentEnabledSetting(icon.component(context)),
                )
            }
            assertTrue(shortcuts.dynamicShortcuts.isNotEmpty())
            assertTrue(shortcuts.dynamicShortcuts.all { it.activity == chosen.component(context) })
            assertOnlyCarEntry(chosen)
        }
    }

    @Test fun existingLauncherChoiceIsAppliedToAndroidAutoAfterAnUpdate() {
        packages.setComponentEnabledSetting(
            LauncherIcon.Rose.component(context), PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP,
        )
        packages.setComponentEnabledSetting(
            LauncherIcon.Teal.component(context), PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP,
        )
        assertOnlyCarEntry(LauncherIcon.Teal)

        LauncherIcon.syncAndroidAutoIcon(context)

        assertOnlyCarEntry(LauncherIcon.Rose)
    }

    private fun assertOnlyCarEntry(icon: LauncherIcon) {
        val intent = Intent(MediaBrowserService.SERVICE_INTERFACE).setPackage(context.packageName)
        val services = packages.queryIntentServices(intent, 0)
        assertEquals(listOf(icon.androidAutoComponent(context).className), services.map { it.serviceInfo.name })
    }
}
