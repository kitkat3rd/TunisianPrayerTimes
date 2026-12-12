package com.tunisianprayertimes.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import com.tunisianprayertimes.ui.theme.GoldLight
import kotlin.math.abs

private val Skin = Color(0xFFD69261)
private val Hair = Color(0xFF422F27)
private val Pants = Color(0xFF18354A)
private val Rim = Color.White.copy(alpha = 0.94f)

internal fun DrawScope.drawCityVisitor(
    walker: CityWalker,
    palette: AppAppearancePalette,
    byLocation: Boolean,
    figureScale: Float,
) {
    val forward = walker.direction
    val side = Offset(-forward.y, forward.x)
    val ground = walker.position
    val hip = ground - Offset(0f, 10.5f + walker.bounce * 0.72f)
    val marker = 1f - walker.prayer
    drawOval(Color.Black.copy(alpha = 0.19f), ground - Offset(9f, 3f), Size(20f, 8f))
    val markerColor = if (byLocation && walker.phone.silenced) palette.accent else Color(0xFF275E96)
    drawOval(Rim, ground - Offset(11f, 5f), Size(22f, 11f), alpha = marker)
    drawOval(markerColor, ground - Offset(9f, 3f), Size(18f, 7f), alpha = marker)

    fun leg(foot: CityFoot, sign: Float) {
        // Keep horizontal contacts anchored to the map. Shorten the stride in
        // depth to match the foreshortened body when walking north or south.
        val stride = (foot.ground - ground) / figureScale
        val ankle = ground + Offset(stride.x, stride.y * 0.46f - foot.lift - 1.7f)
        val upper = hip + side * (sign * 3f)
        val knee = lerp(upper, ankle, 0.5f) + forward * (1f + foot.lift)
        drawLine(Pants, upper, knee, 4.9f, StrokeCap.Round)
        drawLine(Pants, knee, ankle, 4.2f, StrokeCap.Round)
        drawLine(Hair, ankle, ankle + Offset(forward.x * 2.6f, forward.y), 4.1f, StrokeCap.Round)
    }
    leg(walker.left, -1f)
    leg(walker.right, 1f)

    val chest = hip - Offset(0f, 7f) + forward * 1.1f
    val holding = walker.phoneVisible
    val profile = abs(forward.x)
    fun arm(sign: Float) {
        val shoulder = chest + side * (sign * 6.6f)
        val grip = if (sign > 0) holding else 0f
        val swing = sign * walker.swing * (2.7f + 4f * profile)
        val relaxed = hip + side * (sign * 9.5f) + forward * swing
        val reading = chest + side * 10.6f + forward * (3.4f + 7.3f * profile) + Offset(0f, 3f)
        val folded = chest + side * (sign * 3.5f) + forward * 1.5f
        val atRest = lerp(lerp(relaxed, reading, grip), folded, walker.prayer)
        val raised = chest + side * (sign * 10.8f) - Offset(0f, 8f)
        val hand = lerp(atRest, raised, walker.raisedHands)
        val elbow = lerp(shoulder, hand, 0.48f) + side * (sign * (1.4f + 2.6f * walker.prayer)) +
            Offset(0f, 2.4f + 4.4f * walker.prayer)
        drawLine(palette.strongAccent, shoulder, elbow, 5f, StrokeCap.Round)
        drawLine(Skin, elbow, hand, 3.6f, StrokeCap.Round)
        if (grip > 0f) {
            val center = hand + forward * 1.9f - Offset(0f, 2.6f)
            rotate(forward.x * 11f, center) {
                val screen = if (walker.phone.silenced) palette.accent else Color.White
                drawRoundRect(Pants, center - Offset(3f, 4.7f), Size(6f, 9.4f), CornerRadius(1.3f), alpha = grip)
                drawRoundRect(screen, center - Offset(2f, 3.5f), Size(4f, 6.6f), CornerRadius(0.7f), alpha = grip)
            }
        }
        drawCircle(Skin, 2.2f, hand)
    }

    val near = if (forward.x < 0f) -1f else 1f
    arm(-near)
    val behind = profile < 0.23f && forward.y < 0f
    if (behind) arm(near)
    val halfWidth = 8.5f - 1.6f * profile
    val top = chest - Offset(halfWidth, 6f)
    val torso = Size(halfWidth * 2f, 16f)
    val curve = CornerRadius(5.5f)
    drawRoundRect(Rim, top, torso, curve, style = Stroke(2.2f))
    drawRoundRect(palette.strongAccent, top, torso, curve)
    drawRoundRect(palette.accent, top + Offset(1.6f, 0.5f), Size(torso.width - 3.2f, 13f), curve)
    drawLine(GoldLight, chest - Offset(4.5f, 1f), chest + Offset(4.5f, -1f), 1.2f, StrokeCap.Round)
    if (!behind) arm(near)

    // Looking down on the same small figure from four directions, the hairline
    // recedes toward the back of the head as the visitor turns toward the viewer.
    val head = chest + forward * (1f + walker.prayer) - Offset(0f, 8f - 1.6f * walker.prayer)
    val face = ((forward.y + 1f) * 0.5f).coerceIn(0f, 1f)
    drawCircle(Rim, 9.1f, head)
    drawCircle(Skin, 8.1f, head)
    drawCircle(Skin, 1.65f * profile, head + Offset(forward.x * 7.9f, 2.6f))
    val hairTop = head - Offset(8f + 0.7f * forward.x, 8.2f)
    drawRoundRect(Hair, hairTop, Size(16f, 16.4f - 9.1f * face), CornerRadius(7.5f))
    drawCircle(Hair, 2.5f, head - Offset(4.3f * forward.x, 0.8f))
    drawOval(Color.White.copy(alpha = 0.13f), head - Offset(5f, 6.6f), Size(7.2f, 2.8f))
    for (sign in listOf(-1f, 1f)) {
        val eye = head + Offset(5f * forward.x + 3.2f * sign * (1f - profile), 3f)
        drawCircle(Hair, 0.88f, eye, alpha = (face * 2f).coerceAtMost(1f))
    }
}
