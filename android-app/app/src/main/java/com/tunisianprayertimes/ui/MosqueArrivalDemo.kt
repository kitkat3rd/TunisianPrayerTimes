package com.tunisianprayertimes.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.ceil
import kotlin.math.sin
import kotlin.math.sqrt

internal const val MOSQUE_PREVIEW_DURATION_MS = 9_500
private const val WALK_IN_START_MS = 650
private const val WALK_IN_BRAKE_START_MS = 3_070
private const val ARRIVAL_CONFIRMED_MS = 3_340
private const val WALK_DURATION_MS = 3_500
private const val CLOSING_STEP_DELAY_MS = 220
private const val WALK_IN_END_MS = WALK_IN_START_MS + WALK_DURATION_MS + CLOSING_STEP_DELAY_MS
private const val PRAYER_START_MS = 4_900
private const val PRAYER_END_MS = 7_300
private const val WALK_OUT_START_MS = 7_950
private const val DEPARTURE_CONFIRMED_MS = 10_230
private const val WALK_OUT_END_MS = WALK_OUT_START_MS + WALK_DURATION_MS
private const val SOUND_CUE_MS = 580

private const val SCENE_WIDTH = 320f
private const val SCENE_HEIGHT = 206f
internal const val SILENCE_SCENE_ASPECT_RATIO = SCENE_WIDTH / SCENE_HEIGHT
private val PhoneCenter = Offset(273f, 119f)
private const val VISITOR_SCALE = 1.22f
private const val WALK_STEP_COUNT = 8
private const val ROUTE_SEGMENTS = 32
private const val TOE_OFF_PHASE = 0.12f
private const val HEEL_STRIKE_PHASE = 0.86f
internal const val MOSQUE_DEMO_FRONT_EDGE = 161f
private val OutsideMosque = Offset(40f, 184f)
private val PathBend = Offset(80f, 175f)
private val PrayerSpot = Offset(118f, 143f)
private val RouteDistances = FloatArray(ROUTE_SEGMENTS + 1).apply {
    var previous = OutsideMosque
    for (segment in 1..ROUTE_SEGMENTS) {
        val point = routePoint(segment.toFloat() / ROUTE_SEGMENTS)
        this[segment] = this[segment - 1] + (point - previous).getDistance()
        previous = point
    }
}

internal enum class MosqueDemoPhase(val silenced: Boolean) {
    Approach(false),
    Arrival(true),
    Prayer(true),
    Departure(true),
    SoundRestored(false),
    AfterVisit(false),
}

internal data class MosqueDemoFrame(
    val phase: MosqueDemoPhase,
    val position: Offset,
    val farFoot: MosqueDemoFoot,
    val nearFoot: MosqueDemoFoot,
    val walkStrength: Float,
    val bodyRise: Float,
    val weightShift: Float,
    val armSwing: Float,
    val facing: Float,
    val headFacing: Float,
    val foldedHands: Float,
    val handAtPocket: Float,
    val handsetOpacity: Float,
    val phone: DemoPhoneState,
) {
    val facingMosque: Float get() = 1f - abs(facing)
    val soundCue: Float get() = phone.cue
    val boundaryFocus: Float get() = phone.focus
}

internal data class MosqueDemoFoot(val ground: Offset, val lift: Float, val pitch: Float, val facing: Float)

internal fun mosqueDemoPhase(elapsedMs: Float) = when {
    elapsedMs < ARRIVAL_CONFIRMED_MS -> MosqueDemoPhase.Approach
    elapsedMs < PRAYER_START_MS -> MosqueDemoPhase.Arrival
    elapsedMs < PRAYER_END_MS -> MosqueDemoPhase.Prayer
    elapsedMs < DEPARTURE_CONFIRMED_MS -> MosqueDemoPhase.Departure
    elapsedMs < WALK_OUT_END_MS -> MosqueDemoPhase.SoundRestored
    else -> MosqueDemoPhase.AfterVisit
}

