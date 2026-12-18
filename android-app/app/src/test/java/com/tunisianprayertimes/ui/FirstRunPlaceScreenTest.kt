package com.tunisianprayertimes.ui

import android.Manifest
import android.app.Activity
import android.app.Application
import android.content.Context
import android.location.Location
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.height
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider
import com.tunisianprayertimes.DelegationLocationProvider
import com.tunisianprayertimes.DelegationLocator
import com.tunisianprayertimes.LocationPermissionState
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.R
import kotlinx.coroutines.CompletableDeferred
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ar-rTN-w360dp-h800dp-mdpi", application = Application::class)
class FirstRunPlaceScreenTest {
    private val motion = object : MotionDurationScale {
        override var scaleFactor = 1f
    }
    @get:Rule val compose = createComposeRule(effectContext = motion)

    private val app: Application get() = ApplicationProvider.getApplicationContext()
    private val fine = Manifest.permission.ACCESS_FINE_LOCATION
    private val coarse = Manifest.permission.ACCESS_COARSE_LOCATION
    private val requested = mutableListOf<Set<String>>()
    private lateinit var denyRequest: () -> Unit
    private var finished by mutableStateOf(false)
    private val registry = object : ActivityResultRegistry() {
        override fun <I, O> onLaunch(
            requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?,
        ) {
            val permissions = (input as Array<*>).filterIsInstance<String>().toSet()
            requested += permissions
            denyRequest = { assertTrue(dispatchResult(requestCode, Activity.RESULT_CANCELED, null)) }
        }
    }

    @Before fun initializePlace() {
        PrefsManager.initializeFirstRun(app)
        shadowOf(app).denyPermissions(fine, coarse)
    }

    @After fun resetLocationProvider() {
        DelegationLocator.resetLocationProviderForTests()
    }

    private fun show(fontScale: Float = 1f): StateRestorationTester {
        val owner = object : ActivityResultRegistryOwner { override val activityResultRegistry = registry }
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            CompositionLocalProvider(
                LocalActivityResultRegistryOwner provides owner,
                LocalDensity provides Density(LocalDensity.current.density, fontScale),
            ) {
                AndroidAppTheme {
                    if (finished) Text("Next step") else OnboardingScreen { finished = true }
                }
            }
        }
        return restoration
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun locationIsRequestedAfterTheTapAndDenialLeavesAnExplicitFallback() {
        val restoration = show()
        compose.onNodeWithTag("onboarding_place").assertIsDisplayed()
        compose.onNodeWithTag("onboarding_use_location").assertIsDisplayed()
        compose.onNodeWithTag("onboarding_choose_city").assertIsDisplayed()
        compose.onNodeWithTag("locality_search").assertDoesNotExist()
        compose.runOnIdle { assertTrue(requested.isEmpty()) }
        compose.saveSettingsPreview("onboarding-preview/place-default")
        compose.onNodeWithTag("onboarding_use_location").performClick()
        assertEquals(listOf(setOf(fine, coarse)), requested)

        restoration.emulateSavedInstanceStateRestore()
        compose.runOnIdle {
            assertEquals(listOf(setOf(fine, coarse)), requested)
            denyRequest()
        }
        compose.onNodeWithText(app.getString(R.string.first_run_location_denied)).assertIsDisplayed()
        compose.onNodeWithTag("onboarding_choose_city").assertIsDisplayed()
        assertFalse(finished)
        assertTrue(PrefsManager.isFirstLaunch(app))
        compose.saveSettingsPreview("onboarding-preview/place-denied")

        compose.onNodeWithTag("onboarding_choose_place_later").assertIsDisplayed().performClick()
        awaitCompletion()
        compose.onNodeWithText(app.getString(R.string.first_run_place_title)).assertDoesNotExist()
        assertFalse(PrefsManager.isFirstLaunch(app))
        assertTrue(PrefsManager.isPlaceProvisional(app))
        assertFalse(PrefsManager.isFirstRunSilencePending(app))
        assertFalse(PrefsManager.canUsePlaceForAutomation(app))
        assertFalse(PrefsManager.getLocationSelection(app).fromGps)
        assertEquals(listOf(setOf(fine, coarse)), requested)
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "ar-rTN-w320dp-h700dp-mdpi")
    fun bothFirstActionsAreVisibleAtDoubleTextSize() {
        show(fontScale = 2f)
        compose.onNodeWithText(app.getString(R.string.first_run_place_title)).assertIsDisplayed()
        compose.onNodeWithTag("onboarding_use_location").assertIsDisplayed()
        compose.onNodeWithTag("onboarding_choose_city").assertIsDisplayed()
        compose.runOnIdle { assertTrue(requested.isEmpty()) }
        compose.saveSettingsPreview("onboarding-preview/place-large")

        compose.onNodeWithTag("onboarding_use_location").performClick()
        compose.runOnIdle { denyRequest() }
        compose.onNodeWithText(app.getString(R.string.first_run_location_denied)).assertIsDisplayed()
        compose.onNodeWithTag("onboarding_choose_city").assertIsDisplayed()
        compose.onNodeWithTag("onboarding_choose_place_later").assertIsDisplayed()
        compose.saveSettingsPreview("onboarding-preview/place-denied-large")
    }

