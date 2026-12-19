package com.tunisianprayertimes.adhan

import android.os.SystemClock
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tunisianprayertimes.R
import com.tunisianprayertimes.wake.displayName
import kotlinx.coroutines.delay

@Composable
internal fun AdhanReadingPage(alert: AdhanAlert, voice: AdhanVoice, modifier: Modifier, onStop: () -> Unit) {
    val transcript = remember(voice) { AdhanTranscript(voice) }
    val lines = transcript.lines.map { stringResource(it) }
    val onVolumeChange = alert.onVolumeChange
    val lineStyle = LocalTextStyle.current.copy(fontSize = 26.sp, lineHeight = 42.sp, textAlign = TextAlign.Center)
    val title = stringResource(
        R.string.adhan_notification_title,
        alert.occurrence.prayer.displayName(LocalContext.current),
    )
    val startedAt = alert.startedAtUptimeMillis
    val activeLine by produceState(transcript.activeLine(SystemClock.uptimeMillis() - startedAt), transcript, startedAt) {
        while (true) {
            val position = SystemClock.uptimeMillis() - startedAt
            value = transcript.activeLine(position)
            val next = transcript.nextCueAfter(position) ?: break
            delay(next - position)
        }
    }

    val requests = remember(transcript) { List(transcript.lines.size) { BringIntoViewRequester() } }
    val scroll = rememberScrollState()
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var following by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(scroll) {
        scroll.interactionSource.interactions.collect {
            if (it is DragInteraction.Start) following = false
        }
    }
    LaunchedEffect(activeLine, following, viewportSize) {
        if (following && viewportSize.height > 0) {
            if (activeLine >= 0) requests[activeLine].bringIntoView() else scroll.scrollTo(0)
        }
    }

    Box(modifier.background(Paper).safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 520.dp).fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                title,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                color = Ink, fontSize = 20.sp, lineHeight = 32.sp,
                fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
            )
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val sideVolume = onVolumeChange != null && maxHeight >= MIN_SIDE_CONTROLS_HEIGHT
                val volumeGutter = if (sideVolume) ADHAN_VOLUME_TOUCH_SIZE else 0.dp
                val bottomControlsHeight = if (onVolumeChange != null && !sideVolume) {
                    ADHAN_VOLUME_TOUCH_SIZE + ADHAN_STOP_TOUCH_SIZE
                } else 0.dp
                val readingAndArtworkHeight = maxHeight - bottomControlsHeight
                val density = LocalDensity.current
                val measurer = rememberTextMeasurer()
                val textWidth = with(density) {
                    (maxWidth - volumeGutter - TRANSCRIPT_SIDE_PADDING * 2 - LINE_HORIZONTAL_PADDING * 2)
                        .roundToPx().coerceAtLeast(1)
                }
                val readingHeight = remember(lines, density, measurer, lineStyle, textWidth) {
                    // Budget for wrapped phrases and the follow action so the artwork stays put while browsing.
                    val heights = lines.distinct().associateWith { line ->
                        measurer.measure(line, lineStyle, constraints = Constraints(maxWidth = textWidth)).size.height
                    }
                    val tallestPair = lines.zipWithNext().maxOf { (first, second) ->
                        heights.getValue(first) + heights.getValue(second)
                    }
                    with(density) { tallestPair.toDp() } + LINE_VERTICAL_PADDING * 4 + LINE_SPACING +
                        TRANSCRIPT_PADDING * 2 + FOLLOW_BUTTON_HEIGHT
                }
                val artworkHeight = minOf(
                    readingAndArtworkHeight * 0.40f,
                    maxWidth / BACKGROUND_WIDTH_PER_HEIGHT * ARTWORK_VISIBLE_SHARE,
                    readingAndArtworkHeight - maxOf(readingHeight, if (sideVolume) MIN_SIDE_CONTROLS_HEIGHT else 0.dp),
                )

                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        Column(
                            Modifier.fillMaxSize()
                                .absolutePadding(left = volumeGutter)
                                .padding(horizontal = TRANSCRIPT_SIDE_PADDING),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Column(
                                Modifier.weight(1f).fillMaxWidth().onSizeChanged { viewportSize = it }
                                    .pointerInput(Unit) {
                                        awaitPointerEventScope {
                                            while (true) {
                                                if (awaitPointerEvent().type == PointerEventType.Scroll) following = false
                                            }
                                        }
                                    }
                                    .verticalScroll(scroll).padding(vertical = TRANSCRIPT_PADDING),
                                verticalArrangement = Arrangement.spacedBy(LINE_SPACING),
                            ) {
                                lines.forEachIndexed { index, line ->
                                    val active = index == activeLine
                                    val emphasis = if (active) Modifier
                                        .semantics { selected = true }
                                        .background(Gold.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                                        .drawBehind {
                                            val x = size.width - 6.dp.toPx()
                                            val half = 10.dp.toPx()
                                            drawLine(Gold, Offset(x, center.y - half), Offset(x, center.y + half), 3.dp.toPx(), StrokeCap.Round)
                                        } else Modifier
                                    Text(
                                        line,
                                        Modifier.fillMaxWidth().bringIntoViewRequester(requests[index]).then(emphasis)
                                            .padding(horizontal = LINE_HORIZONTAL_PADDING, vertical = LINE_VERTICAL_PADDING),
                                        color = if (active) Ink else Ink.copy(alpha = 0.8f),
                                        style = lineStyle,
                                    )
                                }
                            }
                            if (!following) {
                                TextButton(
                                    onClick = { following = true }, modifier = Modifier.heightIn(min = FOLLOW_BUTTON_HEIGHT),
                                    colors = ButtonDefaults.textButtonColors(contentColor = Ink),
                                ) { Text(stringResource(R.string.adhan_resume_following)) }
                            }
                        }
                        if (sideVolume) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Column(
                                    Modifier.align(AbsoluteAlignment.CenterLeft)
                                        .padding(bottom = SIDE_CONTROLS_BOTTOM_PADDING)
                                        .heightIn(max = 192.dp + ADHAN_STOP_TOUCH_SIZE)
                                        .fillMaxHeight(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    AdhanVerticalVolume(alert.volume, onVolumeChange, Modifier.weight(1f))
                                    AdhanStopButton(onStop)
                                }
                            }
                        }
                    }
                    if (artworkHeight >= 72.dp) AdhanReadingArtwork(artworkHeight)
                    if (!sideVolume && onVolumeChange != null) {
                        AdhanHorizontalVolume(alert.volume, onVolumeChange)
                        AdhanStopButton(onStop)
                    }
                }
            }
        }
    }
}

