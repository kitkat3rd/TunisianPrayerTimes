package com.tunisianprayertimes.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tunisianprayertimes.R
import com.tunisianprayertimes.quran.QuranPlayAction
import com.tunisianprayertimes.quran.QuranVerseReference
import com.tunisianprayertimes.quran.audio.QuranListening
import com.tunisianprayertimes.quran.audio.isPointListening
import com.tunisianprayertimes.quran.audio.QuranPlaybackState
import com.tunisianprayertimes.quran.audio.QuranSleep
import com.tunisianprayertimes.quran.audio.QuranSpeeds
import com.tunisianprayertimes.quran.audio.QuranSurahRecording
import com.tunisianprayertimes.quran.hifz.HifzReminder
import com.tunisianprayertimes.quran.quranVerseLabel
import com.tunisianprayertimes.ui.theme.*
import java.util.Locale
import kotlin.math.abs

/** What the expanded player asks the reader to do. */
internal interface QuranPlayerActions {
    fun play()
    fun previous()
    fun next()
    fun skipBy(deltaMs: Long)
    fun hold(deltaMs: Long?)
    fun seekVerse(ayah: Int)
    fun close()
    /** «ماذا تريد أن تكرّر؟»; during a drill, ends the drill. */
    fun repeat()
    fun collapse()
    fun reciter()
    fun listening(change: (QuranListening) -> QuranListening)
    fun sleep(kind: QuranSleep.Kind?, minutes: Int = 0)
    /** To that second, inside a passage being repeated. */
    fun seekTo(positionMs: Long)
}

/** How long the line lasts while held: a minute, so ten seconds are a sixth of it under the finger. */
private const val QuranFineSeekMs = 60_000L

/** The line held still: where the finger came down ([anchorMs]), the minute shown, and where it would land. */
private data class QuranFineSeek(val anchorMs: Long, val startMs: Long, val endMs: Long, val targetMs: Long)

/** The round marker on the surah's line: the line ends half of it short of the slider's edges. */
private val PlayerThumb = 14.dp

/** From the player's sides to the ends of the surah's line, and to the clocks under them. */
private val PlayerLineInset = 22.dp

/**
 * The line height of the player's 12 sp texts. A text given only a size keeps the theme's 24 sp line, made for 16 sp:
 * the clocks stood far under the line, and each setting's name far under its sign.
 */
private val PlayerSmallLine = 18.sp

