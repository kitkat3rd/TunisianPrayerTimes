package com.tunisianprayertimes.ui

import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Brush
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.stopScroll
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.offset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tunisianprayertimes.MainTabNavigation
import com.tunisianprayertimes.R
import com.tunisianprayertimes.quran.QuranCatalog
import com.tunisianprayertimes.quran.QuranDivisions
import com.tunisianprayertimes.quran.QuranDivisionsRepository
import com.tunisianprayertimes.quran.QuranGoTo
import com.tunisianprayertimes.quran.QuranHighlightRect
import com.tunisianprayertimes.quran.QuranHighlightRepository
import com.tunisianprayertimes.quran.QuranHighlights
import com.tunisianprayertimes.quran.QuranLibrary
import com.tunisianprayertimes.quran.QuranPage
import com.tunisianprayertimes.quran.QuranPlayAction
import com.tunisianprayertimes.quran.QuranReading
import com.tunisianprayertimes.quran.QuranRepository
import com.tunisianprayertimes.quran.QuranSearchHit
import com.tunisianprayertimes.quran.QuranVerseReference
import com.tunisianprayertimes.quran.assets.QuranPackStatus
import com.tunisianprayertimes.quran.vector.QuranVectorFiles
import com.tunisianprayertimes.quran.audio.QuranAudioController
import com.tunisianprayertimes.quran.audio.QuranInterruption
import com.tunisianprayertimes.quran.audio.QuranPlaylist
import com.tunisianprayertimes.quran.audio.QuranPlaylistStep
import com.tunisianprayertimes.quran.audio.drillPauseStep
import com.tunisianprayertimes.quran.audio.isPointListening
import com.tunisianprayertimes.quran.audio.playlistPass
import com.tunisianprayertimes.quran.audio.QuranRecitationTimings
import com.tunisianprayertimes.quran.audio.QuranRepeatRange
import com.tunisianprayertimes.quran.audio.QuranRepeatScope
import com.tunisianprayertimes.quran.audio.isTwoVerses
import com.tunisianprayertimes.quran.audio.QuranSilenceNotice
import com.tunisianprayertimes.quran.audio.quranInterruptionText
import com.tunisianprayertimes.quran.audio.quranSilenceNotice
import com.tunisianprayertimes.quran.audio.quranStopReason
import com.tunisianprayertimes.quran.audio.quranPhoneSilenced
import com.tunisianprayertimes.quran.audio.quranSilenceChanges
import com.tunisianprayertimes.quran.audio.isWholeSurah
import com.tunisianprayertimes.quran.audio.quranRepeatEnded
import com.tunisianprayertimes.quran.audio.quranRepeatObject
import com.tunisianprayertimes.quran.audio.quranRepeatScope
import com.tunisianprayertimes.quran.audio.quranRepeatSentence
import com.tunisianprayertimes.quran.audio.quranTimes
import com.tunisianprayertimes.quran.audio.QuranSleep
import com.tunisianprayertimes.quran.audio.QuranSurahRecording
import com.tunisianprayertimes.quran.audio.decodeQuranRepeat
import com.tunisianprayertimes.quran.audio.encode
import com.tunisianprayertimes.quran.quranAyah
import com.tunisianprayertimes.quran.quranAyahSpan
import com.tunisianprayertimes.quran.quranPlayAction
import com.tunisianprayertimes.quran.quranPageVerses
import com.tunisianprayertimes.quran.quranShareText
import com.tunisianprayertimes.quran.quranVerseLabel
import com.tunisianprayertimes.quran.quranVerseSentence
import com.tunisianprayertimes.quran.withRecentSearch
import com.tunisianprayertimes.quran.hifz.HifzPlan
import com.tunisianprayertimes.quran.hifz.HifzSessions
import com.tunisianprayertimes.quran.hifz.HifzSessionAudio
import com.tunisianprayertimes.quran.hifz.HifzReviewOrigin
import com.tunisianprayertimes.quran.hifz.HifzGrade
import com.tunisianprayertimes.quran.hifz.HifzLearning
import com.tunisianprayertimes.quran.hifz.HifzKind
import com.tunisianprayertimes.quran.hifz.hifzVersesLabel
import com.tunisianprayertimes.quran.hifz.HifzLookAlikes
import com.tunisianprayertimes.quran.hifz.HifzLookAlikesCache
import com.tunisianprayertimes.quran.hifz.hifzWords
import com.tunisianprayertimes.quran.hifz.HifzPoint
import com.tunisianprayertimes.quran.hifz.HifzReminder
import com.tunisianprayertimes.quran.hifz.HifzReminderControlState
import com.tunisianprayertimes.quran.hifz.HifzBatchSize
import com.tunisianprayertimes.quran.hifz.HifzPace
import com.tunisianprayertimes.quran.hifz.epochDay
import com.tunisianprayertimes.quran.hifz.HifzRepository
import com.tunisianprayertimes.quran.hifz.HifzSettings
import com.tunisianprayertimes.quran.hifz.askable
import com.tunisianprayertimes.quran.hifz.reviewBatch
import com.tunisianprayertimes.quran.hifz.answerSafeOrder
import com.tunisianprayertimes.quran.hifz.shows
import com.tunisianprayertimes.quran.hifz.answerVerses
import com.tunisianprayertimes.quran.hifz.pointOf
import com.tunisianprayertimes.quran.hifz.same
import com.tunisianprayertimes.quran.hifz.told
import com.tunisianprayertimes.quran.hifz.graded
import com.tunisianprayertimes.quran.hifz.hifzCue
import com.tunisianprayertimes.quran.hifz.hifzDrill
import com.tunisianprayertimes.quran.hifz.hifzListen
import com.tunisianprayertimes.quran.hifz.HifzListenSettings
import com.tunisianprayertimes.quran.hifz.HifzCueTitle
import com.tunisianprayertimes.quran.hifz.HifzDrillTitle
import com.tunisianprayertimes.quran.hifz.HifzListenOneTitle
import com.tunisianprayertimes.quran.hifz.todayEpochDay
import com.tunisianprayertimes.ui.theme.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.util.UUID
import kotlin.math.roundToInt
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sign

// The first supplied scan includes Fatiha and Baqarah on printed page 2.
internal const val QuranScanCount = 603
/** «مراجعة»: the colour that covers a verse. */
internal val QuranReviewMask = Color(0xFFEFE8DA)
/** The day's review: the cover of the verse asked, in the points' colour, so that the page says which verse it is. */
internal val QuranAskedMask = Color(0xFFE6DCF7)
/** A page in front of the reader this long, no sheet over it, counts as read: its points wait before they are asked. */
internal const val QuranPageSeenMs = 20_000L
/** Half the height of a verse number on the scan (59 of 1450), with a little room. */
private const val QuranNumberHalfHeight = 0.0233f
/**
 * The vector book's box of a verse number grown this much of its size on each side, across and down: the oval hole
 * then holds the whole rosette, its bands' corners too, and stops short of the words that touch it on its line.
 */
private const val QuranNumberHoleGrowthX = 0.03f
private const val QuranNumberHoleGrowthY = 0.14f
/** «مراجعة»: how far around a verse number a tap still opens its verse, rather than erasing. */
internal const val QuranNumberTouchSlop = 0.008f

/** How long the verse card takes to slide in, and the page to make room for it. */
internal const val QuranCardMillis = 220

/**
 * «مراجعة»: a piece of a line the finger has erased, in the scan's coordinates, from [at]
 * ([android.os.SystemClock.uptimeMillis]) on. It covers itself again a moment later.
 */
internal class QuranErased(val left: Float, val top: Float, val right: Float, val bottom: Float, val at: Long)

/** «مراجعة»: how wide the finger erases, on screen: about a word with the page fitted, a letter or two zoomed in. */
internal val QuranEraserWidth = 32.dp
/** The header's height until it is first measured: its bar, its divider and the progress line under it. */
private val QuranHeaderHeight = 55.dp
/** The page fitted whole (quranPageFit): this much paper at least between its frame or its margin and the view's edges. */
private val QuranPageGap = 4.dp
/** «مراجعة»: an erased piece stays clear this long after the finger left it, then fades back over [QuranEraseFadeMs]. */
internal const val QuranErasedMs = 6_800L
internal const val QuranEraseFadeMs = 1_200L
/**
 * «مراجعة»: a swipe over the cover at least this fast, per second, turns the page; slower, it erases. It is the pages' own
 * flick speed (Compose's MinFlingVelocityDp), judged over [QuranSwipeJudgeMs] once the finger is past the touch slop.
 */
private val QuranPageFlickSpeed = 400.dp
private const val QuranSwipeJudgeMs = 40L
/** A verse «مراجعة» shows whole, opened by its number or a search, does not hide before this. */
private const val QuranReviewMinMs = 1_500L
/** Hosary's pace, for a verse whose timing is not read yet. */
private const val QuranMsPerLetter = 110L
internal const val QuranReaderPreferences = "quran_reader"
/** The screen stays on this long after the last touch, unless a recitation plays. */
private const val KeepAwakeAfterTouchMs = 10 * 60_000L

/**
 * The original scans are the reading surface, shown as soon as their list is read. The text index
 * and the verse geometry, which search, recitation and verse selection need, follow behind the page.
 * [onHideNavigation] asks the app to slide its bottom bar away, for the expanded player and focus mode.
 */
