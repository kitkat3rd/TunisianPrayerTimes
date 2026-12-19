package com.tunisianprayertimes.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.tunisianprayertimes.MapOffset
import com.tunisianprayertimes.QiblaFacade
import com.tunisianprayertimes.R
import com.tunisianprayertimes.qiblaMapAngle
import com.tunisianprayertimes.shortestSignedAngleDegrees
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

internal val MapHeadingBlue = Color(0xFF155CB5)
private val MapNeedleGold = Color(0xFFAC6B06)
private val MapInk = Color(0xFF284769)
private val MapHalo = Color.White.copy(alpha = 0.94f)

/** The map is kept level and centred on the pin. Only camera rotation changes the gold ray. */
@Composable
internal fun BoxScope.QiblaMapOverlay(
    latitude: Double,
    bearing: Double?,
    heading: Double?,
    headingApproximate: Boolean,
    rotation: Double,
    reference: Boolean,
    staticReference: Boolean,
    landmarkDistance: Double?,
    kaabaOffset: Offset?,
    metersPerPixel: Double,
    accuracyMeters: Float?,
    onTarget: Boolean,
) {
    fun relative(angle: Double) = shortestSignedAngleDegrees(rotation, qiblaMapAngle(angle, latitude)).toFloat()
    val goldAngle = bearing?.let(::relative)
    val blueAngle = when {
        staticReference -> null
        reference -> 0f
        else -> heading?.let(::relative)
    }
    Canvas(Modifier.matchParentSize()) {
        val scale = (size.minDimension / 300.dp.toPx()).coerceIn(.75f, 1.2f)
        val radius = 44.dp.toPx() * scale
        val reach = size.maxDimension
        if (accuracyMeters != null && accuracyMeters > 0 && metersPerPixel > 0.0 && !reference) {
            val accuracy = (accuracyMeters / metersPerPixel).toFloat().coerceAtMost(2 * reach)
            drawCircle(MapHeadingBlue.copy(alpha = .085f), accuracy)
            drawCircle(MapHeadingBlue.copy(alpha = .26f), accuracy, style = Stroke(width = 1.dp.toPx()))
        }
        if (goldAngle == null) {
            drawCircle(Color.White, 10.dp.toPx())
            drawCircle(MapHeadingBlue, 7.dp.toPx())
            return@Canvas
        }
        drawCircle(Color.White.copy(alpha = if (reference) .22f else .38f), radius)
        drawCircle(MapInk.copy(alpha = .48f), radius, style = Stroke(width = 1.dp.toPx()))
        repeat(36) { tick ->
            rotate(tick * 10f - rotation.toFloat(), center) {
                val long = tick % 9 == 0
                val outer = center - Offset(0f, radius - 3.dp.toPx())
                drawLine(
                    MapInk.copy(alpha = if (long) .92f else .62f), outer,
                    outer + Offset(0f, (if (long) 7.dp else 3.dp).toPx()),
                    (if (long) 2.dp else 1.dp).toPx(), StrokeCap.Round,
                )
            }
        }
        if (reference) {
            val dash = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx()))
            drawLine(MapHalo, center, Offset(center.x, 0f), 4.dp.toPx(), pathEffect = dash)
            drawLine(MapHeadingBlue, center, Offset(center.x, 0f), 2.dp.toPx(), pathEffect = dash)
        }
        rotate(goldAngle, center) {
            val end = center - Offset(0f, reach)
            drawLine(MapHalo, center, end, 6.dp.toPx())
            drawLine(MapNeedleGold, center, end, 3.dp.toPx())
            val tip = center - Offset(0f, radius + 17.dp.toPx() * scale)
            for (sign in listOf(-1, 1)) {
                val tail = tip + Offset(6.dp.toPx() * sign, 9.dp.toPx())
                drawLine(MapHalo, tail, tip, 6.dp.toPx(), StrokeCap.Round)
                drawLine(MapNeedleGold, tail, tip, 3.dp.toPx(), StrokeCap.Round)
            }
        }
        if (blueAngle != null) rotate(blueAngle, center) {
            val pointer = Path().apply {
                moveTo(center.x, center.y - 28.dp.toPx())
                lineTo(center.x + 8.dp.toPx(), center.y - 12.dp.toPx())
                lineTo(center.x, center.y - 15.dp.toPx())
                lineTo(center.x - 8.dp.toPx(), center.y - 12.dp.toPx())
                close()
            }
            drawPath(pointer, MapHalo, style = Stroke(4.dp.toPx()))
            drawPath(pointer, MapHeadingBlue)
            if (headingApproximate && !reference) drawPath(pointer, MapHalo.copy(alpha = .8f), style = Stroke(1.7.dp.toPx()))
        }
        if (onTarget) drawCircle(MapNeedleGold, radius, style = Stroke(3.dp.toPx()))
        if (landmarkDistance != null && metersPerPixel > 0.0) {
            val landmark = center - Offset(0f, (landmarkDistance / metersPerPixel).toFloat())
            drawCircle(MapHalo, 9.dp.toPx(), landmark)
            drawCircle(MapHeadingBlue, 6.dp.toPx(), landmark, style = Stroke(width = 3.dp.toPx()))
        }
        drawCircle(Color.White, (if (onTarget) 12.dp else 10.dp).toPx())
        drawCircle(MapHeadingBlue, (if (onTarget) 10.dp else 7.dp).toPx())
        if (onTarget) {
            val bend = center + Offset(-1.5.dp.toPx(), 3.5.dp.toPx())
            drawLine(Color.White, center - Offset(5.dp.toPx(), 0f), bend, 2.dp.toPx(), StrokeCap.Round)
            drawLine(Color.White, bend, center + Offset(5.dp.toPx(), -3.5.dp.toPx()), 2.dp.toPx(), StrokeCap.Round)
        }
    }
    if (kaabaOffset != null) {
        MapKaabaBadge(Modifier.align(Alignment.Center).absoluteOffset {
            IntOffset(kaabaOffset.x.roundToInt(), kaabaOffset.y.roundToInt())
        })
    } else if (goldAngle != null) {
        // Absolute x/y offsets: a clockwise bearing stays clockwise in an RTL layout.
        Box(
            Modifier.matchParentSize().graphicsLayer { rotationZ = goldAngle },
            contentAlignment = Alignment.Center,
        ) {
            MapKaabaBadge(
                Modifier
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        val radius = minOf(constraints.maxWidth, constraints.maxHeight) / 2f
                        var offset = radius * .64f
                        if (landmarkDistance != null && metersPerPixel > 0.0 && abs(goldAngle) < 20f) {
                            // Leave the selected landmark visible even when the Qibla is straight ahead.
                            val dot = landmarkDistance / metersPerPixel
                            val gap = placeable.height / 2f + 12.dp.toPx()
                            if (abs(offset - dot) < gap) {
                                val far = radius - placeable.height / 2f - 3.dp.toPx()
                                val near = radius * .45f
                                offset = if (far - dot >= dot - near) far else near
                            }
                        }
                        layout(placeable.width, placeable.height) { placeable.place(0, -offset.roundToInt()) }
                    }
                    .graphicsLayer { rotationZ = -goldAngle },
            )
        }
    }
}