/**
 * The fine controls, over the bottom of the page without hiding it, in four rows: what is recited, between the button
 * that hides the player and the one that stops the recitation; the surah's line landing on verse starts, with its
 * clocks; a verse or 5 s either way around play; and the four settings (repetition, speed, when listening stops, the
 * reciter). Everything about repetition is behind the repeat button.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QuranExpandedPlayer(
    playback: QuranPlaybackState,
    listening: QuranListening,
    track: QuranSurahRecording?,
    surahName: String,
    pageLabel: String,
    reciterShortName: String,
    playAction: QuranPlayAction,
    actions: QuranPlayerActions,
    /** The repetition under way, as the dock says it; null when nothing repeats. */
    repeatLine: String?,
    /** What repeats, in a word under the repeat button; null when nothing does. */
    repeatLabel: String?,
    /** Chosen verses repeat: their part of the surah is drawn on the line. */
    showPassage: Boolean,
    modifier: Modifier = Modifier,
) {
    val playback = rememberLiveClock(playback)
    var dragging by remember { mutableStateOf<Float?>(null) }
    /** Held still, the line is the minute around the finger: what it shows and where the finger would land. */
    var fine by remember { mutableStateOf<QuranFineSeek?>(null) }
    // The gesture outlives recompositions: it reads the playback, the recording and the callbacks as they are now.
    val currentPlayback by rememberUpdatedState(playback)
    val currentTrack by rememberUpdatedState(track)
    val currentActions by rememberUpdatedState(actions)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val haptics = LocalHapticFeedback.current
    fun ayahAt(position: Long): Int? = currentTrack?.let { t -> t.ayahAt(position) ?: t.timings.lastOrNull { it.startMs <= position }?.ayah }
    /** The surah's line picks verses: [f] of the way lands on the start of the verse there. */
    fun seekVerseAt(f: Float) {
        val recording = currentTrack ?: return
        val position = (f * currentPlayback.durationMs.coerceAtLeast(1L)).toLong()
        currentActions.seekVerse(ayahAt(position) ?: recording.timings.first().ayah)
    }
    val duration = playback.durationMs.coerceAtLeast(1L)
    val fraction = dragging ?: (playback.positionMs.toFloat() / duration).coerceIn(0f, 1f)
    val sliderEnabled = playback.surah != null && playback.durationMs > 0L && !playback.loading
    val controlTrack = appearanceColor(Color(0xFFBFD6CE), AppBorder)
    val sliderColors = SliderDefaults.colors(thumbColor = AppAccent, activeTrackColor = AppAccent, inactiveTrackColor = controlTrack)
    // The minute around the finger is gold: the same line, at another scale.
    val lineColors = if (fine != null) SliderDefaults.colors(thumbColor = AppStrongAccent, activeTrackColor = Gold, inactiveTrackColor = GoldLight)
        else sliderColors
    val sliderInteractionSource = remember { MutableInteractionSource() }
    val target = dragging?.let { f ->
        track?.let { t ->
            val position = (f * duration).toLong()
            t.ayahAt(position) ?: t.timings.lastOrNull { it.startMs <= position }?.ayah ?: t.timings.first().ayah
        }
    }
    Surface(
        modifier.fillMaxWidth().shadow(12.dp, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).testTag("quran_expanded_player"),
        color = AppBackground,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        // Taller than the reader only with large text in landscape: it scrolls then.
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 8.dp)) {
            val verse = playback.ayah ?: playback.gapAfter
            PlayerHeader(
                title = if (verse != null && verse > 0) "الآية ${ltr("$verse")} من سورة $surahName" else "سورة $surahName",
                // The repetition, as the dock says it; otherwise where the verse is.
                under = repeatLine ?: pageLabel,
                underIsRepeat = repeatLine != null,
                stopEnabled = playback.surah != null,
                actions = actions,
            )
            // The line keeps 48 dp for the finger, and the clocks come into the empty part under it. It stays clear of
            // the header: a finger a little low on «stop» must not land on the line and move the recitation.
            Box(Modifier.fillMaxWidth().tucked(above = 2.dp, below = 16.dp)) {
                Box(Modifier.fillMaxWidth().height(48.dp).padding(horizontal = PlayerLineInset - PlayerThumb / 2), contentAlignment = Alignment.Center) {
                    Slider(
                        value = fine?.let { ((it.targetMs - it.startMs).toFloat() / (it.endMs - it.startMs).coerceAtLeast(1L)).coerceIn(0f, 1f) } ?: fraction,
                        onValueChange = { dragging = it },
                        onValueChangeFinished = {
                            val f = dragging
                            dragging = null
                            if (f != null) seekVerseAt(f)
                        },
                        enabled = sliderEnabled,
                        // TalkBack's forward and back step verse by verse; a slider's own 5% steps would snap
                        // back to the start of the verse under way.
                        modifier = Modifier.fillMaxWidth().testTag("quran_player_slider").clearAndSetSemantics {
                            contentDescription = "شريط الآيات"
                            progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f, steps = 0)
                            val recording = track
                            if (recording != null && playback.surah != null && playback.durationMs > 0L) setProgress { goal ->
                                val step = kotlin.math.abs(goal - fraction) <= 0.06f
                                val ayah = if (step) quranVerseStep(recording, playback.positionMs, goal > fraction, 0L, duration, playback.gapAfter, quranPauseBackTo(playback))?.ayah
                                    else (goal * duration).toLong().let { p -> recording.ayahAt(p) ?: recording.timings.lastOrNull { it.startMs <= p }?.ayah }
                                if (ayah != null) actions.seekVerse(ayah)
                                ayah != null
                            }
                        },
                        colors = lineColors,
                        interactionSource = sliderInteractionSource,
                        thumb = {
                            // Resize only the visible marker; the box around the slider is the touch target.
                            SliderDefaults.Thumb(
                                interactionSource = sliderInteractionSource,
                                colors = lineColors,
                                enabled = sliderEnabled,
                                thumbSize = DpSize(PlayerThumb, PlayerThumb),
                            )
                        },
                        track = { sliderState ->
                            SliderDefaults.Track(
                                sliderState = sliderState,
                                modifier = Modifier.height(4.dp),
                                enabled = sliderEnabled,
                                colors = lineColors,
                                // One line from end to end: no dot at its far end, no gap around the marker.
                                drawStopIndicator = null,
                                thumbTrackGapSize = 0.dp,
                                trackInsideCornerSize = 0.dp,
                            )
                        },
                    )
                    // The verses being repeated, framed in gold over the line: where the recitation loops. Drawn after the
                    // slider, whose track would cover it, and through for touches.
                    val window = playback.repeatWindow?.takeIf { showPassage && fine == null }
                    if (window != null) Canvas(Modifier.matchParentSize().padding(horizontal = PlayerThumb / 2)) {
                        val total = playback.durationMs.coerceAtLeast(1L).toFloat()
                        val from = (window.startMs / total).coerceIn(0f, 1f)
                        val to = (window.endMs / total).coerceIn(0f, 1f)
                        val bandHeight = 22.dp.toPx()
                        // From the right in Arabic, as the slider runs.
                        val left = if (rtl) (1f - to) * size.width else from * size.width
                        val right = if (rtl) (1f - from) * size.width else to * size.width
                        val top = Offset(left, (size.height - bandHeight) / 2f)
                        val band = Size((right - left).coerceAtLeast(3.dp.toPx()), bandHeight)
                        drawRoundRect(Gold.copy(alpha = 0.22f), topLeft = top, size = band, cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()))
                        drawRoundRect(Gold, topLeft = top, size = band, cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()), style = Stroke(2.dp.toPx()))
                    }
                    // The finger is read here, over the slider. A tap or a quick drag picks a verse across the surah, as the
                    // slider did. Held still a moment, the line becomes the minute around the finger, gold, and the drag
                    // moves by seconds; lifting the finger plays from that second.
                    if (sliderEnabled) Box(
                        Modifier.matchParentSize().testTag("quran_player_fine_seek").pointerInput(rtl) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                down.consume()
                                val now = currentPlayback
                                val total = now.durationMs.coerceAtLeast(1L)
                                // The line runs between the marker's half-widths at either end, from the right in Arabic.
                                val inset = (PlayerThumb / 2).toPx()
                                fun along(x: Float): Float {
                                    val f = ((x - inset) / (size.width - 2 * inset).coerceAtLeast(1f)).coerceIn(0f, 1f)
                                    return if (rtl) 1f - f else f
                                }
                                // Lifted first: a tap. Moved past the touch slop first: a drag. Still at the long-press time:
                                // the minute around the finger (null).
                                val outcome = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                                    var result = 0
                                    while (result == 0) {
                                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                                        result = when {
                                            change == null || !change.pressed -> 1
                                            (change.position - down.position).getDistance() > viewConfiguration.touchSlop -> 2
                                            else -> { change.consume(); 0 }
                                        }
                                    }
                                    result
                                }
                                try {
                                    when (outcome) {
                                        1 -> seekVerseAt(along(down.position.x))
                                        2 -> {
                                            dragging = along(down.position.x)
                                            while (true) {
                                                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                                if (!change.pressed) {
                                                    dragging?.let(::seekVerseAt)
                                                    break
                                                }
                                                dragging = along(change.position.x)
                                                change.consume()
                                            }
                                        }
                                        else -> {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            val pressed = along(down.position.x)
                                            // On the marker, the minute is around the second playing now, not the one the
                                            // pixel stands for: a pixel of a long surah is half a minute.
                                            val onMarker = abs(pressed - now.positionMs.toFloat() / total) * size.width <= 24.dp.toPx()
                                            val anchor = if (onMarker) now.positionMs else (pressed * total).toLong()
                                            val span = minOf(QuranFineSeekMs, total)
                                            // Laid so that the second under the finger stays under it.
                                            val start = (anchor - (pressed * span).toLong()).coerceIn(0L, total - span)
                                            fun targetAt(x: Float): Long {
                                                val at = start + (along(x) * span).toLong()
                                                return now.repeatWindow?.clamp(at) ?: at.coerceIn(0L, total - 1L)
                                            }
                                            fine = QuranFineSeek(anchor, start, start + span, now.repeatWindow?.clamp(anchor) ?: anchor)
                                            while (true) {
                                                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                                if (!change.pressed) {
                                                    fine?.let { currentActions.seekTo(it.targetMs) }
                                                    break
                                                }
                                                fine = fine?.copy(targetMs = targetAt(change.position.x))
                                                change.consume()
                                            }
                                        }
                                    }
                                } finally {
                                    dragging = null
                                    fine = null
                                }
                            }
                        },
                    )
                }
                val fineNow = fine
                val bubble = when {
                    fineNow != null -> "${quranSignedClock(fineNow.targetMs - fineNow.anchorMs)} · " + (ayahAt(fineNow.targetMs)?.let { "الآية $it" } ?: ltr(quranClock(fineNow.targetMs)))
                    dragging != null && target != null -> "الآية $target · ${ltr(quranClock(track?.startOf(target) ?: 0L))}"
                    else -> null
                }
                if (bubble != null) {
                    Text(
                        bubble,
                        // Just above the marker, over the line under the title; taller with large text, it rises with its height.
                        Modifier.align(Alignment.TopCenter).layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            layout(placeable.width, placeable.height) {
                                placeable.place(0, -17.dp.roundToPx() - (placeable.height - 30.dp.roundToPx()).coerceAtLeast(0))
                            }
                        }
                            .clip(RoundedCornerShape(8.dp)).background(AppStrongAccent).padding(horizontal = 10.dp, vertical = 4.dp),
                        color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            ClockRow(
                Modifier.fillMaxWidth().padding(horizontal = PlayerLineInset),
                start = {
                    Text(
                        ltr(quranClock(fine?.targetMs ?: if (dragging != null) (fraction * duration).toLong() else playback.positionMs)),
                        fontSize = 12.sp, lineHeight = PlayerSmallLine, color = TextMuted,
                    )
                },
                middle = {
                    Text(
                        if (fine != null) "يعرض الشريط الآن دقيقة واحدة" else target?.let { "الآية $it" } ?: playback.verseRound.takeIf { it > 0 }?.let {
                            if (listening.verseTimes == 0) "المرة $it" else "المرة $it من ${listening.verseTimes}"
                        } ?: "",
                        textAlign = TextAlign.Center, fontSize = 12.sp, lineHeight = PlayerSmallLine, color = AppAccent,
                    )
                },
                end = { Text(ltr(quranClock(playback.durationMs)), fontSize = 12.sp, lineHeight = PlayerSmallLine, color = TextMuted) },
            )
            PlayerTransport(playback, playAction, actions)
            PlayerSettings(playback, listening, repeatLabel, reciterShortName, actions)
        }
    }
}

