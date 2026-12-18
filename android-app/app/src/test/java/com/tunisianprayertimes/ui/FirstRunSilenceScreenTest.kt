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
import androidx.compose.ui.text.TextLayoutResult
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
import org.junit.Assert.assertNull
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

    @Test fun visitRestoresInsideTheMosqueThenShowsTheWorkerWhoStayedAtHisDesk() {
        compose.mainClock.autoAdvance = false
        val restoration = show()
        val start = compose.mainClock.currentTime
        advanceVisitTo(start, 1_200)
        assertPhoneTime("12:45")
        preview(R.string.first_silence_outside).assertIsDisplayed()
        assertScene(R.string.first_silence_mosque_description, R.string.first_silence_audible)
        compose.onNodeWithTag("silence_method_mosque").assertIsSelected()
        advanceVisitTo(start, previewArrivalMs - 400)
        preview(R.string.first_silence_outside).assertIsDisplayed()
        assertScene(R.string.first_silence_mosque_description, R.string.first_silence_audible)
        advanceVisitTo(start, previewArrivalMs + 450)
        preview(R.string.first_silence_mosque_preview).assertIsDisplayed()
        assertScene(R.string.first_silence_mosque_description, R.string.mosque_demo_arrival)
        advanceVisitTo(start, previewPrayerStartMs + 700)
        assertPhoneTime("13:01")
        assertScene(R.string.first_silence_mosque_description, R.string.mosque_demo_arrival)
        restoration.emulateSavedInstanceStateRestore()
        compose.mainClock.advanceTimeBy(200)
        assertScene(R.string.first_silence_mosque_description, R.string.mosque_demo_arrival)
        advanceVisitTo(start, previewDepartureMs + 550)
        assertScene(R.string.first_silence_mosque_description, R.string.first_silence_restored)
        advanceVisitTo(start, MOSQUE_PREVIEW_DURATION_MS + OFFICE_PRAYER_MS)
        preview(R.string.first_silence_outside).assertIsDisplayed()
        assertScene(R.string.first_silence_office_description, R.string.first_silence_audible)
        restoration.emulateSavedInstanceStateRestore()
        compose.mainClock.advanceTimeBy(300)
        assertScene(R.string.first_silence_office_description, R.string.first_silence_audible)
        advanceVisitTo(start, MOSQUE_DEMO_DURATION_MS + 300)
        assertPhoneTime("13:15")
        assertScene(R.string.first_silence_office_description, R.string.first_silence_never_muted)
        replay()
        assertPhoneTime("12:45")
        assertScene(R.string.first_silence_mosque_description, R.string.first_silence_audible)
        preview(R.string.first_silence_outside).assertIsDisplayed()
        compose.onNodeWithTag("silence_method_mosque").assertIsSelected()
        assertTrue(launches.isEmpty())
        assertFalse(PrefsManager.isAutomaticSilenceRequested(app))
    }

    @Test fun timeOnlyMutesAtWorkAndStaysMutedAfterLeavingTheMosque() {
        compose.mainClock.autoAdvance = false
        show()
        compose.mainClock.advanceTimeBy(400)
        val start = compose.mainClock.currentTime
        choose("silence_method_time")
        assertPhoneTime("12:44")
        assertScene(R.string.first_silence_time_description, R.string.first_silence_audible)
        advanceVisitTo(start, previewLeaveWorkMs - 150)
        assertPhoneTime("12:45")
        preview(R.string.first_silence_outside).assertIsDisplayed()
        assertScene(R.string.first_silence_time_description, R.string.first_silence_started, "12:45")
        advanceVisitTo(start, 3_600)
        preview(R.string.first_silence_outside).assertIsDisplayed()
        assertScene(R.string.first_silence_time_description, R.string.mosque_demo_arrival)
        advanceVisitTo(start, previewDepartureMs + 550)
        assertScene(R.string.first_silence_time_description, R.string.first_silence_still_muted)
        advanceVisitTo(start, previewBackAtWorkMs + 1_000)
        assertScene(R.string.first_silence_time_description, R.string.first_silence_last_minute)
        advanceVisitTo(start, previewPeriodEndMs - 100)
        assertPhoneTime("13:14")
        assertScene(R.string.first_silence_time_description, R.string.first_silence_last_minute)
        advanceVisitTo(start, previewPeriodEndMs + 450)
        assertPhoneTime("13:15")
        preview(R.string.first_silence_outside).assertIsDisplayed()
        assertScene(R.string.first_silence_time_description, R.string.first_silence_ended, "13:15")
        advanceVisitTo(start, TIME_PREVIEW_DURATION_MS + OFFICE_PRAYER_MS)
        preview(R.string.first_silence_outside).assertIsDisplayed()
        assertScene(R.string.first_silence_time_office_description, R.string.mosque_demo_arrival)
        advanceVisitTo(start, TIME_PREVIEW_DURATION_MS + OFFICE_DURATION_MS)
        assertPhoneTime("13:15")
        assertScene(R.string.first_silence_time_office_description, R.string.first_silence_restored)
        choose("silence_method_mosque")
        assertScene(R.string.first_silence_mosque_description, R.string.first_silence_audible)
        assertTrue(launches.isEmpty())
        assertFalse(PrefsManager.isAutomaticSilenceRequested(app))
        assertFalse(MosqueSilenceSettings.backgroundDisclosureAccepted(app))
    }

    @Test fun stayingAtTheDeskOnlyMutesThePhoneInTimeModeDuringTheSameWindow() {
        assertEquals(12 * 60 + 44, officeMinuteAt(0f).toInt())
        assertEquals(12 * 60f + 45, officeMinuteAt(OFFICE_PERIOD_START_MS.toFloat()), 0f)
        assertEquals(13 * 60, officeMinuteAt(OFFICE_PRAYER_MS.toFloat()).toInt())
        assertEquals(13 * 60f + 15, officeMinuteAt(OFFICE_PERIOD_END_MS.toFloat()), 0f)
        for (ms in 0..OFFICE_DURATION_MS) {
            val t = ms.toFloat()
            val active = ms in OFFICE_PERIOD_START_MS until OFFICE_PERIOD_END_MS
            assertEquals(active, DhuhrExample.isActive(officeMinuteAt(t)))
            assertEquals(active, officePhoneAt(t, mosque = false).silenced)
            assertEquals(DemoPhoneState(false, 1f, 0f), officePhoneAt(t, mosque = true))
            if (ms > 0) assertTrue(officeMinuteAt(t) > officeMinuteAt(t - 1f))
        }
    }

    @Test fun clockAdvancesThroughoutBothExamplesAndKeepsTheScheduledBoundaries() {
        for (mosque in listOf(true, false)) {
            val duration = if (mosque) MOSQUE_PREVIEW_DURATION_MS else TIME_PREVIEW_DURATION_MS
            var previous = dhuhrMinuteAt(0f, mosque)
            for (ms in 1..duration) {
                val minute = dhuhrMinuteAt(ms.toFloat(), mosque)
                assertTrue("Clock stopped at $ms ms, mosque=$mosque", minute > previous)
                assertEquals(mosque || ms in previewPeriodStartMs until previewPeriodEndMs, DhuhrExample.isActive(minute))
                previous = minute
            }
        }
        assertEquals(12 * 60f + 45, dhuhrMinuteAt(previewPeriodStartMs.toFloat(), mosque = false), 0f)
    }

    @Test fun bothExamplesLeaveAt1245PrayFrom1300To1307AndExitAt1308() {
        for (mosque in listOf(true, false)) {
            fun minute(ms: Int) = dhuhrMinuteAt(ms.toFloat(), mosque)
            assertEquals(12 * 60 + 45, minute(previewFirstStepMs).toInt())
            assertEquals(12 * 60 + 45, minute(previewLeaveWorkMs).toInt())
            assertEquals(13 * 60f, minute(previewPrayerStartMs), 0f)
            assertEquals(13 * 60f + 7, minute(previewPrayerEndMs), 0f)
            assertEquals(13 * 60f + 8, minute(previewDepartureMs), 0f)
            assertTrue(cityWalkerAt(previewDepartureMs - 1f, mosque).phone.silenced)
            val outside = cityWalkerAt(previewDepartureMs.toFloat(), mosque)
            assertTrue(outside.position.y > MosqueDoor.y)
            assertEquals(!mosque, outside.phone.silenced)
        }
        assertEquals(13 * 60 + 9, dhuhrMinuteAt(MOSQUE_PREVIEW_DURATION_MS.toFloat(), mosque = true).toInt())
    }

    @Test fun lastMinuteOfTheTimedExamplePassesInsideTheOffice() {
        val atWork = cityWalkerAt(previewBackAtWorkMs.toFloat(), mosque = false).position
        assertTrue(atWork.y < OfficeDoor.y)
        assertEquals(13 * 60f + 14, dhuhrMinuteAt(previewBackAtWorkMs.toFloat(), mosque = false), 0f)
        for (ms in previewBackAtWorkMs until previewPeriodEndMs) {
            val minute = dhuhrMinuteAt(ms.toFloat(), mosque = false)
            assertEquals(13 * 60 + 14, minute.toInt())
            assertTrue(DhuhrExample.isActive(minute))
        }
        val end = dhuhrMinuteAt(previewPeriodEndMs.toFloat(), mosque = false)
        assertEquals(13 * 60 + 15, end.toInt())
        assertFalse(DhuhrExample.isActive(end))
        val after = cityWalkerAt(previewPeriodEndMs.toFloat(), mosque = false)
        assertEquals(atWork, after.position)
        assertEquals(0f, after.officeOpen, 0f)
        assertFalse(after.phone.silenced)
    }

    @Test fun returningFromSetupResumesTheVisitAtTheSamePoint() {
        compose.mainClock.autoAdvance = false
        val owner = object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry(this)
        }
        compose.runOnIdle { owner.lifecycle.currentState = Lifecycle.State.RESUMED }
        show(lifecycleOwner = owner)
        compose.mainClock.advanceTimeBy(previewPrayerStartMs.toLong() + 700)
        assertScene(R.string.first_silence_mosque_description, R.string.mosque_demo_arrival)
        compose.runOnIdle { owner.lifecycle.currentState = Lifecycle.State.STARTED }
        compose.mainClock.advanceTimeBy(MOSQUE_PREVIEW_DURATION_MS.toLong() + 1_000)
        compose.runOnIdle { owner.lifecycle.currentState = Lifecycle.State.RESUMED }
        compose.mainClock.advanceTimeBy(300)
        assertScene(R.string.first_silence_mosque_description, R.string.mosque_demo_arrival)
        compose.mainClock.advanceTimeBy((previewDepartureMs - previewPrayerStartMs).toLong())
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
            compose.waitForIdle()
            compose.mainClock.advanceTimeBy(64)
            compose.onNodeWithTag(controls[index]).assertIsSelected()
            if (index == 2) {
                compose.onNodeWithTag("onboarding_silence_replay").assertDoesNotExist()
                compose.onNodeWithTag("onboarding_silence_phone_time").assertDoesNotExist()
                compose.onNodeWithTag("onboarding_manual_replay").assertIsDisplayed()
            } else {
                compose.onNodeWithTag("onboarding_manual_replay").assertDoesNotExist()
                compose.onNodeWithTag("onboarding_silence_replay").assertIsDisplayed()
            }
            assertEquals(bounds, controls.map { compose.onNodeWithTag(it).getBoundsInRoot() })
        }
        compose.mainClock.advanceTimeBy(1_350)
        compose.onNodeWithTag("onboarding_manual_replay").assertDoesNotExist()
        assertScene(R.string.first_silence_time_description, R.string.first_silence_started, "12:45")
        replay()
        assertScene(R.string.first_silence_time_description, R.string.first_silence_audible)
        assertTrue(launches.isEmpty())
    }

    @Test fun reducedMotionStepsThroughStillExamplesAndKeepsTheManualHint() {
        motion.scaleFactor = 0f
        show()
        assertPhoneTime("12:45")
        assertScene(R.string.first_silence_mosque_description, R.string.first_silence_audible)
        replay()
        assertScene(R.string.first_silence_mosque_description, R.string.mosque_demo_arrival)
        replay()
        assertScene(R.string.first_silence_mosque_description, R.string.first_silence_restored)
        compose.onNodeWithTag("onboarding_silence_replay")
            .assertContentDescriptionEquals(app.getString(R.string.first_silence_show_office))
        replay()
        assertPhoneTime("13:00")
        assertScene(R.string.first_silence_office_description, R.string.first_silence_audible)
        replay()
        assertScene(R.string.first_silence_mosque_description, R.string.first_silence_audible)
        choose("silence_method_time")
        replay()
        assertScene(R.string.first_silence_time_description, R.string.first_silence_started, "12:45")
        replay()
        assertScene(R.string.first_silence_time_description, R.string.mosque_demo_arrival)
        replay()
        assertScene(R.string.first_silence_time_description, R.string.first_silence_still_muted)
        replay()
        assertScene(R.string.first_silence_time_description, R.string.first_silence_last_minute)
        replay()
        assertScene(R.string.first_silence_time_description, R.string.first_silence_ended, "13:15")
        replay()
        assertScene(R.string.first_silence_time_office_description, R.string.mosque_demo_arrival)
        replay()
        assertScene(R.string.first_silence_time_description, R.string.first_silence_audible)
        choose("silence_method_none")
        preview(R.string.first_silence_manual_hint).assertIsDisplayed()
        compose.onNodeWithTag("onboarding_manual_replay").assertDoesNotExist()
        assertTrue(launches.isEmpty())
    }

    private fun assertPhoneTime(time: String) {
        val scene = compose.onNodeWithTag("onboarding_silence_scene").getBoundsInRoot()
        val phone = compose.onNodeWithTag("onboarding_silence_phone").assertIsDisplayed().getBoundsInRoot()
        val digits = compose.onNodeWithTag("onboarding_silence_phone_time")
            .assertIsDisplayed().assertTextEquals(time).getBoundsInRoot()
        assertTrue("The phone must sit below the street", phone.top >= scene.bottom)
        assertTrue("Time outside the display", digits.left > phone.left && digits.right < phone.right &&
            digits.top > phone.top && digits.bottom < phone.bottom)
    }

    private fun assertScene(description: Int, caption: Int, vararg args: String) {
        compose.onNodeWithTag("onboarding_silence_scene").assertIsDisplayed()
            .assertContentDescriptionEquals(app.getString(description))
        compose.onNodeWithTag("onboarding_silence_caption").assertIsDisplayed().assertTextEquals(app.getString(caption, *args))
    }

    private fun advanceVisitTo(start: Long, elapsedMs: Int) {
        compose.mainClock.advanceTimeBy(start + elapsedMs - compose.mainClock.currentTime)
    }

    private fun replay() {
        compose.onNodeWithTag("onboarding_silence_replay").performClick()
        compose.waitForIdle()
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

    private fun captureVisit(large: Boolean) {
        val start = compose.mainClock.currentTime
        val suffix = if (large) "-large" else ""
        advanceVisitTo(start, 400)
        val scene = compose.onNodeWithTag("onboarding_silence_scene")
        val initialBounds = scene.getBoundsInRoot()
        fun capture(ms: Int, location: Int, sound: Int, name: String) {
            advanceVisitTo(start, ms)
            preview(location).assertIsDisplayed()
            assertScene(R.string.first_silence_mosque_description, sound)
            assertMainActionsVisible()
            assertEquals(initialBounds, scene.getBoundsInRoot())
            compose.saveSettingsPreview("onboarding-preview/silence-$name")
        }
        capture(1_200, R.string.first_silence_outside, R.string.first_silence_audible, "office$suffix")
        capture(3_600, R.string.first_silence_outside, R.string.first_silence_audible, "approach$suffix")
        capture(
            previewPrayerStartMs + 700,
            R.string.first_silence_mosque_preview,
            R.string.mosque_demo_arrival, if (large) "large" else "default",
        )
        capture(previewDepartureMs + 550, R.string.first_silence_outside, R.string.first_silence_restored, "outside$suffix")
        advanceVisitTo(start, MOSQUE_PREVIEW_DURATION_MS + OFFICE_PRAYER_MS)
        preview(R.string.first_silence_outside).assertIsDisplayed()
        assertScene(R.string.first_silence_office_description, R.string.first_silence_audible)
        assertMainActionsVisible()
        val officeBounds = compose.onNodeWithTag("onboarding_silence_scene").getBoundsInRoot()
        assertEquals(initialBounds, officeBounds)
        compose.saveSettingsPreview("onboarding-preview/silence-desk$suffix")
        advanceVisitTo(start, MOSQUE_DEMO_DURATION_MS)
        assertScene(R.string.first_silence_office_description, R.string.first_silence_never_muted)
        assertMainActionsVisible()
        assertEquals(officeBounds, compose.onNodeWithTag("onboarding_silence_scene").getBoundsInRoot())
        compose.saveSettingsPreview("onboarding-preview/silence-desk-end$suffix")
    }

    private fun captureTimedReturn(start: Long, suffix: String) {
        val scene = compose.onNodeWithTag("onboarding_silence_scene")
        val initialBounds = scene.getBoundsInRoot()
        advanceVisitTo(start, previewBackAtWorkMs + 1_200)
        assertScene(R.string.first_silence_time_description, R.string.first_silence_last_minute)
        assertMainActionsVisible("silence_method_time")
        assertEquals(initialBounds, scene.getBoundsInRoot())
        compose.saveSettingsPreview("onboarding-preview/silence-minute$suffix")
        advanceVisitTo(start, previewPeriodEndMs + 700)
        assertScene(R.string.first_silence_time_description, R.string.first_silence_ended, "13:15")
        assertMainActionsVisible("silence_method_time")
        assertEquals(initialBounds, scene.getBoundsInRoot())
        compose.saveSettingsPreview("onboarding-preview/silence-end$suffix")
        advanceVisitTo(start, TIME_PREVIEW_DURATION_MS + OFFICE_PRAYER_MS)
        assertScene(R.string.first_silence_time_office_description, R.string.mosque_demo_arrival)
        assertMainActionsVisible("silence_method_time")
        assertEquals(initialBounds, scene.getBoundsInRoot())
        compose.saveSettingsPreview("onboarding-preview/silence-desk-timed$suffix")
        advanceVisitTo(start, TIME_PREVIEW_DURATION_MS + OFFICE_DURATION_MS)
        assertScene(R.string.first_silence_time_office_description, R.string.first_silence_restored)
        assertMainActionsVisible("silence_method_time")
        assertEquals(initialBounds, scene.getBoundsInRoot())
        compose.saveSettingsPreview("onboarding-preview/silence-desk-timed-end$suffix")
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "ar-rTN-w360dp-h728dp-mdpi")
    fun intermediateTextSizeKeepsTheTimeRangeTogether() {
        compose.mainClock.autoAdvance = false
        show(fontScale = 1.3f)
        compose.mainClock.advanceTimeBy(1_200)
        assertMainActionsVisible()
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun mainActionsAreVisibleOnTheInitialArabicPhoneScreen() {
        compose.mainClock.autoAdvance = false
        show()
        captureVisit(large = false)
        val start = compose.mainClock.currentTime
        choose("silence_method_time")
        advanceVisitTo(start, previewLeaveWorkMs - 150)
        assertScene(R.string.first_silence_time_description, R.string.first_silence_started, "12:45")
        assertMainActionsVisible("silence_method_time")
        compose.saveSettingsPreview("onboarding-preview/silence-time")
        captureTimedReturn(start, "")
        choose("silence_method_none")
        compose.mainClock.advanceTimeBy(2_000)
        assertMainActionsVisible("silence_method_none")
        compose.onNodeWithTag("onboarding_manual_replay").assertIsDisplayed().performClick()
        compose.mainClock.advanceTimeBy(1_400)
        compose.saveSettingsPreview("onboarding-preview/silence-manual")
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "ar-rTN-w376dp-h766dp-mdpi")
    fun enlargedTextKeepsTheMosqueWalkReadableAlongsideAllControls() {
        compose.mainClock.autoAdvance = false
        show(fontScale = 1.8f)
        val start = compose.mainClock.currentTime
        advanceVisitTo(start, 3_850)
        val scene = compose.onNodeWithTag("onboarding_silence_scene")
        val bounds = scene.getBoundsInRoot()
        val width = (bounds.right - bounds.left).value
        val height = (bounds.bottom - bounds.top).value
        assertTrue("The map shrank to a thumbnail: $bounds", height >= width * 0.5f)
        val choice = compose.onNodeWithTag("silence_method_mosque").getBoundsInRoot()
        assertEquals(choice.left, bounds.left)
        assertEquals(choice.right, bounds.right)
        val phone = compose.onNodeWithTag("onboarding_silence_phone")
        val phoneBounds = phone.getBoundsInRoot()
        assertPhoneTime("12:51")
        assertMainActionsVisible()
        compose.onNodeWithTag("onboarding_contribution").assertIsDisplayed()
        compose.onNodeWithText(app.getString(R.string.mr_effect)).assertIsDisplayed()
        compose.onNodeWithText(app.getString(R.string.mr_help_us_improve)).assertDoesNotExist()
        for (ms in listOf(previewPrayerStartMs + 700, previewDepartureMs + 550, MOSQUE_DEMO_DURATION_MS)) {
            advanceVisitTo(start, ms)
            assertEquals(bounds, scene.getBoundsInRoot())
            assertEquals(phoneBounds, phone.getBoundsInRoot())
        }
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "ar-rTN-w320dp-h700dp-mdpi")
    fun mainActionsAreVisibleWithoutScrollingWithDoubleSizeArabicText() {
        compose.mainClock.autoAdvance = false
        show(fontScale = 2f)
        captureVisit(large = true)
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
        val start = compose.mainClock.currentTime
        choose("silence_method_mosque")
        advanceVisitTo(start, previewPrayerStartMs + 700)
        assertScene(R.string.first_silence_mosque_description, R.string.mosque_demo_arrival)
        compose.saveSettingsPreview("onboarding-preview/silence-short-selected")
        assertMainActionsVisible()
        val street = compose.onNodeWithTag("onboarding_silence_scene").getBoundsInRoot()
        val phone = compose.onNodeWithTag("onboarding_silence_phone").getBoundsInRoot()
        assertTrue("The phone crowded out the walk", street.bottom - street.top > phone.bottom - phone.top)
        val timeStart = compose.mainClock.currentTime
        choose("silence_method_time")
        advanceVisitTo(timeStart, previewDepartureMs + 550)
        assertScene(R.string.first_silence_time_description, R.string.first_silence_still_muted)
        assertEquals(street, compose.onNodeWithTag("onboarding_silence_scene").getBoundsInRoot())
        assertEquals(phone, compose.onNodeWithTag("onboarding_silence_phone").getBoundsInRoot())
        assertMainActionsVisible("silence_method_time")
        compose.saveSettingsPreview("onboarding-preview/silence-time-large")
        captureTimedReturn(timeStart, "-large")
        choose("silence_method_none")
        compose.mainClock.advanceTimeBy(1_500)
        assertMainActionsVisible("silence_method_none")
        compose.saveSettingsPreview("onboarding-preview/silence-manual-short")
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "ar-rTN-w320dp-h548dp-mdpi")
    fun smallViewportShowsTheDemoAndAllChoicesBeforeScrollingForSharing() {
        compose.mainClock.autoAdvance = false
        show(fontScale = 2f)
        compose.mainClock.advanceTimeBy(3_600)
        compose.onNodeWithTag("onboarding_silence_scene").assertIsDisplayed()
        compose.onNodeWithTag("onboarding_silence_replay").assertIsDisplayed()
        for (mode in listOf("mosque", "time", "none")) {
            val node = compose.onNodeWithTag("silence_method_$mode").assertIsDisplayed()
            val visible = node.getBoundsInRoot()
            val full = node.getUnclippedBoundsInRoot()
            assertEquals(full.bottom.value - full.top.value, visible.bottom.value - visible.top.value, 0.5f)
        }
        val setup = compose.onNodeWithTag("onboarding_silence_setup").assertIsDisplayed().getBoundsInRoot()
        compose.saveSettingsPreview("onboarding-preview/silence-insets")
        // performScrollTo waits for layout frames while it moves the scroll container.
        compose.mainClock.autoAdvance = true
        for (mode in listOf("none", "time", "mosque")) {
            val option = compose.onNodeWithTag("silence_method_$mode")
            option.performScrollTo().performClick()
            option.assertIsSelected().assertIsDisplayed()
            assertEquals(setup, compose.onNodeWithTag("onboarding_silence_setup").getBoundsInRoot())
        }
        compose.onNodeWithTag("onboarding_contribution").performScrollTo().assertIsDisplayed()
    }

    private fun assertMainActionsVisible(selectedMethod: String = "silence_method_mosque") {
        compose.onNodeWithTag(selectedMethod).assertIsSelected()
        if (selectedMethod != "silence_method_none") {
            val layouts = mutableListOf<TextLayoutResult>()
            compose.onNodeWithTag("onboarding_silence_period").assertIsDisplayed()
                .assertTextEquals("12:45 – 13:15")
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            val range = layouts.single()
            assertEquals(1, range.lineCount)
            // Compose's semantics paragraph includes the unused space to the
            // left of this RTL line. Compare the rendered line to its node.
            assertTrue(range.getLineRight(0) - range.getLineLeft(0) <= range.size.width)
            assertTrue(range.getLineBottom(0) <= range.size.height)
            val start = range.getBoundingBox(0)
            val end = range.getBoundingBox(range.layoutInput.text.lastIndex)
            assertTrue("The start time must appear to the right of the end time", start.left > end.right)
        }
        listOf(
            "onboarding_silence_title", "silence_method_time", "silence_method_mosque",
            "silence_method_none", "onboarding_silence_setup",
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

    @Test fun unconfirmedPlaceRoutesBothAutomaticAndOffChoicesToPermissions() {
        PrefsManager.setPlaceProvisional(app, true)
        show()
        compose.onNodeWithTag("onboarding_silence_setup").performClick()
        assertEquals(AutomaticSilenceMode.TIME_AND_MOSQUE.name, launches.single().getStringExtra("onboarding_mode"))
        compose.runOnIdle { registry.dispatchResult(pendingCode, ActivityResult(Activity.RESULT_CANCELED, null)) }
        compose.onNodeWithTag("silence_method_none").performClick()
        compose.onNodeWithTag("onboarding_silence_setup").performClick()
        assertEquals(2, launches.size)
        assertEquals(launches.first().action, launches.last().action)
        assertNull(launches.last().getStringExtra("onboarding_mode"))
        assertFalse(PrefsManager.hasConfirmedPlace(app))
        assertFalse(PrefsManager.isAutomaticSilenceRequested(app))
        assertEquals(0, finishes)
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