@Composable
private fun AdhanReadingArtwork(height: Dp) {
    val imageHeight = height / ARTWORK_VISIBLE_SHARE
    val clearPaper = Paper.copy(alpha = 0f)
    Box(
        Modifier.width(imageHeight * BACKGROUND_WIDTH_PER_HEIGHT).height(height).clipToBounds(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Image(
            painter = painterResource(R.drawable.adhan_alert_background),
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.fillMaxWidth().wrapContentHeight(Alignment.Bottom, unbounded = true).height(imageHeight),
        )
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(0f to Paper, 0.10f to clearPaper),
            ).background(
                Brush.horizontalGradient(0f to Paper, 0.08f to clearPaper, 0.92f to clearPaper, 1f to Paper),
            ),
        )
    }
}

// Leave a little sky above the finial for the transition into the page background.
private const val ARTWORK_VISIBLE_SHARE = 1f - DRAWING_TOP_IN_IMAGE + 0.05f
private val SIDE_CONTROLS_BOTTOM_PADDING = 32.dp
private val MIN_SIDE_CONTROLS_HEIGHT = 120.dp + ADHAN_STOP_TOUCH_SIZE + SIDE_CONTROLS_BOTTOM_PADDING
private val TRANSCRIPT_SIDE_PADDING = 8.dp
private val LINE_HORIZONTAL_PADDING = 14.dp
private val LINE_VERTICAL_PADDING = 6.dp
private val LINE_SPACING = 4.dp
private val TRANSCRIPT_PADDING = 8.dp
private val FOLLOW_BUTTON_HEIGHT = 48.dp
