package com.tunisianprayertimes.ui

import kotlinx.coroutines.test.StandardTestDispatcher
import android.app.Application
import android.view.inspector.WindowInspector
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.tunisianprayertimes.adhkar.DhikrCategory
import com.tunisianprayertimes.adhkar.DhikrCatalog
import com.tunisianprayertimes.adhkar.DhikrSalawatClosingTexts
import com.tunisianprayertimes.adhkar.DhikrOccurrence
import com.tunisianprayertimes.adhkar.DhikrReminder
import com.tunisianprayertimes.adhkar.DhikrSession
import com.tunisianprayertimes.adhkar.DhikrState
import com.tunisianprayertimes.adhkar.MushafPassages
import com.tunisianprayertimes.adhkar.collectionEntries
import com.tunisianprayertimes.adhkar.findDhikr
import com.tunisianprayertimes.adhkar.target
import com.tunisianprayertimes.mosque.DisplayTexts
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

/** Reminder provenance must not change the reading's header, position or page layout. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ar-rTN-w360dp-h800dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AdhkarReaderEntryPointTest {
    @get:Rule val compose = createEmptyComposeRule(StandardTestDispatcher())

    private var state by mutableStateOf(DhikrState())
    private val ids = state.collectionEntries(DhikrCategory.EVENING).map { it.id }
    private var session by mutableStateOf(DhikrSession(
        itemIds = ids, index = ids.indexOf("ya_hayyu"), category = DhikrCategory.EVENING))
    private var reminder by mutableStateOf<DhikrReminder?>(null)
    private val counts = mutableListOf<Int>()
    private var advances = 0
    private var configuredReminders = 0

    @Before fun showReader() {
        WorkManagerTestInitHelper.initializeTestWorkManager(ApplicationProvider.getApplicationContext())
        val controller = Robolectric.buildActivity(AppCompatActivity::class.java)
        controller.get().setTheme(androidx.appcompat.R.style.Theme_AppCompat_Light_NoActionBar)
        val activity = controller.setup().get()
        activity.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                AdhkarTheme {
                    DhikrReader(activity, state, session, now = 1_000L, onDismiss = {},
                        onCount = { counts += it },
                        onMove = { direction ->
                            session = session.copy(index = (session.index + direction).mod(session.itemIds.size))
                        },
                        onJumpToIndex = { index -> session = session.copy(index = index) },
                        onAdvance = { advances++ }, onSkip = {}, onRemove = {}, onFavourite = {}, onCollections = {}, onEditCustom = {},
                        onDeleteCustom = {}, onAddToCollection = {}, onReorderCollection = {}, onTextSize = {},
                        onHaptics = {}, onVariant = {}, reminder = reminder, reminderActionLabel = "إنشاء تذكير لهذا الذكر",
                        onReminder = {}, onConfigureReminder = { configuredReminders++ }, onDeleteReminder = {},
                        skipReminderLabel = if (reminder != null) "تخطّي تذكير اليوم" else null,
                        onSkipReminder = {}, onRaiseGoal = { _, _ -> }, snackbar = remember { SnackbarHostState() })
                }
            }
        }
        compose.waitForIdle()
    }

    private fun bounds(tag: String) = compose.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot

    private fun assertReadingHeader() {
        compose.onNodeWithText(readerTitle(state.findDhikr(session.itemId)!!), useUnmergedTree = true).assertIsDisplayed()
        session.category?.let { category ->
            compose.onNodeWithText(collectionTitle(category)).assertIsDisplayed()
        }
        compose.onNodeWithText("قراءة مستقلة").assertDoesNotExist()
        val position = compose.onNodeWithText("الذكر " + latinNumber(session.index + 1) + " من " + latinNumber(session.itemIds.size))
        if (session.itemIds.size > 1) position.assertIsDisplayed() else position.assertDoesNotExist()
    }

    private fun linkReminder() {
        val rule = DhikrReminder(id = "reader-reminder", dhikrId = session.itemIds.first(), collection = session.category)
        val occurrence = DhikrOccurrence(
            id = "notification-occurrence", ruleId = rule.id, revision = rule.revision, date = "2026-10-30",
            dhikrId = rule.dhikrId, target = rule.targetCount, startMillis = 0L, endMillis = 2_000L)
        compose.runOnIdle {
            state = state.copy(reminders = listOf(rule), occurrences = mapOf(occurrence.id to occurrence))
            session = session.copy(occurrenceId = occurrence.id)
            reminder = rule
        }
        compose.waitForIdle()
    }

    @Test fun notificationReadingKeepsTheManualHeaderIndexAndLayout() {
        assertReadingHeader()
        val text = bounds("adhkar_reader_text")
        val counter = bounds("adhkar_count")

        linkReminder()

        assertReadingHeader()
        assertEquals(text, bounds("adhkar_reader_text"))
        assertEquals(counter, bounds("adhkar_count"))
    }

    @Test fun notificationHeaderAndIndexFollowTheCurrentDhikrAfterASwipe() {
        linkReminder()
        assertReadingHeader()
        val next = (session.index + 1).mod(ids.size)
        val from = bounds("adhkar_reader_text").center

        compose.onNodeWithTag("adhkar_reader").performTouchInput {
            swipe(from, from + Offset(160f, 0f), 250)
        }
        compose.waitForIdle()

        assertEquals(next, session.index)
        assertEquals("notification-occurrence", session.occurrenceId)
        assertReadingHeader()
    }

    @Test fun completedDhikrTapAdvancesAndProgressFollowsTheReturnedPosition() {
        val items = listOf("sayyid_istighfar", "ayat_kursi", "ya_hayyu")
        compose.runOnIdle {
            val reading = DhikrSession(itemIds = items, index = items.lastIndex, category = DhikrCategory.EVENING)
            session = reading.copy(counts = listOf(items.first(), items.last()).associateWith { state.target(reading, it) })
        }
        val progress = compose.onNodeWithTag("adhkar_list_progress")
        val before = progress.fetchSemanticsNode().config
        assertEquals(ProgressBarRangeInfo(2f, 0f..3f), before[SemanticsProperties.ProgressBarRangeInfo])
        assertEquals("الذكر 3 من 3، تمّ 2 من 3", before[SemanticsProperties.StateDescription])

        compose.onNodeWithTag("adhkar_count").performClick()
        assertEquals(1, advances)
        assertEquals(emptyList<Int>(), counts)
        assertEquals(items.lastIndex, session.index)
        // Apply the saved destination supplied by the repository-backed screen.
        compose.runOnIdle { session = session.copy(index = 1) }

        val after = progress.fetchSemanticsNode().config
        assertEquals(ProgressBarRangeInfo(2f, 0f..3f), after[SemanticsProperties.ProgressBarRangeInfo])
        assertEquals("الذكر 2 من 3، تمّ 2 من 3", after[SemanticsProperties.StateDescription])
        assertReadingHeader()
    }

    @Test fun progressBarsJumpInReadingOrderWithoutCountingOrAdvancing() {
        linkReminder()
        val progress = compose.onNodeWithTag("adhkar_list_progress")

        for (index in listOf(ids.lastIndex, 0, 1)) {
            progress.performTouchInput {
                val slotWidth = width.toFloat() / ids.size
                click(Offset(width - slotWidth * (index + 0.5f), center.y))
            }
            compose.onNodeWithContentDescription("الذكر " + latinNumber(index + 1)).assertIsSelected()
            assertEquals(ids[index], session.itemId)
            assertReadingHeader()
        }

        compose.onNodeWithContentDescription("الذكر 4").performClick()
        compose.onNodeWithContentDescription("الذكر 4").assertIsSelected()
        assertEquals(ids[3], session.itemId)
        assertEquals("notification-occurrence", session.occurrenceId)
        assertEquals(emptyList<Int>(), counts)
        assertEquals(0, advances)
    }

    @Test fun quranPassageTitleAppearsOnlyOnceForBothEntryPoints() {
        compose.runOnIdle {
            session = session.copy(index = ids.indexOfFirst { MushafPassages.text(it) != null })
        }
        compose.waitForIdle()
        val title = state.findDhikr(session.itemId)!!.title
        assertReadingHeader()
        compose.onAllNodesWithText(title, useUnmergedTree = true).assertCountEquals(1)
        val text = bounds("adhkar_reader_text")

        linkReminder()

        assertReadingHeader()
        compose.onAllNodesWithText(title, useUnmergedTree = true).assertCountEquals(1)
        assertEquals(text, bounds("adhkar_reader_text"))
    }

    private fun assertKursiOpening() {
        val reading = compose.onNodeWithTag("adhkar_reader_text").fetchSemanticsNode().config
        assertEquals(DisplayTexts.BASMALA.mushafText + "\n" + MushafPassages.text("ayat_kursi"),
            reading[SemanticsProperties.Text].single().text)
        assertEquals(listOf(DisplayTexts.BASMALA.text + "\n" + DhikrCatalog.find("ayat_kursi")!!.text),
            reading[SemanticsProperties.ContentDescription])
    }

    @Test fun ayatKursiStartsWithTheBasmalaInEveryCollection() {
        DhikrCatalog.find("ayat_kursi")!!.categories.forEach { category ->
            compose.runOnIdle {
                val items = state.collectionEntries(category).map { it.id }
                session = DhikrSession(itemIds = items, index = items.indexOf("ayat_kursi"), category = category)
            }
            assertKursiOpening()
        }
    }

    @Test fun ayatKursiKeepsItsBasmalaWhenOpenedFromAReminder() {
        compose.runOnIdle { session = DhikrSession(itemIds = listOf("ayat_kursi")) }
        assertKursiOpening()

        linkReminder()

        assertKursiOpening()
        compose.onNodeWithTag("adhkar_reader_text").performClick()
        assertEquals(listOf(1), counts)
    }

    @Test fun otherQuranReadingsKeepTheirExistingOpenings() {
        listOf("surah_ikhlas", "surah_falaq", "surah_nas", "sleep_last_two_baqarah").forEach { id ->
            compose.runOnIdle { session = DhikrSession(itemIds = listOf(id)) }
            val reading = compose.onNodeWithTag("adhkar_reader_text").fetchSemanticsNode().config
            assertEquals(MushafPassages.text(id), reading[SemanticsProperties.Text].single().text)
            assertEquals(listOf(DhikrCatalog.find(id)!!.text), reading[SemanticsProperties.ContentDescription])
        }
    }

    @Test fun singleDhikrReminderHasNoIndependentSubtitleAndKeepsOneOfOneIndex() {
        compose.runOnIdle { session = DhikrSession(itemIds = listOf(session.itemId)) }
        compose.waitForIdle()
        assertReadingHeader()

        linkReminder()

        assertReadingHeader()
    }

    @Test fun notificationReadingStillCountsAndOffersReminderActions() {
        linkReminder()
        compose.onNodeWithTag("adhkar_count").performClick()
        assertEquals(listOf(1), counts)

        compose.onNodeWithTag("adhkar_reader_menu").performClick()
        compose.onNodeWithTag("adhkar_reader_configure_reminder").assertIsDisplayed()
        compose.onNodeWithTag("adhkar_reader_skip_reminder").assertIsDisplayed()
        compose.onNodeWithTag("adhkar_reader_delete_reminder").assertIsDisplayed()
        compose.onNodeWithTag("adhkar_reader_reminder").assertDoesNotExist()
        compose.onNodeWithTag("adhkar_reader_configure_reminder").performClick()
        assertEquals(1, configuredReminders)
    }

    @Test fun sharhStaysBelowTheCounterAtDefaultAndEnlargedTextSizes() {
        compose.runOnIdle { session = DhikrSession(itemIds = listOf(DhikrCatalog.SALAWAT_ID)) }
        val counter = compose.onNodeWithTag("adhkar_count")
        val sharh = compose.onNodeWithTag("adhkar_explanation_toggle")
        for (scale in listOf(1f, 1.8f)) {
            compose.runOnIdle {
                RuntimeEnvironment.setFontScale(scale)
                WindowInspector.getGlobalWindowViews().forEach { view ->
                    view.dispatchConfigurationChanged(view.resources.configuration)
                }
            }
            counter.assertIsDisplayed()
            sharh.assertIsDisplayed()
            assertTrue(bounds("adhkar_explanation_toggle").top >= bounds("adhkar_count").bottom)
        }

        compose.onNodeWithTag("adhkar_reader_text").performTouchInput { click() }
        assertEquals(listOf(1), counts)
        sharh.performTouchInput { click() }
        compose.onNodeWithTag("adhkar_explanation").assertIsDisplayed()
        assertEquals(listOf(1), counts)
        sharh.performClick()
        compose.onNodeWithTag("adhkar_explanation").assertDoesNotExist()
    }

    @Test fun finishingASalawatReminderShowsItsBenefitsInsteadOfGenericDhikr() {
        compose.runOnIdle {
            session = DhikrSession(itemIds = listOf(DhikrCatalog.SALAWAT_ID), targetCountOverride = 1)
            reminder = DhikrReminder(dhikrId = DhikrCatalog.SALAWAT_ID, targetCount = 1)
        }
        compose.onNodeWithTag("adhkar_closing_card").assertDoesNotExist()
        compose.onNodeWithTag("adhkar_count").performClick()
        assertEquals(listOf(1), counts)
        // Apply the parent's count update, as the repository-backed screen does.
        compose.runOnIdle { session = session.copy(counts = mapOf(DhikrCatalog.SALAWAT_ID to 1)) }
        compose.onNodeWithTag("adhkar_closing_card").assertIsDisplayed()
        val heading = compose.onNodeWithTag("adhkar_closing_reward_heading").fetchSemanticsNode()
            .config[androidx.compose.ui.semantics.SemanticsProperties.Text].single().text
        assertEquals(1, DhikrSalawatClosingTexts.ALL.count { it.heading == heading })
        compose.onNodeWithText("من فضل الذكر").assertDoesNotExist()
    }
}
