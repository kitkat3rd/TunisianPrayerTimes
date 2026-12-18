package com.tunisianprayertimes.ui

import kotlinx.coroutines.test.StandardTestDispatcher
import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.inspector.WindowInspector
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.tunisianprayertimes.R
import com.tunisianprayertimes.quran.QuranVerseReference
import com.tunisianprayertimes.quran.assets.QuranDownloadProblem
import com.tunisianprayertimes.quran.assets.QuranPack
import com.tunisianprayertimes.quran.assets.QuranPackArchive
import com.tunisianprayertimes.quran.assets.QuranPackFile
import com.tunisianprayertimes.quran.assets.QuranPackLayout
import com.tunisianprayertimes.quran.assets.QuranPackSource
import com.tunisianprayertimes.quran.assets.QuranPackState
import com.tunisianprayertimes.quran.assets.QuranPackStatus
import com.tunisianprayertimes.quran.tafsir.TafsirBook
import com.tunisianprayertimes.quran.tafsir.TafsirCatalogStatus
import com.tunisianprayertimes.quran.tafsir.tafsirFixtureRepository
import com.tunisianprayertimes.ui.theme.TunisianPrayerTimesTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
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
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ar-rTN-w360dp-h800dp-mdpi", application = Application::class)
class QuranDownloadsTest {
    @get:Rule
    val compose = createComposeRule(effectContext = StandardTestDispatcher())

    private class FakeSource : QuranPackSource {
        override val states = MutableStateFlow<Map<String, QuranPackState>>(emptyMap())
        val fetched = mutableListOf<Pair<List<String>, Boolean>>()
        val confirmed = mutableListOf<String>()
        val removed = mutableListOf<String>()
        override fun directory(pack: QuranPack): File? = null
        override fun fetch(packs: List<QuranPack>, allowMetered: Boolean) { fetched += packs.map { it.name } to allowMetered }
        override fun confirmMobileData(packs: List<QuranPack>, launcher: ActivityResultLauncher<IntentSenderRequest>) { confirmed += packs.map { it.name } }
        override fun remove(packs: List<QuranPack>) { removed += packs.map { it.name } }
        val cancelled = mutableListOf<String>()
        override fun cancel(packs: List<QuranPack>) { cancelled += packs.map { it.name } }
        override fun refresh() = Unit
    }

    private fun pack(
        name: String,
        kind: QuranPack.Kind,
        surahs: IntRange? = null,
        bytes: Long = 30_000_000L,
        reciterId: String = "hosary-qaloun",
    ) = QuranPack(
        name, kind, QuranPack.Delivery.Play, reciterId.takeIf { kind == QuranPack.Kind.Audio }, surahs, bytes,
        QuranPackArchive("v1/packs/$name-0123456789ab.zip", bytes, "0".repeat(64)), listOf(QuranPackFile("quran/x/$name", bytes)),
    )

    private val pages = pack("quran_vector", QuranPack.Kind.Vector, bytes = 33_737_260L)
    private val first = pack("quran_hosary_01", QuranPack.Kind.Audio, 1..1, 1_000_000L)
    private val second = pack("quran_hosary_02", QuranPack.Kind.Audio, 2..2, 168_000_000L)
    private val rest = pack("quran_hosary_03", QuranPack.Kind.Audio, 3..114, 100_000_000L)
    private val layout = QuranPackLayout("https://cdn.example/", listOf(pages, first, second, rest))

    private fun media(source: FakeSource, metered: Boolean = false, bundled: Set<String> = emptySet()) =
        QuranMedia(layout, source, bundled, metered = { metered })

    private val books = listOf(
        "muyassar" to "التفسير الميسر", "mukhtasar" to "المختصر في تفسير القرآن الكريم",
        "gharib" to "الميسر في غريب القرآن الكريم", "juzayy" to "التسهيل لعلوم التنزيل", "ashur" to "التحرير والتنوير",
    ).map { (id, title) -> TafsirBook(id, title, "الناشر", "الطبعة", true, setOf(1), pack = "quran_tafsir_$id") }
    private val bookPacks = books.mapIndexed { index, book ->
        val bytes = (index + 1) * 1_000_000L
        pack(requireNotNull(book.pack), QuranPack.Kind.Tafsir, bytes = bytes)
            .copy(files = listOf(QuranPackFile("quran/tafsir/${book.id}.db", bytes)))
    }

