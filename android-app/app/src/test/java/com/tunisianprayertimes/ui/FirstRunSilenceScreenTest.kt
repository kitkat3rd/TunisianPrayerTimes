package com.tunisianprayertimes.ui

import android.app.Activity
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResult
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.tunisianprayertimes.FirstRunPlaceChoice
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.R
import com.tunisianprayertimes.mosque.MosqueReportStore
import com.tunisianprayertimes.mosque.MosqueSettingsActivity
import com.tunisianprayertimes.mosque.MosqueSilenceSettings
import com.tunisianprayertimes.mosque.MosqueWalkSharing
import com.tunisianprayertimes.mosque.presence.AutomaticSilenceMode
import com.tunisianprayertimes.place.PrayerPlace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowAlarmManager

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ar-rTN-w360dp-h800dp-mdpi", application = Application::class)
class FirstRunSilenceScreenTest {
    @get:Rule val compose = createComposeRule()
    private val app: Application get() = ApplicationProvider.getApplicationContext()
    private val launches = mutableListOf<Intent>()
    private var finishes = 0
    private var pendingCode = 0
    private val registry = object : ActivityResultRegistry() {
        override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
            launches += input as Intent
            pendingCode = requestCode
        }
    }

    @Before fun chooseCity() {
        app.getSharedPreferences("prayer_silence_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        app.getSharedPreferences("mosque_silence_settings", Context.MODE_PRIVATE).edit().clear().commit()
        PrefsManager.initializeFirstRun(app)
        PrefsManager.completeFirstRun(app, FirstRunPlaceChoice.Browse(PrayerPlace.Inm(615), null))
        PrefsManager.setPlaceProvisional(app, false)
    }

    private fun show(fontScale: Float = 1f): StateRestorationTester {
        val restoration = StateRestorationTester(compose)
        val owner = object : ActivityResultRegistryOwner { override val activityResultRegistry = registry }
        restoration.setContent {
            CompositionLocalProvider(
                LocalActivityResultRegistryOwner provides owner,
                LocalDensity provides Density(LocalDensity.current.density, fontScale),
            ) {
                AndroidAppTheme { FirstRunSilenceScreen { finishes++ } }
            }
        }
        return restoration
    }

    @Test fun choosingAModeIsOnlyAPreviewAndCanBeSkippedAfterRotation() {
        val restoration = show()
        compose.onNodeWithTag("silence_method_time").assertIsSelected()
        compose.onNodeWithTag("silence_method_mosque").performScrollTo().performClick()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("silence_method_mosque").assertIsSelected()
        compose.onNodeWithText(app.getString(R.string.first_silence_decline)).performClick()
        assertEquals(1, finishes)
        assertTrue(launches.isEmpty())
        assertFalse(PrefsManager.isFirstRunSilencePending(app))
        assertFalse(PrefsManager.isAutomaticSilenceRequested(app))
        assertFalse(MosqueSilenceSettings.backgroundDisclosureAccepted(app))
        assertEquals(AutomaticSilenceMode.TIME_ONLY, MosqueSilenceSettings.mode(app))
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun skippingSilenceLeavesBothAutomaticReportsAndWalkSharingOff() {
        show()
        compose.onNodeWithTag("onboarding_contribution").assertIsOff().assertIsDisplayed()
        compose.onNodeWithText(app.getString(R.string.mr_share_walks)).assertDoesNotExist()
        compose.onNodeWithText(app.getString(R.string.mr_effect)).assertIsDisplayed()
        compose.saveSettingsPreview("reporting-preview/onboarding-default")
        compose.onNodeWithTag("onboarding_silence_continue").performClick()
        assertFalse(MosqueReportStore.enabled(app))
        assertEquals(0L, MosqueWalkSharing.since(app))
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "ar-rTN-w320dp-h700dp-mdpi")
    fun contributionCanBeTurnedOffAtLargeTextBeforeOpeningSetup() {
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        MosqueReportStore.get(app).put("participation", MosqueReportStore.FIRST_PARTY_ON)
        val restoration = show(fontScale = 2f)
        val toggle = compose.onNodeWithTag("onboarding_contribution")
        toggle.performScrollTo().assertIsDisplayed().assertIsOn().performClick().assertIsOff()
        compose.saveSettingsPreview("reporting-preview/onboarding-large")
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("onboarding_contribution").assertIsOff()
        compose.onNodeWithTag("onboarding_silence_setup").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(1, launches.size)
        assertFalse(MosqueReportStore.enabled(app))
        compose.onNodeWithTag("onboarding_silence_continue").performScrollTo().assertIsDisplayed()
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun legacyOnChoiceDoesNotEnableFirstPartyReporting() {
        MosqueReportStore.get(app).put("participation", "on")
        show()
        compose.onNodeWithTag("onboarding_contribution").assertIsOff()
        compose.onNodeWithTag("onboarding_silence_continue").performClick()
        assertFalse(MosqueReportStore.enabled(app))
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun addingPublicBoundaryReportsPreservesTheExistingReportingChoiceAndPendingCounts() {
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        val store = MosqueReportStore.get(app)
        store.put("participation", MosqueReportStore.FIRST_PARTY_ON)
        store.addAppCounts("onboarding", "2026-12-09", 156, mapOf("started" to 1))
        show()

        val upgrade = app.getString(R.string.mr_add_boundary_reports)
        compose.onNodeWithTag("onboarding_contribution").assertIsOn()
        compose.onNodeWithText(upgrade).performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithText(app.getString(R.string.mr_boundary_agreement_detail)).assertIsDisplayed()
        compose.saveSettingsPreview("reporting-preview/upgrade-boundary")
        compose.onNodeWithText(app.getString(R.string.mr_keep_previous_reports)).performClick()
        assertTrue(MosqueReportStore.enabled(app))
        assertFalse(MosqueReportStore.publicBoundaryEnabled(app))

        compose.onNodeWithText(upgrade).performSemanticsAction(SemanticsActions.OnClick)
        compose.onNode(hasText(upgrade) and hasClickAction() and hasAnyAncestor(isDialog())).performClick()
        assertTrue(MosqueReportStore.publicBoundaryEnabled(app))
        assertEquals(1, store.keys("SELECT feature FROM app_counts WHERE feature='onboarding'").size)
        compose.onNodeWithText(upgrade).assertDoesNotExist()
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun explicitConsentForOlderReportsRequiresConfirmationForFirstPartyReporting() {
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        MosqueReportStore.get(app).put("participation", "explicit_on")
        show()

        val toggle = compose.onNodeWithTag("onboarding_contribution")
        toggle.assertIsOff()
        val infoDescription = app.getString(R.string.info_about_topic, app.getString(R.string.mr_data_info))
        compose.onNodeWithContentDescription(infoDescription, useUnmergedTree = true).performClick()
        compose.onNodeWithText(app.getString(R.string.mr_data_detail)).assertIsDisplayed()
        compose.onNodeWithText(app.getString(R.string.prayer_control_close)).performClick()
        assertFalse(MosqueReportStore.enabled(app))

        toggle.performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithText(app.getString(R.string.mr_keep_telemetry_off)).performClick()
        toggle.assertIsOff()
        assertFalse(MosqueReportStore.enabled(app))

        toggle.performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithText(app.getString(R.string.mr_enable_telemetry)).performClick()
        toggle.assertIsOn()
        assertTrue(MosqueReportStore.enabled(app))
        val store = MosqueReportStore.get(app)
        store.queue("metrics", org.json.JSONObject(), System.currentTimeMillis())
        store.queue(MosqueReportStore.APP_METRICS, org.json.JSONObject(), System.currentTimeMillis())
        toggle.performSemanticsAction(SemanticsActions.OnClick).assertIsOff()
        assertFalse(MosqueReportStore.enabled(app))
        assertTrue(store.keys("SELECT id FROM outbox WHERE kind IN ('metrics', ?)", MosqueReportStore.APP_METRICS).isEmpty())
        assertEquals(0L, MosqueWalkSharing.since(app))
    }

    @Test fun cancelFromMosqueSetupReturnsToTheChosenModeWithoutEnabling() {
        show()
        compose.onNodeWithTag("silence_method_mosque").performScrollTo().performClick()
        compose.onNodeWithTag("onboarding_silence_setup").performClick()
        val expected = MosqueSettingsActivity.onboardingIntent(app, AutomaticSilenceMode.TIME_AND_MOSQUE)
        assertEquals(expected.component, launches.single().component)
        assertEquals(expected.action, launches.single().action)
        for (key in requireNotNull(expected.extras).keySet()) {
            assertEquals(expected.getStringExtra(key), launches.single().getStringExtra(key))
        }
        compose.runOnIdle { registry.dispatchResult(pendingCode, ActivityResult(Activity.RESULT_CANCELED, null)) }
        compose.onNodeWithText(app.getString(R.string.first_silence_off)).assertExists()
        compose.onNodeWithTag("silence_method_mosque").assertIsSelected()
        assertFalse(PrefsManager.isAutomaticSilenceRequested(app))
        assertEquals(0, finishes)
    }

    @Test fun successfulActivationFinishesDirectlyOnlyWithSavedMatchingIntent() {
        show()
        compose.onNodeWithTag("onboarding_silence_setup").performClick()
        compose.runOnIdle { registry.dispatchResult(pendingCode, ActivityResult(Activity.RESULT_OK, null)) }
        assertEquals(0, finishes)
        compose.onNodeWithTag("onboarding_silence_setup").performClick()
        compose.runOnIdle {
            shadowOf(app.getSystemService(NotificationManager::class.java)).setNotificationPolicyAccessGranted(true)
            ShadowAlarmManager.setCanScheduleExactAlarms(true)
            PrefsManager.setEnabled(app, true)
            registry.dispatchResult(pendingCode, ActivityResult(Activity.RESULT_OK, null))
        }
        assertEquals(1, finishes)
    }

    @Test fun decliningAnIncompleteSavedRequestTurnsItOffAndOpensTheTimetable() {
        shadowOf(app.getSystemService(NotificationManager::class.java)).setNotificationPolicyAccessGranted(false)
        PrefsManager.setEnabled(app, true)
        val dnd = app.getString(R.string.mosque_needs_dnd)
        show()
        compose.waitUntil(5_000) { compose.onAllNodesWithText(dnd, substring = true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(app.getString(R.string.first_silence_resume)).assertExists()
        compose.onNodeWithText(app.getString(R.string.first_silence_turn_off)).assertIsDisplayed()
        compose.onNodeWithTag("onboarding_silence_continue").performClick()
        assertEquals(1, finishes)
        assertFalse(PrefsManager.isAutomaticSilenceRequested(app))
        assertFalse(PrefsManager.isFirstRunSilencePending(app))
        assertTrue(launches.isEmpty())
    }

    @Test @Config(qualifiers = "ar-rTN-w640dp-h320dp-land-mdpi")
    fun shallowWindowCanScrollFromTheMethodChoicesToBothActions() {
        show()
        compose.onNodeWithTag("silence_method_mosque").performScrollTo().performClick().assertIsSelected()
        compose.onNodeWithTag("onboarding_silence_setup").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("onboarding_silence_continue").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(launches.isEmpty())
        assertEquals(1, finishes)
    }

    @Test fun provisionalCityCanDeferWithoutEnablingOrConfirmingIt() {
        PrefsManager.setPlaceProvisional(app, true)
        show()
        compose.onNodeWithTag("onboarding_silence_setup").performClick()
        compose.onNodeWithTag("feature_cancel_place").performClick()
        compose.onNodeWithTag("onboarding_silence_continue").performClick()
        assertTrue(launches.isEmpty())
        assertFalse(PrefsManager.hasConfirmedPlace(app))
        assertFalse(PrefsManager.isAutomaticSilenceRequested(app))
        assertEquals(1, finishes)
    }

    @Test @Config(sdk = [28]) fun androidNineExplainsThatMosqueSilenceIsUnavailable() {
        show()
        compose.onNodeWithTag("silence_method_mosque").assertIsNotSelected().assertIsNotEnabled()
        compose.onNodeWithTag("silence_method_time").assertIsSelected()
        assertTrue(launches.isEmpty())
    }
}