@Composable
fun QuranScreen(
    modifier: Modifier = Modifier,
    /** How much of the reader's foot the app's bottom bar covers now, sliding in or out; read while laying out. */
    bottomBar: () -> androidx.compose.ui.unit.Dp = { 0.dp },
    /** How much of it the bar covers when shown: the page rests clear of it, shown or not. */
    bottomBarRoom: () -> androidx.compose.ui.unit.Dp = { 0.dp },
    onHideNavigation: (Boolean) -> Unit = {},
    /** «hifz» or «hifz_review», numbered so each request is handled once. */
    hifzRequest: Pair<String, Int>? = null,
) {
    // The opening's trace: when the tab's first composition reaches it (remembered once).
    remember { QuranOpenTrace.mark("Quran screen composing") }
    val context = LocalContext.current.applicationContext
    // A later visit in the same process finds everything already read.
    var pages by remember { mutableStateOf(QuranRepository.loadedPages()) }
    var catalog by remember { mutableStateOf(QuranRepository.loaded()) }
    // The places go with the pages: read again by the repository when the vector book arrives or goes.
    val highlights by QuranHighlightRepository.places.collectAsStateWithLifecycle()
    var divisions by remember { mutableStateOf(QuranDivisionsRepository.loaded()) }
    var failed by remember { mutableStateOf(false) }
    var detailsFailed by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    var pageSettled by remember { mutableStateOf(false) }
    // An empty StateFlow before load is not an empty notebook. Compose no reader (and no exposure effects) until
    // the notebook has been resolved, even when the page, catalog and highlight geometry are already cached.
    var notebookReady by remember { mutableStateOf(HifzRepository.isLoaded) }
    var notebookLoadFailed by remember { mutableStateOf(false) }
    // The tab in front, for the activity's saved state: a re-creation on it reads its page ahead (QuranOpening).
    DisposableEffect(Unit) {
        QuranOpening.tabShown = true
        onDispose { QuranOpening.tabShown = false }
    }
    LaunchedEffect(context, attempt) {
        QuranOpenTrace.mark("reader composed")
        launch {
            notebookLoadFailed = false
            try {
                withContext(Dispatchers.IO) { HifzRepository.load(context) }
                notebookReady = HifzRepository.isLoaded
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                notebookLoadFailed = true
            }
        }
        // The vector book's shared drawings, read meanwhile: the first page then waits for its own file only.
        launch(Dispatchers.IO) { runCatching { preloadQuranVectorBook(context) } }
        // The verses' places with them, not after the first page: large text lays its rows out from them, and without
        // them the page showed printed first, then in rows (13 Dec 2026).
        launch(Dispatchers.IO) { runCatching { QuranHighlightRepository.load(context) } }
        // What the header names the page by, at once (13 Dec 2026): the chapters (the head of index.json) and the hizbs.
        launch(Dispatchers.IO) { runCatching { QuranRepository.loadChapters(context) } }
        if (divisions == null) launch {
            divisions = withContext(Dispatchers.IO) { runCatching { QuranDivisionsRepository.load(context) }.getOrNull() }
        }
        failed = false
        detailsFailed = false
        try {
            if (pages == null) pages = withContext(Dispatchers.IO) {
                // Opening the saved page here keeps that disk read off the main thread.
                context.getSharedPreferences(QuranReaderPreferences, Context.MODE_PRIVATE).getInt("last_page", 1)
                QuranRepository.loadPages(context)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failed = true
            return@LaunchedEffect
        }
        if (catalog != null && highlights != null && divisions != null) return@LaunchedEffect
        // The visible page is decoded first: reading the index would compete with it for the processor.
        withTimeoutOrNull(2_000L) { snapshotFlow { pageSettled }.first { it } }
        try {
            coroutineScope {
                launch { catalog = withContext(Dispatchers.IO) { QuranRepository.load(context) } }
                launch { withContext(Dispatchers.IO) { QuranHighlightRepository.load(context) } }
                launch { divisions = withContext(Dispatchers.IO) { runCatching { QuranDivisionsRepository.load(context) }.getOrNull() } }
                launch(Dispatchers.IO) { QuranAudioController.initialize(context) }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            detailsFailed = true
        }
    }
    DisposableEffect(Unit) { onDispose { onHideNavigation(false) } }
    // On its side, the phone's camera cutout or its button bar is at one end of the reader: the same margin at
    // both ends keeps the page in the middle.
    val sideInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
    val layoutDirection = LocalLayoutDirection.current
    val side = with(LocalDensity.current) {
        maxOf(sideInsets.getLeft(this, layoutDirection), sideInsets.getRight(this, layoutDirection)).toDp()
    }
    AdhkarTheme {
        Box(
            modifier.fillMaxSize().background(AppBackground).statusBarsPadding()
                .padding(horizontal = side).consumeWindowInsets(PaddingValues(horizontal = side)),
        ) {
            val scans = pages
            when {
                notebookLoadFailed -> Column(Modifier.align(Alignment.Center).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("تعذّر تجهيز دفتر المراجعة قبل فتح الصفحة.", color = TextMuted)
                    TextButton(onClick = { attempt++ }, modifier = Modifier.testTag("quran_notebook_load_retry")) { Text("أعد المحاولة") }
                }
                !notebookReady -> CircularProgressIndicator(Modifier.align(Alignment.Center).testTag("quran_notebook_loading"))
                // The hifz sheets show their verses on the mushaf too, once the verses' places are read.
                scans != null -> CompositionLocalProvider(LocalQuranHighlights provides highlights) {
                    QuranReader(
                        // The index knows which chapters each page holds.
                        pages = catalog?.pages ?: scans,
                        catalog = catalog,
                        highlights = highlights,
                        divisions = divisions,
                        detailsFailed = detailsFailed,
                        onRetry = { attempt++ },
                        onPageSettled = { pageSettled = true },
                        onHideNavigation = onHideNavigation,
                        bottomBar = bottomBar,
                        bottomBarRoom = bottomBarRoom,
                        hifzRequest = hifzRequest,
                    )
                }
                failed -> Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("تعذّر فتح المصحف.", color = TextMuted)
                    TextButton(onClick = { attempt++ }) { Text("أعد المحاولة") }
                }
                else -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            }
        }
    }
}

/** The notebook's writes, one at a time and in the order they were asked for. */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
private val HifzWrites = Dispatchers.IO.limitedParallelism(1)

private fun encodeVerse(verse: QuranVerseReference?): String? = verse?.let { "${it.surah}:${it.ayah}" }
/** A surah heading chosen on the page, kept where a chosen verse is: «surah:57», which [decodeVerse] reads as no verse. */
private fun encodeSurah(surah: Int): String = "surah:$surah"
private fun decodeSurah(value: String?): Int? = value?.takeIf { it.startsWith("surah:") }?.removePrefix("surah:")?.toIntOrNull()
private fun decodeVerse(value: String?): QuranVerseReference? = value?.split(':')?.takeIf { it.size == 2 }?.let { parts ->
    val s = parts[0].toIntOrNull() ?: return null
    val a = parts[1].toIntOrNull() ?: return null
    QuranVerseReference(s, a)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuranReader(
    pages: List<QuranPage>,
    /** Null while the text index and the verse geometry are still being read. */
    catalog: QuranCatalog?,
    highlights: QuranHighlights?,
    divisions: QuranDivisions?,
    detailsFailed: Boolean,
    onRetry: () -> Unit,
    /** The page in view has been drawn, or could not be. */
    onPageSettled: () -> Unit,
    onHideNavigation: (Boolean) -> Unit,
    bottomBar: () -> androidx.compose.ui.unit.Dp,
    bottomBarRoom: () -> androidx.compose.ui.unit.Dp,
    hifzRequest: Pair<String, Int>?,
) {
    val context = LocalContext.current.applicationContext
    val activityContext = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences(QuranReaderPreferences, Context.MODE_PRIVATE) }
    val library = remember(context) { QuranLibrary.of(context) }
    var libraryRevision by remember { mutableIntStateOf(0) }
    val pager = rememberPagerState(
        initialPage = remember { prefs.getInt("last_page", 1).coerceIn(1, pages.size) - 1 },
        pageCount = { pages.size },
    )
    val scope = rememberCoroutineScope()
    // The playback with its clock stopped past a chapter's opening, where nothing here reads it: the reader recomposes
    // as verses, pages and states change, not at every tick of the position. The dock and the player read the clock.
    val playback by remember {
        QuranAudioController.state.map(::quranReaderPlayback).distinctUntilChanged()
    }.collectAsStateWithLifecycle(quranReaderPlayback(QuranAudioController.state.value))
    val listening by QuranAudioController.listening.collectAsStateWithLifecycle()
    val pagesDragged by pager.interactionSource.collectIsDraggedAsState()
    // «مراجعة»: a fast swipe over the cover, which the eraser held while judging its speed, reaches the pages from it:
    // the finger's moves, then its fling, as Scrollable gives them their own drag. Signed as it signs them (with the
    // content, the other way left to right), the drag as user input and the fling at the default priority, which a
    // jump to another page may cut short, the stretch at the first and last pages, and the same snap. It counts as a
    // drag of the pages.
    val pageFling = PagerDefaults.flingBehavior(pager)
    val pageOverscroll = rememberOverscrollEffect()
    var coverSwiping by remember { mutableStateOf(false) }
    /** The touch under way is a cover swipe: the pages take it up from no finger, not even one on the page sliding in. */
    val coverSwipeHeld = remember { booleanArrayOf(false) }
    val rightToLeft = LocalLayoutDirection.current == LayoutDirection.Rtl
    val swipePages = remember(pager, pageFling, pageOverscroll, rightToLeft) {
        { moves: ReceiveChannel<Float>, release: Deferred<Float> ->
            val sign = if (rightToLeft) 1f else -1f
            coverSwiping = true
            coverSwipeHeld[0] = true
            scope.launch {
                try {
                    pager.scroll(MutatePriority.UserInput) {
                        for (dx in moves) {
                            if (pageOverscroll == null) scrollBy(dx * sign)
                            else pageOverscroll.applyToScroll(Offset(dx, 0f), NestedScrollSource.UserInput) { d ->
                                Offset(scrollBy(d.x * sign) * sign, 0f)
                            }
                        }
                    }
                    val velocity = release.await()
                    suspend fun fling(available: Float): Float {
                        var left = available
                        pager.scroll { left = with(pageFling) { performFling(available * sign) } * sign }
                        return available - left
                    }
                    if (pageOverscroll == null) fling(velocity)
                    else pageOverscroll.applyToFling(Velocity(velocity, 0f)) { Velocity(fling(it.x), 0f) }
                } finally {
                    coverSwiping = false
                }
            }
            Unit
        }
    }
    val dragging = pagesDragged || coverSwiping
    var followAudio by rememberSaveable { mutableStateOf(true) }
    var lastFollowedSurah by remember { mutableStateOf<Int?>(null) }
    /** The page an auto-following recitation turned to: settling there is not the reader's choice. */
    var autoTurned by remember { mutableStateOf<Int?>(null) }
    /**
     * A surah opened from the index or a search (its page, the surah), until the reader moves on: where its page shows
     * only a part of itself (rows, or the page filling the width), its heading is brought into view, a surah starting
     * down the page as one at its top.
     */
    var landingSurah by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    /** Counts the surahs opened that way: the same surah opened again brings its heading back into view. */
    var landingTurn by remember { mutableIntStateOf(0) }
    var panel by rememberSaveable { mutableStateOf<String?>(null) }
    var selectionDraft by rememberSaveable { mutableStateOf<String?>(null) }
    // A previous debug build read the wrong register when the reader's main lambda captured the plain value.
    val selection by rememberUpdatedState(remember(selectionDraft) { decodeVerse(selectionDraft) })
    /** The surah whose heading was tapped: its card shows. Whatever clears a chosen verse clears it too. */
    val chosenSurah by rememberUpdatedState(remember(selectionDraft) { decodeSurah(selectionDraft) })
    /** The surah card's «كرّر» pressed: how many times, 0 without end; null while the card offers its two actions. */
    var surahCountDraft by rememberSaveable { mutableStateOf<Int?>(null) }
    var rangeFromDraft by rememberSaveable { mutableStateOf<String?>(null) }
    var rangeToDraft by rememberSaveable { mutableStateOf<String?>(null) }
    val rangeFrom = remember(rangeFromDraft) { decodeVerse(rangeFromDraft) }
    val rangeTo = remember(rangeToDraft) { decodeVerse(rangeToDraft) }
    var rangeTimes by rememberSaveable { mutableStateOf(listening.lastRepeatTimes ?: 0) }
    /**
     * «نسيتها مع آيات بعدها» on «أخطأت»: the passage's first verse, while its last is tapped on the mushaf, and that last
     * verse so far (0 for none yet); [passageNoteDraft], why a tap was not taken. D8 previously miscompiled reads of these
     * values when the reader's lambda captured them directly.
     */
    var passageStartDraft by rememberSaveable { mutableStateOf<String?>(null) }
    var passageLastDraft by rememberSaveable { mutableIntStateOf(0) }
    var passageNoteDraft by rememberSaveable { mutableStateOf<String?>(null) }
    val passageStart by rememberUpdatedState(remember(passageStartDraft) { decodeVerse(passageStartDraft) })
    val passageLast by rememberUpdatedState(passageLastDraft.takeIf { it > 0 })
    /** «ماذا تريد أن تكرّر؟» is open. */
    var repeatSheet by rememberSaveable { mutableStateOf(false) }
    var typedRangeDraft by rememberSaveable { mutableStateOf<String?>(null) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    val touchExploration = rememberTouchExploration()
    // Keep the tools visible until the reader has used or dismissed the first reading hint.
    // Returning readers can open in focus mode when TalkBack is off.
    var focusChosen by remember { mutableStateOf(!touchExploration && prefs.getBoolean("hint_tap_seen", false)) }
    var navigatedSincePause by rememberSaveable { mutableStateOf(false) }
    var scrub by remember { mutableStateOf<com.tunisianprayertimes.ui.QuranScrub?>(null) }
    var holdDelta by remember { mutableStateOf<Long?>(null) }
    // The verses a tapped search result found, coloured until the reader leaves their page(s).
    var foundDraft by rememberSaveable { mutableStateOf<String?>(null) }
    val found = remember(foundDraft) { QuranSearchHit.decode(foundDraft) }
    // The last search, kept while the reader is open so its results can be come back to and walked through.
    val search = rememberQuranSearch(catalog)
    var recentSearches by remember { mutableStateOf(readRecentSearches(prefs)) }
    var zoomed by remember { mutableStateOf(false) }
    /**
     * The page zoomed in, the tools went away by themselves: a tap on paper brings them back, and from there a tap hides
     * and shows them as it does on the page at rest. Zoomed out, they are as that last tap or the reader left them.
     */
    var zoomHides by remember { mutableStateOf(false) }
    val page = pages[pager.currentPage]
    val clipboard = LocalClipboard.current
    val snackbar = remember { SnackbarHostState() }
    var tapHint by remember { mutableStateOf(!prefs.getBoolean("hint_tap_seen", false)) }
    var stripHint by remember { mutableStateOf(!prefs.getBoolean("hint_strip_seen", false)) }
    var focusHint by remember { mutableStateOf(!prefs.getBoolean("hint_focus_seen", false)) }
    var keepAwake by remember { mutableStateOf(prefs.getBoolean("keep_awake", true)) }
    /** «مراجعة»: every verse is covered; the finger erases the cover where it touches, and it comes back by itself. */
    var reviewMode by rememberSaveable { mutableStateOf(prefs.getBoolean("review_mode", false)) }
    var nightOn by remember { mutableStateOf(prefs.getBoolean("night_on", false)) }
    var nightLevel by remember { mutableFloatStateOf(prefs.getFloat("night_level", 0.3f)) }
    /** «حجم الخط»: the size the reader chose for the Qur'an's text in this tab; none, the phone's (quranTextScale). */
    var textScaleChosen by remember {
        mutableStateOf(prefs.getFloat("text_scale", 0f).takeIf { it.isFinite() && it > 0f }?.let(::quranSliderTextScale))
    }
    /** «حجم الخط» is open: its bar over the page's foot, the page showing each size as it is chosen. */
    var sizing by remember { mutableStateOf(false) }
    // Read only by the keep-awake effect, outside composition: a touch must not recompose the reader.
    val lastTouch = remember { mutableLongStateOf(System.currentTimeMillis()) }
    var overlayHeightPx by remember { mutableIntStateOf(0) }
    /** The header's height, kept while it is hidden: where the page is fitted whole, the header comes over it. */
    var headerHeightPx by remember { mutableIntStateOf(0) }
    /** The page at rest, fitted whole and unzoomed: its top and its height in the reader (x, y); unknown at zero height. */
    var pageFrame by remember { mutableStateOf(Offset.Zero) }
    /** The card about a verse or a passage, while at the page's foot: its height, for the page that scrolls under it. */
    var cardAtFootPx by remember { mutableIntStateOf(0) }
    /** The verse the hidden verse card keeps: not state, it only spares rebuilding the card. */
    val lastCardVerse = remember { arrayOfNulls<QuranVerseReference>(1) }
    /** The same for the surah card. */
    val lastCardSurah = remember { arrayOfNulls<Int>(1) }
    var panelHeightPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    // Read through a State, as the reader's other flags are: D8 lost reads of it in the reader's 355-register lambda.
    val pageFillsWidth by rememberUpdatedState(quranPageFillsWidth(configuration.screenWidthDp, configuration.screenHeightDp, configuration.smallestScreenWidthDp))
    // Pages and recitations this install downloads rather than carries.
    val media = rememberQuranMedia()
    val mobileData = rememberMobileDataLauncher()
    val tafsir = rememberQuranTafsirSession(media, mobileData)
    val tafsirPacks = rememberTafsirPackAvailability(media, tafsir.books.orEmpty())
    fun tafsirDownloadSize(bookId: String): String? =
        if (tafsirPacks[bookId]?.first == false) media?.tafsir(bookId)?.let { quranSize(it.archive.bytes) } else null
    val starter = rememberQuranRecitationStarter(media)
    // Unknown until the layout is read: a missing page waits quietly rather than showing an error.
    val pagesReady = media?.pagesReady ?: false
    // Read through a State, as pageFillsWidth: the pages read it in the reader's lambda.
    val textScale by rememberUpdatedState(quranTextScale(textScaleChosen))
    // The vector book, where this install has the whole of it: every page is drawn from it, and «حجم الخط» starts with
    // the page without its frame (QuranFramelessScale). Asked again once the pages arrive.
    val vectorHere by produceState(QuranVectorFiles.lastKnown() ?: false, pagesReady) {
        value = withContext(Dispatchers.IO) { runCatching { QuranVectorFiles.complete(context) }.getOrDefault(false) }
        // The verses' places go with the pages: once the vector book has arrived or gone, the other set is read.
        if (QuranHighlightRepository.loaded()?.let { it.vector != value } == true) {
            withContext(Dispatchers.IO) { runCatching { QuranHighlightRepository.load(context) } }
        }
    }
    /** The sizes «حجم الخط» offers: the printed page, the page without its frame, then rows. */
    /** The vector page without its frame: its text fills the view's width ([QuranVectorCrop]). */
    val framelessPages by rememberUpdatedState(vectorHere && textScale == QuranFramelessScale)
    /**
     * The verses' places on the pages as they are drawn: in the frame of the vector page's text, without its frame;
     * else on the whole page.
     */
    val framelessHighlights = remember(highlights) { highlights?.takeIf { it.vector }?.cropped(QuranVectorCrop) }
    val pageHighlights by rememberUpdatedState(if (framelessPages) framelessHighlights ?: highlights else highlights)
    /** The vector book's places on its whole pages, where the pages are its own: its words in rows are found by them. */
    val vectorPlaces by rememberUpdatedState(highlights?.takeIf { it.vector })
    /**
     * How each page composed now is drawn: its words in rows (large text, the vector book read) or as printed. A page
     * read in rows counts by the rows it keeps in view (QuranReflowView), not whole.
     */
    val pagesInRows = remember { mutableStateMapOf<Int, Boolean>() }
    /** Until the page says, as the size and the book's presence say: rows past the page without its frame. */
    fun readsInRows(number: Int) = pagesInRows[number] ?: (vectorHere && textScale > QuranFramelessScale)
    val reciter = QuranAudioController.reciter(playback.reciterId)
    // The chapters' names before the whole text is read (QuranRepository.chapters, 13 Dec 2026): the header names the
    // page from its first frame, not «القرآن الكريم» and then the surah once the catalog comes.
    val chapters by QuranRepository.chapters.collectAsStateWithLifecycle()
    val surahName = { n: Int -> (catalog?.surahs ?: chapters)?.getOrNull(n - 1)?.name.orEmpty() }
    // D8 previously read the wrong register when the reader's content captured detailsFailed directly.
    val detailsFailing by rememberUpdatedState(detailsFailed)
    val hifzSessions = remember(context) { HifzSessions.get(context) }
    LaunchedEffect(hifzSessions) { hifzSessions.initialize() }
    // A start requested from the page can find nothing due. Sheets show the same notice inline, not underneath them.
    LaunchedEffect(hifzSessions.notice, panel) {
        val message = hifzSessions.notice ?: return@LaunchedEffect
        if (panel?.startsWith("hifz") == true) return@LaunchedEffect
        snackbar.showSnackbar(message, duration = SnackbarDuration.Long)
        if (hifzSessions.notice == message) hifzSessions.dismissNotice()
    }
    val reviewActive by rememberUpdatedState(panel == "hifzReview")
    val mushafQuestion by rememberUpdatedState(reviewActive && hifzSessions.origin == HifzReviewOrigin.Mushaf)
    // The sheet takes over when the page cannot show the review, including with TalkBack or larger text.
    val reviewOnPage = reviewActive && hifzSessions.initialized && catalog != null && highlights != null &&
        (media?.pagesReady ?: true) && !pageFillsWidth && !touchExploration && density.fontScale <= 1.3f
    // Both the on-page review and the tafsir reader supply their own controls.
    // Through a State too: D8 lost reads of it in the reader's lambda (2026-10-20).
    val focus by rememberUpdatedState(
        ((zoomHides || focusChosen) && panel == null && (pagesReady || media?.pagesStateKnown != true)) || reviewOnPage || tafsir.open,
    )
    /**
     * The page fills the width and scrolls up and down from its top, the header, the dock and the app's bar taking their
     * room from it: on a phone on its side ([pageFillsWidth]), and whatever the phone's shape for the vector page without
     * its frame («بعرض الشاشة»), whose text is made to fill the width. Not under the review on the page, which keeps the
     * page fitted whole below its card. Through a State, as the reader's other flags.
     */
    val pageAtWidth by rememberUpdatedState(pageFillsWidth || (framelessPages && !reviewOnPage))
    val hifzPoints by HifzRepository.points.collectAsStateWithLifecycle()
    val immediateCovers by rememberUpdatedState(remember(hifzPoints) { immediateReadingCovers(hifzPoints) })
    var hifzSettings by remember { mutableStateOf(HifzSettings.read(context)) }
    // Include every recorded verse of a passage, without adding its cue or unrecorded look-alikes.
    val pointsByVerse = remember(hifzPoints) { hifzPoints.flatMap { point -> point.span.map { it to point } }.groupBy({ it.first }, { it.second }) }
    // Reading hides the notebook between questions too. Full-page memorization and scheduled
    // questions retain their own reveal rules. Overlapping records share the latest slip time.
    val readingCoverTimes by rememberUpdatedState(remember(pointsByVerse, hifzSettings.markers, reviewMode) {
        if (hifzSettings.markers && !reviewMode) pointsByVerse.mapValues { (_, points) -> points.maxOf { it.lastSlipAt } }
        else immediateCovers
    })
    var readingRevealDraft by remember { mutableStateOf<QuranReadingReveal?>(null) }
    val readingReveal by rememberUpdatedState(readingRevealDraft?.visibleIn(readingCoverTimes))
    var lookAlikes by remember { mutableStateOf<HifzLookAlikes?>(HifzLookAlikesCache.loaded) }
    var resumes by remember { mutableIntStateOf(0) }
    /** The reader is on screen: a page read counts only while it is in front of the reader. */
    var inFront by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        resumes++
        inFront = true
        onPauseOrDispose { inFront = false }
    }
    val today by produceState(todayEpochDay(), resumes) {
        while (true) {
            value = todayEpochDay()
            delay(60_000L)
        }
    }
    var learning by remember { mutableStateOf(HifzLearning.read(context, todayEpochDay())) }
    LaunchedEffect(resumes) { learning = HifzLearning.read(context, todayEpochDay()) }
    // The playback service can hear the same verse repeatedly without changing the UI's verse or playing flag.
    // Observe its persistent ledger rather than treating the playback-onset timestamp as the last exposure.
    DisposableEffect(context) {
        val learningPrefs = context.getSharedPreferences("hifz_learning", Context.MODE_PRIVATE)
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key == "day" || key == "seen" || key == "exposed") {
                learning = HifzLearning.read(context, todayEpochDay())
            }
        }
        learningPrefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { learningPrefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    /**
     * A verse looked at on purpose: its points wait before they are asked, and the reminder in the shade drops them, or
     * goes, at once rather than at its next alarm.
     */
    fun updateLearning(change: (HifzLearning) -> HifzLearning) {
        val current = learning.onDay(todayEpochDay())
        val next = change(current)
        if (next != learning) {
            learning = next.write(context)
            if (next.exposed != current.exposed || next.seen != current.seen) scope.launch(HifzWrites) { HifzReminder.refresh(context) }
        }
    }
    /**
     * The time the points due are taken at: moved on as a fresh point falls due, its gap after its slip or its answer
     * over, and with [today] at midnight; not every minute, which would draw the reader again for nothing.
     */
    val hifzNow by produceState(System.currentTimeMillis(), resumes, hifzPoints, today, learning.seen) {
        while (true) {
            value = System.currentTimeMillis()
            val next = hifzPoints.filter { it.fresh > 0 }.map { it.freshAskAt(learning.seen) }.filter { it > value }.minOrNull() ?: break
            delay(next - value + 1_000L)
        }
    }
    val eligibleDueIds = hifzPoints.askable(today, hifzNow, learning.seen, learning.onDay(today).exposed).map { it.id }.toSet()
    var reminderControlRevision by remember { mutableIntStateOf(0) }
    val reminderControl by produceState<HifzReminderControlState?>(null, resumes, today, hifzSettings, reminderControlRevision, panel) {
        while (true) {
            value = withContext(Dispatchers.IO) { HifzReminder.controlState(context) }
            if (panel != "hifzSettings") break
            delay(60_000L)
        }
    }
    /** When the next fresh point may be asked, its gap after its slip, its answer and its answer last seen over. */
    val nextFreshAt = remember(hifzPoints, learning.seen) {
        hifzPoints.filter { it.fresh > 0 }.minOfOrNull { it.freshAskAt(learning.seen) }
    }
    /** «اليوم بعد المغرب»: when the next fresh point not due yet is asked, at a reminder or, with it off, in the review. */
    val nextFreshLabel by produceState<String?>(null, nextFreshAt, hifzNow, hifzSettings, today, hifzPoints, learning.seen) {
        val at = nextFreshAt?.takeIf { it > hifzNow }
        value = if (at == null) null else withContext(Dispatchers.IO) {
            // Each point at the reminder that will ask it: one asked once a day, already asked today, is tomorrow's.
            hifzPoints.filter { it.fresh > 0 }.mapNotNull { HifzReminder.nextAsk(context, it, it.seenAt(learning.seen), hifzNow) }
                .minByOrNull { it.at }?.let { HifzReminder.slotLabel(it, today) } ?: HifzReminder.dayAndClock(at, today)
        }
    }
    /**
     * When the fresh points not asked now come, from the reminders that will ask them: each notebook row's line, and how
     * many the first later reminder of today asks, for the hub.
     */
    val hifzLaterTimes by produceState(HifzLaterTimes(), hifzNow, hifzSettings, today, hifzPoints, learning.seen, learning.exposed) {
        val waiting = hifzPoints.filter { it.fresh > 0 && it.id !in eligibleDueIds }
        value = if (waiting.isEmpty()) HifzLaterTimes() else withContext(Dispatchers.IO) {
            val remind = hifzSettings.reminder
            // When each is asked, the day its label names, and the row's line.
            val at = waiting.associate { point ->
                point.id to if (remind) HifzReminder.nextAsk(context, point, point.seenAt(learning.seen), hifzNow)?.let {
                    Triple(it.at, maxOf(it.day, today), "نسألك عنها ${HifzReminder.slotLabel(it, today)}")
                } else point.freshAskAt(learning.seen).let {
                    Triple(it, epochDay(it), "تجدها في «مراجعة اليوم» ${HifzReminder.inReviewLabel(it, today)}")
                }
            }
            val rows = at.mapNotNull { (id, next) -> next?.let { id to it.third } }.toMap()
            // The hub's next ones of today: those of the first later reminder, or with the reminder off all of today's,
            // from the first one's time.
            val todays = at.values.filterNotNull().filter { it.second == today }
            val first = todays.minByOrNull { it.first }
            HifzLaterTimes(rows, first?.let { f ->
                if (remind) todays.count { it.first == f.first } to f.third.removePrefix("نسألك عنها ")
                else todays.size to "اليوم " + HifzReminder.inReviewLabel(f.first, today)
            })
        }
    }
    // Phone and head unit use the same saved question state, not separate review queues.
    var reviewIds by hifzSessions.reviewIds
    var reviewSession by hifzSessions.reviewSession
    var reviewDayDraft by hifzSessions.reviewDayDraft
    fun reviewDayTally(): HifzTally = hifzSessions.dayTally()
    val reviewState = hifzSessions.reviewState
    fun keepReviewDay() { if (panel == "hifzReview") hifzSessions.keepDay() }
    /** The points the review still asks: those whose verse it showed before their turn wait for the next reminder. */
    val reviewQueue = remember(reviewIds, hifzPoints, reviewState.deferredIds) {
        reviewState.questions(reviewIds.mapNotNull { id -> hifzPoints.firstOrNull { it.id == id } })
    }
    val reviewIndex = reviewState.index(reviewQueue)
    val reviewPoint = if (panel == "hifzReview") reviewQueue.getOrNull(reviewIndex) else null
    /**
     * The verse asked: covered on its page with what follows it until «أظهر», also behind the sheet, where the page
     * shows at its sides or as the sheet goes.
     */
    val reviewVerse = reviewPoint?.verse
    /** On the page: the verse asked, the page turned to it and the card over it. */
    val reviewTarget = reviewVerse?.takeIf { reviewOnPage }
    /**
     * The verse last asked on the page: when the review shows what was answered, the page stays where it was, that
     * verse above the card, rather than jump back to its top.
     */
    var reviewLastVerse by remember { mutableStateOf<QuranVerseReference?>(null) }
    LaunchedEffect(reviewTarget, panel) {
        if (!reviewActive) reviewLastVerse = null else if (reviewTarget != null) reviewLastVerse = reviewTarget
    }
    val reviewRevealed = reviewState.revealed(reviewPoint)
    /** «اليوم بعد المغرب»: when a fresh point answered now is asked again, said on the review's answers, for each card. */
    val freshAgain by produceState("في تذكير لاحق", hifzSettings, today, reviewPoint?.id, reviewRevealed) {
        // Again every minute while shown: a prayer that begins, or a reminder now less than 45 minutes off, changes it.
        while (true) {
            value = withContext(Dispatchers.IO) { HifzReminder.freshAgainLabel(context, point = reviewPoint) }
            delay(60_000L)
        }
    }
    // A forgotten passage is asked on all its pages: it may go on to the next one.
    val reviewPages = remember(catalog, reviewPoint?.id, reviewVerse, reviewPoint?.last) {
        reviewPoint?.span?.flatMap { catalog?.pagesForVerse(it.surah, it.ayah).orEmpty() }?.distinct()?.sorted().orEmpty()
    }
    /** The verses of the points still to come in this review: covered wherever they are, so none is seen before it is asked. */
    val reviewUpcoming = remember(panel, reviewQueue, reviewIndex, reviewVerse, reviewPoint, reviewState.gradedIds,
        hifzPoints, eligibleDueIds) {
        if (!reviewActive) emptySet() else {
            // Cards may be skipped and come back to, so every unanswered card is protected, earlier ones included.
            val waiting = reviewQueue.filter { it.id != reviewPoint?.id && !reviewState.answered(it) }
            // A question on this page must not give away a new mistake which is still waiting for its first recall.
            (waiting.flatMap { it.span } + hifzPoints.filter { it.id in eligibleDueIds }
                .flatMap { it.span }).toSet() + immediateCovers.keys - reviewPoint?.span.orEmpty().toSet()
        }
    }
    /** Days until the next spaced check, one seen today waiting for tomorrow; a fresh point's next question is [nextFreshLabel]. */
    val reviewNextCheckIn = remember(hifzPoints, today, learning.exposed) {
        hifzPoints.filter { it.fresh == 0 }.minOfOrNull {
            if (it.dueDay <= today && it.span.any(learning.onDay(today).exposed::contains)) today + 1 else it.dueDay
        }?.minus(today)?.coerceAtLeast(0L)
    }
    /** The next fresh point's question, at the end of a review, when it comes before any spaced check. */
    val reviewNextFresh = nextFreshLabel?.takeIf { nextFreshAt != null && (reviewNextCheckIn == null || epochDay(nextFreshAt) <= today + reviewNextCheckIn) }
    /**
     * When each fresh point of the review is asked next, from its own answer and its verse last seen (a drill pushes
     * it on), as the reminders will ask it: said on its drill and at the review's end.
     */
    val reviewNextFor by produceState(emptyMap<Long, String>(), panel, reviewIds, hifzPoints, learning.seen, hifzSettings, today) {
        if (panel != "hifzReview") { value = emptyMap(); return@produceState }
        val ids = reviewIds.toSet()
        value = withContext(Dispatchers.IO) {
            hifzPoints.filter { it.id in ids && it.fresh > 0 }.mapNotNull { point ->
                HifzReminder.nextAsk(context, point, point.seenAt(learning.seen))?.let { point.id to HifzReminder.slotLabel(it, today) }
            }.toMap()
        }
    }
    /** «غدًا بعد الفجر»: tomorrow's first reminder, where a spaced check and a once-a-day question come. */
    val tomorrowLabel by produceState("غدًا", hifzSettings, today) {
        value = withContext(Dispatchers.IO) { HifzReminder.dayFirstLabel(context, today + 1) } ?: "غدًا"
    }
    /** «الأحد بعد الفجر»: the first reminder of the next spaced check's day, said as the next question's time. */
    val nextCheckLabel by produceState<String?>(null, hifzSettings, today, reviewNextCheckIn) {
        val days = reviewNextCheckIn
        value = if (days == null || days <= 0L) null else withContext(Dispatchers.IO) { HifzReminder.dayFirstLabel(context, today + days) }
    }
    /**
     * The day's answers at the end of a review: each point answered today once, so that a fresh point asked at several
     * reminders counts once, by its last answer, so that a point asked again in this review counts as its line above
     * says; with the points, for those of earlier reviews.
     */
    val reviewDayAnswers = remember(hifzPoints, today) {
        val lasts = hifzPoints.mapNotNull { point -> point.checks.filter { it.day == today }.maxByOrNull { it.at }?.let { point.id to it } }
        HifzTally(
            held = lasts.count { it.second.grade == HifzGrade.Held },
            hesitated = lasts.count { it.second.grade == HifzGrade.Hesitated },
            again = lasts.count { it.second.grade == HifzGrade.Again },
            heldNow = hifzPoints.count { it.mastered && it.masteredAt?.let { at -> epochDay(at) == today } == true },
            points = lasts.map { it.first }.toSet(),
        )
    }
    /** The page the reader was on when the review opened: the review on the page turns back to it at the end. */
    var reviewFromPage by rememberSaveable { mutableStateOf<Int?>(null) }
    var reviewMushafPosition by rememberSaveable { mutableStateOf<String?>(null) }
    var restoreMushafPosition by remember { mutableStateOf<Pair<Int, QuranMushafPosition>?>(null) }
    /** The notebook as it stood when the review open was started from it ([HifzNotebookPlace.encode]); null otherwise. */
    var notebookReturnCode by rememberSaveable { mutableStateOf<String?>(null) }
    /** That place, for the notebook opening again once its review closed; used once, then cleared. */
    var notebookReopenCode by rememberSaveable { mutableStateOf<String?>(null) }
    /** Where the notebook stood as a review is asked for from it, taken up when that review starts. */
    val pendingNotebookPlace = remember { arrayOfNulls<HifzNotebookPlace>(1) }
    /** A fix opened over the review or the notebook, which stay where they were. */
    var stackedFix by rememberSaveable { mutableStateOf<Long?>(null) }
    /** The notebook's points as listed when a fix was opened from it, «id,id,…»: the fix goes on through them. */
    var fixOrder by rememberSaveable { mutableStateOf("") }
    /**
     * A fix whose correction would answer a question still waiting: it shows that question in its place, with nothing past
     * it but answering (owner, 23 October).
     */
    var fixGate by rememberSaveable { mutableStateOf<Long?>(null) }
    /** A point corrected from its fix, over it: «تعديل الموضع»; of its mistakes, the one at [editingIndex]. */
    var editingPoint by rememberSaveable { mutableStateOf<Long?>(null) }
    var editingIndex by rememberSaveable { mutableIntStateOf(0) }
    /** A change made over the notebook, said at its top with its undo, since a snackbar would be under it. */
    var hifzNotice by remember { mutableStateOf<HifzNotice?>(null) }
    val hifzWriteLock = remember { Mutex() }
    var hifzWriteFailure by remember { mutableStateOf<CompletableDeferred<Boolean>?>(null) }
    var hifzWritePending by rememberSaveable { mutableStateOf(false) }
    val interruptedHifzWrite = remember { hifzWritePending }
    var hifzWriteGeneration by remember { mutableIntStateOf(0) }
    var hifzDiscarding by remember { mutableStateOf(false) }
    var correctionDrillId by rememberSaveable { mutableStateOf<Long?>(null) }
    var correctionDrillDraft by rememberSaveable { mutableStateOf<String?>(null) }
    val correctionDrill = remember(correctionDrillDraft) { QuranPlaylist.decode(correctionDrillDraft) }
    LaunchedEffect(hifzDiscarding) {
        if (hifzDiscarding) {
            // Ignore an editor's disposal autosave when the reader explicitly discards its failed change.
            withFrameNanos { }; withFrameNanos { }
            hifzDiscarding = false
        }
    }
    LaunchedEffect(hifzPoints, hifzNotice) {
        val notice = hifzNotice
        val expected = notice?.undoExpected
        if (expected != null && expected.any { saved -> HifzRepository.points.value.firstOrNull { it.id == saved.id } != saved }) {
            hifzNotice = notice.copy(undo = null, undoExpected = null)
        }
    }
    LaunchedEffect(stackedFix, panel, correctionDrillId) {
        val shown = stackedFix ?: panel?.takeIf { it.startsWith("hifzFix:") }?.removePrefix("hifzFix:")?.toLongOrNull()
        if (shown != correctionDrillId) {
            correctionDrillId = null
            correctionDrillDraft = null
        }
    }
    /** The audio playing was started by the review card in view: it stops when the card is left. */
    var reviewAudio by hifzSessions.reviewAudio
    /** The review played something, so the listener's own place is put back when it ends. */
    var reviewPlayed by hifzSessions.reviewPlayed
    /** The listener's place when the review opened, «reciter|surah|position|repeat|playing»; see [keepPlaceForReview]. */
    var reviewReturn by hifzSessions.reviewReturn
    /**
     * The review asks to recite aloud: a recitation under way pauses, and its place is kept, so that whatever the
     * review plays, the listener finds it again when the review ends. A second review keeps the first place.
     */
    fun keepPlaceForReview() {
        val now = QuranAudioController.state.value
        val surah = now.surah ?: return
        val sounding = now.playing || now.loading || now.gapAfter != null
        if (now.playlist != null || reviewPlayed) {
            // A drill or a hifz listening, under way or just ended, or what the review itself played, is no place to
            // come back to: it only pauses.
            if (sounding && !reviewAudio) QuranAudioController.pause(context)
            return
        }
        if (reviewReturn != null) return
        reviewReturn = listOf(now.reciterId, surah, now.positionMs, now.repeat?.encode(now.repeatRound).orEmpty(), if (now.playing) 1 else 0).joinToString("|")
        if (sounding) QuranAudioController.pause(context)
    }
    var handledHifzRequest by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(catalog, panel, stackedFix) {
        // The look-alikes are needed only by «المراجعة»; building them reads every verse once.
        val index = catalog ?: return@LaunchedEffect
        if (lookAlikes == null && (panel?.startsWith("hifz") == true || stackedFix != null)) {
            lookAlikes = withContext(Dispatchers.Default) { HifzLookAlikesCache.get(index) }
        }
    }
    /** Hosary's verse timings: «مراجعة» shows a verse opened whole for as long as he recites it. */
    var hosaryTimings by remember { mutableStateOf<List<QuranSurahRecording>?>(null) }
    LaunchedEffect(reviewMode || readingReveal != null, catalog) {
        // Read once the index is: like it, after the page in view.
        if ((!reviewMode && readingReveal == null) || catalog == null || hosaryTimings != null) return@LaunchedEffect
        hosaryTimings = try {
            withContext(Dispatchers.IO) { QuranRecitationTimings.load(context, QuranAudioController.reciter(QuranAudioController.DEFAULT_RECITER_ID)) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }
    /** How long Hosary recites [verse]; from its letters until his timings are read. */
    fun hosaryMs(verse: QuranVerseReference): Long = hosaryTimings?.getOrNull(verse.surah - 1)?.timings?.getOrNull(verse.ayah - 1)
        ?.takeIf { it.ayah == verse.ayah }?.let { it.endMs - it.startMs }
        ?: ((catalog?.verse(verse)?.let { v -> hifzWords(v.text).keys.sumOf { it.length } } ?: 40) * QuranMsPerLetter)
    /** «مراجعة»: the verse opened, covered again; its card stays, so that «أخطأت» or an answer is no race. */
    var recoveredDraft by remember { mutableStateOf<String?>(null) }
    val recovered = remember(recoveredDraft) { decodeVerse(recoveredDraft) }
    /** «مراجعة»: counts the times the verse covered again was opened again by its number, each with its timer anew. */
    var reopened by remember { mutableIntStateOf(0) }
    // «مراجعة»: a verse shown whole is covered again once Hosary would have recited it.
    LaunchedEffect(selection, reviewMode, hosaryTimings, reopened) {
        val verse = selection
        if (reviewMode && verse != null && verse == recovered) return@LaunchedEffect
        recoveredDraft = null
        if (verse == null || !reviewMode) return@LaunchedEffect
        delay(hosaryMs(verse).coerceAtLeast(QuranReviewMinMs))
        if (selectionDraft == encodeVerse(verse)) recoveredDraft = encodeVerse(verse)
    }
    LaunchedEffect(readingReveal, reviewMode, hosaryTimings, reopened) {
        val verse = readingReveal
        if (verse == null) {
            readingRevealDraft = null
            return@LaunchedEffect
        }
        delay(hosaryMs(verse).coerceAtLeast(QuranReviewMinMs))
        if (readingReveal == verse) readingRevealDraft = null
    }
    /**
     * Set below, once the review's audio helpers exist: a reminder tapped during a review ends it first, turning back
     * to the reader's page unless another review takes over at once.
     */
    val endReviewNow = remember { arrayOfNulls<(backToPage: Boolean) -> Unit>(1) }
    LaunchedEffect(hifzRequest, catalog, highlights, media, detailsFailed) {
        val (action, sequence) = hifzRequest ?: return@LaunchedEffect
        if (catalog == null || sequence == handledHifzRequest) return@LaunchedEffect
        // The review waits for what lets it show on the page, rather than opening in a sheet and moving a moment later.
        if (action == "hifz_review" && (media == null || (highlights == null && !detailsFailed))) return@LaunchedEffect
        handledHifzRequest = sequence
        // A reminder tapped while the review is open: the review ends as by «إنهاء», and nothing stays over the new panel.
        // A new review takes the page over without turning back in between, and still comes back to the page the
        // reader left for the first one.
        val from = reviewFromPage ?: pager.currentPage
        val now = System.currentTimeMillis()
        val day = epochDay(now)
        val stored = HifzLearning.read(context, day)
        learning = stored
        // The review a reminder opens asks first the questions it listed, in their order, then the rest of what is due
        // now, which its count includes.
        val due = if (action == "hifz_review") HifzRepository.points.value.askable(day, now, stored.seen, stored.exposed) else emptyList()
        val posted = if (action == "hifz_review") HifzReminder.postedIds(context) else emptySet()
        val lead = due.filter { it.id in posted }.reviewBatch(day, now, HifzBatchSize).map { it.id }
        if (reviewActive) endReviewNow[0]?.invoke(due.isEmpty())
        stackedFix = null
        editingPoint = null
        when (action) {
            "hifz_review" -> {
                HifzReminder.clearReminder(context)
                hifzSessions.initialize()
                hifzSessions.usePhone()
                if (due.isNotEmpty()) hifzSessions.startDaily(lead, restart = true)
                else reviewIds = emptyList()
                panel = if (reviewIds.isEmpty()) "hifz" else "hifzReview"
                if (reviewIds.isNotEmpty()) {
                    keepPlaceForReview()
                    reviewFromPage = from
                } else {
                    // Its questions were answered since, or their verses looked at: the hub says so, and when the next comes.
                    val points = HifzRepository.points.value
                    val freshAt = points.filter { it.fresh > 0 }.minOfOrNull { it.freshAskAt(stored.seen) }?.takeIf { it > now }
                    val checkDay = points.filter { it.fresh == 0 }.minOfOrNull {
                        if (it.dueDay <= day && it.span.any(stored.exposed::contains)) day + 1 else it.dueDay
                    }
                    val next = when {
                        // Each slip at the reminder that will ask it, at its own times.
                        freshAt != null && (checkDay == null || epochDay(freshAt) <= checkDay) -> withContext(Dispatchers.IO) {
                            points.filter { it.fresh > 0 }.mapNotNull { HifzReminder.nextAsk(context, it, it.seenAt(stored.seen), now) }
                                .minByOrNull { it.at }?.let { HifzReminder.slotLabel(it, day) } ?: HifzReminder.dayAndClock(freshAt, day)
                        }
                        checkDay != null -> hifzWhen(checkDay - day)
                        else -> null
                    }
                    if (points.isNotEmpty()) hifzNotice = HifzNotice(
                        "لا سؤال الآن: أجبت عمّا سأل عنه التذكير، أو رأيت آيته قبل قليل." + (next?.let { " السؤال القادم $it." } ?: ""),
                        undo = null,
                    )
                }
            }
            "hifz_record" -> panel = "hifz:record"
            else -> panel = "hifz"
        }
    }
    LaunchedEffect(media, media?.pagesStateKnown) { media?.downloadPagesAutomatically(prefs) }
    LaunchedEffect(expanded, focus) { onHideNavigation(expanded || focus) }

    // The recording of the recited chapter, for the dock's verse-by-verse strip and the player's bubble.
    var track by remember { mutableStateOf<QuranSurahRecording?>(null) }
    LaunchedEffect(playback.reciterId, playback.surah) {
        val surah = playback.surah
        track = if (surah == null) null else withContext(Dispatchers.IO) {
            runCatching { QuranRecitationTimings.load(context, reciter)[surah - 1] }.getOrNull()
        }
    }

    // Each page's numbered verses: the text's once read, the book's places before (QuranPageVerses, 13 Dec 2026). The
    // header and the covers take them from the page's first frame.
    val pageIndex = remember(catalog, highlights) { quranPageVerses(catalog, highlights) }
    // The verse at the top of the page in view, for the header, and the first verse that begins on it.
    val headerTop = remember(pageIndex, page.number) { pageIndex?.numbered(page.number)?.firstOrNull() }
    val pageStart = remember(catalog, page.number) {
        catalog?.versesOnPage(page.number)?.let { verses ->
            (verses.firstOrNull { it.ayah > 0 && it.pages.first() == page.number } ?: verses.firstOrNull { it.ayah > 0 })?.reference
        }
    }
    val sessionVerse by rememberUpdatedState(
        playback.surah?.let { s -> (playback.ayah ?: playback.gapAfter)?.takeIf { it > 0 }?.let { QuranVerseReference(s, it) } }
    )
    val sessionOnPage by rememberUpdatedState(
        sessionVerse?.let { v -> catalog?.pagesForVerse(v.surah, v.ayah)?.contains(page.number) } == true
    )
    val hasSession by rememberUpdatedState(playback.surah != null)
    // A recitation that ended elsewhere (the notification, a headset) closes the player with it.
    LaunchedEffect(hasSession) { if (!hasSession) expanded = false }
    // The dock comes with a recitation, tools shown or not: there while it plays, starts or downloads, while a finger
    // is on the dock or its expanded player is open, and a few seconds after, so that it can go on. A place merely
    // saved, from this visit or an earlier one, leaves the page alone: the bar's «استمع» takes it up again.
    var dockLingers by remember { mutableStateOf(false) }
    var dockHeld by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        // Watched here, not read by the reader: a finger on the dock must not recompose it.
        snapshotFlow { playback.playing || playback.loading || expanded || dockHeld }.collectLatest { inUse ->
            if (inUse) dockLingers = true
            else { delay(8_000L); dockLingers = false }
        }
    }
    val playAction = quranPlayAction(
        playing = playback.playing,
        hasSession = hasSession && playback.error == null,
        selection = selection?.takeUnless { hasSession && !playback.playing && it == sessionVerse },
        sessionVerseOnPage = sessionOnPage,
        navigatedSincePause = navigatedSincePause,
        pageStart = pageStart,
    )

    // The page collector outlives recompositions; it reads the index as it is now.
    val currentCatalog by rememberUpdatedState(catalog)
    val currentPageIndex by rememberUpdatedState(pageIndex)
    val currentDueIds by rememberUpdatedState(eligibleDueIds)
    var tafsirReadIds by rememberSaveable { mutableStateOf(emptyList<Long>()) }
    var tafsirReadDay by rememberSaveable { mutableLongStateOf(today) }
    val tafsirRead by rememberUpdatedState(tafsirReadIds.takeIf { tafsirReadDay == today }.orEmpty().toSet())
    val currentHifzPoints by rememberUpdatedState(hifzPoints)
    fun tafsirGate(exposed: Set<QuranVerseReference>) =
        hifzReadingGate(currentHifzPoints, currentDueIds, exposed, tafsirRead)
    fun pageVerses(number: Int): Set<QuranVerseReference> = currentPageIndex?.numbered(number).orEmpty().toSet()
    fun readingDuePoints(number: Int): List<HifzPoint> = if (reviewActive || currentDueIds.isEmpty()) emptyList()
        else hifzReadingGate(currentHifzPoints, currentDueIds, pageVerses(number))
    // Recording a peek can defer a question immediately. Keep its cover for this visit so the peeker alone shows the words touched.
    val readingCovers = remember { mutableStateMapOf<Int, QuranMushafReadingCovers>() }
    LaunchedEffect(pager.settledPage, reviewActive, restoreMushafPosition) {
        if (!reviewActive && restoreMushafPosition == null) readingCovers.keys.retainAll(setOf(pager.settledPage + 1))
    }
    fun coveredForReading(number: Int, points: List<HifzPoint> = readingDuePoints(number)): Set<QuranVerseReference> =
        if (reviewActive || points.isEmpty() && readingCoverTimes.isEmpty() && readingCovers[number] == null) emptySet()
        else (readingCovers[number] ?: QuranMushafReadingCovers()).covered(
            points, pageVerses(number), currentHifzPoints, readingCoverTimes, readingReveal,
        )
    fun visiblePageVerses(number: Int): Set<QuranVerseReference> = pageVerses(number) - coveredForReading(number)
    val currentPagesReady by rememberUpdatedState(pagesReady)
    LaunchedEffect(pager) {
        var first = true
        snapshotFlow { pager.settledPage }.distinctUntilChanged().collect {
            // The review turns to its points' pages, and the reader may look around them: neither is where reading
            // stands, nor the page to open on next time. Its end turns back to the reader's page, which is kept again.
            if (reviewActive) { first = false; return@collect }
            if (tafsir.open) { first = false; return@collect }
            prefs.edit().putInt("last_page", it + 1).apply()
            if (first) { first = false; return@collect }
            if (autoTurned == it) return@collect
            // The reader chose this page: it is where reading stands, and play now starts here.
            library.read(it + 1)
            // The page's verses as the covers know them: the book's places, then the text.
            val index = currentPageIndex
            // Only visible answers count as exposure. Due answers stay covered until the learner chooses reading;
            // page turns and the dwell timer must not silently defer those protected questions. In large text a page
            // shows a few of its rows at a time: only those read count (QuranReflowView).
            if (index != null && panel == null && !reviewMode && currentPagesReady && !readsInRows(it + 1)) {
                updateLearning { learned -> learned.expose(visiblePageVerses(it + 1)) }
            }
            libraryRevision++
            if (!QuranAudioController.state.value.playing) navigatedSincePause = true
        }
    }
    LaunchedEffect(playback.playing) { if (playback.playing) navigatedSincePause = false }
    LaunchedEffect(pager.currentPage) { zoomed = false }
    LaunchedEffect(zoomed) { zoomHides = zoomed }
    LaunchedEffect(pager.currentPage) {
        // Keyed on the page alone: a result tapped just now is set before the pager has moved to it. The review's own
        // page turns keep it, for the page it turns back to at its end.
        if (reviewActive) return@LaunchedEffect
        val hit = found ?: return@LaunchedEffect
        val index = catalog ?: return@LaunchedEffect
        val shownOn = hit.verses.flatMap { index.pagesForVerse(it.surah, it.ayah) } + hit.page
        if (pager.currentPage + 1 !in shownOn) foundDraft = null
    }
    // «يتوقّف بعد N دقائق» counts down by itself: the reader no longer recomposes at every tick of the clock.
    val sleepMinute by produceState(0L, listening.sleep) {
        val sleep = listening.sleep
        if (sleep?.kind != QuranSleep.Kind.Minutes) return@produceState
        while (true) {
            value = (sleep.untilElapsedMs - SystemClock.elapsedRealtime()) / 60_000L
            val left = (sleep.untilElapsedMs - SystemClock.elapsedRealtime()) % 60_000L
            delay((if (left <= 0L) 60_000L else left) + 1L)
        }
    }
    // What repeats, said the same in the dock, the player and the lock screen.
    val verseCountOf = remember(catalog) { { s: Int -> catalog?.surahs?.getOrNull(s - 1)?.verseCount } }
    val repeatChoice = quranRepeatScope(playback, listening, verseCountOf)
    val repeatShort = when (repeatChoice) {
        QuranRepeatScope.Surah -> "السورة"
        QuranRepeatScope.Verse -> "الآية"
        QuranRepeatScope.Passage -> if (playback.repeat?.let { it.from == it.to } == true) "الآية" else "آيات"
        QuranRepeatScope.None -> null
    }
    // Why it stopped first (the phone silent: its play is refused until the sound comes back), then passes just over,
    // as the dock says them, then the choice kept for later.
    val stopReason = quranStopReason(playback)
    val repeatLine = stopReason
        ?: playback.finishedRepeat?.takeIf { !playback.playing }?.let { quranRepeatEnded(it, surahName, verseCountOf) }
        ?: quranRepeatSentence(playback, listening, surahName, verseCountOf)
    val dragStarted = remember { booleanArrayOf(false) }
    LaunchedEffect(dragging) {
        if (dragging) {
            dragStarted[0] = true
            tafsir.close()
            followAudio = false
            autoTurned = null
            selectionDraft = null
            readingRevealDraft = null
        } else if (dragStarted[0]) {
            dragStarted[0] = false
            // A drag that ends on the page recited, back or never left, follows the recitation again.
            snapshotFlow { pager.isScrollInProgress }.first { !it }
            if (QuranAudioController.state.value.playing && sessionOnPage) followAudio = true
        }
    }
    LaunchedEffect(playback.surah, playback.ayah, playback.gapAfter, playback.loading, followAudio, catalog) {
        if (playback.surah == null) lastFollowedSurah = null
        // Following a recitation needs the verse index; it starts as soon as that is read.
        val index = catalog ?: return@LaunchedEffect
        // The review keeps its point's page: a recitation resumed meanwhile, from the notification or a headset, plays
        // without turning it.
        if (followAudio && !playback.loading && playback.playing && !reviewActive && !tafsir.open && tafsir.pickerPage == 0) {
            val surah = playback.surah
            val ayah = playback.ayah ?: playback.gapAfter
            val versePages = if (surah != null && ayah != null) index.pagesForVerse(surah, ayah)
                else if (surah != lastFollowedSurah && playback.positionMs < playback.introEndMs)
                    index.surahs.firstOrNull { it.number == surah }?.let { listOf(it.page) }.orEmpty()
                else emptyList()
            if (versePages.isNotEmpty() && pager.currentPage + 1 !in versePages) {
                autoTurned = versePages.first() - 1
                pager.scrollToPage(versePages.first() - 1)
                // Reading along: the recitation turning the page keeps the screen on as a touch would; a repetition past
                // its first pass is listened to rather than read, and lets it sleep.
                if (playback.repeat == null || playback.repeatRound <= 1) lastTouch.longValue = System.currentTimeMillis()
            }
            lastFollowedSurah = surah
        }
    }
    // The screen stays on while reading: until 10 minutes after the last touch, a recitation playing or not. A recitation
    // goes on with the screen off, so that a loop left playing at night does not keep the screen lit until morning.
    val view = LocalView.current
    LaunchedEffect(keepAwake) {
        if (!keepAwake) { view.keepScreenOn = false; return@LaunchedEffect }
        view.keepScreenOn = true
        snapshotFlow { lastTouch.longValue }.collectLatest { touched ->
            view.keepScreenOn = true
            delay((touched + KeepAwakeAfterTouchMs - System.currentTimeMillis()).coerceAtLeast(0L))
            view.keepScreenOn = false
        }
    }
    DisposableEffect(view) { onDispose { view.keepScreenOn = false } }
    // Sheets and dialogs take touches in their own windows: opening or closing one counts as a touch.
    LaunchedEffect(panel, repeatSheet, expanded) { lastTouch.longValue = System.currentTimeMillis() }
    // The Qur'an is being read while the reader is in front: the app's own reminders wait for the reading's end, and come
    // once it ends (QuranReading). A touch, a page turned, a sheet opened or closed, a point recorded or answered, a verse
    // shown and the recitation playing keep it going; 10 minutes with none of them end it.
    LifecycleResumeEffect(Unit) {
        QuranReading.opened(context)
        onPauseOrDispose {
            // Not for the activity made anew by a change it does not take itself: the reading goes on there.
            if ((activityContext as? Activity)?.isChangingConfigurations != true) QuranReading.closed(context)
        }
    }
    LaunchedEffect(inFront, playback.playing) {
        if (!inFront) return@LaunchedEffect
        if (playback.playing) while (true) {
            QuranReading.active(context)
            delay(QuranReading.StepMs)
        }
        // The sheets draw in windows of their own, out of reach of the touches counted here: what is done in them counts.
        snapshotFlow { listOf(lastTouch.longValue, pager.settledPage, panel, hifzPoints, learning) }
            .collect { QuranReading.active(context) }
    }
    // Night reading only dims this screen; the page stays white with its tajweed colours.
    val window = (activityContext as? Activity)?.window
    DisposableEffect(window, nightOn, nightLevel) {
        window?.let { w ->
            w.attributes = w.attributes.apply {
                screenBrightness = if (nightOn) nightLevel.coerceIn(0.05f, 1f) else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            }
        }
        onDispose {
            window?.let { w -> w.attributes = w.attributes.apply { screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE } }
        }
    }

    fun clearTransient() {
        tafsir.close()
        selectionDraft = null
        rangeFromDraft = null
        rangeToDraft = null
        readingRevealDraft = null
    }
    fun openTafsir(verse: QuranVerseReference, intro: Boolean = false) {
        if (reviewActive || !tafsir.offered) return
        clearTransient()
        followAudio = false
        expanded = false
        tafsir.show(verse, intro)
        if (intro) tafsir.requestBook("ashur")
    }
    fun closeTafsir() {
        val verse = tafsir.verse
        if (verse != null) {
            if (tafsir.intro) selectionDraft = encodeSurah(verse.surah)
            else {
                val selected = encodeVerse(verse.copy(ayah = verse.ayah.coerceAtLeast(1)))
                if (reviewMode) recoveredDraft = selected
                selectionDraft = selected
            }
        }
        tafsir.close()
    }
    fun stepTafsir(verse: QuranVerseReference) {
        val target = currentCatalog?.pagesForVerse(verse.surah, verse.ayah)?.firstOrNull() ?: return
        tafsir.show(verse)
        lastTouch.longValue = System.currentTimeMillis()
        if (target != pager.currentPage + 1) scope.launch {
            autoTurned = target - 1
            pager.scrollToPage(target - 1)
        }
    }
    fun revealForReading(number: Int, verse: QuranVerseReference) {
        val visit = readingCovers[number] ?: QuranMushafReadingCovers()
        readingCovers[number] = visit.keepAfterExposure(readingDuePoints(number), setOf(verse))
        readingRevealDraft = QuranReadingReveal(verse, readingCoverTimes[verse])
        reopened++
        updateLearning { it.expose(setOf(verse)) }
    }
    fun userNavigated() {
        followAudio = false
        autoTurned = null
        landingSurah = null
        if (!QuranAudioController.state.value.playing) navigatedSincePause = true
    }
    fun goToPage(number: Int, hit: QuranSearchHit? = null) {
        panel = null
        clearTransient()
        userNavigated()
        foundDraft = hit?.encode()
        val target = (number - 1).coerceIn(0, pages.lastIndex)
        scope.launch { pager.scrollToPage(target) }
    }
    /** A surah opened from the index or a search: its page, its heading brought into view where the page scrolls. */
    fun openSurahPage(surah: Int, scanPage: Int) {
        goToPage(scanPage)
        landingSurah = scanPage to surah
        landingTurn++
    }
    // Turned away from that page, the reader has moved on: back there, the page is as they left it.
    LaunchedEffect(pager.settledPage) { landingSurah?.let { if (it.first != pager.settledPage + 1) landingSurah = null } }
    // A recitation followed from there ends the landing: a pause must not bring the page back up to the heading.
    LaunchedEffect(followAudio && playback.playing) { if (followAudio && playback.playing) landingSurah = null }
    fun showVerse(verse: QuranVerseReference) {
        val target = catalog?.pagesForVerse(verse.surah, verse.ayah)?.firstOrNull() ?: return
        goToPage(target)
        val covered = coveredForReading(target)
        if (verse in covered) revealForReading(target, verse)
        selectionDraft = encodeVerse(verse)
    }
    fun openResult(position: Int) {
        val result = search.visible.getOrNull(position) ?: return
        search.current = position
        recentSearches = recentSearches.withRecentSearch(search.query).also { writeRecentSearches(prefs, it) }
        goToPage(result.page, result.hit)
        // «مراجعة»: the verse found shows whole, then covers itself again, as one opened by its number; the same verse,
        // covered again, shows anew. A basmala is never covered: nothing to open.
        result.hit.verses.firstOrNull { it.ayah > 0 }?.let { verse ->
            val covered = coveredForReading(result.page)
            if (verse in covered) revealForReading(result.page, verse)
            if (!reviewMode) return@let
            val again = encodeVerse(verse) == recoveredDraft
            selectionDraft = encodeVerse(verse)
            if (again) {
                reopened++
                updateLearning { it.expose(setOf(verse)) }
            }
        }
    }
    /** «توقّف تكرار سورة الملك» or «أُوقف التدريب», with an undo that puts the passage or the drill back as it was. */
    fun offerUndoLeaving(before: com.tunisianprayertimes.quran.audio.QuranPlaybackState) {
        val range = before.repeat ?: return
        val surah = before.surah ?: return
        val drill = before.playlist
        val verseCount = { s: Int -> catalog?.surahs?.getOrNull(s - 1)?.verseCount }
        // «سورة … كلها» is kept for the next surah: leaving one surah ends nothing.
        if (drill == null && listening.surahTimes != 1 && range.isWholeSurah(verseCount(range.from.surah))) return
        scope.launch {
            val ended = when (drill?.title) {
                null -> "توقّف تكرار ${quranRepeatObject(range, subject = false, surahName, verseCount)}."
                HifzDrillTitle -> "أُوقف التدريب."
                HifzListenOneTitle -> "أُوقف الاستماع إلى الموضع."
                HifzCueTitle -> "أُوقف الاستماع."
                else -> "أُوقف الاستماع إلى المواضع."
            }
            val result = snackbar.showSnackbar(ended, actionLabel = "تراجع", duration = SnackbarDuration.Short)
            if (result != SnackbarResult.ActionPerformed) return@launch
            starter.cancel()
            if (drill != null) QuranAudioController.playPlaylist(context, drill, before.reciterId, before.playlistIndex, before.playlistRound, autoPlay = before.playing || before.loading)
            else QuranAudioController.playAt(context, before.reciterId, surah, before.positionMs, range, before.repeatRound, autoPlay = before.playing)
        }
    }
    fun startFrom(verse: QuranVerseReference) {
        val before = QuranAudioController.state.value
        // A verse inside the verses repeating is a place in them: the repetition goes on from there. Elsewhere it ends,
        // and says so with «تراجع», whichever button started the recitation.
        val within = before.repeat?.takeIf {
            before.playlist == null && verse in it && QuranAudioController.serviceRunning && !before.restored && before.surah != null
        }
        if (within != null) {
            // A whole surah from its first verse starts at its opening, as each of its passes does.
            if (verse.ayah == 1 && within.isWholeSurah(catalog?.surahs?.getOrNull(verse.surah - 1)?.verseCount)) QuranAudioController.seekTo(context, 0L)
            else QuranAudioController.seekVerse(context, verse.surah, verse.ayah)
            if (!before.playing) QuranAudioController.resume(context)
        } else {
            starter.start(playback.reciterId, verse.surah..verse.surah) {
                QuranAudioController.play(context, playback.reciterId, verse.surah, verse.ayah.takeIf { it > 1 })
            }
            if (before.repeat != null && before.playlist == null && before.surah != null) offerUndoLeaving(before)
        }
        followAudio = true
        navigatedSincePause = false
        selectionDraft = null
    }
    /** ▶ in the index starts the whole surah repeating, without end unless a surah count was chosen. */
    fun startSurah(surah: Int) {
        val reciterId = playback.reciterId
        starter.start(reciterId, surah..surah) {
            val before = QuranAudioController.state.value
            // Apply only when the recording is ready: cancelling its download keeps the current repetition.
            QuranAudioController.updateListening(context) {
                it.copy(surahTimes = it.surahTimes.takeIf { times -> times != 1 } ?: 0, verseTimes = 1)
            }
            QuranAudioController.play(context, reciterId, surah)
            if (before.repeat != null && before.surah != null) offerUndoLeaving(before)
        }
        followAudio = true
        navigatedSincePause = false
        selectionDraft = null
    }
    fun resumeSession() {
        val surah = playback.surah ?: return
        val repeat = playback.repeat
        val surahs = repeat?.let { it.from.surah..it.to.surah } ?: surah..surah
        if (playback.error != null && repeat == null) {
            starter.start(playback.reciterId, surahs) { QuranAudioController.play(context, playback.reciterId, surah, playback.ayah) }
        } else starter.start(playback.reciterId, surahs) { QuranAudioController.resume(context) }
        followAudio = true
        navigatedSincePause = false
        selectionDraft = null
        val target = sessionVerse?.let { catalog?.pagesForVerse(it.surah, it.ayah)?.firstOrNull() }
        if (target != null && target != page.number) scope.launch { autoTurned = target - 1; pager.scrollToPage(target - 1) }
    }
    // A place paused for the silence says it again on coming back here, the silence maybe stopped on the prayer tab,
    // when the phone's mode changes, and now and then for the app's hand-overs that no broadcast reports.
    DisposableEffect(context) {
        val refresh = { QuranAudioController.refreshSilence(context) }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) = refresh()
        }
        androidx.core.content.ContextCompat.registerReceiver(context, receiver, quranSilenceChanges(), androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED)
        refresh()
        onDispose { context.unregisterReceiver(receiver) }
    }
    LaunchedEffect(playback.interruption == QuranInterruption.Silence) {
        while (QuranAudioController.state.value.interruption == QuranInterruption.Silence) {
            delay(15_000L)
            QuranAudioController.refreshSilence(context)
        }
    }
    /**
     * Play pressed while the phone is silent: refused, as the recitation service refuses it, and said, since nothing on
     * screen would change; muted, the recitation would only be heard later, when the sound comes back.
     */
    fun refusedForSilence(): Boolean {
        if (!quranPhoneSilenced(context)) return false
        // Said where the play was pressed too, a sheet's strip over the snackbar included: who silenced the phone.
        val silence = quranSilenceNotice(context)
        QuranAudioController.markSilenced(silence)
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(silence.sentence, duration = SnackbarDuration.Short)
        }
        return true
    }
    fun pressPlay() {
        when (val action = playAction) {
            QuranPlayAction.Pause -> QuranAudioController.pause(context)
            QuranPlayAction.Resume -> if (!refusedForSilence()) resumeSession()
            is QuranPlayAction.PlayFrom -> if (!refusedForSilence()) startFrom(action.verse)
            QuranPlayAction.None -> Unit
        }
    }
    /**
     * A surah card's «استمع», or with [count] its «ابدأ»: the surah from its opening, «سورة … كلها» that many times (0
     * without end). «استمع» keeps the current repetition: the surah repeating whole starts its pass again, and
     * verses repeating that hold its first verse go on from it. What it takes over, once it really starts (its recording
     * may download first), comes back with «تراجع»; a drill as from any other start.
     */
    fun startSurahFromHeading(surah: Int, count: Int?) {
        if (refusedForSilence()) return
        selectionDraft = null
        surahCountDraft = null
        followAudio = true
        navigatedSincePause = false
        val reciterId = playback.reciterId
        fun takeOver(start: () -> Unit) {
            val before = QuranAudioController.state.value
            val listenedBefore = QuranAudioController.listening.value
            start()
            val left = before.surah ?: return
            // Nothing under way to come back to: no recitation, one only remembered, or a surah whose passes are over.
            if (!QuranAudioController.serviceRunning || before.restored || before.finishedRepeat != null) return
            if (before.playlist != null) { offerUndoLeaving(before); return }
            scope.launch {
                snackbar.currentSnackbarData?.dismiss()
                val result = snackbar.showSnackbar("تُتلى الآن سورة ${surahName(surah)} من أولها.", actionLabel = "تراجع", duration = SnackbarDuration.Short)
                if (result != SnackbarResult.ActionPerformed) return@launch
                starter.cancel()
                QuranAudioController.updateListening(context) { it.copy(surahTimes = listenedBefore.surahTimes, verseTimes = listenedBefore.verseTimes) }
                QuranAudioController.playAt(context, before.reciterId, left, before.positionMs, before.repeat, before.repeatRound, autoPlay = before.playing || before.loading)
            }
        }
        val now = QuranAudioController.state.value
        val within = now.repeat?.takeIf {
            count == null && now.playlist == null && QuranVerseReference(surah, 1) in it && QuranAudioController.serviceRunning && !now.restored
        }
        if (within != null) takeOver {
            if (within.isWholeSurah(catalog?.surahs?.getOrNull(surah - 1)?.verseCount)) QuranAudioController.seekTo(context, 0L)
            else QuranAudioController.seekVerse(context, surah, 1)
            if (!now.playing) QuranAudioController.resume(context)
        } else starter.start(reciterId, surah..surah) {
            takeOver {
                // Kept, as the chooser keeps it, once the surah starts: a download given up changes nothing.
                if (count != null) QuranAudioController.updateListening(context) { it.copy(surahTimes = count, verseTimes = 1) }
                QuranAudioController.play(context, reciterId, surah, null)
            }
        }
    }
    fun hideHint(key: String) {
        prefs.edit().putBoolean(key, true).apply()
        when (key) {
            "hint_tap_seen" -> tapHint = false
            "hint_strip_seen" -> stripHint = false
            "hint_focus_seen" -> focusHint = false
        }
    }
    /** «وضع المراجعة», from the eye in the bar or from the «المراجعة» sheet. */
    fun setVersesHidden(on: Boolean) {
        if (on) tafsir.close()
        reviewMode = on
        prefs.edit().putBoolean("review_mode", on).apply()
        selectionDraft = null
        readingRevealDraft = null
    }
    fun stopPlayback() {
        if (QuranAudioController.state.value.surah == null) return
        starter.cancel()
        QuranAudioController.stop(context)
        expanded = false
        dockLingers = false
    }
    /** The repeat button, of the dock or of the player: «ماذا تريد أن تكرّر؟»; during a drill, the drill ends. */
    fun onRepeatButton() {
        val before = QuranAudioController.state.value
        if (before.playlist != null) {
            // A drill is separate passages: ending it silences it, rather than reciting on from wherever it stood.
            // Paused first, so that its silence cannot end into the next verse in between.
            QuranAudioController.pause(context)
            QuranAudioController.cancelRepeat(context)
            offerUndoLeaving(before)
            followAudio = true
        } else {
            selectionDraft = null
            repeatSheet = true
        }
    }
    fun beginRange(from: QuranVerseReference) {
        selectionDraft = null
        rangeFromDraft = encodeVerse(from)
        rangeToDraft = null
        rangeTimes = listening.lastRepeatTimes ?: 0
        expanded = false
    }
    /**
     * «نسيتها مع آيات بعدها»: the sheet steps aside and the passage's last verse is tapped on the mushaf, from [start]
     * (owner, 12 November: chosen on the mushaf). [last]: the one chosen before, when it is changed.
     */
    fun beginPassage(start: QuranVerseReference, last: Int?) {
        panel = null
        selectionDraft = null
        rangeFromDraft = null
        rangeToDraft = null
        expanded = false
        // The recitation must not turn the page away while a verse is being tapped.
        followAudio = false
        passageStartDraft = encodeVerse(start)
        passageLastDraft = last ?: 0
        passageNoteDraft = null
        val page = catalog?.pagesForVerse(start.surah, start.ayah)?.firstOrNull()
        if (page != null && pager.currentPage + 1 != page) scope.launch { autoTurned = page - 1; pager.scrollToPage(page - 1) }
    }
    /** ✕ or Back: no passage after all; the sheet again on its four cards, unless [toSheet] is false. */
    fun endPassage(toSheet: Boolean = true) {
        val start = passageStart ?: return
        passageStartDraft = null
        passageLastDraft = 0
        passageNoteDraft = null
        if (toSheet) panel = "hifzRecord:${start.surah}:${start.ayah}"
    }
    /** «تابع»: the sheet again, on the passage chosen, ready to save. */
    fun continuePassage() {
        val start = passageStart ?: return
        val last = passageLast ?: return
        endPassage(toSheet = false)
        panel = "hifzRecord:${start.surah}:${start.ayah}:last=$last"
    }
    /**
     * A verse tapped while a passage is chosen: after its first verse, in its surah, within two pages and
     * [QuranPassageMaxLines] lines, it is the passage's last; otherwise the bar says why, and nothing changes.
     */
    fun tapPassage(verse: QuranVerseReference) {
        val start = passageStart ?: return
        val marks = highlights
        val book = catalog
        passageNoteDraft = when {
            verse.surah != start.surah -> "اضغط على آية من سورة ${surahName(start.surah)}."
            verse.ayah <= start.ayah -> "اضغط على آية بعد ${quranAyah(start.ayah)}."
            marks == null || book == null || !quranPassageFits(marks, book, start, verse.ayah) ->
                "نسجّل ${QuranPassageMaxLines}${HifzReminder.NB}سطرًا على الأكثر في كل مرة."
            else -> { passageLastDraft = verse.ayah; null }
        }
    }
    fun startRange() {
        val from = rangeFrom ?: return
        val to = rangeTo ?: from
        val (a, b) = if (to < from) to to from else from to to
        val times = rangeTimes.takeIf { it > 0 }
        val range = QuranRepeatRange(a, b, times)
        // One thing repeats at a time: chosen verses replace «سورة … كلها» and «كل آية».
        QuranAudioController.updateListening(context) { it.copy(lastRepeatTimes = times, surahTimes = 1, verseTimes = 1) }
        starter.start(playback.reciterId, a.surah..b.surah) {
            QuranAudioController.repeat(context, range)
            followAudio = true
        }
        navigatedSincePause = false
        rangeFromDraft = null
        rangeToDraft = null
    }
    /** A choice of «ماذا تريد أن تكرّر؟», applied at once, without starting the recitation again. */
    fun chooseRepeat(choice: QuranRepeatScope, count: Int) {
        val now = QuranAudioController.state.value
        val surah = now.surah
        when (choice) {
            QuranRepeatScope.Surah -> {
                QuranAudioController.updateListening(context) { it.copy(surahTimes = count, verseTimes = 1) }
                val verses = surah?.let { catalog?.surahs?.getOrNull(it - 1)?.verseCount }
                if (surah != null && verses != null) {
                    val range = QuranRepeatRange(QuranVerseReference(surah, 1), QuranVerseReference(surah, verses), count.takeIf { it > 0 })
                    // Only the count changed: the pass under way goes on.
                    val round = now.repeat?.takeIf { it.from == range.from && it.to == range.to }?.let { now.repeatRound } ?: 1
                    QuranAudioController.repeatInPlace(context, range, round)
                }
            }
            QuranRepeatScope.Verse -> {
                QuranAudioController.updateListening(context) { it.copy(verseTimes = count, surahTimes = 1) }
                if (now.repeat != null && now.playlist == null) QuranAudioController.cancelRepeat(context)
            }
            QuranRepeatScope.None -> {
                QuranAudioController.updateListening(context) { it.copy(verseTimes = 1, surahTimes = 1) }
                if (now.repeat != null && now.playlist == null) QuranAudioController.cancelRepeat(context)
            }
            QuranRepeatScope.Passage -> {
                // Chosen on the page, from the verse recited now (the first during the surah's opening); «سورة … كلها»
                // and «كل آية» give way to them once they start.
                repeatSheet = false
                val from = surah?.let { s -> QuranVerseReference(s, now.ayah ?: now.gapAfter ?: 1) } ?: pageStart
                if (from != null) beginRange(from)
            }
        }
        followAudio = true
    }
    /** The voice changes, the place and any repetition kept; while it recites, «تراجع» brings the former voice back. */
    fun switchReciter(id: String, before: String) {
        QuranAudioController.selectReciter(context, id)
        if (id == before || !QuranAudioController.state.value.playing) return
        scope.launch {
            // A former choice's snackbar gives way: its «تراجع» would undo the latest choice.
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(
                "تُتلى الآن بصوت ${QuranAudioController.reciter(id).shortName}.", actionLabel = "تراجع", duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed && QuranAudioController.state.value.reciterId == id) {
                QuranAudioController.selectReciter(context, before)
            }
        }
    }
    /**
     * Changes the voice once its recording has what is heard now: the surah, or every surah of the verses repeating.
     * Until then the voice heard goes on and the recording downloads; the session moving on to another surah meanwhile is
     * checked again when it is there. Another choice, or the end of listening, drops the switch.
     */
    fun switchWhenReady(id: String, before: String) {
        val now = QuranAudioController.state.value
        val surah = now.surah
        if (now.reciterId != before || surah == null || now.playlist != null) {
            QuranAudioController.pendingSwitch = null
            return
        }
        val surahs = now.repeat?.let { it.from.surah..it.to.surah }?.takeIf { surah in it } ?: surah..surah
        val missing = media?.let { m -> m.missing(m.recitationPacks(id, surahs)) }.orEmpty()
        if (missing.isEmpty() || !QuranAudioController.serviceRunning || now.restored) {
            QuranAudioController.pendingSwitch = null
            switchReciter(id, before)
        } else {
            QuranAudioController.pendingSwitch = id to before
            starter.start(id, surahs, switchTo = id) { switchWhenReady(id, before) }
        }
    }
    /** «إلغاء» of a switch, or another choice: the voice heard stays, and its download stops. */
    fun dropSwitch() {
        QuranAudioController.pendingSwitch = null
        if (starter.switchingTo != null) starter.cancelDownload()
    }

    fun clearPendingRecitationDownload(reciterId: String) {
        if (QuranAudioController.pendingSwitch?.first == reciterId) QuranAudioController.pendingSwitch = null
        if (starter.pendingPacks.any { it.reciterId == reciterId }) starter.cancel()
    }

    fun saveTextScale() {
        val scale = textScaleChosen
        if (prefs.getFloat("text_scale", 0f) == (scale ?: 0f)) return
        prefs.edit().apply { if (scale == null) remove("text_scale") else putFloat("text_scale", scale) }.apply()
    }

    fun chooseTextScale(scale: Float) {
        textScaleChosen = scale
        saveTextScale()
    }

    fun closeTextSizer() {
        saveTextScale()
        sizing = false
    }

    /**
     * A reciter chosen in «القارئ». While a surah is listened to and the new voice's recording of it is not on the device,
     * the voice heard goes on during the download and changes once it is there, rather than stopping on «غير محمّلة».
     */
    fun chooseReciter(id: String) {
        panel = null
        // The voice already on its way: its download goes on, untouched.
        if (id == starter.switchingTo) return
        // A switch still downloading gives way to the latest choice, whatever it is.
        dropSwitch()
        val now = QuranAudioController.state.value
        if (now.surah != null && id != now.reciterId && QuranAudioController.serviceRunning && !now.restored && now.playlist == null) {
            switchWhenReady(id, now.reciterId)
            // The dock says the download and offers «إلغاء»: the full player would hide it.
            if (starter.switchingTo != null) expanded = false
        } else switchReciter(id, now.reciterId)
    }
    // Back on the Quran tab, a switch chosen before goes on waiting for its download, or happens now.
    LaunchedEffect(media != null) {
        val pending = QuranAudioController.pendingSwitch
        if (media != null && pending != null && starter.switchingTo == null) switchWhenReady(pending.first, pending.second)
    }
    fun setSleep(kind: QuranSleep.Kind?, minutes: Int) {
        val current = QuranAudioController.state.value
        val surah = current.surah
        // In a chapter's opening, before its first verse, the verse recited next is the first.
        val verse = (current.ayah ?: current.gapAfter ?: 1.takeIf { current.introEndMs > 0L && current.positionMs < current.introEndMs })
            ?.let { a -> surah?.let { QuranVerseReference(it, a) } }
        // At the end of a verse or a page needs a verse: with none known, the timer already set stays as it is.
        if ((kind == QuranSleep.Kind.Verse || kind == QuranSleep.Kind.Page) && verse == null) return
        val sleep = when (kind) {
            null -> null
            QuranSleep.Kind.Verse -> verse?.let { QuranSleep(kind, it) }
            QuranSleep.Kind.Page -> verse?.let { v ->
                val recitedPage = catalog?.pagesForVerse(v.surah, v.ayah)?.firstOrNull()
                val last = recitedPage?.let { p -> catalog?.versesOnPage(p)?.lastOrNull { it.ayah > 0 && it.surah == v.surah } }
                QuranSleep(kind, last?.reference ?: v)
            }
            QuranSleep.Kind.Surah -> surah?.let { s -> catalog?.surahs?.getOrNull(s - 1)?.verseCount?.let { QuranSleep(kind, QuranVerseReference(s, it)) } }
            QuranSleep.Kind.Minutes -> QuranSleep(kind, untilElapsedMs = QuranAudioController.elapsedNow() + minutes * 60_000L)
        }
        QuranAudioController.updateListening(context) { it.copy(sleep = sleep) }
    }
    fun copyOrShare(verse: QuranVerseReference, share: Boolean) {
        val index = catalog ?: return
        val selected = index.verse(verse) ?: return
        val text = quranShareText(selected, index.waqf)
            ?.takeIf { it.isNotEmpty() } ?: return
        if (share) {
            val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
            activityContext.startActivity(Intent.createChooser(intent, "مشاركة الآية"))
        } else {
            scope.launch {
                clipboard.setClipEntry(ClipEntry(android.content.ClipData.newPlainText("آية", text)))
                snackbar.showSnackbar("نُسخت الآية.", duration = SnackbarDuration.Short)
            }
        }
    }

    /** [follow]: the pages turn with it; not behind a sheet that stays open. */
    fun playList(list: QuranPlaylist?, follow: Boolean = true) {
        list ?: return
        // Only the chapters its passages are in: a look-alike far away does not fetch every chapter in between.
        val surahs = list.items.flatMap { it.from.surah..it.to.surah }.toSortedSet()
        starter.start(playback.reciterId, surahs) { QuranAudioController.playPlaylist(context, list) }
        followAudio = follow
        navigatedSincePause = false
    }
    fun saveHifz(block: () -> Unit) {
        if (hifzDiscarding) return
        val generation = hifzWriteGeneration
        scope.launch {
            // A failed write holds the queue until retried or explicitly discarded, so later edits cannot overtake it.
            hifzWriteLock.withLock {
                if (generation != hifzWriteGeneration) return@withLock
                hifzWritePending = true
                while (true) {
                    try {
                        withContext(HifzWrites) { block() }
                        break
                    } catch (_: IOException) {
                        val decision = CompletableDeferred<Boolean>()
                        hifzWriteFailure = decision
                        val retry = decision.await()
                        hifzWriteFailure = null
                        if (!retry) {
                            hifzWritePending = false
                            return@withLock
                        }
                    }
                }
                hifzWritePending = false
                // The notebook already committed: a reminder refresh must never retry the saved mutation.
                runCatching { withContext(HifzWrites) { HifzReminder.refresh(context) } }
                    .onFailure { if (it is CancellationException) throw it }
            }
        }
    }
    fun undoHifzRecord(expected: List<HifzPoint>, originals: List<HifzPoint?>) = saveHifz {
        val restored = HifzRepository.restoreIfUnchanged(context, expected, originals)
        if (!restored) scope.launch {
            val message = "لم نلغِ التسجيل لأن الموضع تغيّر بعده. احتفظنا بالتغييرات الأحدث."
            if (panel == "hifz") hifzNotice = HifzNotice(message, undo = null)
            else snackbar.showSnackbar(message)
        }
    }
    /** The question still waiting that [point]'s correction would answer; see [spoiledBy]. */
    // Through the State: a notice made earlier keeps this function, and must see the questions waiting now.
    fun spoils(point: HifzPoint): HifzPoint? = hifzPoints.spoiledBy(point, today, hifzNow, currentDueIds)
    /** A fix no question waits on: shown at once. */
    fun openFix(point: HifzPoint) {
        fixGate = null
        panel = "hifzFix:${point.id}"
    }
    /**
     * A fix behind its question when it would answer one still waiting: tapped while another point's question waits,
     * reached by going on to the next point, or offered after a record. [stacked]: over the sheet in view, which stays.
     */
    fun showFix(point: HifzPoint, stacked: Boolean) {
        fixGate = point.id.takeIf { spoils(point) != null }
        if (stacked) stackedFix = point.id else panel = "hifzFix:${point.id}"
    }
    /** [home]: recorded from the notebook, which opens again with the record said at its top. */
    fun recordSlip(
        verse: QuranVerseReference, kind: HifzKind, other: QuranVerseReference?, slipWords: Set<Int>, bothWays: Boolean, plan: HifzPlan,
        home: Boolean = false,
    ) {
        panel = if (home) "hifz" else null
        selectionDraft = null
        saveHifz {
            val now = System.currentTimeMillis()
            // Both directions and the exact originals are captured in one commit. A failed retry cannot add a slip twice.
            val change = HifzRepository.recordWithUndo(context, verse, kind, other, slipWords, bothWays, now, plan)
            val saved = change.saved.first()
            val before = change.originals.first()
            val mirrored = change.saved.getOrNull(1)
            scope.launch {
                val first = withContext(Dispatchers.IO) { runCatching { HifzReminder.nextAsk(context, saved, null, now) }.getOrNull() }
                fun named(of: QuranVerseReference) = if (home || of.surah != verse.surah) quranVerseSentence(surahName(of.surah), of.ayah) else quranAyah(of.ayah)
                val mirrorName = mirrored?.verse?.let { m -> if (m.surah != verse.surah) quranVerseSentence(surahName(m.surah), m.ayah) else quranAyah(m.ayah) }
                val day = todayEpochDay()
                val message = when {
                    before != null -> "سُجّلت ${named(verse)} مرة أخرى، ${hifzSlipsLabel(saved.slips)}" + (mirrorName?.let { "، وسُجّلت معها $it" } ?: "") + "."
                    mirrorName != null -> "سُجّلت ${named(verse)} و$mirrorName في دفتر المراجعة."
                    else -> "سُجّلت ${named(verse)} في دفتر المراجعة."
                } + (first?.takeIf { !home || maxOf(it.day, day) != day }?.let {
                    " نذكّرك ${if (mirrored != null) "بهما" else "بها"} ${HifzReminder.slotLabel(it, day)}."
                } ?: "")
                val undo = { undoHifzRecord(change.saved, change.originals) }
                val gated = spoils(saved) != null
                if (home) {
                    hifzNotice = HifzNotice(
                        message, undo = { undo(); hifzNotice = null }, again = { panel = "hifz:record" },
                        correction = if (gated) null else ({ fixOrder = ""; showFix(saved, stacked = true) }),
                        undoLabel = "إلغاء التسجيل", undoExpected = change.saved,
                    )
                } else {
                    val result = snackbar.showSnackbar(QuranSnackbar(
                        message = message, actionLabel = "إلغاء التسجيل", secondLabel = "التصحيح".takeUnless { gated },
                        onSecond = { showFix(saved, stacked = false) }, dismissOnSecond = false,
                    ))
                    if (result == SnackbarResult.ActionPerformed) undo()
                }
            }
        }
    }
    /** A forgotten passage saved as one point: said as a verse's record is, with its undo and its correction. */
    fun recordPassage(start: QuranVerseReference, last: Int, plan: HifzPlan) {
        panel = null
        selectionDraft = null
        saveHifz {
            val now = System.currentTimeMillis()
            val change = HifzRepository.recordPassageWithUndo(context, start, last, now, plan)
            val saved = change.saved.first()
            val before = change.originals.first()
            scope.launch {
                val first = withContext(Dispatchers.IO) { runCatching { HifzReminder.nextAsk(context, saved, null, now) }.getOrNull() }
                val day = todayEpochDay()
                // Several verses keep their digits; «سجّلنا» keeps them the object: «سجّلنا الآيتين 4 و5».
                val span = quranAyahSpan(start.ayah, last)
                val message = (if (before != null) "سجّلنا $span مرة أخرى، ${hifzSlipsLabel(saved.slips)}." else "سجّلنا $span في دفتر المراجعة.") +
                    (first?.let { " نذكّرك بها ${HifzReminder.slotLabel(it, day)}." } ?: "")
                val gated = spoils(saved) != null
                val result = snackbar.showSnackbar(QuranSnackbar(
                    message = message, actionLabel = "إلغاء التسجيل", secondLabel = "التصحيح".takeUnless { gated },
                    onSecond = { showFix(saved, stacked = false) }, dismissOnSecond = false,
                ))
                if (result == SnackbarResult.ActionPerformed) undoHifzRecord(change.saved, change.originals)
            }
        }
    }
    /**
     * The day's review: everything due now, what matters most first, no answer before a question it gives away; [first],
     * chosen in the notebook or on the page, asked first. The day's answers add up.
     */
    fun startReview(first: HifzPoint? = null) {
        if (hifzSessions.savingAnswer) return
        // Started from the notebook: closing it goes back there. From anywhere else: to the mushaf.
        notebookReturnCode = pendingNotebookPlace[0]?.encode()
        pendingNotebookPlace[0] = null
        scope.launch {
            hifzSessions.initialize()
            hifzSessions.usePhone()
            if (!hifzSessions.startDaily(listOfNotNull(first?.id), restart = true)) return@launch
            clearTransient()
            panel = "hifzReview"
            keepPlaceForReview()
            if (reviewFromPage == null) reviewFromPage = pager.currentPage
        }
    }
    fun startMushafQuestion(number: Int, id: Long, position: QuranMushafPosition) {
        scope.launch {
            hifzSessions.initialize()
            if (panel != null || pager.settledPage != number - 1 || pager.isScrollInProgress) return@launch
            if (!hifzSessions.startMushafQuestion(id)) return@launch
            hifzSessions.usePhone()
            notebookReturnCode = null
            pendingNotebookPlace[0] = null
            clearTransient()
            reviewFromPage = number - 1
            reviewMushafPosition = position.encode()
            if (tapHint) hideHint("hint_tap_seen")
            keepPlaceForReview()
            panel = "hifzReview"
        }
    }
    fun continueSharedReview() {
        if (hifzSessions.savingAnswer) { hifzSessions.retry(); return }
        hifzSessions.usePhone()
        hifzSessions.resume()
        panel = "hifzReview"
        keepPlaceForReview()
        if (reviewFromPage == null) reviewFromPage = pager.currentPage
    }
    /** The question [point]'s fix shows in its place, while it is behind one; see [showFix]. */
    fun fixGateFor(point: HifzPoint): HifzFixGate? = if (fixGate != point.id) null else spoils(point)?.let { due ->
        HifzFixGate(
            due,
            onReview = { fixGate = null; stackedFix = null; startReview(first = due) },
        )
    }
    /** Plays [list] for the review card in view: it stops when the card is left, and the page does not follow it behind the sheet. */
    fun reviewPlay(list: QuranPlaylist?) {
        list ?: return
        // Again here: a review opened as the app starts may come before the saved place has been read.
        keepPlaceForReview()
        reviewAudio = true
        reviewPlayed = true
        playList(list, follow = false)
    }
    /** The review card is left: the audio it started stops, and a start still waiting for its download is dropped. */
    fun leaveReviewCard() {
        starter.cancel()
        hifzSessions.reviewActions.leaveCard()
    }
    /**
     * What a review played gives way to the listener's own place, paused where it was, or stops when
     * there was none; a recitation they paused can go on from the snackbar, or, [overNotebook], from the notebook's top,
     * the snackbar being under it.
     */
    fun restoreListening(overNotebook: Boolean = false) {
        val saved = reviewReturn?.split('|')?.takeIf { it.size == 5 }
        val played = reviewPlayed
        reviewReturn = null
        reviewPlayed = false
        val surah = saved?.get(1)?.toIntOrNull()
        if (saved == null || surah == null) {
            if (played) {
                starter.cancel()
                QuranAudioController.stop(context)
            }
            return
        }
        if (played) {
            val repeat = decodeQuranRepeat(saved[3].ifEmpty { null })
            QuranAudioController.playAt(context, saved[0], surah, saved[2].toLongOrNull() ?: 0L, repeat?.first, repeat?.second ?: 0, autoPlay = false)
        }
        if (saved[4] != "1") return
        val message = "توقّف استماعك إلى سورة ${surahName(surah)} أثناء المراجعة."
        val resume = {
            QuranAudioController.resume(context)
            followAudio = true
        }
        if (overNotebook) hifzNotice = HifzNotice(message, undo = { resume(); hifzNotice = null }, undoLabel = "تابع")
        else scope.launch {
            val result = snackbar.showSnackbar(message, actionLabel = "تابع", duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) resume()
        }
    }
    /**
     * The review ends. What it played gives way to the listener's own place, paused where it was, or stops when there
     * was none; a recitation the review paused can go on from the snackbar. The page turns back to where the reader
     * was, unless [backToPage] is false because the end opens a verse elsewhere.
     */
    fun endReview(backToPage: Boolean = true) {
        if (hifzSessions.savingAnswer) return
        leaveReviewCard()
        keepReviewDay()
        panel = null
        stackedFix = null
        val back = reviewFromPage
        reviewFromPage = null
        restoreMushafPosition = if (backToPage && back != null) {
            QuranMushafPosition.decode(reviewMushafPosition)?.let { back to it }
        } else null
        reviewMushafPosition = null
        if (backToPage && back != null && back != pager.currentPage) scope.launch {
            autoTurned = back
            pager.scrollToPage(back)
        }
        hifzSessions.close()
        // A review started from the notebook closes back to it, its tab, search, filter and place as they were; one
        // ending on a verse to show ([backToPage] false) goes to that verse.
        val notebookPlace = notebookReturnCode.takeIf { backToPage }
        notebookReturnCode = null
        if (notebookPlace != null) {
            notebookReopenCode = notebookPlace
            panel = "hifz"
        }
    }

    endReviewNow[0] = { back -> endReview(backToPage = back) }
    // The notebook's place is for the one opening after its review: gone once the hub closes or gives way.
    LaunchedEffect(panel) {
        if (panel != "hifz" && panel != "hifz:record") notebookReopenCode = null
    }
    val reviewActions = object : HifzReviewActions by hifzSessions.reviewActions {
        // Seen today; the time comes with [seen], which a test's own «أظهر» leaves out.
        override fun exposed(verses: Set<QuranVerseReference>) { updateLearning { it.exposeToday(verses) } }
        override fun seen(verses: Set<QuranVerseReference>) { updateLearning { it.expose(verses) } }
        override fun tryGrade(point: HifzPoint, grade: HifzGrade, counted: Boolean, outcome: String): Boolean {
            hifzSessions.usePhone()
            return hifzSessions.reviewActions.tryGrade(point, grade, counted, outcome)
        }
        override fun listenBefore(point: HifzPoint) { hifzSessions.usePhone(); hifzSessions.reviewActions.listenBefore(point) }
        override fun listen(point: HifzPoint) { hifzSessions.usePhone(); hifzSessions.reviewActions.listen(point) }
        override fun drill(point: HifzPoint) { hifzSessions.usePhone(); hifzSessions.reviewActions.drill(point) }
        override fun note(point: HifzPoint, key: String) = saveHifz {
            HifzRepository.points.value.firstOrNull { it.id == point.id }?.let { HifzRepository.update(context, it.copy(key = key.trim())) }
        }
        override fun addWords(point: HifzPoint, words: Set<Int>) = saveHifz {
            val current = HifzRepository.points.value.firstOrNull { it.id == point.id } ?: return@saveHifz
            // Beside the words told before: a word slip's words are all its own.
            val had = current.mistakes.same(HifzKind.Word)?.slipWords.orEmpty()
            HifzRepository.update(context, current.told(HifzKind.Word, null, had + words, false, System.currentTimeMillis()))
        }
        override fun delete(point: HifzPoint) {
            // As from its correction over the review: the point simply leaves it, the next card taking its place.
            saveHifz { HifzRepository.delete(context, point.id) }
            reviewState.forgetPoint(point.id)
            leaveReviewCard()
            reviewIds = reviewIds - point.id
        }
        override fun leaveCard() = leaveReviewCard()
        override fun more() = startReview()
        override fun listenable(ids: List<Long>): List<Long> {
            // As the notebook's listening: no point whose recitation would answer a question still waiting.
            val all = HifzRepository.points.value
            return all.listenable(all.filter { it.id in ids }, today, hifzNow, eligibleDueIds).map { it.id }
        }
        override fun returnsToNotebook() = notebookReturnCode != null
        override fun offersCorrection() = true
        // Over the end card, which stays; behind the question it would answer when another one's waits.
        override fun correction(point: HifzPoint) {
            fixGate = point.id.takeIf { spoils(point) != null }
            fixOrder = ""
            stackedFix = point.id
        }
        override fun listenTo(ids: List<Long>) {
            // The checks are done: the review gives way to the reader, whose page follows the recitation, and the
            // listener's own place comes back once it ends.
            val index = catalog ?: return
            val points = HifzRepository.points.value.filter { it.id in ids }
            endReview(backToPage = false)
            playList(hifzListen(index, points))
        }
        override fun dismiss() = endReview()
    }
    /**
     * The one review on [order], the notebook's points as listed, an answer never shown before a question it gives
     * away: a question due now that a card would show, left out of the list by its filters, comes in before that card,
     * as a correction opened from the notebook would ask it first. [lead]: the row tapped, asked first.
     */
    fun startListReview(order: List<Long>, lead: Boolean = false) {
        if (hifzSessions.savingAnswer) return
        notebookReturnCode = pendingNotebookPlace[0]?.encode()
        pendingNotebookPlace[0] = null
        scope.launch {
            hifzSessions.initialize()
            hifzSessions.usePhone()
            if (!hifzSessions.startList(order, lead)) return@launch
            clearTransient()
            panel = "hifzReview"
            keepPlaceForReview()
            if (reviewFromPage == null) reviewFromPage = pager.currentPage
        }
    }
    /**
     * [test]: the card answered now, whose own verses its «أظهر» shows: seen today, with their time written only once
     * its answer is not a right one without help (the coordinator writes it then).
     */
    fun noteReviewExposure(verses: Set<QuranVerseReference>, test: HifzPoint? = null) {
        if (verses.isEmpty()) return
        val own = test?.span?.toSet().orEmpty().intersect(verses)
        // In the review, its state notes what helps the card in view (R0 decided first) and, in a list review, the cards
        // whose answer this shows.
        if (panel == "hifzReview") {
            reviewState.noteExposed(own, reviewActions, test = true)
            reviewState.noteExposed(verses - own, reviewActions)
        } else updateLearning { it.expose(verses) }
    }
    val phoneReviewPlay = rememberUpdatedState<(QuranPlaylist) -> Unit> { reviewPlay(it) }
    val phoneReviewRestore = rememberUpdatedState<() -> Unit> { restoreListening(overNotebook = panel == "hifz") }
    DisposableEffect(hifzSessions, context) {
        val audio = object : HifzSessionAudio {
            override fun play(list: QuranPlaylist) { phoneReviewPlay.value(list) }
            override fun pause() {
                val current = QuranAudioController.state.value
                if (current.playing || current.loading || current.gapAfter != null) QuranAudioController.pause(context)
            }
            override fun restore(place: String?) { phoneReviewRestore.value() }
        }
        hifzSessions.phoneAudio = audio
        onDispose { if (hifzSessions.phoneAudio === audio) hifzSessions.phoneAudio = null }
    }
    LaunchedEffect(learning.exposed, learning.seen, reviewSession) {
        if (panel == "hifzReview") reviewState.syncExposed(learning.onDay(todayEpochDay()).exposed, reviewActions, learning.seen)
        else reviewState.seedExposed(learning.onDay(todayEpochDay()).exposed, learning.seen)
    }
    LaunchedEffect(today, hifzSessions.initialized, hifzSessions.hasSession) {
        if (hifzSessions.initialized) hifzSessions.refresh()
        if (reviewActive && hifzSessions.initialized && !hifzSessions.hasSession) panel = "hifz"
    }
    // A point's own audio heard (its listening, its drill, its cue), not a download request that might never start
    // playing; a recitation going on in the background is no look at a verse.
    LaunchedEffect(playback.playing, playback.surah, playback.ayah, panel, playback.playlist != null) {
        val heard = if (playback.playing && playback.playlist != null) playback.surah?.let { surah -> playback.ayah?.takeIf { it > 0 }?.let { QuranVerseReference(surah, it) } } else null
        if (heard != null) {
            noteReviewExposure(setOf(heard))
        }
    }
    // A page stayed on, in front of the reader with no sheet over it, is read: the page restored as the reader opens, or
    // left in view as a sheet closes, counts only once it has been there a while. In large text, on the same terms,
    // each row counts once it has been in view that long (QuranReflowView).
    val overPage = sizing || tafsir.open || tafsir.pickerPage != 0 || panel != null || stackedFix != null || editingPoint != null
    // Read through a State in the pages' lambda, as the reader's flags are there (D8). Not before the page's verses are
    // known (pageIndex: the book's places, then the text), as the covers wait for them too: rows read meanwhile would be
    // given and never counted on this visit. Keyed on whether they are known, not on which source: the text arriving
    // does not start a page's time again.
    val versesKnown = pageIndex != null
    val readsRows by rememberUpdatedState(!overPage && !reviewMode && pagesReady && inFront && versesKnown)
    LaunchedEffect(pager.settledPage, overPage, reviewMode, pagesReady, versesKnown, inFront, eligibleDueIds, hifzSettings.markers) {
        if (!versesKnown) return@LaunchedEffect
        if (overPage || reviewMode || !pagesReady || !inFront) return@LaunchedEffect
        val number = pager.settledPage + 1
        // Watched here rather than read by the reader, which the pages saying how they are drawn must not recompose.
        snapshotFlow { readsInRows(number) }.collectLatest { inRows ->
            if (inRows) return@collectLatest
            delay(QuranPageSeenMs)
            updateLearning { it.expose(visiblePageVerses(number)) }
        }
    }
    // With the verses hidden, the one opened by its number is shown, once, as it opens.
    LaunchedEffect(selection, reviewMode) {
        val verse = selection
        if (reviewMode && panel == null && verse != null && verse != recovered) updateLearning { it.expose(setOf(verse)) }
    }
    // A comparison is visible even when the same verse remains covered in the background reader.
    // The gate as shown, not as asked for: one whose question is answered meanwhile lifts, and the correction then in view
    // counts as seen.
    val fixGated = fixGate?.takeIf { id -> hifzPoints.firstOrNull { it.id == id }?.let { spoils(it) } != null }
    LaunchedEffect(reviewPoint?.id, reviewRevealed, stackedFix, panel, fixGated) {
        // A fix behind its question shows nothing of its verses yet.
        val fixShown = (stackedFix ?: panel?.removePrefix("hifzFix:")?.toLongOrNull())?.takeIf { it != fixGated }
        val correction = fixShown?.let { id -> hifzPoints.firstOrNull { it.id == id } }
            ?: reviewPoint?.takeIf { reviewRevealed }
        // The answer revealed on the page, its card over it: the page shows what is not covered, and the card the
        // look-alike's words.
        val onPage = reviewOnPage && correction != null && correction.id == reviewPoint?.id && stackedFix == null
        val pageVerses = if (!onPage) emptySet() else reviewPages.flatMap { catalog?.versesOnPage(it).orEmpty() }.map { it.reference }.toSet()
        val visible = buildSet {
            // What the correction shows, in its excerpts and its audio; the review orders its points by the same.
            // What an answer shows off the page counts, a card skipped among it: in a list review that card is then asked
            // as helped, in a review of due points it waits for the next reminder.
            if (mushafQuestion && fixShown == null) {
                correction?.span?.let(::addAll)
            } else {
                correction?.answerVerses()?.forEach { verse ->
                    if (!onPage || correction.asks(verse) || verse in correction.lookAlikes ||
                        (verse in pageVerses && verse !in reviewUpcoming)) add(verse)
                }
            }
            // The question shows the end of the verse before it, unless that is a question still waiting, kept covered.
            reviewPoint?.takeIf { !reviewRevealed && it.verse.ayah > 1 }?.let {
                val previous = QuranVerseReference(it.verse.surah, it.verse.ayah - 1)
                if (previous !in reviewUpcoming) add(previous)
            }
        }
        noteReviewExposure(visible, test = reviewPoint?.takeIf { reviewRevealed && correction?.id == it.id && fixShown == null })
    }
    // The card follows its point in the queue, wherever the review shows.
    LaunchedEffect(panel == "hifzReview", reviewSession, reviewPoint?.id, reviewState.index(reviewQueue)) {
        if (panel == "hifzReview") reviewState.follow(reviewQueue, reviewActions)
    }
    // On the page, each card turns to its point's page, where the verse is already covered: to the verse's first page,
    // where it begins, also when the reader had looked elsewhere or the card before was on the same verse. Not the
    // reader's own choice of page. Asked before the frame is laid out, so that the new card and its page show together:
    // the page left is never seen again with the new card over it.
    val reviewTurnAsked = remember { arrayOfNulls<Any>(1) }
    SideEffect {
        val target = reviewTarget
        if (target == null) {
            reviewTurnAsked[0] = null
            return@SideEffect
        }
        val asked = listOf(reviewSession, reviewPoint?.id, target)
        if (reviewTurnAsked[0] == asked) return@SideEffect
        reviewTurnAsked[0] = asked
        val first = catalog?.pagesForVerse(target.surah, target.ayah)?.firstOrNull() ?: return@SideEffect
        if (pager.currentPage + 1 == first) return@SideEffect
        autoTurned = first - 1
        pager.requestScrollToPage(first - 1)
    }
    // The next question's page read ahead: the review turns to it drawn already, not to a page still being read.
    val reviewNextPage = reviewQueue.getOrNull(reviewIndex + 1)
        ?.verse?.let { catalog?.pagesForVerse(it.surah, it.ayah)?.firstOrNull() }
    LaunchedEffect(reviewOnPage, reviewNextPage) {
        val path = reviewNextPage?.takeIf { reviewOnPage }?.let { pages.getOrNull(it - 1)?.assetPath } ?: return@LaunchedEffect
        if (cachedQuranPageArt(path) != null) return@LaunchedEffect
        try {
            withContext(Dispatchers.IO) { loadQuranPageArt(context, path) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Read again when its page is drawn, which tells of a failure.
        }
    }
    /**
     * The page the pages rest on, or are on their way to: known once the finger is up, from where the fling or the turn
     * heads, rather than at the end of its slow last pixels. Not while a finger drags them, nor in the moment between the
     * finger lifting and the fling starting, when they still lie between two pages.
     */
    var restPage by remember { mutableIntStateOf(pager.settledPage) }
    LaunchedEffect(pager) {
        snapshotFlow {
            when {
                pagesDragged || coverSwiping -> null
                pager.isScrollInProgress -> pager.targetPage
                abs(pager.currentPageOffsetFraction) > 0.01f -> null
                else -> pager.settledPage
            }
        }.filterNotNull().collect { restPage = it }
    }
    // The reader turned from the verse's page to look at another: as soon as the page to rest on is known, the card folds
    // down to its title for that page to be seen whole, and opens again back on the verse's page. The review's own turns
    // never fold it.
    val currentReviewPages by rememberUpdatedState(reviewPages)
    LaunchedEffect(reviewOnPage, reviewSession, panel) {
        if (!reviewOnPage) return@LaunchedEffect
        var last = restPage
        snapshotFlow { restPage }.collect { settled ->
            val pages = currentReviewPages
            if (settled + 1 in pages) reviewState.pageBack()
            else if (settled != last && autoTurned != settled && pages.isNotEmpty()) reviewState.pageAway()
            last = settled
        }
    }
    /**
     * The point whose page the pages have come to rest on since it was asked, or that the reader's finger moved them
     * from. Until then the review rests on the verse's page already, as its card does: the page left behind, in front for
     * the moment the turn takes, is no page the reader looked away to.
     */
    var reviewTurnedFor by remember { mutableStateOf<List<Any?>?>(null) }
    LaunchedEffect(reviewSession, reviewPoint?.id) {
        val asked = listOf(reviewSession, reviewPoint?.id)
        snapshotFlow { restPage + 1 in currentReviewPages || pagesDragged || coverSwiping }.first { it }
        reviewTurnedFor = asked
    }
    /** The page the review on the page rests on: [restPage], or the verse's own page while the review turns to it. */
    val reviewRestPage by rememberUpdatedState(
        if (reviewTarget != null && reviewPages.isNotEmpty() && reviewTurnedFor != listOf(reviewSession, reviewPoint?.id)) {
            reviewPages.first() - 1
        } else restPage,
    )
    /**
     * The review on the page: whether its card rests folded once the reader stands on a page, the verse's or another,
     * as the effect above leaves it. A page swiped in or out rests from the start where it will stay.
     */
    fun cardFoldedOn(number: Int): Boolean {
        val versePage = reviewPages.isEmpty() || number in reviewPages
        return reviewState.foldedOn(versePage)
    }
    /**
     * What comes over the page's foot in the review on the page, as last measured with the card and «عد إلى الموضع» at
     * rest: on the verse's page or away from it, the card open or folded, and open on the verse's page, at its question
     * or at its answer. Each page is lifted for the card as it rests over that page, never as it moves while the page is
     * swiped in or out; a new question's page for the card as the question before had it, until this one is measured,
     * never for the answer the card has just left.
     */
    val reviewInsets = remember { mutableStateListOf(0, 0, 0, 0, 0) }
    fun reviewInsetSlot(away: Boolean, folded: Boolean, answered: Boolean) =
        if (!away && !folded && answered) 4 else (if (away) 2 else 0) + (if (folded) 1 else 0)
    fun reviewInset(number: Int): Int {
        val folded = cardFoldedOn(number)
        val known = reviewInsets[reviewInsetSlot(reviewPages.isNotEmpty() && number !in reviewPages, folded, reviewRevealed)]
        // Not measured yet: folded, the card is a strip in the room the page leaves free at its foot.
        return if (known > 0) known else if (folded) 0 else overlayHeightPx + cardAtFootPx
    }
    val currentReviewRevealed by rememberUpdatedState(reviewRevealed)
    LaunchedEffect(reviewOnPage) {
        if (!reviewOnPage) return@LaunchedEffect
        // Another review, another card: nothing measured for the last one holds.
        for (slot in reviewInsets.indices) reviewInsets[slot] = 0
        // Where the card and «عد إلى الموضع» were last sent, the page away or not and the card folded or not, and when.
        var rest: Pair<Boolean, Boolean>? = null
        var movedAt = 0L
        snapshotFlow {
            val pages = currentReviewPages
            Triple(
                pages.isNotEmpty() && reviewRestPage + 1 !in pages,
                reviewState.folded,
                currentReviewRevealed,
            )
        }.collectLatest { (away, folded, answered) ->
            val now = SystemClock.uptimeMillis()
            if (rest != (away to folded)) {
                rest = away to folded
                movedAt = now
            }
            // Once the card and «عد إلى الموضع» have moved to where they rest; then as the card changes there. A question
            // or its answer comes in at once, without moving them: it is measured as soon as it is laid out.
            val wait = movedAt + QuranCardMillis + 80L - now
            if (wait > 0) delay(wait) else withFrameNanos { }
            val slot = reviewInsetSlot(away, folded, answered)
            snapshotFlow { overlayHeightPx + cardAtFootPx }.collect { reviewInsets[slot] = it }
        }
    }
    LaunchedEffect(panel) {
        if (panel != null) tafsir.close()
        // A review closed some other way than its end, as when another panel replaces one brought back with the app:
        // its page to turn back to must not be the next review's.
        if (!reviewActive) {
            reviewFromPage = null
            reviewMushafPosition = null
        }
        // The notebook's note goes with it.
        if (panel != "hifz") hifzNotice = null
    }
    LaunchedEffect(reviewOnPage) {
        // Nothing of the reader's own stays over the page the review uses.
        if (!reviewOnPage) return@LaunchedEffect
        expanded = false
        clearTransient()
    }

    val mushafQuestionCard: @Composable (Boolean) -> Unit = { onPage ->
        if (catalog != null) HifzMushafQuestion(
            state = reviewState, catalog = catalog, queue = reviewQueue, actions = reviewActions, onPage = onPage,
            surahShown = false,
            beforeHidden = !onPage || hifzBeforeHidden(reviewTarget, reviewPages, reviewUpcoming, highlights),
            protectedVerses = reviewUpcoming, moreDue = eligibleDueIds.any { it !in reviewIds },
            canAct = !hifzSessions.savingAnswer, freshAgain = freshAgain, tomorrow = tomorrowLabel,
            maxHeight = (configuration.screenHeightDp * 0.55f).dp,
            sessionFeedback = { HifzSessionFeedback(hifzSessions) },
        )
    }
    val hifzDueAll = eligibleDueIds.size
    /** What the hifz sheets show of the recitation, since they cover the player: a hifz playlist, or anything playing. */
    val hifzAudio: HifzAudio? = playback.playlist.let { list ->
        when {
            // A reciter switch downloading is no start: what plays is shown as it is.
            starter.pendingPacks.isNotEmpty() && starter.switchingTo == null -> media?.summary(starter.pendingPacks).let { d ->
                HifzAudio(
                    if (d?.status == QuranPackStatus.Failed) quranDownloadProblemText(d.problem)
                    else "يبدأ الاستماع بعد تنزيل التلاوة · ${quranPercent(media?.progress(starter.pendingPacks) ?: 0f)}",
                    reciter.shortName, playing = false, waiting = true,
                )
            }
            // A playlist recited to its end has no strip: a drill's replay and «التالي» say it is over, and the
            // listener's own place, paused again, is not the sheets' to show.
            playback.finishedPlaylist != null && !playback.playing -> null
            // Why it stopped, the phone silent above all: its play does nothing until the sound comes back.
            list != null -> HifzAudio(
                title = if (list.items.size > 1) "${list.title} · ${playback.playlistIndex + 1} من ${list.items.size}" else list.title,
                line = stopReason ?: playback.gapAfter?.let { hifzGapLine(list, playback.playlistIndex, it) }
                    ?: listOfNotNull(list.labels.getOrNull(playback.playlistIndex), playback.playlistPass()).joinToString(" · "),
                playing = playback.playing || playback.loading,
                nextRepetitionLabel = when (val step = playback.drillPauseStep()) {
                    is QuranPlaylistStep.Item -> if (list.isPointListening && step.index != playback.playlistIndex) "الموضع التالي" else "التكرار التالي"
                    QuranPlaylistStep.Finished -> if (list.isPointListening) "إنهاء الاستماع" else "إنهاء التدريب"
                    null -> null
                },
            )
            // The listener's own recitation, paused or not, while a service holds it: kept, never stopped from a sheet.
            playback.surah != null && !playback.restored && !playback.notDownloaded -> HifzAudio(
                title = "${surahName(playback.surah ?: 1)} · " + (playback.ayah?.let { "الآية $it" } ?: "التلاوة"),
                line = stopReason ?: reciter.shortName, playing = playback.playing || playback.loading, stoppable = false,
            )
            else -> null
        }
    }
    // Resolve nullable audio before the composition-local content lambda captures it.
    val activeHifzAudio = hifzAudio
    // The review's card and sheet name the verse in their heading: there a drill is one line, what to do now. In its
    // silence, the reader's turn; while it recites, the time it is at, or, alternating with a look-alike, which plays.
    val reviewHifzAudio = hifzAudio?.let { audio -> if (reviewAudio || audio.playing) audio else null }?.let { audio ->
        val list = playback.playlist
        if (list == null || list.title != HifzDrillTitle || audio.waiting) audio
        else audio.copy(
            title = stopReason ?: playback.gapAfter?.let { hifzGapLine(list, playback.playlistIndex, it) }
                ?: if (list.labels.distinct().size > 1) list.labels.getOrNull(playback.playlistIndex).orEmpty()
                else "المرة ${playback.playlistIndex + 1} من ${list.items.size}",
            line = "",
        )
    }
    val hifzAudioControls = remember(context, starter) {
        HifzAudioControls(
            pause = { QuranAudioController.pause(context) },
            resume = { if (!refusedForSilence()) QuranAudioController.resume(context) },
            stop = {
                correctionDrillId = null; correctionDrillDraft = null
                if (starter.pendingPacks.isNotEmpty()) starter.cancelDownload()
                else {
                    QuranAudioController.stop(context)
                    reviewAudio = false
                }
            },
            nextRepetition = { QuranAudioController.skipDrillPause(context) },
        )
    }
    /**
     * «أخطأت فيها مرة أخرى»: the verse counted again, as its mistake told last, and asked at the reminders until it is
     * read right again.
     */
    fun slipAgain(point: HifzPoint, committed: (HifzPoint, HifzPoint) -> Unit) = saveHifz {
        val current = HifzRepository.points.value.firstOrNull { it.id == point.id } ?: return@saveHifz
        val latest = current.latest
        // A forgotten passage is told again as itself, never as its first verse.
        val saved = current.last?.let { HifzRepository.recordPassageWithUndo(context, current.verse, it).saved.first() }
            ?: HifzRepository.record(context, current.verse, latest.kind, latest.other, emptySet(), latest.bothWays)
        scope.launch { committed(current, saved) }
    }
    val hifzScope = QuranReaderScope(
        context = context,
        save = ::saveHifz,
        play = { list, review -> if (review) reviewPlay(list) else playList(list) },
        playBehind = { list ->
            correctionDrillId = null; correctionDrillDraft = null
            playList(list, follow = false)
        },
        playDrill = { point, list, overReview ->
            val request = list.copy(requestId = UUID.randomUUID().toString())
            correctionDrillId = point.id
            correctionDrillDraft = request.encode()
            if (overReview) reviewPlay(request) else playList(request, follow = false)
        },
        completedDrillId = hifzCompletedDrillId(correctionDrillId, correctionDrill, playback, starter.pendingPacks.isNotEmpty()),
        undoRecord = ::undoHifzRecord,
        edit = { point, index -> editingIndex = index; editingPoint = point.id },
        notice = { hifzNotice = it },
        settings = { hifzSettings },
        // A point deleted from the page: its undo said as what it undoes, a bare «تراجع» reading «تُراجِع» here, and
        // left long enough to be found.
        undo = { message, action ->
            scope.launch {
                // Not queued behind a snackbar still up, the record's own with its «إلغاء التسجيل»: this undo is the
                // delete's only way back.
                snackbar.currentSnackbarData?.dismiss()
                if (snackbar.showSnackbar(message, actionLabel = "إلغاء الحذف", duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) action()
            }
        },
        audio = activeHifzAudio,
        audioControls = hifzAudioControls,
        slipAgain = ::slipAgain,
        recordOther = { verse ->
            val home = panel == "hifz"
            stackedFix = null
            // Another mistake, as the reader said: nothing offered from those the verse has.
            panel = "hifzRecord:${verse.surah}:${verse.ayah}:another" + if (home) ":home" else ""
        },
    )

    val playerActions = run {
        object : QuranPlayerActions {
            override fun play() = pressPlay()
            override fun previous() { QuranAudioController.previousVerse(context); followAudio = true }
            override fun next() { QuranAudioController.nextVerse(context); followAudio = true }
            override fun skipBy(deltaMs: Long) = QuranAudioController.skipBy(context, deltaMs)
            // The line held: to that second; the service keeps it inside a passage being repeated.
            override fun seekTo(positionMs: Long) {
                QuranAudioController.seekTo(context, positionMs)
                followAudio = true
            }
            override fun hold(deltaMs: Long?) { holdDelta = deltaMs }
            override fun seekVerse(ayah: Int) {
                // A verse outside a repeated passage ends the repetition rather than restarting its pass;
                // a saved place with no service only moves.
                val before = QuranAudioController.state.value
                val surah = before.surah ?: return
                val leaving = before.repeat?.contains(QuranVerseReference(surah, ayah)) == false
                if (QuranAudioController.serviceRunning) QuranAudioController.seekVerse(context, surah, ayah)
                else {
                    if (leaving) QuranAudioController.cancelRepeat(context)
                    track?.startOf(ayah)?.let { QuranAudioController.seekTo(context, it) }
                }
                if (leaving) offerUndoLeaving(before)
                followAudio = true
            }
            override fun close() = stopPlayback()
            override fun repeat() = onRepeatButton()
            override fun collapse() { expanded = false }
            override fun reciter() { panel = "reciter" }
            override fun listening(change: (com.tunisianprayertimes.quran.audio.QuranListening) -> com.tunisianprayertimes.quran.audio.QuranListening) =
                QuranAudioController.updateListening(context, change)
            override fun sleep(kind: QuranSleep.Kind?, minutes: Int) = setSleep(kind, minutes)
        }
    }

    BackHandler(enabled = selection != null || chosenSurah != null || rangeFrom != null || expanded || found != null || (focusChosen && focus)) {
        when {
            selection != null || chosenSurah != null -> selectionDraft = null
            rangeFrom != null -> { rangeFromDraft = null; rangeToDraft = null }
            expanded -> expanded = false
            found != null -> { foundDraft = null; search.current = -1 }
            focusChosen -> focusChosen = false
        }
    }
    // The review on the page stops with Back, as its sheet does: what was answered shows first, and a second Back leaves.
    BackHandler(enabled = reviewOnPage) {
        if (mushafQuestion) endReview() else reviewState.requestEnd(reviewQueue, reviewActions)
    }
    // A passage being chosen on the mushaf: Back goes back to the four cards of «أخطأت».
    BackHandler(enabled = passageStart != null) { endPassage() }
    // «حجم الخط» closes with Back before anything under it: its bar is drawn over the review's card.
    BackHandler(enabled = sizing, onBack = ::closeTextSizer)

    val exposure = LocalQuranExposure provides { exposed -> noteReviewExposure(exposed) }
    val previousReveal = remember(page.number, textScale) { arrayOfNulls<QuranRevealCard>(1) }
    val revealedVerse = selection?.takeIf { reviewMode && !reviewActive && !tafsir.open && rangeFrom == null && !expanded }
    val revealCard = remember(previousReveal, revealedVerse, reopened) {
        revealedVerse?.let { QuranRevealCard(it, previousReveal[0]?.y) }
    }
    SideEffect { previousReveal[0] = revealCard }
    CompositionLocalProvider(exposure) {
    Box(
        Modifier.fillMaxSize().pointerInput(Unit) {
            // Any touch keeps the screen awake for a while; nothing is consumed here.
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                lastTouch.longValue = System.currentTimeMillis()
            }
        },
    ) {
        // The dock comes with a recitation (see dockLingers). The review on the page has its own audio strip in its card.
        // While a forgotten passage is chosen, its bar takes the dock's place: the page's last lines stay free to tap.
        val showDock = !tafsir.open && !reviewOnPage && passageStart == null &&
            (playback.playing || playback.loading || (hasSession && dockLingers) || starter.pendingPacks.isNotEmpty())
        // Fitted whole, the page has the whole reader: the header, the dock, the app's bar and the cards come over it,
        // and showing or hiding them never moves it. Filling the width, it scrolls, and the header, the dock and the bar
        // take their room from it, for the end of the page to scroll into view above them.
        val headerOverlap = !pageAtWidth && !focus
        // As tall as the dock is drawn: taller with large text.
        val dockHeight = quranDockHeight()
        // A notice in two tiers, with large text, makes the dock taller for a while: what is over the page keeps clear of it.
        val dockDrawnPx = remember { mutableIntStateOf(0) }
        val dockRoomPx: androidx.compose.ui.unit.Density.() -> Int = {
            (if (showDock && !expanded) maxOf(dockHeight.roundToPx(), dockDrawnPx.intValue) else 0) + bottomBar().roundToPx()
        }
        Box(Modifier.fillMaxSize().testTag("quran_reader")) {
            AnimatedVisibility(
                visible = !focus, enter = slideInVertically { -it } + fadeIn(), exit = slideOutVertically { -it } + fadeOut(),
                // Over the page, which is laid out after it; its height kept for when it is hidden.
                modifier = Modifier.zIndex(1f).onSizeChanged { if (it.height > 0) headerHeightPx = it.height },
            ) {
                // A touch on the bar between its buttons stays on the bar: it must not reach the page under it.
                Column(Modifier.pointerInput(Unit) {}) {
                    val stepperOn = found != null && search.visible.getOrNull(search.current)?.hit == found
                    if (stepperOn) QuranSearchHeader(
                        index = search.current, total = search.visible.size, query = search.query,
                        onOpen = ::openResult, onList = { panel = "search" },
                        onClose = { foundDraft = null; search.current = -1 },
                    ) else QuranHeader(
                        title = headerTop?.let { surahName(it.surah).ifEmpty { null } } ?: page.surahNames.firstOrNull() ?: "القرآن الكريم",
                        subtitle = listOfNotNull(
                            quranPageLabel(page.number),
                            headerTop?.let { divisions?.thumnOf(it)?.hizb }?.let { "الحزب $it" },
                        ).joinToString(" · "),
                        // Keep both numbers when the location shares a row with the tools.
                        compactSubtitle = listOfNotNull(
                            quranShortPageLabel(page.number),
                            headerTop?.let { divisions?.thumnOf(it)?.hizb }?.let { "الحزب $it" },
                        ).joinToString(" · "),
                        hifzDue = hifzDueAll,
                        reviewMode = reviewMode,
                        onReviewMode = { setVersesHidden(!reviewMode) },
                        keepAwake = keepAwake,
                        onLocation = { panel = "chapters" },
                        onSearch = { panel = "search" },
                        onKeepAwake = { keepAwake = !keepAwake; prefs.edit().putBoolean("keep_awake", keepAwake).apply() },
                        onNight = { panel = "night" },
                        zoomAvailable = vectorHere,
                        onTextSize = { sizing = true },
                        onFocus = { focusChosen = true },
                        listen = playAction,
                        listenBusy = playback.loading || (starter.pendingPacks.isNotEmpty() && starter.switchingTo == null),
                        listenLabel = quranListenLabel(playAction, sessionVerse, pageStart, surahName),
                        onListen = {
                            if (playAction == QuranPlayAction.Pause && hasSession) {
                                selectionDraft = null
                                expanded = true
                            } else pressPlay()
                        },
                        reciterShortName = reciter.shortName,
                        onReciter = { panel = "reciter" },
                        onDownloads = { if (media?.layout != null) panel = "downloads" },
                        onHints = {
                            prefs.edit().remove("hint_tap_seen").remove("hint_strip_seen").remove("hint_focus_seen").apply()
                            tapHint = true; stripHint = true; focusHint = true
                        },
                        catalogReady = catalog != null,
                        markers = hifzSettings.markers,
                        onHifz = { if (catalog != null) panel = "hifz" },
                        onMarkers = {
                            hifzSettings = hifzSettings.copy(markers = !hifzSettings.markers)
                            HifzSettings.write(context, hifzSettings)
                        },
                    )
                    if (!reviewMode && !reviewActive && !tafsir.open && panel == null) {
                        tafsir.announcementBooks?.let { QuranTafsirAnnouncement(it, prefs) }
                    }
                    if (detailsFailing) {
                        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("تعذّر تجهيز البحث والتلاوة.", Modifier.weight(1f), fontSize = 12.sp, color = TextMuted)
                            TextButton(onClick = onRetry) { Text("أعد المحاولة") }
                        }
                    }
                    Box(Modifier.fillMaxWidth().height(2.dp), contentAlignment = Alignment.BottomCenter) {
                        // Search, recitation and verse selection are still being prepared behind the page.
                        if (!detailsFailing && (catalog == null || highlights == null)) {
                            LinearProgressIndicator(Modifier.fillMaxSize().testTag("quran_preparing"), color = AppAccent, trackColor = AppBorder)
                        }
                    }
                }
            }
            Box(
                Modifier.fillMaxSize().layout { measurable, constraints ->
                    val top = if (pageAtWidth && !focus) headerHeightPx else 0
                    val bottom = if (pageAtWidth) dockRoomPx() else 0
                    val placeable = measurable.measure(constraints.offset(vertical = -(top + bottom)))
                    layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(0, top) }
                },
            ) {
                // Read by the page alone: the card or panel growing must not recompose the whole reader.
                val bottomInset = { if (tafsir.open) tafsir.heightPx else if (expanded) panelHeightPx else overlayHeightPx + cardAtFootPx }
                val topInset = { if (headerOverlap) headerHeightPx else 0 }
                // The most that can come over the page's head and foot: the header, and the app's bar with the dock on
                // it. Fixed, so that the page fitted whole rests clear of them where the view has room, and never moves for
                // them.
                val headRoom = { with(density) { headerHeightPx.takeIf { it > 0 } ?: QuranHeaderHeight.roundToPx() } }
                val footRoom = { with(density) { (bottomBarRoom() + dockHeight).roundToPx() } }
                HorizontalPager(
                    state = pager,
                    modifier = Modifier.fillMaxSize().testTag("quran_pages").pointerInput(Unit) {
                        // Outside the pages' drag, which sees the Final pass after it: through a cover swipe, every
                        // finger is consumed there, so that the pages never take the touch up from where it came down.
                        awaitEachGesture {
                            do {
                                val event = awaitPointerEvent(PointerEventPass.Final)
                                if (coverSwipeHeld[0]) event.changes.forEach { it.consume() }
                            } while (event.changes.any { it.pressed })
                            coverSwipeHeld[0] = false
                        }
                    },
                    key = { pages[it].number },
                    userScrollEnabled = !zoomed,
                    beyondViewportPageCount = 1,
                    flingBehavior = pageFling,
                    overscrollEffect = pageOverscroll,
                ) { index ->
                    val number = pages[index].number
                    // The places as this page is drawn: without its frame, in the frame of its text.
                    val highlights = pageHighlights
                    /** In view, whole or in part: out of it, the page takes its place for the card at once, unseen. */
                    val onScreen by remember(index) { derivedStateOf { pager.layoutInfo.visiblePagesInfo.any { it.index == index } } }
                    val duePoints = readingDuePoints(number)
                    val readingProtected = coveredForReading(number, duePoints)
                    /**
                     * A surah heading's frame opens the surah's card, as a verse opens its own. Otherwise it is paper: through
                     * the review, while a passage is chosen, and in «مراجعة».
                     */
                    val headingsLive = catalog != null && !tafsir.open && !reviewActive && !reviewMode && rangeFrom == null && passageStart == null
                    val selected = buildList {
                        if (tafsir.open && !tafsir.intro && tafsirGate(tafsir.passage).isEmpty()) {
                            tafsir.passage.forEach { v -> addAll(highlights?.rectangles(number, v.surah, v.ayah).orEmpty()) }
                        }
                        selection?.let { addAll(highlights?.rectangles(number, it.surah, it.ayah).orEmpty()) }
                        chosenSurah?.let { s -> highlights?.heading(number, s)?.let(::add) }
                        val from = rangeFrom
                        if (from != null && highlights != null && catalog != null) {
                            val to = rangeTo ?: from
                            val (a, b) = if (to < from) to to from else from to to
                            catalog.versesOnPage(number).filter { it.ayah > 0 && it.reference >= a && it.reference <= b }
                                .forEach { addAll(highlights.rectangles(number, it.surah, it.ayah)) }
                        }
                        scrub?.let { s -> playback.surah?.let { addAll(highlights?.rectangles(number, it, s.ayah).orEmpty()) } }
                        // A forgotten passage being chosen: from its first verse to the last tapped.
                        passageStart?.let { p ->
                            val lastAyah = passageLast ?: p.ayah
                            if (highlights != null && catalog != null) catalog.versesOnPage(number)
                                .filter { it.surah == p.surah && it.ayah in p.ayah..lastAyah }
                                .forEach { addAll(highlights.rectangles(number, it.surah, it.ayah)) }
                        }
                    }
                    val recitedAyah = playback.ayah ?: playback.gapAfter
                    // The player can report playing during a silent gap between verses.
                    val highlightedAyah = playback.ayah?.takeIf {
                        playback.playing && !playback.loading && playback.gapAfter == null
                    }
                    /** The page of the verse the review asks. */
                    val reviewHere = reviewVerse != null && number in reviewPages
                    /**
                     * The verse asked is covered until «أظهر», and again for the drill after «ما زالت تحتاج تدريبًا»: it
                     * is recited from memory, the eraser at hand.
                     */
                    val reviewCovered = !reviewRevealed
                    // The page's numbered verses from the text, or from the book's places until it is read: the covers
                    // are right from the page's first frame (QuranPageVerses).
                    val hidden: List<QuranVerseReference> = when {
                        highlights == null || pageIndex == null -> emptyList()
                        // «أظهر» opens this answer only up to the next question on the page; that question and its
                        // continuation stay covered. Earlier unanswered points keep their own covers too.
                        reviewVerse != null && reviewHere -> {
                            val numbered = pageIndex.numbered(number)
                            val covered = hifzReviewHiddenVerses(numbered, reviewVerse, reviewRevealed, reviewUpcoming)
                            numbered.filter { it in covered }
                        }
                        // The review on the page: the pages before the verse asked, turned back to for what leads to it,
                        // show whole, even in «مراجعة», but for the points still to come.
                        reviewTarget != null && reviewPages.isNotEmpty() && number < reviewPages.first() ->
                            pageIndex.numbered(number).filter { it in reviewUpcoming }
                        // «مراجعة»: every numbered verse on the page is covered, except one opened by its number or a
                        // search, until it covers itself again.
                        reviewMode -> pageIndex.numbered(number).filter { it != readingReveal && (it != selection || it == recovered) }
                        reviewUpcoming.isNotEmpty() -> pageIndex.numbered(number).filter { it in reviewUpcoming }
                        readingProtected.isNotEmpty() -> pageIndex.numbered(number).filter { it in readingProtected }
                        else -> emptyList()
                    }
                    // The verse number stays visible: it ends the verse, at the left end of its last line. Every verse
                    // has its hole, the one shown too, so that covering it again leaves its number.
                    val holes = reviewMode || hidden.isNotEmpty()
                    val numberHoles = remember(holes, highlights, pageIndex, number) {
                        if (!holes || highlights == null || pageIndex == null) emptyMap()
                        else pageIndex.numbered(number).filter { pageIndex.endsOn(number, it) }.mapNotNull { v ->
                            // The vector book's own box of the number, a little paper round it; else where a number
                            // ends its verse's last line.
                            highlights.numberBox(number, v)?.let { b ->
                                val dx = (b.right - b.left) * QuranNumberHoleGrowthX
                                val dy = (b.bottom - b.top) * QuranNumberHoleGrowthY
                                return@mapNotNull v to QuranHighlightRect(b.left - dx, b.top - dy, b.right + dx, b.bottom + dy)
                            }
                            highlights.rectangles(number, v.surah, v.ayah).lastOrNull()?.let { r ->
                                val cy = (r.top + r.bottom) / 2f
                                v to QuranHighlightRect(r.left - 0.0015f, cy - QuranNumberHalfHeight, r.left + 0.059f + 0.0015f, cy + QuranNumberHalfHeight)
                            }
                        }.toMap()
                    }
                    // The verse asked, or at the review's end the one last asked, with the end of the one before it.
                    val kept = reviewTarget ?: reviewLastVerse?.takeIf { reviewOnPage }
                    /** A page the reader turns to from the verse's, the review's card folded for it. */
                    val foldedAway = reviewTarget != null && reviewPages.isNotEmpty() && number !in reviewPages && cardFoldedOn(number)
                    /**
                     * The page shows only a part of itself and scrolls: filling the width, or its words in rows (large
                     * text), whatever the phone's shape.
                     */
                    val scrolls = pageAtWidth || readsInRows(number)
                    val keep = when {
                        // The review on the page: the pages beside the one in front rest already where they will stay,
                        // so that none moves up or down as it is swiped in or out.
                        index != pager.currentPage && !reviewOnPage -> emptyList()
                        // The verse asked, and the end of the one before it, stay above the review's card.
                        kept != null && highlights?.rectangles(number, kept.surah, kept.ayah).isNullOrEmpty() == false -> buildList {
                            highlights?.rectangles(number, kept.surah, kept.ayah - 1)?.lastOrNull()?.let(::add)
                            addAll(highlights?.rectangles(number, kept.surah, kept.ayah).orEmpty())
                        }
                        // Shown whole above the folded card: its last line, should the card reach it, lifts it just clear.
                        // Rows open at their top, and keep nothing there.
                        foldedAway -> if (readsInRows(number)) emptyList() else listOfNotNull(catalog?.versesOnPage(number)?.lastOrNull { it.ayah > 0 }
                            ?.let { v -> highlights?.rectangles(number, v.surah, v.ayah)?.maxByOrNull { it.bottom } })
                        index != pager.currentPage -> emptyList()
                        tafsir.open -> tafsir.verse?.let { v ->
                            if (tafsir.intro) listOfNotNull(highlights?.heading(number, v.surah))
                            else highlights?.rectangles(number, v.surah, v.ayah).orEmpty()
                        }.orEmpty()
                        // Fitted whole, the page never moves for the card about a verse or a passage: the card goes to the
                        // page's head instead (see cardAbout). A page that scrolls brings them into view.
                        revealCard != null -> emptyList() // Placed from the actual screen coordinates below.
                        selection != null -> if (scrolls) selection?.let { highlights?.rectangles(number, it.surah, it.ayah) }.orEmpty() else emptyList()
                        chosenSurah != null -> if (scrolls) listOfNotNull(chosenSurah?.let { highlights?.heading(number, it) }) else emptyList()
                        rangeFrom != null -> if (scrolls) selected else emptyList()
                        passageStart != null -> emptyList()
                        expanded -> highlights?.rectangles(number, playback.surah, recitedAyah).orEmpty()
                        else -> emptyList()
                    }
                    // A page that scrolls shows only a part of itself: the verse recited while the reader follows it is
                    // scrolled to when it is out of view, as the found verse is once.
                    val reveal = when {
                        index != pager.currentPage || !scrolls || highlights == null -> emptyList()
                        followAudio && playback.playing && !tafsir.open -> highlights.rectangles(number, playback.surah, recitedAyah)
                        // A surah opened from the index or a search: its heading, where it starts down the page.
                        landingSurah?.first == number -> listOfNotNull(landingSurah?.second?.let { highlights.heading(number, it) })
                        else -> emptyList()
                    }
                    QuranPageImage(
                        page = pages[index],
                        active = index == pager.currentPage,
                        settled = index == pager.settledPage,
                        onScreen = onScreen,
                        pagesReady = pagesReady,
                        marks = QuranPageMarks(
                            highlightRects = highlights?.rectangles(number, playback.surah, highlightedAyah).orEmpty(),
                            foundRects = if (highlights != null && found != null) found.verses.flatMap { highlights.rectangles(number, it.surah, it.ayah) } else emptyList(),
                            hiddenRects = highlights?.covers(number, hidden.flatMap { highlights.rectangles(number, it.surah, it.ayah) }).orEmpty(),
                            numberHoles = numberHoles,
                            // The verse asked, covered in the points' colour: the card asks what comes after the verse before
                            // it, and the square after its question stands for this cover.
                            askedRects = if (reviewVerse != null && reviewHere && reviewCovered) {
                                // A passage, all its verses on this page.
                                highlights?.covers(number, reviewPoint?.span.orEmpty().flatMap { highlights.rectangles(number, it.surah, it.ayah) }).orEmpty()
                            } else emptyList(),
                            hifzRects = if (reviewVerse != null && reviewHere) {
                                // Shown, in the points' colour.
                                if (reviewCovered) emptyList() else reviewPoint?.span.orEmpty().flatMap { highlights?.rectangles(number, it.surah, it.ayah).orEmpty() }
                            } else if (reviewActive) {
                                // No other point is marked while the review goes: the ones to come are covered.
                                emptyList()
                            } else if (hifzSettings.markers && highlights != null && pageIndex != null && pointsByVerse.isNotEmpty()) {
                                // Hidden while the verse is recited, found or selected: one tint at a time.
                                val recited = playback.surah?.let { s -> highlightedAyah?.let { QuranVerseReference(s, it) } }
                                // Points still to hold: a held one keeps its checks, not its mark.
                                pageIndex.numbered(number).filter { v ->
                                     v !in readingProtected && pointsByVerse[v]?.any { !it.mastered } == true && v != recited &&
                                        v != selection && found?.verses?.contains(v) != true &&
                                        passageStart?.let { p -> v.surah == p.surah && v.ayah in p.ayah..(passageLast ?: p.ayah) } != true
                                }.flatMap { highlights.rectangles(number, it.surah, it.ayah) }
                            } else emptyList(),
                            selectedRects = selected,
                        ),
                        fillWidth = pageAtWidth,
                        revealCard = revealCard.takeIf { index == pager.currentPage },
                        scrollBehindOverlay = reviewOnPage || sizing || tafsir.open,
                        textScale = textScale,
                        frameless = framelessPages,
                        rowPlaces = vectorPlaces,
                        keepVisible = keep,
                        restAtTop = tafsir.open || (kept != null && !foldedAway),
                        bringIntoView = reveal,
                        // A surah opened again from the index: its heading again, though the list is the same.
                        bringKey = if (landingSurah?.first == number) landingTurn else 0,
                        // The review on the page: the card as it rests over this page, not as it moves through a swipe.
                        bottomInsetPx = if (reviewOnPage) ({ reviewInset(number) }) else bottomInset,
                        // A tap there does nothing: no verse shows as pressed, even for the moment a swipe starts.
                        pressShows = !reviewOnPage,
                        topInsetPx = topInset,
                        headRoomPx = headRoom,
                        footRoomPx = footRoom,
                        onFrame = { if (index == pager.currentPage) pageFrame = it },
                        verseAt = { x, y -> if (catalog != null) highlights?.verseAt(number, x, y) else null },
                        rectsOf = { v -> highlights?.rectangles(number, v.surah, v.ayah).orEmpty() },
                        headingAt = { x, y -> if (headingsLive) highlights?.headingAt(number, x, y) else null },
                        headingRect = { s -> highlights?.heading(number, s) },
                        // The card open is not offered again: the action would close it.
                        headingNames = if (headingsLive) highlights?.headingsOn(number).orEmpty().filter { it != chosenSurah }.associateWith(surahName) else emptyMap(),
                        onTafsirPage = if (tafsir.offered && !tafsir.open && index == pager.currentPage && catalog != null && panel == null &&
                            !reviewMode && !reviewActive && rangeFrom == null && passageStart == null) {
                            { followAudio = false; tafsir.pickerPage = number }
                        } else null,
                        onHeading = { s ->
                            expanded = false
                            surahCountDraft = null
                            selectionDraft = if (chosenSurah == s) null else encodeSurah(s)
                        },
                        // «مراجعة» gives taps and long presses to the eraser, unless a passage is being chosen; so does the
                        // review's cover, until «أظهر».
                        erasing = highlights != null && catalog != null && if (reviewHere) reviewCovered else reviewMode && rangeFrom == null && passageStart == null,
                        lineAt = { x, y -> highlights?.lineAt(number, x, y)?.let { line -> highlights.covers(number, listOf(line)).first() } },
                        versesUnder = { piece ->
                            catalog?.versesOnPage(number).orEmpty().filter { verse ->
                                verse.ayah > 0 && highlights?.rectangles(number, verse.surah, verse.ayah).orEmpty()
                                    .any { r -> piece.left < r.right && piece.right > r.left && piece.top < r.bottom && piece.bottom > r.top }
                            }.map { it.reference }.toSet()
                        },
                        mushafReview = QuranMushafReviewControls(
                            covered = readingProtected,
                            offers = if (index == pager.settledPage && panel == null && !tafsir.open && !sizing &&
                                rangeFrom == null && passageStart == null && stackedFix == null && editingPoint == null) {
                                quranMushafReviewOffers(duePoints, readingProtected)
                            } else emptyList(),
                            reviewing = reviewActive,
                            restore = restoreMushafPosition?.takeIf { it.first == index }?.second,
                            onRestore = { if (restoreMushafPosition?.first == index) restoreMushafPosition = null },
                            onReview = { id, position -> startMushafQuestion(number, id, position) },
                        ),
                        onErased = { exposed ->
                            val covered = exposed intersect readingProtected
                            if (covered.isNotEmpty()) {
                                val visit = readingCovers[number] ?: QuranMushafReadingCovers()
                                val next = visit.keepAfterExposure(duePoints, covered)
                                if (next != visit) readingCovers[number] = next
                            }
                            noteReviewExposure(if (reviewMode || reviewActive) exposed else covered)
                            // «مراجعة»: erasing another verse is reciting on, and the card of the verse opened before goes
                            // with it; no timer, so that «أخطأت» is never a race. Erasing that verse itself keeps it.
                            val opened = selection
                            if (opened != null && exposed.isNotEmpty() && opened !in exposed) selectionDraft = null
                            val point = reviewPoint
                            if (panel == "hifzReview" && point != null && !reviewRevealed && point.span.any { it in exposed }) reviewState.markAssisted(point)
                        },
                        onSwipePages = swipePages,
                        // Large text: the verses whose rows were in view long enough, as read; the answers still
                        // covered never.
                        countsRead = index == pager.currentPage && readsRows,
                        onRead = { verses -> updateLearning { it.expose(verses intersect visiblePageVerses(number)) } },
                        onRows = { rows -> if (rows == null) pagesInRows.remove(number) else pagesInRows[number] = rows },
                        onTap = { verse ->
                            when {
                                // Keep reading in the same book when a different, uncovered verse is tapped.
                                // The new passage still goes through the full memorization check in the panel.
                                tafsir.open -> if (verse != null && verse != tafsir.verse && verse !in readingProtected) {
                                    tafsir.show(verse)
                                } else closeTafsir()
                                // The review on the page chooses nothing, and only «أظهر» shows the answer: a tap meant
                                // for the eraser on the verse's number must not give it away.
                                reviewOnPage -> Unit
                                // «نسيتها مع آيات بعدها»: select its last verse without uncovering any answer.
                                passageStart != null -> if (verse != null) tapPassage(verse)
                                verse == null -> {
                                    // A tap on paper outside the text clears what was shown over the page; with
                                    // nothing shown, it brings the tools back, and the next one hides them again.
                                    // Zoomed in too: the tools the zoom hid come back first.
                                    if (selection == null && chosenSurah == null && rangeFrom == null && !expanded) {
                                        if (zoomHides) { zoomHides = false; focusChosen = false } else focusChosen = !focusChosen
                                    }
                                    selectionDraft = null
                                    if (expanded) expanded = false
                                }
                                // A verse before the start becomes the start, the end staying; any other one is the end.
                                rangeFrom != null -> if (verse < rangeFrom) {
                                    rangeToDraft = encodeVerse(rangeTo ?: rangeFrom)
                                    rangeFromDraft = encodeVerse(verse)
                                } else rangeToDraft = encodeVerse(verse)
                                verse in readingProtected -> {
                                    selectionDraft = null
                                    expanded = false
                                    revealForReading(number, verse)
                                    if (tapHint) hideHint("hint_tap_seen")
                                }
                                else -> {
                                    expanded = false
                                    // «مراجعة»: the verse covered again shows again, rather than its card closing.
                                    if (reviewMode && verse == selection && verse == recovered) {
                                        recoveredDraft = null
                                        reopened++
                                        // Seen again, now: a fresh question about it waits from this look.
                                        if (panel == null) updateLearning { it.expose(setOf(verse)) }
                                    } else selectionDraft = if (selection == verse) null else encodeVerse(verse)
                                    if (tapHint) hideHint("hint_tap_seen")
                                }
                            }
                        },
                        onZoomChanged = { if (index == pager.currentPage) zoomed = it },
                        onSettled = { if (index == pager.currentPage) onPageSettled() },
                    )
                }
                // A review brought back before the verses' places are read again, or «مراجعة» on when the tab opens: the
                // page waits under a plain cover rather than show the verses to recite. The covers need the page's
                // verses (the book's places, or the text); a review needs the text itself.
                if ((reviewActive && !hifzSessions.initialized) || ((reviewActive || reviewMode || readingCoverTimes.isNotEmpty() || (eligibleDueIds.isNotEmpty() && panel == null)) &&
                        !detailsFailing && (pageIndex == null || highlights == null || (reviewActive && catalog == null)))) Box(
                    Modifier.matchParentSize().background(AppBackground).pointerInput(Unit) { awaitEachGesture { awaitFirstDown() } },
                    contentAlignment = Alignment.Center,
                ) {
                    // Counted by the opening's trace: a page under this cover is a page not shown.
                    DisposableEffect(Unit) {
                        QuranOpenTrace.mark("waiting cover over page ${page.number}")
                        onDispose { QuranOpenTrace.mark("waiting cover lifted") }
                    }
                    if (!detailsFailing) CircularProgressIndicator(color = AppAccent)
                }
                if (media != null && !pagesReady && media.pages != null) QuranPagesEmptyState(
                    media,
                    onDownload = { media.fetch(listOfNotNull(media.pages), allowMetered = true) },
                    onUseMobileData = { media.source?.confirmMobileData(listOfNotNull(media.pages), mobileData) },
                    onCancel = { media.cancelPageDownload(prefs) },
                    modifier = Modifier.align(Alignment.Center),
                )
                Column(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                        // Snackbars and the hold bubble stay above the expanded player, which covers the bottom.
                        .padding(bottom = if (expanded) with(density) { panelHeightPx.toDp() } else 0.dp)
                        .onSizeChanged { overlayHeightPx = it.height }
                        // Fitted whole, the page goes on under the dock and the bar: what comes over its foot stays above
                        // them, and their height counts in what covers the page.
                        .layout { measurable, constraints ->
                            val pad = if (pageAtWidth) 0 else dockRoomPx()
                            val placeable = measurable.measure(constraints.offset(vertical = -pad))
                            layout(placeable.width, placeable.height + pad) { placeable.place(0, 0) }
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val bubble = scrub?.let { "الآية ${it.ayah} · ${ltr(quranClock(it.positionMs))}" }
                        ?: holdDelta?.let { delta -> "${quranSignedClock(delta)}" + ((track?.ayahAt(QuranAudioController.state.value.positionMs) ?: playback.ayah)?.let { " · الآية $it" } ?: "") }
                    if (bubble != null) QuranBubble(bubble)
                    val pillVisible = !tafsir.open && tafsir.pickerPage == 0 && playback.playing && sessionVerse != null && !sessionOnPage && scrub == null && selection == null && chosenSurah == null && rangeFrom == null &&
                        passageStart == null &&
                        !expanded && !reviewOnPage
                    AnimatedVisibility(pillVisible) {
                        OutlinedButton(
                            onClick = {
                                followAudio = true
                                val target = sessionVerse?.let { catalog?.pagesForVerse(it.surah, it.ayah)?.firstOrNull() }
                                if (target != null) scope.launch { autoTurned = target - 1; pager.animateScrollToPage(target - 1) }
                            },
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, AppAccent),
                            modifier = Modifier.padding(bottom = 12.dp).testTag("quran_return_pill"),
                        ) {
                            Icon(painterResource(R.drawable.ic_quran_locate), null, Modifier.size(18.dp), tint = AppAccent)
                            Spacer(Modifier.width(8.dp))
                            Text("عد إلى الآية المتلوّة", color = AppAccent, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    when {
                        sizing -> QuranTextSizeBar(
                            value = textScale,
                            onPreview = { textScaleChosen = quranSliderTextScale(it) },
                            onCommit = ::saveTextScale, onChoose = ::chooseTextScale,
                            onDone = ::closeTextSizer,
                        )
                        // «نسيتها مع آيات بعدها»: the passage's last verse is tapped on the page above this bar.
                        passageStart != null -> passageStart?.let { p ->
                            val last = passageLast
                            QuranPassageBar(
                                title = if (last == null) "اضغط على آخر آية نسيتها" else hifzVersesLabel(last - p.ayah + 1),
                                line = passageNoteDraft ?: if (last == null) "تبدأ من ${quranAyah(p.ayah)}" else "من الآية ${p.ayah} إلى $last",
                                note = passageNoteDraft != null,
                                canContinue = last != null,
                                onContinue = ::continuePassage,
                                onCancel = { endPassage() },
                            )
                        }
                        reviewOnPage -> QuranReviewOnPage(
                            // Looked away from the point's page: one tap back to it. Said with the card's fold, from the
                            // page the review rests on (reviewRestPage), as soon as the finger lifts, not halfway through.
                            away = reviewPages.isNotEmpty() && reviewRestPage + 1 !in reviewPages,
                            onBack = {
                                reviewPages.firstOrNull()?.let { first ->
                                    scope.launch { autoTurned = first - 1; pager.animateScrollToPage(first - 1) }
                                }
                            },
                            folded = !mushafQuestion && reviewState.folded,
                        ) {
                            if (mushafQuestion) mushafQuestionCard(true) else HifzReviewCard(
                                state = reviewState, catalog = catalog, queue = reviewQueue,
                                audio = reviewHifzAudio, audioControls = hifzAudioControls,
                                due = eligibleDueIds, nextCheckIn = reviewNextCheckIn,
                                actions = reviewActions, freshAgain = freshAgain, day = reviewDayAnswers, nextFresh = reviewNextFresh,
                                tomorrow = tomorrowLabel, nextCheckLabel = nextCheckLabel, nextFor = reviewNextFor,
                                // About half the screen at most: the verse asked and what leads to it keep the rest.
                                maxHeight = (configuration.screenHeightDp * 0.55f).dp,
                                // The end of the verse before, when the page cannot show it: on the page before, for a verse
                                // that opens its page, or covered as a point still to come.
                                beforeHidden = hifzBeforeHidden(reviewTarget, reviewPages, reviewUpcoming, highlights),
                                // As «عد إلى الموضع» above: paged away, the question names its surah.
                                pointInView = reviewPages.isEmpty() || reviewRestPage + 1 in reviewPages,
                                // The question names its surah when the page heading is cropped or may be off-screen.
                                pageNamesSurah = (reviewPages.isEmpty() || reviewRestPage + 1 in reviewPages) &&
                                    !framelessPages && !zoomed && !readsInRows(reviewRestPage + 1),
                                protectedVerses = reviewUpcoming,
                                sessionFeedback = { HifzSessionFeedback(hifzSessions) },
                            )
                        }
                        // The passage's card and the verse or surah card, below, take this place.
                        rangeFrom != null -> Unit
                        tafsir.open || ((selection != null || chosenSurah != null) && !expanded) -> Unit
                        // «مراجعة» gives the tap to the eraser.
                        pagesReady && tapHint && catalog != null && !expanded && !reviewMode && coveredForReading(page.number).isEmpty() ->
                            QuranHint("المس الآية لعرض خياراتها.") { hideHint("hint_tap_seen") }
                        stripHint && hasSession && showDock && !expanded -> QuranHint("اسحب شريط التلاوة لاختيار آية.") { hideHint("hint_strip_seen") }
                        // One message at a time: the hint waits for the snackbar, as after a mistake is saved.
                        focusChosen && focus && focusHint && snackbar.currentSnackbarData == null ->
                            QuranHint("اضغط على هامش الصفحة أو زر الرجوع لإظهار الأدوات.") { hideHint("hint_focus_seen") }
                    }
                    SnackbarHost(snackbar) { data ->
                        val extra = data.visuals as? QuranSnackbar
                        Snackbar(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            actionOnNewLine = extra?.secondLabel != null || quranSnackbarActionBelow(data.visuals.actionLabel, data.visuals.message),
                            action = {
                                Row {
                                    extra?.secondLabel?.let { label ->
                                        TextButton(onClick = { extra.onSecond(); if (extra.dismissOnSecond) data.dismiss() }) { Text(label, color = GoldLight) }
                                    }
                                    data.visuals.actionLabel?.let { label ->
                                        TextButton(onClick = data::performAction) { Text(label, color = GoldLight) }
                                    }
                                }
                            },
                        ) { Text(data.visuals.message) }
                    }
                }
                // The cards about a verse or a passage: at the page's foot, or at its head where at the foot they would hide
                // more of what they are about. Fitted whole, the page never moves for them; filling the width, it scrolls
                // what they are about into view above them.
                // The places as the page is drawn (without its frame, in the frame of its text).
                val shownHighlights = pageHighlights
                val cardAbout = remember(selection, chosenSurah, rangeFrom, rangeTo, page.number, shownHighlights, catalog, pageAtWidth) {
                    val from = rangeFrom
                    val highlights = shownHighlights
                    when {
                        pageAtWidth || highlights == null -> emptyList()
                        from != null -> {
                            val to = rangeTo ?: from
                            val (a, b) = if (to < from) to to from else from to to
                            catalog?.versesOnPage(page.number).orEmpty().filter { it.ayah > 0 && it.reference >= a && it.reference <= b }
                                .flatMap { highlights.rectangles(page.number, it.surah, it.ayah) }
                        }
                        selection != null -> selection?.let { highlights.rectangles(page.number, it.surah, it.ayah) }.orEmpty()
                        chosenSurah != null -> listOfNotNull(chosenSurah?.let { highlights.heading(page.number, it) })
                        else -> emptyList()
                    }
                }
                Column(
                    Modifier.fillMaxWidth().layout { measurable, constraints ->
                        val head = if (headerOverlap) headerHeightPx else 0
                        val foot = overlayHeightPx + if (expanded) panelHeightPx else 0
                        val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = (constraints.maxHeight - head - foot).coerceAtLeast(0)))
                        val atFoot = constraints.maxHeight - foot - placeable.height
                        val onHead = revealCard == null && placeable.height > 0 &&
                            quranCardOnHead(pageFrame, cardAbout, head = (head + placeable.height).toFloat(), foot = atFoot.toFloat(), margin = 8.dp.toPx())
                        // The renderer knows the verse's position after zoom, pan or reflow. Give it
                        // the measured card and bars in the same viewport before showing the card.
                        revealCard?.room = QuranCardRoom(head, constraints.maxHeight - foot, placeable.height, 8.dp.roundToPx())
                        val y = if (revealCard != null) revealCard.y else if (onHead) head else atFoot
                        // Keep the list's end padding stable while switching verses. Removing it for
                        // a card above the verse would pull the last rows down during the next tap.
                        val atFootHeight = if (y == atFoot || revealCard != null && readsInRows(page.number)) placeable.height else 0
                        if (cardAtFootPx != atFootHeight) cardAtFootPx = atFootHeight
                        layout(constraints.maxWidth, constraints.maxHeight) { if (y != null) placeable.place(0, y) }
                    },
                ) {
                    if (rangeFrom != null) QuranRangeCard(
                        title = quranRangeTitle(surahName, (rangeTo?.let { if (it < rangeFrom) it else rangeFrom } ?: rangeFrom), rangeTo?.let { if (it < rangeFrom) rangeFrom else it }),
                        endChosen = rangeTo != null,
                        times = rangeTimes.takeIf { it > 0 },
                        onTimes = { rangeTimes = it ?: 0 },
                        onToPageEnd = {
                            val last = catalog?.versesOnPage(page.number)?.lastOrNull { it.ayah > 0 && it.surah == rangeFrom.surah }
                            if (last != null) rangeToDraft = encodeVerse(last.reference)
                        },
                        onToSurahEnd = {
                            catalog?.surahs?.getOrNull(rangeFrom.surah - 1)?.verseCount?.let { rangeToDraft = encodeVerse(QuranVerseReference(rangeFrom.surah, it)) }
                        },
                        onTyped = {
                            // Its ends in order, as the card says them, and the count chosen on the card.
                            val to = rangeTo ?: rangeFrom
                            val (a, b) = if (to < rangeFrom) to to rangeFrom else rangeFrom to to
                            typedRangeDraft = "${a.surah}:${a.ayah}:${b.surah}:${b.ayah}:$rangeTimes"
                            rangeFromDraft = null; rangeToDraft = null
                            panel = "typedRange"
                        },
                        onStart = ::startRange,
                        onCancel = { rangeFromDraft = null; rangeToDraft = null },
                    )
                    // Built as soon as the reader can select a verse, and kept with the last verse while none is:
                    // choosing a verse then only places the card, without building it in the frame of the tap.
                    if (selection != null) lastCardVerse[0] = selection
                    val cardVerse = selection ?: lastCardVerse[0] ?: QuranVerseReference(1, 1).takeIf { catalog != null }
                    // Built anew when a verse covered again is opened again, so that its countdown starts over.
                    if (cardVerse != null) QuranCardSlot(shown = !tafsir.open && selection != null && rangeFrom == null && !expanded, slide = revealCard == null) { key(reopened) {
                        QuranVerseCard(
                            hidesAfterMs = if (reviewMode && selection != null && selection != recovered) {
                                hosaryMs(cardVerse).coerceAtLeast(QuranReviewMinMs)
                            } else null,
                            review = reviewMode,
                            // A label, as the tab names verses everywhere: «الملك · الآية 2».
                            title = "${surahName(cardVerse.surah)} · الآية ${cardVerse.ayah}",
                            hasPoint = cardVerse in pointsByVerse,
                            onNotebook = {
                                // The point asked first, when a verse has several; one still waiting for its question is
                                // asked at once.
                                val points = pointsByVerse[cardVerse].orEmpty()
                                val waiting = points.firstOrNull { it.id in eligibleDueIds }
                                val shown = waiting ?: points.firstOrNull { it.isDue(today, hifzNow) } ?: points.firstOrNull()
                                if (shown != null) {
                                    selectionDraft = null
                                    // Its own question waiting: asked now. Another one its correction would answer (a
                                    // look-alike's, the verse after a skip or a forgotten opening): the fix, behind it.
                                    val due = spoils(shown)
                                    when {
                                        due == null -> openFix(shown)
                                        due.id == shown.id -> startReview(first = shown)
                                        else -> showFix(shown, stacked = false)
                                    }
                                }
                            },
                            onListen = {
                                val current = QuranAudioController.state.value
                                if (current.surah != null && !current.restored && QuranAudioController.serviceRunning) {
                                    // Leaving a repetition or a drill: the service's seek drops it and plays on from the
                                    // verse, as the player's list of verses does; «تراجع» brings it back. A drill is not
                                    // cancelled first, which would take the listener back to their place, paused.
                                    val leaving = current.repeat?.contains(cardVerse) == false
                                    if (leaving && current.playlist == null) QuranAudioController.cancelRepeat(context)
                                    starter.start(current.reciterId, cardVerse.surah..cardVerse.surah) {
                                        // A drill is left only now, the verse's pack there: «تراجع» brings back the item it was on.
                                        val before = QuranAudioController.state.value
                                        QuranAudioController.seekVerse(context, cardVerse.surah, cardVerse.ayah)
                                        if (!current.playing) QuranAudioController.resume(context)
                                        if (before.playlist != null && before.repeat?.contains(cardVerse) == false) offerUndoLeaving(before)
                                        // The page follows once the verse plays, not while its pack downloads.
                                        followAudio = true
                                    }
                                    if (leaving && current.playlist == null) offerUndoLeaving(current)
                                    selectionDraft = null
                                } else startFrom(cardVerse)
                            },
                            onRepeat = { beginRange(cardVerse) },
                            // «أخطأت» records a slip, also on a verse in the notebook: told to its one point, the record
                            // sheet opening on the mistake told last.
                            onPoint = { panel = "hifzRecord:${cardVerse.surah}:${cardVerse.ayah}" },
                            onCopy = { copyOrShare(cardVerse, share = false) },
                            onShare = { copyOrShare(cardVerse, share = true) },
                            onTafsir = if (tafsir.offered && !reviewActive) ({ openTafsir(cardVerse) }) else null,
                            onDismiss = { selectionDraft = null },
                        )
                    } }
                    // A surah heading's card, built ahead and kept as the verse card is.
                    if (chosenSurah != null) lastCardSurah[0] = chosenSurah
                    val cardSurah = chosenSurah ?: lastCardSurah[0] ?: 1.takeIf { catalog != null }
                    if (cardSurah != null) QuranCardSlot(shown = !tafsir.open && chosenSurah != null && rangeFrom == null && !expanded) {
                        QuranSurahCard(
                            surahName = surahName(cardSurah),
                            count = surahCountDraft,
                            onListen = { startSurahFromHeading(cardSurah, null) },
                            // The count kept for «سورة … كلها», as the chooser offers it; none kept, «بلا توقّف».
                            onRepeat = { surahCountDraft = listening.surahTimes.takeIf { it != 1 } ?: 0 },
                            onCount = { surahCountDraft = it },
                            onStart = { startSurahFromHeading(cardSurah, surahCountDraft ?: 0) },
                            onTafsirIntro = if (!reviewMode && !reviewActive && tafsir.hasIntro(cardSurah)) {
                                { openTafsir(QuranVerseReference(cardSurah, 1), intro = true) }
                            } else null,
                            introDownloadSize = tafsirDownloadSize("ashur"),
                            onDismiss = { selectionDraft = null },
                        )
                    }
                }
            }
            if (showDock && !expanded) {
                val pending = starter.pendingPacks
                val download = media?.takeIf { pending.isNotEmpty() }?.summary(pending)
                // A reciter switch downloading keeps the dock's controls: the voice heard goes on. Only what needs the
                // listener (a failure, mobile data) takes the dock's place.
                val switching = starter.switchingTo?.let { QuranAudioController.reciter(it).shortName }
                val asking = download?.status.let { it == QuranPackStatus.Failed || it == QuranPackStatus.WaitingForWifi || it == QuranPackStatus.NeedsConfirmation }
                // During a switch only its own download gives way to the controls: an error or a surah missing for the
                // voice heard is still said.
                val notice = if (switching != null && !asking) quranDockNotice(playback, media, emptyList(), null, reciter.shortName, surahName)
                    else quranDockNotice(playback, media, pending, download, reciter.shortName, surahName, switchingTo = switching)
                QuranDock(
                    playback = playback,
                    track = track,
                    text = sleepMinute.let { quranDockText(playback, listening, playAction, selection, pageStart, sessionOnPage, reciter.name, reciter.shortName, surahName, catalog) }
                        .let { text ->
                            // The reader's turn in a pause stays first; otherwise the download, with «إلغاء».
                            if (switching == null || asking || playback.gapAfter != null) text
                            else text.copy(subtitle = "يُنزَّل صوت $switching · ${quranPercent(media?.progress(pending) ?: 0f)}", link = "إلغاء", announce = false)
                        },
                    notice = notice,
                    playAction = playAction,
                    session = hasSession,
                    reciterShortName = reciter.shortName,
                    onPlay = ::pressPlay,
                    onLink = {
                        // The same order as the dock's text: a switch downloading, a place elsewhere, a playlist just ended.
                        val ended = playback.finishedPlaylist?.takeIf { !playback.playing }
                        val endedRepeat = playback.finishedRepeat?.takeIf { !playback.playing }
                        when {
                            switching != null && playback.gapAfter == null -> dropSwitch()
                            playAction is QuranPlayAction.PlayFrom -> if (hasSession) resumeSession() else Unit
                            ended != null -> playList(ended)
                            // «أعِدها»: the same passes again, from the start of the first.
                            endedRepeat != null -> starter.start(playback.reciterId, endedRepeat.from.surah..endedRepeat.to.surah) {
                                QuranAudioController.repeat(context, endedRepeat)
                                followAudio = true
                            }
                            playAction == QuranPlayAction.Resume -> pageStart?.let(::startFrom)
                            else -> Unit
                        }
                    },
                    onExpand = { if (hasSession) { expanded = true; selectionDraft = null } },
                    onClose = ::stopPlayback,
                    onPrevious = { QuranAudioController.previousVerse(context); followAudio = true },
                    onNext = { QuranAudioController.nextVerse(context); followAudio = true },
                    onSkipBy = { QuranAudioController.skipBy(context, it) },
                    onHold = { holdDelta = it },
                    repeatLabel = repeatShort,
                    onRepeat = ::onRepeatButton,
                    onReciter = { panel = "reciter" },
                    onNoticePrimary = {
                        when {
                            download?.status == QuranPackStatus.WaitingForWifi || download?.status == QuranPackStatus.NeedsConfirmation ->
                                media?.let { current ->
                                    // A confirmation only approves packs waiting for that displayed action.
                                    val waiting = pending.filter { current.state(it).status == download.status }
                                    current.source?.confirmMobileData(waiting, mobileData)
                                }
                            download?.status == QuranPackStatus.Failed -> media?.fetch(pending, allowMetered = true)
                            else -> resumeSession()
                        }
                    },
                    onNoticeSecondary = {
                        if (download?.status == QuranPackStatus.WaitingForWifi || download?.status == QuranPackStatus.NeedsConfirmation) starter.cancel()
                        else starter.cancelDownload()
                    },
                    onScrub = { scrub = it; if (it != null && stripHint) hideHint("hint_strip_seen") },
                    onScrubEnd = { target ->
                        QuranAudioController.seekTo(context, target.positionMs)
                        followAudio = true
                    },
                    onHeld = { dockHeld = it },
                    // Over the page's foot, on the app's bar while it shows.
                    modifier = Modifier.align(Alignment.BottomCenter).offset { IntOffset(0, -bottomBar().roundToPx()) }
                        .onSizeChanged { dockDrawnPx.intValue = it.height },
                )
            }
        }
        val tafsirVerse = tafsir.verse
        if (tafsirVerse != null && tafsir.offered && catalog != null && !reviewActive && panel == null) {
            QuranTafsirPanel(
                repository = tafsir.repository,
                verse = tafsirVerse,
                surahName = surahName,
                verseText = { reference -> catalog.verse(reference)?.mushafText },
                onVerseChange = ::stepTafsir,
                onDismiss = ::closeTafsir,
                modifier = Modifier.align(Alignment.BottomCenter).onSizeChanged { tafsir.heightPx = it.height },
                intro = tafsir.intro,
                forceFull = pageFillsWidth || touchExploration || configuration.fontScale > 1.3f,
                isProtected = { tafsirGate(it).isNotEmpty() },
                onReadAnyway = { verses ->
                    tafsirReadIds = (tafsirRead + tafsirGate(verses).map { it.id }).toList()
                    tafsirReadDay = today
                    updateLearning { it.expose(verses) }
                },
                onReview = { verses -> tafsirGate(verses).firstOrNull()?.let { startReview(first = it) } },
                onPassageShown = { verses ->
                    if (tafsir.open && inFront && tafsirGate(verses).isEmpty()) {
                        updateLearning { it.expose(verses) }
                    }
                },
                onTouch = { lastTouch.longValue = System.currentTimeMillis() },
                packRevision = tafsirPacks,
                onRequestBook = { book -> tafsir.requestBook(book.id) },
                bookDownloadSize = { book -> tafsirDownloadSize(book.id) },
                downloadAction = { book, started, cancelled ->
                    val pack = media?.tafsir(book.id)
                    if (media == null) CircularProgressIndicator()
                    else if (pack == null) Text("تعذّر العثور على ملف تنزيل هذا الكتاب.", style = MaterialTheme.typography.bodyMedium)
                    else QuranTafsirDownloadCard(
                        media, pack, onUseMobileData = { media.source?.confirmMobileData(listOf(pack), mobileData) },
                        allowRemoval = media.state(pack).available,
                        onDownloadStarted = started, onDownloadCancelled = cancelled,
                    )
                },
                offPageText = { reference -> catalog.mushafTextOutsidePage(reference, page.number) },
                onPassageHighlight = { verses -> tafsir.passage = verses },
            )
        }
        AnimatedVisibility(
            visible = expanded && hasSession,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it }, exit = slideOutVertically { it },
        ) {
            val surah = playback.surah ?: 1
            QuranExpandedPlayer(
                playback = playback,
                listening = listening,
                track = track,
                surahName = surahName(surah),
                verseCount = catalog?.surahs?.getOrNull(surah - 1)?.verseCount,
                pageLabel = sessionVerse?.let { catalog?.pagesForVerse(it.surah, it.ayah)?.firstOrNull() }?.let(::quranPageLabel).orEmpty(),
                reciterShortName = reciter.shortName,
                playAction = playAction,
                actions = playerActions,
                repeatLine = repeatLine,
                repeatLabel = repeatShort,
                showPassage = repeatChoice == QuranRepeatScope.Passage,
                modifier = Modifier.onSizeChanged { panelHeightPx = it.height },
            )
        }
    }
    }

    // Compose the page and its sheets in separate lambdas to keep D8's register use down.
    CompositionLocalProvider(exposure) {
    if (tafsir.pickerPage > 0 && catalog != null && tafsir.offered && !reviewMode && !reviewActive && panel == null) {
        QuranTafsirVersePicker(
            verses = catalog.versesOnPage(tafsir.pickerPage).map { it.reference }.filter { it.ayah > 0 || it.surah == 1 },
            surahName = surahName,
            onPick = { openTafsir(it) },
            onDismiss = { tafsir.pickerPage = 0 },
        )
    }
    val currentPanel = panel
    when {
        currentPanel == null -> Unit
        currentPanel == "chapters" -> if (catalog != null) QuranIndexSheet(
            catalog = catalog,
            divisions = divisions,
            library = library,
            libraryRevision = libraryRevision,
            currentPage = page.number,
            lastListened = playback.surah?.let { s -> "${surahName(s)} · ${playback.ayah?.takeIf { it > 0 }?.let { "الآية $it" } ?: "البداية"} · ${reciter.shortName}" },
            listeningNow = playback.playing,
            missingSurahs = remember(media?.states, playback.reciterId) {
                val layout = media?.layout ?: return@remember emptySet<Int>()
                layout.audioPacks(playback.reciterId).filterNot { media.state(it).available }.flatMap { it.surahs?.toList().orEmpty() }.toSet()
            },
            actions = object : QuranIndexActions {
                override fun openPage(scanPage: Int) = goToPage(scanPage)
                override fun openSurah(surah: Int, scanPage: Int) = openSurahPage(surah, scanPage)
                override fun openVerse(verse: QuranVerseReference, play: Boolean) {
                    showVerse(verse)
                    if (play) startFrom(verse)
                }
                override fun playSurah(surah: Int) {
                    catalog.surahs.getOrNull(surah - 1)?.let { goToPage(it.page) }
                    startSurah(surah)
                }
                override fun resumeListening() { panel = null; resumeSession() }
                override fun search() { panel = "search" }
                override fun dismiss() { panel = null }
            },
        )
        currentPanel == "search" -> if (catalog != null) QuranSearchSheet(
            catalog = catalog, divisions = divisions, search = search, recents = recentSearches,
            onClearRecents = { recentSearches = emptyList(); writeRecentSearches(prefs, emptyList()) },
            onDismiss = { panel = null }, onResult = ::openResult,
            onPlayResult = { position ->
                search.visible.getOrNull(position)?.verses?.firstOrNull()?.let { verse ->
                    openResult(position)
                    startFrom(verse)
                }
            },
            onLocation = { target, play ->
                recentSearches = recentSearches.withRecentSearch(search.query).also { writeRecentSearches(prefs, it) }
                when (target) {
                    is QuranGoTo.Page -> goToPage((target.printed - 1).coerceAtLeast(1))
                    is QuranGoTo.Surah -> {
                        openSurahPage(target.number, catalog.surahs[target.number - 1].page)
                        if (play) startFrom(QuranVerseReference(target.number, 1))
                    }
                    is QuranGoTo.Hizb -> divisions?.hizbStart(target.number)?.let { start ->
                        showVerse(start.start)
                        if (play) startFrom(start.start)
                    }
                    is QuranGoTo.Verse -> {
                        showVerse(target.verse)
                        if (play) startFrom(target.verse)
                    }
                }
            },
        )
        currentPanel == "reciter" -> QuranReciterSheet(
            selected = playback.reciterId,
            media = media,
            // While listening, each voice says whether it has the surah heard now.
            surah = playback.surah?.takeIf { QuranAudioController.serviceRunning && !playback.restored && playback.playlist == null },
            surahName = surahName,
            switchingTo = starter.switchingTo,
            onSelect = ::chooseReciter,
            onManage = { panel = "downloads" },
            onDismiss = { panel = null },
        )
        currentPanel == "downloads" -> if (media != null) QuranDownloadsSheet(
            media = media, mobileData = mobileData,
            onCancelPages = { media.cancelPageDownload(prefs) },
            onDeleted = ::clearPendingRecitationDownload,
            onCancelled = ::clearPendingRecitationDownload,
            onDismiss = { panel = null },
        )
        currentPanel == "night" -> QuranNightDialog(
            enabled = nightOn, level = nightLevel,
            onEnabled = { nightOn = it; prefs.edit().putBoolean("night_on", it).apply() },
            onLevel = { nightLevel = it; prefs.edit().putFloat("night_level", it).apply() },
            onDismiss = { panel = null },
        )
        currentPanel.startsWith("hifzRecord:") -> {
            // The verse, then what opened it: from the notebook («:typed» when the reader typed the verse there), closing
            // goes back there; «:another», another mistake of a verse in the notebook, nothing offered.
            val fields = currentPanel.removePrefix("hifzRecord:").split(':')
            val parts = fields.take(2).mapNotNull { it.toIntOrNull() }
            val flags = fields.drop(2).toSet()
            val home = "typed" in flags || "home" in flags
            // «:last=N»: back from the mushaf with a forgotten passage's last verse.
            val passageLastShown = flags.firstOrNull { it.startsWith("last=") }?.removePrefix("last=")?.toIntOrNull()
            val recordVerse = parts.takeIf { it.size == 2 }?.let { QuranVerseReference(it[0], it[1]) }
            // A passage is tapped on the mushaf: not from the notebook, nor for another mistake of this verse, nor after a
            // surah's last verse; TalkBack cannot aim at one verse of the printed page.
            val canPickPassage = !home && "another" !in flags && !touchExploration && recordVerse != null &&
                (catalog?.surahs?.getOrNull(recordVerse.surah - 1)?.verseCount ?: 0) > recordVerse.ayah
            if (catalog != null && recordVerse != null) HifzRecordSheet(
                catalog = catalog, lookAlikes = lookAlikes, initialVerse = recordVerse,
                onSave = { verse, kind, other, words, both, plan -> recordSlip(verse, kind, other, words, both, plan, home) },
                onDismiss = { panel = if (home) "hifz" else null },
                remind = hifzSettings.reminder,
                points = hifzPoints,
                another = "another" in flags,
                onPickPassage = if (canPickPassage) ({ start, last -> beginPassage(start, last) }) else null,
                passageLast = passageLastShown,
                onSavePassage = { start, last, plan -> recordPassage(start, last, plan) },
            ) else if (catalog != null) panel = null
        }
        currentPanel.startsWith("hifzFix:") -> {
            val point = hifzPoints.firstOrNull { it.id.toString() == currentPanel.removePrefix("hifzFix:") }
            // One sheet for the points it goes through: a sibling slides in, the sheet stays.
            if (catalog != null && point != null) with(hifzScope) {
                HifzFixPanel(
                    catalog, point, today, onBack = { panel = null }, onLeave = { panel = null },
                    onOpenVerse = { panel = null; showVerse(it) },
                    gate = fixGateFor(point),
                )
            } else if (catalog != null && HifzRepository.isLoaded) panel = null
        }
        currentPanel == "hifz" || currentPanel == "hifz:record" -> if (catalog != null) HifzHomeSheet(
            catalog = catalog, points = hifzPoints, settings = hifzSettings, today = today, now = hifzNow,
            startRecording = currentPanel == "hifz:record",
            notice = hifzNotice, onNoticeClosed = { hifzNotice = null },
            sessionFeedback = { HifzSessionFeedback(hifzSessions) },
            audio = activeHifzAudio, audioControls = hifzAudioControls,
            eligibleDueIds = eligibleDueIds,
            later = hifzLaterTimes,
            continueDailyReview = hifzSessions.dailyCanContinue(eligibleDueIds),
            continueListLeft = hifzSessions.listLeft(),
            // The notebook as a review started from it left it: the sheet takes it as it opens.
            returnTo = HifzNotebookPlace.decode(notebookReopenCode),
            onLeaveForReview = { pendingNotebookPlace[0] = it },
            actions = object : HifzHomeActions {
                override fun recordShown() { if (panel == "hifz:record") panel = "hifz" }
                override fun continueReview() = continueSharedReview()
                override fun review() = startReview()
                override fun reviewFrom(point: HifzPoint) = startReview(first = point)
                override fun reviewList(order: List<Long>) = startListReview(order)
                override fun reviewListFrom(order: List<Long>) = startListReview(order, lead = true)
                override fun listen(points: List<HifzPoint>, settings: HifzListenSettings) { panel = null; playList(hifzListen(catalog, points, settings)) }
                // Over the notebook, which keeps its tab, filters and place when the fix closes; the fix goes on through
                // the notebook's points as they were listed.
                override fun open(point: HifzPoint, order: List<Long>) {
                    fixGate = point.id.takeIf { spoils(point) != null }
                    fixOrder = order.joinToString(",")
                    stackedFix = point.id
                }
                override fun record(verse: QuranVerseReference) { panel = "hifzRecord:${verse.surah}:${verse.ayah}:typed" }
                override fun settings() { panel = "hifzSettings" }
                override fun dismiss() { panel = null }
            },
        )
        currentPanel == "hifzSettings" -> HifzSettingsSheet(
            settings = hifzSettings,
            today = today,
            reminderControl = reminderControl,
            onPauseReminders = { scope.launch(HifzWrites) { HifzReminder.pauseToday(context); reminderControlRevision++ } },
            onResumeReminders = { scope.launch(HifzWrites) { HifzReminder.resume(context); reminderControlRevision++ } },
            onChange = {
                hifzSettings = it
                HifzSettings.write(context, it)
                scope.launch(Dispatchers.IO) { HifzReminder.refresh(context) }
            },
            onDismiss = { panel = "hifz" },
        )
        // The review on the page is drawn with the page; the sheet takes it wherever the page cannot.
        currentPanel == "hifzReview" && !reviewOnPage && mushafQuestion && hifzSessions.initialized -> mushafQuestionCard(false)
        currentPanel == "hifzReview" -> if (hifzSessions.initialized && catalog != null && !reviewOnPage) HifzReviewSheet(
            state = reviewState, catalog = catalog, queue = reviewQueue,
            audio = reviewHifzAudio, audioControls = hifzAudioControls,
            due = eligibleDueIds, nextCheckIn = reviewNextCheckIn,
            actions = reviewActions, freshAgain = freshAgain, day = reviewDayAnswers, nextFresh = reviewNextFresh,
            tomorrow = tomorrowLabel, nextCheckLabel = nextCheckLabel, nextFor = reviewNextFor,
            protectedVerses = reviewUpcoming,
            sessionFeedback = { HifzSessionFeedback(hifzSessions) },
        )
        currentPanel == "typedRange" -> {
            val parts = typedRangeDraft?.split(':')?.mapNotNull { it.toIntOrNull() }
            if (catalog != null && parts != null && (parts.size == 4 || parts.size == 5)) key(typedRangeDraft) {
                QuranRepeatSheet(
                    catalog = catalog,
                    initial = QuranRepeatRange(
                        QuranVerseReference(parts[0], parts[1]), QuranVerseReference(parts[2], parts[3]),
                        // The count chosen on the card, none for «بلا توقّف»; else the last one used.
                        if (parts.size == 5) parts[4].takeIf { it > 0 } else QuranAudioController.listening.value.lastRepeatTimes,
                    ),
                    onStart = { range ->
                        QuranAudioController.updateListening(context) { it.copy(lastRepeatTimes = range.times, surahTimes = 1, verseTimes = 1) }
                        starter.start(playback.reciterId, range.from.surah..range.to.surah) {
                            QuranAudioController.repeat(context, range)
                            followAudio = true
                        }
                        panel = null
                    },
                    onDismiss = { panel = null },
                )
            } else if (catalog != null) panel = null
        }
        else -> Unit
    }
    if (repeatSheet) {
        val surah = playback.surah ?: pageStart?.surah ?: 1
        val verseCount = { s: Int -> catalog?.surahs?.getOrNull(s - 1)?.verseCount }
        val choice = quranRepeatScope(playback, listening, verseCount)
        val range = playback.repeat?.takeIf { playback.playlist == null }
        val count = when (choice) {
            QuranRepeatScope.Surah -> range?.let { it.times ?: 0 } ?: listening.surahTimes
            QuranRepeatScope.Verse -> listening.verseTimes
            // Chosen verses' own count goes with them to the surah or each verse.
            QuranRepeatScope.Passage -> range?.times ?: 0
            QuranRepeatScope.None -> 0
        }
        QuranRepeatChooser(
            surahName = surahName(surah),
            nextSurahName = catalog?.surahs?.getOrNull(surah)?.name,
            // Where chosen verses start: the verse recited now, the first during the surah's opening.
            verse = playback.surah?.let { (playback.ayah ?: playback.gapAfter)?.takeIf { it > 0 } ?: 1 },
            scope = choice,
            count = count,
            passage = range?.takeIf { choice == QuranRepeatScope.Passage }?.let { r ->
                quranRepeatObject(r, subject = true, surahName, verseCount) + " · " + (r.times?.let(::quranTimes) ?: "بلا توقّف")
            },
            gapFactor = listening.gapFactor,
            continueAfterSurah = listening.continueAfterSurah,
            // The count shown goes with the choice: «بلا توقّف» for the surah is the verse looping, and so on.
            onScope = { chooseRepeat(it, if (it == QuranRepeatScope.Surah || it == QuranRepeatScope.Verse) count else 0) },
            onCount = { chooseRepeat(choice, it) },
            onGap = { g -> QuranAudioController.updateListening(context) { it.copy(gapFactor = g) } },
            onContinue = { c -> QuranAudioController.updateListening(context) { it.copy(continueAfterSurah = c) } },
            onDismiss = { repeatSheet = false },
        )
    }
    // A fix opened from the review, the notebook or a list of points opens over it, which keeps its place.
    stackedFix?.let { id ->
        val point = hifzPoints.firstOrNull { it.id == id }
        val overReview = panel == "hifzReview"
        // Over the notebook, its place in the list it was opened from, the points deleted since left out.
        val order = if (panel != "hifz") emptyList() else fixOrder.split(',').mapNotNull { it.toLongOrNull() }.filter { o -> hifzPoints.any { it.id == o } }
        val index = order.indexOf(id)
        if (catalog != null && point != null) with(hifzScope) {
            HifzFixPanel(
                catalog, point, today, onBack = { stackedFix = null },
                onLeave = { stackedFix = null; panel = null },
                pageInView = overReview && reviewOnPage,
                overHub = panel == "hifz",
                onOpenVerse = { verse ->
                    if (overReview) {
                        endReview(backToPage = false)
                        // The review's own page turns were not the reader's: the verse opened now is where reading
                        // stands, also on the page already in view, which no settle will report.
                        catalog.pagesForVerse(verse.surah, verse.ayah).firstOrNull()?.takeIf { it - 1 == pager.settledPage }?.let { here ->
                            prefs.edit().putInt("last_page", here).apply()
                            library.read(here)
                            libraryRevision++
                        }
                    } else { stackedFix = null; panel = null }
                    showVerse(verse)
                },
                // Under a sheet, an undo snackbar could not be seen: a point deleted from the review simply leaves it.
                overReview = overReview,
                onDeleted = { id ->
                    reviewState.forgetPoint(id)
                    if (overReview) leaveReviewCard()
                    reviewIds = reviewIds - id
                },
                position = (index to order.size).takeIf { index >= 0 && order.size > 1 },
                onStep = { delta -> order.getOrNull(index + delta)?.let { next -> hifzPoints.firstOrNull { it.id == next } }?.let { showFix(it, stacked = true) } },
                gate = fixGateFor(point),
            )
        } else if (catalog != null && HifzRepository.isLoaded) stackedFix = null
    }
    LaunchedEffect(Unit) {
        if (interruptedHifzWrite) {
            // The saved marker survives a process interrupted during a write; closures and optimistic answers do not.
            hifzDiscarding = true
            hifzWriteGeneration++
            if (panel == "hifzReview") endReview()
            hifzSessions.clear(); reviewDayDraft = null
            stackedFix = null; editingPoint = null; hifzWritePending = false
            panel = "hifz"
            hifzNotice = HifzNotice("توقّف التطبيق أثناء حفظ تغيير. عرضنا الدفتر المحفوظ؛ تحقّق من آخر تغيير قبل المتابعة.", undo = null)
        }
    }
    hifzWriteFailure?.let { decision ->
        HifzSaveFailureDialog(
            onRetry = { decision.complete(true) },
            onDiscard = {
                hifzDiscarding = true
                hifzWriteGeneration++
                decision.complete(false)
                if (panel == "hifzReview") endReview()
                hifzSessions.clear(); reviewDayDraft = null
                stackedFix = null; editingPoint = null; hifzNotice = null
                panel = "hifz"
            },
        )
    }
    // «تعديل الموضع», over the fix it was opened from, which shows the change when it closes: one of its mistakes.
    editingPoint?.let { id ->
        val point = hifzPoints.firstOrNull { it.id == id }
        if (catalog != null && point != null && editingIndex in point.mistakes.indices) key(id, editingIndex) {
            HifzRecordSheet(
                catalog = catalog, lookAlikes = lookAlikes, initialVerse = point.verse,
                onSave = { _, _, _, _, _, _ -> }, onDismiss = { editingPoint = null },
                points = hifzPoints,
                editing = point,
                editingIndex = editingIndex,
                onEdit = { changed ->
                    val changedIndex = editingIndex
                    editingPoint = null
                    saveHifz { HifzRepository.updateWithMirror(context, changed, changedIndex) }
                },
            )
        } else if (catalog != null && HifzRepository.isLoaded) editingPoint = null
    }
    }
}