    @Test fun anUnavailableFixKeepsManualSelectionAndRetryAvailable() {
        shadowOf(app).grantPermissions(coarse)
        val reads = AtomicInteger()
        val retryFix = CompletableDeferred<Location?>()
        fakeProvider { if (reads.incrementAndGet() == 1) null else retryFix.await() }
        show()
        compose.runOnIdle { assertEquals(0, reads.get()) }
        compose.onNodeWithTag("onboarding_use_location").performClick()
        waitFor("onboarding_retry_place")

        compose.onNodeWithText(app.getString(R.string.location_lookup_failed)).assertIsDisplayed()
        compose.onNodeWithTag("onboarding_choose_city").assertIsDisplayed()
        compose.onNodeWithTag("onboarding_choose_place_later").assertIsDisplayed()
        compose.onNodeWithTag("onboarding_retry_place").assertIsDisplayed().performClick()
        compose.onNodeWithText(app.getString(R.string.onboarding_location_locating)).assertIsDisplayed()
        compose.runOnIdle { assertEquals(2, reads.get()) }
        retryFix.complete(null)
        waitFor("onboarding_retry_place")
        assertTrue(requested.isEmpty())
        assertTrue(PrefsManager.isFirstLaunch(app))
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun lookupFailureAndRetryExposeOneSetOfActionsDuringTransitions() {
        checkLookupAndRetry(fontScale = 1f, suffix = "")
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "ar-rTN-w320dp-h640dp-mdpi")
    fun lookupAndRecoveryFitWhenTheIllustrationIsHidden() {
        checkLookupAndRetry(fontScale = 2f, suffix = "-large")
    }

    private fun checkLookupAndRetry(fontScale: Float, suffix: String) {
        shadowOf(app).grantPermissions(coarse)
        val first = CompletableDeferred<Location?>()
        val retry = CompletableDeferred<Location?>()
        val reads = AtomicInteger()
        fakeProvider { if (reads.incrementAndGet() == 1) first.await() else retry.await() }
        compose.mainClock.autoAdvance = false
        show(fontScale)
        compose.mainClock.advanceTimeBy(1_300)
        fun tap(tag: String) {
            compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick) { assertTrue(it()) }
            compose.waitForIdle()
        }
        fun checkStep(status: Int, name: String) {
            compose.mainClock.advanceTimeBy(80)
            for (tag in listOf("onboarding_choose_city", "onboarding_choose_place_later", "onboarding_place_status")) {
                compose.onAllNodesWithTag(tag).assertCountEquals(1)
            }
            val last = compose.onNodeWithTag("onboarding_choose_place_later")
            assertEquals(last.getUnclippedBoundsInRoot().height.value, last.getBoundsInRoot().height.value, 0.5f)
            compose.mainClock.advanceTimeBy(350)
            compose.onNodeWithTag("onboarding_place_status").assertIsDisplayed().assertTextEquals(app.getString(status))
            for (tag in listOf("onboarding_choose_city", "onboarding_choose_place_later")) {
                val node = compose.onNodeWithTag(tag).assertIsDisplayed()
                val bounds = node.getBoundsInRoot()
                val full = node.getUnclippedBoundsInRoot()
                assertEquals(tag, full.height.value, bounds.height.value, 0.5f)
            }
            compose.saveSettingsPreview("onboarding-preview/place-$name$suffix")
        }
        tap("onboarding_use_location")
        checkStep(R.string.onboarding_location_locating, "locating")
        compose.mainClock.advanceTimeBy(2_000)
        first.complete(null)
        compose.waitForIdle()
        checkStep(R.string.location_lookup_failed, "no-fix")
        tap("onboarding_retry_place")
        checkStep(R.string.onboarding_location_locating, "retrying")
        compose.onNodeWithTag("onboarding_retry_place").assertDoesNotExist()
        assertEquals(2, reads.get())
        assertTrue(PrefsManager.isFirstLaunch(app))
        retry.complete(null)
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(350)
        compose.onNodeWithTag("onboarding_retry_place").assertIsDisplayed()
    }