@Composable
internal fun BoxScope.QiblaWallOverlay(
    candidates: List<QiblaFacade>,
    selected: QiblaFacade?,
    firstEnd: MapOffset?,
    drag: Pair<MapOffset, MapOffset>?,
    rotation: Double,
    metersPerPixel: Double,
) {
    Canvas(Modifier.matchParentSize()) {
        if (metersPerPixel <= 0.0) return@Canvas
        fun project(p: MapOffset) = center + Offset((p.x / metersPerPixel).toFloat(), (p.y / metersPerPixel).toFloat())
        fun line(a: Offset, b: Offset, selected: Boolean) {
            val thickness = (if (selected) 6.dp else 4.dp).toPx()
            drawLine(MapHalo, a, b, thickness + 4.dp.toPx(), StrokeCap.Round)
            drawLine(MapHeadingBlue, a, b, thickness, StrokeCap.Round)
        }
        fun handle(p: Offset, radius: Float) {
            drawCircle(MapHalo, radius + 1.5.dp.toPx(), p)
            drawCircle(MapHeadingBlue, radius, p)
            drawCircle(Color.White, radius * .55f, p)
        }
        rotate(-rotation.toFloat(), center) {
            when {
                selected != null -> {
                    val start = project(selected.start)
                    val end = project(selected.end)
                    // A hand-drawn portion of a wall need not extend all the
                    // way to the perpendicular from the user's position.
                    val angle = Math.toRadians(selected.facingDegrees)
                    val length = (selected.distance / metersPerPixel).toFloat()
                    val foot = center + Offset(sin(angle).toFloat(), -cos(angle).toFloat()) * length
                    if ((start.x - foot.x) * (end.x - foot.x) + (start.y - foot.y) * (end.y - foot.y) > 0f) {
                        val nearest = if ((start - foot).getDistance() < (end - foot).getDistance()) start else end
                        val dash = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx()))
                        drawLine(MapHeadingBlue, nearest, foot, 2.dp.toPx(), pathEffect = dash)
                    }
                    line(start, end, true)
                }
                drag != null -> {
                    line(project(drag.first), project(drag.second), true)
                    handle(project(drag.first), 8.dp.toPx())
                    handle(project(drag.second), 8.dp.toPx())
                }
                firstEnd != null -> handle(project(firstEnd), 8.dp.toPx())
                else -> {
                    for (wall in candidates) {
                        line(project(wall.start), project(wall.end), false)
                    }
                    for (wall in candidates) {
                        val mid = (project(wall.start) + project(wall.end)) * .5f
                        if ((mid - center).getDistance() > 19.dp.toPx()) handle(mid, 6.dp.toPx())
                    }
                }
            }
        }
        if (selected != null) {
            // Show the physical sighting first. The Qibla ray returns once
            // the user has pointed the top edge of the phone towards this wall.
            rotate(shortestSignedAngleDegrees(rotation, selected.facingDegrees).toFloat(), center) {
                val distance = (selected.distance / metersPerPixel).toFloat()
                val foot = center - Offset(0f, distance)
                val origin = center + Offset(0f, 10.dp.toPx())
                drawLine(MapHalo, origin, foot, 5.dp.toPx(), StrokeCap.Round)
                drawLine(MapHeadingBlue, origin, foot, 2.5.dp.toPx(), StrokeCap.Round)
                if (distance > 29.dp.toPx()) {
                    val side = 9.dp.toPx()
                    val corner = foot + Offset(side, side)
                    drawLine(MapHeadingBlue, foot + Offset(side, 0f), corner, 1.8.dp.toPx())
                    drawLine(MapHeadingBlue, foot + Offset(0f, side), corner, 1.8.dp.toPx())
                }
                val top = center + Offset(-17.dp.toPx(), 10.dp.toPx())
                val screen = Size(34.dp.toPx(), 57.dp.toPx())
                val corner = CornerRadius(7.dp.toPx())
                drawRoundRect(Color.White, top, screen, corner)
                drawRoundRect(MapHalo, top, screen, corner, style = Stroke(6.dp.toPx()))
                drawRoundRect(MapHeadingBlue, top, screen, corner, style = Stroke(2.8.dp.toPx()))
                for (y in listOf(14.dp, 62.dp)) {
                    val middle = center + Offset(0f, y.toPx())
                    val side = Offset(5.dp.toPx(), 0f)
                    drawLine(MapHeadingBlue, middle - side, middle + side, 2.dp.toPx(), StrokeCap.Round)
                }
                val arrow = center + Offset(0f, 27.dp.toPx())
                drawLine(MapHeadingBlue, arrow, arrow + Offset(0f, 21.dp.toPx()), 3.dp.toPx(), StrokeCap.Round)
                for (sign in listOf(-1, 1)) {
                    drawLine(
                        MapHeadingBlue, arrow, arrow + Offset(7.dp.toPx() * sign, 7.dp.toPx()),
                        3.dp.toPx(), StrokeCap.Round,
                    )
                }
            }
        }
        drawCircle(Color.White, 9.dp.toPx())
        drawCircle(MapHeadingBlue, 6.dp.toPx())
    }
}

