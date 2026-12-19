package com.tunisianprayertimes.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val TRIP_MS = 6_250
// The figure is drawn about 36 units tall. Its size, feet and stride all use
// the same map scale, regardless of which part of the street is in view.
internal const val VISITOR_SCALE = 0.4f
private const val FOOT_OFFSET = 3.4f * VISITOR_SCALE
private const val STEPS = 44
private const val EXIT_STEPS = 8
internal const val previewFirstStepMs = 900
internal const val previewLeaveWorkMs = previewFirstStepMs + 650
internal const val previewPrayerStartMs = previewFirstStepMs + TRIP_MS
internal const val previewHandsFoldedMs = previewPrayerStartMs + 650
internal const val previewPrayerEndMs = previewPrayerStartMs + 3_500
internal const val previewTurnEndMs = previewPrayerEndMs + 450
internal const val previewBackAtWorkMs = previewTurnEndMs + TRIP_MS
internal const val MOSQUE_PREVIEW_DURATION_MS = previewTurnEndMs + TRIP_MS * EXIT_STEPS / STEPS + 600

// Map coordinates use the visitor's ground contact. Both buildings open to the south.
internal val OfficeDoor = Offset(64f, 198f)
internal val MosqueDoor = Offset(302f, 145f)
internal val PrayerRug = Offset(MosqueDoor.x, 116f)
internal val MosqueFootprint = Rect(244f, 40f, 360f, MosqueDoor.y)

