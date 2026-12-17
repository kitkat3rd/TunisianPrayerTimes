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
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.sin

// A second person spends the entire Dhuhr window at his desk. Allow time to
// read 12:45 and 13:15 on either side of the faster sweep through the half hour.
internal const val OFFICE_PERIOD_START_MS = 1_350
internal const val OFFICE_PERIOD_END_MS = OFFICE_PERIOD_START_MS + 7_500
internal const val OFFICE_PRAYER_MS = (OFFICE_PERIOD_START_MS + OFFICE_PERIOD_END_MS) / 2
internal const val OFFICE_DURATION_MS = OFFICE_PERIOD_END_MS + 1_200
private val AudiblePhone = DemoPhoneState(silenced = false, cue = 1f, focus = 0f)

internal fun officePhoneAt(ms: Float, mosque: Boolean) =
    if (mosque) AudiblePhone else demoPhoneState(ms, OFFICE_PERIOD_START_MS, OFFICE_PERIOD_END_MS)

internal fun officeMinuteAt(ms: Float): Float {
    val start = DhuhrExample.START.toFloat()
    return when {
        ms < OFFICE_PERIOD_START_MS -> start - 1f + ms / OFFICE_PERIOD_START_MS
        ms < OFFICE_PERIOD_END_MS -> {
            // Ease into and out of the half hour without stopping the clock.
            val t = ms.progressFrom(OFFICE_PERIOD_START_MS, OFFICE_PERIOD_END_MS - OFFICE_PERIOD_START_MS)
            start + DhuhrExample.DURATION * (0.2f * t + 0.8f * t * t * (3f - 2f * t))
        }
        else -> DhuhrExample.END + (ms - OFFICE_PERIOD_END_MS) / 2_500f
    }
}

private fun Float.officeGesture(start: Int, rise: Int, hold: Int, fall: Int): Float {
    val t = progressFrom(start, rise) - progressFrom(start + rise + hold, fall)
    return t * t * (3f - 2f * t)
}

// Keep illustration geometry out of the frame loop.
private object OfficeArt {
    val ink = Color(0xFF243E52)
    val navy = Color(0xFF34546D)
    val teal = Color(0xFF24736E)
    val skin = Color(0xFFBF7951)
    val hair = Color(0xFF382D2D)
    val rim = Stroke(1.6f)
    val handle = Stroke(2.6f)
    val windowFrame = Stroke(3f)
    val sky = Brush.verticalGradient(listOf(Color(0xFFA8D8E9), Color(0xFFFFEFCE)), 16f, 90f)
    val skyline = intArrayOf(21, 37, 26, 14, 33, 22, 38)
    val cloud = Path().apply {
        moveTo(-15f, 0f)
        quadraticTo(-14f, -6.5f, -8f, -5f)
        cubicTo(-6f, -13f, 4f, -13f, 6f, -6f)
        quadraticTo(14f, -8f, 15f, 0f)
        close()
    }
    val leaf = Path().apply {
        moveTo(0f, 0f)
        quadraticTo(12f, -1f, 13f, -14f)
        quadraticTo(0f, -13f, 0f, 0f)
        close()
    }
    val shirt = Path().apply {
        moveTo(55f, 83f)
        quadraticTo(72f, 76f, 81f, 92f)
        lineTo(85f, 125f)
        quadraticTo(68f, 129f, 47f, 125f)
        quadraticTo(43f, 96f, 55f, 83f)
        close()
    }
    val collar = Path().apply {
        moveTo(55f, 82f)
        lineTo(70f, 91f)
        lineTo(73f, 82f)
        lineTo(81f, 91f)
        lineTo(77f, 95f)
        lineTo(71f, 92f)
        lineTo(63f, 97f)
        close()
    }
    val nose = Path().apply {
        moveTo(87f, 57f)
        lineTo(92f, 66f)
        lineTo(87f, 67f)
        close()
    }
    val fringe = Path().apply {
        moveTo(56f, 71f)
        cubicTo(40f, 58f, 50f, 37f, 66f, 37f)
        cubicTo(77f, 34f, 85f, 43f, 91f, 41f)
        quadraticTo(92f, 53f, 74f, 51f)
        lineTo(69f, 65f)
        lineTo(62f, 64f)
        lineTo(61f, 72f)
        close()
    }
    val shoe = Path().apply {
        moveTo(-6f, 0f)
        quadraticTo(-7f, -6f, -5f, -8f)
        lineTo(4f, -8f)
        cubicTo(9f, -4f, 16f, -7f, 16f, 0f)
        close()
    }
    val lid = Path().apply {
        moveTo(140f, 121f)
        lineTo(152f, 85f)
        quadraticTo(153f, 82f, 156f, 82f)
        lineTo(185f, 82f)
        quadraticTo(189f, 82f, 188f, 86f)
        lineTo(176f, 121f)
        close()
    }
    val steam = Path().apply {
        moveTo(0f, 0f)
        cubicTo(-5f, -6f, 4f, -8f, 0f, -14f)
    }
}

