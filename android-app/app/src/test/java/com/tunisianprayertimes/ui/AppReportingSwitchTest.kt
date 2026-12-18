package com.tunisianprayertimes.ui

import kotlinx.coroutines.test.StandardTestDispatcher
import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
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
import com.tunisianprayertimes.mosque.MosqueReportDelivery
import com.tunisianprayertimes.mosque.MosqueReportStore
import com.tunisianprayertimes.mosque.atomic
import java.util.UUID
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
    @get:Rule val compose = createComposeRule(effectContext = StandardTestDispatcher())
    private val app: Application get() = ApplicationProvider.getApplicationContext()
    private val store get() = MosqueReportStore.get(app)
    private fun row(label: Int) = compose.onNodeWithText(app.getString(label))

    @Before fun initWorkManager() {
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
    }

    private fun show(): StateRestorationTester {
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            AndroidAppTheme {
                Column { AppReportingSwitch(Modifier.testTag("reporting")) }
            }
        }
        return restoration
    }

    @Test fun releaseBuildsAskFirstAndDevelopmentBuildsShareUntilToldNotTo() {
        assertTrue(MosqueReportStore.sharesByDefault("dev"))
        assertFalse(MosqueReportStore.sharesByDefault("beta"))
        assertFalse(MosqueReportStore.sharesByDefault("production"))
        // These tests run the development build: a fresh installation shares.
        assertTrue(MosqueReportStore.enabled(app))
        // A choice made for an earlier, narrower description counts as no choice.
        store.put("participation", "first_party_on")
        assertTrue(MosqueReportStore.enabled(app))
        store.put("participation", MosqueReportStore.SHARING_OFF)
        assertFalse(MosqueReportStore.enabled(app))
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun theOneSwitchStopsEveryAutomaticReportAndKeepsWhatThePersonSent() {
        val restoration = show()
        val reporting = compose.onNodeWithTag("reporting").assertIsOn()
        val infoDescription = app.getString(R.string.info_about_topic, app.getString(R.string.mr_data_info))
        compose.onNodeWithContentDescription(infoDescription, useUnmergedTree = true).performClick()
        row(R.string.mr_data_detail).assertIsDisplayed()
        row(R.string.prayer_control_close).performClick()

        val now = System.currentTimeMillis()
        store.db.atomic {
            store.addAppCounts("onboarding", "2026-12-09", 156, mapOf("started" to 1))
            store.addBoundaryObservation("mosque", "revision", "entry", "n", "edge", "le10", now)
            store.queue("metrics", JSONObject(), now)
            store.queue(MosqueReportStore.APP_METRICS, JSONObject(), now)
            MosqueReportDelivery.queueSubmission(store, "walk", JSONObject(), UUID.randomUUID().toString())
            MosqueReportDelivery.queueSubmission(store, "feedback", JSONObject(), UUID.randomUUID().toString())
        }

        reporting.performSemanticsAction(SemanticsActions.OnClick).assertIsOff()
        compose.onNode(isDialog()).assertDoesNotExist()
        assertFalse(MosqueReportStore.enabled(app))
        assertEquals(0L, MosqueReportStore.sharingSince(app))
        assertEquals(listOf("ticket"), store.keys("SELECT kind FROM outbox"))
        assertTrue(store.keys("SELECT feature FROM app_counts").isEmpty())
        assertTrue(store.keys("SELECT dimensions FROM boundary_counts").isEmpty())
        restoration.emulateSavedInstanceStateRestore()
        reporting.assertIsOff()

        reporting.performSemanticsAction(SemanticsActions.OnClick).assertIsOn()
        assertTrue(MosqueReportStore.sharingSince(app) >= now)
        assertEquals(MosqueReportStore.SHARING_ON, store.value("participation"))
    }
}
