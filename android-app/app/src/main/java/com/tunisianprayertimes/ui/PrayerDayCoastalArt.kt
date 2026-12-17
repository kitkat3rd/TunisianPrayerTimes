package com.tunisianprayertimes.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import com.tunisianprayertimes.Prayer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

private val Ivory = Color(0xFFFFF8E2)
private val Jade = Color(0xFF093E4A)
private val Amber = Color(0xFFFFBF4B)
private val Silhouette = Color(0xFF062635)
private val Lamplight = Color(0xFFFFD188)

private val NightTimesCardData.sunsetMinute: Int
    get() = timelinePrayers.firstOrNull { it.prayer == Prayer.MAGHRIB }?.minuteOfDay
        ?: thirds.first().startMinuteOfDay

/** The clock can cross a timetable boundary a few minutes before or after the sun crosses the horizon. */
internal fun NightTimesCardData.showDialSunRays(): Boolean {
    if (!showCurrentTime || (sunAltitudeDeg ?: 0.0) <= 0.0) return false
    return minutesBetweenInDay(sunriseMinuteOfDay, currentMinuteOfDay) < minutesBetweenInDay(sunriseMinuteOfDay, sunsetMinute)
}

/** Intensities only. The clock, prayer markers and sky boundaries keep their timetable positions. */
internal data class DialLighting(val sunrise: Float = 0f, val sunset: Float = 0f, val night: Float = 0.5f)

private fun smoothStep(start: Float, end: Float, value: Float): Float {
    val t = ((value - start) / (end - start)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

internal fun NightTimesCardData.dialLighting(): DialLighting {
    if (!showCurrentTime || sunAltitudeDeg == null || !sunAltitudeDeg.isFinite()) return DialLighting()
    val altitude = sunAltitudeDeg.toFloat()
    val night = 1f - smoothStep(-8f, 6f, altitude)
    // Artistic fades in degrees. Keep the peak wide enough for the timetable and geometric horizon to differ.
    val warmth = smoothStep(-12f, -1f, altitude) * (1f - smoothStep(1f, 10f, altitude))
    if (warmth == 0f) return DialLighting(night = night)

    fun distanceTo(minute: Int): Int {
        val elapsed = minutesBetweenInDay(minute, currentMinuteOfDay)
        return minOf(elapsed, 24 * 60 - elapsed)
    }
    val rise = distanceTo(sunriseMinuteOfDay)
    val set = distanceTo(sunsetMinute)
    if (rise == set) return DialLighting(night = night)
    // At high latitudes the sun can stay low for hours. Fade out by the midpoint of a short
    // day or night, and never light a horizon more than two hours away.
    val limit = minOf(120f, (rise + set) * 0.5f)
    val light = warmth * (1f - smoothStep(limit / 2f, limit, minOf(rise, set).toFloat()))
    return if (rise < set) DialLighting(sunrise = light, night = night)
    else DialLighting(sunset = light, night = night)
}

/** Draw the whole landscape in the same dp coordinates as the measured text and alarm markers. */
internal fun DrawScope.drawCoastalDial(
    layout: DayDialLayout,
    currentMinute: Int?,
    lighting: DialLighting,
    labels: List<DialLabel>,
    live: DialLiveSun?,
) {
    val width = layout.panelWidth
    val height = layout.panelHeight
    val center = Offset(layout.centerX, layout.centerY)
    val bounds = layout.artworkExclusions(labels)
    withTransform({ scale(size.width / width, size.height / height, Offset.Zero) }) {
        // A sector larger than the panel covers its corners even when the sunset ray ends at the top or bottom.
        val reach = Offset(center.x, maxOf(center.y, height - center.y)).getDistance() + 1f
        val daylight = Path().apply {
            moveTo(center.x, center.y)
            arcTo(Rect(center, reach), layout.sunriseAngle, layout.daylightSweep, false)
            close()
        }
        drawHorizon(layout, daylight, bounds, lighting.night)
        drawSkySectors(layout, center, lighting.night)
        drawHorizonLighting(layout, center, daylight, reach, lighting)
        drawTimeDividers(layout, center, bounds)
        drawNightStars(layout, center, bounds)
        drawMedina(width, height, bounds, lighting.night)
        layout.moon?.let { drawDialCrescent(it) }
        drawDialRim(layout, center, bounds, live)
        if (currentMinute != null) {
            val (start, sweep) = layout.activeArc(currentMinute)
            val ring = Rect(center, layout.radius)
            drawArc(Color(0xFF7F521E).copy(alpha = 0.68f), start, sweep, false, ring.topLeft, ring.size, style = Stroke(4f))
            drawArc(Amber, start, sweep, false, ring.topLeft, ring.size, style = Stroke(3.15f))
        }
    }
}

private fun DayDialLayout.artworkExclusions(labels: List<DialLabel>): List<Rect> = buildList {
    add(sunAngleLine.inflate(4f))
    for (label in labels) if (!label.inList) add(label.rect.inflate(4f))
    dayWord?.let { add(it.inflate(4f)) }
    nightWord?.let { add(it.inflate(4f)) }
    twilight?.let { add(it.inflate(4f)) }
    for (alarm in alarms) {
        if (alarm.showsLabel) {
            add(Rect(Offset(alarm.labelX, alarm.labelY), Size(alarm.labelWidth, alarm.labelHeight)).inflate(4f))
        }
        add(Rect(Offset(alarm.iconCenterX, alarm.iconCenterY), DIAL_ALARM_RADIUS + 5f))
    }
    moon?.let { add(Rect(it, 13f)) }
}

private fun List<Rect>.hasRoom(point: Offset, padding: Float): Boolean {
    for (index in indices) {
        val box = this[index]
        if (point.x + padding > box.left && point.x - padding < box.right &&
            point.y + padding > box.top && point.y - padding < box.bottom
        ) return false
    }
    return true
}

private fun DrawScope.glow(center: Offset, radius: Float, color: Color) {
    val brush = Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), center, radius)
    drawCircle(brush, radius, center)
}

