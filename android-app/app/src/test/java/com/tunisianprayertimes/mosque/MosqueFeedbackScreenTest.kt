package com.tunisianprayertimes.mosque

import kotlinx.coroutines.test.StandardTestDispatcher
import android.app.Activity
import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.work.testing.WorkManagerTestInitHelper
import com.tunisianprayertimes.R
import com.tunisianprayertimes.ui.theme.TunisianPrayerTimesTheme
import java.io.File
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ar-rTN-w360dp-h800dp-xhdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MosqueFeedbackScreenTest {
    @get:Rule val compose = createEmptyComposeRule(StandardTestDispatcher())

    @Test fun arabicPhone() = checkScreen(1f)

    @Test
    @Config(qualifiers = "ar-rTN-w320dp-h740dp-xhdpi")
    fun enlargedArabicPhone() = checkScreen(1.5f)

    @Test fun volunteerReviewsUnpairedTrialAtPhoneWidth() = checkUnpairedTrial(1f)

    @Test
    @Config(qualifiers = "ar-rTN-w320dp-h740dp-xhdpi")
    fun volunteerReviewsUnpairedTrialAtLargeText() = checkUnpairedTrial(1.8f)

    private fun checkUnpairedTrial(scale: Float) {
        RuntimeEnvironment.setFontScale(scale)
        val controller = Robolectric.buildActivity(MosqueFeedbackActivity::class.java).setup()
        val activity = controller.get()
        val store = MosqueReportStore.get(activity)
        WorkManagerTestInitHelper.initializeTestWorkManager(activity.applicationContext)
        fun text(label: Int) = compose.onNodeWithText(activity.getString(label))
        fun tap(label: Int) = text(label).performScrollTo().performClick()
        try {
            tap(R.string.mr_field)
            tap(R.string.mr_field_enter)
            tap(R.string.mr_field_exit)
            tap(R.string.mr_field_finish)
            text(R.string.mr_marked_entry).performScrollTo().assertIsDisplayed()
            capture(activity, "$scale-field-entry")
            text(R.string.mr_detector_entry_unknown).performScrollTo().assertIsDisplayed()
            text(R.string.mr_rule_entry_unknown).performScrollTo().assertIsDisplayed()
            text(R.string.mr_marked_exit).performScrollTo().assertIsDisplayed()
            text(R.string.mr_detector_exit_unknown).performScrollTo().assertIsDisplayed()
            text(R.string.mr_rule_exit_unknown).performScrollTo().assertIsDisplayed()
            text(R.string.mr_send_result).assertIsDisplayed()
            capture(activity, "$scale-field-exit")
            text(R.string.mr_return_trial).performClick()
            tap(R.string.mosque_cancel)
            assertTrue(store.keys("SELECT id FROM receipts WHERE kind='feedback'").isEmpty())

            tap(R.string.mr_field_pass)
            tap(R.string.mr_field_finish)
            text(R.string.mr_marked_pass).performScrollTo().assertIsDisplayed()
            text(R.string.mr_detector_pass_unknown).performScrollTo().assertIsDisplayed()
            text(R.string.mr_rule_pass_unknown).performScrollTo().assertIsDisplayed()
            text(R.string.mr_marked_exit).assertDoesNotExist()
            text(R.string.mr_send_result).assertIsDisplayed().performClick()
            compose.waitUntil(5_000) { store.keys("SELECT id FROM receipts WHERE kind='feedback'").size == 1 }
            val queued = JSONObject(store.keys(
                "SELECT o.body FROM outbox o JOIN receipts r ON r.id=o.id WHERE o.kind='ticket' AND r.kind='feedback'"
            ).single())
            val fields = queued.getJSONObject("fields")
            assertEquals("field_v2", fields.getString("question"))
            assertEquals("passed", fields.getString("answer"))
            assertEquals(1, fields.getJSONObject("technical").getInt("field_detector_pass_unknown"))
            assertEquals(1, fields.getJSONObject("technical").getInt("field_rule_pass_unknown"))
        } finally {
            controller.pause().stop().destroy()
        }
    }

    @Test
    @Config(qualifiers = "ar-rTN-w320dp-h740dp-xhdpi")
    fun falseArrivalAndCorrectRuleStayDistinctForLabeledPass() {
        RuntimeEnvironment.setFontScale(1.8f)
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = controller.get()
        try {
            val counts = JSONObject().put("field_pass", 1).put("field_detector_pass_mismatch", 1)
                .put("field_rule_pass_matched", 1)
            val fields = JSONObject().put("technical", counts)
                .put("boundary_basis", "nearby_candidate").put("catalogue_id", "synthetic")
                .put("boundary_revision", "sample")
            activity.setContent {
                TunisianPrayerTimesTheme {
                    Column(Modifier.verticalScroll(rememberScrollState())) { FieldTrialSummary(counts, fields) }
                }
            }
            compose.onNodeWithText(activity.getString(R.string.mr_field_boundary_candidate)).performScrollTo().assertIsDisplayed()
            capture(activity, "1.8-field-candidate")
            compose.onNodeWithText(activity.getString(R.string.mr_detector_pass_mismatch)).performScrollTo().assertIsDisplayed()
            compose.onNodeWithText(activity.getString(R.string.mr_rule_pass_matched)).performScrollTo().assertIsDisplayed()
        } finally {
            controller.pause().stop().destroy()
        }
    }

    private fun capture(activity: Activity, name: String) {
        compose.waitForIdle()
        val image = compose.runOnIdle {
            val view = activity.window.decorView
            Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
        }
        val path = File("build/outputs/mosque-feedback-preview/$name.png")
        requireNotNull(path.parentFile).mkdirs()
        path.outputStream().use { assertTrue(image.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        image.recycle()
    }

    private fun checkScreen(scale: Float) {
        RuntimeEnvironment.setFontScale(scale)
        val controller = Robolectric.buildActivity(MosqueFeedbackActivity::class.java).setup()
        val activity = controller.get()
        try {
            capture(activity, "$scale-home")
            compose
                .onNodeWithText(activity.getString(R.string.mr_result))
                .performScrollTo()
                .performClick()
            val answer = activity.resources.getStringArray(R.array.mr_answers)[2]
            compose.onNodeWithText(answer).performScrollTo().performClick()
            compose
                .onNodeWithText(activity.getString(R.string.mr_review))
                .performScrollTo()
                .performClick()
            compose.onNodeWithText(answer).assertIsDisplayed()
            compose
                .onNodeWithText(activity.getString(R.string.mr_send))
                .assertIsDisplayed()
            capture(activity, "$scale-preview")
        } finally {
            controller.pause().stop().destroy()
        }
    }
}
