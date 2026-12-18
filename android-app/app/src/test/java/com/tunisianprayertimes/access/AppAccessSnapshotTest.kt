package com.tunisianprayertimes.access

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.location.LocationManager
import androidx.test.core.app.ApplicationProvider
import com.google.android.gms.common.GooglePlayServicesUtilLight
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.R
import com.tunisianprayertimes.mosque.MosqueSilenceSettings
import com.tunisianprayertimes.mosque.presence.AutomaticSilenceMode
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class AppAccessSnapshotTest {
    private val app: Application get() = ApplicationProvider.getApplicationContext()

    @Test fun optedOutSilenceDoesNotAskForDndAndTimeOnlyNeverAsksForGps() = runBlocking {
        shadowOf(app.getSystemService(NotificationManager::class.java)).setNotificationPolicyAccessGranted(false)
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        PrefsManager.setEnabled(app, false)
        val off = readAppAccess(app)
        assertNull(off.silenceIssues)

        PrefsManager.markFirstLaunchDone(app)
        PrefsManager.setEnabled(app, true)
        MosqueSilenceSettings.saveMode(app, AutomaticSilenceMode.TIME_ONLY)
        val timed = readAppAccess(app)
        assertEquals(listOf(R.string.mosque_needs_dnd), timed.silenceIssues)
        assertEquals(false, timed.platform?.dnd)
        assertEquals(true, timed.platform?.exact)
    }

    @Test fun malformedSilencePreferencesDoNotHidePlatformGrants() = runBlocking {
        PrefsManager.markFirstLaunchDone(app)
        PrefsManager.setEnabled(app, true)
        app.getSharedPreferences("mosque_silence_settings", Context.MODE_PRIVATE)
            .edit().putInt("mode", -1).commit()
        ShadowAlarmManager.setCanScheduleExactAlarms(true)

        val result = readAppAccess(app)
        assertNull(result.silenceIssues)
        assertEquals(true, result.platform?.exact)
    }

    @Test fun freshSnapshotsReflectLocationGrantsWithoutStartingObservation() = runBlocking {
        // The JVM test host has no Google Play Services manifest metadata.
        val field = GooglePlayServicesUtilLight::class.java.getDeclaredField("zzc").apply { isAccessible = true }
        val independent = field.get(null) as AtomicBoolean
        val oldValue = independent.get()
        try {
            GooglePlayServicesUtilLight.enableUsingApkIndependentContext()
            PrefsManager.markFirstLaunchDone(app)
            PrefsManager.setEnabled(app, true)
            MosqueSilenceSettings.saveMode(app, AutomaticSilenceMode.TIME_AND_MOSQUE)
            val fine = Manifest.permission.ACCESS_FINE_LOCATION
            val background = Manifest.permission.ACCESS_BACKGROUND_LOCATION
            shadowOf(app).denyPermissions(fine, background)
            val before = readAppAccess(app)
            assertTrue(R.string.mosque_needs_precise in before.silenceIssues.orEmpty())
            assertTrue(R.string.mosque_needs_background in before.silenceIssues.orEmpty())
            assertTrue(R.string.mosque_catalogue_unavailable !in before.silenceIssues.orEmpty())

            shadowOf(app).grantPermissions(fine, background)
            val granted = readAppAccess(app)
            assertFalse(R.string.mosque_needs_precise in granted.silenceIssues.orEmpty())
            assertFalse(R.string.mosque_needs_background in granted.silenceIssues.orEmpty())

            shadowOf(app).denyPermissions(background)
            assertTrue(R.string.mosque_needs_background in readAppAccess(app).silenceIssues.orEmpty())
            assertNull(shadowOf(app).nextStartedService)
            val manager = app.getSystemService(LocationManager::class.java)
            val locations = shadowOf(manager)
            // Every provider, the fused one too: no listener or PendingIntent asked any of them for updates.
            for (provider in (manager.allProviders + LocationManager.FUSED_PROVIDER).distinct()) {
                assertTrue(provider, locations.getLocationRequests(provider).isEmpty())
            }
        } finally {
            independent.set(oldValue)
        }
    }
}
