package com.tunisianprayertimes.ui

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.tunisianprayertimes.R
import com.tunisianprayertimes.quran.QuranMushafText
import com.tunisianprayertimes.quran.QuranVerseReference
import com.tunisianprayertimes.quran.tafsir.*
import com.tunisianprayertimes.ui.theme.CardBg
import com.tunisianprayertimes.ui.theme.TextDark
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class TafsirCatalog(val books: List<TafsirBook>, val status: TafsirCatalogStatus, val firstInstalled: String?)

private fun bookRevision(revisions: Any?, bookId: String?): Any? =
    if (revisions is Map<*, *>) revisions[bookId] else revisions

/** Null while a request is in flight. A new book or verse starts with no old text on screen. */
@Composable
private fun <T> loadTafsir(vararg keys: Any?, load: () -> T): Result<T>? = key(keys.toList()) {
    produceState<Result<T>?>(null) {
        value = try {
            Result.success(withContext(Dispatchers.IO) { load() })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }.value
}

private val conciseBooks = listOf("muyassar", "mukhtasar")
private val scholarlyBooks = listOf("juzayy", "ashur")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QuranTafsirPanel(
    repository: TafsirRepository,
    verse: QuranVerseReference,
    surahName: (Int) -> String,
    verseText: (QuranVerseReference) -> String?,
    onVerseChange: (QuranVerseReference) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    intro: Boolean = false,
    forceFull: Boolean = false,
    isProtected: (Set<QuranVerseReference>) -> Boolean,
    onReadAnyway: (Set<QuranVerseReference>) -> Unit,
    onReview: (Set<QuranVerseReference>) -> Unit,
    onPassageShown: (Set<QuranVerseReference>) -> Unit,
    onTouch: () -> Unit,
    packRevision: Any? = null,
    downloadAction: (@Composable (TafsirBook, () -> Unit, () -> Unit) -> Unit)? = null,
    offPageText: (QuranVerseReference) -> String? = { null },
    onPassageHighlight: (Set<QuranVerseReference>) -> Unit = {},
    onRequestBook: (TafsirBook) -> Unit = {},
    bookDownloadSize: (TafsirBook) -> String? = { null },
) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("quran_tafsir_reader", Context.MODE_PRIVATE) }
    // Reopen the last book from the old two-tab reader, including an explicit choice of commentary.
    var preferred by rememberSaveable {
        val group = if (prefs.getString("tab", null) == "books") "books" else "meaning"
        mutableStateOf(prefs.getString(group, null) ?: "juzayy".takeIf { group == "books" })
    }
    var fontSize by rememberSaveable { mutableIntStateOf(prefs.getInt("size", 19).coerceIn(14, 32)) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    var fontDialog by rememberSaveable { mutableStateOf(false) }
    var aboutId by rememberSaveable { mutableStateOf<String?>(null) }
    var linkedBook by rememberSaveable(verse) { mutableStateOf<String?>(null) }
    var linkedUnit by rememberSaveable(verse) { mutableStateOf<String?>(null) }
    var stepBook by rememberSaveable { mutableStateOf<String?>(null) }
    var stepUnit by rememberSaveable { mutableStateOf<String?>(null) }
    var stepSurah by rememberSaveable { mutableIntStateOf(0) }
    var stepAyah by rememberSaveable { mutableIntStateOf(-1) }
    var retry by remember { mutableIntStateOf(0) }
    val catalogResult = loadTafsir(repository, retry) {
        val listed = repository.books()
        // A first visit should open a book that is already on the phone. The glossary is supplementary.
        val installed = listed.firstOrNull { it.id != "gharib" && repository.isInstalled(it) }
        TafsirCatalog(listed, repository.catalogStatus(), installed?.id)
    }
    val catalog = catalogResult?.getOrNull()
    val books = catalog?.books.orEmpty().associateBy { it.id }
    val choices = (conciseBooks + scholarlyBooks).mapNotNull(books::get)
    val selectedBook = choices.find { it.id == preferred } ?: choices.find { it.id == catalog?.firstInstalled } ?: choices.firstOrNull()
    val choice = when {
        intro -> books["ashur"]
        linkedBook != null -> books[linkedBook]
        else -> selectedBook
    }
    val openingIntro = intro && linkedBook == null
    val targetUnit = if (linkedBook != null) linkedUnit else stepUnit.takeIf {
        stepSurah == verse.surah && stepAyah == verse.ayah && stepBook == choice?.id
    }
    val revision = bookRevision(packRevision, choice?.id)
    val glossaryRevision = if (choice?.id in conciseBooks) bookRevision(packRevision, "gharib") else null
    val result = if (choice != null && !openingIntro) loadTafsir(repository, choice.id, verse, targetUnit, revision, glossaryRevision, retry) {
        repository.read(choice.id, verse, targetUnit)
    } else null
    val introResult = if (openingIntro && choice != null) loadTafsir(repository, verse.surah, revision, retry) {
        repository.introductionReading(verse.surah)
    } else null
    val reading = result?.getOrNull()
    LaunchedEffect(reading, openingIntro) {
        // The complete edition includes a basmala chapter. An earlier sample starts at the opening surah.
        if (!openingIntro && reading?.book?.id == "juzayy" && !reading.unavailable &&
            verse.surah == 1 && verse.ayah == 0 && reading.units.isEmpty()) {
            onVerseChange(QuranVerseReference(1, 1))
        }
    }
    val installedIntro = introResult?.getOrNull()
    val edition = reading?.book ?: installedIntro?.first ?: choice
    val previous = reading?.previous
    val next = reading?.next
    val introduction = installedIntro?.second
    val units = if (openingIntro) listOfNotNull(introduction) else reading?.units.orEmpty()
    val exposed = when {
        openingIntro && introduction != null -> introduction.quotedVerses
        reading != null && (!reading.unavailable || reading.glossary.isNotEmpty()) -> reading.exposed + verse
        else -> emptySet()
    }
    val guarded = if (openingIntro && introduction != null) exposed + verse else exposed
    val blocked = guarded.isNotEmpty() && isProtected(guarded)
    LaunchedEffect(blocked) { if (blocked) aboutId = null }
    val currentShown by rememberUpdatedState(onPassageShown)
    val highlight by rememberUpdatedState(onPassageHighlight)
    val shownVerses = remember(units, verse, blocked, openingIntro, reading?.unavailable) {
        if (blocked || openingIntro) emptySet()
        else if (reading?.unavailable == true) setOf(verse)
        else units.flatMapTo(mutableSetOf()) { unit ->
            (unit.from..unit.to).map { QuranVerseReference(verse.surah, it) }
        }
    }
    LaunchedEffect(shownVerses) { highlight(shownVerses) }
    LifecycleResumeEffect(exposed, blocked) {
        if (!blocked && exposed.isNotEmpty()) currentShown(exposed)
        onPauseOrDispose { }
    }
    val touch by rememberUpdatedState(onTouch)
    val screenHeight = LocalConfiguration.current.screenHeightDp
    val density = LocalDensity.current
    // Reserve room for five reading lines, the toolbar and the verse navigator. Loading the
    // catalogue or switching books must not move the panel or the highlighted mushaf text.
    val lineHeight = with(density) { (fontSize * TafsirLineHeight).sp.toDp() }
    val minimumHeight = 150.dp + lineHeight * 5
    val heightLimit = (screenHeight - 166).coerceAtLeast(0).dp
    val panelHeight = maxOf((screenHeight * .52f).dp, minimumHeight).coerceAtMost(heightLimit)
    val fullOnly = forceFull || heightLimit < 150.dp + lineHeight * 3
    val isFull = fullOnly || expanded
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val mainScroll = key(verse, preferred, stepUnit, openingIntro) { rememberLazyListState() }
    val linkedScroll = key(linkedBook, linkedUnit) { rememberLazyListState() }
    val scroll = if (linkedBook != null) linkedScroll else mainScroll
    LaunchedEffect(scroll.isScrollInProgress) { if (scroll.isScrollInProgress) touch() }
    fun resize(full: Boolean) {
        // A scroll partway through the verse must not skip the start of the explanation on collapse.
        if (!full && scroll.firstVisibleItemIndex == 0) {
            scroll.requestScrollToItem(0)
        }
        expanded = full
    }
    fun back() {
        when {
            aboutId != null -> aboutId = null
            fontDialog -> fontDialog = false
            linkedBook != null -> { linkedBook = null; linkedUnit = null }
            expanded && !fullOnly -> resize(false)
            else -> onDismiss()
        }
    }
    fun selectBook(book: TafsirBook) {
        stepUnit = null
        preferred = book.id
        val group = if (book.id in conciseBooks) "meaning" else "books"
        prefs.edit().putString("tab", group).putString(group, book.id).remove("scholarly_only").apply()
        if (book.pack != null) onRequestBook(book)
        touch()
    }
    fun step(forward: Boolean) {
        val target = if (forward) next else previous
        if (target == null || blocked) return
        stepBook = choice?.id
        stepUnit = if (forward) reading?.nextUnit else reading?.previousUnit
        stepSurah = target.surah
        stepAyah = target.ayah
        onVerseChange(target)
        touch()
    }
    val glossaryBook = if (choice?.id in conciseBooks) reading?.glossaryBook ?: books["gharib"] else null
    val selectedAbout = edition?.takeIf { it.id == aboutId } ?: glossaryBook?.takeIf { it.id == aboutId } ?: books[aboutId]
    val panel: @Composable ColumnScope.() -> Unit = {
        val loadFailed = catalog?.status == TafsirCatalogStatus.INVALID || catalogResult?.isFailure == true ||
            result?.isFailure == true || introResult?.isFailure == true
        val pending = catalogResult == null || (choice != null && if (openingIntro) introResult == null else result == null)
        val unavailable = if (openingIntro) choice?.pack != null && introduction == null && verse.surah in choice.introSurahs
            else reading?.unavailable == true
        val downloadOnly = unavailable && reading?.glossary.isNullOrEmpty()
        val showControls = linkedBook == null && !openingIntro
        val from = units.minOfOrNull { it.from } ?: verse.ayah
        val to = units.maxOfOrNull { it.to } ?: verse.ayah
        val heading = if (openingIntro) "عن سورة ${surahName(verse.surah)}"
            else tafsirPassageLabel(surahName(verse.surah), from, to)
        val showStepper = showControls && !blocked && (reading != null || pending)
        val drag = if (isFull) Modifier else Modifier.pointerInput(scroll, downloadOnly) {
            var distance = 0f
            detectVerticalDragGestures(onDragStart = { distance = 0f }, onDragEnd = {
                if (!downloadOnly && distance < -28.dp.toPx()) resize(true)
                if (distance > 42.dp.toPx()) onDismiss()
            }) { change, dy -> distance += dy; change.consume() }
        }
        Column(drag.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            if (!isFull) Box(Modifier.padding(top = 9.dp, bottom = 5.dp).size(36.dp, 4.dp)
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = .2f), RoundedCornerShape(2.dp)))
            TafsirHeader(
                book = edition, choices = if (showControls) choices else emptyList(),
                downloadSize = bookDownloadSize, onSelect = ::selectBook,
                onClose = onDismiss,
                onSize = if (!blocked && (units.isNotEmpty() || reading?.glossary?.isNotEmpty() == true)) {
                    { fontDialog = true }
                } else null,
                onExpand = if (fullOnly || (downloadOnly && !expanded)) null else ({ resize(!expanded) }),
                expanded = isFull,
                onShare = if (edition?.shareable == true && units.isNotEmpty() && !openingIntro && !blocked) ({
                    if (!isProtected(exposed)) {
                        val body = tafsirShareText(surahName(verse.surah), verse, units, verseText,
                            reading?.notes.orEmpty(), edition, reading?.passageNotes.orEmpty())
                        if (body != null) context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND)
                            .setType("text/plain").putExtra(Intent.EXTRA_TEXT, body), null))
                    }
                }) else null,
            )
        }
        if (!showStepper) Text(heading, Modifier.padding(horizontal = 20.dp, vertical = 4.dp).semantics { heading() },
            style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
        when {
            blocked -> Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text("لهذه الآيات سؤال مراجعة.")
                Button(onClick = { onReview(guarded) }) { Text("راجع أولًا") }
                TextButton(onClick = { onReadAnyway(guarded) }, modifier = Modifier.testTag("quran_tafsir_read_anyway")) { Text("اقرأ الآن وأجّل السؤال") }
            }
            pending -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            loadFailed -> Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("تعذّر فتح التفسير.")
                TextButton(onClick = { retry++ }) { Text("أعد المحاولة") }
            }
            choice == null -> Text("لا تتوفر كتب تفسير في هذه النسخة.", Modifier.weight(1f).padding(20.dp))
            else -> TafsirBody(
                modifier = Modifier.weight(1f, fill = !downloadOnly).then(if (showControls && reading != null) Modifier.pointerInput(reading, rtl) {
                    var dx = 0f
                    detectHorizontalDragGestures(onDragStart = { dx = 0f }, onDragEnd = {
                        if (kotlin.math.abs(dx) >= 55.dp.toPx()) step((dx > 0) == rtl)
                    }) { change, delta -> dx += delta; change.consume() }
                } else Modifier), scroll = scroll, book = edition ?: choice, units = units,
                notes = reading?.notes.orEmpty(), glossary = reading?.glossary.orEmpty(), glossaryBook = glossaryBook,
                glossaryMissing = glossaryBook?.pack != null && reading?.glossaryAvailable == false,
                noteDownloadSize = { id -> books[id]?.let(bookDownloadSize) },
                verse = verse, verseText = verseText, offPageText = offPageText, showVerse = isFull && !openingIntro, fontSize = fontSize, intro = openingIntro,
                unavailable = unavailable,
                downloadAction = downloadAction?.let { download -> { book -> download(book, touch, touch) } },
                onAbout = { aboutId = it }, onNote = { note ->
                    linkedBook = note.targetBook
                    linkedUnit = note.targetUnit
                    books[note.targetBook]?.takeIf { it.pack != null }?.let(onRequestBook)
                    touch()
                },
            )
        }
        if (showStepper) {
            TafsirStepper(heading, previous, reading?.previousEnd, next, reading?.nextEnd, surahName, ::step)
        } else if (linkedBook != null) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            TextButton(onClick = ::back, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("quran_tafsir_return")) {
                Icon(painterResource(R.drawable.ic_adhkar_back), null, Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (selectedBook?.id == "mukhtasar") "العودة إلى المختصر" else "العودة إلى التفسير الميسّر")
            }
        }
    }
    val appColors = MaterialTheme.colorScheme
    val appearance = LocalAppAppearance.current
    val tintedSurface = AdhkarTintedSurface
    val colors = remember(appColors, appearance, tintedSurface) {
        if (appColors.surface.luminance() < .4f) appColors else appColors.copy(
            primary = appearance.accent, surfaceTint = appearance.accent, surface = CardBg, onSurface = TextDark,
            surfaceContainer = CardBg, surfaceContainerHigh = CardBg, surfaceVariant = appearance.background,
            onSurfaceVariant = appearance.secondaryText,
            secondaryContainer = tintedSurface, onSecondaryContainer = appearance.strongAccent, outlineVariant = appearance.border,
        )
    }
    MaterialTheme(colorScheme = colors) {
        if (isFull && screenHeight < 480) {
            // A phone on its side needs the space taken by the modal sheet's handle and margins.
            Dialog(onDismissRequest = ::back, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
                AdhkarDialogSystemBars()
                Surface(Modifier.fillMaxSize(), color = colors.surface) {
                    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(top = 6.dp).testTag("quran_tafsir_panel"), content = panel)
                }
            }
        } else if (isFull) {
            AppModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.surface,
                properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false),
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
                // Back retraces a reading note or a manual expansion before leaving the verse.
                BackHandler(onBack = ::back)
                Column(Modifier.fillMaxWidth().testTag("quran_tafsir_panel"), content = panel)
            }
        } else {
            BackHandler(onBack = ::back)
            Surface(modifier.fillMaxWidth().heightIn(max = panelHeight).testTag("quran_tafsir_panel"),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp), color = colors.surface, shadowElevation = 5.dp) {
                Column(content = panel)
            }
        }
        if (fontDialog) TafsirFontDialog(fontSize, { size ->
            fontSize = size
            prefs.edit().putInt("size", size).apply()
            touch()
        }, { fontDialog = false })
        if (selectedAbout != null && !blocked) TafsirAboutDialog(selectedAbout, verse, surahName(verse.surah),
            if (selectedAbout.id == "gharib") reading?.glossary.orEmpty() else units) { aboutId = null }
    }
}