/** A recorded point's fix, with drill, listening, editing and deleting. */
@Composable
private fun QuranReaderScope.HifzFixPanel(
    catalog: QuranCatalog,
    point: HifzPoint,
    today: Long,
    onBack: () -> Unit,
    /** For «درّب»: closes the fix and the sheet it is over, so that the page and the player show. */
    onLeave: () -> Unit,
    onOpenVerse: (QuranVerseReference) -> Unit,
    /** Over the review: its card owns the audio, and the review's answers say how a slip went. */
    overReview: Boolean = false,
    /** The point's page is in view behind the fix, under the review's card: no «في المصحف». */
    pageInView: Boolean = false,
    /** Over the notebook, which stays open: a drill plays under it, and a delete is said at its top. */
    overHub: Boolean = false,
    onDeleted: (Long) -> Unit = {},
    /** Over the notebook, its place in the list it was opened from; see [HifzFixSheet]. */
    position: Pair<Int, Int>? = null,
    onStep: (Int) -> Unit = {},
    gate: HifzFixGate? = null,
) {
    HifzFixSheet(
        catalog = catalog, point = point, today = today, remind = settings().reminder,
        position = position, onStep = onStep, gate = gate,
        onEdit = { index -> edit(point, index) },
        audio = audio, audioControls = audioControls,
        onSlipAgain = if (overReview) null else ({ committed -> slipAgain(point, committed) }),
        onUndoSlipAgain = { before, saved -> undoRecord(listOf(saved), listOf(before)) },
        drillCompleted = completedDrillId == point.id,
        onOtherSlip = if (overReview) null else ({ recordOther(point.verse) }),
        onChange = { changed -> save { HifzRepository.update(context, changed) } },
        // Over the review, back to its card, whose strip shows the drill; over the notebook, back to it, whose strip
        // shows it too; elsewhere to the page and its player.
        onDrill = {
            val drill = hifzDrill(catalog, point)
            // Keep the correction open while listening and repeating.
            playDrill(point, drill, overReview)
        },
        // Heard with the fix open, its strip in view: the page does not turn behind it.
        onListen = {
            val list = hifzListen(catalog, listOf(point))
            if (overReview) play(list, true) else playBehind(list)
        },
        onOpen = if (pageInView) null else ({ onOpenVerse(point.verse) }),
        planChangeable = !overReview,
        onDelete = {
            // Over the review, its card shows the change and no snackbar could be seen; over the notebook, its top says
            // so with the undo; elsewhere the sheets close so that the snackbar's «إلغاء الحذف» can be seen.
            if (overReview || overHub) onBack() else onLeave()
            save { HifzRepository.delete(context, point.id) }
            onDeleted(point.id)
            val message = "حُذفت ${hifzVerseAbout(catalog, point.verse)} من دفتر المراجعة."
            val restore = { save { HifzRepository.restore(context, point) } }
            when {
                overReview -> Unit
                // Used once: the notice goes with it, so that a second tap cannot put back the point as it was then
                // over what was changed since.
                overHub -> notice(HifzNotice(message, undo = { restore(); notice(null) }, undoLabel = "إلغاء الحذف"))
                else -> undo(message, restore)
            }
        },
        onDismiss = onBack,
    )
}