/** Sunrise is level on the left. The other edge of the sky follows the actual length of the day. */
private fun DrawScope.drawHorizon(layout: DayDialLayout, daylight: Path, bounds: List<Rect>, night: Float) {
    val width = layout.panelWidth
    val height = layout.panelHeight
    val y = layout.centerY
    drawRect(
        Brush.verticalGradient(
            0f to lerp(Color(0xFF24496B), Color(0xFF101E40), night),
            0.5f to lerp(Color(0xFF203F60), Color(0xFF102747), night),
            0.7f to lerp(Color(0xFF163952), Color(0xFF0A203C), night),
            0.85f to lerp(Color(0xFF14485A), Color(0xFF0C3046), night),
            1f to Color(0xFF31837F),
            endY = height,
        ),
        size = Size(width, height),
    )
    clipPath(daylight) {
        drawRect(
            Brush.verticalGradient(
                0f to lerp(Color(0xFF8FD9ED), Color(0xFF82ACC9), night),
                0.42f to lerp(Color(0xFFD7F4F4), Color(0xFFC1D9E7), night),
                1f to Color(0xFFBDE4E7),
                endY = height,
            ),
            size = Size(width, height),
        )
        drawDayDetails(width, y, bounds)
    }
}

/** Blend the two skies across the entire card. Pink twilight gives way to gold at the horizon. */
private fun DrawScope.drawHorizonLighting(
    layout: DayDialLayout,
    center: Offset,
    daylight: Path,
    reach: Float,
    lighting: DialLighting,
) {
    val twilight = smoothStep(0.55f, 1f, lighting.night)
    if (lighting.sunrise > 0f) {
        clipPath(daylight) { drawSunriseLight(layout, lighting.sunrise, twilight) }
    } else if (lighting.sunset > 0f) {
        val sunset = layout.point(layout.sunsetAngle)
        val apricot = lerp(Color(0xFFFFE6B9), Color(0xFFFFBACC), twilight)
        glow(sunset, layout.radius * 0.36f, Color(0xFF96587C).copy(alpha = 0.31f * lighting.sunset))
        clipPath(daylight) { glow(sunset, layout.radius * 0.68f, apricot.copy(alpha = lighting.sunset)) }
    }

    // A soft blue transition keeps the inactive edge legible without a warm halo.
    val blue = lerp(Color(0xFF6D9FB7), Color(0xFF567599), lighting.night)
    val edge = Brush.sweepGradient(
        0.491f to blue.copy(alpha = 0f),
        0.495f to blue.copy(alpha = 0.2f),
        0.5f to blue,
        0.505f to blue.copy(alpha = 0.2f),
        0.509f to blue.copy(alpha = 0f),
        center = center,
    )
    val sky = Rect(center, reach)
    fun softenEdge() = drawArc(edge, 176f, 8f, true, sky.topLeft, sky.size)
    softenEdge()
    rotate(layout.sunsetAngle - layout.sunriseAngle, center) { softenEdge() }
    if (lighting.sunrise > 0f) drawDawnLight(layout, center, lighting.sunrise, twilight)
    if (lighting.sunset > 0f) drawSunsetLight(layout, center, reach, lighting.sunset, twilight)
}