    @Test fun disabledMotionStillShowsProgressAndAFullyUsableFallback() {
        motion.scaleFactor = 0f
        shadowOf(app).grantPermissions(coarse)
        val result = CompletableDeferred<Location?>()
        fakeProvider { result.await() }
        show()
        compose.onNodeWithTag("onboarding_use_location").performClick()
        compose.onNodeWithTag("onboarding_place_status").assertIsDisplayed()
            .assertTextEquals(app.getString(R.string.onboarding_location_locating))
        result.complete(null)
        waitFor("onboarding_retry_place")
        compose.onNodeWithTag("onboarding_place_status").assertIsDisplayed()
            .assertTextEquals(app.getString(R.string.location_lookup_failed))
        compose.onNodeWithTag("onboarding_choose_city").assertIsDisplayed()
        compose.onNodeWithTag("onboarding_choose_place_later").assertIsDisplayed()
    }

    @Test fun openingTheCityPickerCancelsLocationWithoutSavingALateFix() {
        shadowOf(app).grantPermissions(coarse)
        val fix = CompletableDeferred<Location?>()
        val readStarted = CompletableDeferred<Unit>()
        val readFinished = CompletableDeferred<Unit>()
        fakeProvider {
            readStarted.complete(Unit)
            try {
                fix.await()
            } finally {
                readFinished.complete(Unit)
            }
        }
        show()
        compose.onNodeWithTag("onboarding_use_location").performClick()
        compose.onNodeWithText(app.getString(R.string.onboarding_location_locating)).assertIsDisplayed()
        compose.runOnIdle { assertTrue(readStarted.isCompleted) }
        compose.onNodeWithTag("onboarding_choose_city").performClick()
        waitFor("locality_search")
        compose.runOnIdle { assertTrue(readFinished.isCompleted) }
        fix.complete(Location("test").apply {
            latitude = 36.8428
            longitude = 10.1465
            time = System.currentTimeMillis()
            accuracy = 30f
        })
        compose.runOnIdle {
            assertTrue(PrefsManager.isFirstLaunch(app))
            assertFalse(finished)
            assertTrue(requested.isEmpty())
        }
    }

    private fun fakeProvider(read: suspend () -> Location?) {
        DelegationLocator.locationProvider = object : DelegationLocationProvider {
            override suspend fun findCurrentLocation(context: Context, permissionState: LocationPermissionState): Location? =
                read()
            override suspend fun findFreshLocation(context: Context, permissionState: LocationPermissionState): Location? = null
            override suspend fun findRecentLocation(context: Context, permissionState: LocationPermissionState): Location? = null
        }
    }

    private fun waitFor(tag: String) {
        compose.waitUntil(20_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun awaitCompletion() {
        val failed = app.getString(R.string.first_run_source_error)
        compose.waitUntil(25_000) {
            compose.onAllNodesWithText("Next step").fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodesWithText(failed).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(failed).assertDoesNotExist()
        compose.onNodeWithText("Next step").assertIsDisplayed()
    }
}
