package com.tunisianprayertimes.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.sin

private fun Float.officeGesture(start: Int, rise: Int, hold: Int, fall: Int): Float {
    val t = progressFrom(start, rise) - progressFrom(start + rise + hold, fall)
    return t * t * (3f - 2f * t)
}

// Left side of the shared 320 x 206 scene. The dial and each person's phone stay on the right.
internal fun DrawScope.drawOffice(ms: Float) {
    val steel = Color(0xFF344960)
    val trousers = Color(0xFF273D50)
    val leather = Color(0xFF28706B)
    val skin = Color(0xFFBD7952)
    val shirt = Color(0xFF4277A6)
    val time = ms / 1_000f
    // Glance down in short bursts, then pause to read. Let the eyes lead the head.
    fun glanceAt(t: Float) = t.officeGesture(530, 380, 420, 510) +
        t.officeGesture(3_090, 450, 180, 400)
    val glance = glanceAt(ms)
    val gaze = glanceAt(ms + 120f)
    val blink = ms.officeGesture(1_830, 55, 25, 80) + ms.officeGesture(4_480, 60, 25, 75)
    val typing = 1f - ms.officeGesture(1_320, 220, 550, 170) - ms.officeGesture(4_310, 230, 420, 180)
    val wrist = 116f + 1.35f * sin(time * 19f) * typing
    val farWrist = 116f + 1.25f * sin(time * 16f + 1.7f) * typing

    drawOfficeWindow()
    drawOval(Color(0x14112E35), Offset(10f, 174f), Size(211f, 22f))
    drawOval(Color(0x16112E35), Offset(25f, 181f), Size(107f, 10f))
    drawOfficePlant()

    // Swivel chair, rear arm and far leg.
    drawLine(steel, Offset(70f, 141f), Offset(70f, 177f), 6f, StrokeCap.Round)
    for (x in listOf(42f, 70f, 97f)) {
        drawLine(steel, Offset(70f, 176f), Offset(x, 181f), 4.5f, StrokeCap.Round)
        drawCircle(trousers, 3.4f, Offset(x, 184f))
    }
    rotate(-9f, Offset(44f, 135f)) {
        drawRoundRect(leather, Offset(40f, 86f), Size(23f, 56f), CornerRadius(8f))
        drawRoundRect(Color(0xFF57978B), Offset(40f, 86f), Size(7f, 56f), CornerRadius(5f))
    }
    drawRoundRect(leather, Offset(40f, 134f), Size(61f, 11f), CornerRadius(5f))
    drawLine(trousers, Offset(75f, 127f), Offset(114f, 136f), 13f, StrokeCap.Round)
    drawLine(trousers, Offset(114f, 136f), Offset(135f, 177f), 12f, StrokeCap.Round)
    drawLine(Color(0xFF1D313C), Offset(133f, 180f), Offset(148f, 180f), 8f, StrokeCap.Round)
    drawLine(Color(0xFF2C5880), Offset(78f, 92f), Offset(105f, 109f), 11f, StrokeCap.Round)
    drawLine(skin, Offset(104f, 109f), Offset(135f, farWrist), 7f, StrokeCap.Round)

    // Near leg and the shirt over the lap.
    drawLine(steel, Offset(66f, 126f), Offset(105f, 137f), 16f, StrokeCap.Round)
    drawLine(steel, Offset(105f, 137f), Offset(110f, 179f), 14f, StrokeCap.Round)
    drawLine(Color(0xFF1D313C), Offset(108f, 183f), Offset(124f, 183f), 8f, StrokeCap.Round)
    drawLine(Color(0xFF925032), Offset(71f, 73f), Offset(71f, 91f), 14f, StrokeCap.Round)
    drawPath(Path().apply {
        moveTo(60f, 83f)
        quadraticTo(76f, 76f, 86f, 92f)
        lineTo(89f, 123f)
        quadraticTo(73f, 130f, 51f, 125f)
        quadraticTo(47f, 96f, 60f, 83f)
        close()
    }, shirt)
    drawPath(Path().apply {
        moveTo(60f, 82f)
        lineTo(75f, 92f)
        lineTo(78f, 82f)
        lineTo(86f, 91f)
        lineTo(81f, 95f)
        lineTo(76f, 92f)
        lineTo(68f, 97f)
        close()
    }, Color(0xFFD7E9F3))

    // His eyes follow the keyboard for a moment, then return to the screen.
    rotate(3f + 7f * glance, Offset(71f, 77f)) {
        val hair = Color(0xFF382D2D)
        drawRoundRect(skin, Offset(59f, 44f), Size(35f, 35f), CornerRadius(13f))
        drawPath(Path().apply {
            moveTo(92f, 57f)
            lineTo(97f, 66f)
            lineTo(92f, 67f)
        }, skin)
        drawPath(Path().apply {
            moveTo(61f, 71f)
            cubicTo(45f, 58f, 55f, 37f, 71f, 37f)
            cubicTo(82f, 34f, 90f, 43f, 96f, 41f)
            quadraticTo(97f, 53f, 79f, 51f)
            lineTo(74f, 65f)
            lineTo(67f, 64f)
            lineTo(66f, 72f)
            close()
        }, hair)
        drawCircle(Color(0xFFCC8964), 4.9f, Offset(70f, 62f))
        drawCircle(Color(0xFF9A573B), 2.1f, Offset(70f, 62f))
        drawLine(hair, Offset(74f, 59f), Offset(85f, 59f), 1.6f)
        drawRoundRect(hair, Offset(84f, 56f), Size(12f, 8f), CornerRadius(3f), style = Stroke(1.6f))
        val eye = Offset(90f - gaze, 60f + gaze)
        val lid = Offset(1.4f, 1.35f - 0.94f * blink)
        drawOval(hair, eye - lid, Size(2f * lid.x, 2f * lid.y))
        drawLine(Color(0xFF7C3E2D), Offset(88f, 71f), Offset(92f, 71f), 1.5f, StrokeCap.Round)
    }
    drawLine(Color(0xFF305D88), Offset(63f, 96f), Offset(81f, 117f), 14f, StrokeCap.Round)
    drawLine(skin, Offset(82f, 117f), Offset(120f, wrist), 8f, StrokeCap.Round)
    drawLine(Color(0xFF709CC3), Offset(78f, 113f), Offset(83f, 119f), 14f, StrokeCap.Round)
    drawLine(skin, Offset(118f, wrist), Offset(128f, wrist + 2f), 5f, StrokeCap.Round)

    // Laptop, windowside coffee and the desk's front edge.
    drawRoundRect(steel, Offset(114f, 120f), Size(66f, 4f), CornerRadius(2f))
    drawPath(Path().apply {
        moveTo(140f, 121f)
        lineTo(152f, 85f)
        quadraticTo(153f, 82f, 156f, 82f)
        lineTo(188f, 82f)
        quadraticTo(192f, 82f, 191f, 86f)
        lineTo(179f, 121f)
        close()
    }, Color(0xFF496176))
    drawLine(Color(0xFF9EB6C9), Offset(141f, 119f), Offset(153f, 85f), 2f, StrokeCap.Round)
    drawCircle(Color(0xFFDBEBEE), 3.3f, Offset(166f, 102f))
    drawCircle(leather, 4.6f, Offset(206f, 115f), style = Stroke(2.6f))
    drawRoundRect(leather, Offset(191f, 108f), Size(15f, 16f), CornerRadius(3f))
    drawLine(Color(0xFF9AC4B8), Offset(192f, 109f), Offset(205f, 109f), 2f)
    drawLine(steel, Offset(92f, 132f), Offset(85f, 184f), 6f, StrokeCap.Round)
    drawLine(steel, Offset(193f, 132f), Offset(200f, 184f), 6f, StrokeCap.Round)
    drawRoundRect(Color(0xFFA86B49), Offset(76f, 124f), Size(140f, 10f), CornerRadius(3f))
    drawRoundRect(Color(0xFFE8AC72), Offset(76f, 123f), Size(140f, 6f), CornerRadius(3f))
}

