package com.tunisianprayertimes

import kotlinx.coroutines.test.StandardTestDispatcher
import android.Manifest
import android.app.Activity
import android.app.Instrumentation
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.SharedPreferences
import android.location.Location
import android.net.Uri
import android.os.Build
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import com.tunisianprayertimes.mosque.MosqueSettingsActivity
import com.tunisianprayertimes.mosque.MosqueSilenceSettings
import com.tunisianprayertimes.mosque.presence.AutomaticSilenceMode
import com.tunisianprayertimes.place.PrayerPlace
import com.tunisianprayertimes.ui.TestTags
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import org.junit.runners.model.Statement
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
private annotation class NeedsCoarseLocation

@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
private annotation class AfterCitySelection(val completedSilence: Boolean = false)

@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
private annotation class CityPickerLink

@RunWith(AndroidJUnit4::class)
class FirstRunPlaceInstrumentedTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val compose = createEmptyComposeRule(StandardTestDispatcher())
    private lateinit var scenario: ActivityScenario<MainActivity>
    private val fix = CompletableDeferred<Location?>()
    private val locationReads = AtomicInteger()
    private val permissionLaunches = CopyOnWriteArrayList<String>()
    private val pending = TestRule { base, description ->
        object : Statement() {
            override fun evaluate() {
                val stores = listOf("prayer_silence_prefs", "mosque_silence_settings").associateWith {
                    context.getSharedPreferences(it, Context.MODE_PRIVATE)
                }
                val saved = stores.values.associateWith { it.all.toMap() }
                val instrumentation = InstrumentationRegistry.getInstrumentation()
                val permissionMonitor = object : Instrumentation.ActivityMonitor() {
                    override fun onStartActivity(intent: Intent): Instrumentation.ActivityResult? {
                        val action = intent.action ?: return null
                        if (action != "android.content.pm.action.REQUEST_PERMISSIONS" && !action.startsWith("android.settings.")) return null
                        permissionLaunches += action
                        return Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null)
                    }
                }
                instrumentation.addMonitor(permissionMonitor)
                try {
                    stores.values.forEach { check(it.edit().clear().commit()) }
                    // Initialize the real first-run flags. Other features on a tester's phone can contain
                    // restored data; give the migration an empty view of those stores without deleting them.
                    val cleanProfile = object : ContextWrapper(context) {
                        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
                            stores[name] ?: super.getSharedPreferences("first_run_instrumented_empty", mode)
                        override fun getFilesDir() = File(cacheDir, "first_run_instrumented_empty")
                    }
                    PrefsManager.initializeFirstRun(cleanProfile)
                    check(PrefsManager.isFirstRunSilencePending(context))
                    val afterCity = description.getAnnotation(AfterCitySelection::class.java)
                    if (afterCity != null) {
                        val tunis = PrayerPlace.Inm(615)
                        check(PrefsManager.completeFirstRun(context, FirstRunPlaceChoice.Browse(tunis, null)))
                        check(PrefsManager.confirmSuggestedPlace(context, tunis))
                        if (afterCity.completedSilence) {
                            PrefsManager.declineFirstRunSilence(context)
                            check(stores.getValue("prayer_silence_prefs").edit()
                                .putBoolean("first_run_quran_downloads_pending", true).commit())
                        }
                    }
                    DelegationLocator.locationProvider = object : DelegationLocationProvider {
                        override suspend fun findCurrentLocation(context: Context, permissionState: LocationPermissionState): Location? {
                            locationReads.incrementAndGet()
                            return fix.await()
                        }
                        override suspend fun findFreshLocation(context: Context, permissionState: LocationPermissionState): Location? {
                            locationReads.incrementAndGet()
                            return null
                        }
                        override suspend fun findRecentLocation(context: Context, permissionState: LocationPermissionState): Location? {
                            locationReads.incrementAndGet()
                            return null
                        }
                    }
                    base.evaluate()
                } finally {
                    instrumentation.removeMonitor(permissionMonitor)
                    DelegationLocator.resetLocationProviderForTests()
                    for ((prefs, snapshot) in saved) {
                        val restore = prefs.edit().clear()
                        for ((key, value) in snapshot) {
                            when (value) {
                                is Boolean -> restore.putBoolean(key, value)
                                is Int -> restore.putInt(key, value)
                                is Long -> restore.putLong(key, value)
                                is Float -> restore.putFloat(key, value)
                                is String -> restore.putString(key, value)
                                is Set<*> -> restore.putStringSet(key, value.filterIsInstance<String>().toSet())
                            }
                        }
                        check(restore.commit())
                    }
                }
            }
        }
    }
    private val locationGrant = TestRule { base, description ->
        if (description.getAnnotation(NeedsCoarseLocation::class.java) == null) base
        else GrantPermissionRule.grant(Manifest.permission.ACCESS_COARSE_LOCATION).apply(base, description)
    }
    private val launch = TestRule { base, description ->
        object : Statement() {
            override fun evaluate() {
                scenario = if (description.getAnnotation(CityPickerLink::class.java) != null) {
                    // Cold start with the same destination/action as the travel notification.
                    val intent = Intent(context, MainActivity::class.java)
                        .setData(Uri.parse(MainActivityPendingIntents.CHOOSE_PLACE_URI))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                        .putExtra(MainTabNavigation.EXTRA_DESTINATION, MainTabNavigation.DESTINATION_PRAYERS)
                        .putExtra(MainTabNavigation.EXTRA_PRAYERS_ACTION, MainTabNavigation.PRAYERS_ACTION_CHOOSE_PLACE)
                    ActivityScenario.launch<MainActivity>(intent)
                } else {
                    ActivityScenario.launch(MainActivity::class.java)
                }
                scenario.use { base.evaluate() }
            }
        }
    }

    @get:Rule val rules: RuleChain = RuleChain.outerRule(pending)
        .around(locationGrant)
        .around(compose)
        .around(launch)

    private fun waitFor(tag: String) {
        compose.waitUntil(30_000) {
            compose.onAllNodesWithTag(tag).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
        }
    }

    private fun tapOnboardingAction(tag: String) {
        waitFor(tag)
        val action = compose.onNodeWithTag(tag)
        if (!action.isDisplayed()) action.performScrollTo()
        action.assertIsDisplayed().performClick()
    }

    private fun continueWithoutSilence() {
        tapOnboardingAction("silence_method_none")
        waitFor("onboarding_manual_preview")
        compose.onNodeWithTag("silence_method_none").assertIsSelected()
        tapOnboardingAction("onboarding_silence_setup")
    }

    private fun openPermissionsWithTimeSilencing() {
        waitFor("onboarding_silence")
        compose.onNodeWithTag("onboarding_place").assertDoesNotExist()
        compose.onNodeWithTag("onboarding_use_location").assertDoesNotExist()
        assertTrue(permissionLaunches.isEmpty())
        assertEquals(0, locationReads.get())
        tapOnboardingAction("silence_method_time")
        tapOnboardingAction("onboarding_silence_setup")
        waitFor("onboarding_permissions")
        compose.onNodeWithTag("onboarding_place").assertDoesNotExist()
        assertTrue(permissionLaunches.isEmpty())
        assertEquals(0, locationReads.get())
    }

    private fun selectRow(query: String, tag: String) {
        val openButton = hasClickAction() and hasAnyAncestor(hasTestTag(TestTags.LOCATION_PICKER)) and
            !hasContentDescription(context.getString(R.string.gps_auto_detect))
        compose.onNodeWithTag(TestTags.LOCATION_PICKER).performScrollTo()
        compose.onNode(openButton).performClick()
        compose.onNodeWithTag("locality_search").performTextInput(query)
        androidx.test.espresso.Espresso.closeSoftKeyboard()
        waitFor(tag)
        compose.onNodeWithTag(tag).performScrollTo().assertIsDisplayed().performClick()
        compose.waitUntil(30_000) { PrefsManager.hasConfirmedPlace(context) }
    }

    private fun tunisFix() = Location("test").apply {
        latitude = 36.8428
        longitude = 10.1465
        time = System.currentTimeMillis()
        accuracy = 30f
    }

    @NeedsCoarseLocation
    @Test fun temporaryTimesOpenPrayerWithoutSilenceSetupAndSurviveRecreation() {
        continueWithoutSilence()
        waitFor("onboarding_permissions")
        assertEquals(0, locationReads.get())
        tapOnboardingAction("onboarding_use_location")
        compose.waitUntil(10_000) { locationReads.get() > 0 }
        val later = compose.onNodeWithTag("onboarding_choose_place_later").assertIsEnabled()
            .fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        // Force the pending fix to return in the same frame as the footer tap.
        compose.runOnIdle {
            assertTrue(later())
            fix.complete(tunisFix())
        }
        waitFor("provisional_place_banner")
        compose.onNodeWithTag("onboarding_silence").assertDoesNotExist()
        scenario.recreate()
        waitFor("provisional_place_banner")
        compose.onNodeWithTag("onboarding_place").assertDoesNotExist()
        assertFalse(PrefsManager.isFirstRunSilencePending(context))
        compose.onNodeWithTag("onboarding_silence").assertDoesNotExist()
        compose.onNodeWithTag("onboarding_quran_downloads").assertDoesNotExist()
        assertTrue(PrefsManager.isPlaceProvisional(context))
        assertFalse(PrefsManager.isAutomaticSilenceRequested(context))
        assertFalse(MosqueSilenceSettings.backgroundDisclosureAccepted(context))
        assertTrue(locationReads.get() > 0)
        assertTrue("Unexpected system request: $permissionLaunches", permissionLaunches.isEmpty())
        selectRow("Paris", "city_row_2988507")
        compose.onNodeWithTag("provisional_place_banner").assertDoesNotExist()
        compose.onNodeWithTag("onboarding_silence").assertDoesNotExist()
    }

    @AfterCitySelection
    @Test fun confirmedCityOpensUnfinishedSilenceOfferAndRoutesOnlyTheChosenSetup() {
        // This activity has no saved bundle; the place was confirmed by an earlier launch.
        waitFor("onboarding_silence")
        compose.onNodeWithTag("onboarding_place").assertDoesNotExist()
        val modes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            compose.onNodeWithTag("silence_method_mosque").assertIsSelected()
            AutomaticSilenceMode.entries
        } else {
            compose.onNodeWithTag("silence_method_time").assertIsSelected()
            listOf(AutomaticSilenceMode.TIME_ONLY)
        }
        val launches = CopyOnWriteArrayList<Intent>()
        val monitor = object : Instrumentation.ActivityMonitor() {
            override fun onStartActivity(intent: Intent): Instrumentation.ActivityResult? {
                if (intent.component?.className != MosqueSettingsActivity::class.java.name) return null
                launches += Intent(intent)
                return Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null)
            }
        }
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.addMonitor(monitor)
        try {
            modes.forEachIndexed { index, mode ->
                val tag = if (mode == AutomaticSilenceMode.TIME_ONLY) "silence_method_time" else "silence_method_mosque"
                compose.onNodeWithTag(tag).performScrollTo().performClick().assertIsSelected()
                if (mode == AutomaticSilenceMode.TIME_AND_MOSQUE) {
                    scenario.recreate()
                    waitFor("onboarding_silence")
                    compose.onNodeWithTag(tag).assertIsSelected()
                }
                assertEquals(index, launches.size)
                assertFalse(PrefsManager.isAutomaticSilenceRequested(context))
                tapOnboardingAction("onboarding_silence_setup")
                compose.waitUntil(10_000) { launches.size == index + 1 }
                val expected = MosqueSettingsActivity.onboardingIntent(context, mode)
                assertEquals(expected.action, launches[index].action)
                assertEquals(mode.name, launches[index].getStringExtra("onboarding_mode"))
                waitFor("onboarding_silence_setup")
                assertTrue(PrefsManager.isFirstRunSilencePending(context))
                assertFalse(PrefsManager.isAutomaticSilenceRequested(context))
                assertFalse(MosqueSilenceSettings.backgroundDisclosureAccepted(context))
            }
            continueWithoutSilence()
            waitFor(TestTags.LOCATION_PICKER)
            assertFalse(PrefsManager.isFirstRunSilencePending(context))
            assertEquals(0, locationReads.get())
            assertTrue("Unexpected system request: $permissionLaunches", permissionLaunches.isEmpty())
        } finally {
            instrumentation.removeMonitor(monitor)
        }
    }

    @AfterCitySelection
    @Test fun editingASavedPrayerRuleAfterOptOutKeepsAutomaticSilencingOff() {
        waitFor("onboarding_silence")
        continueWithoutSilence()
        waitFor("today_time_FAJR")
        compose.onNodeWithTag("today_time_FAJR").performScrollTo().performClick()
        val inclusion = compose.onNodeWithContentDescription(
            context.getString(R.string.prayer_silence_switch_desc, context.getString(R.string.prayer_fajr)),
        )
        inclusion.performScrollTo().assertIsOn().performClick().assertIsOff()
        inclusion.performClick().assertIsOn()
        assertTrue(PrefsManager.isPrayerSilenceEnabled(context, Prayer.FAJR))
        assertFalse(PrefsManager.isAutomaticSilenceRequested(context))
        assertTrue("Unexpected system request: $permissionLaunches", permissionLaunches.isEmpty())
    }

    private fun leaveTravelPickerForAlarms() {
        waitFor("locality_search")
        compose.onNodeWithTag("locality_search").assertIsDisplayed()
        compose.onNodeWithTag("onboarding_silence").assertDoesNotExist()
        compose.onNodeWithTag("onboarding_quran_downloads").assertDoesNotExist()
        androidx.test.espresso.Espresso.closeSoftKeyboard()
        androidx.test.espresso.Espresso.pressBack()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("locality_search").fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithTag(TestTags.LOCATION_PICKER).assertExists()
        compose.onNodeWithTag("onboarding_silence").assertDoesNotExist()
        compose.onNodeWithTag("onboarding_quran_downloads").assertDoesNotExist()
        compose.onNodeWithTag(TestTags.MAIN_TAB_ALARMS).performClick()
        compose.onNodeWithTag(TestTags.LOCATION_PICKER).assertDoesNotExist()
    }

    @CityPickerLink
    @AfterCitySelection
    @Test fun travelCityLinkDefersTheSilenceOfferOnlyForThatPrayerVisit() {
        leaveTravelPickerForAlarms()
        assertTrue(PrefsManager.isFirstRunSilencePending(context))
        compose.onNodeWithTag(TestTags.MAIN_TAB_TODAY).performClick()
        waitFor("onboarding_silence")
        compose.onNodeWithTag("locality_search").assertDoesNotExist()
        assertFalse(PrefsManager.isAutomaticSilenceRequested(context))
        assertEquals(0, locationReads.get())
        assertTrue("Unexpected system request: $permissionLaunches", permissionLaunches.isEmpty())
    }

    @CityPickerLink
    @AfterCitySelection(completedSilence = true)
    @Test fun oldQuranOfferDoesNotReturnAfterACityPickerVisit() {
        leaveTravelPickerForAlarms()
        compose.onNodeWithTag(TestTags.MAIN_TAB_TODAY).performClick()
        waitFor(TestTags.LOCATION_PICKER)
        compose.onNodeWithTag("locality_search").assertDoesNotExist()
        assertTrue("Unexpected system request: $permissionLaunches", permissionLaunches.isEmpty())
    }

    @CityPickerLink
    @NeedsCoarseLocation
    @Test fun firstRunCityLinkOpensPickerWithoutStartingAGpsLookup() {
        waitFor("locality_search")
        assertTrue(PrefsManager.isPlaceProvisional(context))
        assertEquals(0, locationReads.get())
        assertTrue("Unexpected system request: $permissionLaunches", permissionLaunches.isEmpty())
        compose.onNodeWithTag("onboarding_silence").assertDoesNotExist()
    }

    @NeedsCoarseLocation
    @Test fun explicitGpsLookupSurvivesRotationAndSavesWithoutConfirmation() {
        openPermissionsWithTimeSilencing()
        tapOnboardingAction("onboarding_use_location")
        waitFor("onboarding_place_status")
        assertTrue(PrefsManager.isFirstLaunch(context))
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)
                .filterIsInstance<MosqueSettingsActivity>().single().recreate()
        }
        waitFor("onboarding_place_status")
        fix.complete(tunisFix())
        waitFor("onboarding_postpone_silence")
        compose.onNodeWithTag("onboarding_permissions").assertIsDisplayed()
        compose.onNodeWithTag("onboarding_place").assertDoesNotExist()
        compose.onNodeWithTag("onboarding_use_location").assertDoesNotExist()
        assertTrue(PrefsManager.getLocationSelection(context).fromGps)
        assertFalse(PrefsManager.isPlaceProvisional(context))
        assertTrue("Unexpected system request: $permissionLaunches", permissionLaunches.isEmpty())
        tapOnboardingAction("onboarding_postpone_silence")
        waitFor(TestTags.LOCATION_PICKER)
    }

    @Test fun mosqueSetupNeverNeedsPersonalAreasOrCitySelectionToContinue() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        waitFor("onboarding_silence")
        tapOnboardingAction("silence_method_mosque")
        tapOnboardingAction("onboarding_silence_setup")
        waitFor("onboarding_permissions")
        compose.waitUntil(20_000) {
            compose.onAllNodesWithText(context.getString(R.string.mosque_battery_settings)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("onboarding_choose_city").assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.mosque_add_area)).assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.mosque_catalogue_unavailable)).assertDoesNotExist()
        compose.onNodeWithTag("onboarding_activate_silence").assertDoesNotExist()
        compose.onNodeWithTag("onboarding_use_location").assertIsDisplayed()
        compose.onNodeWithTag("onboarding_choose_place_later").assertIsDisplayed().assertIsEnabled()
        tapOnboardingAction("onboarding_choose_place_later")
        waitFor("provisional_place_banner")
        scenario.recreate()
        waitFor("provisional_place_banner")
        assertTrue(PrefsManager.isPlaceProvisional(context))
        assertFalse(PrefsManager.isAutomaticSilenceRequested(context))
        assertFalse(PrefsManager.isFirstRunSilencePending(context))
        assertFalse(MosqueSilenceSettings.backgroundDisclosureAccepted(context))
        assertTrue(permissionLaunches.isEmpty())
        assertEquals(0, locationReads.get())
    }

    @NeedsCoarseLocation
    @Test fun unavailableFixKeepsRetryAndTemporaryTimesAvailable() {
        openPermissionsWithTimeSilencing()
        tapOnboardingAction("onboarding_use_location")
        fix.complete(null)
        waitFor("onboarding_retry_place")
        assertTrue(PrefsManager.isFirstLaunch(context))
        compose.onNodeWithTag("onboarding_choose_city").assertDoesNotExist()
        val reads = locationReads.get()
        tapOnboardingAction("onboarding_retry_place")
        compose.waitUntil(10_000) { locationReads.get() > reads }
        waitFor("onboarding_retry_place")
        tapOnboardingAction("onboarding_choose_place_later")
        waitFor("provisional_place_banner")
        assertFalse(PrefsManager.isAutomaticSilenceRequested(context))
        assertTrue(PrefsManager.isPlaceProvisional(context))
    }

    @NeedsCoarseLocation
    @Test fun gpsWithSilencingOffFinishesBothDecisionsTogether() {
        continueWithoutSilence()
        waitFor("onboarding_permissions")
        compose.onNodeWithTag("onboarding_choose_city").assertDoesNotExist()
        fix.complete(tunisFix())
        tapOnboardingAction("onboarding_use_location")
        waitFor(TestTags.LOCATION_PICKER)
        assertTrue(PrefsManager.hasConfirmedPlace(context))
        assertFalse(PrefsManager.isFirstRunSilencePending(context))
        assertFalse(PrefsManager.isAutomaticSilenceRequested(context))
        assertTrue(permissionLaunches.isEmpty())
        scenario.recreate()
        waitFor(TestTags.LOCATION_PICKER)
        compose.onNodeWithTag("onboarding_silence").assertDoesNotExist()
    }

    @NeedsCoarseLocation
    @Test fun mosqueSetupKeepsAnExitAfterGpsAndASeparatePrecisePermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        waitFor("onboarding_silence")
        tapOnboardingAction("silence_method_mosque")
        tapOnboardingAction("onboarding_silence_setup")
        waitFor("onboarding_permissions")
        fix.complete(tunisFix())
        tapOnboardingAction("onboarding_use_location")
        waitFor("onboarding_postpone_silence")
        assertTrue(PrefsManager.hasConfirmedPlace(context))
        assertFalse(PrefsManager.isAutomaticSilenceRequested(context))
        compose.onNodeWithTag("onboarding_choose_city").assertDoesNotExist()
        compose.onNodeWithTag("onboarding_choose_place_later").assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.mosque_add_area)).assertDoesNotExist()
        tapOnboardingAction("onboarding_postpone_silence")
        waitFor(TestTags.LOCATION_PICKER)
        assertFalse(PrefsManager.isFirstRunSilencePending(context))
        assertFalse(MosqueSilenceSettings.backgroundDisclosureAccepted(context))
        assertTrue(permissionLaunches.isEmpty())
    }
}
