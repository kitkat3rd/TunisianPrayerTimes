package com.tunisianprayertimes.mosque

import kotlinx.coroutines.test.StandardTestDispatcher
import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.inspector.WindowInspector
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.tunisianprayertimes.Prayer
import com.tunisianprayertimes.R
import com.tunisianprayertimes.SilenceAccessSettings
import com.tunisianprayertimes.access.AppAccessLayout
import com.tunisianprayertimes.silence.EndResolution
import com.tunisianprayertimes.silence.SilenceWindow
import com.tunisianprayertimes.ui.AndroidAppTheme
import com.tunisianprayertimes.wake.displayName
import java.io.File
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowBuild

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ar-rTN-w320dp-h640dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MosqueInterruptionNoticeTest {
    @get:Rule val compose = createComposeRule(effectContext = StandardTestDispatcher())
    private val app: Application get() = ApplicationProvider.getApplicationContext()

    @Test
    fun backgroundAutostartOpensDirectlyAtPhoneWidth() = verifyAutostartLink(1f)

    @Test
    fun enlargedArabicKeepsBothBackgroundSettingsActionsAccessible() = verifyAutostartLink(2f)

    private fun verifyAutostartLink(scale: Float) {
        val page = Intent("miui.intent.action.OP_AUTO_START").setPackage("com.miui.securitycenter")
        val title = app.getString(R.string.mosque_background_autostart)
        val help = app.getString(R.string.mosque_background_autostart_help, app.getString(R.string.app_name))
        show(scale) {
            Column(Modifier.verticalScroll(rememberScrollState())) { MosqueBackgroundSettingsLinks(page) }
        }
        compose.onNodeWithText(title).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(app.getString(R.string.mosque_battery_settings)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(help).assertDoesNotExist()
        compose.onNodeWithContentDescription(app.getString(R.string.info_about_topic, title)).performScrollTo().performClick()
        compose.onNodeWithText(help).assertIsDisplayed()
        compose.onNodeWithText(app.getString(R.string.prayer_control_close)).performClick()
        compose.onNodeWithText(title).performClick()
        val opened = shadowOf(app).nextStartedActivity
        assertEquals(page.action, opened.action)
        assertEquals(page.`package`, opened.`package`)
    }

    @Test fun genericBatteryHelpWorksAtPhoneWidth() = verifyBatteryHelp("Google", 1f,
        R.string.mosque_battery_guidance_body, SilenceAccessSettings.APP_BATTERY_DETAIL)

    @Test fun genericBatteryHelpFitsAtLargeTextSize() = verifyBatteryHelp("Google", 2f,
        R.string.mosque_battery_guidance_body, SilenceAccessSettings.APP_BATTERY_DETAIL)

    @Test fun onePlusBatteryMenuHelpWorksAtPhoneWidth() = verifyBatteryHelp("OnePlus", 1f,
        R.string.mosque_battery_management_help, Intent.ACTION_POWER_USAGE_SUMMARY)

    @Test fun onePlusBatteryMenuHelpFitsAtLargeTextSize() = verifyBatteryHelp("OnePlus", 2f,
        R.string.mosque_battery_management_help, Intent.ACTION_POWER_USAGE_SUMMARY)

    private fun verifyBatteryHelp(manufacturer: String, scale: Float, guidance: Int, destination: String) {
        ShadowBuild.setManufacturer(manufacturer)
        val title = app.getString(R.string.mosque_battery_settings)
        val detail = app.getString(guidance)
        show(scale) { MosqueBackgroundSettingsLinks(autostart = null) }
        assertFullText(title)
        compose.onNodeWithText(detail).assertDoesNotExist()
        compose.onNodeWithContentDescription(app.getString(R.string.info_about_topic, title)).performClick()
        savePreview("battery-$manufacturer-$scale")
        assertFullText(detail)
        compose.onNodeWithText(app.getString(R.string.prayer_control_close)).performClick()
        assertNull(shadowOf(app).nextStartedActivity)
        compose.onNodeWithText(title).performClick()
        val intent = shadowOf(app).nextStartedActivity
        assertEquals(destination, intent.action)
        if (destination == SilenceAccessSettings.APP_BATTERY_DETAIL) assertEquals("package:${app.packageName}", intent.dataString)
    }

    @Test fun oldObservationRecordsAndHealthySetupDoNotCreateABanner() {
        app.getSharedPreferences("mosque_presence", 0).edit()
            .putString("interrupted_location_observation", """{"id":"legacy","prayer":"FAJR","confirmed":true}""")
            .commit()
        show(1f) { AppAccessLayout(emptyList(), showMosqueInterruption = true) {} }
        assertNull(MosqueObservationInterruptions.pending(app))
        compose.onNodeWithText(app.getString(R.string.mosque_interruption_title)).assertDoesNotExist()
        compose.onNodeWithText(app.getString(R.string.mosque_battery_settings)).assertDoesNotExist()
    }

    @Test fun earlyEndShowsItsPrayerAndOpensSilenceSetupAtPhoneWidth() = verifyNotice(1f)

    @Test fun earlyEndKeepsItsMessageAndActionsVisibleAtLargeTextSize() = verifyNotice(2f)

    private fun verifyNotice(scale: Float) {
        val day = LocalDate.of(2026, 12, 8)
        val prayer = Prayer.FAJR
        val adhan = Instant.parse("2026-12-08T06:00:00Z")
        val title = app.getString(R.string.mosque_interruption_title)
        val showNotice = mutableStateOf(true)
        show(scale) { AppAccessLayout(emptyList(), showMosqueInterruption = showNotice.value) {} }
        compose.onNodeWithText(title).assertDoesNotExist()
        compose.runOnIdle {
            MosqueObservationInterruptions.silenceEndedEarly(app, listOf(
                SilenceWindow(prayer, day, adhan, adhan.plusSeconds(360), adhan.plusSeconds(2160), EndResolution.AS_SET, false),
            ))
        }
        compose.waitUntil(10_000) { compose.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty() }
        val notice = requireNotNull(MosqueObservationInterruptions.pending(app))
        savePreview("early-end-$scale")
        assertFullText(title)
        assertFullText("${prayer.displayName(app)} · 8 ديسمبر 2026")
        assertFullText(app.getString(R.string.mosque_interruption_message))
        assertFullText(app.getString(R.string.mosque_interruption_settings))
        compose.onNodeWithText(app.getString(R.string.mosque_battery_settings)).assertDoesNotExist()

        compose.onNodeWithText(app.getString(R.string.mosque_interruption_settings)).performClick()
        assertTrue(MosqueSettingsActivity.setupIntent(app).filterEquals(shadowOf(app).nextStartedActivity))
        assertEquals(notice, MosqueObservationInterruptions.pending(app))
        compose.runOnIdle { showNotice.value = false }
        compose.onNodeWithText(title).assertDoesNotExist()
        compose.runOnIdle { showNotice.value = true }
        compose.waitUntil(10_000) { compose.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription(app.getString(R.string.mosque_interruption_dismiss)).assertIsDisplayed().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText(title).fetchSemanticsNodes().isEmpty() }
        assertNull(MosqueObservationInterruptions.pending(app))
    }

    private fun show(fontScale: Float, content: @Composable () -> Unit) {
        RuntimeEnvironment.setFontScale(fontScale)
        compose.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalDensity provides Density(LocalDensity.current.density, fontScale),
            ) { AndroidAppTheme(content) }
        }
    }

    private fun assertFullText(text: String) {
        val layouts = mutableListOf<TextLayoutResult>()
        val node = compose.onNodeWithText(text, useUnmergedTree = true).assertIsDisplayed()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val layout = layouts.single()
        assertFalse(text, layout.didOverflowHeight)
        assertTrue(text, (0 until layout.lineCount).none { layout.isLineEllipsized(it) })
        assertEquals(text, text.length, layout.getLineEnd(layout.lineCount - 1))
        assertTrue(text, node.fetchSemanticsNode().boundsInRoot.height >= layout.size.height - 1f)
    }

    private fun savePreview(name: String) {
        val image = compose.runOnIdle {
            val view = WindowInspector.getGlobalWindowViews().last { it.isAttachedToWindow && it.width > 0 && it.height > 0 }
            Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
        }
        val file = File("build/reports/mosque-interruption/$name.png")
        requireNotNull(file.parentFile).mkdirs()
        file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        image.recycle()
    }
}