/** What the hifz sheets need from the reader. */
private class QuranReaderScope(
    val context: android.content.Context,
    val save: (() -> Unit) -> Unit,
    /** Plays a fix's audio; `review` when the fix is over the review, whose card then owns it. */
    val play: (list: QuranPlaylist?, review: Boolean) -> Unit,
    /** Plays behind a sheet that stays open: the page does not follow it. */
    val playBehind: (QuranPlaylist?) -> Unit,
    val playDrill: (HifzPoint, QuranPlaylist, Boolean) -> Unit,
    val completedDrillId: Long?,
    val undoRecord: (List<HifzPoint>, List<HifzPoint?>) -> Unit,
    /** «تعديل الموضع» over the fix: the point's mistake at an index. */
    val edit: (HifzPoint, Int) -> Unit,
    /** Said at the top of the notebook, with its undo; null takes it away. */
    val notice: (HifzNotice?) -> Unit,
    val settings: () -> HifzSettings,
    val undo: (message: String, action: () -> Unit) -> Unit,
    /** The recitation playing, shown in the sheets that cover the player. */
    val audio: HifzAudio?,
    val audioControls: HifzAudioControls,
    /** «أخطأت فيها مرة أخرى»: the slip counted again, and the point asked at the reminders until it is read right again. */
    val slipAgain: (HifzPoint, (HifzPoint, HifzPoint) -> Unit) -> Unit,
    /** «خطأ آخر في هذه الآية». */
    val recordOther: (QuranVerseReference) -> Unit,
)

