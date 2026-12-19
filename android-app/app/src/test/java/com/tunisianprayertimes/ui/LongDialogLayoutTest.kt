package com.tunisianprayertimes.ui

import kotlinx.coroutines.test.StandardTestDispatcher
import android.app.Application
import androidx.activity.ComponentDialog
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.work.testing.WorkManagerTestInitHelper
import com.tunisianprayertimes.FirstRunPlaceChoice
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.adhkar.DhikrTime
import com.tunisianprayertimes.adhkar.DhikrTimeKind
import com.tunisianprayertimes.adhkar.salawatDhikrPreset
import com.tunisianprayertimes.place.PrayerPlace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ar-rTN-w320dp-h640dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LongDialogLayoutTest {
    @get:Rule val compose = createEmptyComposeRule(StandardTestDispatcher())

    @Before
    fun useMaximumFontScale() {
        RuntimeEnvironment.setFontScale(2f)
    }

    @Test
    fun reviewHelpScrollsToTheLastSectionAtMaxFontWhileKeepingItsActionVisible() {
        val controller = Robolectric.buildActivity(AppCompatActivity::class.java)
        val activity = controller.get()
        activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat_Light_NoActionBar)
        controller.setup()
        try {
            var dismissed = false
            activity.setContent {
                AdhkarTheme { HifzHowItWorksDialog { dismissed = true } }
            }

            val action = compose.onNodeWithText("فهمت").assertIsDisplayed()
            val actionBounds = action.fetchSemanticsNode().boundsInRoot
            compose.onNodeWithText("في السماعة أو السيارة", substring = true).performScrollTo().assertIsDisplayed()
            assertEquals(actionBounds, action.assertIsDisplayed().fetchSemanticsNode().boundsInRoot)
            action.performClick()
            assertTrue(dismissed)
        } finally {
            controller.pause().stop().destroy()
        }
    }

    @Test
    fun reminderWindowStacksAtMaxFontAndKeepsOnlyConfirmedEdits() {
        val controller = Robolectric.buildActivity(AppCompatActivity::class.java)
        val activity = controller.get()
        activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat_Light_NoActionBar)
        controller.setup()
        try {
            WorkManagerTestInitHelper.initializeTestWorkManager(activity.applicationContext)
            PrefsManager.initializeFirstRun(activity)
            PrefsManager.completeFirstRun(activity, FirstRunPlaceChoice.Browse(PrayerPlace.Inm(615), null))
            val reminder = salawatDhikrPreset().copy(
                start = DhikrTime(DhikrTimeKind.FIXED, minuteOfDay = 480),
                end = DhikrTime(DhikrTimeKind.MAGHRIB),
                endNextDay = false,
            )
            activity.setContent {
                AdhkarTheme {
                    DhikrReminderEditor(activity, reminder, true, remember { SnackbarHostState() },
                        onDismiss = {}, onDirtyChange = {}, onSave = { _, _ -> error("The outer form has not been saved") })
                }
            }

            val period = compose.onNodeWithText("فترة التذكير")
            val nextDay = compose.onNodeWithText("تنتهي في اليوم التالي")
            val done = compose.onNodeWithText("تم")
            val cancel = compose.onNodeWithText("إلغاء")
            period.performScrollTo().performClick()
            val start = compose.onNodeWithContentDescription("وقت البداية، وقت ثابت").fetchSemanticsNode()
            val end = compose.onNodeWithContentDescription("وقت النهاية، المغرب").fetchSemanticsNode()
            assertTrue("Start at ${start.positionInRoot}, end at ${end.positionInRoot}",
                start.positionInRoot.y + start.size.height <= end.positionInRoot.y)
            val actionBounds = done.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            compose.onNodeWithContentDescription("تأخير النهاية").performScrollTo().assertIsDisplayed()
            assertEquals(actionBounds, done.assertIsDisplayed().fetchSemanticsNode().boundsInRoot)
            nextDay.performScrollTo().assertIsOff().performClick()
            cancel.assertIsDisplayed().performClick()

            period.performClick()
            nextDay.performScrollTo().assertIsOff().performClick()
            compose.runOnIdle { (ShadowDialog.getLatestDialog() as ComponentDialog).onBackPressedDispatcher.onBackPressed() }
            done.assertDoesNotExist()

            period.performClick()
            nextDay.performScrollTo().assertIsOff().performClick()
            done.performClick()

            period.performClick()
            nextDay.performScrollTo().assertIsOn()
            cancel.performClick()
        } finally {
            controller.pause().stop().destroy()
        }
    }
}