internal fun DrawScope.drawOffice(ms: Float) {
    val fit = minOf(size.width / 226f, size.height / 206f)
    translate((size.width - 226f * fit) / 2f, (size.height - 206f * fit) / 2f) {
        scale(fit, pivot = Offset.Zero) { drawWorkstation(ms) }
    }
}

private fun DrawScope.drawWorkstation(ms: Float) {
    drawOfficeWindow(ms)
    drawOval(Color(0x16112E35), Offset(5f, 175f), Size(216f, 21f))
    drawOval(Color(0x14112E35), Offset(28f, 181f), Size(130f, 9f))
    drawOfficePlant()
    drawOfficeSeat()
    drawOfficeDesk(ms)
    drawWorker(ms)
}

private fun DrawScope.drawOfficeSeat() = with(OfficeArt) {
    drawLine(navy, Offset(63f, 141f), Offset(63f, 177f), 6f)
    repeat(3) { i ->
        val x = 40f + 23f * i
        drawLine(navy, Offset(63f, 176f), Offset(x, 181f), 4f, StrokeCap.Round)
        drawCircle(ink, 3.4f, Offset(x, 184f))
    }
    rotate(-8f, Offset(44f, 135f)) {
        drawRoundRect(teal, Offset(39f, 85f), Size(21f, 57f), CornerRadius(8f))
        drawRoundRect(Color(0xFF599E93), Offset(39f, 85f), Size(6f, 54f), CornerRadius(5f))
    }
    drawRoundRect(teal, Offset(39f, 134f), Size(55f, 11f), CornerRadius(5f))
    // The ankles meet the uppers and both soles rest at the same depth as the casters.
    fun leg(hip: Offset, knee: Offset, ankle: Offset, fabric: Color) {
        drawLine(fabric, hip, knee, 15f, StrokeCap.Round)
        drawLine(fabric, knee, ankle, 12f, StrokeCap.Round)
        translate(ankle.x, ankle.y + 8f) {
            drawPath(shoe, Color(0xFF203240))
            drawRoundRect(Color(0xFF516D77), Offset(-6.5f, -1f), Size(23f, 2.4f), CornerRadius(1f))
        }
    }
    leg(Offset(74f, 127f), Offset(121f, 136f), Offset(140f, 175f), ink)
    leg(Offset(56f, 128f), Offset(109f, 138f), Offset(114f, 178f), navy)
}