private fun Float.fraction(start: Int, end: Int): Float = ((this - start) / (end - start)).coerceIn(0f, 1f)

private fun Float.ease(start: Int, end: Int): Float = FastOutSlowInEasing.transform(fraction(start, end))

private fun Float.smoothStep(): Float {
    val t = coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun Float.transition(start: Int, end: Int): Float = fraction(start, end).smoothStep()

// Only signal a change once the walker has both feet across the edge. All readouts
// use this same conversion, including the two seconds of stillness during prayer.
private const val PREVIEW_OFFSET_MS = 400f
private const val PREVIEW_SPEED = 1.2f
private fun previewMs(walkMs: Int) = ceil((walkMs - PREVIEW_OFFSET_MS) / PREVIEW_SPEED).toInt()
internal val previewArrivalMs = previewMs(ARRIVAL_CONFIRMED_MS)
internal val previewPrayerStartMs = previewMs(PRAYER_START_MS)
internal val previewPrayerEndMs = previewMs(PRAYER_END_MS)
internal val previewDepartureMs = previewMs(DEPARTURE_CONFIRMED_MS)

internal fun mosquePreviewTime(elapsedMs: Float): Float =
    PREVIEW_OFFSET_MS + elapsedMs.coerceIn(0f, MOSQUE_PREVIEW_DURATION_MS.toFloat()) * PREVIEW_SPEED

private fun routePoint(parameter: Float): Offset = lerp(
    lerp(OutsideMosque, PathBend, parameter), lerp(PathBend, PrayerSpot, parameter), parameter,
)

private fun routeParameter(distanceFraction: Float, returning: Boolean): Float {
    val progress = if (returning) 1f - distanceFraction else distanceFraction
    val distance = RouteDistances.last() * progress.coerceIn(0f, 1f)
    val index = RouteDistances.binarySearch(distance)
    if (index >= 0) return index.toFloat() / ROUTE_SEGMENTS
    val right = -index - 1
    val left = right - 1
    val fraction = (distance - RouteDistances[left]) / (RouteDistances[right] - RouteDistances[left])
    return (left + fraction) / ROUTE_SEGMENTS
}

private fun walkPosition(stepTime: Float, returning: Boolean): Offset {
    // Ramp up over the first step, cruise at a steady stride, then shorten the closing steps.
    val start = 0.9f
    val stop = 2.1f
    val strides = WALK_STEP_COUNT - (start + stop) / 2f
    val remaining = WALK_STEP_COUNT - stepTime
    val walked = when {
        stepTime < start -> stepTime * stepTime / (2f * start * strides)
        remaining < stop -> 1f - remaining * remaining / (2f * stop * strides)
        else -> (stepTime - start / 2f) / strides
    }
    return routePoint(routeParameter(walked, returning))
}

private fun footfall(step: Int, near: Boolean, returning: Boolean): Offset {
    // Space the moving contacts by distance, with a shorter step out of the turn.
    val first = if (returning) 0.11f else 0.15f
    val progress = when {
        step < 0 -> 0f
        step >= WALK_STEP_COUNT - 2 -> 1f
        else -> first + (0.885f - first) * step / (WALK_STEP_COUNT - 3)
    }
    val parameter = routeParameter(progress, returning)
    val track = if (progress == 0f || progress == 1f) {
        Offset(4.3f * VISITOR_SCALE, 0f)
    } else {
        val tangent = lerp(PathBend - OutsideMosque, PrayerSpot - PathBend, parameter)
        Offset(-tangent.y, tangent.x) * (2.35f / tangent.getDistance())
    }
    val side = if (near) 1f else -1f
    return routePoint(parameter) + track * side
}

private fun Float.swingProgress(step: Int): Float =
    ((this - step - TOE_OFF_PHASE) / (HEEL_STRIKE_PHASE - TOE_OFF_PHASE)).smoothStep()

private fun Float.supportFor(step: Int): Float =
    ((this - step + 0.28f) / 0.46f).smoothStep() * ((step + 0.92f - this) / 0.36f).smoothStep()

private fun walkingFoot(stepTime: Float, near: Boolean, returning: Boolean, facing: Float): MosqueDemoFoot {
    val currentStep = stepTime.toInt().coerceAtMost(WALK_STEP_COUNT - 1)
    val nearFootSteps = currentStep % 2 == 1
    val step = if (nearFootSteps == near) currentStep else currentStep - 1
    val start = footfall(step - 2, near, returning)
    val landing = footfall(step, near, returning)
    val phase = stepTime - step
    val travel = stepTime.swingProgress(step)
    val stride = ((landing - start).getDistance() / 20f).coerceAtMost(1f)
    // Roll off the toe before leaving the ground, then lead with the heel and settle flat.
    val push = (phase / 0.29f).smoothStep() * ((0.59f - phase) / 0.30f).smoothStep()
    val strike = ((phase - 0.55f) / 0.28f).smoothStep() * ((1f - phase) / 0.17f).smoothStep()
    val arch = 4f * travel * (1f - travel)
    return MosqueDemoFoot(
        ground = lerp(start, landing, travel),
        lift = stride * arch * (3.9f - 1.85f * travel),
        pitch = stride * (0.52f * push - 0.27f * strike),
        facing = facing,
    )
}

internal data class DemoPhoneState(val silenced: Boolean, val cue: Float, val focus: Float)

internal fun demoPhoneState(elapsedMs: Float, startMs: Int, endMs: Int): DemoPhoneState {
    val changedAt = if (elapsedMs >= endMs) endMs else startMs
    val cue = if (elapsedMs < changedAt) 1f else elapsedMs.fraction(changedAt, changedAt + SOUND_CUE_MS)
    val entering = elapsedMs.ease(startMs, startMs + 350)
    val leaving = elapsedMs.ease(endMs, endMs + 350)
    return DemoPhoneState(elapsedMs >= startMs && elapsedMs < endMs, cue, entering * (1f - leaving))
}

internal fun mosqueDemoFrame(
    elapsedMs: Float,
    phone: DemoPhoneState = demoPhoneState(elapsedMs, ARRIVAL_CONFIRMED_MS, DEPARTURE_CONFIRMED_MS),
): MosqueDemoFrame {
    val returning = elapsedMs >= WALK_OUT_START_MS
    val progress = if (returning) {
        elapsedMs.fraction(WALK_OUT_START_MS, WALK_OUT_END_MS)
    } else {
        // Gradually give the closing steps more time to settle.
        val braking = elapsedMs.fraction(WALK_IN_BRAKE_START_MS, WALK_IN_END_MS)
        val walkClock = elapsedMs - CLOSING_STEP_DELAY_MS * braking * braking
        walkClock.fraction(WALK_IN_START_MS, WALK_IN_START_MS + WALK_DURATION_MS)
    }
    // Take a little longer to set off than to bring the feet together at the end.
    val stepTime = progress * WALK_STEP_COUNT - 1.2f * progress * (1f - progress)
    val walkStrength = (stepTime / 1.1f).smoothStep() * ((WALK_STEP_COUNT - stepTime) / 1.1f).smoothStep()
    // The gaze leads the shoulders. The closing feet turn as weight passes between them.
    val headFacing = 1f - elapsedMs.transition(3_580, 4_300) - elapsedMs.transition(7_400, 8_030)
    val facing = 1f - elapsedMs.transition(3_760, 4_600) - elapsedMs.transition(7_540, 8_220)
    val arrivalSteps = if (returning) WALK_STEP_COUNT.toFloat() else stepTime
    val departureSteps = if (returning) stepTime else 0f
    val nearArrivalTurn = 0.62f * arrivalSteps.swingProgress(WALK_STEP_COUNT - 3) +
        0.38f * arrivalSteps.swingProgress(WALK_STEP_COUNT - 1)
    val supportTurn = 0.60f * elapsedMs.transition(7_600, 7_975) + 0.40f * departureSteps.swingProgress(1)
    val nearFacing = 1f - nearArrivalTurn - supportTurn
    val farFacing = 1f - arrivalSteps.swingProgress(WALK_STEP_COUNT - 2) - elapsedMs.transition(7_680, 8_090)
    val closing = 0.95f * (arrivalSteps.supportFor(WALK_STEP_COUNT - 2) - arrivalSteps.supportFor(WALK_STEP_COUNT - 1))
    val settingOff = elapsedMs.transition(7_460, 7_885) * (1f - elapsedMs.transition(7_885, 8_220))
    val weightShift = closing + 1.2f * settingOff

    val fold = elapsedMs.transition(4_130, PRAYER_START_MS) * (1f - elapsedMs.transition(PRAYER_END_MS, 7_770))
    val takingOutPhone = if (returning) ((stepTime - HEEL_STRIKE_PHASE) / 0.72f).smoothStep() else 0f
    val handAtPocket = elapsedMs.transition(3_470, 4_110) * (1f - takingOutPhone)
    val pocketed = elapsedMs.transition(3_870, 4_120)
    return MosqueDemoFrame(
        phase = mosqueDemoPhase(elapsedMs),
        position = walkPosition(stepTime, returning),
        farFoot = walkingFoot(stepTime, near = false, returning = returning, facing = farFacing),
        nearFoot = walkingFoot(stepTime, near = true, returning = returning, facing = nearFacing),
        walkStrength = walkStrength,
        bodyRise = -cos((stepTime - 0.035f) * 2 * PI).toFloat() * 0.7f * walkStrength - abs(weightShift) * 0.35f,
        weightShift = weightShift,
        armSwing = cos((stepTime - 0.06f) * PI).toFloat() * walkStrength,
        facing = facing,
        headFacing = headFacing,
        foldedHands = fold,
        handAtPocket = handAtPocket,
        handsetOpacity = 1f - pocketed * (1f - takingOutPhone),
        phone = phone,
    )
}

internal fun DrawScope.drawMosqueVisit(
    frame: MosqueDemoFrame,
    mosqueArt: Painter,
    palette: AppAppearancePalette,
    showBoundary: Boolean = true,
) {
    if (showBoundary) drawMosqueGround(palette, frame.boundaryFocus) else drawMosquePath(palette)
    drawMosqueBuilding(mosqueArt, palette)
    drawWalker(frame, palette)
}

internal fun DrawScope.inSilenceScene(content: DrawScope.() -> Unit) {
    val fit = minOf(size.width / SCENE_WIDTH, size.height / SCENE_HEIGHT)
    translate((size.width - SCENE_WIDTH * fit) / 2f, (size.height - SCENE_HEIGHT * fit) / 2f) {
        scale(fit, pivot = Offset.Zero, block = content)
    }
}

private fun DrawScope.drawMosqueGround(palette: AppAppearancePalette, focus: Float) {
    val boundary = Path().apply {
        moveTo(41f, 63f)
        lineTo(195f, 63f)
        lineTo(219f, 143f)
        lineTo(206f, MOSQUE_DEMO_FRONT_EDGE)
        lineTo(31f, MOSQUE_DEMO_FRONT_EDGE)
        lineTo(18f, 143f)
        close()
    }
    translate(0f, 3f) { drawPath(boundary, palette.heroShade.copy(alpha = 0.09f)) }
    drawPath(boundary, lerp(palette.background, palette.accent, 0.06f + focus * 0.17f))
    drawMosquePath(palette)
    drawPath(boundary, palette.background.copy(alpha = 0.78f), style = Stroke(width = 4f, join = StrokeJoin.Round))
    drawPath(
        boundary, palette.accent.copy(alpha = 0.63f + focus * 0.35f),
        style = Stroke(width = 1.55f + focus * 0.55f, join = StrokeJoin.Round),
    )
}

private fun DrawScope.drawMosquePath(palette: AppAppearancePalette) {
    val paving = Path().apply {
        moveTo(103f, 103f)
        lineTo(133f, 103f)
        lineTo(144f, 152f)
        lineTo(92f, 152f)
        close()
    }
    val joints = palette.strongAccent.copy(alpha = 0.10f)
    drawPath(paving, palette.background.copy(alpha = 0.72f))
    drawPath(paving, joints, style = Stroke(width = 1f, join = StrokeJoin.Round))
    drawLine(joints, Offset(100f, 116f), Offset(136f, 116f), 1f)
    drawLine(joints, Offset(97f, 130f), Offset(139f, 130f), 1f)
    drawLine(joints, Offset(94f, 143f), Offset(142f, 143f), 1f)

    val route = Path().apply {
        moveTo(OutsideMosque.x, OutsideMosque.y)
        quadraticTo(PathBend.x, PathBend.y, PrayerSpot.x, PrayerSpot.y)
    }
    drawPath(route, palette.background.copy(alpha = 0.82f), style = Stroke(width = 5f, cap = StrokeCap.Round))
    drawPath(
        route, palette.strongAccent.copy(alpha = 0.46f),
        style = Stroke(width = 1.7f, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(1f, 5f))),
    )
}

