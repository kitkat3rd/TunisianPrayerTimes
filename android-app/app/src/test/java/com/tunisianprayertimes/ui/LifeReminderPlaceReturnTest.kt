package com.tunisianprayertimes.ui

import kotlinx.coroutines.test.StandardTestDispatcher
import android.app.Application
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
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
import com.tunisianprayertimes.remembrance.AdviceBrowsingSession
import com.tunisianprayertimes.remembrance.AdviceCatalogue
import com.tunisianprayertimes.remembrance.AdviceEvidenceIndex
import com.tunisianprayertimes.remembrance.DeathReminder
import com.tunisianprayertimes.remembrance.adviceCitation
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
    @get:Rule val compose = createComposeRule(effectContext = StandardTestDispatcher())

    @Test fun anotherAdviceIsAvailableWithRemindersOffAndSurvivesRecreation() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        assertTrue(DeathReminder.setEnabled(app, false))
        val day = DeathReminder.today(app).toEpochDay()
        val order = AdviceCatalogue.get(app).rotation.map { it.id }
        val newCardPosition = order.indexOf("ahmad_3712")
        app.getSharedPreferences("advice_browsing", Context.MODE_PRIVATE).edit()
            .putLong("day", day).putInt("position", newCardPosition - 1)
            .putString("order", order.joinToString(",")).apply()
        val first = AdviceBrowsingSession(app, day).current
        val state = StateRestorationTester(compose)
        state.setContent { AdviseMeCard() }
        compose.onNodeWithContentDescription("إشعارات النصائح").assertIsOff()
        compose.onNodeWithText(first.title).assertIsDisplayed()
        AdviceEvidenceIndex.forCard(app, first).forEach {
            compose.onNodeWithText(it.text).assertExists()
            compose.onNodeWithText(it.citation.adviceCitation()).assertExists()
        }
        compose.onNodeWithText("نصيحة أخرى").performClick()
        val next = AdviceBrowsingSession(app, day).current
        assertEquals("ahmad_3712", next.id)
        compose.onNodeWithText(first.title).assertDoesNotExist()
        compose.onNodeWithText(next.title).assertIsDisplayed()
        AdviceEvidenceIndex.forCard(app, next).forEach {
            compose.onNodeWithText(it.text).assertExists()
            compose.onNodeWithText(it.citation.adviceCitation()).assertExists()
        }
        state.emulateSavedInstanceStateRestore()
        compose.onNodeWithText(next.title).assertExists()
        assertFalse(DeathReminder.isEnabled(app))
    }

    @Test fun dailyReadingStaysAvailableAndCityConfirmationReturnsToTheDisabledSwitch() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        PrefsManager.initializeFirstRun(app)
        PrefsManager.completeFirstRun(app, FirstRunPlaceChoice.Browse(PrayerPlace.Inm(615), null))
        assertTrue(DeathReminder.setEnabled(app, false))
        val reading = AdviceBrowsingSession(app, DeathReminder.today(app).toEpochDay()).current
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
    fun retiredPresetFallsBackToTwiceWeeklyInArabic() {
        checkRetiredPreset()
    }

    @Test
    @Config(qualifiers = "ar-rTN-w320dp-h700dp-mdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun replacementChoiceFitsOnANarrowArabicScreenAtLargeText() {
        RuntimeEnvironment.setFontScale(2f)
        checkRetiredPreset()
    }

    private fun checkRetiredPreset() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        app.getSharedPreferences("death_remembrance", Context.MODE_PRIVATE).edit()
            .putBoolean("enabled", true).putString("frequency", "every_30_minutes").commit()
        compose.setContent {
            Box(Modifier.verticalScroll(rememberScrollState())) { AdviseMeCard() }
        }
        compose.onNodeWithText("إعدادات التذكير").performScrollTo().performClick()
        compose.onNodeWithText("مرتان أسبوعيًا").assertIsDisplayed()
        compose.onNodeWithText("تكرار التذكير").performClick()
        compose.onNodeWithText("كل 30 دقيقة").assertDoesNotExist()
        compose.onNodeWithText("مرتان أسبوعيًا").assertIsSelected()
        compose.onNodeWithText("كل يوم").assertIsDisplayed().performClick()
        assertEquals(DeathReminder.Frequency.DAILY, DeathReminder.frequency(app))
        compose.onNodeWithText("كل يوم").assertIsDisplayed()
        compose.onNodeWithText("تكرار التذكير").performClick()
        compose.onNodeWithText("كل يوم").assertIsSelected()
    }
}
