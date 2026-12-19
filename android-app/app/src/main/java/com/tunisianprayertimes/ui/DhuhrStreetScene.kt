package com.tunisianprayertimes.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter

// Keep a constant vertical field of view and reveal more of the street on wide cards.
internal const val CITY_VIEW_HEIGHT = 200f
private val CitySize = Size(400f, 344f)
private val RoofSize = Size(116f, 127f)

internal data class CityCamera(val origin: Offset, val zoom: Float) {
    fun project(point: Offset) = origin + point * zoom
}

// Track the street at pedestrian scale. Lead the turn north at the crossing,
// then hold the entire mosque in view for the entrance, prayer and exit.
internal fun cityCamera(distance: Float, width: Float): CityCamera {
    val east = distance.smoothRange(20f, entranceDistance - 32f)
    val leaveOffice = distance.smoothRange(0f, 100f)
    val turnNorth = distance.smoothRange(150f, 268f)
    val streetZoom = (width / CITY_VIEW_HEIGHT).coerceIn(1.64f, 1.92f)
    val zoom = maxOf(streetZoom + (1.18f - streetZoom) * turnNorth, width / CitySize.width)
    val x = 88f + (MosqueDoor.x - 88f) * east
    val y = 173f + 33f * leaveOffice - 103f * turnNorth
    // Stop at the map edges. On exceptionally shallow windows the width dictates
    // the zoom, so follow the feet vertically before they reach the lower edge.
    val left = (width / 2f - x * zoom).coerceIn(minOf(0f, width - CitySize.width * zoom), 0f)
    val top = CITY_VIEW_HEIGHT / 2f - y * zoom
    val follow = if (width > CitySize.width * 1.18f) {
        minOf(top, CITY_VIEW_HEIGHT - (routePoint(distance).y + 8f) * zoom)
    } else top
    return CityCamera(Offset(left, follow), zoom)
}

internal fun mosqueReveal(distance: Float) = distance.smoothRange(entranceDistance - 26f, entranceDistance - 10f)

// Open the cutaway from the threshold. Only one surface is visible at each
// point, so the prayer rugs never show through the dome or the front doors.
private fun DrawScope.drawRoof(roof: Painter, reveal: Float) {
    fun exterior() = translate(MosqueFootprint.left, 18f) { with(roof) { draw(RoofSize) } }
    if (reveal <= 0f) return exterior()
    if (reveal >= 1f) return
    val radius = (MosqueFootprint.topRight - MosqueDoor).getDistance() * reveal
    val opening = Path().apply { addOval(Rect(MosqueDoor, radius)) }
    clipPath(opening, clipOp = ClipOp.Difference) { exterior() }
}

internal fun DrawScope.drawMosqueVisit(
    frame: CityWalker,
    palette: AppAppearancePalette,
    city: Painter,
    roof: Painter,
    showBoundary: Boolean,
    motionMs: Float?,
) {
    if (size.isEmpty()) return
    val unit = size.height / CITY_VIEW_HEIGHT
    val view = cityCamera(frame.distance, size.width / unit)
    val reveal = mosqueReveal(frame.distance)
    scale(unit, pivot = Offset.Zero) {
        translate(view.origin.x, view.origin.y) {
            scale(view.zoom, pivot = Offset.Zero) {
                with(city) { draw(CitySize) }
                drawTraffic(motionMs ?: 0f, view)
                drawRoof(roof, reveal)
                if (!showBoundary || !frame.returning) drawRoute(frame, view.zoom)
                if (showBoundary) drawBoundary(frame, palette, view.zoom)
                scale(VISITOR_SCALE, pivot = frame.position) {
                    drawCityVisitor(frame, palette, showBoundary)
                }
                if ((motionMs != null || frame.returning) && frame.officeOpen < 1f) drawOfficeDoors(frame.officeOpen)
            }
        }
    }
}

