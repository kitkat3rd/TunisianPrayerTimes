package com.tunisianprayertimes.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val ClockFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)

/** A single illustrative interval for all onboarding scenes, independent of saved prayer rules. */
internal object DhuhrExample {
    const val START = 12 * 60 + 45
    const val END = 13 * 60 + 15
    const val DURATION = END - START
    fun isActive(minutes: Float) = minutes >= START && minutes < END

    val startText = ClockFormat.format(LocalTime.ofSecondOfDay(START * 60L))
    val endText = ClockFormat.format(LocalTime.ofSecondOfDay(END * 60L))
    val range = "$startText – $endText"
}

/** The clock stays in the same place throughout both examples. */
internal class DhuhrPreviewClock(private val palette: AppAppearancePalette) {
    private val text = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        color = palette.strongAccent.toArgb()
    }
    private val numbers = (1..12).map(Int::toString)
    private var lastMinute = -1
    private var digital = ""

    fun draw(scope: DrawScope, minutes: Float, highlight: Float) = with(scope) {
        val radius = 38.5f
        val center = Offset(271f, 42f)
        fun at(turn: Float, length: Float): Offset {
            val angle = turn * PI * 2
            return center + Offset(sin(angle).toFloat(), -cos(angle).toFloat()) * (radius * length)
        }
        val minute = minutes.toInt().mod(1440)
        if (lastMinute != minute) {
            lastMinute = minute
            digital = ClockFormat.format(LocalTime.ofSecondOfDay(minute * 60L))
        }
        val active = DhuhrExample.isActive(minutes)
        val ink = palette.strongAccent
        val topLeft = center - Offset(radius, radius)
        val diameter = Size(radius * 2, radius * 2)
        val startAngle = (DhuhrExample.START % 60) * 6f - 90f
        val sweep = DhuhrExample.DURATION * 6f
        drawCircle(palette.heroShade.copy(alpha = 0.10f), radius, center + Offset(0f, radius * 0.06f))
        drawCircle(palette.background, radius, center)
        drawArc(palette.accent.copy(alpha = if (active) 0.18f else 0.07f), startAngle, sweep, true, topLeft, diameter)
        drawCircle(ink.copy(alpha = 0.38f), radius, center, style = Stroke(radius * 0.032f))
        val elapsed = ((minutes - DhuhrExample.START) / DhuhrExample.DURATION).coerceIn(0f, 1f)
        val track = Stroke(radius * 0.075f, cap = StrokeCap.Round)
        drawArc(palette.accent.copy(alpha = 0.42f), startAngle, sweep, false, topLeft, diameter, style = track)
        if (elapsed > 0f) {
            drawArc(palette.accent, startAngle, sweep * elapsed, false, topLeft, diameter, style = track)
        }
        if (active) {
            val tip = at(minutes / 60f, 1f)
            drawCircle(palette.background, 3.3f, tip)
            drawCircle(palette.accent, 2.45f, tip)
        }
        if (highlight > 0f) {
            drawCircle(palette.accent.copy(alpha = highlight), radius - 0.5f, center, style = Stroke(3.5f))
            drawCircle(palette.accent.copy(alpha = 0.16f * highlight), radius, center)
        }

        val canvas = drawContext.canvas.nativeCanvas
        text.textSize = 9.6f
        val baseline = -(text.ascent() + text.descent()) * 0.5f
        numbers.forEachIndexed { index, number ->
            val point = at((index + 1) / 12f, 0.775f)
            canvas.drawText(number, point.x, point.y + baseline, text)
        }
        drawLine(ink, center, at(minutes / 720f, 0.43f), radius * 0.075f, StrokeCap.Round)
        drawLine(palette.accent, center, at(minutes / 60f, 0.605f), radius * 0.046f, StrokeCap.Round)
        drawCircle(ink, radius * 0.062f, center)
        text.textSize = 15f
        canvas.drawText(digital, center.x, 96f, text)
    }
}
