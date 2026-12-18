package com.tunisianprayertimes.ui

import kotlinx.coroutines.test.StandardTestDispatcher
import android.app.Application
import android.view.inspector.WindowInspector
import androidx.activity.findViewTreeOnBackPressedDispatcherOwner
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.tunisianprayertimes.quran.QuranRepository
import com.tunisianprayertimes.quran.assets.QuranPack
import com.tunisianprayertimes.quran.assets.QuranPackArchive
import com.tunisianprayertimes.quran.assets.QuranPackFile
import com.tunisianprayertimes.quran.assets.QuranPackLayout
import com.tunisianprayertimes.quran.assets.QuranPackSource
import com.tunisianprayertimes.quran.assets.QuranPackState
import com.tunisianprayertimes.quran.assets.QuranPackStatus
import com.tunisianprayertimes.quran.audio.QuranAudioController
import com.tunisianprayertimes.ui.theme.TunisianPrayerTimesTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ar-rTN-w360dp-h800dp-mdpi", application = Application::class)
class QuranRecitationDownloadPickerTest {
    @get:Rule
    val compose = createComposeRule(effectContext = StandardTestDispatcher())

    private class RecordingSource(initial: Map<String, QuranPackState>) : QuranPackSource {
        override val states = MutableStateFlow(initial)
        val fetched = mutableListOf<Pair<List<String>, Boolean>>()

        override fun fetch(packs: List<QuranPack>, allowMetered: Boolean) {
            fetched += packs.map { it.name } to allowMetered
        }

        override fun confirmMobileData(packs: List<QuranPack>, launcher: ActivityResultLauncher<IntentSenderRequest>) = Unit
        override fun directory(pack: QuranPack): File? = null
        override fun remove(packs: List<QuranPack>) = Unit
        override fun cancel(packs: List<QuranPack>) = Unit
        override fun refresh() = Unit
    }

    private val reciter = "ayoub-qaloun"

    private fun pack(name: String, chapters: IntRange, archiveMB: Long, owner: String = reciter): QuranPack {
        val bytes = archiveMB * 1_000_000L
        // Installed and download sizes deliberately differ so a label using the wrong figure fails.
        return QuranPack(
            name, QuranPack.Kind.Audio, QuranPack.Delivery.Cdn, owner, chapters, bytes * 2,
            QuranPackArchive("$name.zip", bytes, "0".repeat(64)),
            listOf(QuranPackFile("quran/audio/$name.mp3", bytes * 2)),
        )
    }

    private val bundled = pack("bundled", 1..1, 2)
    private val pair = pack("grouped", 2..3, 17)
    private val next = pack("next", 4..6, 5).copy(delivery = QuranPack.Delivery.Play)
    private val underway = pack("underway", 7..14, 8)
    private val waiting = pack("waiting", 15..114, 40)
    private val other = pack("other-reciter", 1..114, 92, owner = "hosary-qaloun")
    private val packs = listOf(bundled, pair, next, underway, waiting, other)
    private val source = RecordingSource(packs.associate { it.name to QuranPackState.Missing })

    private fun show(states: Map<String, QuranPackState> = emptyMap()) {
        source.states.value += states
        QuranRepository.load(ApplicationProvider.getApplicationContext<Application>())
        val media = QuranMedia(QuranPackLayout("https://cdn.example/", packs), source, setOf(bundled.name), metered = { true })
        val voice = QuranAudioController.reciters.single { it.id == reciter }
        compose.setContent {
            var open by remember { mutableStateOf(true) }
            TunisianPrayerTimesTheme(fontFamily = AppFontFamily) {
                if (open) QuranRecitationDownloadPicker(media, voice, onDismiss = { open = false })
            }
        }
    }

