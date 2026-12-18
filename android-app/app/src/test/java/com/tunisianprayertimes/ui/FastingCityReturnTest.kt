package com.tunisianprayertimes.ui

import kotlinx.coroutines.test.StandardTestDispatcher
import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.inspector.WindowInspector
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.core.app.ApplicationProvider
import com.tunisianprayertimes.FirstRunPlaceChoice
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.R
import com.tunisianprayertimes.fasting.FastingReminder
import com.tunisianprayertimes.place.PrayerPlace
import com.tunisianprayertimes.ui.theme.TunisianPrayerTimesTheme
import java.io.File
import java.time.Instant
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ar-rTN-w360dp-h800dp-mdpi", application = Application::class)
class FastingCityReturnTest {
    @get:Rule val compose = createComposeRule(effectContext = StandardTestDispatcher())
    private val context get() = ApplicationProvider.getApplicationContext<Context>()

    @Before fun browseWithSuggestedCity() {
        FastingRequests.sheet = false
        FastingRequests.suhoor = false
        PrefsManager.initializeFirstRun(context)
        PrefsManager.completeFirstRun(context, FirstRunPlaceChoice.Browse(PrayerPlace.Inm(615), null))
        assertFalse(PrefsManager.hasConfirmedPlace(context))
    }

    @Test
    @Config(qualifiers = "ar-rTN-w320dp-h740dp-mdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun anEstimatedEidIsReadableOnTheFastingCardAndInItsSettingsAtDoubleTextSize() = checkEidCard(2f)

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun anEstimatedEidIsReadableOnTheFastingCardAndInItsSettings() = checkEidCard(1f)

    private fun checkEidCard(scale: Float) {
        RuntimeEnvironment.setFontScale(scale)
        PrefsManager.setPlaceProvisional(context, false)
        context.getSharedPreferences("fasting_reminder", Context.MODE_PRIVATE).edit().putBoolean("enabled", true).apply()
        shadowOf(context as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(context.getSystemService(NotificationManager::class.java)).setNotificationsEnabled(true)
        // The next Monday is estimated to be 1 Shawwal 1451. No app assets or announcements are loaded.
        val sunday = Instant.parse("2030-02-03T10:00:00Z")
        val line = "لن نذكّرك الليلة، فقد يكون الاثنين عيد الفطر."
        compose.setContent { TunisianPrayerTimesTheme { FastingCard(displayClock = { sunday }) } }
        fun capture(screen: String) {
            val screenshot = compose.runOnIdle {
                val view = WindowInspector.getGlobalWindowViews().last { it.isAttachedToWindow && it.width > 0 && it.height > 0 }
                Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
            }
            val file = File("build/outputs/fasting-eid-preview/$screen-${scale}x.png")
            requireNotNull(file.parentFile).mkdirs()
            file.outputStream().use { assertTrue(screenshot.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            screenshot.recycle()
        }
        fun assertLineFits(inSheet: Boolean) {
            val matcher = if (inSheet) hasText(line) and hasAnyAncestor(hasTestTag("fasting_status_sheet")) else hasText(line)
            if (inSheet) {
                capture("settings-open")
                compose.onNodeWithTag("fasting_status_sheet", useUnmergedTree = true).performScrollTo()
            }
            try {
                compose.waitUntil(15_000) { compose.onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
            } catch (e: androidx.compose.ui.test.ComposeTimeoutException) {
                throw AssertionError(compose.onAllNodes(isRoot(), useUnmergedTree = true).printToString(maxDepth = 12), e)
            }
            val node = compose.onNode(matcher, useUnmergedTree = true)
            if (inSheet) node.performScrollTo()
            node.assertIsDisplayed()
            val layouts = mutableListOf<TextLayoutResult>()
            node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            val layout = layouts.single()
            capture(if (inSheet) "settings" else "card")
            assertFalse("The line must fit vertically: $line", layout.didOverflowHeight)
            assertTrue("Every character must fit: $line", layout.getLineEnd(layout.lineCount - 1) == line.length)
            assertTrue("The text must fit inside its parent", node.fetchSemanticsNode().boundsInRoot.width >= layout.size.width - 1)
        }
        assertLineFits(inSheet = false)
        compose.onNodeWithText(context.getString(R.string.access_fasting_reminder)).performClick()
        assertLineFits(inSheet = true)
    }

    @Test fun confirmingTheCityReturnsToTheReminderWithoutEnablingIt() {
        assertTrue(FastingReminder.setEnabled(context, false))
        val restoration = StateRestorationTester(compose)
        restoration.setContent { FastingCard() }
        compose.onNodeWithContentDescription("تذكير صيام التطوع").performClick()
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("feature_confirm_suggested_place").performClick()

        compose.onNodeWithText("النية").assertDoesNotExist()
        compose.onNodeWithTag("fasting_info").performScrollTo().assertIsDisplayed().performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithText("النية").assertExists()
        compose.onNodeWithText("صحيح مسلم 1164").performScrollTo().assertExists()
        compose.onNodeWithText("إغلاق").performScrollTo().assertIsDisplayed().performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag("fasting_info").assertExists()
        compose.onNodeWithTag("feature_confirm_suggested_place").assertDoesNotExist()
        assertTrue(PrefsManager.hasConfirmedPlace(context))
        assertFalse(FastingReminder.isEnabled(context))
    }

    @Test fun cancellingThenConfirmingOpensTheAddAlarmSheetWithoutArmingAnAlarm() {
        SystemClock.setCurrentTimeMillis(Instant.parse("2026-11-28T08:00:00Z").toEpochMilli())
        val prefs = context.getSharedPreferences("fasting_reminder", Context.MODE_PRIVATE)
        prefs.edit().putBoolean("enabled", true).apply()
        FastingRequests.sheet = true
        compose.setContent { FastingCard() }
        val add = compose.onNodeWithText("أضف منبّهًا")
        add.performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag("feature_cancel_place").performSemanticsAction(SemanticsActions.OnClick)
        assertFalse(PrefsManager.hasConfirmedPlace(context))
        val confirmLabel = "إضافة منبه السحور"
        compose.onNodeWithText(confirmLabel).assertDoesNotExist()

        add.performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag("feature_confirm_suggested_place").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitUntil(5_000) { compose.onAllNodesWithText(confirmLabel).fetchSemanticsNodes().isNotEmpty() }
        assertFalse(FastingReminder.suhoorChosen(context))
        assertFalse(prefs.contains("suhoor_fast_day"))
    }
}