    @Test
    fun restoredVerseDoesNotDownloadUntilAReaderExplicitlySelectsAPack() {
        val source = FakeSource()
        val media = QuranMedia(QuranPackLayout(layout.cdn, bookPacks), source, emptySet(), tafsirBooks = books)
        val session = QuranTafsirSession(tafsirFixtureRepository({ null }), QuranVerseReference(1, 3))
        session.catalog = TafsirCatalogStatus.AVAILABLE to books
        val confirmations = mutableListOf<List<String>>()
        fun dispatch() = session.startRequestedBooks(media) { packs -> confirmations += packs.map { it.name } }
        dispatch()
        assertTrue(source.fetched.isEmpty())
        assertTrue(confirmations.isEmpty())

        media.states = mapOf(
            "quran_tafsir_juzayy" to QuranPackState.Available,
            "quran_tafsir_ashur" to QuranPackState(QuranPackStatus.Downloading),
            "quran_tafsir_mukhtasar" to QuranPackState(QuranPackStatus.WaitingForWifi),
            "quran_tafsir_gharib" to QuranPackState(QuranPackStatus.NeedsConfirmation),
        )
        for (id in listOf("muyassar", "mukhtasar", "ashur", "juzayy", "mukhtasar", "unknown")) session.requestBook(id)
        dispatch()
        dispatch()
        assertEquals(listOf(listOf("quran_tafsir_muyassar") to true), source.fetched)
        assertEquals(listOf(listOf("quran_tafsir_mukhtasar")), confirmations)
        session.requestBook("gharib")
        dispatch()
        assertEquals(listOf(listOf("quran_tafsir_mukhtasar"), listOf("quran_tafsir_gharib")), confirmations)
        assertEquals(1, source.fetched.size)
        assertEquals(QuranVerseReference(1, 3), session.verse)
    }

    @Test
    fun downloadsOnlyListsBooksWhoseNamesAndPackIdsAgreeWithTheReleasedCatalog() {
        val full = QuranPackLayout(layout.cdn, layout.packs + bookPacks.reversed())
        val catalog = books.filterNot { it.id == "ashur" }.map {
            if (it.id == "juzayy") it.copy(pack = books.first().pack) else it
        }
        val bundled = setOf(requireNotNull(books.first().pack))
        val media = QuranMedia(full, FakeSource(), bundled, tafsirBooks = catalog)
        assertEquals(setOf("mukhtasar", "gharib"), media.tafsirPacks.map { it.tafsirBookId }.toSet())
        assertEquals(bookPacks[2], media.tafsir("gharib"))
        assertEquals(null, media.tafsir("juzayy"))
        assertEquals(null, media.tafsir("ashur"))
        assertEquals(null, media.tafsir("muyassar"))
    }