private fun DrawScope.drawOfficeDesk(ms: Float) = with(OfficeArt) {
    drawLine(ink, Offset(102f, 130f), Offset(98f, 184f), 6f, StrokeCap.Round)
    drawLine(navy, Offset(195f, 130f), Offset(203f, 184f), 6f, StrokeCap.Round)
    drawRoundRect(Color(0xFFA86B49), Offset(89f, 124f), Size(127f, 10f), CornerRadius(3f))
    drawRoundRect(Color(0xFFE8AC72), Offset(89f, 123f), Size(127f, 6f), CornerRadius(3f))
    drawRoundRect(ink, Offset(108f, 119f), Size(69f, 4f), CornerRadius(2f))
    repeat(6) { key ->
        drawRoundRect(navy, Offset(110f + 5.2f * key, 117f), Size(4.3f, 2.5f), CornerRadius(0.7f))
    }
    drawPath(lid, Color(0xFF49687F))
    drawLine(Color(0xFFABC7D3), Offset(141f, 119f), Offset(153f, 85f), 2f, StrokeCap.Round)
    drawCircle(Color(0xFFDBEBEE), 3.3f, Offset(165f, 102f))

    drawCircle(teal, 4.5f, Offset(207f, 115f), style = handle)
    drawRoundRect(teal, Offset(190f, 107f), Size(17f, 16f), CornerRadius(4f))
    drawOval(Color(0xFF9AC4B8), Offset(190f, 105f), Size(17f, 4.5f))
    drawOval(Color(0xFF664330), Offset(192f, 106f), Size(13f, 2.5f))
    repeat(2) { i ->
        val phase = (ms / 2_400f + i * 0.5f) % 1f
        translate(198f + 4f * phase, 106f - 19f * phase) {
            drawPath(steam, Color.White, alpha = 1.8f * phase * (1f - phase), style = rim)
        }
    }
}

private fun DrawScope.drawWorker(ms: Float) = with(OfficeArt) {
    fun glanceAt(t: Float) = t.officeGesture(490, 340, 430, 480) +
        t.officeGesture(3_090, 410, 180, 400) + t.officeGesture(6_330, 300, 240, 450)
    val glance = glanceAt(ms)
    val gaze = glanceAt(ms + 120f)
    val blink = ms.officeGesture(1_830, 55, 25, 80) + ms.officeGesture(4_480, 60, 25, 75) +
        ms.officeGesture(7_750, 55, 35, 85)
    val reading = ms.officeGesture(1_360, 250, 580, 280) + ms.officeGesture(4_130, 320, 540, 300) +
        ms.officeGesture(7_490, 300, 690, 350)
    val breathing = sin(ms * 0.0019f)
    val lean = 0.4f + 1.3f * glance + 3.1f * reading
    val shoulderShift = 0.56f * lean
    val rise = 0.7f * breathing
    // Each burst alternates the hands. While reading, the fingers rest on the keys.
    val beat = ms * 0.016f + 0.75f * sin(ms * 0.0048f)
    val typing = (1f - reading) * (1f - ms.progressFrom(OFFICE_PERIOD_END_MS + 700, 420))
    drawTypingArm(false, shoulderShift, rise, typing * (0.5f + 0.5f * sin(beat)))
    translate(0f, -rise) {
        rotate(lean, Offset(66f, 126f)) {
            drawLine(Color(0xFF925032), Offset(66f, 73f), Offset(66f, 91f), 14f, StrokeCap.Round)
            drawPath(shirt, Color(0xFF4277A6))
            drawPath(collar, Color(0xFFD7E9F3))
            // Let the eyes find the keyboard first, then pivot the head at the neck.
            rotate(3f + 9f * glance - reading, Offset(66f, 77f)) {
                drawRoundRect(skin, Offset(54f, 44f), Size(35f, 35f), CornerRadius(13f))
                drawPath(nose, skin)
                drawPath(fringe, hair)
                drawCircle(Color(0xFFCC8964), 4.8f, Offset(65f, 62f))
                drawCircle(Color(0xFF9A573B), 2.1f, Offset(65f, 62f))
                drawLine(hair, Offset(69f, 59f), Offset(79f, 59f), 1.7f, StrokeCap.Round)
                drawRoundRect(Color(0x44E7F7FA), Offset(79f, 55f), Size(12f, 9f), CornerRadius(3f))
                drawRoundRect(hair, Offset(79f, 55f), Size(12f, 9f), CornerRadius(3f), style = rim)
                val eye = Offset(85.5f - gaze, 59.7f + gaze)
                val radius = Offset(1.5f, 1.5f - 1.1f * blink)
                drawOval(hair, eye - radius, Size(2f * radius.x, 2f * radius.y))
                drawArc(Color(0xFF733C2D), 75f, 54f, false, Offset(81f, 65f), Size(10f, 6f), style = rim)
            }
        }
    }
    drawTypingArm(true, shoulderShift, rise, typing * (0.5f - 0.5f * sin(beat + 0.35f)))
}