/**
 * A control keeps its whole height for the finger, and its neighbours come [above] and [below] into the empty parts of
 * it: the surah's line is 48 dp tall to touch and a few dp tall to see.
 */
private fun Modifier.tucked(above: Dp, below: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val top = above.roundToPx()
    layout(placeable.width, (placeable.height - top - below.roundToPx()).coerceAtLeast(0)) { placeable.place(0, -top) }
}

/**
 * What is recited, between the button that hides the player and the one that stops the recitation. A swipe down hides
 * the player too, as the grip over the row says.
 */
@Composable
private fun PlayerHeader(title: String, under: String, underIsRepeat: Boolean, stopEnabled: Boolean, actions: QuranPlayerActions) {
    val currentActions by rememberUpdatedState(actions)
    Column(
        Modifier.fillMaxWidth().pointerInput(Unit) {
            var total = 0f
            detectVerticalDragGestures(onDragStart = { total = 0f }, onDragEnd = { if (total > 40.dp.toPx()) currentActions.collapse() }) { _, amount -> total += amount }
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.padding(top = 8.dp).size(width = 32.dp, height = 4.dp)
                .background(appearanceColor(Color(0xFFD9CDBB), AppBorder), RoundedCornerShape(2.dp)),
        )
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 2.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = actions::collapse, modifier = Modifier.testTag("quran_player_collapse")) {
                Icon(painterResource(R.drawable.ic_expand_more), "تصغير المشغّل", tint = AppStrongAccent)
            }
            PlayerTitles(title, under, underIsRepeat, Modifier.weight(1f).padding(horizontal = 2.dp))
            // A square, the sign of «stop»: a cross beside the arrow that hides the player read as another way to hide it.
            IconButton(onClick = actions::close, enabled = stopEnabled, modifier = Modifier.testTag("quran_player_close")) {
                Icon(painterResource(R.drawable.ic_quran_stop), stringResource(R.string.quran_player_stop_recitation), tint = TextMuted)
            }
        }
    }
}

