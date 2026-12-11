package com.tunisianprayertimes.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tunisianprayertimes.R
import com.tunisianprayertimes.mosque.presence.AutomaticSilenceMode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val CLOCK_PREVIEW_MS = 4_200
private const val PERIOD_START_MS = 900
private const val PERIOD_END_MS = 3_300
private val PreviewTimeSaver = Saver<Animatable<Float, AnimationVector1D>, Float>(
    save = { it.value },
    restore = { Animatable(it) },
)

@Composable
internal fun FirstRunSilencePreview(
    selected: AutomaticSilenceMode,
    supportsMosques: Boolean,
    playRequest: Int,
    diagramHeight: Dp,
) {
    val motionEnabled = rememberCoroutineScope().coroutineContext[MotionDurationScale]?.scaleFactor != 0f
    val compare = motionEnabled && supportsMosques && playRequest == 0 && selected == AutomaticSilenceMode.TIME_ONLY
    val duration = when {
        compare -> MOSQUE_PREVIEW_DURATION_MS + CLOCK_PREVIEW_MS
        selected == AutomaticSilenceMode.TIME_AND_MOSQUE -> MOSQUE_PREVIEW_DURATION_MS
        else -> CLOCK_PREVIEW_MS
    }
    val time = rememberSaveable(playRequest, motionEnabled, saver = PreviewTimeSaver) { Animatable(0f) }
    LaunchedEffect(time, duration) {
        val remaining = duration - time.value.toInt()
        if (motionEnabled && remaining > 0) {
            time.animateTo(duration.toFloat(), tween(remaining, easing = LinearEasing))
        }
    }
    // The comparison only controls the illustration. Selection always comes from the method rows.
    val mosque by remember(time, compare, selected) {
        derivedStateOf {
            selected == AutomaticSilenceMode.TIME_AND_MOSQUE || (compare && time.value < MOSQUE_PREVIEW_DURATION_MS)
        }
    }
    val palette = LocalAppAppearance.current
    key(playRequest, motionEnabled) {
        AnimatedContent(
            targetState = mosque,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(palette.selectedFill),
            transitionSpec = { fadeIn(tween(160, delayMillis = 110)) togetherWith fadeOut(tween(110)) },
            label = "Silence method preview",
        ) { showMosque ->
            val description = stringResource(
                if (showMosque) R.string.mosque_demo_description else R.string.first_silence_time_description,
            )
            val illustration: @Composable (Modifier) -> Unit = { modifier ->
                val scene = modifier.height(diagramHeight).semantics { contentDescription = description }
                if (showMosque) {
                    MosqueVisitIllustration(
                        modifier = scene,
                        elapsedMs = { if (motionEnabled) mosquePreviewTime(time.value) else 5_900f },
                    ) {
                        // This visit fits inside the same highlighted period shown on the large dial.
                        val position = if (motionEnabled) (time.value - PERIOD_START_MS) / MOSQUE_PREVIEW_DURATION_MS else 0.5f
                        drawPeriodClock(palette, Offset(273f, 43f), 23f, position)
                    }
                } else {
                    ClockSilenceIllustration(scene) {
                        when {
                            !motionEnabled -> (PERIOD_START_MS + PERIOD_END_MS) / 2f
                            compare -> time.value - MOSQUE_PREVIEW_DURATION_MS
                            else -> time.value
                        }
                    }
                }
            }
            if (LocalDensity.current.fontScale >= 1.4f) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    illustration(Modifier.weight(1.45f))
                    val label = if (showMosque) R.string.first_silence_mosque_short else R.string.first_silence_time_short
                    Text(
                        stringResource(label), Modifier.weight(1f).padding(end = 6.dp),
                        color = palette.strongAccent, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
                        lineHeight = 19.sp, textAlign = TextAlign.Center,
                    )
                }
            } else {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    illustration(Modifier.fillMaxWidth())
                    val label = if (showMosque) R.string.first_silence_mosque_preview else R.string.first_silence_time_preview
                    Text(
                        stringResource(label), Modifier.padding(start = 8.dp, end = 8.dp, bottom = 10.dp),
                        color = palette.strongAccent, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
                        lineHeight = 21.sp, textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun ClockSilenceIllustration(modifier: Modifier, elapsedMs: () -> Float) {
    val palette = LocalAppAppearance.current
    val soundOn = painterResource(R.drawable.ic_volume_on)
    val soundOff = painterResource(R.drawable.ic_volume_off)
    Canvas(modifier) {
        inSilenceScene {
            val elapsed = elapsedMs()
            val position = (elapsed - PERIOD_START_MS) / (PERIOD_END_MS - PERIOD_START_MS)
            val silenced = position >= 0f && position < 1f
            val cue = when {
                elapsed < PERIOD_START_MS -> 1f
                silenced -> (elapsed - PERIOD_START_MS) / 560f
                else -> (elapsed - PERIOD_END_MS) / 560f
            }
            drawPeriodClock(palette, Offset(118f, 103f), 78f, position)
            drawPhoneReadout(
                palette, silenced, if (silenced) 1f else 0f, cue.coerceAtMost(1f),
                if (silenced) soundOff else soundOn,
            )
        }
    }
}

private fun DrawScope.drawPeriodClock(palette: AppAppearancePalette, center: Offset, radius: Float, position: Float) {
    fun at(degrees: Float, length: Float): Offset {
        val radians = degrees * PI / 180
        return center + Offset(cos(radians).toFloat(), sin(radians).toFloat()) * (radius * length)
    }

    val ink = palette.strongAccent
    val active = position >= 0f && position < 1f
    val dial = center - Offset(radius, radius)
    val diameter = Size(radius * 2f, radius * 2f)
    drawCircle(ink.copy(alpha = 0.12f), radius, center + Offset(0f, radius * 0.06f))
    drawCircle(palette.background, radius, center)
    drawArc(palette.accent.copy(alpha = if (active) 0.23f else 0.10f), -90f, 120f, true, dial, diameter)
    drawCircle(ink.copy(alpha = 0.4f), radius, center, style = Stroke(radius * 0.04f))
    drawArc(palette.accent, -90f, 120f, false, dial, diameter, style = Stroke(radius * 0.10f, cap = StrokeCap.Round))
    repeat(12) { hour ->
        val angle = hour * 30f
        val major = hour % 3 == 0
        drawLine(
            ink, at(angle, if (major) 0.75f else 0.82f), at(angle, 0.88f),
            radius * if (major) 0.041f else 0.025f, StrokeCap.Round,
        )
    }
    drawLine(ink, center, at(-150f + 10f * position, 0.46f), radius * 0.085f, StrokeCap.Round)
    drawLine(palette.accent, center, at(-90f + 120f * position, 0.73f), radius * 0.054f, StrokeCap.Round)
    drawCircle(ink, radius * 0.074f, center)
}