@Composable
private fun MapKaabaBadge(modifier: Modifier) {
    Box(
        modifier = modifier.size(38.dp).background(Color(0xFFFFF8EE), CircleShape)
            .border(2.dp, MapNeedleGold, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painterResource(R.drawable.kaaba_marker), stringResource(R.string.qibla_kaaba_marker),
            modifier = Modifier.size(25.dp),
        )
    }
}

@Composable
internal fun BoxScope.QiblaMapCrosshair(landmark: Offset?) {
    Canvas(Modifier.matchParentSize()) {
        if (landmark != null) {
            drawCircle(MapHalo, 9.dp.toPx(), center + landmark)
            drawCircle(MapHeadingBlue, 6.dp.toPx(), center + landmark, style = Stroke(width = 3.dp.toPx()))
        }
        val radius = 12.dp.toPx()
        drawCircle(MapHalo, radius, style = Stroke(width = 6.dp.toPx()))
        drawCircle(MapHeadingBlue, radius, style = Stroke(width = 2.5.dp.toPx()))
        drawCircle(MapHeadingBlue, 3.dp.toPx())
        repeat(4) {
            rotate(it * 90f, center) {
                val inner = center + Offset(0f, radius)
                val outer = center + Offset(0f, radius + 10.dp.toPx())
                drawLine(MapHalo, inner, outer, 5.dp.toPx(), StrokeCap.Round)
                drawLine(MapHeadingBlue, inner, outer, 2.dp.toPx(), StrokeCap.Round)
            }
        }
    }
}

@Composable
internal fun QiblaMapNorthMark(rotation: Double) {
    Canvas(Modifier.size(26.dp)) {
        rotate(-rotation.toFloat(), center) {
            fun needle(top: Float) = Path().apply {
                moveTo(center.x, top)
                lineTo(center.x - 5.dp.toPx(), center.y)
                lineTo(center.x + 5.dp.toPx(), center.y)
                close()
            }
            drawPath(needle(size.height), MapInk.copy(alpha = .52f))
            drawPath(needle(0f), Color(0xFFC04630))
        }
    }
}