/** A snackbar with a second action, e.g. «استمع للصواب» and «تراجع». */
private class QuranSnackbar(
    override val message: String,
    override val actionLabel: String?,
    val secondLabel: String?,
    val onSecond: () -> Unit,
    override val duration: SnackbarDuration = SnackbarDuration.Long,
    /** The second button closes the snackbar; false keeps the main action, e.g. «تراجع», within reach. */
    val dismissOnSecond: Boolean = true,
) : SnackbarVisuals {
    override val withDismissAction: Boolean = false
}

/** The location in view, opening the index, and the reader's own actions. */
@Composable
internal fun QuranHeader(
    title: String,
    subtitle: String,
    compactSubtitle: String,
    /** Checks due today: a dot on the menu, and their number beside «المراجعة» in it. */
    hifzDue: Int,
    keepAwake: Boolean,
    reviewMode: Boolean,
    onReviewMode: () -> Unit,
    catalogReady: Boolean,
    onLocation: () -> Unit,
    onSearch: () -> Unit,
    onKeepAwake: () -> Unit,
    onNight: () -> Unit,
    zoomAvailable: Boolean,
    onTextSize: () -> Unit,
    onFocus: () -> Unit,
    /** What «استمع» does now: the dock's own rule. */
    listen: QuranPlayAction,
    /** The recitation is starting or its recording downloading: the dock says how far. */
    listenBusy: Boolean,
    listenLabel: String,
    onListen: () -> Unit,
    reciterShortName: String,
    onReciter: () -> Unit,
    onDownloads: () -> Unit,
    onHints: () -> Unit,
    markers: Boolean,
    onHifz: () -> Unit,
    onMarkers: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val buttonSize = 48.dp
    val button = Modifier.size(buttonSize)
    val icon = Modifier.size(21.dp)
    val searchLabel = stringResource(R.string.quran_reader_search)
    val zoomLabel = stringResource(R.string.quran_reader_zoom)
    val searchPadding = 4.dp
    val baseStyle = LocalTextStyle.current
    val searchStyle = baseStyle.merge(TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium))
    val titleStyle = baseStyle.merge(TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold))
    val subtitleStyle = baseStyle.merge(TextStyle(fontSize = 12.sp))
    val measurer = rememberTextMeasurer()
    val actionsWidth = with(LocalDensity.current) {
        val iconButtons = if (zoomAvailable) 4 else 3
        val searchWidth = measurer.measure(searchLabel, searchStyle, maxLines = 1, softWrap = false).size.width
        iconButtons * buttonSize.roundToPx() + maxOf(buttonSize.roundToPx(), searchWidth + 2 * searchPadding.roundToPx())
    }
    // Use fixed examples so turning a page does not move the tools between rows.
    val minLocationWidth = maxOf(
        measurer.measure("العنكبوت ▾", titleStyle, maxLines = 1).size.width,
        measurer.measure("604 · الحزب 60", subtitleStyle, maxLines = 1).size.width,
    )
    val actions: @Composable (Boolean) -> Unit = { separateRow ->
        FlowRow(
            modifier = if (separateRow) Modifier.fillMaxWidth() else Modifier,
            horizontalArrangement = if (separateRow) Arrangement.SpaceBetween else Arrangement.End,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            if (zoomAvailable) {
                IconButton(
                    onClick = onTextSize,
                    modifier = button.semantics { contentDescription = zoomLabel }.testTag("quran_zoom"),
                ) {
                    Icon(painterResource(R.drawable.ic_quran_zoom), null, icon, tint = AppAccent)
                }
            }
            // «مراجعة» is used often: one tap in the bar, filled while it is on.
            Box(
                button.toggleable(value = reviewMode, enabled = catalogReady, role = Role.Switch, onValueChange = { onReviewMode() })
                    .semantics { contentDescription = "وضع المراجعة" }.testTag("quran_review_mode"),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier.size(33.dp).clip(CircleShape).background(if (reviewMode) AppAccent else Color.Transparent),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(R.drawable.ic_quran_review), null, Modifier.size(20.dp),
                        tint = when { reviewMode -> Color.White; catalogReady -> AppAccent; else -> TextMuted })
                }
            }
            // «استمع» in the bar, rather than a player always there: the dock comes with the recitation this starts. Filled
            // while it plays, as «مراجعة» is while it is on; a tap then pauses it.
            IconButton(
                onClick = onListen, enabled = !listenBusy && listen != QuranPlayAction.None,
                modifier = button.semantics { contentDescription = if (listenBusy) "جارٍ تجهيز التلاوة" else listenLabel }.testTag("quran_listen"),
            ) {
                when {
                    listenBusy -> CircularProgressIndicator(Modifier.size(20.dp), color = AppAccent, strokeWidth = 2.dp)
                    // Listening now: filled, and a tap opens the player; the dock already has the pause.
                    listen == QuranPlayAction.Pause -> Box(
                        Modifier.size(33.dp).clip(CircleShape).background(AppAccent), contentAlignment = Alignment.Center,
                    ) {
                        Icon(painterResource(R.drawable.ic_quran_headphones), null, Modifier.size(19.dp), tint = Color.White)
                    }
                    else -> Icon(
                        painterResource(R.drawable.ic_quran_headphones), null, icon,
                        tint = if (listen == QuranPlayAction.None) TextMuted else AppAccent,
                    )
                }
            }
            TextButton(
                onClick = onSearch,
                enabled = catalogReady,
                modifier = Modifier.defaultMinSize(minWidth = buttonSize, minHeight = buttonSize).testTag("quran_search"),
                colors = ButtonDefaults.textButtonColors(contentColor = AppAccent, disabledContentColor = TextMuted),
                contentPadding = PaddingValues(horizontal = searchPadding),
            ) {
                Text(searchLabel, style = searchStyle, maxLines = 1, softWrap = false)
            }
            Box {
                IconButton(onClick = { menu = true }, modifier = button.testTag("quran_menu")) {
                    BadgedBox(badge = { if (hifzDue > 0) Badge(containerColor = QuranHifzViolet) }) {
                        Icon(
                            painterResource(R.drawable.ic_quran_more_vert),
                            if (hifzDue > 0) "خيارات القراءة · ${hifzCountLabel(hifzDue)} للمراجعة الآن" else "خيارات القراءة", icon, tint = AppAccent,
                        )
                    }
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    // A tap on the page's margin hides the tools too; «استمع» took this button's place in the bar.
                    DropdownMenuItem(text = { Text("وضع التركيز") }, onClick = { menu = false; onFocus() }, modifier = Modifier.testTag("quran_focus"))
                    DropdownMenuItem(
                        text = { Text("إبقاء الشاشة مضاءة") },
                        trailingIcon = { Switch(checked = keepAwake, onCheckedChange = null) },
                        onClick = { onKeepAwake() },
                    )
                    DropdownMenuItem(text = { Text("إضاءة القراءة الليلية…") }, onClick = { menu = false; onNight() })
                    // Chosen before listening too, now that no player waits at the foot of the page.
                    DropdownMenuItem(
                        text = { Text("القارئ") },
                        trailingIcon = { Text(reciterShortName, color = TextMuted, fontSize = 13.sp) },
                        onClick = { menu = false; onReciter() },
                        modifier = Modifier.testTag("quran_menu_reciter"),
                    )
                    DropdownMenuItem(text = { Text("التنزيلات") }, onClick = { menu = false; onDownloads() })
                    DropdownMenuItem(
                        text = { Text("المراجعة") },
                        trailingIcon = { if (hifzDue > 0) Badge(containerColor = QuranHifzViolet, contentColor = Color.White) { Text("$hifzDue") } },
                        onClick = { menu = false; onHifz() }, enabled = catalogReady,
                    )
                    DropdownMenuItem(
                        text = { Text("إخفاء آيات الدفتر") },
                        trailingIcon = { Switch(checked = markers, onCheckedChange = null) },
                        onClick = { onMarkers() },
                    )
                    DropdownMenuItem(text = { Text("إعادة عرض الإرشادات") }, onClick = { menu = false; onHints() })
                }
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth().background(AppBackground).padding(start = 16.dp, end = 4.dp)) {
        val singleRow = constraints.maxWidth >= minLocationWidth + actionsWidth
        val subtitleFits = !singleRow || measurer.measure(
            subtitle, subtitleStyle, maxLines = 1, softWrap = false,
        ).size.width <= constraints.maxWidth - actionsWidth
        Column {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 52.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    Modifier.weight(1f).heightIn(min = buttonSize)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = catalogReady, onClickLabel = "فتح الفهرس", onClick = onLocation)
                        .padding(vertical = 2.dp).testTag("quran_location"),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text("$title ▾", style = titleStyle, color = AppStrongAccent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        if (subtitleFits) subtitle else compactSubtitle, style = subtitleStyle, color = TextMuted,
                        maxLines = if (singleRow) 1 else 2, overflow = TextOverflow.Ellipsis,
                    )
                }
                if (singleRow) actions(false)
            }
            if (!singleRow) actions(true)
        }
    }
    HorizontalDivider(color = AppBorder)
}

