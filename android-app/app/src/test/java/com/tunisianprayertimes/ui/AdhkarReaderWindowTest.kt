package com.tunisianprayertimes.ui

import kotlinx.coroutines.test.StandardTestDispatcher
import android.app.Application
import android.os.Looper
import android.os.SystemClock
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.work.testing.WorkManagerTestInitHelper
import com.tunisianprayertimes.adhkar.DhikrCategory
import com.tunisianprayertimes.adhkar.DhikrRepository
import com.tunisianprayertimes.adhkar.DhikrReminderScheduler
import com.tunisianprayertimes.adhkar.DhikrTime
import com.tunisianprayertimes.adhkar.DhikrTimeKind
import com.tunisianprayertimes.adhkar.eveningCollectionPreset
import com.tunisianprayertimes.adhkar.nightCollectionPreset
import com.tunisianprayertimes.adhkar.target
import java.time.Duration
import java.time.LocalDate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// Instrument the reader and repository so their wall clock follows the simulated prayer time.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ar-rTN-w360dp-h800dp-mdpi", application = Application::class,
    instrumentedPackages = ["com.tunisianprayertimes.ui", "com.tunisianprayertimes.adhkar"])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AdhkarReaderWindowTest {
    @get:Rule val compose = createEmptyComposeRule(StandardTestDispatcher())

    private val eveningCard get() = compose.onNodeWithTag("adhkar_hero_evening")
    private val counter get() = compose.onNodeWithTag("adhkar_count")
    private val closedNotice get() = compose.onNodeWithText("انتهى وقت هذه القراءة.")

    @Test fun anOpenReadingContinuesAcrossIshaUntilTheReaderCloses() = showAdhkar(1f) { repo, isha ->
        openEveningReader()
        val readingId = requireNotNull(repo.state.value.lastSessionId)
        counter.assertIsDisplayed().assertIsEnabled().performClick()
        compose.waitUntil(10_000) { repo.state.value.sessions.getValue(readingId).counts.isNotEmpty() }
        val firstItem = repo.state.value.sessions.getValue(readingId).itemId

        crossIsha(isha)
        closedNotice.assertDoesNotExist()
        // The first item is done. Tapping the ring advances to the next item and still counts.
        counter.assertIsEnabled().performClick()
        compose.waitUntil(10_000) { repo.state.value.sessions.getValue(readingId).itemId != firstItem }
        counter.assertIsEnabled().performClick()
        compose.waitUntil(10_000) { repo.state.value.sessions.getValue(readingId).counts.size == 2 }

        closeReader()
        openEveningReader()
        val reopenedId = requireNotNull(repo.state.value.lastSessionId)
        assertTrue(repo.state.value.sessions.getValue(reopenedId).counts.isEmpty())
        counter.assertIsDisplayed().assertIsEnabled()
    }

    @Test fun savedProgressDoesNotKeepAnIdleCounterEnabledAtIshaWithEnlargedText() = showAdhkar(2f) { repo, isha ->
        openEveningReader()
        val readingId = requireNotNull(repo.state.value.lastSessionId)
        counter.performClick()
        compose.waitUntil(10_000) { repo.state.value.sessions.getValue(readingId).counts.isNotEmpty() }
        closeReader()
        openEveningReader()
        val firstItem = repo.state.value.sessions.getValue(readingId).itemId

        crossIsha(isha)
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("انتهى وقت هذه القراءة.").fetchSemanticsNodes().isNotEmpty()
        }
        closedNotice.assertIsDisplayed()
        compose.onNodeWithTag("adhkar_undo").assertIsDisplayed().assertIsNotEnabled()
        compose.onNodeWithTag("adhkar_next_item").assertIsDisplayed().performClick()
        compose.waitUntil(10_000) { repo.state.value.sessions.getValue(readingId).itemId != firstItem }
        counter.assertIsDisplayed().assertIsNotEnabled()
    }

    @Test fun anEveningReminderKeepsCountingPastIshaOnlyUntilTheReaderCloses() = showAdhkar(1f, saveReminder = true) { repo, isha ->
        fun openReminder() {
            compose.onNodeWithTag("adhkar_home_reminder_evening").performClick()
            waitForReader()
        }
        openReminder()
        val readingId = requireNotNull(repo.state.value.lastSessionId)
        val reading = repo.state.value.sessions.getValue(readingId)
        requireNotNull(reading.occurrenceId)
        counter.performClick()
        compose.waitUntil(10_000) { repo.state.value.sessions.getValue(readingId).counts.isNotEmpty() }

        crossIsha(isha)
        compose.onNodeWithTag("adhkar_next_item").performClick()
        compose.waitUntil(10_000) { repo.state.value.sessions.getValue(readingId).itemId != reading.itemId }
        counter.assertIsEnabled().performClick()
        compose.waitUntil(10_000) { repo.state.value.sessions.getValue(readingId).counts.size == 2 }

        closeReader()
        openReminder()
        val reopenedId = requireNotNull(repo.state.value.lastSessionId)
        assertNotEquals(readingId, reopenedId)
        assertTrue(repo.state.value.sessions.getValue(reopenedId).counts.isEmpty())
    }

    @Test fun defaultReminderTimesFitInTheArabicRowsAtDoubleTextSize() = showAdhkar(2f) { _, _ ->
        compose.onNodeWithTag("adhkar_reminders_action").performClick()
        val reminders = compose.onNode(hasScrollToIndexAction() and !hasTestTag("adhkar_today_content"))
        for ((key, preset) in listOf("evening" to eveningCollectionPreset(), "night" to nightCollectionPreset())) {
            reminders.performScrollToNode(hasTestTag("adhkar_sheet_reminder_$key"))
            val layouts = mutableListOf<TextLayoutResult>()
            compose.onNodeWithText(compactReminderSummary(preset), useUnmergedTree = true).assertIsDisplayed()
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            assertFalse(layouts.single().hasVisualOverflow)
        }
    }

    @Test fun closingACompletedAfterPrayerReadingFromTheLibraryReturnsToToday() = showAdhkar(2f) { repo, _ ->
        compose.onNodeWithTag("adhkar_library").performClick()
        val collectionCount = hasText("عدد الأذكار:", substring = true)
        val afterPrayer = hasText(collectionTitle(DhikrCategory.SALAH)) and collectionCount
        val collections = SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange) and
            hasAnyDescendant(collectionCount)
        compose.onNode(collections).performScrollToNode(afterPrayer)
        compose.onNode(afterPrayer).performClick()
        waitForReader()

        val readingId = requireNotNull(repo.state.value.lastSessionId)
        val state = repo.state.value
        val reading = state.sessions.getValue(readingId)
        repo.move(readingId, 1)
        repeat(reading.itemIds.size - 1) { repo.skipItem(readingId) }
        repo.jumpToItem(readingId, reading.itemId, reading.index)
        repeat(state.target(reading) - 1) { assertTrue(repo.count(readingId, 1)) }
        counter.performClick()

        compose.waitUntil(10_000) {
            compose.onAllNodesWithTag("adhkar_closing_done").fetchSemanticsNodes().isNotEmpty()
        }
        compose.mainClock.advanceTimeBy(700)
        compose.onNodeWithTag("adhkar_closing_done").assertIsDisplayed().performClick()
        compose.onNodeWithTag("adhkar_closing_card").assertDoesNotExist()
        compose.onNodeWithTag("adhkar_reader").assertDoesNotExist()
        compose.onNodeWithTag("adhkar_today").assertIsSelected()
    }

    private fun openEveningReader() {
        eveningCard.performClick()
        waitForReader()
    }

    private fun waitForReader() {
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("adhkar_reader").fetchSemanticsNodes().isNotEmpty() }
    }

    private fun closeReader() {
        compose.onNodeWithTag("adhkar_reader_back").performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("adhkar_reader").fetchSemanticsNodes().isEmpty() }
    }

    private fun crossIsha(isha: Long) {
        val remaining = isha - SystemClock.elapsedRealtime()
        assertTrue("The simulated clock should be before Isha by about a minute", remaining in 1..60_000)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(remaining + 1_000))
        compose.mainClock.advanceTimeBy(remaining + 1_000)
        compose.waitForIdle()
        assertTrue("The simulated clock should have crossed Isha", SystemClock.elapsedRealtime() > isha)
    }

    private fun showAdhkar(fontScale: Float, saveReminder: Boolean = false, block: (DhikrRepository, Long) -> Unit) {
        RuntimeEnvironment.setFontScale(fontScale)
        val controller = Robolectric.buildActivity(AppCompatActivity::class.java)
        val activity = controller.get()
        val isha = requireNotNull(DhikrReminderScheduler.resolveTime(activity, DhikrTime(DhikrTimeKind.ISHA),
            LocalDate.of(2026, 12, 13)))
        assertTrue(SystemClock.setCurrentTimeMillis(isha - 60_000))
        activity.setTheme(androidx.appcompat.R.style.Theme_AppCompat_Light_NoActionBar)
        controller.setup()
        try {
            WorkManagerTestInitHelper.initializeTestWorkManager(activity.applicationContext)
            val repo = DhikrRepository(activity)
            if (saveReminder) repo.save(eveningCollectionPreset())
            activity.setContent { AdhkarScreen(activity) }
            block(repo, isha)
        } finally {
            controller.pause().stop().destroy()
            DhikrRepository.clearMemoryCache()
        }
    }
}