private fun DrawScope.drawOfficeWindow() {
    val frame = Color(0xFF97BABC)
    drawRoundRect(
        Brush.verticalGradient(listOf(Color(0xFFB7DCE9), Color(0xFFFFEDCE)), 14f, 99f),
        Offset(103f, 14f), Size(108f, 85f), CornerRadius(6f),
    )
    drawCircle(Color(0xFFFFE0A0), 11f, Offset(180f, 37f))
    val heights = intArrayOf(27, 44, 18, 32, 24, 38, 27)
    heights.forEachIndexed { index, height ->
        val left = 106f + 15f * index
        val top = 97f - height
        drawRect(if (index % 2 == 0) Color(0xFF91B8BD) else Color(0xFFABCACB),
            Offset(left, top), Size(13f, height.toFloat()))
        for (floor in 0 until height / 8) {
            drawRect(Color(0x80FFFFFF), Offset(left + 3f, top + 4f + floor * 8), Size(7f, 2.5f))
        }
    }
    drawRoundRect(frame, Offset(103f, 14f), Size(108f, 85f), CornerRadius(6f), style = Stroke(3f))
    drawLine(frame, Offset(154f, 15f), Offset(154f, 97f), 3f)
    drawRoundRect(Color(0xFFF8F2E5), Offset(98f, 96f), Size(118f, 6f), CornerRadius(2f))
}

private fun DrawScope.drawOfficePlant() {
    translate(23f, 158f) {
        val stem = Color(0xFF377965)
        drawLine(stem, Offset.Zero, Offset(0f, -34f), 2f, StrokeCap.Round)
        for (i in 0..4) {
            val side = if (i % 2 == 0) -1f else 1f
            val y = -6f - i * 6.5f
            drawPath(Path().apply {
                moveTo(0f, y)
                quadraticTo(side * 14f, y, side * 16f, y - 15f)
                quadraticTo(0f, y - 14f, 0f, y)
            }, if (side < 0f) stem else Color(0xFF6DA985))
        }
        drawRoundRect(Color(0xFFC87951), Offset(-11f, -2f), Size(22f, 26f), CornerRadius(5f))
        drawRoundRect(Color(0xFFE89C6C), Offset(-13f, -3f), Size(26f, 6f), CornerRadius(2f))
    }
}