/** Paint across the rim in one pass. Fade from Fajr to peach at sunrise, then into the day sky. */
private fun DrawScope.drawDawnLight(layout: DayDialLayout, center: Offset, strength: Float, rose: Float) {
    val sunrise = layout.sunriseAngle / 360f
    val twilight = layout.twilightSweep / 360f
    if (twilight <= 0f) return
    val peach = lerp(Color(0xFFFFD29E), Color(0xFFFFB1BA), rose)
    val dawn = Brush.sweepGradient(
        sunrise - twilight to Color(0x002D5A76),
        sunrise - twilight * 0.68f to Color(0xEE365977),
        sunrise - twilight * 0.37f to lerp(Color(0xFF805E7B), Color(0xFF80609E), rose),
        sunrise - twilight * 0.15f to lerp(Color(0xFFEDA38A), Color(0xFFCC84A3), rose),
        sunrise to peach,
        sunrise + 0.025f to peach.copy(alpha = 0f),
        center = center,
    )
    drawRect(dawn, size = Size(layout.panelWidth, layout.panelHeight), alpha = strength)
}

private fun DrawScope.drawSunriseLight(layout: DayDialLayout, strength: Float, rose: Float) {
    val sunrise = layout.point(layout.sunriseAngle)
    val radius = layout.radius * 1.24f
    val morning = Brush.radialGradient(
        0f to lerp(Color(0xFFFFD29E), Color(0xFFFFB1BA), rose),
        0.48f to lerp(Color(0xFFFFEBC9), Color(0xFFF9CDDD), rose),
        1f to Color(0x00FFF1D8),
        center = sunrise, radius = radius,
    )
    drawCircle(morning, radius, sunrise, alpha = strength)
}

