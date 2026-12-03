package com.tunisianprayertimes.ui

import android.Manifest
import android.app.Activity
import android.app.Application
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.R
import com.tunisianprayertimes.ui.theme.TunisianPrayerTimesTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ar-rTN-w360dp-h800dp-mdpi", application = Application::class)
class FirstRunPlaceScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test fun denyingAutomaticPermissionContinuesWithAnUnconfirmedCity() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        PrefsManager.initializeFirstRun(app)
        val fine = Manifest.permission.ACCESS_FINE_LOCATION
        val coarse = Manifest.permission.ACCESS_COARSE_LOCATION
        Shadows.shadowOf(app).denyPermissions(fine, coarse)
        val requested = mutableListOf<Set<String>>()
        lateinit var denyRequest: () -> Unit
        val registry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?,
            ) {
                val permissions = (input as Array<*>).filterIsInstance<String>().toSet()
                requested += permissions
                denyRequest = { assertTrue(dispatchResult(requestCode, Activity.RESULT_CANCELED, null)) }
            }
        }
        val owner = object : ActivityResultRegistryOwner { override val activityResultRegistry = registry }
        var finished by mutableStateOf(false)
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                TunisianPrayerTimesTheme {
                    if (finished) Text("Next step") else OnboardingScreen { finished = true }
                }
            }
        }

        compose.onNodeWithTag("onboarding_place").assertIsDisplayed()
        compose.onNodeWithTag("locality_search").assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(listOf(setOf(fine, coarse)), requested)
            assertFalse(finished)
            assertTrue(PrefsManager.isFirstLaunch(app))
        }
        restoration.emulateSavedInstanceStateRestore()
        compose.runOnIdle {
            assertEquals(listOf(setOf(fine, coarse)), requested)
            denyRequest()
        }
        compose.waitUntil(15_000) {
            compose.onAllNodesWithText("Next step").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Next step").assertIsDisplayed()
        compose.onNodeWithText(app.getString(R.string.first_run_place_title)).assertDoesNotExist()
        assertFalse(PrefsManager.isFirstLaunch(app))
        assertTrue(PrefsManager.isPlaceProvisional(app))
        assertFalse(PrefsManager.canUsePlaceForAutomation(app))
        assertFalse(PrefsManager.getLocationSelection(app).fromGps)
        assertEquals(listOf(setOf(fine, coarse)), requested)
    }
}
