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

private const val SCENE_WIDTH = 320f
private const val SCENE_HEIGHT = 206f
internal const val SILENCE_SCENE_ASPECT_RATIO = SCENE_WIDTH / SCENE_HEIGHT
private val PhoneCenter = Offset(273f, 119f)

internal data class DemoPhoneState(val silenced: Boolean, val cue: Float, val focus: Float)

internal fun demoPhoneState(elapsedMs: Float, startMs: Int, endMs: Int): DemoPhoneState {
    val changedAt = if (elapsedMs >= endMs) endMs else startMs
    val cue = if (elapsedMs < changedAt) 1f else elapsedMs.progressFrom(changedAt, SOUND_CUE_MS)
    val entering = FastOutSlowInEasing.transform(elapsedMs.progressFrom(startMs, 350))
    val leaving = FastOutSlowInEasing.transform(elapsedMs.progressFrom(endMs, 350))
    return DemoPhoneState(elapsedMs >= startMs && elapsedMs < endMs, cue, entering * (1f - leaving))
}

internal fun DrawScope.inSilenceScene(content: DrawScope.() -> Unit) {
    val fit = minOf(size.width / SCENE_WIDTH, size.height / SCENE_HEIGHT)
    translate((size.width - SCENE_WIDTH * fit) / 2f, (size.height - SCENE_HEIGHT * fit) / 2f) {
        scale(fit, pivot = Offset.Zero, block = content)
    }
}

internal fun DrawScope.drawPhoneReadout(
    palette: AppAppearancePalette,
    phone: DemoPhoneState,
    phoneScale: Float = 1f,
    caseColor: Color = palette.heroShade,
) = scale(phoneScale, pivot = PhoneCenter) {
    val (_, cue, focus) = phone
    val iconCenter = PhoneCenter
    drawCircle(palette.accent.copy(alpha = 0.07f + focus * 0.11f), 30f, iconCenter)
    drawCircle(
        palette.accent.copy(alpha = (1f - cue) * 0.67f),
        radius = 21f + 16f * FastOutSlowInEasing.transform(cue),
        center = iconCenter,
        style = Stroke(1.5f),
    )
    drawRoundRect(palette.heroShade.copy(alpha = 0.15f), Offset(254f, 84f), Size(41f, 77f), CornerRadius(10f))
    drawRoundRect(caseColor, Offset(252f, 81f), Size(42f, 77f), CornerRadius(10f))
    val mutedScreen = lerp(palette.accent, palette.heroShade, 0.18f)
    val screen = lerp(palette.background, mutedScreen, focus)
    drawRoundRect(screen, Offset(255f, 84f), Size(36f, 71f), CornerRadius(7.5f))
    val phoneDetail = lerp(palette.strongAccent, Color.White, focus)
    drawRoundRect(phoneDetail.copy(alpha = 0.5f), Offset(269f, 89f), Size(8f, 1.7f), CornerRadius(0.85f))
    val emphasis = 1f + 0.10f * sin(PI * cue).toFloat()
    scale(emphasis, pivot = iconCenter) {
        drawCircle(lerp(palette.selectedFill, Color.White, focus), 13.8f, iconCenter)
        translate(iconCenter.x, iconCenter.y) {
            // Switch symbols on the crossing itself, then let the new strokes grow.
            drawSpeaker(palette.strongAccent, if (phone.silenced) 0.68f + 0.32f * focus else 0.3f * focus)
        }
    }
    drawRoundRect(phoneDetail.copy(alpha = 0.5f), Offset(267f, 149f), Size(12f, 1.4f), CornerRadius(0.7f))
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

/** Retract the waves into the speaker, then draw the two strokes of the mute mark. */
private fun DrawScope.drawSpeaker(ink: Color, muted: Float) {
    drawPath(speakerCone, ink)
    val waves = (1f - muted / 0.55f).coerceIn(0f, 1f)
    if (waves > 0f) {
        val stroke = Stroke(width = 1.85f, cap = StrokeCap.Round)
        for (i in 0..1) {
            val r = 2f + (2.4f + 3.7f * i) * waves
            drawArc(ink, -43f * waves, 86f * waves, false, Offset(-r, -r), Size(2 * r, 2 * r),
                alpha = waves, style = stroke)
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
