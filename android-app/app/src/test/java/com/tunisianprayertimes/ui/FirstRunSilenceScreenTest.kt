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
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.Density
import androidx.core.app.ActivityOptionsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import com.tunisianprayertimes.FirstRunPlaceChoice
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.R
import com.tunisianprayertimes.mosque.MosqueSettingsActivity
import com.tunisianprayertimes.mosque.MosqueSilenceSettings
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
    private val motion = object : MotionDurationScale {
        override var scaleFactor = 1f
    }
    @get:Rule val compose = createComposeRule(effectContext = motion)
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

    private fun show(fontScale: Float = 1f, lifecycleOwner: LifecycleOwner? = null): StateRestorationTester {
        val restoration = StateRestorationTester(compose)
        val owner = object : ActivityResultRegistryOwner { override val activityResultRegistry = registry }
        restoration.setContent {
            CompositionLocalProvider(
                LocalActivityResultRegistryOwner provides owner,
                LocalLifecycleOwner provides (lifecycleOwner ?: LocalLifecycleOwner.current),
                LocalDensity provides Density(LocalDensity.current.density, fontScale),
            ) {
                AndroidAppTheme { FirstRunSilenceScreen { finishes++ } }
            }
        }
        return restoration
    }

    @Test fun visitRestoresInTheOfficeAndReplayStartsOnTheRoadWithoutChangingTheSelection() {
        compose.mainClock.autoAdvance = false
        val restoration = show()
        compose.mainClock.advanceTimeBy(400)
        assertScene(R.string.first_silence_mosque_description, R.string.first_silence_audible)
        compose.onNodeWithTag("silence_method_mosque").assertIsSelected()
        compose.mainClock.advanceTimeBy(2_600)
        assertScene(R.string.first_silence_mosque_description, R.string.mosque_demo_arrival)
        compose.mainClock.advanceTimeBy(5_800)
        assertScene(R.string.first_silence_mosque_description, R.string.first_silence_restored)
        compose.mainClock.advanceTimeBy(1_500)
        assertScene(R.string.first_silence_office_description, R.string.first_silence_audible)
        restoration.emulateSavedInstanceStateRestore()
        compose.mainClock.advanceTimeBy(200)
        assertScene(R.string.first_silence_office_description, R.string.first_silence_audible)
        compose.mainClock.advanceTimeBy(5_000)
        assertScene(R.string.first_silence_office_description, R.string.first_silence_office_end)
        replay()
        assertScene(R.string.first_silence_mosque_description, R.string.first_silence_audible)
        compose.onNodeWithTag("silence_method_mosque").assertIsSelected()
        assertTrue(launches.isEmpty())
        assertFalse(PrefsManager.isAutomaticSilenceRequested(app))
    }

    @Test fun timeOnlyMutesOnTheRoadUntilTheEndAndAlsoAtWork() {
        compose.mainClock.autoAdvance = false
        show()
        compose.mainClock.advanceTimeBy(400)
        choose("silence_method_time")
        assertScene(R.string.first_silence_time_description, R.string.first_silence_audible)
        compose.mainClock.advanceTimeBy(1_400)
        assertScene(R.string.first_silence_time_description, R.string.first_silence_started)
        compose.mainClock.advanceTimeBy(7_500)
        assertScene(R.string.first_silence_time_description, R.string.first_silence_still_muted)
        compose.mainClock.advanceTimeBy(1_900)
        assertScene(R.string.first_silence_time_description, R.string.first_silence_ended)
        compose.mainClock.advanceTimeBy(3_900)
        assertScene(R.string.first_silence_time_office_description, R.string.mosque_demo_arrival)
        compose.mainClock.advanceTimeBy(2_500)
        assertScene(R.string.first_silence_time_office_description, R.string.first_silence_ended)
        choose("silence_method_mosque")
        assertScene(R.string.first_silence_mosque_description, R.string.first_silence_audible)
        assertTrue(launches.isEmpty())
        assertFalse(PrefsManager.isAutomaticSilenceRequested(app))
        assertFalse(MosqueSilenceSettings.backgroundDisclosureAccepted(app))
    }

    @Test fun returningFromSetupResumesTheVisitAtTheSamePoint() {
        compose.mainClock.autoAdvance = false
        val owner = object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry(this)
        }
        compose.runOnIdle { owner.lifecycle.currentState = Lifecycle.State.RESUMED }
        show(lifecycleOwner = owner)
        compose.mainClock.advanceTimeBy(4_000)
        assertScene(R.string.first_silence_mosque_description, R.string.mosque_demo_arrival)
        compose.runOnIdle { owner.lifecycle.currentState = Lifecycle.State.STARTED }
        compose.mainClock.advanceTimeBy(18_000)
        compose.runOnIdle { owner.lifecycle.currentState = Lifecycle.State.RESUMED }
        compose.mainClock.advanceTimeBy(300)
        assertScene(R.string.first_silence_mosque_description, R.string.mosque_demo_arrival)
        compose.mainClock.advanceTimeBy(4_500)
        assertScene(R.string.first_silence_mosque_description, R.string.first_silence_restored)
    }

    @Test fun quickChangesLeaveOneReplayActionAndDoNotMoveTheControls() {
        compose.mainClock.autoAdvance = false
        show()
        compose.mainClock.advanceTimeBy(3_200)
        val controls = listOf("silence_method_mosque", "silence_method_time", "silence_method_none", "onboarding_silence_setup")
        val bounds = controls.map { compose.onNodeWithTag(it).getBoundsInRoot() }
        for (index in listOf(2, 1, 0, 2, 1)) {
            compose.onNodeWithTag(controls[index]).performClick()
            compose.mainClock.advanceTimeBy(64)
            compose.onNodeWithTag(controls[index]).assertIsSelected()
            assertEquals(bounds, controls.map { compose.onNodeWithTag(it).getBoundsInRoot() })
        }
        compose.mainClock.advanceTimeBy(1_500)
        compose.onNodeWithTag("onboarding_manual_replay").assertDoesNotExist()
        assertScene(R.string.first_silence_time_description, R.string.first_silence_started)
        replay()
        assertScene(R.string.first_silence_time_description, R.string.first_silence_audible)
        assertTrue(launches.isEmpty())
    }

    @Test fun reducedMotionStepsThroughStillExamplesAndKeepsTheManualHint() {
        motion.scaleFactor = 0f
        show()
        assertScene(R.string.first_silence_mosque_description, R.string.mosque_demo_arrival)
        replay()
        assertScene(R.string.first_silence_mosque_description, R.string.first_silence_restored)
        replay()
        assertScene(R.string.first_silence_office_description, R.string.first_silence_audible)
        choose("silence_method_time")
        replay()
        assertScene(R.string.first_silence_time_description, R.string.first_silence_still_muted)
        choose("silence_method_none")
        preview(R.string.first_silence_manual_hint).assertIsDisplayed()
        compose.onNodeWithTag("onboarding_manual_replay").assertDoesNotExist()
        assertTrue(launches.isEmpty())
    }

    private fun assertScene(description: Int, caption: Int) {
        compose.onNodeWithTag("onboarding_silence_scene").assertIsDisplayed()
            .assertContentDescriptionEquals(app.getString(description))
        compose.onNodeWithTag("onboarding_silence_caption").assertIsDisplayed().assertTextEquals(app.getString(caption))
    }

    private fun replay() {
        compose.onNodeWithTag("onboarding_silence_replay").performClick()
        compose.mainClock.advanceTimeBy(300)
    }

    private fun preview(caption: Int) = compose.onNodeWithText(app.getString(caption))

    private fun choose(tag: String) {
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick) { assertTrue(it()) }
        compose.mainClock.advanceTimeBy(250)
        compose.onNodeWithTag(tag).assertIsSelected()
    }

    @Test fun choosingAModeIsOnlyAPreviewAndCanBeSkippedAfterRotation() {
        val restoration = show()
        compose.onNodeWithTag("silence_method_mosque").assertIsSelected()
        compose.onNodeWithTag("silence_method_time").performScrollTo().performClick()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("silence_method_time").assertIsSelected()
        compose.onNodeWithTag("silence_method_none").performClick()
        compose.onNodeWithTag("onboarding_silence_setup").performClick()
        assertEquals(1, finishes)
        assertTrue(launches.isEmpty())
        assertFalse(PrefsManager.isFirstRunSilencePending(app))
        assertFalse(PrefsManager.isAutomaticSilenceRequested(app))
        assertFalse(MosqueSilenceSettings.backgroundDisclosureAccepted(app))
        assertEquals(AutomaticSilenceMode.TIME_ONLY, MosqueSilenceSettings.mode(app))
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
        compose.onNodeWithTag("onboarding_silence_status").assertDoesNotExist()
        compose.onNodeWithTag("onboarding_silence_setup").assertIsDisplayed()
        compose.onNodeWithTag("silence_method_mosque").assertIsSelected()
        assertFalse(PrefsManager.isAutomaticSilenceRequested(app))
        assertEquals(0, finishes)
    }

    @Test fun successfulActivationFinishesDirectlyOnlyAfterTheSavedSetupCompletes() {
        show()
        compose.onNodeWithTag("onboarding_silence_setup").performClick()
        compose.runOnIdle { registry.dispatchResult(pendingCode, ActivityResult(Activity.RESULT_OK, null)) }
        assertEquals(0, finishes)
        compose.onNodeWithTag("onboarding_silence_setup").performClick()
        compose.runOnIdle {
            PrefsManager.finishFirstRunSilenceOffer(app)
            registry.dispatchResult(pendingCode, ActivityResult(Activity.RESULT_OK, null))
        }
        assertEquals(1, finishes)
    }

    @Test fun savedRequestWithAllGrantsStillOffersRetryUntilSchedulingCompletes() {
        shadowOf(app.getSystemService(NotificationManager::class.java)).setNotificationPolicyAccessGranted(true)
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        PrefsManager.setEnabled(app, true)
        show()
        compose.onNodeWithTag("onboarding_silence_setup").assertIsDisplayed().performClick()
        compose.onNodeWithTag("silence_method_mosque").assertDoesNotExist()
        preview(R.string.first_silence_mosque_preview).assertDoesNotExist()
        preview(R.string.first_silence_time_preview).assertDoesNotExist()
        assertEquals(1, launches.size)
        assertEquals(0, finishes)
        assertTrue(PrefsManager.isFirstRunSilencePending(app))
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun mainActionsAreVisibleOnTheInitialArabicPhoneScreen() {
        compose.mainClock.autoAdvance = false
        show()
        compose.mainClock.advanceTimeBy(4_250)
        preview(R.string.first_silence_mosque_preview).assertIsDisplayed()
        assertMainActionsVisible()
        compose.saveSettingsPreview("onboarding-preview/silence-default")
        compose.mainClock.advanceTimeBy(5_400)
        compose.saveSettingsPreview("onboarding-preview/silence-transition")
        compose.mainClock.advanceTimeBy(800)
        assertScene(R.string.first_silence_office_description, R.string.first_silence_audible)
        assertMainActionsVisible()
        compose.saveSettingsPreview("onboarding-preview/silence-office")
        choose("silence_method_time")
        compose.mainClock.advanceTimeBy(1_400)
        assertScene(R.string.first_silence_time_description, R.string.first_silence_started)
        assertMainActionsVisible("silence_method_time")
        compose.saveSettingsPreview("onboarding-preview/silence-time")
        choose("silence_method_none")
        compose.mainClock.advanceTimeBy(2_000)
        assertMainActionsVisible("silence_method_none")
        compose.onNodeWithTag("onboarding_manual_replay").assertIsDisplayed().performClick()
        compose.mainClock.advanceTimeBy(1_400)
        compose.saveSettingsPreview("onboarding-preview/silence-manual")
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "ar-rTN-w320dp-h700dp-mdpi")
    fun mainActionsAreVisibleWithoutScrollingWithDoubleSizeArabicText() {
        compose.mainClock.autoAdvance = false
        show(fontScale = 2f)
        compose.mainClock.advanceTimeBy(4_250)
        preview(R.string.first_silence_mosque_short).assertIsDisplayed()
        compose.saveSettingsPreview("onboarding-preview/silence-large")
        assertMainActionsVisible()
        compose.mainClock.advanceTimeBy(6_200)
        assertScene(R.string.first_silence_office_description, R.string.first_silence_audible)
        assertMainActionsVisible()
        compose.saveSettingsPreview("onboarding-preview/silence-office-large")
        choose("silence_method_none")
        compose.mainClock.advanceTimeBy(1_500)
        assertMainActionsVisible("silence_method_none")
        compose.saveSettingsPreview("onboarding-preview/silence-manual-large")
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "ar-rTN-w320dp-h640dp-mdpi")
    fun allThreeChoicesFitOnAShortPhoneAtDoubleTextSize() {
        compose.mainClock.autoAdvance = false
        show(fontScale = 2f)
        choose("silence_method_mosque")
        compose.mainClock.advanceTimeBy(4_000)
        compose.saveSettingsPreview("onboarding-preview/silence-short-selected")
        assertMainActionsVisible()
        choose("silence_method_time")
        compose.mainClock.advanceTimeBy(8_800)
        assertScene(R.string.first_silence_time_description, R.string.first_silence_still_muted)
        assertMainActionsVisible("silence_method_time")
        compose.saveSettingsPreview("onboarding-preview/silence-time-large")
        choose("silence_method_none")
        compose.mainClock.advanceTimeBy(1_500)
        assertMainActionsVisible("silence_method_none")
        compose.saveSettingsPreview("onboarding-preview/silence-manual-short")
    }

    private fun assertMainActionsVisible(selectedMethod: String = "silence_method_mosque") {
        compose.onNodeWithTag(selectedMethod).assertIsSelected()
        listOf(
            "onboarding_silence_title", "silence_method_time", "silence_method_mosque",
            "silence_method_none", "onboarding_silence_setup", "onboarding_contribution",
        ).forEach { tag ->
            val node = compose.onNodeWithTag(tag).assertIsDisplayed()
            val unclipped = node.getUnclippedBoundsInRoot()
            val visible = node.getBoundsInRoot()
            assertEquals(tag, (unclipped.bottom - unclipped.top).value, (visible.bottom - visible.top).value, 0.5f)
        }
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
    fun shallowWindowCanScrollFromTheMethodChoicesToContinue() {
        show()
        compose.onNodeWithTag("silence_method_mosque").performScrollTo().performClick().assertIsSelected()
        compose.onNodeWithTag("silence_method_none").performScrollTo().performClick().assertIsSelected()
        compose.onNodeWithTag("onboarding_silence_setup").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(launches.isEmpty())
        assertEquals(1, finishes)
    }

    @Test fun provisionalCityCanDeferWithoutEnablingOrConfirmingIt() {
        PrefsManager.setPlaceProvisional(app, true)
        show()
        compose.onNodeWithTag("onboarding_silence_setup").performClick()
        compose.onNodeWithTag("feature_cancel_place").performClick()
        compose.onNodeWithTag("silence_method_none").performClick()
        compose.onNodeWithTag("onboarding_silence_setup").performClick()
        assertTrue(launches.isEmpty())
        assertFalse(PrefsManager.hasConfirmedPlace(app))
        assertFalse(PrefsManager.isAutomaticSilenceRequested(app))
        assertEquals(1, finishes)
    }

    @Test @Config(sdk = [28]) fun androidNineExplainsThatMosqueSilenceIsUnavailable() {
        compose.mainClock.autoAdvance = false
        show()
        compose.mainClock.advanceTimeBy(400)
        assertScene(R.string.first_silence_time_description, R.string.first_silence_audible)
        compose.onNodeWithTag("silence_method_mosque").assertIsNotSelected().assertIsNotEnabled()
        compose.onNodeWithTag("silence_method_time").assertIsSelected()
        assertTrue(launches.isEmpty())
    }
}