private fun DrawScope.drawDayDetails(width: Float, y: Float, bounds: List<Rect>) {
    val cloud = Path().apply {
        moveTo(0f, 0f)
        cubicTo(14f, -2f, 17f, -8f, 31f, -6f)
        cubicTo(38f, -14f, 55f, -18f, 65f, -7f)
        cubicTo(75f, -7f, 75f, -3f, 92f, -2f)
        cubicTo(87f, 0f, 54f, 1f, 0f, 0f)
    }
    fun drawCloud(x: Float, top: Float, factor: Float) {
        val area = Rect(x, top - 16f * factor, x + 92f * factor, top + 3f * factor)
        if (bounds.any { it.overlaps(area) }) return
        withTransform({
            translate(x, top)
            scale(factor, factor, Offset.Zero)
        }) {
            drawPath(cloud, Color.White.copy(alpha = 0.38f))
            drawLine(Color.White.copy(alpha = 0.55f), Offset(18f, 2f), Offset(57f, 2f), 0.65f)
        }
    }
    drawCloud(-14f, 54f, 0.95f)
    drawCloud(width - 64f, 109f, 0.93f)
    drawCloud(-30f, 137f, 1.04f)
    drawCloud(width - 33f, 42f, 0.72f)
    val gull = Path().apply {
        moveTo(-8f, -3f)
        quadraticTo(-3f, -3f, 0f, 0f)
        quadraticTo(2f, -5f, 7f, -5f)
        quadraticTo(2f, -3f, 0f, 1.6f)
        quadraticTo(-2f, -0.8f, -8f, -3f)
        close()
    }
    fun drawGull(x: Float, top: Float, factor: Float) {
        val area = Rect(x - 9f * factor, top - 6f * factor, x + 9f * factor, top + 2f * factor)
        if (bounds.any { it.overlaps(area) }) return
        withTransform({
            translate(x, top)
            scale(factor, factor, Offset.Zero)
        }) { drawPath(gull, Jade.copy(alpha = 0.6f)) }
    }
    drawGull(57f, 86f, 0.77f)
    drawGull(75f, 73f, 1.02f)
    drawGull(91f, 82f, 0.55f)
    // The hills meet the sunrise ray only. Continuing them to the right would suggest a second horizon at sunset.
    val hills = Path().apply {
        moveTo(0f, y - 6f)
        cubicTo(width * 0.07f, y - 10f, width * 0.24f, y - 2f, width / 2f, y - 8f)
        lineTo(width / 2f, y)
        lineTo(0f, y)
        close()
    }
    drawPath(hills, Color(0xFF82617A).copy(alpha = 0.34f))
    translate(top = 4f) { drawPath(hills, Color(0xFF554E70).copy(alpha = 0.36f)) }
}

/** Keep the warmth near Maghrib. The glow crosses the rim, but the horizon line ends there. */
private fun DrawScope.drawSunsetLight(layout: DayDialLayout, center: Offset, reach: Float, strength: Float, rose: Float) {
    // At most 3% of a turn on each side, capped at 32 dp of arc at the edge of a tall panel.
    val distance = (layout.sunsetBorderEnd - center).getDistance()
    val spread = min(0.03f, 32f / (2f * PI.toFloat() * distance))
    val light = Brush.sweepGradient(
        0.5f - spread to Ivory.copy(alpha = 0f),
        0.5f - spread * 0.54f to lerp(Color(0xBFFFECCD), Color(0xBFFAD1DA), rose),
        0.5f - spread * 0.13f to lerp(Color(0xFFFFD3A5), Color(0xFFFFADBB), rose),
        0.5f to lerp(Color(0xFFF9B48C), Color(0xFFDE83A5), rose),
        0.5f + spread * 0.26f to lerp(Color(0xFFAD7484), Color(0xFF92649F), rose),
        0.5f + spread * 0.60f to Color(0xBD6A5678),
        0.5f + spread to Color(0x006A5678),
        center = center,
    )
    rotate(layout.sunsetAngle - 180f, center) { drawCircle(light, reach, center, alpha = strength) }
}