    private fun click(tag: String) {
        compose.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick)
    }

    private fun select(scopeTag: String) {
        compose.waitUntil(10_000) { compose.onAllNodesWithTag(scopeTag).fetchSemanticsNodes().isNotEmpty() }
        click(scopeTag)
    }

    @Test
    fun selectingAChapterShowsItsCompanionAndTheEntirePackSizeBeforeDownloading() {
        show()
        select("quran_offline_audio_surah_2")
        for (text in listOf("البقرة", "آل عمران", quranSize(pair.archive.bytes))) {
            compose.onAllNodesWithText(text, substring = true)[0].assertIsDisplayed()
        }
        assertTrue(source.fetched.isEmpty())

        click("quran_offline_audio_download")
        assertEquals(listOf(listOf(pair.name) to true), source.fetched)
        compose.onNodeWithTag("quran_offline_audio_picker_close").assertDoesNotExist()
    }

    @Test
    fun surahSearchAcceptsVocalizedNamesAndBothFormsOfArabicDigits() {
        show()
        val search = compose.onNodeWithTag("quran_offline_audio_search")
        val list = compose.onNodeWithTag("quran_offline_audio_picker_list")
        for ((query, number) in listOf("١١٤" to 114, "۱۱۳" to 113, "3" to 3, "الْبَقَرَة" to 2)) {
            list.performScrollToNode(hasTestTag("quran_offline_audio_search"))
            search.performTextReplacement(query)
            compose.onNodeWithTag("quran_offline_audio_full").assertDoesNotExist()
            val tag = "quran_offline_audio_surah_$number"
            list.performScrollToNode(hasTestTag(tag))
            compose.onNodeWithTag(tag).assertIsDisplayed()
            compose.onNodeWithTag("quran_offline_audio_surah_1").assertDoesNotExist()
        }
        search.performTextReplacement("")
        compose.onNodeWithTag("quran_offline_audio_full").assertIsDisplayed()
        search.performTextReplacement("٢")
        click("quran_offline_audio_surah_2")
        compose.onAllNodesWithText("البقرة", substring = true)[0].assertIsDisplayed()
        assertTrue(source.fetched.isEmpty())
    }

    @Test
    fun goingBackFromConfirmationCanChooseAnotherSurahForTheSameReciter() {
        show()
        select("quran_offline_audio_surah_2")
        click("quran_offline_audio_picker_back")
        compose.onNodeWithTag("quran_offline_audio_full").assertIsDisplayed()
        compose.onNodeWithTag("quran_offline_audio_download").assertDoesNotExist()
        val another = "quran_offline_audio_surah_4"
        compose.onNodeWithTag("quran_offline_audio_picker_list").performScrollToNode(hasTestTag(another))
        click(another)
        compose.onAllNodesWithText("أيوب الركباوي", substring = true)[0].assertIsDisplayed()
        assertTrue(source.fetched.isEmpty())
        click("quran_offline_audio_download")
        assertEquals(listOf(listOf(next.name) to true), source.fetched)
    }

    @Test
    fun systemBackReturnsToScopesThenDismissesWithoutDownloading() {
        show()
        select("quran_offline_audio_full")
        fun pressDialogBack() = compose.runOnIdle {
            val window = WindowInspector.getGlobalWindowViews().last { it.isAttachedToWindow }
            requireNotNull(window.findViewTreeOnBackPressedDispatcherOwner()).onBackPressedDispatcher.onBackPressed()
        }
        pressDialogBack()
        compose.onNodeWithTag("quran_offline_audio_full").assertIsDisplayed()
        pressDialogBack()
        compose.onNodeWithTag("quran_offline_audio_picker_list").assertDoesNotExist()
        compose.onNodeWithTag("quran_offline_audio_picker_close").assertDoesNotExist()
        assertTrue(source.fetched.isEmpty())
    }

    @Test
    @Config(qualifiers = "ar-rTN-w320dp-h640dp-mdpi")
    fun scrollingTheSurahsAtLargeFontKeepsCloseAndConfirmationWithinReach() {
        RuntimeEnvironment.setFontScale(2f)
        show()
        val list = compose.onNodeWithTag("quran_offline_audio_picker_list")
        val close = compose.onNodeWithTag("quran_offline_audio_picker_close")
        val closeBeforeScroll = close.assertIsDisplayed().getUnclippedBoundsInRoot()
        list.performScrollToNode(hasTestTag("quran_offline_audio_surah_16"))
        val row = compose.onNodeWithTag("quran_offline_audio_surah_16").assertIsDisplayed()
        val rowBounds = row.getUnclippedBoundsInRoot()
        assertTrue(rowBounds.bottom - rowBounds.top >= 48.dp)
        assertTrue(closeBeforeScroll.bottom - closeBeforeScroll.top >= 48.dp)
        assertEquals(closeBeforeScroll, close.assertIsDisplayed().getUnclippedBoundsInRoot())
        click("quran_offline_audio_surah_16")
        compose.onNodeWithTag("quran_offline_audio_picker_back").assertIsDisplayed()
        val download = compose.onNodeWithTag("quran_offline_audio_download").performScrollTo().assertIsDisplayed()
        val bounds = download.getUnclippedBoundsInRoot()
        assertTrue(bounds.bottom - bounds.top >= 48.dp)
        assertTrue(download.fetchSemanticsNode().boundsInRoot.height + 1 >= (bounds.bottom - bounds.top).value)
        click("quran_offline_audio_picker_close")
        compose.onNodeWithTag("quran_offline_audio_picker_list").assertDoesNotExist()
        assertTrue(source.fetched.isEmpty())
    }

    @Test
    fun fullRecitationQueuesOnlyMissingIdlePacksAndExcludesOtherVoices() {
        show(mapOf(
            underway.name to QuranPackState(QuranPackStatus.Downloading),
            waiting.name to QuranPackState(QuranPackStatus.WaitingForWifi),
        ))
        select("quran_offline_audio_full")
        compose.onAllNodesWithText(quranSize(pair.archive.bytes + next.archive.bytes), substring = true)[0].assertIsDisplayed()
        assertTrue(source.fetched.isEmpty())

        click("quran_offline_audio_download")
        assertEquals(listOf(listOf(pair.name, next.name) to false), source.fetched)
    }
}