internal fun tafsirShareText(
    surahName: String,
    verse: QuranVerseReference,
    units: List<TafsirUnit>,
    verseText: (QuranVerseReference) -> String?,
    notes: List<TafsirNote>,
    book: TafsirBook,
    passageNotes: List<TafsirNote> = notes,
): String? {
    if (!book.shareable || units.isEmpty()) return null
    // A scholarly highlight locates the quoted lemma, while a concise highlight covers the reviewed explanation.
    val highlights = if (book.id !in conciseBooks) emptyList() else units.flatMap { unit ->
        unit.highlights.filter { it.ayah == verse.ayah && it.start >= 0 && it.end in (it.start + 1)..unit.text.length }
            .map { unit.text.substring(it.start, it.end) }
    }
    val from = if (highlights.isEmpty()) units.minOf { it.from } else verse.ayah
    val to = if (highlights.isEmpty()) units.maxOf { it.to } else verse.ayah
    val words = (from..to).map { ayah ->
        val text = verseText(QuranVerseReference(verse.surah, ayah))?.let(QuranMushafText::plain)?.takeIf { it.isNotBlank() } ?: return null
        if (from == to) text else "$text (${ltr(ayah.toString())})"
    }
    val reference = when {
        from == 0 && to == 0 -> "البسملة"
        from == to -> ltr(from.toString())
        else -> "${ltr(from.toString())} إلى ${ltr(to.toString())}"
    }
    val citation = book.attribution(units.mapNotNull { it.citation }, withEdition = true)
    return (listOf("﴿${words.joinToString(" ")}﴾ [$surahName: $reference] · رواية قالون عن نافع، العدّ المدني الأخير") +
        (if (highlights.isEmpty()) passageNotes else notes).map { it.text } +
        highlights.ifEmpty { units.map { it.text } } + citation).joinToString("\n\n")
}
