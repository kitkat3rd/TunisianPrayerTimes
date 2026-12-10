package com.tunisianprayertimes.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.inspector.WindowInspector
import androidx.activity.findViewTreeOnBackPressedDispatcherOwner
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.tunisianprayertimes.LauncherIcon
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.R
import com.tunisianprayertimes.place.PrayerPlace
import com.tunisianprayertimes.place.ZoneSource
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ar-rTN-w360dp-h720dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PrayerTabSettingsSheetTest {
    @get:Rule val compose = createComposeRule()

    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private var rootPrimary = Color.Unspecified
    private val tunis = PrayerPlace.Inm(615)
    private val paris = PrayerPlace.Coordinates(
        4_885_600, 235_200, null, "Europe/Paris", ZoneSource.CATALOGUE, "FR", null, null, "75",
    )

    private fun showSettings(
        place: PrayerPlace,
        access: PrayerSettingsAccess = PrayerSettingsAccess(hasPhoneState = true, offerBatteryHelp = false),
        fontScale: Float = 1f,
        autoSilenceEnabled: Boolean = true,
        onOpenManualSilence: () -> Unit = {},
    ) {
        RuntimeEnvironment.setFontScale(fontScale)
        val selectedDate = LocalDate.of(2026, 11, 24).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        compose.setContent {
            var page by remember { mutableStateOf<PrayerTabSettingsPage?>(PrayerTabSettingsPage.Overview) }
            AndroidAppTheme {
                val primary = MaterialTheme.colorScheme.primary
                SideEffect { rootPrimary = primary }
                page?.let {
                    PrayerTabSettingsSheet(
                        page = it,
                        onPageChange = { page = it },
                        place = place,
                        selectedDate = selectedDate,
                        onTimesChanged = {},
                        autoSilenceEnabled = autoSilenceEnabled,
                        onAutoSilenceChange = {},
                        onOpenManualSilence = onOpenManualSilence,
                        callEndVibrationEnabled = true,
                        onCallEndVibrationChange = {},
                        access = access,
                        appearance = LocalAppAppearance.current.icon,
                        onAppearanceChange = { LauncherIcon.choose(context, it) },
                        onDismiss = { page = null },
                    )
                }
            }
        }
    }

    private fun row(id: Int) = compose.onNodeWithText(context.getString(id))

    @Test
    fun manualSilenceOptionsAreReachableFromPrayerSettings() {
        var opened = false
        showSettings(tunis, onOpenManualSilence = { opened = true })

        row(R.string.manual_silence_title).performScrollTo().assertIsDisplayed().performClick()

        compose.runOnIdle { assertTrue(opened) }
    }

    @Test
    fun appearanceChoicesFitAtLargeArabicTextAndSwitchTheLauncher() {
        showSettings(tunis, fontScale = 1.6f)
        val teal = row(R.string.launcher_icon_teal)

        row(R.string.prayer_appearance_title).performScrollTo().assertIsDisplayed()
        teal.performScrollTo().assertIsDisplayed().assertIsSelected()
        var previous = LauncherIcon.Teal
        for (icon in LauncherIcon.entries - LauncherIcon.Teal) {
            row(icon.label).performScrollTo().assertIsDisplayed().assertIsNotSelected().performClick().assertIsSelected()
            row(previous.label).assertIsNotSelected()
            assertEquals(icon, LauncherIcon.current(context))
            compose.runOnIdle { assertEquals(icon.appPalette.accent, rootPrimary) }
            previous = icon
        }
        compose.saveSettingsPreview("prayer-appearance-preview/large-text")

        teal.performScrollTo().performClick().assertIsSelected()
        assertEquals(LauncherIcon.Teal, LauncherIcon.current(context))
        compose.runOnIdle { assertEquals(LauncherIcon.Teal.appPalette.accent, rootPrimary) }
    }

    @Test
    fun existingLilacIconSetsTheAdhkarThemeAtLaunch() {
        LauncherIcon.choose(context, LauncherIcon.Lilac)
        var background = Color.Unspecified
        var accent = Color.Unspecified
        compose.setContent {
            AndroidAppTheme {
                AdhkarTheme {
                    val palette = LocalAdhkarPalette.current
                    SideEffect {
                        background = palette.background
                        accent = palette.primary
                    }
                }
            }
        }
        compose.runOnIdle {
            assertEquals(LauncherIcon.Lilac.appPalette.background, background)
            assertEquals(LauncherIcon.Lilac.appPalette.accent, accent)
        }
    }

    @Test
    fun missingPreciseLocationIsShownAlongsideTheSelectedSilenceSetting() {
        val issue = R.string.mosque_needs_precise
        showSettings(tunis, access = PrayerSettingsAccess(hasPhoneState = true, offerBatteryHelp = false,
            silenceSetupIssue = issue, silenceStatus = R.string.prayer_silence_waiting_for_setup))
        row(R.string.prayer_silence_waiting_for_setup).performScrollTo().assertIsDisplayed()
        row(issue).performScrollTo().assertIsDisplayed()
        row(R.string.mosque_readiness_title).performClick()
        val expected = com.tunisianprayertimes.mosque.MosqueSettingsActivity.setupIntent(context)
        val started = shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity
        assertEquals(expected.component, started.component)
        assertEquals(expected.action, started.action)
    }

    @Test
    fun unlistedMosqueOpensMapProposalWithBothSilencingAndReportingOff() =
        checkUnlistedMosqueAction(1f, "default")

    @Test
    @Config(qualifiers = "ar-rTN-w320dp-h700dp-mdpi")
    fun unlistedMosqueOpensMapProposalAtEnlargedArabicText() =
        checkUnlistedMosqueAction(1.5f, "large")

    private fun checkUnlistedMosqueAction(scale: Float, size: String) {
        showSettings(tunis, fontScale = scale, autoSilenceEnabled = false)
        compose.onNodeWithTag("app_reporting_switch").assertIsOff()
        val report = row(R.string.mr_report_unlisted).performScrollTo().assertIsDisplayed()
        compose.saveSettingsPreview("mosque-evidence-preview/report-missing-$size")
        report.performClick()
        val intent = shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity
        assertEquals(com.tunisianprayertimes.mosque.MosqueFeedbackActivity::class.java.name, intent.component?.className)
        assertEquals("missing", intent.getStringExtra("page"))
    }

    @Test
    fun tunisianCalculationExplanationReturnsToSettings() {
        showSettings(tunis)

        row(R.string.prayer_settings_method).assertDoesNotExist()
        compose.onNodeWithTag(TestTags.PRAYER_TIME_METHOD_ROW).performScrollTo().performClick()
        compose.onNodeWithTag(TestTags.PRAYER_TIME_METHOD_DIALOG).assertIsDisplayed()

        compose.onNodeWithContentDescription(context.getString(R.string.prayer_method_close)).performClick()
        compose.onNodeWithTag(TestTags.PRAYER_TIME_METHOD_DIALOG).assertDoesNotExist()
        row(R.string.prayer_tab_settings_title).assertIsDisplayed()
    }

    @Test
    fun abroadCalculationOpensSeparatelyAndSystemBackReturnsToSettings() {
        showSettings(paris)

        row(R.string.prayer_settings_choose_method).assertDoesNotExist()
        row(R.string.prayer_settings_method).performScrollTo().performClick()
        row(R.string.prayer_settings_calculation_title).assertIsDisplayed()
        row(R.string.prayer_settings_choose_method).assertIsDisplayed()

        compose.onNodeWithText("الحنفية").performScrollTo().performClick().assertIsSelected()
        assertEquals(2, PrefsManager.getMethodChoice(context, paris)?.asrShadow)

        pressSheetBack()
        row(R.string.prayer_tab_settings_title).assertIsDisplayed()
        row(R.string.prayer_settings_calculation_title).assertDoesNotExist()
        pressSheetBack()
        row(R.string.prayer_tab_settings_title).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "ar-rTN-w320dp-h700dp-mdpi")
    fun generalSettingsExposeReportingAlongsideSilenceAndCallFeedbackAtLargeArabicText() {
        showSettings(tunis, fontScale = 2f)
        compose.onAllNodes(isToggleable()).assertCountEquals(3)
        compose.onNodeWithTag(TestTags.PRAYER_TIME_METHOD_ROW).performScrollTo().assertIsDisplayed()
        val reporting = compose.onNodeWithTag("app_reporting_switch")
        reporting.performScrollTo().assertIsDisplayed().assertIsOff()
        compose.saveSettingsPreview("reporting-preview/general-large")
        reporting.performClick()
        row(R.string.mr_keep_telemetry_off).assertIsDisplayed()
        row(R.string.mr_enable_telemetry).assertIsDisplayed()
        compose.saveSettingsPreview("reporting-preview/consent-large")
        val body = compose.onNode(hasScrollAction() and hasAnyDescendant(hasText(context.getString(R.string.mr_data_detail))))
        val extent = body.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].maxValue()
        assertTrue(extent > 0)
        body.performSemanticsAction(SemanticsActions.ScrollBy) { scroll -> scroll(0f, extent) }
        assertEquals(extent, body.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value(), 1f)
        row(R.string.mr_enable_telemetry).assertIsDisplayed()
        compose.saveSettingsPreview("reporting-preview/consent-large-end")
        row(R.string.mr_keep_telemetry_off).assertIsDisplayed().performClick()
        reporting.assertIsOff()
    }

    @Test
    fun missingAccessShowsTheRelevantRecoveryActions() {
        showSettings(tunis, access = PrayerSettingsAccess(hasPhoneState = false, offerBatteryHelp = true))

        row(R.string.call_feedback_allow_phone_state).performScrollTo().assertIsDisplayed()
        row(R.string.prayer_check_battery).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun grantedAccessLeavesRepairActionsHidden() {
        showSettings(tunis)
        row(R.string.call_feedback_allow_phone_state).assertDoesNotExist()
        row(R.string.prayer_check_battery).assertDoesNotExist()
    }

    @Test
    fun allAppearancesAreVisibleInTwoRowsAtPhoneWidth() {
        showSettings(tunis)
        row(R.string.launcher_icon_lilac).performScrollTo()
        row(R.string.launcher_icon_teal).assertIsSelected()
        val tileTops = LauncherIcon.entries.map { icon ->
            row(icon.label).assertIsDisplayed().fetchSemanticsNode().boundsInRoot.top
        }
        assertEquals(tileTops[0], tileTops[1])
        assertEquals(tileTops[2], tileTops[3])
        assertTrue(tileTops[2] > tileTops[0])
        compose.saveSettingsPreview("prayer-appearance-preview/default-text")
        compose.onNodeWithTag("app_reporting_switch").performScrollTo().assertIsDisplayed()
        compose.saveSettingsPreview("reporting-preview/general-default")
    }

    private fun pressSheetBack() {
        compose.runOnIdle {
            val window = WindowInspector.getGlobalWindowViews().last { it.isAttachedToWindow }
            requireNotNull(window.findViewTreeOnBackPressedDispatcherOwner()).onBackPressedDispatcher.onBackPressed()
        }
    }
}

internal fun ComposeTestRule.saveSettingsPreview(name: String) {
    val bitmap = runOnIdle {
        val window = WindowInspector.getGlobalWindowViews().last { it.isAttachedToWindow && it.width > 0 && it.height > 0 }
        Bitmap.createBitmap(window.width, window.height, Bitmap.Config.ARGB_8888).also {
            window.draw(Canvas(it))
        }
    }
    val output = File("build/outputs/$name.png")
    requireNotNull(output.parentFile).mkdirs()
    output.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
    bitmap.recycle()
}