private fun DrawScope.drawTypingArm(near: Boolean, shift: Float, rise: Float, lift: Float) {
    val shoulder = if (near) Offset(57f + shift, 96f - rise) else Offset(74f + shift, 92f - rise)
    val elbow = if (near) Offset(76f, 115f) else Offset(100f, 107f)
    val wrist = if (near) Offset(114f, 112.5f - 1.2f * lift) else Offset(125f, 111f - lift)
    val knuckle = wrist + Offset(6f, -0.5f - lift)
    val fingertip = Offset(knuckle.x + 5.5f, 116.7f - 3.4f * lift)
    val hand = if (near) OfficeArt.skin else Color(0xFFA66140)
    drawLine(hand, elbow, wrist, 8f, StrokeCap.Round)
    drawLine(hand, wrist, knuckle, 6.7f, StrokeCap.Round)
    drawLine(hand, knuckle, fingertip, 4f, StrokeCap.Round)
    drawLine(if (near) Color(0xFF305D88) else Color(0xFF294F78), shoulder, elbow, 14f, StrokeCap.Round)
    drawLine(if (near) Color(0xFF709CC3) else Color(0xFF467399), elbow - Offset(4.5f, 4.5f),
        elbow + Offset(4.5f, 4.5f), 5f, StrokeCap.Round)
}

private fun DrawScope.drawOfficeWindow(ms: Float) = with(OfficeArt) {
    val frame = Color(0xFF95B8BA)
    drawRoundRect(sky, Offset(105f, 14f), Size(106f, 85f), CornerRadius(6f))
    val drift = ms / OFFICE_DURATION_MS
    val sun = Offset(187f - 9f * drift, 35f + 1.5f * drift)
    drawCircle(Color(0x39FFECB8), 15f, sun)
    drawCircle(Color(0xFFFFDF95), 10.5f, sun)
    translate(124f + 12f * drift, 43f) { drawPath(cloud, Color(0xB3FFFFFF)) }
    skyline.forEachIndexed { index, height ->
        val left = 107f + 15f * index
        val top = 97f - height
        drawRect(if (index % 2 == 0) Color(0xFF91B8BD) else Color(0xFFABCACB),
            Offset(left, top), Size(12f, height.toFloat()))
        drawRect(Color(0xFF81A7AC), Offset(left, top), Size(12f, 1.6f))
        repeat(height / 8) { floor ->
            drawRect(Color(0x97FFFFFF), Offset(left + 3f, top + 4f + floor * 8), Size(6f, 2.5f))
        }
    }
    drawRoundRect(frame, Offset(105f, 14f), Size(106f, 85f), CornerRadius(6f), style = windowFrame)
    drawLine(frame, Offset(157f, 15f), Offset(157f, 97f), 3f)
    drawRoundRect(Color(0xFFF9F2E0), Offset(100f, 96f), Size(116f, 5f), CornerRadius(2f))
}

private fun DrawScope.drawOfficePlant() {
    translate(20f, 158f) {
        val stem = Color(0xFF377965)
        drawLine(stem, Offset.Zero, Offset(0f, -34f), 2f, StrokeCap.Round)
        repeat(5) { i ->
            val left = i % 2 == 0
            translate(0f, -6f - i * 6.5f) {
                scale(if (left) -1f else 1f, 1f, pivot = Offset.Zero) {
                    drawPath(OfficeArt.leaf, if (left) stem else Color(0xFF6DA985))
                }
            }
        }
        drawRoundRect(Color(0xFFC87951), Offset(-11f, -2f), Size(22f, 26f), CornerRadius(5f))
        drawRoundRect(Color(0xFFE89C6C), Offset(-13f, -3f), Size(26f, 6f), CornerRadius(2f))
    }
}
