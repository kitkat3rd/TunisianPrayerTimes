package com.tunisianprayertimes.adhan

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tunisianprayertimes.R
import kotlinx.coroutines.delay

@Composable
internal fun AdhanReadingPage(alert: AdhanAlert, voice: AdhanVoice, modifier: Modifier, controls: @Composable () -> Unit) {
    val transcript = remember(voice) { AdhanTranscript(voice) }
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
    var placed by remember { mutableStateOf(false) }
    var following by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(scroll) {
        scroll.interactionSource.interactions.collect {
            if (it is DragInteraction.Start) following = false
        }
    }
    LaunchedEffect(activeLine, following, placed) {
        if (following && placed) {
            if (activeLine >= 0) requests[activeLine].bringIntoView() else scroll.scrollTo(0)
        }
    }

    Box(modifier.safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                Modifier.weight(1f).fillMaxWidth().pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            if (awaitPointerEvent().type == PointerEventType.Scroll) following = false
                        }
                    }
                }
                    .background(Paper.copy(alpha = 0.9f))
                    .verticalScroll(scroll).onGloballyPositioned { placed = true }.padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    stringResource(R.string.adhan_notification_title, AdhanSettings.prayerName(LocalContext.current, alert.occurrence.prayer)),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    color = Ink, fontSize = 20.sp, lineHeight = 32.sp,
                    fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
                )
                transcript.lines.forEachIndexed { index, textRes ->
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
                        stringResource(textRes),
                        Modifier.fillMaxWidth().bringIntoViewRequester(requests[index]).then(emphasis)
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        color = if (active) Ink else Ink.copy(alpha = 0.8f),
                        fontSize = 26.sp, lineHeight = 42.sp, textAlign = TextAlign.Center,
                    )
                }
            }
            if (!following) {
                TextButton(
                    onClick = { following = true }, modifier = Modifier.heightIn(min = 48.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = Ink),
                ) { Text(stringResource(R.string.adhan_resume_following)) }
            }
            controls()
        }
    }
}