private fun DrawScope.drawMosqueBuilding(art: Painter, palette: AppAppearancePalette) {
    val width = 156f
    val height = width * art.intrinsicSize.height / art.intrinsicSize.width
    drawOval(palette.heroShade.copy(alpha = 0.13f), Offset(31f, 98f), Size(161f, 13f))
    translate(34f, 106f - height) {
        with(art) { draw(Size(width, height)) }
    }
}

private fun DrawScope.drawWalker(frame: MosqueDemoFrame, palette: AppAppearancePalette) {
    val hipWidth = 2.9f - 1.6f * frame.walkStrength

    translate(frame.position.x, frame.position.y) {
        drawOval(palette.heroShade.copy(alpha = 0.19f - frame.walkStrength * 0.06f), Offset(-13f, -2.5f), Size(26f, 6f))
        listOf(frame.farFoot, frame.nearFoot).forEach { foot ->
            val shadow = (0.17f - foot.lift * 0.02f) * frame.walkStrength
            drawOval(palette.heroShade.copy(alpha = shadow), foot.ground - frame.position - Offset(3.6f, 1.5f), Size(7.2f, 3f))
        }
        scale(VISITOR_SCALE, pivot = Offset.Zero) {
            drawVisitorLeg(frame, frame.farFoot, -hipWidth, palette.heroShade, palette.heroShade)
            drawVisitorLeg(frame, frame.nearFoot, hipWidth, palette.strongAccent, palette.heroShade)
            translate(frame.weightShift, -frame.bodyRise) {
                rotate(frame.facing * frame.walkStrength * 3.2f, pivot = Offset(0f, -13f)) {
                    drawVisitorUpperBody(frame, palette)
                }
            }
        }
    }
}