private fun DrawScope.drawSkySectors(layout: DayDialLayout, center: Offset, night: Float) {
    val radius = layout.radius
    val sky = Rect(center, radius)
    fun sector(angle: Float, sweep: Float) = Path().apply {
        moveTo(center.x, center.y)
        arcTo(sky, angle, sweep, false)
        close()
    }
    val shadow = center + Offset(0f, 3f)
    drawCircle(
        Brush.radialGradient(
            0f to Jade.copy(alpha = 0.14f), 0.83f to Jade.copy(alpha = 0.09f), 1f to Jade.copy(alpha = 0f),
            center = shadow, radius = radius + 18f,
        ),
        radius + 18f, shadow,
    )
    drawCircle(
        Brush.verticalGradient(
            0f to lerp(Color(0xFF315673), Color(0xFF233F63), night),
            0.36f to lerp(Color(0xFF1D4264), Color(0xFF102549), night),
            0.75f to lerp(Color(0xFF123552), Color(0xFF0A1D3A), night),
            1f to lerp(Color(0xFF15535C), Color(0xFF0B3C52), night),
            startY = sky.top, endY = sky.bottom,
        ),
        radius, center,
    )
    val day = sector(layout.sunriseAngle, layout.daylightSweep)
    drawPath(
        day,
        Brush.verticalGradient(
            0f to lerp(Color(0xFF8ED6E9), Color(0xFF80ACC8), night),
            0.48f to lerp(Color(0xFFC5EFF1), Color(0xFFB4D3E5), night),
            1f to lerp(Color(0xFFD7EFE7), Color(0xFFC1D9E7), night),
            startY = sky.top, endY = sky.bottom,
        ),
    )
}

private fun DrawScope.drawTimeDividers(layout: DayDialLayout, center: Offset, bounds: List<Rect>) {
    val horizon = Ivory.copy(alpha = 0.52f)
    drawLine(horizon, center, layout.point(layout.sunriseAngle), 0.8f)
    drawLine(horizon, center, layout.point(layout.sunsetAngle), 0.8f)
    val exclusions = Path().apply { bounds.forEach { addRect(it) } }
    clipPath(exclusions, ClipOp.Difference) {
        drawLine(Ivory.copy(alpha = 0.52f), center, layout.point(layout.fajrAngle), 0.65f)
        val separator = Color(0xFFD9FCF4).copy(alpha = 0.28f)
        drawLine(separator, center, layout.point(layout.secondThirdAngle), 0.58f)
        drawLine(separator, center, layout.point(layout.finalThirdAngle), 0.58f)
    }
}

/** The fixed seed keeps the stars in place while the gold point moves along the rim. */
private fun DrawScope.drawNightStars(layout: DayDialLayout, center: Offset, bounds: List<Rect>) {
    val random = Random(783)
    val radius = layout.radius
    val height = layout.panelHeight
    val second = (layout.point(layout.secondThirdAngle) - center) / radius
    val last = (layout.point(layout.finalThirdAngle) - center) / radius
    fun onDivider(v: Offset, delta: Offset) = abs(v.x * delta.y - v.y * delta.x) < 4f
    repeat(150) {
        val p = Offset(random.nextFloat() * layout.panelWidth, random.nextFloat() * (height - 45f))
        val delta = p - center
        val distance = delta.getDistance()
        val angle = (atan2(delta.y, delta.x) * 180f / PI).toFloat().let { if (it < 180f) it + 360f else it }
        if (angle < layout.sunsetAngle + 5f || angle > layout.fajrAngle - 3f) return@repeat
        if (distance < radius - 12f) {
            if (distance < 18f || onDivider(second, delta) || onDivider(last, delta)) return@repeat
        } else if (distance < radius + 14f) {
            return@repeat
        }
        if (p.y > height - 58f || (p.x < 105f && p.y > height - 88f) || !bounds.hasRoom(p, 3f)) return@repeat
        val star = 0.28f + random.nextFloat() * 0.46f
        val tint = Ivory.copy(alpha = 0.45f + random.nextFloat() * 0.48f)
        drawCircle(tint, star, p)
        if (star > 0.694f) {
            val dy = Offset(0f, 2.1f)
            val dx = Offset(1.42f, 0f)
            drawLine(tint, p - dy, p + dy, 0.4f)
            drawLine(tint, p - dx, p + dx, 0.4f)
        }
    }
}

