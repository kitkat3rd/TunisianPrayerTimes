package com.tunisianprayertimes.ui

import android.Manifest
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.provider.Settings
import android.view.inspector.WindowInspector
import androidx.activity.findViewTreeOnBackPressedDispatcherOwner
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.tunisianprayertimes.LauncherIcon
import com.tunisianprayertimes.PlaceResolution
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
        access: PrayerSettingsAccess = PrayerSettingsAccess(true, true, false, false),
        fontScale: Float = 1f,
        onOpenManualSilence: () -> Unit = {},
        onBackgroundTravelChange: (Boolean) -> Unit = {},
    ) {
        RuntimeEnvironment.setFontScale(fontScale)
        val selectedDate = LocalDate.of(2026, 11, 24).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        compose.setContent {
            var page by remember { mutableStateOf<PrayerTabSettingsPage?>(PrayerTabSettingsPage.Overview) }
            var autoLocation by remember { mutableStateOf(true) }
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
                        autoSilenceEnabled = true,
                        onAutoSilenceChange = {},
                        onOpenManualSilence = onOpenManualSilence,
                        callEndVibrationEnabled = true,
                        onCallEndVibrationChange = {},
                        autoLocationEnabled = autoLocation,
                        onAutoLocationChange = { autoLocation = it },
                        access = access,
                        onBackgroundTravelChange = onBackgroundTravelChange,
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
        saveAppearancePreview("large-text")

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
    fun blockedMosqueChannelIsShownAlongsideTheSelectedSilenceSetting() {
        val issue = R.string.mosque_observation_notifications_blocked
        showSettings(tunis, access = PrayerSettingsAccess(true, true, false, false,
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
        compose.onNodeWithTag(TestTags.AUTO_LOCATION_SWITCH).assertDoesNotExist()

        compose.onNodeWithText("الحنفية").performScrollTo().performClick().assertIsSelected()
        assertEquals(2, PrefsManager.getMethodChoice(context, paris)?.asrShadow)

        pressSheetBack()
        row(R.string.prayer_tab_settings_title).assertIsDisplayed()
        row(R.string.prayer_settings_calculation_title).assertDoesNotExist()
        pressSheetBack()
        row(R.string.prayer_tab_settings_title).assertDoesNotExist()
    }

    @Test
    fun backgroundPermissionActionAppearsOnlyWhileAutoLocationIsOn() {
        var requests = 0
        showSettings(tunis, fontScale = 1.6f, onBackgroundTravelChange = { if (it) requests++ })

        row(R.string.travel_in_background).performScrollTo().performClick()
        assertEquals(1, requests)
        compose.onNodeWithTag(TestTags.AUTO_LOCATION_SWITCH).performScrollTo().performClick()
        row(R.string.travel_in_background).assertDoesNotExist()
    }

    @Test
    fun missingAccessShowsTheRelevantRecoveryActions() {
        showSettings(tunis, access = PrayerSettingsAccess(false, false, false, true))

        row(R.string.call_feedback_allow_phone_state).performScrollTo().assertIsDisplayed()
        row(R.string.travel_allow_foreground).performScrollTo().assertIsDisplayed()
        row(R.string.travel_in_background).assertDoesNotExist()
        row(R.string.prayer_check_battery).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun grantedAccessLeavesRepairActionsHidden() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(app.getSystemService(NotificationManager::class.java)).setNotificationsEnabled(true)
        showSettings(tunis)
        row(R.string.call_feedback_allow_phone_state).assertDoesNotExist()
        row(R.string.travel_allow_foreground).assertDoesNotExist()
        row(R.string.prayer_check_battery).assertDoesNotExist()
        row(R.string.travel_notification_enable).assertDoesNotExist()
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
        saveAppearancePreview("default-text")
    }

    @Test
    fun blockedTravelChannelCanBeRepairedWithoutTurningOffTravel() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val manager = app.getSystemService(NotificationManager::class.java)
        shadowOf(manager).setNotificationsEnabled(true)
        manager.createNotificationChannel(NotificationChannel(PlaceResolution.LOCATION_CHANNEL, "Travel", NotificationManager.IMPORTANCE_NONE))
        showSettings(tunis)

        row(R.string.travel_notification_enable).performScrollTo().performClick()
        val repair = shadowOf(app).nextStartedActivity
        assertEquals(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS, repair.action)
        assertEquals(PlaceResolution.LOCATION_CHANNEL, repair.getStringExtra(Settings.EXTRA_CHANNEL_ID))
        assertEquals(app.packageName, repair.getStringExtra(Settings.EXTRA_APP_PACKAGE))

        compose.onNodeWithTag(TestTags.AUTO_LOCATION_SWITCH).performScrollTo().performClick()
        row(R.string.travel_notification_enable).assertDoesNotExist()
    }

    private fun pressSheetBack() {
        compose.runOnIdle {
            val window = WindowInspector.getGlobalWindowViews().last { it.isAttachedToWindow }
            requireNotNull(window.findViewTreeOnBackPressedDispatcherOwner()).onBackPressedDispatcher.onBackPressed()
        }
    }

    private fun saveAppearancePreview(name: String) {
        val bitmap = compose.runOnIdle {
            val window = WindowInspector.getGlobalWindowViews().last { it.isAttachedToWindow && it.width > 0 && it.height > 0 }
            Bitmap.createBitmap(window.width, window.height, Bitmap.Config.ARGB_8888).also {
                window.draw(Canvas(it))
            }
        }
        val output = File("build/outputs/prayer-appearance-preview/$name.png")
        requireNotNull(output.parentFile).mkdirs()
        output.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        bitmap.recycle()
    }
}