    @Test
    fun aBookRequestedWhileReadingCanUseMobileDataAndCancelItsOwnDownload() {
        val source = FakeSource()
        val allPacks = QuranPackLayout(layout.cdn, layout.packs + bookPacks)
        val media = QuranMedia(allPacks, source, emptySet(), tafsirBooks = books)
        val selected = requireNotNull(media.tafsir("juzayy"))
        var starts = 0
        var cancellations = 0
        compose.setContent {
            QuranTafsirDownloadCard(media, selected, onUseMobileData = {},
                onDownloadStarted = { starts++ }, onDownloadCancelled = { cancellations++ })
        }
        compose.onNodeWithText("نزّل التفسير (${quranSize(selected.archive.bytes)})").assertIsDisplayed()
        assertTrue(source.fetched.isEmpty())
        compose.onNodeWithTag("quran_tafsir_download").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf(listOf(selected.name) to true), source.fetched)
        assertEquals(1, starts)
        compose.runOnIdle { media.states = mapOf(selected.name to QuranPackState(QuranPackStatus.Pending)) }
        compose.onNodeWithTag("quran_tafsir_cancel").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf(selected.name), source.cancelled)
        assertEquals(1, cancellations)
    }

    @Test
    fun readerLabelsTheOptionalWordMeaningsAndTheirDownloadSize() {
        val source = FakeSource()
        val media = QuranMedia(QuranPackLayout(layout.cdn, bookPacks), source, emptySet(), tafsirBooks = books)
        val glossary = requireNotNull(media.tafsir("gharib"))
        compose.setContent { QuranTafsirDownloadCard(media, glossary, onUseMobileData = {}) }
        compose.onNodeWithText("نزّل معاني الكلمات (${quranSize(glossary.archive.bytes)})").assertIsDisplayed()
        compose.onNodeWithTag("quran_tafsir_download").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf(listOf(glossary.name) to true), source.fetched)
    }

    @Test
    fun downloadsSheetShowsFiveBooksAndActsOnlyOnTheSelectedOne() {
        val source = FakeSource()
        val allPacks = QuranPackLayout(layout.cdn, layout.packs + bookPacks.reversed())
        val media = QuranMedia(allPacks, source, emptySet(), tafsirBooks = books)
        val glossary = requireNotNull(media.tafsir("gharib"))
        val concise = requireNotNull(media.tafsir("muyassar"))
        media.states = mapOf(first.name to QuranPackState.Available, concise.name to QuranPackState.Available)
        val deletedReciters = mutableListOf<String>()
        compose.setContent { QuranDownloadsSheet(media, rememberMobileDataLauncher(), onCancelPages = {}, onDeleted = { deletedReciters += it }, onDismiss = {}) }
        assertTrue(source.fetched.isEmpty())
        for (book in books) {
            val card = hasAnyAncestor(hasTestTag("quran_tafsir_card_${book.id}"))
            compose.onNode(card and hasText(book.title, substring = true)).performScrollTo().assertIsDisplayed()
        }
        val inGlossary = hasAnyAncestor(hasTestTag("quran_tafsir_card_gharib"))
        fun glossaryAction(tag: String) = compose.onNode(inGlossary and hasTestTag("quran_tafsir_$tag"))
        glossaryAction("download").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf(listOf(glossary.name) to true), source.fetched)
        fun setGlossary(state: QuranPackState) = compose.runOnIdle {
            media.states = media.states + (glossary.name to state)
        }
        setGlossary(QuranPackState(QuranPackStatus.Downloading, 1_500_000, 3_000_000))
        glossaryAction("progress").performScrollTo().assertIsDisplayed()
        glossaryAction("cancel").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf(glossary.name), source.cancelled)
        setGlossary(QuranPackState(QuranPackStatus.NeedsConfirmation))
        glossaryAction("mobile_data").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf(glossary.name), source.confirmed)
        setGlossary(QuranPackState(QuranPackStatus.Failed, problem = QuranDownloadProblem.Storage))
        compose.onNode(inGlossary and hasText(quranDownloadProblemText(QuranDownloadProblem.Storage))).assertExists()
        glossaryAction("download").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf(listOf(glossary.name) to true, listOf(glossary.name) to true), source.fetched)
        setGlossary(QuranPackState.Available)
        glossaryAction("download_options").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag("quran_tafsir_delete").performSemanticsAction(SemanticsActions.OnClick)
        assertTrue(source.removed.isEmpty())
        compose.onNodeWithTag("quran_tafsir_delete_confirm").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf(glossary.name), source.removed)
        assertTrue(deletedReciters.isEmpty())
    }

    @Test
    fun returningToDownloadedPagesStartsWithTheSourcesCurrentSnapshot() {
        val source = FakeSource().apply { states.value = mapOf(pages.name to QuranPackState.Available) }
        val media = media(source)
        assertTrue(media.pagesStateKnown)
        assertTrue(media.pagesReady)
        compose.setContent {
            QuranPagesEmptyState(media, onDownload = {}, onUseMobileData = {}, onCancel = {})
            QuranPagesDownloadRow(media, onDownload = {}, onUseMobileData = {}, onCancel = {})
        }
        compose.onNodeWithTag("quran_pages_empty").assertDoesNotExist()
        compose.onNodeWithTag("quran_pages_download").assertIsDisplayed()
        compose.onNodeWithTag("quran_pages_download_button").assertDoesNotExist()
    }

    @Test
    fun manualPageDownloadShowsTheSizeAndCanBeCancelled() {
        val source = FakeSource()
        val media = media(source, metered = true)
        val prefs = ApplicationProvider.getApplicationContext<Application>()
            .getSharedPreferences("quran_page_test", Context.MODE_PRIVATE)
        assertFalse(media.pagesStateKnown)
        compose.setContent {
            QuranPagesEmptyState(
                media,
                onDownload = { media.fetch(listOf(pages), allowMetered = true) },
                onUseMobileData = {},
                onCancel = { media.cancelPageDownload(prefs) },
            )
        }
        compose.onNodeWithTag("quran_pages_empty").assertDoesNotExist()
        compose.runOnIdle { media.states = mapOf(pages.name to QuranPackState.Missing) }
        assertTrue(media.pagesStateKnown)
        compose.onNodeWithTag("quran_pages_empty").assertIsDisplayed()
        val emptyState = hasAnyAncestor(hasTestTag("quran_pages_empty"))
        compose.onNode(emptyState and hasText(quranSize(pages.archive.bytes), substring = true)).assertIsDisplayed()
        assertTrue(source.fetched.isEmpty())
        compose.onNode(emptyState and hasTestTag("quran_pages_download_button")).performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf(listOf(pages.name) to true), source.fetched)
        compose.runOnIdle {
            media.states = mapOf(pages.name to QuranPackState(QuranPackStatus.Downloading, 8_000_000L, pages.archive.bytes))
        }
        compose.onNode(emptyState and hasText(quranSize(pages.archive.bytes))).assertIsDisplayed()
        compose.onNode(emptyState and hasTestTag("quran_pages_cancel")).performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf(pages.name), source.cancelled)
    }

    @Test
    fun automaticPageDownloadWaitsForKnownMissingPagesAndAnUnmeteredConnection() = runBlocking {
        val prefs = ApplicationProvider.getApplicationContext<Application>()
            .getSharedPreferences("quran_page_test", Context.MODE_PRIVATE)
        val source = FakeSource()
        val unmetered = media(source)
        unmetered.downloadPagesAutomatically(prefs)
        assertTrue(source.fetched.isEmpty())

        source.states.value = mapOf(pages.name to QuranPackState.Missing)
        media(source, metered = true).downloadPagesAutomatically(prefs)
        assertTrue(source.fetched.isEmpty())

        unmetered.states = source.states.value
        unmetered.downloadPagesAutomatically(prefs)
        assertEquals(listOf(listOf(pages.name) to false), source.fetched)
        unmetered.states = mapOf(pages.name to QuranPackState(QuranPackStatus.Downloading))
        unmetered.downloadPagesAutomatically(prefs)
        assertEquals(1, source.fetched.size)
    }

    @Test
    fun cancellingPageDownloadKeepsItManualOnTheNextVisit() = runBlocking {
        val prefs = ApplicationProvider.getApplicationContext<Application>()
            .getSharedPreferences("quran_page_test", Context.MODE_PRIVATE)
        val source = FakeSource().apply {
            states.value = mapOf(pages.name to QuranPackState(QuranPackStatus.Downloading))
        }
        media(source).cancelPageDownload(prefs)
        source.states.value = mapOf(pages.name to QuranPackState.Missing)

        val reopened = media(source)
        reopened.downloadPagesAutomatically(prefs)
        assertTrue(source.fetched.isEmpty())
        assertEquals(listOf(pages.name), source.cancelled)
        reopened.fetch(listOf(pages), allowMetered = true)
        assertEquals(listOf(listOf(pages.name) to true), source.fetched)
    }

    @Test
    fun aRecitationStartsOnceItsChaptersAreDownloaded() {
        val source = FakeSource()
        val media = media(source)
        val starter = QuranRecitationStarter { media }
        var started = 0
        starter.start("hosary-qaloun", 1..2) { started++ }
        assertEquals(0, started)
        // One recitation is worth mobile data; the listener asked for it.
        assertEquals(listOf(listOf("quran_hosary_01", "quran_hosary_02") to true), source.fetched)
        assertEquals(listOf("quran_hosary_01", "quran_hosary_02"), starter.pendingPacks.map { it.name })

        media.states = mapOf("quran_hosary_01" to QuranPackState.Available)
        starter.onStatesChanged()
        assertEquals(0, started)
        media.states = media.states + ("quran_hosary_02" to QuranPackState.Available)
        starter.onStatesChanged()
        starter.onStatesChanged()
        assertEquals(1, started)
        assertTrue(starter.pendingPacks.isEmpty())
    }

    @Test
    fun aRecitationOnTheDeviceStartsAtOnceAndFetchesTheNextChapterOnWifiOnly() {
        val source = FakeSource()
        val onWifi = media(source).apply { states = mapOf("quran_hosary_01" to QuranPackState.Available) }
        var started = 0
        QuranRecitationStarter { onWifi }.start("hosary-qaloun", 1..1) { started++ }
        assertEquals(1, started)
        assertEquals(listOf(listOf("quran_hosary_02") to false), source.fetched)

        val metered = FakeSource()
        val onMobile = media(metered, metered = true).apply { states = mapOf("quran_hosary_01" to QuranPackState.Available) }
        QuranRecitationStarter { onMobile }.start("hosary-qaloun", 1..1) { started++ }
        assertEquals(2, started)
        assertTrue(metered.fetched.isEmpty())
    }

    @Test
    fun aWaitingRecitationIsForgottenWhenTheReaderLeaves() {
        val source = FakeSource()
        val media = media(source)
        val starter = QuranRecitationStarter { media }
        var started = 0
        starter.start("hosary-qaloun", 3..3) { started++ }
        starter.cancel()
        media.states = mapOf("quran_hosary_03" to QuranPackState.Available)
        starter.onStatesChanged()
        assertEquals(0, started)
        // Leaving only forgets the start: the download goes on.
        assertTrue(source.cancelled.isEmpty())
    }

    @Test
    fun cancellingAWaitingRecitationStopsOnlyTheDownloadItAskedFor() {
        val source = FakeSource()
        // The third chapter was already coming, from «تنزيل كل التلاوات».
        val media = media(source).apply { states = mapOf("quran_hosary_03" to QuranPackState(QuranPackStatus.Downloading, 1L, 100L)) }
        val starter = QuranRecitationStarter { media }
        var started = 0
        starter.start("hosary-qaloun", 2..3) { started++ }
        starter.cancelDownload()
        assertEquals(listOf("quran_hosary_02"), source.cancelled)
        assertTrue(starter.pendingPacks.isEmpty())
        media.states = mapOf("quran_hosary_02" to QuranPackState.Available, "quran_hosary_03" to QuranPackState.Available)
        starter.onStatesChanged()
        assertEquals(0, started)
    }

    @Test
    fun bundledPacksNeedNoDownload() {
        val source = FakeSource()
        val media = media(source, bundled = setOf("quran_vector", "quran_hosary_01", "quran_hosary_02", "quran_hosary_03"))
        var started = 0
        QuranRecitationStarter { media }.start("hosary-qaloun", 1..114) { started++ }
        assertEquals(1, started)
        assertTrue(media.pagesReady)
        assertTrue(source.fetched.isEmpty())
    }

    @Test
    fun pagesRowOffersTheDownloadThenShowsItsProgressAndProblems() {
        val source = FakeSource().apply { states.value = mapOf(pages.name to QuranPackState.Missing) }
        val media = media(source)
        val downloads = mutableListOf<Boolean>()
        compose.setContent { QuranPagesDownloadRow(media, onDownload = { downloads += it }, onUseMobileData = {}, onCancel = {}) }

        compose.onNodeWithText(quranSize(pages.archive.bytes)).assertIsDisplayed()
        compose.onNodeWithTag("quran_pages_download_button").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf(true), downloads)

        media.states = mapOf(pages.name to QuranPackState(QuranPackStatus.Downloading, pages.archive.bytes / 2, pages.archive.bytes))
        compose.onNodeWithText("جارٍ التنزيل", substring = true).assertIsDisplayed()
        compose.onNodeWithTag("quran_pages_progress").assertIsDisplayed()

        media.states = mapOf(pages.name to QuranPackState(QuranPackStatus.WaitingForWifi, 0, pages.archive.bytes))
        compose.onNodeWithTag("quran_pages_mobile_data").assertIsDisplayed()

        media.states = mapOf(pages.name to QuranPackState(QuranPackStatus.Failed, problem = QuranDownloadProblem.Storage))
        compose.onNodeWithText("لا توجد مساحة كافية على الجهاز.").assertIsDisplayed()
        compose.onNodeWithTag("quran_pages_retry").assertIsDisplayed()

        media.states = mapOf(pages.name to QuranPackState.Available)
        compose.onNodeWithTag("quran_pages_download_button").assertDoesNotExist()
        compose.onNodeWithText("محمّلة · ${quranSize(pages.archive.bytes)}").assertIsDisplayed()
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun eachReciterHasOneDownloadEntryAndCompletedRecitersCanBeDeletedAfterConfirmation() {
        val (source, deletedReciters) = showReciters(fontScale = 1f, previewSuffix = "standard")
        savePreview("downloads-standard")
        val chooseOther = compose.onNodeWithTag("quran_audio_choose_scope_ayoub-qaloun").performScrollTo().assertIsDisplayed()
        chooseOther.performSemanticsAction(SemanticsActions.OnClick)
        savePreview("scope-standard")
        compose.onNodeWithTag("quran_offline_audio_full").performSemanticsAction(SemanticsActions.OnClick)
        assertTrue(source.fetched.isEmpty())
        savePreview("confirmation-standard")
        compose.onNodeWithTag("quran_offline_audio_download").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf(listOf("quran_ayoub_01") to false), source.fetched)
        compose.onNodeWithTag("quran_offline_audio_picker_close").assertDoesNotExist()

        compose.onNodeWithTag("quran_audio_download_options_hosary-qaloun").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag("quran_audio_delete_downloads").performSemanticsAction(SemanticsActions.OnClick)
        assertTrue(source.removed.isEmpty())
        compose.onNodeWithTag("quran_audio_delete_confirm").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf(first.name, second.name, rest.name), source.removed)
        assertEquals(listOf("hosary-qaloun"), deletedReciters)
    }

    @Test
    @Config(qualifiers = "ar-rTN-w320dp-h640dp-mdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun downloadAndDeleteControlsStayReachableAtDoubleTextSizeOnAnArabicPhone() {
        showReciters(fontScale = 2f, previewSuffix = "large")
        savePreview("downloads-large")
        val sheet = compose.onNodeWithTag("quran_downloads_sheet").getUnclippedBoundsInRoot()
        for (tag in listOf("quran_audio_download_options_hosary-qaloun", "quran_audio_choose_scope_ayoub-qaloun")) {
            val control = compose.onNodeWithTag(tag).performScrollTo().assertIsDisplayed()
            val bounds = control.getUnclippedBoundsInRoot()
            val visible = control.fetchSemanticsNode().boundsInRoot
            assertTrue("$tag stays between the phone's edges", bounds.left >= sheet.left && bounds.right <= sheet.right)
            assertTrue("$tag has a 48dp touch target", bounds.bottom - bounds.top >= 48.dp)
            assertTrue("$tag is vertically visible after scrolling", visible.height + 1 >= (bounds.bottom - bounds.top).value)
            assertTrue("$tag is horizontally visible after scrolling", visible.width + 1 >= (bounds.right - bounds.left).value)
        }
        val longBook = hasAnyAncestor(hasTestTag("quran_tafsir_card_mukhtasar"))
        compose.onNodeWithTag("quran_tafsir_card_mukhtasar").performScrollTo().assertIsDisplayed()
        compose.onNode(longBook and hasText(books[1].title)).assertIsDisplayed()
        compose.onNode(longBook and hasTestTag("quran_tafsir_download_options")).assertIsDisplayed()
        savePreview("downloads-large-scroll")
        compose.onNodeWithTag("quran_audio_download_options_hosary-qaloun").performScrollTo()
            .performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag("quran_audio_delete_downloads").assertIsDisplayed()
        compose.onNodeWithTag("quran_audio_delete_downloads").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithText("إلغاء").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag("quran_audio_choose_scope_ayoub-qaloun").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag("quran_offline_audio_full").assertIsDisplayed()
        savePreview("scope-large")
        compose.onNodeWithTag("quran_offline_audio_full").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag("quran_offline_audio_download").assertIsDisplayed()
        savePreview("confirmation-large")
    }

    private fun showReciters(fontScale: Float, previewSuffix: String): Pair<FakeSource, List<String>> {
        RuntimeEnvironment.setFontScale(fontScale)
        val source = FakeSource()
        val other = pack("quran_ayoub_01", QuranPack.Kind.Audio, 1..114, reciterId = "ayoub-qaloun")
        val media = QuranMedia(QuranPackLayout(layout.cdn, listOf(pages, first, second, rest, other) + bookPacks), source, emptySet(), tafsirBooks = books).apply {
            states = mapOf(this@QuranDownloadsTest.pages.name to QuranPackState.Available, first.name to QuranPackState.Available,
                second.name to QuranPackState.Available, rest.name to QuranPackState.Available,
                other.name to QuranPackState.Missing, bookPacks[1].name to QuranPackState.Available)
        }
        val deleted = mutableListOf<String>()
        showDownloads(media, onDeleted = { deleted += it }, startInDownloads = false)
        compose.onNodeWithTag("quran_reciter_sheet").assertIsDisplayed()
        compose.onNodeWithText("نزّل الكل").assertDoesNotExist()
        savePreview("reciters-$previewSuffix")
        val manage = compose.onNodeWithTag("quran_manage_downloads").performScrollTo().assertIsDisplayed()
        savePreview("reciters-$previewSuffix-manage")
        manage.performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag("quran_audio_choose_scope_ayoub-qaloun").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("quran_audio_choose_scope_hosary-qaloun").assertDoesNotExist()
        compose.onNodeWithTag("quran_offline_audio_choose").assertDoesNotExist()
        compose.onNodeWithTag("quran_audio_download_all").assertDoesNotExist()
        return source to deleted
    }

    @Test
    fun theReciterCardConfirmsOnlyTheRelevantWaitAndCanCancelTheRemainingDownload() {
        val source = FakeSource()
        val media = media(source)
        media.states = mapOf(pages.name to QuranPackState.Available, first.name to QuranPackState.Available,
            second.name to QuranPackState(QuranPackStatus.NeedsConfirmation),
            rest.name to QuranPackState(QuranPackStatus.WaitingForWifi))
        showDownloads(media)
        compose.onNodeWithTag("quran_audio_choose_scope_hosary-qaloun").assertDoesNotExist()
        fun act(tag: String) = compose.onNodeWithTag("quran_audio_$tag").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        act("mobile_data")
        assertEquals(listOf(second.name), source.confirmed)
        compose.runOnIdle { media.states += second.name to QuranPackState.Available }
        val context = ApplicationProvider.getApplicationContext<Application>()
        val partial = context.getString(R.string.quran_offline_audio_partial, "2", "114")
        compose.onNodeWithText(partial).performScrollTo().assertIsDisplayed()
        act("mobile_data")
        assertEquals(listOf(second.name, rest.name), source.confirmed)
        compose.runOnIdle {
            media.states += rest.name to QuranPackState(QuranPackStatus.Downloading, 50_000_000L, rest.archive.bytes)
        }
        val progress = context.getString(R.string.quran_offline_audio_progress, quranPercent(219f / 269f))
        compose.onNodeWithText(progress).performScrollTo().assertIsDisplayed()
        act("cancel_download")
        assertEquals(listOf(rest.name), source.cancelled)
        assertTrue(source.removed.isEmpty())
    }

    private fun showDownloads(media: QuranMedia, onDeleted: (String) -> Unit = {}, startInDownloads: Boolean = true) {
        compose.setContent {
            var downloads by remember { mutableStateOf(startInDownloads) }
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                TunisianPrayerTimesTheme(fontFamily = AppFontFamily) {
                    if (downloads) {
                        QuranDownloadsSheet(media, rememberMobileDataLauncher(), onCancelPages = {}, onDeleted = onDeleted, onDismiss = {})
                    } else {
                        QuranReciterSheet("hosary-qaloun", media, onSelect = {}, onManage = { downloads = true }, onDismiss = {})
                    }
                }
            }
        }
    }

    private fun savePreview(name: String) {
        val directory = System.getenv("QURAN_DOWNLOAD_PREVIEW_DIR") ?: return
        compose.waitForIdle()
        // Draw the modal's Android window because Robolectric cannot dispatch captureToImage's redraw.
        val bitmap = compose.runOnIdle {
            val view = WindowInspector.getGlobalWindowViews().last { it.isAttachedToWindow && it.width > 0 && it.height > 0 }
            Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
        }
        val file = File(directory, "$name.png")
        requireNotNull(file.parentFile).mkdirs()
        file.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        bitmap.recycle()
    }
}