private fun DrawScope.drawDialCrescent(center: Offset) {
    glow(center, 23f, Color(0xFFFFDA85).copy(alpha = 0.16f))
    val moon = Path.combine(
        PathOperation.Difference,
        Path().apply { addOval(Rect(center, 8.35f)) },
        Path().apply { addOval(Rect(center + Offset(4.6f, -3.3f), 7.8f)) },
    )
    drawPath(moon, Color(0xFFFFE4A3))
}

private fun DrawScope.drawDialRim(layout: DayDialLayout, center: Offset, bounds: List<Rect>, live: DialLiveSun?) {
    val radius = layout.radius
    drawCircle(Jade.copy(alpha = 0.56f), radius, center, style = Stroke(3.55f))
    drawCircle(Ivory.copy(alpha = 0.88f), radius, center, style = Stroke(1.96f))
    val markers = buildList {
        layout.prayerAngles.forEach { add(layout.point(it)) }
        add(layout.point(layout.sunriseAngle))
        add(layout.point(layout.secondThirdAngle))
        add(layout.point(layout.finalThirdAngle))
    }
    for (hour in 0 until 24) {
        val angle = layout.angleOf(hour * 60)
        val end = layout.point(angle, radius - 2.65f)
        val tip = layout.point(angle, radius - if (hour % 6 == 0) 7f else 5.25f)
        if (!bounds.hasRoom(tip, 1.2f) || markers.any { (it - end).getDistance() < 10f }) continue
        if (live != null && (live.center - end).getDistance() < 13f) continue
        val color = if (layout.onDaySky(tip)) Jade.copy(alpha = 0.47f) else Ivory.copy(alpha = 0.62f)
        drawLine(color, end, tip, 0.9f, StrokeCap.Round)
    }
    if (bounds.hasRoom(center, 3.35f)) {
        drawCircle(Ivory, 3.35f, center)
        drawCircle(Jade, 2.55f, center)
        drawCircle(Amber, 1.45f, center)
    }
}

private const val SUN_DISC_RADIUS = 7.3f

internal fun DialLiveSun.radius(sunRays: Boolean) =
    (if (sunRays) DIAL_SUN_RADIUS else SUN_DISC_RADIUS) * scale

internal fun DrawScope.drawDialCurrentTime(live: DialLiveSun, sunRays: Boolean) {
    val p = live.center
    val scale = live.scale
    if (scale <= 0f) return
    glow(p, 18f * scale, Amber.copy(alpha = 0.44f))
    if (sunRays) {
        repeat(8) {
            val angle = PI * it / 4
            val direction = Offset(cos(angle).toFloat(), sin(angle).toFloat()) * scale
            val start = p + direction * 8f
            val end = p + direction * DIAL_SUN_RAY_TIP
            drawLine(Color(0xFFA65614), start, end, 2.25f * scale, StrokeCap.Round)
            drawLine(Amber, start, end, 1.3f * scale, StrokeCap.Round)
        }
    }
    drawCircle(Jade, SUN_DISC_RADIUS * scale, p)
    drawCircle(Ivory, 6.15f * scale, p)
    drawCircle(Amber, 4.5f * scale, p)
}