/** After a search result opened: the header walks through the results instead of a second bar. */
@Composable
private fun QuranSearchHeader(index: Int, total: Int, query: String, onOpen: (Int) -> Unit, onList: () -> Unit, onClose: () -> Unit) {
    Row(
        // Taller only with large text, which would otherwise cut the query's line off.
        Modifier.fillMaxWidth().heightIn(min = 52.dp).background(AdhkarTintedSurface).padding(start = 16.dp, end = 4.dp).testTag("quran_result_stepper"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).clickable(onClickLabel = "فتح قائمة النتائج", onClick = onList)) {
            Text("نتيجة ${index + 1} من $total", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = AppStrongAccent)
            Text("«$query»", fontSize = 12.sp, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = { onOpen(index - 1) }, enabled = index > 0, modifier = Modifier.testTag("quran_result_previous")) {
            Icon(painterResource(R.drawable.ic_adhkar_back), "النتيجة السابقة", tint = if (index > 0) AppAccent else TextMuted)
        }
        IconButton(onClick = { onOpen(index + 1) }, enabled = index < total - 1, modifier = Modifier.testTag("quran_result_next")) {
            Icon(painterResource(R.drawable.ic_adhkar_next), "النتيجة التالية", tint = if (index < total - 1) AppAccent else TextMuted)
        }
        IconButton(onClick = onClose) { Icon(painterResource(R.drawable.ic_adhkar_close), "إنهاء البحث", tint = TextMuted) }
    }
    HorizontalDivider(color = AppBorder)
}

/**
 * With large text an action beside the message would leave it a word a line: it goes under the message when the room
 * beside it holds neither the whole message nor a line of 12 letters.
 */
@Composable
private fun quranSnackbarActionBelow(label: String?, message: String): Boolean {
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val density = LocalDensity.current
    val width = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.width
    val actionStyle = LocalTextStyle.current.merge(MaterialTheme.typography.labelLarge)
    val messageStyle = LocalTextStyle.current.merge(MaterialTheme.typography.bodyMedium)
    return remember(measurer, label, message, width, density, actionStyle, messageStyle) {
        if (label == null) return@remember false
        val action = measurer.measure(label, actionStyle, maxLines = 1, softWrap = false).size.width
        val words = measurer.measure(message, messageStyle, maxLines = 1, softWrap = false).size.width
        // The snackbar's margins and padding, and the action button's own.
        val room = width - with(density) { (24.dp + 32.dp + 24.dp).roundToPx() } - action
        room < minOf(words, with(density) { (14.sp.toPx() * 12).toInt() })
    }
}

@Composable
private fun QuranBubble(text: String) {
    Text(
        text,
        Modifier.padding(bottom = 8.dp).clip(RoundedCornerShape(8.dp)).background(AppStrongAccent).padding(horizontal = 10.dp, vertical = 6.dp),
        color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
    )
}

/** A one-time hint over the page, never a row that takes the page's height. */
/**
 * The review on the page, over its foot: «عد إلى الموضع» when the reader looked [away], then the page fading into the
 * paper the card rests on, so that no line of the mushaf is cut in half by the card's edge. Neither the fade nor the
 * paper lets a touch through to the covered page under them, where it would erase what cannot be seen.
 * Looked away, the card [folded] and «عد إلى الموضع» rest in the room left free under the page: no fade there, and the
 * page's foot takes touches again. Both come and go at the pace of the card's fold (QuranCardMillis), never at once.
 * Apart from the reader's main lambda, which is past the registers D8 handles well.
 */
@Composable
private fun QuranReviewOnPage(away: Boolean, onBack: () -> Unit, folded: Boolean, card: @Composable () -> Unit) {
    val enter = fadeIn(tween(QuranCardMillis)) + expandVertically(tween(QuranCardMillis, easing = FastOutSlowInEasing), expandFrom = Alignment.Bottom)
    val exit = fadeOut(tween(QuranCardMillis)) + shrinkVertically(tween(QuranCardMillis, easing = FastOutSlowInEasing), shrinkTowards = Alignment.Bottom)
    AnimatedVisibility(away, enter = enter, exit = exit, label = "hifzBackToPoint") {
        OutlinedButton(
            onClick = onBack,
            colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White),
            border = BorderStroke(1.dp, AppAccent),
            modifier = Modifier.padding(top = 4.dp).testTag("hifz_review_back_to_point"),
        ) {
            Icon(painterResource(R.drawable.ic_quran_locate), null, Modifier.size(18.dp), tint = AppAccent)
            Spacer(Modifier.width(8.dp))
            Text("عد إلى الموضع", color = AppAccent, fontWeight = FontWeight.SemiBold)
        }
    }
    AnimatedVisibility(!away || !folded, enter = enter, exit = exit, label = "hifzReviewFade") {
        Box(
            Modifier.fillMaxWidth().height(28.dp).background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0f), Color.White)))
                .pointerInput(Unit) { awaitEachGesture { awaitFirstDown() } },
        )
    }
    Box(
        Modifier.fillMaxWidth().background(Color.White).pointerInput(Unit) { awaitEachGesture { awaitFirstDown() } },
        contentAlignment = Alignment.Center,
    ) { card() }
}

/**
 * The page cannot show the end of the verse before [target]: it is on the page before, for a verse that opens its page,
 * or covered as a point still to come.
 */
private fun hifzBeforeHidden(
    target: QuranVerseReference?, pages: List<Int>, upcoming: Set<QuranVerseReference>, highlights: QuranHighlights?,
): Boolean {
    if (target == null || target.ayah <= 1 || pages.isEmpty()) return false
    val before = QuranVerseReference(target.surah, target.ayah - 1)
    return highlights?.rectangles(pages.first(), before.surah, before.ayah).isNullOrEmpty() || before in upcoming
}

/** Review-first choice shown while due answers are still covered; reading remains an equally explicit option. */
@Composable
private fun QuranHint(text: String, onClose: () -> Unit) {
    Row(
        Modifier.padding(horizontal = 24.dp, vertical = 12.dp).clip(RoundedCornerShape(12.dp)).background(AppStrongAccent)
            .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp).testTag("quran_hint"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, Modifier.weight(1f, fill = false), color = Color.White, fontSize = 13.sp)
        IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
            Icon(painterResource(R.drawable.ic_adhkar_close), "إخفاء الإرشاد", Modifier.size(16.dp), tint = Color.White)
        }
    }
}

/**
 * «حجم الخط», over the page's foot, so that the page behind it shows each size as it is chosen: the printed page (100%),
 * with the vector book the page without its frame, or its words rewrapped into rows that much larger, never a word cut
 * ([scales]).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuranTextSizeBar(
    value: Float,
    onPreview: (Float) -> Unit,
    onCommit: () -> Unit,
    onChoose: (Float) -> Unit,
    onDone: () -> Unit,
) {
    val percent = "${(value * 100).roundToInt()}%"
    val fullPageLabel = "صفحة كاملة"
    val fitWidthLabel = "بعرض الشاشة"
    val mode = when {
        value == QuranTextScaleRange.start -> fullPageLabel
        value == QuranFramelessScale -> fitWidthLabel
        else -> null
    }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(
            Modifier.padding(horizontal = 12.dp, vertical = 8.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(Color.White).border(1.dp, AppBorder, RoundedCornerShape(14.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp).testTag("quran_text_size"),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (mode == null) ltr(percent) else "$mode · ${ltr(percent)}",
                    Modifier.weight(1f).padding(start = 8.dp),
                    color = AppStrongAccent, fontWeight = FontWeight.SemiBold,
                )
                TextButton(onClick = onDone, modifier = Modifier.testTag("quran_text_done")) { Text("تم") }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                QuranTextSizeStep(
                    "−", "تصغير النص", "quran_text_smaller", enabled = value > QuranTextScaleRange.start,
                    onStep = { stride -> onPreview(quranSteppedTextScale(value, larger = false, stride)) }, onCommit = onCommit,
                )
                Slider(
                    value = value,
                    onValueChange = onPreview,
                    onValueChangeFinished = onCommit,
                    valueRange = QuranTextScaleRange,
                    colors = SliderDefaults.colors(thumbColor = AppStrongAccent, activeTrackColor = AppAccent, inactiveTrackColor = AppBorder),
                    modifier = Modifier.weight(1f).testTag("quran_text_slider").semantics {
                        contentDescription = "حجم القراءة"
                        stateDescription = if (mode == null) percent else "$mode، $percent"
                    },
                )
                QuranTextSizeStep(
                    "+", "تكبير النص", "quran_text_larger", enabled = value < QuranTextScaleRange.endInclusive,
                    onStep = { stride -> onPreview(quranSteppedTextScale(value, larger = true, stride)) }, onCommit = onCommit,
                )
            }
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)) {
                for ((label, stop) in listOf(
                    fullPageLabel to QuranTextScaleRange.start,
                    fitWidthLabel to QuranFramelessScale,
                )) {
                    FilterChip(selected = value == stop, onClick = { onChoose(stop) }, label = { Text(label) })
                }
            }
        }
    }
}

/**
 * «−» or «+» of «حجم الخط»: a tap moves the size by one percent; held, it goes on by itself, sooner and sooner, then five
 * percent at a time ([onStep] given the stride). The page follows each step; the size is kept once the finger lifts.
 */
@Composable
private fun QuranTextSizeStep(
    symbol: String,
    description: String,
    tag: String,
    enabled: Boolean,
    onStep: (stride: Int) -> Unit,
    onCommit: () -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    val step by rememberUpdatedState(onStep)
    val commit by rememberUpdatedState(onCommit)
    val canStep by rememberUpdatedState(enabled)
    // The press under way has stepped already: the click that ends it must not step again. TalkBack's double tap and
    // other clicks without a press step through onClick.
    val pressStepped = remember { booleanArrayOf(false) }
    LaunchedEffect(interactions) {
        interactions.interactions.collectLatest { interaction ->
            when (interaction) {
                is PressInteraction.Press -> {
                    pressStepped[0] = true
                    step(1)
                    delay(400)
                    var repeats = 0
                    while (canStep) {
                        step(if (repeats < 12) 1 else 5)
                        delay((180 * 0.85.pow(repeats)).toLong().coerceAtLeast(45))
                        repeats++
                    }
                }
                is PressInteraction.Release -> commit()
                is PressInteraction.Cancel -> { pressStepped[0] = false; commit() }
            }
        }
    }
    TextButton(
        onClick = {
            if (pressStepped[0]) pressStepped[0] = false else { step(1); commit() }
        },
        enabled = enabled,
        interactionSource = interactions,
        modifier = Modifier.size(48.dp).testTag(tag).semantics { contentDescription = description },
        contentPadding = PaddingValues(0.dp),
    ) { Text(symbol, fontSize = 20.sp) }
}

@Composable
private fun QuranNightDialog(enabled: Boolean, level: Float, onEnabled: (Boolean) -> Unit, onLevel: (Float) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضاءة القراءة الليلية") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("تخفيف إضاءة المصحف", Modifier.weight(1f))
                    Switch(checked = enabled, onCheckedChange = onEnabled, modifier = Modifier.testTag("quran_night_switch"))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // As wide as their words, which large text must not break.
                    Text("الإضاءة", Modifier.widthIn(min = 64.dp), maxLines = 1)
                    Slider(value = level, onValueChange = onLevel, valueRange = 0.05f..1f, enabled = enabled, modifier = Modifier.weight(1f))
                    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
                    val style = LocalTextStyle.current.merge(androidx.compose.ui.text.TextStyle(fontSize = 13.sp))
                    val widest = with(LocalDensity.current) { measurer.measure(ltr("100%"), style, maxLines = 1, softWrap = false).size.width.toDp() }
                    Text(ltr("${(level * 100).toInt()}%"), Modifier.width(maxOf(48.dp, widest)), fontSize = 13.sp, maxLines = 1)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("تم") } },
    )
}

/**
 * A drill's silence: what the reader says in it. After the right passage, all of it again, named as a sentence names it,
 * the silence coming once after its last verse; after its look-alike, the right one from memory, which comes next to
 * check it.
 */
private fun hifzGapLine(list: QuranPlaylist, index: Int, ayah: Int): String {
    if (list.labels.getOrNull(index).orEmpty().startsWith("الشبيهة")) return "دورك: اقرأ الصواب من حفظك"
    val passage = list.items.getOrNull(index)?.takeIf { it.from.surah == it.to.surah && it.to.ayah == ayah }
    return "دورك: ردّد ${passage?.let { quranAyahSpan(it.from.ayah, it.to.ayah) } ?: quranAyah(ayah)}"
}

/** What the bar's «استمع» does now, for TalkBack: the dock's play button, with no dock there to say it. */
private fun quranListenLabel(
    action: QuranPlayAction,
    session: QuranVerseReference?,
    pageStart: QuranVerseReference?,
    surahName: (Int) -> String,
): String = when (action) {
    QuranPlayAction.Pause -> "افتح المشغّل"
    QuranPlayAction.Resume -> session?.let { "متابعة الاستماع من ${quranVerseSentence(surahName(it.surah), it.ayah)}" } ?: "متابعة الاستماع"
    is QuranPlayAction.PlayFrom -> if (action.verse == pageStart) "الاستماع من هذه الصفحة"
        else "الاستماع من ${quranVerseSentence(surahName(action.verse.surah), action.verse.ayah)}"
    QuranPlayAction.None -> "الاستماع"
}

/** What the dock says beside its controls. */
private fun quranDockText(
    playback: com.tunisianprayertimes.quran.audio.QuranPlaybackState,
    listening: com.tunisianprayertimes.quran.audio.QuranListening,
    action: QuranPlayAction,
    selection: QuranVerseReference?,
    pageStart: QuranVerseReference?,
    sessionOnPage: Boolean,
    reciterName: String,
    reciterShort: String,
    surahName: (Int) -> String,
    catalog: QuranCatalog?,
): QuranDockText {
    val surah = playback.surah
    val verse = (playback.ayah ?: playback.gapAfter)?.takeIf { it > 0 }
    if (surah == null) {
        return if (selection != null) QuranDockText("استمع من ${quranAyah(selection.ayah)}", "${surahName(selection.surah)} · $reciterShort")
        else QuranDockText("استمع من هذه الصفحة", pageStart?.let { "تبدأ من ${quranVerseSentence(surahName(it.surah), it.ayah)}" } ?: reciterName)
    }
    // Where the recitation is: «الآية الخامسة من سورة الملك» in a sentence, «الملك · الآية 5» in a title.
    val here = verse?.let { quranVerseSentence(surahName(surah), it) } ?: "سورة ${surahName(surah)}"
    val hereLabel = verse?.let { quranVerseLabel(surahName(surah), it) } ?: surahName(surah)
    if (!playback.playing) {
        if (action is QuranPlayAction.PlayFrom) {
            val title = if (selection != null && action.verse == selection) "استمع من ${quranAyah(selection.ayah)}"
                else "ابدأ من ${quranVerseSentence(surahName(action.verse.surah), action.verse.ayah)}"
            return QuranDockText(title, "", link = "أو تابع من $here")
        }
        // Why it stopped, said to TalkBack too: these are events, not the verse moving on.
        playback.interruption?.let {
            // The phone silent: who silenced it, then what to do, true whether the recitation stopped or never started.
            if (it == QuranInterruption.Silence) {
                val silence = playback.silence ?: QuranSilenceNotice.DoNotDisturb
                return QuranDockText(silence.title, silence.action, announce = true)
            }
            return QuranDockText(
                quranInterruptionText(it, null),
                "${surahName(surah)} · ${verse?.let { v -> "الآية $v" } ?: "التلاوة"}",
                announce = true,
            )
        }
        // A drill or a listening recited to its end: over, play goes on after it; «أعده» recites it again.
        playback.finishedPlaylist?.let { list ->
            return QuranDockText("${com.tunisianprayertimes.quran.audio.quranPlaylistEnded(list.title)} · $hereLabel", "اضغط «تشغيل» للمتابعة", link = "أعِده", announce = true)
        }
        // A counted repetition recited to its end: said so, rather than looking like a first pass about to start.
        playback.finishedRepeat?.let { range ->
            val verseCount = { s: Int -> catalog?.surahs?.getOrNull(s - 1)?.verseCount }
            // Two verses take the dual: «تُليتا مرتين · أعِدهما».
            val two = range.isTwoVerses(verseCount)
            return QuranDockText(
                quranRepeatEnded(range, surahName, verseCount),
                "${if (two) "تُليتا" else "تُليت"} ${quranTimes(range.times ?: 1)}",
                link = if (two) "أعِدهما" else "أعِدها",
                announce = true,
            )
        }
        if (playback.restored) {
            val link = if (!sessionOnPage && pageStart != null) "أو من هذه الصفحة" else null
            // A repetition saved with the place goes on with it: said before play brings it back.
            val kept = quranRepeatSentence(playback, listening, surahName) { s -> catalog?.surahs?.getOrNull(s - 1)?.verseCount }
            return QuranDockText(
                "${surahName(surah)} · ${verse?.let { "الآية $it" } ?: "البداية"}",
                when {
                    link != null -> "تابع الاستماع"
                    kept != null -> "تابع الاستماع · $kept"
                    else -> listOfNotNull("تابع الاستماع", reciterShort, quranSavedWhen(playback.savedAtMs)).joinToString(" · ")
                },
                link = link,
            )
        }
    }
    playback.playlist?.let { list ->
        val round = if (list.rounds > 1) " · المرة ${playback.playlistRound} من ${list.rounds}" else ""
        // Which recitation of the point, before the reciter: with large text the line's end is cut.
        val line = playback.gapAfter?.let { hifzGapLine(list, playback.playlistIndex, it) }
            ?: listOfNotNull(list.labels.getOrNull(playback.playlistIndex), playback.playlistPass(), reciterShort).joinToString(" · ")
        // «دورك: ردّد …» comes in the silence: said to TalkBack then, over no recitation.
        return QuranDockText("${list.title} · ${playback.playlistIndex + 1} من ${list.items.size}", line + round, announce = playback.gapAfter != null)
    }
    val title = "${surahName(surah)} · " + when {
        verse != null -> "الآية $verse"
        playback.positionMs < playback.introEndMs -> "قبل ${quranAyah(1)}"
        else -> "التلاوة"
    }
    val count = catalog?.surahs?.getOrNull(surah - 1)?.verseCount
    val sleep = listening.sleep
    // What repeats, as the player and the lock screen say it; the timer with it, both being what happens next.
    val repeating = quranRepeatSentence(playback, listening, surahName) { s -> catalog?.surahs?.getOrNull(s - 1)?.verseCount }
    val stopping = sleep?.let {
        when (it.kind) {
            QuranSleep.Kind.Minutes -> "يتوقّف بعد ${quranMinutesLabel(((it.untilElapsedMs - android.os.SystemClock.elapsedRealtime()) / 60_000L + 1).coerceAtLeast(1).toInt())}"
            QuranSleep.Kind.Verse -> it.verse?.let { v -> "يتوقّف بعد ${quranAyah(v.ayah)}" } ?: "يتوقّف في آخر الآية"
            QuranSleep.Kind.Page -> "يتوقّف في آخر الصفحة"
            QuranSleep.Kind.Surah -> "يتوقّف في آخر السورة"
        }
    }
    val subtitle = when {
        playback.gapAfter != null -> "دورك: ردّد ${quranAyah(playback.gapAfter)}"
        // The repetition first: with both, the timer stays in the player's «يتوقّف الاستماع», as the line is short.
        repeating != null -> repeating
        stopping != null -> stopping
        !listening.continueAfterSurah && verse != null && count != null && verse >= count - 1 -> "يتوقّف في آخر السورة"
        listening.continueAfterSurah && verse != null && count != null && verse >= count - 1 && surah < 114 ->
            "بعدها: سورة ${surahName(surah + 1)}"
        else -> reciterName
    }
    // The reader's turn in a pause after a verse is an event, said in its own silence.
    return QuranDockText(title, subtitle, announce = playback.gapAfter != null)
}

/** «دقيقة», «دقيقتين», «4 دقائق», «12 دقيقة». */
internal fun quranMinutesLabel(minutes: Int): String = when {
    minutes == 1 -> "دقيقة"
    minutes == 2 -> "دقيقتين"
    minutes % 100 in 3..10 -> "$minutes${HifzReminder.NB}دقائق"
    else -> "$minutes${HifzReminder.NB}دقيقة"
}

/** «أمس», «اليوم», «قبل 3 أيام», by calendar days; nothing when unknown. */
private fun quranSavedWhen(savedAt: Long): String? {
    if (savedAt <= 0L) return null
    val zone = java.time.ZoneId.systemDefault()
    val days = java.time.temporal.ChronoUnit.DAYS.between(
        java.time.Instant.ofEpochMilli(savedAt).atZone(zone).toLocalDate(), java.time.LocalDate.now(zone),
    ).toInt()
    return when {
        days <= 0 -> "اليوم"
        days == 1 -> "أمس"
        days == 2 -> "قبل يومين"
        days % 100 in 3..10 -> "قبل $days${HifzReminder.NB}أيام"
        days >= 100 && days % 100 <= 2 -> "قبل $days${HifzReminder.NB}يوم"
        else -> "قبل $days${HifzReminder.NB}يومًا"
    }
}

/** A recitation that cannot play yet: its download, a mobile-data question, or an error. */
/** [state] without its clock past the chapter's opening, nor the silence's countdown: what the reader follows. */
internal fun quranReaderPlayback(state: com.tunisianprayertimes.quran.audio.QuranPlaybackState) =
    state.copy(positionMs = minOf(state.positionMs, state.introEndMs), gapRemainingMs = 0L)

private fun quranDockNotice(
    playback: com.tunisianprayertimes.quran.audio.QuranPlaybackState,
    media: QuranMedia?,
    pending: List<com.tunisianprayertimes.quran.assets.QuranPack>,
    download: com.tunisianprayertimes.quran.assets.QuranPackState?,
    reciterShort: String,
    surahName: (Int) -> String,
    /** The reciter chosen while listening, whose recording downloads while the voice heard goes on. */
    switchingTo: String? = null,
): QuranDockNotice? {
    if (download != null && media != null) {
        val size = pending.sumOf { it.archive.bytes }
        val progress = media.progress(pending) ?: 0f
        val downloading = switchingTo ?: reciterShort
        return when (download.status) {
            QuranPackStatus.Failed -> QuranDockNotice(quranDownloadProblemText(download.problem), "تلاوة $downloading · ${quranSize(size)}", primary = "أعد المحاولة", secondary = "إلغاء")
            QuranPackStatus.WaitingForWifi -> {
                val waitingSize = pending.filter { media.state(it).status == download.status }.sumOf { it.archive.bytes }
                QuranDockNotice("بانتظار شبكة Wi-Fi", "تنزيل ${quranSize(waitingSize)} عبر بيانات الهاتف؟", primary = "نزّل", secondary = "ليس الآن")
            }
            QuranPackStatus.NeedsConfirmation -> {
                val waitingSize = pending.filter { media.state(it).status == download.status }.sumOf { it.archive.bytes }
                QuranDockNotice("يلزم تأكيد التنزيل", "تلاوة $downloading · ${quranSize(waitingSize)}", primary = "تأكيد التنزيل", secondary = "ليس الآن")
            }
            else -> QuranDockNotice(
                "جارٍ تنزيل تلاوة $downloading · ${quranPercent(progress)}",
                "${quranSize((size * progress).toLong())} من ${quranSize(size)} · " +
                    if (switchingTo != null) "تتابع الاستماع بصوته بعد التنزيل" else "يبدأ الاستماع بعد التنزيل",
                secondary = "إلغاء", progress = progress, busy = true,
                // Said once as it starts, without the percent that changes at every step.
                spoken = "جارٍ تنزيل تلاوة $downloading. " + if (switchingTo != null) "تتابع الاستماع بصوته بعد التنزيل." else "يبدأ الاستماع بعد التنزيل.",
            )
        }
    }
    val surah = playback.surah ?: return null
    if (playback.notDownloaded) {
        // The wait said as it is: whose recitation, and the surahs packed with it, all downloaded before a sound.
        val pack = media?.recitationPacks(playback.reciterId, surah..surah)?.firstOrNull()
        return QuranDockNotice(
            "لم تُنزَّل تلاوة ${surahName(surah)} بصوت $reciterShort بعد",
            pack?.let { p ->
                val with = quranPackCompanions(p, surah, surahName)
                if (with.isEmpty()) quranSize(p.archive.bytes) else "تُنزَّل$with · ${quranSize(p.archive.bytes)}"
            } ?: "",
            primary = "نزّل واستمع",
        )
    }
    if (playback.error != null) return QuranDockNotice("تعذّر تشغيل التلاوة", playback.error, primary = "أعد المحاولة")
    return null
}

