package com.tunisianprayertimes.access

import android.Manifest
import android.app.Application
import android.location.LocationManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class TravelLocationAccessTest {
    private val app: Application get() = ApplicationProvider.getApplicationContext()
    private val locations get() = app.getSystemService(LocationManager::class.java)

    @Before fun configureCityUpdates() {
        shadowOf(locations).setLocationEnabled(true)
    }

    @Test fun approximateAccessIsSufficientForUpdatesAndBackgroundHasItsOwnPermission() {
        shadowOf(app).denyPermissions(Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        assertEquals(TravelLocationAccess.ForegroundPermission, travelLocationAccess(app))
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)
        assertEquals(TravelLocationAccess.BackgroundPermission, travelLocationAccess(app))
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        assertEquals(TravelLocationAccess.Ready, travelLocationAccess(app))
        shadowOf(locations).setLocationEnabled(false)
        assertEquals(TravelLocationAccess.DeviceLocation, travelLocationAccess(app))
    }
}