/** Fit the minaret, dome and trees independently of the low rooftops under the night labels. */
private fun DrawScope.drawMedina(width: Float, height: Float, bounds: List<Rect>, night: Float) {
    val space = (height - bounds.maxOf { it.bottom } - 2f).coerceIn(0f, 46f)
    val s = min(width / 344f, space / 38f)
    if (s < 0.28f) return
    val base = height - 11f * s
    val mosqueScale = bounds.fold(width / 344f) { scale, box ->
        // Each section of drawWaterfrontMosque can pass to the left of the label or below it.
        val room = base - box.bottom - 2f
        minOf(
            scale,
            maxOf(box.left / 45f, room / 68f),
            maxOf(box.left / 82f, room / 45f),
            maxOf(box.left / 100f, room / 28f),
        )
    }
    // Let the coastal haze soften the foot of a summer sunset all the way across the water.
    drawRect(
        Brush.verticalGradient(
            listOf(
                Color.Transparent,
                lerp(Color(0xFF57A6A1), Color(0xFF26647A), night),
                lerp(Color(0xFF86BFAF), Color(0xFF569295), night),
            ),
            startY = height - 56f * s, endY = height - 8f * s,
        ),
        Offset(0f, height - 56f * s), Size(width, 56f * s),
    )
    if (mosqueScale > 0.45f) {
        glow(Offset(38f * mosqueScale, base - 34f * mosqueScale), 60f * mosqueScale, Color(0x4F6FC8B7))
    }
    val hill = Path().apply {
        moveTo(0f, height)
        lineTo(0f, height - 36f * s)
        cubicTo(52f * s, height - 40f * s, 92f * s, height - 25f * s, 134f * s, height - 24f * s)
        cubicTo(208f * s, height - 17f * s, width - 84f * s, height - 33f * s, width - 55f * s, height - 32f * s)
        cubicTo(width - 33f * s, height - 31f * s, width - 14f * s, height - 35f * s, width, height - 36f * s)
        lineTo(width, height)
        close()
    }
    drawPath(hill, Color(0xFF225861).copy(alpha = 0.72f))
    // Keep windows and reflections in place as their light fades in daylight.
    val brightness = 0.2f + 0.8f * night
    val random = Random(21)
    val halo = Brush.radialGradient(listOf(Lamplight.copy(alpha = 0.22f * brightness), Lamplight.copy(alpha = 0f)), Offset.Zero, 3f * s)
    fun lamp(x: Float, y: Float, alpha: Float) {
        translate(x, y) {
            drawCircle(halo, 3f * s, Offset.Zero)
            drawCircle(Lamplight.copy(alpha = alpha * brightness), 0.57f * s, Offset.Zero)
        }
    }
    fun town(base: Float, tint: Color, level: Float) {
        var x = 0f
        while (x < width) {
            val building = (3 + random.nextInt(9)) * s
            val top = base - (level + random.nextFloat() * 6f + 20f * abs(x / width - 0.54f)) * s
            drawRect(tint, Offset(x, top), Size(building + 0.2f, height - top))
            if (random.nextBoolean()) drawRect(tint, Offset(x + 1.25f * s, top - 1.6f * s), Size(building * 0.43f, 1.8f * s))
            if (random.nextFloat() > 0.53f) {
                lamp(x + building * 0.38f, top + 2.6f * s, random.nextFloat() * 0.4f + 0.35f)
                if (building > 9f * s) lamp(x + building * 0.64f, top + 2.6f * s, 0.65f)
            }
            x += building
        }
    }
    town(height - 12f * s, Color(0xFF0D3A45), 4f)
    town(height - 8f * s, Silhouette, 1.8f)
    withTransform({
        translate(width - 45f * s, height - 15f * s)
        scale(s, s, Offset.Zero)
    }) {
        drawCypress(0f, 1f, 19f, 3.8f)
        drawCypress(6f, 1f, 14f, 2.4f)
        drawCypress(29f, 0f, 21f, 3f)
    }
    if (mosqueScale > 0.45f) {
        withTransform({
            translate(0f, base)
            scale(mosqueScale, mosqueScale, Offset.Zero)
        }) { drawWaterfrontMosque(brightness) }
    }
    drawRect(
        Brush.verticalGradient(listOf(Color(0xFF255663), Color(0xFF0A293D)), startY = height - 13f * s, endY = height),
        Offset(0f, height - 13f * s), Size(width, 13f * s),
    )
    repeat(86) {
        val x = random.nextFloat() * width
        val y = height - (1f + random.nextFloat() * 11.5f) * s
        val ripple = Size((random.nextFloat() * 12f + 1f) * s, 0.42f * s)
        drawRect(Color(0xFF8FD9CC).copy(alpha = random.nextFloat() * 0.28f), Offset(x, y), ripple)
    }
    for (x in listOf(53f * s, 70f * s, 112f * s, width - 94f * s, width - 62f * s, width - 20f * s)) {
        repeat(5) {
            val y = height - (12f - it * 2.15f) * s
            val start = Offset(x + (random.nextFloat() * 5f - 3f) * s, y)
            val glint = Size((random.nextFloat() * 3f + 1f) * s, 0.55f * s)
            drawRect(Lamplight.copy(alpha = (0.69f - it * 0.12f) * brightness), start, glint)
        }
    }
}