private fun DrawScope.drawVisitorUpperBody(frame: MosqueDemoFrame, palette: AppAppearancePalette) {
    val skin = Color(0xFFBC855D)
    val skinShade = Color(0xFF986341)
    val hair = Color(0xFF3B3027)
    val facing = frame.facing
    val facingMosque = frame.facingMosque
    val frontVisible = 1f - facingMosque
    val fold = frame.foldedHands
    // Keep the arms on opposite sides through the turn. They exchange depth while
    // hidden by the back of the shirt, without sliding across the chest.
    val side = if (frame.phase == MosqueDemoPhase.Departure || facing < 0f) -1f else 1f
    val swing = frame.armSwing
    val backShoulder = Offset(-4.8f * side + facing, -25.6f)
    val backElbow = lerp(Offset(side * (-6.2f + swing * 2.4f), -20.1f - swing * swing), Offset(-5.4f * side, -20.5f), fold)
    val backHand = lerp(Offset(side * (-6.6f + swing * 4.8f), -15.5f - swing * swing * 1.4f), Offset(2.8f * side, -18.3f), fold)
    val shoulder = Offset(4.8f * side + facing, -25.6f)
    val walkingElbow = Offset(side * (5.1f - swing * 0.85f) + facing * 1.4f, -19.3f)
    val walkingHand = Offset(side * (11f - swing * 0.48f), -20.4f + frame.bodyRise * 0.32f)
    val loweredElbow = lerp(walkingElbow, Offset(7.2f * side, -19.8f), frame.handAtPocket)
    val loweredHand = lerp(walkingHand, Offset(6.5f * side, -14.2f), frame.handAtPocket)
    val elbow = lerp(loweredElbow, Offset(5.4f * side, -20.5f), fold)
    val hand = lerp(loweredHand, Offset(-1.8f * side, -18.8f), fold)
    drawLine(palette.strongAccent, backShoulder, backElbow, 4.2f, StrokeCap.Round)
    drawLine(palette.strongAccent, shoulder, elbow, 4.2f, StrokeCap.Round)
    drawLine(skinShade.copy(alpha = frontVisible), backElbow, backHand, 2.9f, StrokeCap.Round)

    val halfWidth = 7f + 0.6f * facingMosque
    drawRoundRect(palette.strongAccent, Offset(facing - halfWidth, -28f), Size(2f * halfWidth, 16.5f), CornerRadius(5f))
    drawRoundRect(palette.accent, Offset(0.5f * facing - halfWidth + 1.5f, -27.1f), Size(2f * halfWidth - 3f, 14f), CornerRadius(4f))
    val seam = facing + side * 5.5f * facingMosque
    drawLine(palette.strongAccent.copy(alpha = frontVisible), Offset(seam, -25.7f), Offset(seam, -14f), 0.95f, StrokeCap.Round)
    drawLine(palette.heroShade.copy(alpha = facingMosque * 0.4f), Offset(-5.4f + facing, -23.8f), Offset(5.4f + facing, -23.8f), 0.95f, StrokeCap.Round)

    val look = frame.headFacing
    val profile = abs(look)
    val away = 1f - profile
    val gazeSide = if (look < 0f) -1f else 1f
    val headShift = look * 1.45f
    val loweredGaze = fold * 1.2f + frame.bodyRise * 0.22f
    drawRoundRect(skinShade, Offset(headShift - 2f, -31.1f), Size(4.3f, 5.2f), CornerRadius(1.4f))
    drawOval(skin, Offset(headShift - 5f, -39.3f + loweredGaze), Size(10f, 11.5f))
    drawCircle(skin, 1.45f * profile, Offset(headShift + gazeSide * 4.6f, -33.2f + loweredGaze))
    drawPath(Path().apply {
        moveTo(headShift - gazeSide * 5f, -34.5f + loweredGaze)
        cubicTo(headShift - gazeSide * 6.3f, -41f, headShift + gazeSide * 4.1f, -42f, headShift + gazeSide * 5.1f, -36.6f + loweredGaze)
        quadraticTo(headShift + look, -36.2f + loweredGaze, headShift - gazeSide * 2.7f, -37f + loweredGaze)
        lineTo(headShift - gazeSide * 4.1f, -33.5f + loweredGaze)
        close()
    }, hair.copy(alpha = (profile * 2f).coerceAtMost(1f)))
    drawCircle(skinShade.copy(alpha = away), 1.15f, Offset(headShift - 4.9f, -34.2f + loweredGaze))
    drawCircle(skinShade.copy(alpha = away), 1.15f, Offset(headShift + 4.9f, -34.2f + loweredGaze))
    drawRoundRect(
        hair, Offset(headShift - 4.8f * (look + away), -40.3f + loweredGaze),
        Size(9.6f * away, 10.1f), CornerRadius(4f),
    )
    val eye = Offset(headShift + gazeSide * (3.7f + away), -33.7f + loweredGaze)
    drawCircle(hair.copy(alpha = ((profile - 0.35f) / 0.65f).smoothStep()), 0.66f, eye)

    drawLine(palette.accent.copy(alpha = frontVisible), shoulder, elbow, 4.3f, StrokeCap.Round)
    drawLine(skin.copy(alpha = frontVisible), elbow, hand, 3.2f, StrokeCap.Round)
    drawLine(skinShade.copy(alpha = fold * frontVisible), backElbow, backHand, 2.8f, StrokeCap.Round)
    drawLine(skin.copy(alpha = fold * frontVisible), elbow, hand, 2.8f, StrokeCap.Round)
    drawHandset(palette, frame, hand)
}