/**
 * A phone on its side: fitted whole, the page would be a narrow strip between two white bands, so it fills the
 * width and scrolls. A tablet, 600dp or more across its short side, shows the page whole on its side too.
 */
internal fun quranPageFillsWidth(widthDp: Int, heightDp: Int, smallestWidthDp: Int): Boolean =
    widthDp > heightDp && smallestWidthDp < 600

/**
 * Whether a card about [rects] goes to the head of the page rather than its foot: where at the foot, its top at
 * [foot], it would hide more of them than at the head, its bottom at [head]. [frame] is the page fitted whole, its
 * top and its height (x, y); with no height known, the foot.
 */
internal fun quranCardOnHead(frame: Offset, rects: List<QuranHighlightRect>, head: Float, foot: Float, margin: Float): Boolean {
    if (frame.y <= 0f || rects.isEmpty()) return false
    val first = frame.x + rects.minOf { it.top } * frame.y
    val last = frame.x + rects.maxOf { it.bottom } * frame.y
    val hiddenAtFoot = (last + margin - foot).coerceAtLeast(0f)
    val hiddenAtHead = (head + margin - first).coerceAtLeast(0f)
    return hiddenAtFoot > hiddenAtHead
}

/**
 * How far to move a page (down when positive) for the verse running from [first] to [last] on screen to be seen
 * between [top] and [bottom]. A verse that begins above comes down to the top. Otherwise a verse the reader
 * [chosen] moves up just enough to clear what floats over the page, never past its first line, and any other
 * verse out of view comes to the top, the passage after it below it.
 */
internal fun quranRevealScroll(first: Float, last: Float, top: Float, bottom: Float, chosen: Boolean): Float = when {
    first < top -> top - first
    chosen -> -(last - bottom).coerceAtLeast(0f).coerceAtMost(first - top)
    last <= bottom -> 0f
    else -> top - first
}

/** Pan from the automatically placed page to either edge of the room above an overlay, without moving past it. */
internal fun quranOverlayScrollOffset(value: Float, pageTop: Float, pageHeight: Float, viewTop: Float, viewBottom: Float): Float =
    value.coerceIn((viewBottom - pageTop - pageHeight).coerceAtMost(0f), (viewTop - pageTop).coerceAtLeast(0f))

/** A page's rows of large text ([rememberQuranPageRows]): [wanted] at its text size, [art] once made. */
private class QuranPageRows(val wanted: Boolean, val art: QuranRowsArt?)

/**
 * Drawn in rows (QuranReflowView): a vector page, at a text size above the page without its frame, once its units are
 * made off the main thread from [rowPlaces]. The visible page prepares them ahead of a size change.
 */
@Composable
private fun rememberQuranPageRows(
    bitmap: QuranPageArt?,
    textScale: Float,
    rowPlaces: QuranHighlights?,
    number: Int,
    active: Boolean,
    shown: Boolean,
): QuranPageRows {
    // The size alone says rows (13 Dec 2026), whether the places and the units are there yet or not: the page waited
    // for the places to want rows, and meanwhile showed the printed page, drawn whole, then its rows.
    val wanted = bitmap is QuranPageArt.Vector && bitmap.crop == null && textScale > QuranFramelessScale
    val prepare = wanted || (active && shown)
    var vectorRows by remember(bitmap) { mutableStateOf((bitmap as? QuranPageArt.Vector)?.rows) }
    LaunchedEffect(bitmap, prepare, rowPlaces) {
        val art = bitmap as? QuranPageArt.Vector ?: return@LaunchedEffect
        val places = rowPlaces ?: return@LaunchedEffect
        if (!prepare || vectorRows != null) return@LaunchedEffect
        vectorRows = withContext(Dispatchers.Default) { quranVectorRows(art, places, number) }
    }
    return QuranPageRows(wanted, if (!wanted) null else vectorRows)
}

/** Verse highlights and review covers in the page's coordinate space. */
internal data class QuranPageMarks(
    val highlightRects: List<QuranHighlightRect> = emptyList(),
    /** The verses a search result found; where the page fills the width, scrolled to once a visit. */
    val foundRects: List<QuranHighlightRect> = emptyList(),
    /** Verses with a hifz point: a light violet tint and a dashed outline. */
    val hifzRects: List<QuranHighlightRect> = emptyList(),
    /** «مراجعة»: verses covered by an opaque colour, with their numbers visible through [numberHoles]. */
    val hiddenRects: List<QuranHighlightRect> = emptyList(),
    /** «مراجعة»: where each verse's number shows through the cover; a tap on one opens that verse. */
    val numberHoles: Map<QuranVerseReference, QuranHighlightRect> = emptyMap(),
    /** The day's review: the verse asked, among [hiddenRects], covered in the points' colour with their dashed outline. */
    val askedRects: List<QuranHighlightRect> = emptyList(),
    val selectedRects: List<QuranHighlightRect> = emptyList(),
)

@Composable
internal fun QuranPageImage(
    page: QuranPage,
    active: Boolean,
    /** The pager rests on this page. Neither this nor [active], the page is off the screen. */
    settled: Boolean = active,
    /**
     * Some of the page is in view: only then does it move for what comes over its foot. Out of view it is at once where
     * it will rest, so that a page turned to or swiped in never slides into place.
     */
    onScreen: Boolean = true,
    /** False while the pages are still to be downloaded; the page decodes again once they arrive. */
    pagesReady: Boolean,
    marks: QuranPageMarks,
    /**
     * The page fills the width of the view and scrolls up and down in it, from its top: on a phone on its side
     * ([quranPageFillsWidth]), and for the vector page without its frame ([frameless]) outside the review on the page.
     * Otherwise it is fitted whole.
     */
    fillWidth: Boolean = false,
    revealCard: QuranRevealCard? = null,
    /** The review card stays open while one finger scrolls even a page fitted whole behind it. */
    scrollBehindOverlay: Boolean = false,
    /**
     * The size the text is read at (quranTextScale): above the page without its frame ([QuranFramelessScale]), the
     * words rewrapped into rows.
     */
    textScale: Float = 1f,
    /**
     * The vector page without its frame ([QuranVectorCrop]): its text fills the view's width, every rectangle given here
     * being in the frame of that text ([QuranHighlights.cropped]).
     */
    frameless: Boolean = false,
    /** The vector book's places on its whole pages: its words go into rows by them. */
    rowPlaces: QuranHighlights? = null,
    /**
     * Kept in view above [bottomInsetPx] by panning the page up, never by scaling it; by scrolling it where it
     * fills the width.
     */
    keepVisible: List<QuranHighlightRect>,
    /**
     * Fitted whole, with [keepVisible]: the page rests with its top under the header, as the review's card covers its
     * foot, rather than in the middle with paper above it and its last lines under the card.
     */
    restAtTop: Boolean = false,
    /**
     * Where the page fills the width: the verse recited, scrolled to the top of the view when it is out of it, once
     * each time it changes. [keepVisible] comes first, and [QuranPageMarks.foundRects] after.
     */
    bringIntoView: List<QuranHighlightRect> = emptyList(),
    /** Changes when the same [bringIntoView] is asked for again; read by the rows (large text). */
    bringKey: Int = 0,
    bottomInsetPx: () -> Int,
    /** What comes over the top of the page, the header: what is kept or brought into view stays below it. */
    topInsetPx: () -> Int = { 0 },
    /**
     * Fitted whole, the most that can come over the page's head and its foot, shown or not: the page rests clear of
     * them where the view has room for it, and showing them never moves it (see restRaise).
     */
    headRoomPx: () -> Int = { 0 },
    footRoomPx: () -> Int = { 0 },
    /**
     * The page at rest, fitted whole and unzoomed, while it is the active one: its top and its height in this view (x,
     * y), or zero height when it fills the width, is zoomed or not drawn yet.
     */
    onFrame: (Offset) -> Unit = {},
    /** The verse under a point of the original scan, each coordinate from 0 to 1. */
    verseAt: (x: Float, y: Float) -> QuranVerseReference?,
    /** Where a verse lies on this page, to show it pressed under the finger. */
    rectsOf: (QuranVerseReference) -> List<QuranHighlightRect>,
    /** The surah whose heading's frame is under a point of the original scan, while a heading tap opens its card. */
    headingAt: (x: Float, y: Float) -> Int? = { _, _ -> null },
    /** Where a surah's heading lies on this page, to show it pressed. */
    headingRect: (Int) -> QuranHighlightRect? = { null },
    /** The surahs whose heading on this page opens their card, with their names: TalkBack reaches them as actions. */
    headingNames: Map<Int, String> = emptyMap(),
    onTafsirPage: (() -> Unit)? = null,
    /** A tap on a surah's heading, at its release. A verse near the point is the verse's: see [verseAt]. */
    onHeading: (Int) -> Unit = {},
    /**
     * «مراجعة»: a tap erases the cover of the line under it, a finger wide. A slow drag starting on covered text, or a
     * long press there, erases all the finger crosses, line by line. A fast swipe turns the page from anywhere
     * ([QuranPageFlickSpeed]), and any swipe starting off the cover and its verse numbers navigates. A tap on a verse's
     * number, or a hold there that lifts unmoved, still reaches [onTap] with that verse, and a tap off the text as paper
     * (null).
     */
    erasing: Boolean = false,
    /** The verse under the finger shows as pressed, for the tap to come; not where a tap on the page does nothing. */
    pressShows: Boolean = true,
    /**
     * The text line at a point of the original scan, as a verse rectangle on it, grown as covers are drawn (halfway into
     * the gaps, see QuranHighlights.covers): its top and bottom bound the line and its marks.
     */
    lineAt: (x: Float, y: Float) -> QuranHighlightRect? = { _, _ -> null },
    /** «مراجعة»: the verses whose text a piece the finger erased goes over, by their rectangles on the page. */
    versesUnder: (QuranErased) -> Set<QuranVerseReference> = { emptySet() },
    /** The verses a stroke of the peeker went over, on the printed page or in large text. */
    onErased: (Set<QuranVerseReference>) -> Unit = {},
    mushafReview: QuranMushafReviewControls = QuranMushafReviewControls(),
    /**
     * «مراجعة»: a fast swipe over the cover, which the eraser holds and the pages never see: its horizontal [moves] on
     * screen, the first one catching up with the finger as their own drag would past the slop, then on its [release]
     * its horizontal speed, for the pages to follow and fling as if dragged.
     */
    onSwipePages: (moves: ReceiveChannel<Float>, release: Deferred<Float>) -> Unit = { _, _ -> },
    /**
     * Large text: the page in front of the reader with nothing over it, its rows in view count as read ([onRead]).
     * The printed page is counted read whole, by the reader.
     */
    countsRead: Boolean = false,
    /** Large text: verses read, each once a visit, every row holding their words in view [QuranPageSeenMs] in all. */
    onRead: (Set<QuranVerseReference>) -> Unit = {},
    /** How the page is drawn once its art is read: true in rows, false as printed; null as it leaves composition. */
    onRows: (Boolean?) -> Unit = {},
    /** A tap, or out of «مراجعة» a long press, at its release: on a verse, or on paper (null). */
    onTap: (QuranVerseReference?) -> Unit,
    onZoomChanged: (Boolean) -> Unit,
    /** The page is read, or could not be. */
    onSettled: () -> Unit,
) {
    QuranPageImageBody(
        page = page, active = active, settled = settled, onScreen = onScreen, pagesReady = pagesReady, marks = marks,
        fillWidth = fillWidth, revealCard = revealCard, scrollBehindOverlay = scrollBehindOverlay, textScale = textScale,
        frameless = frameless, rowPlaces = rowPlaces, keepVisible = keepVisible, restAtTop = restAtTop,
        bringIntoView = bringIntoView, bringKey = bringKey, headingNames = headingNames, erasing = erasing,
        pressShows = pressShows, mushafReview = mushafReview, countsRead = countsRead,
        fns = QuranPageImageFunctions(
            bottomInsetPx = bottomInsetPx, topInsetPx = topInsetPx, headRoomPx = headRoomPx, footRoomPx = footRoomPx,
            onFrame = onFrame, verseAt = verseAt, rectsOf = rectsOf, headingAt = headingAt, headingRect = headingRect,
            onTafsirPage = onTafsirPage, onHeading = onHeading, lineAt = lineAt, versesUnder = versesUnder,
            onErased = onErased, onSwipePages = onSwipePages, onRead = onRead, onRows = onRows, onTap = onTap,
            onZoomChanged = onZoomChanged, onSettled = onSettled,
        ),
    )
}

/**
 * [QuranPageImage]'s functions, described there, as one parameter of [QuranPageImageBody]. A data class: Compose compares
 * it field by field, so the page is skipped or recomposed as with the functions one by one.
 */
internal data class QuranPageImageFunctions(
    val bottomInsetPx: () -> Int,
    val topInsetPx: () -> Int,
    val headRoomPx: () -> Int,
    val footRoomPx: () -> Int,
    val onFrame: (Offset) -> Unit,
    val verseAt: (x: Float, y: Float) -> QuranVerseReference?,
    val rectsOf: (QuranVerseReference) -> List<QuranHighlightRect>,
    val headingAt: (x: Float, y: Float) -> Int?,
    val headingRect: (Int) -> QuranHighlightRect?,
    val onTafsirPage: (() -> Unit)?,
    val onHeading: (Int) -> Unit,
    val lineAt: (x: Float, y: Float) -> QuranHighlightRect?,
    val versesUnder: (QuranErased) -> Set<QuranVerseReference>,
    val onErased: (Set<QuranVerseReference>) -> Unit,
    val onSwipePages: (moves: ReceiveChannel<Float>, release: Deferred<Float>) -> Unit,
    val onRead: (Set<QuranVerseReference>) -> Unit,
    val onRows: (Boolean?) -> Unit,
    val onTap: (QuranVerseReference?) -> Unit,
    val onZoomChanged: (Boolean) -> Unit,
    val onSettled: () -> Unit,
)

/**
 * [QuranPageImage] itself, its parameters described there. Without default values, and its functions as one parameter:
 * D8 took the page view past 256 registers, where it loses reads of parameters in debug builds
 * (check-dex-lost-params.py, d8 lost register). Every parameter stays live to the end, for Compose's restart.
 */