private fun DrawScope.drawCypress(x: Float, base: Float, height: Float, width: Float) {
    val tree = Path().apply {
        moveTo(x, base - height)
        cubicTo(x - width, base - height * 0.62f, x - width, base, x, base)
        cubicTo(x + width, base, x + width, base - height * 0.62f, x, base - height)
    }
    drawPath(tree, Silhouette)
}

private fun DrawScope.drawWaterfrontMosque(brightness: Float) {
    fun block(x: Float, y: Float, w: Float, h: Float, color: Color = Silhouette) =
        drawRect(color, Offset(x, y), Size(w, h))
    fun window(x: Float, y: Float, width: Float, alpha: Float) {
        val light = Lamplight.copy(alpha = alpha * brightness)
        drawArc(light, 180f, 180f, true, Offset(x, y), Size(width, width))
        block(x, y + width * 0.5f, width, width * 1.35f, light)
    }
    drawCypress(16f, -2f, 28f, 4f)
    drawCypress(21f, -3f, 23f, 2.9f)
    drawCypress(96f, 0f, 17f, 2.1f)
    // Square minaret with a stepped crown.
    block(31f, -49f, 12f, 46f)
    block(39.2f, -49f, 3.8f, 40f, Color(0xFF144152))
    block(29.5f, -51f, 15f, 2.6f)
    repeat(5) { block(30.2f + it * 3f, -52.5f, 1.45f, 2f) }
    block(33f, -60f, 8f, 9f)
    block(32.4f, -60.6f, 9.2f, 1.4f)
    drawCircle(Silhouette, 3.5f, Offset(37f, -60f))
    block(36.65f, -68f, 0.7f, 6f)
    drawCircle(Lamplight.copy(alpha = brightness), 0.89f, Offset(37f, -66f))
    window(36f, -57f, 1.7f, 0.94f)
    window(33f, -46f, 1.6f, 0.68f)
    window(35.9f, -46f, 1.6f, 0.68f)
    window(40.4f, -46f, 1.4f, 0.42f)
    block(30.4f, -41f, 13.2f, 1.3f)
    block(30.4f, -38.5f, 13.2f, 0.72f, Color(0xFF0D3A45))
    // Domed prayer hall and its two rows of arches.
    block(25f, -17f, 65f, 15f)
    block(46f, -23f, 35f, 8f)
    block(48f, -27f, 31f, 8f)
    drawArc(Silhouette, 180f, 180f, true, Offset(50f, -40.5f), Size(27f, 28f))
    block(63.15f, -45f, 0.68f, 6f)
    drawCircle(Lamplight.copy(alpha = brightness), 0.84f, Offset(63.5f, -43f))
    block(47f, -26.5f, 33f, 1f, Color(0xFF0D3A45))
    block(43f, -18f, 46f, 1f, Color(0xFF0D3A45))
    repeat(7) { window(51f + it * 3.8f, -24.3f, 1.4f, if (it % 3 == 0) 0.78f else 0.23f) }
    repeat(8) { window(44f + it * 5.2f, -14f, 2.8f, if (it == 2 || it == 5) 0.82f else 0.18f) }
}
