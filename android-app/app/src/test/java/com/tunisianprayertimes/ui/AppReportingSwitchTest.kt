package com.tunisianprayertimes.ui

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.tunisianprayertimes.R
import com.tunisianprayertimes.mosque.MosqueMetrics
import com.tunisianprayertimes.mosque.MosqueReportStore
import com.tunisianprayertimes.mosque.MosqueWalkSharing
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ar-rTN-w360dp-h800dp-mdpi", application = Application::class)
class AppReportingSwitchTest {
    @get:Rule val compose = createComposeRule()
    private val app: Application get() = ApplicationProvider.getApplicationContext()
    private val store get() = MosqueReportStore.get(app)
    private fun row(label: Int) = compose.onNodeWithText(app.getString(label))

    @Before fun initWorkManager() {
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
    }

    private fun show(compact: Boolean = false): StateRestorationTester {
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            AndroidAppTheme {
                Column { AppReportingSwitch(Modifier.testTag("reporting"), compact) }
            }
        }
        return restoration
    }

    @Test fun compactActionRestoresConsentAndTurnsSharingOffDirectly() {
        store.put("participation", "explicit_on")
        val restoration = show(compact = true)
        row(R.string.mr_share_statistics).assertIsDisplayed().performClick()
        restoration.emulateSavedInstanceStateRestore()
        row(R.string.mr_general_agreement_detail).assertIsDisplayed()
        row(R.string.mr_keep_telemetry_off).performClick()
        assertFalse(MosqueReportStore.enabled(app))

        row(R.string.mr_share_statistics).performClick()
        row(R.string.mr_enable_telemetry).performClick()
        assertEquals(MosqueReportStore.FIRST_PARTY_ON, store.value("participation"))
        assertFalse(MosqueReportStore.publicBoundaryEnabled(app))
        assertEquals(0L, MosqueWalkSharing.since(app))
        row(R.string.mr_add_boundary_reports).assertDoesNotExist()
        row(R.string.mr_share_walks).assertDoesNotExist()

        row(R.string.mr_stop_telemetry).assertIsDisplayed().performClick()
        row(R.string.mr_share_statistics).assertIsDisplayed()
        row(R.string.mr_general_agreement_detail).assertDoesNotExist()
        assertFalse(MosqueReportStore.enabled(app))
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun settingsOfferSeparateBoundaryConsentAndPreserveGeneralCounts() {
        show()
        val reporting = compose.onNodeWithTag("reporting").assertIsOff()
        val infoDescription = app.getString(R.string.info_about_topic, app.getString(R.string.mr_data_info))
        compose.onNodeWithContentDescription(infoDescription, useUnmergedTree = true).performClick()
        row(R.string.mr_data_detail).assertIsDisplayed()
        row(R.string.prayer_control_close).performClick()
        assertFalse(MosqueReportStore.enabled(app))

        reporting.performSemanticsAction(SemanticsActions.OnClick)
        row(R.string.mr_general_agreement_detail).assertIsDisplayed()
        row(R.string.mr_boundary_agreement_detail).assertDoesNotExist()
        row(R.string.mr_enable_telemetry).performClick()
        reporting.assertIsOn()
        assertFalse(MosqueReportStore.publicBoundaryEnabled(app))
        store.addAppCounts("onboarding", "2026-12-09", 156, mapOf("started" to 1))

        row(R.string.mr_add_boundary_reports).performClick()
        row(R.string.mr_boundary_agreement_detail).assertIsDisplayed()
        compose.saveSettingsPreview("reporting-preview/upgrade-boundary")
        row(R.string.mr_keep_previous_reports).performClick()
        assertTrue(MosqueReportStore.enabled(app))
        assertFalse(MosqueReportStore.publicBoundaryEnabled(app))

        row(R.string.mr_add_boundary_reports).performClick()
        compose.onNode(
            hasText(app.getString(R.string.mr_add_boundary_reports)) and hasClickAction() and hasAnyAncestor(isDialog()),
        ).performClick()
        assertTrue(MosqueReportStore.publicBoundaryEnabled(app))
        assertEquals(0L, MosqueWalkSharing.since(app))
        assertEquals(1, store.keys("SELECT feature FROM app_counts WHERE feature='onboarding'").size)
        row(R.string.mr_effect_with_boundaries).assertIsDisplayed()

        store.queue("metrics", JSONObject(), System.currentTimeMillis())
        store.queue(MosqueReportStore.APP_METRICS, JSONObject(), System.currentTimeMillis())
        reporting.performSemanticsAction(SemanticsActions.OnClick).assertIsOff()
        assertFalse(MosqueReportStore.enabled(app))
        assertFalse(MosqueReportStore.publicBoundaryEnabled(app))
        assertTrue(store.keys("SELECT id FROM outbox WHERE kind IN ('metrics', ?)", MosqueReportStore.APP_METRICS).isEmpty())
    }

    @Test fun existingBoundaryConsentSurvivesGeneralEnableAndStaleUpgradeCannotOptIn() {
        store.put("participation", MosqueReportStore.FIRST_PARTY_BOUNDARY_ON)
        MosqueMetrics.setEnabled(app, true)
        assertTrue(MosqueReportStore.publicBoundaryEnabled(app))

        MosqueMetrics.setEnabled(app, false)
        MosqueMetrics.enablePublicBoundaryReports(app)
        assertFalse(MosqueReportStore.enabled(app))
        assertFalse(MosqueReportStore.publicBoundaryEnabled(app))
    }
}