/**
 * The title and the line under it. They always take the height of both lines, and at least 52 dp: the player, and the
 * page over it, do not move when the second line comes and goes (a surah recited to its end has none).
 */
@Composable
private fun PlayerTitles(title: String, under: String, underIsRepeat: Boolean, modifier: Modifier) {
    Layout(
        content = {
            Text(
                title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = AppStrongAccent,
                maxLines = 1, overflow = TextOverflow.Ellipsis, autoSize = WholeWords(16.sp, maxLines = 1),
            )
            Text(
                under, if (under.isEmpty()) Modifier.clearAndSetSemantics {} else Modifier,
                fontSize = 12.sp, lineHeight = PlayerSmallLine, fontWeight = if (underIsRepeat) FontWeight.SemiBold else FontWeight.Normal,
                color = if (underIsRepeat) AppAccent else TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        },
        modifier = modifier,
    ) { (first, second), constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val a = first.measure(loose)
        val b = second.measure(loose)
        val height = maxOf(52.dp.roundToPx(), a.height + b.height)
        layout(constraints.maxWidth, height) {
            if (under.isEmpty()) a.placeRelative(0, (height - a.height) / 2)
            else {
                val top = (height - a.height - b.height) / 2
                a.placeRelative(0, top)
                b.placeRelative(0, top + a.height)
            }
        }
    }
}

/** A verse or 5 s back, play, 5 s or a verse on: every way to move through the recitation, in one row. */
@Composable
private fun PlayerTransport(playback: QuranPlaybackState, playAction: QuranPlayAction, actions: QuranPlayerActions) {
    // Points heard in turn: the arrows go from point to point, as on the lock screen.
    val points = playback.playlist?.isPointListening == true
    val steps = playback.surah != null && !playback.loading
    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DockSkip(R.drawable.ic_quran_verse_prev, if (points) "الموضع السابق" else "الآية السابقة", steps,
            actions::previous, -5_000L, actions::skipBy, actions::hold, size = 52.dp, iconSize = 28.dp)
        IconButton(onClick = { actions.skipBy(-5_000L) }, enabled = playback.surah != null) {
            Icon(painterResource(R.drawable.ic_quran_back5), "رجوع 5${HifzReminder.NB}ثوانٍ", Modifier.size(26.dp), tint = AppStrongAccent)
        }
        DockPlay(playback, playAction, null, actions::play, Modifier.testTag("quran_player_play"), size = 60.dp)
        IconButton(onClick = { actions.skipBy(5_000L) }, enabled = playback.surah != null) {
            Icon(painterResource(R.drawable.ic_quran_forward5), "تقديم 5${HifzReminder.NB}ثوانٍ", Modifier.size(26.dp), tint = AppStrongAccent)
        }
        DockSkip(R.drawable.ic_quran_verse_next, if (points) "الموضع التالي" else "الآية التالية", steps,
            actions::next, 5_000L, actions::skipBy, actions::hold, size = 52.dp, iconSize = 28.dp)
    }
}

