package com.tunisianprayertimes.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val START_WALK = 800
private const val TRIP_MS = 6_250
private const val ON_RUG = START_WALK + TRIP_MS
private const val TURN_END = 9_700
private const val STEPS = 24
internal const val previewLeaveWorkMs = 1_550
internal const val previewPrayerStartMs = ON_RUG + 650
internal const val previewPrayerEndMs = 9_450
internal const val previewBackAtWorkMs = TURN_END + TRIP_MS
internal const val MOSQUE_PREVIEW_DURATION_MS = previewBackAtWorkMs + 1_000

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

// Accelerate for the first stride and shorten the last one.
private fun distanceAt(step: Float): Float {
    val p = step.coerceIn(0f, STEPS.toFloat())
    val remaining = STEPS - p
    val walked = when {
        p < 1f -> 0.5f * p * p
        remaining < 1f -> STEPS - 1f - 0.5f * remaining * remaining
        else -> p - 0.5f
    }
    return CityRoute.length * walked / (STEPS - 1)
}

private fun tripStep(ms: Float): Float = STEPS * (ms / TRIP_MS).coerceIn(0f, 1f)

// The final straight leads through the center of the door. Resolve the sound
// cue against that actual crossing once, independently of zoom and frame rate.
private val toEntranceMs = run {
    val entrance = CityRoute.length - (MosqueDoor.y - PrayerRug.y)
    (0..TRIP_MS).first { distanceAt(tripStep(it.toFloat())) >= entrance }
}
internal val previewArrivalMs = START_WALK + toEntranceMs
internal val previewDepartureMs = TURN_END + TRIP_MS - toEntranceMs + 1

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
    val phoneVisible: Float,
    val officeOpen: Float,
    val phone: DemoPhoneState,
)

private fun walkingFoot(step: Float, side: Int): CityFoot {
    val i = step.toInt().coerceAtMost(STEPS - 1)
    val moving = (i % 2 == 0) == (side < 0)
    val stride = if (moving) i else i - 1
    val phase = (step - stride).smoothRange(0.08f, 0.92f)
    fun contact(k: Int): Offset {
        val d = when {
            k < 0 -> 0f
            k >= STEPS - 2 -> CityRoute.length
            else -> distanceAt(k + 1.5f)
        }
        val forward = CityRoute.direction(d)
        return CityRoute.at(d) + Offset(-forward.y, forward.x) * (3.4f * side)
    }
    val from = contact(stride - 2)
    val to = contact(stride)
    return CityFoot(lerp(from, to, phase), 4f * phase * (1f - phase) * 3f)
}

internal fun cityWalkerAt(
    ms: Float,
    phone: DemoPhoneState = demoPhoneState(ms, previewArrivalMs, previewDepartureMs),
): CityWalker {
    val returning = ms >= TURN_END
    val step = if (returning) tripStep(previewBackAtWorkMs - ms) else tripStep(ms - START_WALK)
    val distance = distanceAt(step)
    val forward = CityRoute.direction(distance)
    val turn = ms.smoothRange(previewPrayerEndMs - 200f, TURN_END + 100f)
    val direction = when {
        turn == 0f -> forward
        turn == 1f -> -forward
        else -> Offset(sin(turn * PI).toFloat(), -cos(turn * PI).toFloat())
    }
    val strength = step.smoothRange(0f, 1f) * (STEPS - step).smoothRange(0f, 1f)
    val prayer = ms.smoothRange(ON_RUG.toFloat(), previewPrayerStartMs.toFloat()) -
        ms.smoothRange(previewPrayerEndMs - 260f, previewPrayerEndMs.toFloat())
    return CityWalker(
        distance = distance,
        returning = returning,
        position = CityRoute.at(distance),
        direction = direction,
        left = walkingFoot(step, if (returning) 1 else -1),
        right = walkingFoot(step, if (returning) -1 else 1),
        bounce = -cos(step * 2f * PI).toFloat() * strength,
        swing = cos(step * PI).toFloat() * strength,
        prayer = prayer,
        raisedHands = ms.smoothRange(ON_RUG.toFloat(), ON_RUG + 260f) -
            ms.smoothRange(previewPrayerStartMs - 260f, previewPrayerStartMs.toFloat()),
        phoneVisible = 1f - distance.smoothRange(CityRoute.length - 19f, CityRoute.length - 4f),
        officeOpen = ms.smoothRange(100f, 700f) * (1f - distance.smoothRange(42f, 64f)) *
            (1f - ms.smoothRange(previewBackAtWorkMs + 80f, previewBackAtWorkMs + 730f)),
        phone = phone,
    )
}