// A car brakes before the zebra crossing on each walk. The 900 ms acceleration
// ramps also leave the lower junction clear for the east-west traffic.
internal fun crossStreetCarY(ms: Float): Float {
    val cycle = ms % 10_700f
    val time = maxOf(3_060f - cycle, cycle - 4_500f, 0f)
    val distance = 0.072f * if (time < 900f) time * time / 1_800f else time - 450f
    return if (cycle < 3_060f) 165f - distance else 165f + distance
}

private fun DrawScope.drawTraffic(ms: Float, view: CityCamera) {
    fun car(x: Float, y: Float, facing: Float, body: Color) {
        drawRoundRect(Color(0x3D49384A), Offset(x - 10f, y - 4.5f), Size(25f, 13f), CornerRadius(4f))
        drawRoundRect(body, Offset(x - 12f, y - 6f), Size(24f, 12f), CornerRadius(3f))
        drawRoundRect(Color(0xFF315D6E), Offset(x - 7f, y - 5f), Size(14f, 10f), CornerRadius(2f))
        drawRoundRect(body, Offset(x - 4f - facing, y - 4f), Size(8f, 8f), CornerRadius(1f))
        drawCircle(Color.White, 1f, Offset(x + 10f * facing, y - 3f))
        drawCircle(Color.White, 1f, Offset(x + 10f * facing, y + 3f))
    }
    if (view.project(Offset(201f, 0f)).x > 0f) {
        val y = crossStreetCarY(ms)
        if (y in -15f..359f) {
            rotate(90f, Offset(179f, y)) {
                car(179f, y, 1f, Color(0xFFFFF8E8))
            }
        }
        val north = 126f - ms * 0.056f
        if (north > -15f) {
            rotate(-90f, Offset(194f, north)) { car(194f, north, 1f, Color(0xFFCE6944)) }
        }
    }
    if (view.project(Offset(0f, 245f)).y >= CITY_VIEW_HEIGHT) return
    car(420f - (105f + ms * 0.066f) % 440f, 253f, -1f, Color(0xFFFFF8E8))
    car(420f - (325f + ms * 0.066f) % 440f, 253f, -1f, Color(0xFF366E93))
    car((58f + ms * 0.082f) % 440f - 20f, 269f, 1f, Color(0xFFF9B635))
    if (view.project(Offset(248f, 294f)).y < CITY_VIEW_HEIGHT) {
        val wave = (ms % 1_800f) / 1_800f
        drawCircle(Color.White, 4f + 12f * wave, Offset(248f, 314f), alpha = wave * (1f - wave) * 2f,
            style = Stroke(1.3f))
    }
}

private fun DrawScope.drawOfficeDoors(open: Float) {
    val panelWidth = 12.5f * (1f - open)
    if (panelWidth < 0.5f) return
    fun drawPanel(x: Float) {
        drawRect(Color(0x994B94B9), Offset(x, 154f), Size(panelWidth, 44f))
        val jamb = if (x < OfficeDoor.x) x + panelWidth else x
        drawLine(Color(0xFFC7ECF5), Offset(jamb, 154f), Offset(jamb, 198f), 1.1f)
    }
    drawPanel(51.5f)
    drawPanel(76.5f - panelWidth)
}

private fun DrawScope.drawRoute(frame: CityWalker, zoom: Float) {
    // The path leads only as far as the threshold. Dots vanish behind him.
    val visible = (cityWalkLength - frame.distance).smoothRange(29f, 51f)
    if (visible == 0f) return
    for (d in 14 until (cityWalkLength - 33f).toInt() step 10) {
        val ahead = if (frame.returning) frame.distance - d else d - frame.distance
        val alpha = visible * ahead.smoothRange(6f, 17f)
        if (alpha == 0f) continue
        val p = routePoint(d.toFloat())
        drawCircle(Color.White, 2f / zoom, p, alpha = 0.84f * alpha)
        drawCircle(Color(0xFF38768A), 1.28f / zoom, p, alpha = alpha)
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