/**
 * The four settings in one row, each its sign over its name: what repeats, the speed, when listening stops, the
 * reciter. One in use is filled and says its value in place of its name.
 */
@Composable
private fun PlayerSettings(
    playback: QuranPlaybackState,
    listening: QuranListening,
    repeatLabel: String?,
    reciterShortName: String,
    actions: QuranPlayerActions,
) {
    val drill = playback.playlist
    Row(
        Modifier.fillMaxWidth().padding(start = 8.dp, top = 8.dp, end = 8.dp).height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val cell = Modifier.weight(1f).fillMaxHeight()
        // A drill repeats its passages by itself: the button then ends it.
        val repeatName = if (drill != null) quranPlaylistStopLabel(drill.title) else repeatLabel ?: "التكرار"
        PlayerSetting(
            label = repeatName,
            description = if (drill == null && repeatLabel != null) "التكرار: $repeatLabel" else repeatName,
            modifier = cell.testTag("quran_player_repeat"),
            icon = R.drawable.ic_quran_repeat,
            selected = drill != null || repeatLabel != null,
            onClick = actions::repeat,
        )
        val speed = drill?.speed ?: listening.speed
        PlayerMenuSetting(
            label = "السرعة",
            description = "السرعة: ${quranSpeedLabel(speed)}",
            modifier = cell.testTag("quran_player_speed"),
            mark = quranSpeedMark(speed),
            // A drill sets its own speed.
            enabled = drill == null,
            selected = drill == null && speed != 1f,
        ) { close ->
            QuranSpeeds.forEach { v ->
                DropdownMenuItem(
                    text = { Text(quranSpeedLabel(v), fontWeight = if (v == listening.speed) FontWeight.Bold else FontWeight.Normal) },
                    onClick = { close(); actions.listening { it.copy(speed = v) } },
                )
            }
        }
        val sleep = listening.sleep
        PlayerMenuSetting(
            label = if (sleep == null) "الإيقاف التلقائي" else quranSleepLabel(sleep),
            description = "الإيقاف التلقائي: ${quranSleepLabel(sleep)}",
            modifier = cell.testTag("quran_player_sleep"),
            icon = R.drawable.ic_quran_timer,
            selected = sleep != null,
        ) { close ->
            if (sleep != null) DropdownMenuItem(text = { Text("إلغاء الإيقاف التلقائي") }, onClick = { close(); actions.sleep(null) })
            DropdownMenuItem(text = { Text("بعد هذه الآية") }, onClick = { close(); actions.sleep(QuranSleep.Kind.Verse) })
            DropdownMenuItem(text = { Text("في آخر الصفحة") }, onClick = { close(); actions.sleep(QuranSleep.Kind.Page) })
            listOf(15, 30, 60).forEach { m ->
                DropdownMenuItem(text = { Text("بعد ${quranMinutesLabel(m)}") }, onClick = { close(); actions.sleep(QuranSleep.Kind.Minutes, m) })
            }
        }
        PlayerSetting(
            label = reciterShortName,
            description = "القارئ: $reciterShortName",
            modifier = cell.testTag("quran_player_reciter"),
            icon = R.drawable.ic_quran_auto_reciter,
            onClick = actions::reciter,
        )
    }
}