@Composable
private fun QuranPageImageBody(
    page: QuranPage,
    active: Boolean,
    settled: Boolean,
    onScreen: Boolean,
    pagesReady: Boolean,
    marks: QuranPageMarks,
    fillWidth: Boolean,
    revealCard: QuranRevealCard?,
    scrollBehindOverlay: Boolean,
    textScale: Float,
    frameless: Boolean,
    rowPlaces: QuranHighlights?,
    keepVisible: List<QuranHighlightRect>,
    restAtTop: Boolean,
    bringIntoView: List<QuranHighlightRect>,
    bringKey: Int,
    headingNames: Map<Int, String>,
    erasing: Boolean,
    pressShows: Boolean,
    mushafReview: QuranMushafReviewControls,
    countsRead: Boolean,
    fns: QuranPageImageFunctions,
) {
    val context = LocalContext.current.applicationContext
    // The gesture detector outlives recompositions; it must call the newest callback.
    val currentOnTap by rememberUpdatedState(fns.onTap)
    val currentErasing by rememberUpdatedState(erasing)
    val currentPressShows by rememberUpdatedState(pressShows)
    val currentLineAt by rememberUpdatedState(fns.lineAt)
    val currentVersesUnder by rememberUpdatedState(fns.versesUnder)
    val currentOnErased by rememberUpdatedState(fns.onErased)
    val currentMushafReview by rememberUpdatedState(mushafReview)
    val currentOnSwipePages by rememberUpdatedState(fns.onSwipePages)
    val currentNumberHoles by rememberUpdatedState(marks.numberHoles)
    val currentHiddenRects by rememberUpdatedState(marks.hiddenRects)
    val currentVerseAt by rememberUpdatedState(fns.verseAt)
    val currentHeadingAt by rememberUpdatedState(fns.headingAt)
    val currentOnHeading by rememberUpdatedState(fns.onHeading)
    val currentOnSettled by rememberUpdatedState(fns.onSettled)
    var bitmap by remember(page.assetPath, frameless) { mutableStateOf(cachedQuranPageArt(page.assetPath, frameless)) }
    /**
     * The vector page on screen: once QuranFontCanvas has its bitmap. Until then nothing is drawn over the page (covers
     * and holes over blank paper) and the eraser waits: the reader saw the review's covers over a page not yet drawn.
     */
    var drawnShown by remember(page.assetPath, frameless) { mutableStateOf((bitmap as? QuranPageArt.Drawn)?.anyRaster() != null) }
    /** The page's art is on screen: once its bitmap is made. */
    fun artShown() = bitmap != null && drawnShown
    /** The part of a zoomed page drawn again sharp from its curves (QuranFontCanvas): erased pieces show it too. */
    val sharpDetail = remember(page.assetPath, frameless) { mutableStateOf<Pair<androidx.compose.ui.geometry.Rect, ImageBitmap>?>(null) }
    var failed by remember(page.assetPath) { mutableStateOf(false) }
    var missing by remember(page.assetPath) { mutableStateOf(false) }
    var attempt by remember(page.assetPath) { mutableIntStateOf(0) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var scale by remember(page.number) { mutableFloatStateOf(1f) }
    var offset by remember(page.number) { mutableStateOf(Offset.Zero) }
    fun mushafPosition() = QuranMushafPosition(scale, offset)
    // Where the reader left this page, the tab left and come back to (13 Dec 2026): not its top.
    val readingPosition = rememberQuranReadingPosition(page.number, active)
    var pressedVerse by remember(page.number) { mutableStateOf<QuranVerseReference?>(null) }
    var pressedHeading by remember(page.number) { mutableStateOf<Int?>(null) }
    // «مراجعة»: what the finger erased, and the piece under it while it rests there, which waits for it to leave.
    // Read only while drawing: erasing redraws the page without recomposing anything.
    val erased = remember(page.number) { mutableStateListOf<QuranErased>() }
    var erasingUnder by remember(page.number) { mutableStateOf<QuranErased?>(null) }
    val eraseClock = remember { mutableLongStateOf(0L) }
    val currentPagesReady by rememberUpdatedState(pagesReady)
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(page.assetPath, frameless, attempt) {
        failed = false
        missing = false
        try {
            val decoded = withContext(Dispatchers.IO) {
                loadQuranPageArt(context, page.assetPath, frameless)
            }
            // Pages said to be on the device but not found is a failure the reader can retry.
            bitmap = decoded
            if (decoded == null) { if (currentPagesReady) failed = true else missing = true }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            bitmap = null
            failed = true
        }
    }
    // The pages arrived after this one was found missing: read it again. A page that failed because
    // its pack was damaged waits for the pack's new download the same way.
    LaunchedEffect(pagesReady, missing) { if (pagesReady && missing) attempt++ }
    LaunchedEffect(pagesReady) { if (!pagesReady && failed) { failed = false; missing = true } }
    LaunchedEffect(bitmap, failed, missing, active) { if (bitmap != null || failed || missing) currentOnSettled() }
    // The gesture detectors outlive recompositions: they must see the page turned on its side.
    val fillsWidth by rememberUpdatedState(fillWidth)
    val printedScale by rememberUpdatedState(if (textScale < QuranFramelessScale) textScale else 1f)
    val currentRevealCard by rememberUpdatedState(revealCard)
    val scrollsVertically by rememberUpdatedState(fillWidth || scrollBehindOverlay || printedScale > 1f || revealCard != null)
    val scrollsBehindOverlay by rememberUpdatedState(scrollBehindOverlay || printedScale > 1f)
    val currentBottomInsetPx by rememberUpdatedState(fns.bottomInsetPx)
    // The book's outer margin beside the page with its frame fitted whole (QuranVectorMargins): the page is fitted with
    // it, on its outer side as in the print. Through a State: the layout and the gestures read it.
    val margins = rememberQuranMargins(pagesReady)
    val marginShare by rememberUpdatedState(quranPageMarginShare(margins, bitmap, textScale))
    LaunchedEffect(scale, active) { if (active) fns.onZoomChanged(scale > 1.01f) }
    /** Fitted whole, the page and its margin fill the view, the reader's whole height, but for [QuranPageGap] (quranPageFit). */
    fun fit(image: QuranPageArt): Float = quranPageFit(
        size.width.toFloat(), size.height.toFloat(), image.width.toFloat(), image.height.toFloat(), marginShare, fillsWidth,
        with(density) { QuranPageGap.toPx() },
    ) * printedScale
    /**
     * Fitted with its margin, how far across the page lies from the middle of the view, unzoomed: toward its inner side,
     * its margin beside it (quranPageSideShift). [offset] and the zoom count from the middle of the two.
     */
    fun sideShift(image: QuranPageArt): Float =
        quranPageSideShift(image.width * fit(image), marginShare, margins?.onRight(page.number) ?: true)
    /**
     * Fitted whole, how far above the middle of the view the page rests: just enough for what can come over its foot
     * never to cover it, nor the header its head. It does not depend on what is shown, so that showing it never moves
     * the page. A page too tall for that (a tablet's page fills its height) shares what room there is between them, as
     * they share it; one taller than the view rests with its top on the view's top (restY).
     */
    fun restRaise(image: QuranPageArt): Float {
        if (fillsWidth || size.height == 0) return 0f
        val spare = size.height - image.height * fit(image)
        if (spare <= 0f) return 0f
        val head = fns.headRoomPx().toFloat()
        val foot = fns.footRoomPx().toFloat()
        val top = if (spare >= head + foot) (spare / 2f).coerceIn(head, spare - foot) else spare * head / (head + foot)
        return spare / 2f - top
    }
    val raise = bitmap?.let { restRaise(it) } ?: 0f
    // Its own function: this one is past 256 registers, where D8 loses reads of parameters (d8 lost register).
    val rows = rememberQuranPageRows(bitmap, textScale, rowPlaces, page.number, active, drawnShown)
    val rowsWanted = rows.wanted
    val rowsArt = rows.art
    val showsRows = rowsArt != null
    // In front, the pages beside it wait for its bitmap, from before its file is read.
    val onFrontDrawn = rememberQuranFrontHold(page.assetPath, frameless, active && !failed && !missing && !rowsWanted)
    // In rows the same, for the rows of the pages beside it, from before its units are made.
    val onRowsFirstScreen = rememberQuranFrontRowsHold(page.assetPath, active && !failed && !missing && rowsWanted)
    // The cards over the page choose its foot or its head from where it lies: said as that changes, by the page in front.
    // In rows, none (the rows scroll what is chosen above the card); said again as the page comes back from them.
    val currentOnFrame by rememberUpdatedState(fns.onFrame)
    LaunchedEffect(active, fillWidth, bitmap, size, scale > 1.01f, raise, showsRows) {
        if (!active) return@LaunchedEffect
        val image = bitmap
        currentOnFrame(
            if (showsRows || image == null || fillWidth || scale > 1.01f || size.height == 0) Offset.Zero
            else (image.height * fit(image)).let { height -> Offset((size.height - height) / 2f - raise, height) },
        )
    }
    /**
     * How far below its centre the page rests: a page taller than the view rests with its top on the top of the
     * view. [offset] is counted from there, so that no offset is the page at rest.
     */
    fun restY(): Float {
        val image = bitmap ?: return 0f
        return ((image.height * fit(image) - size.height) / 2f).coerceAtLeast(0f)
    }
    // A fitted page lifts to clear the card. At full width the card is part of the scroll range instead.
    // Read again where the page is drawn: a page composed in the frame it comes into view, its size not yet known
    // here, is drawn lifted from that frame on.
    fun liftTarget(): Float = run {
        val image = bitmap
        if (image == null || fillWidth || scale > 1.01f || size.height == 0 || keepVisible.isEmpty()) 0f
        else {
            val f = fit(image)
            val height = image.height * f
            val top = (size.height - height) / 2f - restRaise(image)
            val bottom = top + keepVisible.maxOf { it.bottom } * height
            val first = top + keepVisible.minOf { it.top } * height
            val margin = with(density) { 16.dp.toPx() }
            val limit = size.height - fns.bottomInsetPx() - margin
            val needed = (-quranRevealScroll(first, bottom, fns.topInsetPx() + margin, limit, chosen = true)).coerceAtLeast(0f)
            val toTop = if (restAtTop) (top - fns.topInsetPx()).coerceAtLeast(0f) else 0f
            var by = maxOf(needed, toTop)
            // Lifted further for a verse low on the page, the view's top edge falls between two lines, never across one,
            // and never past the first line kept in view.
            if (by > toTop) {
                val edge = (fns.topInsetPx() - (top - by)) / height
                fns.lineAt(0.5f, edge)?.takeIf { it.top < edge && it.bottom > edge }?.let { line ->
                    by = minOf(by + (line.bottom - edge) * height, maxOf(by, first - fns.topInsetPx() - margin))
                }
            }
            by
        }
    }
    val targetLift = liftTarget()
    // Moves with the panel coming in or going, in view, as it was the frame before with its art measured. Out of view,
    // coming into view, or with its art just measured, it is at once where it rests: a page turned to, or a new question's
    // page, never slides into its place, nor up for the card it has just left. The rest raise does not move, and is read
    // by the gestures as it is now.
    val steady = onScreen && bitmap != null && size.height > 0
    val wasSteady = remember(page.number) { booleanArrayOf(false) }
    val glides = steady && wasSteady[0]
    SideEffect { wasSteady[0] = steady }
    val liftMotion = remember(page.number) { Animatable(targetLift) }
    LaunchedEffect(targetLift, glides) {
        if (glides) liftMotion.animateTo(targetLift, tween(QuranCardMillis, easing = FastOutSlowInEasing))
        else liftMotion.snapTo(targetLift)
    }
    val currentGlides by rememberUpdatedState(glides)
    val currentLiftTarget by rememberUpdatedState { liftTarget() }
    // Read where the page is drawn and touched, never here: a lift on its way would recompose the page each frame.
    val lift by remember(liftMotion) { derivedStateOf { if (currentGlides) liftMotion.value else currentLiftTarget() } }
    val restLift by rememberUpdatedState(raise)
    val chosen by rememberUpdatedState(keepVisible.isNotEmpty())
    val revealMargin by rememberUpdatedState(with(density) { 16.dp.toPx() })
    fun boundedOffset(value: Offset, zoom: Float): Offset {
        val image = bitmap ?: return Offset.Zero
        val f = fit(image)
        // Across, the page with its margin: zoomed in, the margin's marks can be brought into view too.
        val maxX = ((image.width * f * (1f + marginShare) * zoom - size.width) / 2f).coerceAtLeast(0f)
        val maxY = ((image.height * f * zoom - size.height) / 2f).coerceAtLeast(0f)
        val rest = restY()
        val card = currentRevealCard
        val room = card?.room
        val cardTop = card?.y
        val y = if (room != null && cardTop != null) {
            val height = image.height * f * zoom
            val top = (size.height - height) / 2f + rest - restLift - lift
            // Pull earlier lines below a raised card, or lift the last line above a bottom
            // card. Keep zero in range so opening either one never forces the page to move.
            val atFoot = cardTop == room.bottom
            val start = if (atFoot) room.head else cardTop + room.height + room.gap
            val end = if (atFoot) room.bottom - room.gap else room.foot
            quranOverlayScrollOffset(value.y, top, height, start.toFloat(), end.toFloat())
        } else if (fillsWidth && chosen && zoom <= 1.01f) {
            // Even a page shorter than the screen can extend behind the verse card. Start at its
            // actual centred position and let a drag continue from exactly where reveal stopped.
            val height = image.height * f
            val top = (size.height - height) / 2f + rest
            val inset = currentBottomInsetPx()
            val bottom = size.height - inset - if (inset > 0) revealMargin else 0f
            quranOverlayScrollOffset(value.y, top, height, 0f, bottom)
        } else if (scrollsBehindOverlay && !fillsWidth && zoom <= 1.01f) {
            val height = image.height * f
            val top = (size.height - height) / 2f + rest - restLift - lift
            quranOverlayScrollOffset(value.y, top, height, fns.topInsetPx().toFloat(), (size.height - currentBottomInsetPx()).toFloat())
        } else (value.y + rest).coerceIn(-maxY, maxY) - rest
        return Offset(value.x.coerceIn(-maxX, maxX), y)
    }
    /**
     * Zooms to [zoom] about [fixed], a point counted as [offset] is (from the middle of the page and its margin at rest),
     * which stays where it is; by default the middle of the view. Then moves the page by [pan].
     */
    fun zoomTo(zoom: Float, pan: Offset = Offset.Zero, fixed: Offset? = null) {
        val rest = restY()
        val ratio = zoom / scale
        val k = fixed ?: Offset(0f, -rest)
        offset = boundedOffset(k + (offset - k) * ratio + pan, zoom)
        scale = zoom
    }
    BackHandler(enabled = active && scale > 1.01f) { zoomTo(1f) }
    val scroll = rememberScrollableState { delta ->
        val before = offset.y
        offset = boundedOffset(Offset(offset.x, before + delta), scale)
        offset.y - before
    }
    suspend fun movePrintedPage(by: Float) {
        val start = offset.y
        val destination = boundedOffset(Offset(offset.x, start + by), scale).y
        if (abs(destination - start) < 1f) return
        scroll.scroll {
            animate(start, destination, animationSpec = tween(QuranCardMillis, easing = FastOutSlowInEasing)) { y, _ ->
                offset = Offset(offset.x, y)
            }
        }
    }
    // A new question gets its automatic placement; scrolling that question never closes or folds its card.
    // Closing the review restores the fitted page rather than leaving it panned off screen.
    LaunchedEffect(scrollBehindOverlay, keepVisible) {
        if (!fillWidth && scale <= 1.01f) {
            scroll.stopScroll(MutatePriority.PreventUserInput)
            offset = Offset.Zero
        }
    }
    val currentFling by rememberUpdatedState(ScrollableDefaults.flingBehavior())
    val scope = rememberCoroutineScope()
    /** Whether the touch under way stopped the page moving: then it is no tap. */
    val stoppedScroll = remember { booleanArrayOf(false) }
    /** The page still moves from a finger's fling: a touch stops it, and a verse asked for interrupts it. */
    val flinging = remember { booleanArrayOf(false) }
    // A page that fills the width scrolls to what must be seen. A verse chosen is kept clear of what comes over
    // the page, lifted past the page's end if need be, for as long as it is chosen. The verse recited is scrolled
    // to once each time it changes, and the found verse once a visit; then the reader's own scrolling stands, even
    // when a card that covered them closes or the recitation pauses.
    val following = bringIntoView.isNotEmpty()
    val target = when {
        chosen -> keepVisible
        following -> bringIntoView
        fillWidth -> marks.foundRects
        else -> emptyList()
    }
    /** The verse recited and the verse found last scrolled to on this visit to the page. */
    val shown = remember(page.number, fillWidth) { arrayOfNulls<List<QuranHighlightRect>>(2) }
    // Off the screen, the page goes back to its top, unzoomed, for its next visit: once the pager has left it, not
    // halfway through the swipe, and with a fling still going stopped first.
    LaunchedEffect(active, settled) {
        if (active || settled) return@LaunchedEffect
        scroll.stopScroll(MutatePriority.PreventUserInput)
        scale = 1f
        offset = Offset.Zero
        readingPosition.fromPrinted(0f)
        shown.fill(null)
    }
    LaunchedEffect(active, fillWidth, target, chosen, following, bitmap, scale > 1.01f, revealCard) {
        val image = bitmap
        // Played again after a pause, the recitation is followed again.
        if (!following) shown[0] = null
        if (!active || !fillWidth || image == null || scale > 1.01f || revealCard != null) return@LaunchedEffect
        val slot = if (following) 0 else 1
        val revealTarget = target.isNotEmpty() && (chosen || shown[slot] != target)
        suspend fun reveal(area: IntSize, inset: Int) {
            if (scale > 1.01f || area.height == 0) return
            // A verse asked for, chosen or found, stops a fling; the recitation followed gives way to it.
            if (revealTarget && flinging[0] && (chosen || !following)) scroll.stopScroll(MutatePriority.UserInput)
            val start = offset.y
            val by = if (revealTarget) {
                val pageHeight = image.height * fit(image)
                val top = (area.height - pageHeight) / 2f + restY() + start
                val first = top + target.minOf { it.top } * pageHeight
                val last = top + target.maxOf { it.bottom } * pageHeight
                if (!chosen) shown[slot] = target
                quranRevealScroll(first, last, revealMargin, area.height - inset - revealMargin, chosen)
            } else 0f
            // On dismissal only the excess scroll returns. Animate to the bounded destination so
            // the first frame doesn't snap to the new limit when the card shrinks or disappears.
            try {
                movePrintedPage(by)
            } catch (e: CancellationException) {
                currentCoroutineContext().ensureActive()
                // A finger on the page, or its fling, has the scroll: the page stays where the reader takes it.
            }
        }
        val view = snapshotFlow { size to currentBottomInsetPx() }.distinctUntilChanged()
        if (chosen) view.collectLatest { (area, inset) -> reveal(area, inset) }
        else view.first { (area, _) -> area.height > 0 }.let { (area, inset) -> reveal(area, inset) }
    }
    fun toScan(point: Offset): Pair<Float, Float>? {
        val image = bitmap ?: return null
        if (size.width == 0 || size.height == 0) return null
        // Undo the zoom, the pan or the scroll and the lift, then the letterboxing of the fitted scan.
        val f = fit(image)
        val x = .5f + (point.x - size.width / 2f - offset.x - sideShift(image) * scale) / (scale * image.width * f)
        val y = .5f + (point.y - size.height / 2f - offset.y - restY() + restLift + lift) / (scale * image.height * f)
        return if (x in 0f..1f && y in 0f..1f) x to y else null
    }
    /**
     * «مراجعة»: the piece of the text line under [point], on screen, a finger wide; null off the text. On the
     * text means where a touch would choose a verse outside «مراجعة».
     */
    fun erasedAt(point: Offset, at: Long): QuranErased? {
        val image = bitmap ?: return null
        val (x, y) = toScan(point) ?: return null
        val line = currentLineAt(x, y) ?: return null
        val reach = with(density) { QuranEraserWidth.toPx() } / 2f / (scale * image.width * fit(image))
        return QuranErased(x - reach, line.top, x + reach, line.bottom, at)
    }
    /**
     * «مراجعة»: adds [piece], cut out of the older pieces it overlaps. Overlapping pieces would add up while
     * fading, and the cover would come back all at once at the end; this way each point fades on the clock of
     * the last touch over it.
     */
    fun addErased(piece: QuranErased) {
        currentOnErased(currentVersesUnder(piece))
        val under = erased.filter { it.left < piece.right && piece.left < it.right && it.top < piece.bottom && piece.top < it.bottom }
        if (under.isNotEmpty()) {
            erased.removeAll(under)
            under.forEach { old ->
                if (old.left < piece.left) erased += QuranErased(old.left, old.top, piece.left, old.bottom, old.at)
                if (old.right > piece.right) erased += QuranErased(piece.right, old.top, old.right, old.bottom, old.at)
            }
        }
        erased += piece
    }
    /** «مراجعة»: erases every line the finger crossed from [from] to [to]; the piece under it waits for it to leave. */
    fun eraseAlong(from: Offset, to: Offset) {
        if (to == from) return
        val now = SystemClock.uptimeMillis()
        val step = with(density) { QuranEraserWidth.toPx() } / 4f
        val steps = ((to - from).getDistance() / step).toInt().coerceAtLeast(1)
        // Each line crossed becomes one piece, as wide as the way across it.
        (0 until steps).mapNotNull { erasedAt(from + (to - from) * (it / steps.toFloat()), now) }
            .groupBy { it.top to it.bottom }
            .forEach { (line, pieces) -> addErased(QuranErased(pieces.minOf { it.left }, line.first, pieces.maxOf { it.right }, line.second, now)) }
        erasingUnder = erasedAt(to, now)
    }
    /** «مراجعة»: the finger lifted; the piece it rested on starts its time now. */
    fun releaseEraser() {
        erasingUnder?.let { addErased(QuranErased(it.left, it.top, it.right, it.bottom, SystemClock.uptimeMillis())) }
        erasingUnder = null
    }
    fun numberAt(point: Offset): QuranVerseReference? = toScan(point)?.let { (x, y) ->
        currentNumberHoles.entries.firstOrNull { (_, hole) ->
            x in hole.left - QuranNumberTouchSlop..hole.right + QuranNumberTouchSlop &&
                y in hole.top - QuranNumberTouchSlop..hole.bottom + QuranNumberTouchSlop
        }?.key
    }
    /** The verse under [point], or else the surah whose heading is there. */
    fun targetAt(point: Offset): Pair<QuranVerseReference?, Int?> = toScan(point)?.let { (x, y) ->
        val verse = currentVerseAt(x, y)
        verse to (if (verse == null) currentHeadingAt(x, y) else null)
    } ?: (null to null)
    fun tap(point: Offset) {
        pressedVerse = null
        pressedHeading = null
        if (stoppedScroll[0]) return
        val numbered = numberAt(point)
        val (verse, heading) = targetAt(point)
        val covered = (numbered ?: verse)?.takeIf { it in currentMushafReview.covered }
        if (covered != null && artShown()) {
            currentOnTap(covered)
            return
        }
        if (currentErasing) {
            // Not before the page is drawn: its covers are not shown yet, nor what lies under them.
            if (!artShown()) return
            // «مراجعة»: a tap on a verse's number opens that verse; on the text it erases there, and only
            // there; off the text it is a tap on paper.
            val piece = if (numbered == null) erasedAt(point, SystemClock.uptimeMillis()) else null
            if (piece != null) addErased(piece) else currentOnTap(numbered)
            return
        }
        if (heading != null) currentOnHeading(heading) else currentOnTap(verse)
    }
    // «مراجعة»: erased pieces fade back, each on its own clock, in real time.
    LaunchedEffect(erased) {
        snapshotFlow { erased.isNotEmpty() }.collect {
            while (erased.isNotEmpty()) {
                withFrameMillis { }
                val now = SystemClock.uptimeMillis()
                eraseClock.longValue = now
                erased.removeAll { now - it.at >= QuranErasedMs + QuranEraseFadeMs }
            }
        }
    }
    LaunchedEffect(erasing, mushafReview.reviewing) {
        erased.clear()
        erasingUnder = null
    }
    /** Where the fingers of a pinch meet, on the view; not a number while no pinch is on. */
    val pinchAt = remember { floatArrayOf(Float.NaN, Float.NaN) }
    // A pinch keeps the place between the fingers under them, as photos do.
    val transform = rememberTransformableState { zoom, pan, _ ->
        val fixed = if (pinchAt[0].isNaN()) null
            else Offset(pinchAt[0] - size.width / 2f, pinchAt[1] - size.height / 2f - restY() + restLift + lift)
        zoomTo((scale * zoom).coerceIn(1f, 4f), pan, fixed)
    }
    // A text size above the page's (chosen in «حجم الخط», or the phone's large text): the redrawn page's words
    // rewrapped into rows that large, never a word cut, with the covers of «مراجعة» and the review over their words.
    val currentOnRows by rememberUpdatedState(fns.onRows)
    // In rows from the start: a page whose rows are being made is not a printed page, whose time in front would count it
    // read whole.
    LaunchedEffect(rowsWanted, bitmap != null) { if (bitmap != null) currentOnRows(rowsWanted) }
    DisposableEffect(Unit) { onDispose { currentOnRows(null) } }
    if (rowsArt != null) {
        // The printed page's zoom ends as the rows take over: Back and the page swipes are the rows' again, and the page
        // comes back at rest at the page's size.
        LaunchedEffect(Unit) { scale = 1f; offset = Offset.Zero }
        LaunchedEffect(active) { if (active) fns.onZoomChanged(false) }
        QuranPageRows(
            art = rowsArt, page = page, active = active, settled = settled, textScale = textScale, revealCard = revealCard,
            marks = marks, keepVisible = keepVisible, bringIntoView = bringIntoView, bringKey = bringKey,
            topInsetPx = fns.topInsetPx, bottomInsetPx = fns.bottomInsetPx, erasing = erasing, mushafReview = mushafReview,
            counting = active && countsRead, headingNames = headingNames, onTafsirPage = fns.onTafsirPage,
            readingPosition = readingPosition, onFirstScreen = onRowsFirstScreen, onErased = fns.onErased,
            onSwipePages = fns.onSwipePages, onRead = fns.onRead, onTap = fns.onTap, headingAt = fns.headingAt,
            headingRect = fns.headingRect, onHeading = fns.onHeading,
        )
        return
    }
    // Paper while its rows are made (13 Dec 2026): never the printed page, drawn whole for a moment and then replaced.
    if (rowsWanted) return
    // Drop any extra scroll room on dismissal at fitted and pinch sizes as well as full width.
    val hadRevealCard = remember(page.number) { booleanArrayOf(false) }
    LaunchedEffect(revealCard != null) {
        val closed = hadRevealCard[0] && revealCard == null
        hadRevealCard[0] = revealCard != null
        if (closed && (!fillsWidth || scale > 1.01f)) movePrintedPage(0f)
    }
    // Sample the transformed page once per reveal, never in response to the reader's own pan.
    LaunchedEffect(revealCard, revealCard?.room, size, bitmap, scale, marginShare) {
        val card = revealCard ?: return@LaunchedEffect
        val room = card.room ?: return@LaunchedEffect
        val image = bitmap ?: return@LaunchedEffect
        if (size.height == 0) return@LaunchedEffect
        val rects = fns.rectsOf(card.verse) + listOfNotNull(marks.numberHoles[card.verse])
        val height = image.height * fit(image) * scale
        val top = (size.height - height) / 2f + restY() - restLift - lift + offset.y
        val first = top + (rects.minOfOrNull { it.top } ?: 0f) * height
        val last = top + (rects.maxOfOrNull { it.bottom } ?: 0f) * height
        val line = (rects.maxOfOrNull { it.bottom - it.top } ?: 0f) * height
        val numbers = marks.numberHoles.values.map {
            (top + it.top * height).toInt()..(top + it.bottom * height).roundToInt()
        }
        val by = card.place(room, first, last, line, numbers)
        if (abs(by) >= 1f && rects.isNotEmpty()) movePrintedPage(by)
    }
    // The printed page opens at the reading position (the line read at the top, kept across sizes) and keeps it as it moves.
    LaunchedEffect(active, bitmap, fillWidth, printedScale) {
        val image = bitmap as? QuranPageArt.Vector ?: return@LaunchedEffect
        if (!active) return@LaunchedEffect
        snapshotFlow { size }.first { it.height > 0 }
        val crop = image.crop
        val cropTop = crop?.top ?: 0f
        val cropHeight = (crop?.bottom ?: 1f) - cropTop
        val y = (readingPosition.pageTop - cropTop) / cropHeight
        if (target.isEmpty() && scale <= 1.01f) {
            val height = image.height * fit(image)
            val baseTop = (size.height - height) / 2f + restY() - restLift - lift
            val anchoredY = if (y > 0f) fns.topInsetPx() - baseTop - y * height else offset.y
            offset = boundedOffset(Offset(offset.x, anchoredY), scale)
        }
        snapshotFlow {
            val height = image.height * fit(image) * scale
            val middle = size.height / 2f + restY() - restLift - lift + offset.y
            val top = if (height > 0f) (0.5f + (fns.topInsetPx() - middle) / height).coerceIn(0f, 1f) else 0f
            cropTop + top * cropHeight
        }.drop(1).collect { readingPosition.fromPrinted(it) }
    }
    LaunchedEffect(active, settled, mushafReview.restore, bitmap, size) {
        val restore = mushafReview.restore ?: return@LaunchedEffect
        if (!active || !settled || bitmap == null || size == IntSize.Zero) return@LaunchedEffect
        // Let the reader's insets return before clamping a saved pan to this viewport.
        withFrameNanos { }
        scroll.stopScroll(MutatePriority.PreventUserInput)
        scale = restore.zoom
        offset = boundedOffset(restore.pan, scale)
        currentMushafReview.onRestore()
    }
    Box(
        Modifier.fillMaxSize().background(Color.White).clip(RoundedCornerShape(2.dp))
            .onSizeChanged { size = it; offset = boundedOffset(offset, scale) }
            .semantics(mergeDescendants = true) {
                val zoomOut = if (fillWidth) "تصغير الصفحة" else "عرض الصفحة كاملة"
                customActions = listOf(CustomAccessibilityAction(if (scale > 1.01f) zoomOut else "تكبير الصفحة") {
                    zoomTo(if (scale > 1.01f) 1f else 2.5f)
                    true
                }) + headingNames.map { (surah, name) ->
                    // A double tap lands where TalkBack puts it, not on a heading: each one is an action of the page.
                    CustomAccessibilityAction("الاستماع إلى سورة $name أو تكرارها") { currentOnHeading(surah); true }
                } + listOfNotNull(tafsirPageAction(fns.onTafsirPage)) +
                    if (active) mushafReview.accessibilityActions(::mushafPosition) { currentOnTap(it) } else emptyList()
            }
            // A page that fills the width, or sits behind the review card: one finger scrolls it and flings it. Outside
            // the zoom, which sees each move first, it leaves a pinch to the zoom as soon as a second finger is down,
            // and a swipe to the pages once they take it; once it scrolls it keeps every move until the last finger
            // lifts, so neither can take the scroll over.
            .pointerInput(page.number) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    // A touch stops a page still flung, and is no tap then. A page scrolling by itself to a verse
                    // goes on, and the touch is a tap as any other; a drag would take the scroll from it.
                    stoppedScroll[0] = flinging[0]
                    if (stoppedScroll[0]) scope.launch { scroll.stopScroll(MutatePriority.UserInput) }
                    awaitPointerEvent(PointerEventPass.Final)
                    if (!scrollsVertically || scale > 1.01f) return@awaitEachGesture
                    val slop = viewConfiguration.touchSlop
                    var tracker = VelocityTracker().apply { addPointerInputChange(down) }
                    var moved = 0f
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed || change.isConsumed || event.changes.count { it.pressed } > 1) {
                            return@awaitEachGesture
                        }
                        tracker.addPointerInputChange(change)
                        moved += change.positionChangeIgnoreConsumed().y
                        if (abs(moved) > slop) { change.consume(); break }
                        // The pages take a swipe after this, in the same pass.
                        if (awaitPointerEvent(PointerEventPass.Final).changes.any { it.isConsumed }) return@awaitEachGesture
                    }
                    // The finger holds the page's scroll until it lifts, then its fling does: a verse to scroll to
                    // meanwhile gives way instead of moving the page under the finger.
                    val drag = Channel<Float>(Channel.UNLIMITED)
                    val release = CompletableDeferred<Float>()
                    scope.launch {
                        scroll.scroll(MutatePriority.UserInput) {
                            for (delta in drag) scrollBy(delta)
                            val velocity = release.await()
                            flinging[0] = true
                            try {
                                with(currentFling) { performFling(velocity) }
                            } finally {
                                flinging[0] = false
                            }
                        }
                    }
                    drag.trySend(moved - slop * sign(moved))
                    var pointer = down.id
                    var velocity = 0f
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            event.changes.forEach { it.consume() }
                            val change = event.changes.firstOrNull { it.id == pointer } ?: break
                            tracker.addPointerInputChange(change)
                            if (change.pressed) {
                                drag.trySend(change.positionChangeIgnoreConsumed().y)
                                continue
                            }
                            // Another finger still on the page carries the scroll on.
                            val other = event.changes.firstOrNull { it.pressed }
                            if (other == null) {
                                val most = viewConfiguration.maximumFlingVelocity
                                velocity = tracker.calculateVelocity(Velocity(most, most)).y
                                break
                            }
                            pointer = other.id
                            tracker = VelocityTracker().apply { addPointerInputChange(other) }
                        }
                    } finally {
                        drag.close()
                        release.complete(velocity)
                    }
                }
            }
            // The fingers' midpoint while two are down, for the zoom just below; nothing is consumed.
            .pointerInput(page.number) {
                awaitEachGesture {
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.changes.count { it.pressed } >= 2) event.calculateCentroid(useCurrent = true).let {
                            pinchAt[0] = it.x
                            pinchAt[1] = it.y
                        } else pinchAt[0] = Float.NaN
                    } while (event.changes.any { it.pressed })
                    pinchAt[0] = Float.NaN
                }
            }
            // Zoomed in, a swipe across toward a side of the page already in view goes on to the pages, as photos go on
            // to the next one: the zoom pans the page up to its side, and a swipe that way after it turns the page. Told
            // as the finger passes the slop, before the zoom just below takes the touch to pan; a hold before the move
            // leaves it to the eraser, and a second finger to the zoom.
            .pointerInput(page.number) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val image = bitmap
                    if (scale <= 1.01f || image == null) return@awaitEachGesture
                    // How far the page can move across from its middle either way; at a side in view, no further.
                    val room = ((image.width * fit(image) * (1f + marginShare) * scale - size.width) / 2f).coerceAtLeast(0f)
                    val leftShown = offset.x >= room - 1f
                    val rightShown = offset.x <= -room + 1f
                    var tracker = VelocityTracker().apply { addPointerInputChange(down) }
                    var pressed = down
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed || change.isConsumed || event.changes.count { it.pressed } != 1) {
                            return@awaitEachGesture
                        }
                        tracker.addPointerInputChange(change)
                        pressed = change
                        val way = change.position - down.position
                        if (way.getDistance() < viewConfiguration.touchSlop) continue
                        if (change.uptimeMillis - down.uptimeMillis > viewConfiguration.longPressTimeoutMillis) return@awaitEachGesture
                        if (abs(way.x) <= abs(way.y) || !(if (way.x > 0f) leftShown else rightShown)) return@awaitEachGesture
                        break
                    }
                    // The pages follow the finger and fling as their own drag would, as from the eraser's fast swipe
                    // (quranEraserTouch): the first move catches up with the finger, past their slop.
                    pressed.consume()
                    val moves = Channel<Float>(Channel.UNLIMITED)
                    val release = CompletableDeferred<Float>()
                    currentOnSwipePages(moves, release)
                    val dx = pressed.position.x - down.position.x
                    moves.trySend(dx - sign(dx) * minOf(abs(dx), viewConfiguration.touchSlop))
                    var pointer = pressed.id
                    var velocity = 0f
                    try {
                        var takenBack = false
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == pointer }
                            // The system taking the touch back: no fling, the pages settle on the nearest page.
                            takenBack = change != null && !change.pressed && change.isConsumed
                            event.changes.forEach { it.consume() }
                            if (change == null || takenBack) break
                            tracker.addPointerInputChange(change)
                            if (change.pressed) {
                                moves.trySend(change.positionChangeIgnoreConsumed().x)
                                continue
                            }
                            // Another finger still on the page carries the swipe on, as it does the pages' own drag.
                            val other = event.changes.firstOrNull { it.pressed } ?: break
                            pointer = other.id
                            tracker = VelocityTracker().apply { addPointerInputChange(other) }
                        }
                        if (!takenBack) {
                            val most = viewConfiguration.maximumFlingVelocity
                            velocity = tracker.calculateVelocity(Velocity(most, most)).x
                        }
                    } finally {
                        moves.close()
                        release.complete(velocity)
                    }
                }
            }
            .transformable(transform, canPan = { scale > 1.01f })
            // Pinching zooms, as in a photo; a double tap is two taps, so that a tap acts at its release.
            .pointerInput(page.number) {
                detectTapGestures(
                    onPress = { point ->
                        // The verse shows as pressed under the finger, until the tap acts or the touch becomes a swipe.
                        // «مراجعة» shows nothing while pressed: the eraser acts at the release.
                        if (currentErasing || stoppedScroll[0] || !currentPressShows) return@detectTapGestures
                        val (verse, heading) = targetAt(point)
                        pressedVerse = verse
                        pressedHeading = heading
                        if (!tryAwaitRelease()) { pressedVerse = null; pressedHeading = null }
                    },
                    onTap = ::tap,
                )
            }
            // Innermost: the eraser's touch (see quranEraserTouch).
            .pointerInput(page.number) {
                quranEraserTouch(object : QuranEraserTarget {
                    // Not before the page is drawn: nothing to show under the cover yet.
                    override val erasing get() = (currentErasing || currentMushafReview.covered.isNotEmpty()) && artShown()
                    override val stopped get() = stoppedScroll[0]
                    override fun onCover(point: Offset) =
                        toScan(point)?.let { (x, y) -> currentHiddenRects.any { x in it.left..it.right && y in it.top..it.bottom } } == true
                    override fun onNumber(point: Offset) = numberAt(point)?.let { currentErasing || it in currentMushafReview.covered } == true
                    // A page that can move, zoomed, across the width or behind a card, pans or scrolls before
                    // the hold; a drag sideways across the width is judged as on a page fitted whole.
                    override fun leavesDrag(way: Offset) = scale > 1.01f || (scrollsVertically && abs(way.y) > abs(way.x))
                    override fun start(point: Offset): Boolean {
                        val piece = erasedAt(point, 0L) ?: return false
                        erasingUnder = piece
                        currentOnErased(currentVersesUnder(piece))
                        return true
                    }
                    override fun along(from: Offset, to: Offset) = eraseAlong(from, to)
                    override fun release() = releaseEraser()
                    override fun swipePages(moves: ReceiveChannel<Float>, release: Deferred<Float>) = currentOnSwipePages(moves, release)
                }, haptics)
            },
        contentAlignment = Alignment.Center,
    ) {
        val loaded = bitmap
        when {
            loaded != null -> Box(
                Modifier
                    .layout { measurable, constraints ->
                        // Filling the width, the page is taller than the view: laid out whole about its middle,
                        // the view shows the part [offset] brings into it.
                        val width = constraints.maxWidth
                        val scaledWidth: Int
                        val scaledHeight: Int
                        if (fillWidth) {
                            // A phone on its side: the page and its margin fill the width together (see fit).
                            val across = width / (1f + marginShare)
                            val height = maxOf(constraints.maxHeight, ceil(across * loaded.height / loaded.width.toFloat()).toInt())
                            scaledWidth = (across * printedScale).roundToInt()
                            scaledHeight = (height * printedScale).roundToInt()
                        } else {
                            // Fitted whole, the page with its margin fills the view (see fit), from these constraints:
                            // the size the view is given before it is known to the page.
                            val f = quranPageFit(
                                width.toFloat(), constraints.maxHeight.toFloat(), loaded.width.toFloat(), loaded.height.toFloat(),
                                marginShare, false, QuranPageGap.toPx(),
                            ) * printedScale
                            scaledWidth = (loaded.width * f).roundToInt()
                            scaledHeight = (loaded.height * f).roundToInt()
                        }
                        // Toward its inner side, its margin beside it (see sideShift): in place from the first frame.
                        val side = quranPageSideShift(scaledWidth.toFloat(), marginShare, margins?.onRight(page.number) ?: true)
                        val placeable = measurable.measure(Constraints.fixed(scaledWidth, scaledHeight))
                        layout(width, constraints.maxHeight) {
                            placeable.place((width - scaledWidth) / 2 + side.roundToInt(), (constraints.maxHeight - scaledHeight) / 2)
                        }
                    }
                    .graphicsLayer {
                        scaleX = scale; scaleY = scale
                        // Zoomed about the middle of the page and its margin, from where [offset] counts.
                        transformOrigin = TransformOrigin(0.5f - quranPageSideShift(1f, marginShare, margins?.onRight(page.number) ?: true), 0.5f)
                        // A cached page draws on the first layout, before composition receives its measured size.
                        // Read its resting position here so that first frame is already in its final place.
                        translationX = offset.x; translationY = offset.y + restY() - restRaise(loaded) - lift
                    },
            ) {
                val pageLabel = "${quranPageLabel(page.number)} ${page.surahNames.joinToString("، ")}"
                when (loaded) {
                    // Sharp at any zoom: the part in view is drawn again from the outlines once a zoom settles. Its
                    // movement is watched there, not read here: a scroll or a lift would recompose the page each frame.
                    is QuranPageArt.Drawn -> QuranFontCanvas(
                        loaded, pageLabel, zoomed = scale > 1.01f, moved = { Triple(scale, offset, lift) },
                        detail = sharpDetail, onShown = { drawnShown = true }, front = active, onDrawn = onFrontDrawn,
                        margins = if (marginShare > 0f) margins else null, scan = page.number,
                    )
                }
                val pressedRects = pressedVerse?.let(fns.rectsOf) ?: listOfNotNull(pressedHeading?.let(fns.headingRect))
                val mask = if (!erasing && mushafReview.covered.isNotEmpty()) QuranMushafReadingMask else QuranReviewMask
                Canvas(Modifier.fillMaxSize()) {
                    // Nothing over a page not drawn yet: covers and number holes over blank paper.
                    if (!artShown()) return@Canvas
                    val f = minOf(this.size.width / loaded.width, this.size.height / loaded.height)
                    val imageWidth = loaded.width * f
                    val imageHeight = loaded.height * f
                    val origin = Offset((this.size.width - imageWidth) / 2f, (this.size.height - imageHeight) / 2f)
                    fun boundsOf(rect: QuranHighlightRect) = Rect(
                        origin.x + rect.left * imageWidth, origin.y + rect.top * imageHeight,
                        origin.x + rect.right * imageWidth, origin.y + rect.bottom * imageHeight,
                    )
                    fun tint(rects: List<QuranHighlightRect>, color: Color) = rects.forEach { rect ->
                        drawRoundRect(
                            color = color,
                            topLeft = origin + Offset(rect.left * imageWidth, rect.top * imageHeight),
                            size = Size((rect.right - rect.left) * imageWidth, (rect.bottom - rect.top) * imageHeight),
                            cornerRadius = CornerRadius(3.dp.toPx()), blendMode = BlendMode.Multiply,
                        )
                    }
                    fun drawVerseMarks() {
                        // The underline marks a review point. A pressed verse shows only as pressed.
                        marks.hifzRects.filterNot { it in pressedRects }.forEach { rect ->
                            val topLeft = origin + Offset(rect.left * imageWidth, rect.top * imageHeight)
                            val box = Size((rect.right - rect.left) * imageWidth, (rect.bottom - rect.top) * imageHeight)
                            drawRoundRect(QuranHifzViolet.copy(alpha = 0.16f), topLeft, box, CornerRadius(3.dp.toPx()), blendMode = BlendMode.Multiply)
                            val stroke = 2.dp.toPx()
                            val inset = 3.dp.toPx().coerceAtMost(box.width / 4f)
                            val y = topLeft.y + box.height - stroke / 2f
                            drawLine(QuranHifzViolet, Offset(topLeft.x + inset, y), Offset(topLeft.x + box.width - inset, y), stroke, cap = StrokeCap.Round)
                        }
                        tint(marks.foundRects, QuranFoundColor)
                        tint(marks.highlightRects, Color(0x5266BB6A))
                        tint((marks.selectedRects + pressedRects).distinct(), Color(0x5200695C))
                    }
                    // «مراجعة»: the cover, and the page painted back over it where the finger erased it.
                    if (marks.hiddenRects.isEmpty()) {
                        drawVerseMarks()
                    } else {
                        // The verse number stays readable through its hole, without a tint from the hidden verse. Its
                        // rectangles out to whole pixels: the cover below fills whole pixels, and a tint's smoothed edge
                        // would show as a sliver beside it wherever the page does not lie on whole pixels.
                        val covered = Path().apply {
                            marks.hiddenRects.forEach { rect ->
                                val b = boundsOf(rect)
                                addRect(Rect(floor(b.left), floor(b.top), ceil(b.right), ceil(b.bottom)))
                            }
                        }
                        clipPath(covered, ClipOp.Difference) { drawVerseMarks() }
                        val holes = Path().apply {
                            marks.numberHoles.values.forEach { addOval(boundsOf(it)) }
                        }
                        // Each rectangle filled through a clip, which snaps to whole pixels as the erased pieces do: a
                        // smoothed edge would leave a faint line of cover along the top or bottom of a piece.
                        clipPath(holes, ClipOp.Difference) {
                            marks.hiddenRects.forEach { rect ->
                                val bounds = boundsOf(rect)
                                clipRect(bounds.left, bounds.top, bounds.right, bounds.bottom) {
                                    drawRect(if (rect in marks.askedRects) QuranAskedMask else mask)
                                }
                            }
                        }
                        // The page where QuranFontCanvas draws it, rounded as it rounds, so that it lines up to the pixel.
                        // Its pieces are clipped to rectangles, which are not smoothed: pieces that meet leave no seam.
                        val scanSize = IntSize(imageWidth.roundToInt(), imageHeight.roundToInt())
                        val scanAt = IntOffset(
                            ((this.size.width.roundToInt() - scanSize.width) / 2f).roundToInt(),
                            ((this.size.height.roundToInt() - scanSize.height) / 2f).roundToInt(),
                        )
                        fun uncover(piece: QuranErased, amount: Float) = clipRect(
                            origin.x + piece.left * imageWidth, origin.y + piece.top * imageHeight,
                            origin.x + piece.right * imageWidth, origin.y + piece.bottom * imageHeight,
                        ) {
                            // Zoomed, the part in view drawn sharp, where QuranFontCanvas draws it: the words erased
                            // are as sharp as the page around them. The page's bitmap only beside it, each drawn once
                            // at the fade's alpha (one over the other would fade twice).
                            val sharp = sharpDetail.value
                            if (scale > 1.01f && sharp != null) {
                                val k = scanSize.width / loaded.width.toFloat()
                                val (r, image) = sharp
                                val at = IntOffset((scanAt.x + r.left * k).roundToInt(), (scanAt.y + r.top * k).roundToInt())
                                val extent = IntSize((r.width * k).roundToInt().coerceAtLeast(1), (r.height * k).roundToInt().coerceAtLeast(1))
                                clipRect(
                                    at.x.toFloat(), at.y.toFloat(), (at.x + extent.width).toFloat(), (at.y + extent.height).toFloat(),
                                    ClipOp.Difference,
                                ) { drawQuranArt(loaded, scanAt, scanSize, amount) }
                                drawImage(image, dstOffset = at, dstSize = extent, alpha = amount)
                            } else drawQuranArt(loaded, scanAt, scanSize, amount)
                        }
                        // Clear until its time is up, then fading back; the piece under the finger waits for it to leave.
                        val now = eraseClock.longValue
                        erased.forEach { piece ->
                            val amount = 1f - ((now - piece.at - QuranErasedMs).toFloat() / QuranEraseFadeMs).coerceIn(0f, 1f)
                            if (amount > 0f) uncover(piece, amount)
                        }
                        erasingUnder?.let { uncover(it, 1f) }
                        // The verse asked: its cover outlined by a fine solid line, a cover, not a selection.
                        marks.askedRects.forEach { rect ->
                            drawRoundRect(
                                QuranHifzViolet.copy(alpha = 0.8f), origin + Offset(rect.left * imageWidth, rect.top * imageHeight),
                                Size((rect.right - rect.left) * imageWidth, (rect.bottom - rect.top) * imageHeight), CornerRadius(3.dp.toPx()),
                                style = Stroke(1.dp.toPx()),
                            )
                        }
                    }
                }
            }
            failed -> QuranPageFailed(onRetry = { attempt++ })
            missing -> Unit
            else -> CircularProgressIndicator()
        }
        if (active && loaded != null && artShown()) QuranMushafReviewButtons(
            mushafReview.offers, Modifier.matchParentSize(), fns.topInsetPx, fns.bottomInsetPx,
            coversFor = { verse ->
                val factor = fit(loaded) * scale
                val width = loaded.width * factor
                val height = loaded.height * factor
                val left = (size.width - width) / 2f + offset.x + sideShift(loaded) * scale
                val top = (size.height - height) / 2f + offset.y + restY() - restLift - lift
                val number = currentNumberHoles[verse]
                fns.rectsOf(verse).map { line ->
                    val rect = line.reviewButtonArea(number)
                    androidx.compose.ui.geometry.Rect(
                        left + rect.left * width, top + rect.top * height,
                        left + rect.right * width, top + rect.bottom * height,
                    )
                }
            },
            onReview = { currentMushafReview.onReview(it, mushafPosition()) },
        )
    }
}

/**
 * [QuranPageImage]'s page in rows (large text). Its own composable: inside [QuranPageImage] this call took D8 past 256
 * registers, which loses parameter reads in debug builds (check-dex-lost-params.py).
 */
@Composable
private fun QuranPageRows(
    art: QuranRowsArt,
    page: QuranPage,
    active: Boolean,
    settled: Boolean,
    textScale: Float,
    revealCard: QuranRevealCard?,
    marks: QuranPageMarks,
    keepVisible: List<QuranHighlightRect>,
    bringIntoView: List<QuranHighlightRect>,
    bringKey: Int,
    topInsetPx: () -> Int,
    bottomInsetPx: () -> Int,
    erasing: Boolean,
    mushafReview: QuranMushafReviewControls,
    counting: Boolean,
    headingNames: Map<Int, String>,
    onTafsirPage: (() -> Unit)?,
    readingPosition: QuranReadingPosition,
    onFirstScreen: () -> Unit,
    onErased: (Set<QuranVerseReference>) -> Unit,
    onSwipePages: (moves: ReceiveChannel<Float>, release: Deferred<Float>) -> Unit,
    onRead: (Set<QuranVerseReference>) -> Unit,
    onTap: (QuranVerseReference?) -> Unit,
    headingAt: (x: Float, y: Float) -> Int?,
    headingRect: (Int) -> QuranHighlightRect?,
    onHeading: (Int) -> Unit,
) {
    // The rows' gesture detectors outlive recompositions: they must call the newest callbacks.
    val currentOnErased by rememberUpdatedState(onErased)
    val currentOnSwipePages by rememberUpdatedState(onSwipePages)
    val currentOnRead by rememberUpdatedState(onRead)
    val currentOnTap by rememberUpdatedState(onTap)
    val currentHeadingAt by rememberUpdatedState(headingAt)
    val currentOnHeading by rememberUpdatedState(onHeading)
    QuranReflowView(
        art = art,
        label = "${quranPageLabel(page.number)} ${page.surahNames.joinToString("، ")}",
        active = active,
        settled = settled,
        magnification = textScale,
        revealCard = revealCard,
        highlightRects = marks.highlightRects,
        foundRects = marks.foundRects,
        hifzRects = marks.hifzRects,
        selectedRects = marks.selectedRects,
        // Kept in view as long as asked, clear of what covers the foot; brought into view once each time it changes
        // (the verse recited while followed, a surah's heading just opened); the verse found once a visit (the rows
        // read foundRects for that), as the page filling the width does.
        keepVisible = keepVisible,
        bringIntoView = bringIntoView,
        bringKey = bringKey,
        topInsetPx = topInsetPx,
        bottomInsetPx = bottomInsetPx,
        hiddenRects = marks.hiddenRects,
        askedRects = marks.askedRects,
        erasing = erasing,
        onErased = { currentOnErased(it) },
        mushafReview = mushafReview,
        onSwipePages = { moves, release -> currentOnSwipePages(moves, release) },
        counting = counting,
        onRead = { currentOnRead(it) },
        onTap = { currentOnTap(it) },
        // A heading opens its surah's card only where the printed page's would: a tap at its middle there.
        onHeading = { surah ->
            val opens = headingRect(surah)?.let { r -> currentHeadingAt((r.left + r.right) / 2f, (r.top + r.bottom) / 2f) }
            if (opens != null) currentOnHeading(opens) else currentOnTap(null)
        },
        headingNames = headingNames,
        onTafsirPage = onTafsirPage,
        readingPosition = readingPosition,
        onFirstScreen = onFirstScreen,
    )
}

/**
 * A page that could not be drawn: the notice and the button to try again. Its own composable: inside [QuranPageImage]
 * its text's call took D8 past 256 registers, which loses parameter reads in debug builds (check-dex-lost-params.py).
 */
@Composable
private fun QuranPageFailed(onRetry: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("تعذّر عرض الصفحة.", color = TextMuted)
        TextButton(onClick = onRetry) { Text("أعد المحاولة") }
    }
}

/**
 * «مراجعة»: what the eraser's touch acts on, the printed page or its words rewrapped ([QuranReflowView]). The points are
 * on the view the touch came down on.
 */
internal interface QuranEraserTarget {
    /** «مراجعة», or the review's cover until «أظهر»: the finger erases. */
    val erasing: Boolean
    /** The touch came down on a page still moving, which it stopped: no tap, no stroke. */
    val stopped: Boolean
    /** Covered text under [point]: a swipe from there is the eraser's to judge. */
    fun onCover(point: Offset): Boolean
    /** A verse's number under [point], which a tap opens. */
    fun onNumber(point: Offset): Boolean
    /** A drag along [way], before the hold, that the page takes itself: a pan, a scroll. */
    fun leavesDrag(way: Offset): Boolean
    /** The stroke begins at [point]: the piece under the finger is erased and reported; false off the text. */
    fun start(point: Offset): Boolean
    /** Erases every line the finger crossed from [from] to [to]; the piece under it waits for it to leave. */
    fun along(from: Offset, to: Offset)
    /** The finger lifted; the piece it rested on starts its time now. */
    fun release()
    /** A fast swipe over the cover, for the pages to follow: see QuranPageImage's onSwipePages. */
    fun swipePages(moves: ReceiveChannel<Float>, release: Deferred<Float>)
}

/**
 * «مراجعة»: the eraser's touch on [target], its innermost pointer input, so that a drag starting on covered text claims
 * its first move past slop before the pager, a scroll or a zoom can take it, and holds it while its speed is judged: a
 * fast swipe turns the pages from here, a slow one erases. A swipe from a verse's number is judged the same: the next
 * verse starts right after it. Margins and visible text leave navigation to the pages at any speed; a second finger
 * before activation leaves the gesture to pinch zoom.
 */
internal suspend fun PointerInputScope.quranEraserTouch(target: QuranEraserTarget, haptics: HapticFeedback) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            // The pages take a touch as it comes down only while they still move: it catches them, and is theirs.
            if (down.isConsumed || !target.erasing || target.stopped) return@awaitEachGesture
            val onNumber = target.onNumber(down.position)
            if (!onNumber && !target.onCover(down.position)) return@awaitEachGesture
            if (currentEvent.changes.count { it.pressed } != 1) return@awaitEachGesture
            var tracker = VelocityTracker().apply { addPointerInputChange(down) }
            var pressed = down
            var cancelled = false
            var moved = false
            /** Follows the finger until it passes the slop (moved), or lifts or is taken (cancelled). */
            suspend fun AwaitPointerEventScope.awaitSlop() {
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id }
                    if (change == null || !change.pressed || event.changes.any { it.isConsumed } ||
                        event.changes.count { it.pressed } != 1 || !target.erasing) {
                        cancelled = true
                        return
                    }
                    tracker.addPointerInputChange(change)
                    pressed = change
                    // Past the slop as the pages count it, never later than them.
                    if ((change.position - down.position).getDistance() >= viewConfiguration.touchSlop) {
                        moved = true
                        return
                    }
                    if (awaitPointerEvent(PointerEventPass.Final).changes.any { it.isConsumed }) {
                        cancelled = true
                        return
                    }
                }
            }
            // Keep tap-to-peek and hold-to-peek: after a hold, every move erases, at any speed. A move before
            // it is a swipe, judged below.
            withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) { awaitSlop() }
            if (cancelled || !target.erasing) return@awaitEachGesture
            if (onNumber && !moved) {
                // A hold on a verse's number lifted where it is is a slow tap, which opens the verse at its
                // release; only a move after it erases.
                awaitSlop()
                if (cancelled || !target.erasing) return@awaitEachGesture
                moved = false
            }
            if (moved) {
                // A page that can move pans or scrolls under a drag that comes before the hold.
                if (target.leavesDrag(pressed.position - down.position)) return@awaitEachGesture
                // The eraser holds the swipe, the pages never seeing it, and judges it on its mean speed across
                // the page from here, at the first move that has gone far enough or late enough to tell. Only a
                // swipe more across than up or down can turn a page: a steeper stroke erases at any speed.
                pressed.consume()
                val from = pressed
                val flick = QuranPageFlickSpeed.toPx() / 1000f
                fun fast(change: PointerInputChange): Boolean {
                    val way = change.position - from.position
                    return abs(way.x) >= abs(way.y) && abs(way.x) >= flick * (change.uptimeMillis - from.uptimeMillis)
                }
                var fastSwipe = false
                var lifted = false
                var pinched = false
                // Judged on the moves' own times, which come a frame apart: a finger at rest sends none, and
                // is slow once twice that time has gone by.
                withTimeoutOrNull(QuranSwipeJudgeMs * 2) {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        // A lift that comes already consumed is the system taking the touch back (a back
                        // gesture, a call): no flick, no stroke. The eraser sees a real one first.
                        if (change == null || !target.erasing || !change.pressed && change.isConsumed) {
                            cancelled = true
                            break
                        }
                        if (event.changes.count { it.pressed } > 1) {
                            event.changes.forEach { it.consume() }
                            pinched = true
                            break
                        }
                        tracker.addPointerInputChange(change)
                        change.consume()
                        pressed = change
                        if (!change.pressed) {
                            lifted = true
                            break
                        }
                        if (change.uptimeMillis - from.uptimeMillis >= QuranSwipeJudgeMs ||
                            (change.position - from.position).getDistance() >= flick * QuranSwipeJudgeMs) {
                            fastSwipe = fast(change)
                            break
                        }
                    }
                }
                if (cancelled || !target.erasing) return@awaitEachGesture
                if (pinched) {
                    // A second finger: the zoom gave this touch up when its first move was taken, and the pages
                    // must not drag a pinch. Nothing acts on it.
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        event.changes.forEach { it.consume() }
                    } while (event.changes.any { it.pressed })
                    return@awaitEachGesture
                }
                val most = viewConfiguration.maximumFlingVelocity
                // Lifted while judged, a flick across the page turns it too.
                val flicked = lifted && tracker.calculateVelocity(Velocity(most, most)).let { v ->
                    abs(v.x) >= abs(v.y) && abs(v.x) >= flick * 1000f
                }
                if (fastSwipe || flicked) {
                    // Fast: the pages follow the finger and fling as their own drag would, with every move
                    // the finger made in the speed; the first move catches up with it, past their slop.
                    val moves = Channel<Float>(Channel.UNLIMITED)
                    val release = CompletableDeferred<Float>()
                    target.swipePages(moves, release)
                    val dx = pressed.position.x - down.position.x
                    moves.trySend(dx - sign(dx) * minOf(abs(dx), viewConfiguration.touchSlop))
                    var pointer = pressed.id
                    var velocity = 0f
                    try {
                        var takenBack = false
                        while (!lifted) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == pointer }
                            // The system taking the touch back: no fling, the pages settle on the nearest page.
                            takenBack = change != null && !change.pressed && change.isConsumed
                            event.changes.forEach { it.consume() }
                            if (change == null || takenBack) break
                            tracker.addPointerInputChange(change)
                            if (change.pressed) {
                                moves.trySend(change.positionChangeIgnoreConsumed().x)
                                continue
                            }
                            // Another finger still on the page carries the swipe on, as it does their own drag.
                            val other = event.changes.firstOrNull { it.pressed } ?: break
                            pointer = other.id
                            tracker = VelocityTracker().apply { addPointerInputChange(other) }
                        }
                        if (!takenBack) velocity = tracker.calculateVelocity(Velocity(most, most)).x
                    } finally {
                        moves.close()
                        release.complete(velocity)
                    }
                    return@awaitEachGesture
                }
            } else if (currentEvent.changes.count { it.pressed } != 1) return@awaitEachGesture
            if (!target.start(down.position)) return@awaitEachGesture
            currentEvent.changes.forEach { it.consume() }
            if (!pressed.pressed) {
                // A short, slow stroke, already lifted: erased, and its time starts now.
                target.along(down.position, pressed.position)
                target.release()
                return@awaitEachGesture
            }
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            target.along(down.position, pressed.position)
            // Nothing else acts on what is left of this gesture, not even another finger.
            var finger: Offset? = pressed.position
            try {
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    event.changes.forEach { it.consume() }
                    val from = finger ?: continue
                    val change = event.changes.firstOrNull { it.id == pressed.id }
                    if (change != null && change.pressed) {
                        target.along(from, change.position)
                        finger = change.position
                    } else {
                        target.release()
                        finger = null
                    }
                } while (event.changes.any { it.pressed })
            } finally {
                if (finger != null) target.release()
            }
        }
}

/**
 * Keeps [content] built and measured while hidden, but not placed: it is neither drawn nor touched and
 * takes no room. Showing it only places it, sliding up and fading in with the page that makes room.
 */
@Composable
private fun QuranCardSlot(shown: Boolean, slide: Boolean = true, content: @Composable () -> Unit) {
    val appear = remember { Animatable(if (shown) 1f else 0f) }
    LaunchedEffect(shown) {
        if (shown) appear.animateTo(1f, tween(QuranCardMillis, easing = FastOutSlowInEasing)) else appear.snapTo(0f)
    }
    Box(
        // Hidden, it keeps no keyboard focus: a key would press a button nobody sees.
        Modifier.focusProperties { canFocus = shown }.layout { measurable, constraints ->
            val placeable = measurable.measure(constraints)
            if (!shown) layout(placeable.width, 0) {}
            else layout(placeable.width, placeable.height) {
                placeable.placeWithLayer(0, 0) {
                    alpha = appear.value
                    translationY = if (slide) (1f - appear.value) * placeable.height / 3f else 0f
                }
            }
        },
    ) { content() }
}

internal fun quranNumber(value: Int): String = value.toString()

internal fun quranInputNumber(value: String): Int? = value.trim()
    .map { c -> c.digitToIntOrNull()?.digitToChar() ?: c }.joinToString("").toIntOrNull()

internal fun quranPageLabel(scan: Int): String = "صفحة${HifzReminder.NB}${quranShortPageLabel(scan)}"

/** The printed page's number alone, «3» on scan 2. */
internal fun quranShortPageLabel(scan: Int): String = quranNumber(scan + 1)

@Composable
internal fun QuranPanelHeader(title: String, onDismiss: () -> Unit, action: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = AppStrongAccent)
        action?.invoke()
        IconButton(onClick = onDismiss) { Icon(painterResource(R.drawable.ic_adhkar_close), "إغلاق") }
    }
}