private fun DrawScope.drawVisitorLeg(frame: MosqueDemoFrame, foot: MosqueDemoFoot, hipX: Float, trousers: Color, shoe: Color) {
    val ground = (foot.ground - frame.position) / VISITOR_SCALE
    // Pivot about whichever end of the shoe is touching the ground.
    val sole = Offset(foot.facing * cos(foot.pitch), sin(foot.pitch))
    val pivot = if (foot.pitch > 0f) 3.35f else -0.75f
    val ankleOffset = Offset(0f, -1.7f - foot.lift / VISITOR_SCALE) + (Offset(foot.facing, 0f) - sole) * pivot
    val ankle = ground + ankleOffset
    val hip = Offset(hipX + frame.weightShift + (ankle.x - hipX) * 0.10f * frame.walkStrength, -13f - frame.bodyRise)

    // Solve the two equal leg segments in profile. Project the knee halfway into the
    // foot's depth only afterwards, so crossing the sloping path doesn't stretch the leg.
    val leg = Offset(ankle.x - hip.x, ankleOffset.y - hip.y)
    val length = 11.45f + 0.76f * frame.walkStrength
    val bendSquared = (length * length - leg.getDistanceSquared()) * 0.25f
    // Ease into full extension. A hard clamp at zero snaps the knee straight at heel strike.
    val bend = sqrt((bendSquared + hypot(bendSquared, 1f)) * 0.5f)
    val forward = Offset(leg.y, -leg.x) / leg.getDistance()
    val knee = lerp(hip, ankle, 0.5f) + forward * (frame.facing * bend)
    drawLine(trousers, hip, knee, 3.9f, StrokeCap.Round)
    drawLine(trousers, knee, ankle, 3.3f, StrokeCap.Round)
    val toe = ankle + sole * 3.35f - Offset(0f, (1f - abs(foot.facing)) * 2.1f)
    drawLine(shoe, ankle - sole * 0.75f, toe, 2.65f, StrokeCap.Round)
}

private fun DrawScope.drawHandset(palette: AppAppearancePalette, frame: MosqueDemoFrame, hand: Offset) {
    val visibility = frame.handsetOpacity * (1f - frame.facingMosque)
    if (visibility == 0f) return
    val cue = frame.soundCue
    val topLeft = hand + Offset(-2.8f, -6.3f)
    val screen = lerp(palette.background, palette.accent, frame.phone.focus)
    drawCircle(
        palette.accent.copy(alpha = visibility * (1f - cue) * 0.72f),
        radius = 4.2f + cue * 7f,
        center = topLeft + Offset(2.8f, 4.1f),
        style = Stroke(1.3f),
    )
    drawRoundRect(palette.heroShade.copy(alpha = visibility), topLeft, Size(5.6f, 8.3f), CornerRadius(1.1f))
    drawRoundRect(screen.copy(alpha = visibility), topLeft + Offset(0.8f, 0.8f), Size(4f, 6.5f), CornerRadius(0.65f))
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
            drawSpeaker(palette.strongAccent, focus)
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