/** The clocks at either end and a word between them; with large text, the word goes under them when they leave it no room. */
@Composable
private fun ClockRow(modifier: Modifier, start: @Composable () -> Unit, middle: @Composable () -> Unit, end: @Composable () -> Unit) {
    Layout(contents = listOf(start, middle, end), modifier = modifier) { (first, between, last), constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val a = first.first().measure(loose)
        val c = last.first().measure(loose)
        val room = constraints.maxWidth - a.width - c.width
        val inline = between.first().maxIntrinsicWidth(constraints.maxHeight) <= room
        val b = between.first().measure(loose.copy(maxWidth = if (inline) room.coerceAtLeast(0) else constraints.maxWidth))
        val line = maxOf(a.height, c.height)
        val height = if (inline) maxOf(line, b.height) else line + b.height
        layout(constraints.maxWidth, height) {
            a.placeRelative(0, 0)
            c.placeRelative(constraints.maxWidth - c.width, 0)
            if (inline) b.placeRelative(a.width + (room - b.width) / 2, (line - b.height).coerceAtLeast(0) / 2)
            else b.placeRelative((constraints.maxWidth - b.width) / 2, line)
        }
    }
}

/** A setting with a few choices: a tap lists them. */
@Composable
private fun PlayerMenuSetting(
    label: String,
    description: String,
    modifier: Modifier,
    icon: Int? = null,
    mark: String? = null,
    enabled: Boolean = true,
    selected: Boolean = false,
    items: @Composable ColumnScope.(close: () -> Unit) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        PlayerSetting(label, description, Modifier.fillMaxSize(), icon, mark, enabled, selected) { open = true }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) { items { open = false } }
    }
}

