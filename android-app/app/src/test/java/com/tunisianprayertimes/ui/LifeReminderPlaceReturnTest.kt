package com.tunisianprayertimes.ui

import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.tunisianprayertimes.FirstRunPlaceChoice
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.place.PrayerPlace
import com.tunisianprayertimes.remembrance.DeathReminder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ar-rTN-w400dp-h900dp-mdpi", application = Application::class)
class LifeReminderPlaceReturnTest {
    @get:Rule val compose = createComposeRule()

    @Test fun anotherAdviceIsAvailableWithRemindersOffAndSurvivesRecreation() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val today = DeathReminder.today(app)
        val daily = DeathReminder.remembranceFor(today)
        val next = DeathReminder.remembranceFor(today.plusDays(1))
        val state = StateRestorationTester(compose)
        state.setContent { AdviseMeCard() }
        compose.onNodeWithText(daily.title).assertExists()
        compose.onNodeWithText("نصيحة أخرى").performClick()
        compose.onNodeWithText(next.title).assertExists()
        compose.onNodeWithText(next.deed).assertExists()
        compose.onNodeWithText(next.reference).assertExists()
        state.emulateSavedInstanceStateRestore()
        compose.onNodeWithText(next.title).assertExists()
        assertFalse(DeathReminder.isEnabled(app))
    }

    @Test fun dailyReadingStaysAvailableAndCityConfirmationReturnsToTheDisabledSwitch() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        PrefsManager.initializeFirstRun(app)
        PrefsManager.completeFirstRun(app, FirstRunPlaceChoice.Browse(PrayerPlace.Inm(615), null))
        val reading = DeathReminder.remembranceFor(DeathReminder.today(app))
        compose.setContent { AdviseMeCard() }
        compose.onNodeWithText(reading.title).assertExists()
        compose.onNodeWithContentDescription("إشعارات النصائح").performClick()
        compose.onNodeWithTag("feature_confirm_suggested_place").performClick()
        compose.onNodeWithText("إشعارات النصائح").assertExists()
        assertTrue(PrefsManager.hasConfirmedPlace(app))
        assertFalse(DeathReminder.isEnabled(app))
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun thirtyMinuteChoiceIsVisibleAndSelectableInArabic() {
        checkThirtyMinuteChoice()
    }

    @Test
    @Config(qualifiers = "ar-rTN-w320dp-h700dp-mdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun thirtyMinuteChoiceFitsOnANarrowArabicScreenAtLargeText() {
        RuntimeEnvironment.setFontScale(2f)
        checkThirtyMinuteChoice()
    }

    private fun checkThirtyMinuteChoice() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        app.getSharedPreferences("death_remembrance", Context.MODE_PRIVATE).edit().putBoolean("enabled", true).commit()
        compose.setContent {
            Box(Modifier.verticalScroll(rememberScrollState())) { AdviseMeCard() }
        }
        compose.onNodeWithText("إعدادات التذكير").performScrollTo().performClick()
        compose.onNodeWithText("تكرار التذكير").performClick()
        compose.onNodeWithText("كل 30 دقيقة").assertIsDisplayed().performClick()
        assertEquals(DeathReminder.Frequency.EVERY_30_MINUTES, DeathReminder.frequency(app))
        compose.onNodeWithText("كل 30 دقيقة").assertIsDisplayed()
        compose.onNodeWithText("تكرار التذكير").performClick()
        compose.onNodeWithText("كل 30 دقيقة").assertIsSelected()
    }
}
