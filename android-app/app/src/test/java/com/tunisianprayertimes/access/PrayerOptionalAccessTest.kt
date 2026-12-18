package com.tunisianprayertimes.access

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.location.LocationManager
import android.provider.Settings
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import com.tunisianprayertimes.R
import com.tunisianprayertimes.ui.SilencedCallAccessRow
import com.tunisianprayertimes.ui.TravelAccessSettings
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, qualifiers = "ar-rTN-w320dp-h640dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PrayerOptionalAccessTest {
    @get:Rule val compose = createEmptyComposeRule(StandardTestDispatcher())

    @Test fun backgroundLocationStillShowsConsentBeforeOpeningSettingsAtLargeText() {
        RuntimeEnvironment.setFontScale(2f)
        val controller = Robolectric.buildActivity(AppCompatActivity::class.java)
        controller.get().setTheme(androidx.appcompat.R.style.Theme_AppCompat_Light_NoActionBar)
        val activity = controller.setup().get()
        try {
            shadowOf(activity.application).grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)
            shadowOf(activity.application).denyPermissions(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            shadowOf(activity.getSystemService(LocationManager::class.java)).setLocationEnabled(true)
            activity.setContent {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    TravelAccessSettings()
                }
            }

            val disclosure = activity.getString(R.string.travel_background_disclosure)
            compose.onNodeWithText(disclosure, substring = true).assertDoesNotExist()
            compose.onNodeWithText(activity.getString(R.string.prayer_travel_background_title)).assertIsDisplayed().performClick()
            compose.onNodeWithText(disclosure, substring = true).assertIsDisplayed()
            assertNull(shadowOf(activity).nextStartedActivity)

            compose.onNodeWithText(activity.getString(R.string.prayer_open_app_settings)).assertIsDisplayed().performClick()
            val settings = shadowOf(activity).nextStartedActivity
            assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, settings.action)
            assertEquals("package:${activity.packageName}", settings.dataString)
        } finally {
            controller.pause().stop().destroy()
        }
    }

    @Test fun phoneFeedbackOffersTheNextPermissionAfterReturningToTheRow() {
        val controller = Robolectric.buildActivity(AppCompatActivity::class.java)
        controller.get().setTheme(androidx.appcompat.R.style.Theme_AppCompat_Light_NoActionBar)
        val activity = controller.setup().get()
        try {
            shadowOf(activity.application).denyPermissions(Manifest.permission.READ_PHONE_STATE, Manifest.permission.POST_NOTIFICATIONS)
            activity.setContent { SilencedCallAccessRow() }
            val phoneHint = activity.getString(R.string.prayer_allow_phone)
            compose.onNodeWithText(phoneHint).assertIsDisplayed()
            val android = shadowOf(activity)
            assertNull(android.lastRequestedPermission)
            assertNull(android.nextStartedActivity)

            compose.onNodeWithText(activity.getString(R.string.prayer_call_feedback_action)).performClick()
            val request = android.lastRequestedPermission
            assertArrayEquals(arrayOf(Manifest.permission.READ_PHONE_STATE), request.requestedPermissions)
            assertEquals("android.content.pm.action.REQUEST_PERMISSIONS", android.nextStartedActivity.action)
            compose.runOnIdle {
                controller.pause()
                shadowOf(activity.application).grantPermissions(Manifest.permission.READ_PHONE_STATE)
                activity.onRequestPermissionsResult(
                    request.requestCode, request.requestedPermissions, intArrayOf(PackageManager.PERMISSION_GRANTED),
                )
                controller.resume()
            }
            compose.onNodeWithText(phoneHint).assertDoesNotExist()
            compose.onNodeWithText(activity.getString(R.string.notification_access_title)).assertIsDisplayed()
            assertNull(android.nextStartedActivity)
        } finally {
            controller.pause().stop().destroy()
        }
    }
}