internal fun Float.smoothRange(start: Float, end: Float): Float {
    val t = ((this - start) / (end - start)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

// Round the four street corners and index the path by distance, so feet can
// stay on the same paving stones even as the body turns and the camera pans.
private object CityRoute {
    val points = buildList {
        add(OfficeDoor - Offset(0f, 7f))
        fun corner(x: Float, y: Float, dx: Float, dy: Float) {
            val a = last()
            val b = Offset(x, y)
            val c = b + Offset(dx, dy)
            for (i in 1..12) {
                val t = i / 12f
                add(lerp(lerp(a, b, t), lerp(b, c, t), t))
            }
        }
        add(Offset(OfficeDoor.x, 210f))
        corner(OfficeDoor.x, 223f, 13f, 0f)
        add(Offset(204f, 223f))
        corner(217f, 223f, 0f, -13f)
        add(Offset(217f, 182f))
        corner(217f, 169f, 13f, 0f)
        add(Offset(MosqueDoor.x - 13f, 169f))
        corner(MosqueDoor.x, 169f, 0f, -13f)
        add(PrayerRug)
    }
    private val distances = FloatArray(points.size).apply {
        for (i in 1 until size) this[i] = this[i - 1] + (points[i] - points[i - 1]).getDistance()
    }
    val length = distances.last()

    fun at(distance: Float): Offset {
        val d = distance.coerceIn(0f, length)
        val index = distances.binarySearch(d)
        if (index >= 0) return points[index]
        val i = -index - 1
        val t = (d - distances[i - 1]) / (distances[i] - distances[i - 1])
        return lerp(points[i - 1], points[i], t)
    }

    fun direction(distance: Float): Offset {
        val delta = at(distance + 4f) - at(distance - 4f)
        return delta / delta.getDistance()
    }
}

internal fun routePoint(distance: Float) = CityRoute.at(distance)
internal val cityWalkLength get() = CityRoute.length

// Both paths meet at the rug. The short walk ends on the pavement facing
// out of the doorway, while the timed example turns and heads back to work.
private enum class Walk(val firstStep: Int) {
    Street(0), Exit(STEPS - EXIT_STEPS);

    fun at(d: Float) = if (this == Street) CityRoute.at(d) else PrayerRug + Offset(0f, cityWalkLength - d)
    fun direction(d: Float) = if (this == Street) CityRoute.direction(d) else Offset(0f, -1f)

    fun distanceAt(step: Float): Float {
        val p = step.coerceIn(firstStep.toFloat(), STEPS.toFloat())
        val start = p - firstStep
        val remaining = STEPS - p
        val walked = when {
            start < 1f -> firstStep + 0.5f * start * start
            remaining < 1f -> STEPS - 1f - 0.5f * remaining * remaining
            else -> p - 0.5f
        }
        return cityWalkLength * walked / (STEPS - 1)
    }
}

private fun tripStep(ms: Float): Float = STEPS * (ms / TRIP_MS).coerceIn(0f, 1f)

// The roof and sound cue share the same threshold in both directions.
internal val entranceDistance = cityWalkLength - (MosqueDoor.y - PrayerRug.y)
private val toEntranceMs = (0..TRIP_MS).first { Walk.Street.distanceAt(tripStep(it.toFloat())) >= entranceDistance }
internal val previewArrivalMs = previewFirstStepMs + toEntranceMs
internal val previewDepartureMs = previewBackAtWorkMs - toEntranceMs + 1

internal data class CityFoot(val ground: Offset, val lift: Float)
internal data class CityWalker(
    val distance: Float,
    val returning: Boolean,
    val position: Offset,
    val direction: Offset,
    val left: CityFoot,
    val right: CityFoot,
    val bounce: Float,
    val swing: Float,
    val prayer: Float,
    val raisedHands: Float,
    val bow: Float,
    val phoneVisible: Float,
    val officeOpen: Float,
    val phone: DemoPhoneState,
)

private fun Walk.walkingFoot(step: Float, side: Int): CityFoot {
    val i = step.toInt().coerceAtMost(STEPS - 1)
    val moving = (i % 2 == 0) == (side < 0)
    val stride = if (moving) i else i - 1
    val phase = (step - stride).smoothRange(0.08f, 0.92f)
    fun contact(k: Int): Offset {
        val d = when {
            k < firstStep -> distanceAt(firstStep.toFloat())
            k >= STEPS - 2 -> CityRoute.length
            else -> distanceAt(k + 1.5f)
        }
        val forward = direction(d)
        return at(d) + Offset(-forward.y, forward.x) * (FOOT_OFFSET * side)
    }
    val from = contact(stride - 2)
    val to = contact(stride)
    return CityFoot(lerp(from, to, phase), 4f * phase * (1f - phase) * 3f)
}

// Turn on the spot in three small steps. The right foot opens, the left
// travels around the far side of the rug, then the right closes the stance.
private fun pivotFoot(ms: Float, left: Boolean): CityFoot {
    val t = ms.progressFrom(previewPrayerEndMs, previewTurnEndMs - previewPrayerEndMs)
    val phase = if (left) t.smoothRange(0.28f, 0.72f)
        else (t.smoothRange(0f, 0.25f) + t.smoothRange(0.75f, 1f)) * 0.5f
    val angle = phase * PI
    val arc = Offset(cos(angle).toFloat(), sin(angle).toFloat())
    val step = if (left) phase else (2f * phase) % 1f
    return CityFoot(PrayerRug + arc * (if (left) -FOOT_OFFSET else FOOT_OFFSET), 4f * step * (1f - step))
}

internal fun visitPhoneAt(ms: Float, mosque: Boolean) =
    if (mosque) demoPhoneState(ms, previewArrivalMs, previewDepartureMs)
    else demoPhoneState(ms, previewPeriodStartMs, previewPeriodEndMs)

internal fun cityWalkerAt(
    ms: Float,
    mosque: Boolean = true,
): CityWalker {
    val returning = ms >= previewTurnEndMs
    val walk = if (mosque && returning) Walk.Exit else Walk.Street
    val step = if (returning) tripStep(previewBackAtWorkMs - ms).coerceAtLeast(walk.firstStep.toFloat())
        else tripStep(ms - previewFirstStepMs)
    val distance = walk.distanceAt(step)
    val forward = walk.direction(distance)
    val turn = ms.smoothRange(previewPrayerEndMs.toFloat(), previewTurnEndMs.toFloat())
    val direction = when {
        turn == 0f -> forward
        turn == 1f -> -forward
        else -> Offset(sin(turn * PI).toFloat(), -cos(turn * PI).toFloat())
    }
    val strength = (step - walk.firstStep).smoothRange(0f, 1f) * (STEPS - step).smoothRange(0f, 1f)
    val prayer = ms.smoothRange(previewPrayerStartMs.toFloat(), previewHandsFoldedMs.toFloat()) -
        ms.smoothRange(previewPrayerEndMs.toFloat(), previewPrayerEndMs + 260f)
    val pivoting = ms > previewPrayerEndMs && !returning
    return CityWalker(
        distance = distance,
        returning = returning,
        position = walk.at(distance),
        direction = direction,
        left = if (pivoting) pivotFoot(ms, true) else walk.walkingFoot(step, if (returning) 1 else -1),
        right = if (pivoting) pivotFoot(ms, false) else walk.walkingFoot(step, if (returning) -1 else 1),
        bounce = -cos(step * 2f * PI).toFloat() * strength,
        swing = cos(step * PI).toFloat() * strength,
        prayer = prayer,
        raisedHands = ms.smoothRange(previewPrayerStartMs.toFloat(), previewPrayerStartMs + 260f) -
            ms.smoothRange(previewHandsFoldedMs - 260f, previewHandsFoldedMs.toFloat()),
        bow = ms.smoothRange(previewHandsFoldedMs + 600f, previewHandsFoldedMs + 1_180f) -
            ms.smoothRange(previewPrayerEndMs - 1_040f, previewPrayerEndMs - 420f),
        phoneVisible = 1f - distance.smoothRange(CityRoute.length - 19f, CityRoute.length - 4f),
        officeOpen = ms.smoothRange(100f, 700f) * (1f - distance.smoothRange(42f, 64f)) *
            (1f - ms.smoothRange(previewBackAtWorkMs + 80f, previewBackAtWorkMs + 730f)),
        phone = visitPhoneAt(ms, mosque),
    )
}
