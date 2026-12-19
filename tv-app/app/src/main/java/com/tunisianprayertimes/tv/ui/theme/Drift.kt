package com.tunisianprayertimes.tv.ui.theme

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.tunisianprayertimes.tv.kiosk.PixelShift
import java.time.LocalDateTime
import java.time.ZoneOffset

/**
 * The whole picture at its place on [PixelShift]'s circle at [now]: the slow drift against burn-in.
 * It moves by whole pixels, one at a time. Every ground under it is painted past the screen's edges
 * ([wall], [skyBackground], [pastEdges]), so the drift never uncovers the black window behind.
 */
fun Modifier.drift(now: LocalDateTime): Modifier {
    val seconds = now.toEpochSecond(ZoneOffset.UTC)
    return graphicsLayer {
        val (x, y) = PixelShift.pixelsAt(seconds, density)
        translationX = x.toFloat()
        translationY = y.toFloat()
    }
}

/** How far past the screen's edges a ground is painted: as far as the drift moves the picture, and a pixel more. */
val DRIFT_REACH = (PixelShift.RADIUS_DP + 1f).dp

/** A screen's ground in one colour, painted past the screen's edges by [DRIFT_REACH]. */
fun Modifier.wall(color: Color = Midad.Ground): Modifier = drawBehind {
    val reach = DRIFT_REACH.toPx()
    drawRect(color, Offset(-reach, -reach), Size(size.width + 2 * reach, size.height + 2 * reach))
}

/**
 * A screen's ground in a gradient, painted past the screen's edges by [DRIFT_REACH]. The gradient
 * keeps its place on the screen: past an edge, its colour there goes on.
 */
fun Modifier.wall(brush: Brush): Modifier = drawBehind {
    val reach = DRIFT_REACH.toPx()
    drawRect(brush, Offset(-reach, -reach), Size(size.width + 2 * reach, size.height + 2 * reach))
}

/**
 * Lays a picture that reaches the screen's sides and its top (or its bottom, [atBottom]) out past them
 * by [DRIFT_REACH], as [wall] paints a colour. The picture is that much wider and taller than the room
 * it was given: the room starts [DRIFT_REACH] in from the picture's left, and under its top when the
 * picture is at the screen's top.
 */
fun Modifier.pastEdges(atBottom: Boolean = false): Modifier = layout { measurable, constraints ->
    val reach = DRIFT_REACH.roundToPx()
    val placeable = measurable.measure(Constraints.fixed(constraints.maxWidth + 2 * reach, constraints.maxHeight + reach))
    layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(-reach, if (atBottom) 0 else -reach) }
}
