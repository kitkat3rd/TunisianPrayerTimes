package com.tunisianprayertimes.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter

// Fixed north-up projection. The edges of the view are clipped independently of the clock.
private val CityWindow = Path().apply {
    addRoundRect(RoundRect(Rect(3f, 3f, 222f, 202f), CornerRadius(14f)))
}
private val CitySize = Size(400f, 344f)
private val RoofSize = Size(116f, 127f)
private val OfficeView = CityCamera(Offset(107f, 179f), 1.04f)
private val TownView = CityCamera(Offset(200f, 172f), 0.59f)
private val MosqueView = CityCamera(Offset(292f, 105f), 1.07f)

internal data class CityCamera(val center: Offset, val zoom: Float) {
    val origin = Offset(112f, 103f) - center * zoom
    fun project(point: Offset) = origin + point * zoom
    fun toward(other: CityCamera, t: Float) = CityCamera(
        lerp(center, other.center, t), zoom + (other.zoom - zoom) * t,
    )
}

// Pull back along the first block and move in along the side street. Hold the
// camera above the whole mosque while he crosses the entrance in either direction.
internal fun cityCamera(distance: Float) = when {
    distance < 145f -> OfficeView.toward(TownView, distance.smoothRange(18f, 145f))
    distance < 183f -> TownView
    else -> TownView.toward(MosqueView, distance.smoothRange(183f, 299f))
}

internal fun mosqueReveal(distance: Float) = distance.smoothRange(cityWalkLength - 55f, cityWalkLength - 40f)

internal fun DrawScope.drawMosqueVisit(
    frame: CityWalker,
    palette: AppAppearancePalette,
    city: Painter,
    roof: Painter,
    showBoundary: Boolean,
    motionMs: Float?,
) {
    val view = cityCamera(frame.distance)
    val reveal = mosqueReveal(frame.distance)
    clipPath(CityWindow) {
        translate(view.origin.x, view.origin.y) {
            scale(view.zoom, pivot = Offset.Zero) {
                with(city) { draw(CitySize) }
                if (view.project(Offset(0f, 245f)).y < 202f) drawTraffic(motionMs ?: 0f)
                if (reveal < 1f) {
                    translate(MosqueFootprint.left, 18f) {
                        with(roof) { draw(RoofSize, alpha = 1f - reveal) }
                    }
                }
                drawRoute(frame, view.zoom)
                if (showBoundary) drawBoundary(frame, palette, view.zoom)
                // Keep the 36-unit figure about 20 screen units tall at the widest zoom.
                val figureScale = maxOf(0.85f, 0.5625f / view.zoom)
                scale(figureScale, pivot = frame.position) {
                    drawCityVisitor(frame, palette, showBoundary, figureScale)
                }
                if ((motionMs != null || frame.returning) && frame.officeOpen < 1f) drawOfficeDoors(frame.officeOpen)
            }
        }
    }
}

// Traffic stays on the lower avenue, away from the visitor's crossing.
private fun DrawScope.drawTraffic(ms: Float) {
    fun car(x: Float, y: Float, facing: Float, body: Color) {
        drawRoundRect(Color(0x3D49384A), Offset(x - 10f, y - 4.5f), Size(25f, 13f), CornerRadius(4f))
        drawRoundRect(body, Offset(x - 12f, y - 6f), Size(24f, 12f), CornerRadius(3f))
        drawRoundRect(Color(0xFF315D6E), Offset(x - 7f, y - 5f), Size(14f, 10f), CornerRadius(2f))
        drawRoundRect(body, Offset(x - 4f - facing, y - 4f), Size(8f, 8f), CornerRadius(1f))
        drawCircle(Color.White, 1f, Offset(x + 10f * facing, y - 3f))
        drawCircle(Color.White, 1f, Offset(x + 10f * facing, y + 3f))
    }
    car(420f - (105f + ms * 0.066f) % 440f, 253f, -1f, Color(0xFFFFF8E8))
    car(420f - (325f + ms * 0.066f) % 440f, 253f, -1f, Color(0xFF366E93))
    car((58f + ms * 0.082f) % 440f - 20f, 269f, 1f, Color(0xFFF9B635))
}

private fun DrawScope.drawOfficeDoors(open: Float) {
    val panelWidth = 12.5f * (1f - open)
    if (panelWidth < 0.5f) return
    for (x in listOf(51.5f, 76.5f - panelWidth)) {
        drawRect(Color(0x994B94B9), Offset(x, 154f), Size(panelWidth, 44f))
        val jamb = if (x < OfficeDoor.x) x + panelWidth else x
        drawLine(Color(0xFFC7ECF5), Offset(jamb, 154f), Offset(jamb, 198f), 1.1f)
    }
}

private fun DrawScope.drawRoute(frame: CityWalker, zoom: Float) {
    // The path leads only as far as the threshold. Dots vanish behind him.
    if (frame.distance >= cityWalkLength - 29f) return
    for (d in 14 until (cityWalkLength - 33f).toInt() step 10) {
        val ahead = if (frame.returning) frame.distance - d else d - frame.distance
        if (ahead < 10f) continue
        val p = routePoint(d.toFloat())
        drawCircle(Color.White.copy(alpha = 0.84f), 2f / zoom, p)
        drawCircle(Color(0xFF38768A), 1.28f / zoom, p)
    }
}

private fun DrawScope.drawBoundary(frame: CityWalker, palette: AppAppearancePalette, zoom: Float) {
    val area = MosqueFootprint
    val corner = CornerRadius(5f)
    val stroke = (2.7f + 0.9f * frame.phone.focus) / zoom
    // The minaret rises in front of the north wall.
    clipRect(246f, 32f, 272f, 49f, clipOp = ClipOp.Difference) {
        drawRoundRect(Color.White, area.topLeft, area.size, corner, style = Stroke(stroke + 3f / zoom))
        drawRoundRect(palette.accent, area.topLeft, area.size, corner, style = Stroke(stroke))
    }
    drawLine(Color.White, MosqueDoor - Offset(10f, 0f), MosqueDoor + Offset(10f, 0f),
        1.1f, StrokeCap.Round)
    if (frame.phone.cue < 1f) {
        drawCircle(palette.accent.copy(alpha = (1f - frame.phone.cue) * 0.9f),
            radius = 7f + frame.phone.cue * 20f, center = MosqueDoor, style = Stroke(2.4f))
    }
}
