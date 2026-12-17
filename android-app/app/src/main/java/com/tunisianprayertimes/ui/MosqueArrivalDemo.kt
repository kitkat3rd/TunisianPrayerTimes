package com.tunisianprayertimes.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.PI
import kotlin.math.sin

private const val SOUND_CUE_MS = 580

internal data class DemoPhoneState(val silenced: Boolean, val cue: Float, val focus: Float)

internal fun demoPhoneState(elapsedMs: Float, startMs: Int, endMs: Int): DemoPhoneState {
    val changedAt = if (elapsedMs >= endMs) endMs else startMs
    val cue = if (elapsedMs < changedAt) 1f else elapsedMs.progressFrom(changedAt, SOUND_CUE_MS)
    val entering = FastOutSlowInEasing.transform(elapsedMs.progressFrom(startMs, 350))
    val leaving = FastOutSlowInEasing.transform(elapsedMs.progressFrom(endMs, 350))
    return DemoPhoneState(elapsedMs >= startMs && elapsedMs < endMs, cue, entering * (1f - leaving))
}

// The top half of the glass is reserved for the digital time. A change of
// sound can pulse the speaker without moving the time, case or caption.
internal fun DrawScope.drawPhoneReadout(
    palette: AppAppearancePalette,
    phone: DemoPhoneState,
    caseColor: Color,
) = scale(size.width / 64f, pivot = Offset.Zero) {
    val (_, cue, focus) = phone
    val accent = lerp(palette.strongAccent, Color.White, focus)
    drawRoundRect(palette.heroShade.copy(alpha = 0.13f), Offset(2f, 3f), Size(64f, 96f), CornerRadius(13f))
    drawRoundRect(caseColor, Offset.Zero, Size(64f, 96f), CornerRadius(13f))
    val mutedScreen = lerp(palette.accent, palette.heroShade, 0.18f)
    val screen = lerp(palette.background, mutedScreen, focus)
    drawRoundRect(screen, Offset(3.5f, 3.5f), Size(57f, 89f), CornerRadius(10f))
    drawRoundRect(accent.copy(alpha = 0.55f), Offset(26f, 9f), Size(12f, 2f), CornerRadius(1f))
    drawRoundRect(accent.copy(alpha = 0.55f), Offset(23f, 86f), Size(18f, 1.8f), CornerRadius(0.9f))

    val iconCenter = Offset(32f, 60f)
    drawCircle(
        accent.copy(alpha = (1f - cue) * 0.7f),
        radius = 17f + 10f * FastOutSlowInEasing.transform(cue),
        center = iconCenter,
        style = Stroke(1.5f),
    )
    val emphasis = 1f + 0.10f * sin(PI * cue).toFloat()
    scale(1.24f * emphasis, pivot = iconCenter) {
        drawCircle(lerp(palette.selectedFill, Color.White, focus), 13.8f, iconCenter)
        translate(iconCenter.x, iconCenter.y) {
            // Switch symbols on the crossing itself, then let the new strokes grow.
            drawSpeaker(palette.strongAccent, if (phone.silenced) 0.68f + 0.32f * focus else 0.3f * focus)
        }
    }
}

private val speakerCone = Path().apply {
    moveTo(-8f, -3f)
    lineTo(-5f, -3f)
    lineTo(0f, -7.5f)
    lineTo(0f, 7.5f)
    lineTo(-5f, 3f)
    lineTo(-8f, 3f)
    close()
}
private val speakerWaveStroke = Stroke(width = 1.85f, cap = StrokeCap.Round)

/** Retract the waves into the speaker, then draw the two strokes of the mute mark. */
private fun DrawScope.drawSpeaker(ink: Color, muted: Float) {
    drawPath(speakerCone, ink)
    val waves = (1f - muted / 0.55f).coerceIn(0f, 1f)
    if (waves > 0f) {
        for (i in 0..1) {
            val r = 2f + (2.4f + 3.7f * i) * waves
            drawArc(ink, -43f * waves, 86f * waves, false, Offset(-r, -r), Size(2 * r, 2 * r),
                alpha = waves, style = speakerWaveStroke)
        }
    }
    val cross = ((muted - 0.4f) / 0.6f).coerceIn(0f, 1f)
    if (cross > 0f) {
        val center = Offset(5.6f, 0f)
        val arm = Offset(2.6f, 2.6f) * cross
        drawLine(ink, center - arm, center + arm, 2.1f, StrokeCap.Round, alpha = cross)
        val other = Offset(arm.x, -arm.y)
        drawLine(ink, center - other, center + other, 2.1f, StrokeCap.Round, alpha = cross)
    }
}