/**
 * One setting: its sign, an [icon] or a short [mark] such as «1×», over its name or, in use, its value. Quiet until it
 * is in use ([selected]); TalkBack hears [description], the name with the value.
 */
@Composable
private fun PlayerSetting(
    label: String,
    description: String,
    modifier: Modifier = Modifier,
    icon: Int? = null,
    mark: String? = null,
    enabled: Boolean = true,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    val color = if (selected) AppStrongAccent else LocalAppAppearance.current.secondaryText
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) AppSelectedFill else Color.Transparent,
        modifier = modifier.heightIn(min = 56.dp).alpha(if (enabled) 1f else 0.38f).semantics { contentDescription = description },
    ) {
        Column(
            // From the top: the signs of the four settings stay on one line when a name takes two lines.
            Modifier.padding(horizontal = 2.dp, vertical = 6.dp).clearAndSetSemantics {},
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // One height for an icon and for a mark, which grows with large text: the names under them stay level.
            val signHeight = with(LocalDensity.current) { maxOf(24.dp, 20.sp.toDp()) }
            Box(Modifier.height(signHeight), contentAlignment = Alignment.Center) {
                if (icon != null) Icon(painterResource(icon), null, Modifier.size(22.dp), tint = color)
                else Text(mark.orEmpty(), fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = color, maxLines = 1)
            }
            // With large text a long name takes two lines, broken between words.
            Text(
                label, fontSize = 12.sp, lineHeight = PlayerSmallLine, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, color = color,
                textAlign = TextAlign.Center, maxLines = 2, autoSize = WholeWords(12.sp, maxLines = 2),
            )
        }
    }
}

/** The speed as «1×» or «1.25×». */
private fun quranSpeedMark(speed: Float): String =
    ltr((if (speed == speed.toInt().toFloat()) String.format(Locale.ROOT, "%d", speed.toInt()) else String.format(Locale.ROOT, "%s", speed)) + "×")

/** «عادية», or the speed as «1.25×». */
internal fun quranSpeedLabel(speed: Float): String = if (speed == 1f) "عادية" else quranSpeedMark(speed)

/** When listening stops: «غير مفعّل», «بعد 12 دقيقة», «بعد هذه الآية», «في آخر الصفحة». */
internal fun quranSleepLabel(sleep: QuranSleep?, nowElapsed: Long = android.os.SystemClock.elapsedRealtime()): String = when (sleep?.kind) {
    null -> "غير مفعّل"
    QuranSleep.Kind.Verse -> "بعد هذه الآية"
    QuranSleep.Kind.Page -> "في آخر الصفحة"
    QuranSleep.Kind.Surah -> "في آخر السورة"
    QuranSleep.Kind.Minutes -> "بعد ${quranMinutesLabel(((sleep.untilElapsedMs - nowElapsed) / 60_000L + 1).coerceAtLeast(1).toInt())}"
}

/** «19 إلى 21», or «19» for one verse, in the surah the title names; across surahs «البقرة · الآية 283 إلى آل عمران · الآية 9». */
internal fun quranRangeShort(from: QuranVerseReference, to: QuranVerseReference, surahName: (Int) -> String): String = when {
    from == to -> "${from.ayah}"
    from.surah == to.surah -> "${from.ayah} إلى ${to.ayah}"
    else -> "${quranVerseLabel(surahName(from.surah), from.ayah)} إلى ${quranVerseLabel(surahName(to.surah), to.ayah)}"
}
