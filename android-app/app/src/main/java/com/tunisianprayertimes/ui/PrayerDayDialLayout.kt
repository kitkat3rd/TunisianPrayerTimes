package com.tunisianprayertimes.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.tunisianprayertimes.Prayer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/** The day dial's panel height at the usual text sizes (dp). */
internal const val DAY_DIAL_HEIGHT = 442f

/** A larger text size makes the panel taller in these steps (dp), up to [DAY_DIAL_MAX_HEIGHT]. */
private const val DAY_DIAL_HEIGHT_STEP = 40f
private const val DAY_DIAL_MAX_HEIGHT = DAY_DIAL_HEIGHT + 8 * DAY_DIAL_HEIGHT_STEP

internal const val DIAL_SUN_RAY_TIP = 10.5f
internal const val DIAL_SUN_RAY_STROKE = 2.8f
internal const val DIAL_SUN_RADIUS = DIAL_SUN_RAY_TIP + DIAL_SUN_RAY_STROKE / 2f

/** The crescent's radius (dp). */
internal const val DIAL_MOON_RADIUS = 8.5f

private const val MARKER_RADIUS = 5.2f

/** Air kept between a text and the ring: the grey outer ring ends at R + 2.7, the white ring starts at R - 1.5. */
private const val RING_CLEAR_OUTSIDE = 5f
private const val RING_CLEAR_INSIDE = 4f

/** A text block's size on the dial (dp), measured at the phone's font and font size. */
internal data class DialSize(val width: Float, val height: Float)

/**
 * What the dial's texts measure (dp). The card measures them with the phone's font size, so the layout keeps them
 * apart at any text size rather than trusting fixed boxes.
 */
internal class DialTextSizes(
    val fontScale: Float,
    /** A horizon or night-third label: its name over its time. */
    val horizon: (label: String, time: String) -> DialSize,
    /** A prayer's small label inside the ring: its name over its time. */
    val prayer: (label: String, time: String) -> DialSize,
    /** An alarm's time. */
    val alarmTime: (time: String) -> DialSize,
    val twilight: DialSize,
    val dayWord: DialSize,
    val nightWord: DialSize,
    /** The sun's altitude line at the top, with its widest value. */
    val sunAngle: DialSize,
    /** The date line at the top, shown instead of the altitude on another day than today. */
    val dateLine: (date: String) -> DialSize,
)

/**
 * A placed text block (dp); [leaderFrom] is its marker when the block had to move away from it. [inList]: the dial
 * had no free spot for it even at its tallest (the largest text sizes), so it is written in the list under the dial
 * instead, never over anything.
 */
internal data class DialLabel(val rect: Rect, val leaderFrom: Offset? = null, val inList: Boolean = false)

internal data class DialLiveSun(val center: Offset, val scale: Float)

internal data class NightTimelineAlarmPlacement(
    val id: String,
    val alarms: List<NightTimelineAlarm>,
    val iconCenterX: Float,
    val iconCenterY: Float,
    val nearNonAlarmMarker: Boolean,
    val labelCenterX: Float,
    val labelCenterY: Float,
    val labelX: Float,
    val labelY: Float,
    val labelWidth: Float,
    val labelHeight: Float,
    /** The time shown: this dot's, or its run's range. */
    val time: String,
    /** The drawn line from the dot to the time, when the time sits away from its dot. */
    val leader: Pair<Offset, Offset>? = null,
    /** False for a dot whose time is shown by its run's range label. */
    val showsLabel: Boolean = true,
    /** What tapping the time opens: this dot's alarms, or every alarm of the run its range covers. */
    val labelAlarms: List<NightTimelineAlarm> = alarms,
) {
    val isCluster: Boolean = alarms.size > 1
    val hasSubAlarm: Boolean = alarms.any { alarm -> alarm.isSubAlarm }
}

/**
 * Where everything sits on the day dial (dp, panel coordinates). The dial is a 24-hour clock with sunrise at 9
 * o'clock, turning clockwise. Texts share one set of obstacles with the markers and leader lines. The crescent
 * fills a clear part of the night sky after the times have been placed.
 */
internal class DayDialLayout(
    val panelWidth: Float,
    val panelHeight: Float,
    val centerX: Float,
    val centerY: Float,
    val radius: Float,
    val sunriseAngle: Float,
    val daylightSweep: Float,
    val sunsetAngle: Float,
    val sunsetBorderEnd: Offset,
    val twilightSweep: Float,
    val fajrAngle: Float,
    val secondThirdAngle: Float,
    val finalThirdAngle: Float,
    val prayerAngles: List<Float>,
    val sunrise: DialLabel,
    val maghrib: DialLabel,
    val fajr: DialLabel,
    val secondThird: DialLabel,
    val finalThird: DialLabel,
    /** «وقت الفجر» in the wedge from Fajr to sunrise; null where it has no room. */
    val twilight: Rect?,
    /** The day and night names, omitted together when they do not fit. */
    val dayWord: Rect?,
    val nightWord: Rect?,
    /** The line at the top: the sun's altitude today, the date on another day. */
    val sunAngleLine: Rect,
    val prayerLabels: List<Pair<NightTimelinePrayer, DialLabel>>,
    val alarms: List<NightTimelineAlarmPlacement>,
    /** The crescent in a clear part of the night sky. */
    val moon: Offset?,
    private val markerSpace: DialSpace,
    private val angleOfMinute: (Int) -> Float,
    private val segments: List<Pair<Int, Int>>,
    private val fallbackSegment: Pair<Int, Int>,
    /** Names that found no free spot in this panel: they are written in the list under the dial. */
    val crowdedTexts: List<String> = emptyList(),
) {
    fun point(angleDegrees: Float, distance: Float = radius): Offset {
        val radians = angleDegrees * PI / 180.0
        return Offset(centerX + distance * cos(radians).toFloat(), centerY + distance * sin(radians).toFloat())
    }

    fun angleOf(minuteOfDay: Int): Float = angleOfMinute(minuteOfDay)

    /** Sunrise and Maghrib divide the entire card, including the sky beyond the ring. */
    fun onDaySky(spot: Offset): Boolean =
        dialAngleAt(spot, Offset(centerX, centerY), sunriseAngle) <= sunsetAngle

    /** Keep the centre on the ring and shorten the reach when a label is close. */
    fun liveSun(minuteOfDay: Int): DialLiveSun {
        val center = point(angleOf(minuteOfDay))
        val clearance = markerSpace.textClearance(center)
        val scale = (clearance / DIAL_SUN_RADIUS).coerceAtMost(1f)
        return DialLiveSun(center, scale)
    }

    /** The arc between the two events around [minuteOfDay]: its start angle and its clockwise sweep. */
    fun activeArc(minuteOfDay: Int): Pair<Float, Float> {
        val (start, end) = segments.firstOrNull { (from, to) ->
            val length = minutesBetweenInDay(from, to)
            length > 0 && minutesBetweenInDay(from, minuteOfDay) < length
        } ?: fallbackSegment
        val startAngle = angleOf(start)
        val sweep = (angleOf(end) - startAngle).let { if (it >= 0f) it else it + 360f }
        return startAngle to sweep
    }
}

/**
 * The dial in a panel [panelWidth] dp wide, as tall as its texts need: the usual [DAY_DIAL_HEIGHT], or taller when
 * a large text size leaves a prayer, horizon or night-third label no free spot. Try other placements on the
 * same panel before extending it. Only time labels determine the height. Any that still have no free spot
 * go in the list under the dial ([DialLabel.inList]).
 */
internal fun layoutDayDial(
    data: NightTimesCardData,
    panelWidth: Float,
    sizes: DialTextSizes,
): DayDialLayout {
    // Keep room for the skyline below the night labels as well as the larger type above the dial.
    val extraSteps = when {
        sizes.fontScale >= 1.8f -> 2
        sizes.fontScale > 1.3f -> 1
        else -> 0
    }
    val minHeight = DAY_DIAL_HEIGHT + extraSteps * DAY_DIAL_HEIGHT_STEP
    val maghrib = data.timelinePrayers.firstOrNull { it.prayer == Prayer.MAGHRIB }?.minuteOfDay
        ?: data.thirds.first().startMinuteOfDay
    val longDay = minutesBetweenInDay(data.sunriseMinuteOfDay, maghrib) > 13 * 60
    val choices = if (longDay) LongDayPlacements else RegularPlacements
    var bestHeight = minHeight
    var bestOrder = PlacementOrder.MAGHRIB_FIRST
    var fewestCrowded = Int.MAX_VALUE
    var height = minHeight
    search@ while (height <= DAY_DIAL_MAX_HEIGHT) {
        for (order in choices) {
            val trial = layoutDayDialIn(data, panelWidth, sizes, height, labelsOnly = true, order)
            // On a very short day the line can reach the date or altitude. A taller panel moves it sideways.
            if (height < DAY_DIAL_MAX_HEIGHT &&
                segmentHitsRect(trial.point(trial.sunsetAngle), trial.sunsetBorderEnd, trial.sunAngleLine.inflate(3f))
            ) break
            val crowded = crowdedWeight(trial.crowdedTexts)
            if (crowded < fewestCrowded) {
                fewestCrowded = crowded
                bestHeight = height
                bestOrder = order
            }
            if (crowded == 0) break@search
        }
        height += DAY_DIAL_HEIGHT_STEP
    }
    return layoutDayDialIn(data, panelWidth, sizes, bestHeight, labelsOnly = false, bestOrder)
}

private enum class PlacementOrder { MAGHRIB_FIRST, THIRDS_FIRST, PRAYERS_FIRST, WIDE_GUTTER, SHORT_NIGHT }

private val RegularPlacements = listOf(
    PlacementOrder.MAGHRIB_FIRST, PlacementOrder.PRAYERS_FIRST, PlacementOrder.WIDE_GUTTER,
)
private val LongDayPlacements = listOf(
    PlacementOrder.MAGHRIB_FIRST, PlacementOrder.THIRDS_FIRST, PlacementOrder.PRAYERS_FIRST, PlacementOrder.SHORT_NIGHT,
)

/** Prefer keeping prayer times on the dial when only a night-third label would have to move. */
private fun crowdedWeight(names: List<String>): Int = names.fold(0) { cost, name ->
    cost + if (name == DIAL_SECOND_THIRD || name == DIAL_FINAL_THIRD) 1 else 3
}

/** The trial pass [labelsOnly] stops before placing alarm texts and decorations. */
private fun layoutDayDialIn(
    data: NightTimesCardData,
    panelWidth: Float,
    sizes: DialTextSizes,
    panelHeight: Float,
    labelsOnly: Boolean,
    order: PlacementOrder,
): DayDialLayout {
    val fajrMinute = data.timelinePrayers.firstOrNull { it.prayer == Prayer.FAJR }?.minuteOfDay ?: data.thirds[2].endMinuteOfDay
    val maghrib = data.timelinePrayers.firstOrNull { it.prayer == Prayer.MAGHRIB }
    val maghribMinute = maghrib?.minuteOfDay ?: data.thirds[0].startMinuteOfDay
    val daylightMinutes = minutesBetweenInDay(data.sunriseMinuteOfDay, maghribMinute)
    val daylightSweep = daylightMinutes / (24f * 60f) * 360f
    val sunriseAngle = 180f
    val sunsetAngle = sunriseAngle + daylightSweep
    val maghribTime = maghrib?.time ?: data.thirds[0].startTime
    val maghribSize = sizes.horizon(DIAL_MAGHRIB, maghribTime)
    // A wide margin lets Maghrib sit to the right of Isha rather than hiding Isha's leader.
    val wideGutter = order == PlacementOrder.WIDE_GUTTER
    val gutter = if (wideGutter) (maghribSize.width + 11f).coerceIn(43f, 78f) else 43f
    val radius = minOf(131f, panelWidth / 2f - gutter)
    val cx = panelWidth / 2f
    val cy = panelHeight / 2f - if (daylightSweep > 200f && order != PlacementOrder.MAGHRIB_FIRST) 24f else 0f
    val center = Offset(cx, cy)
    fun point(angleDegrees: Float, distance: Float = radius): Offset {
        val radians = angleDegrees * PI / 180.0
        return Offset(cx + distance * cos(radians).toFloat(), cy + distance * sin(radians).toFloat())
    }

    val sunrisePoint = point(sunriseAngle)
    val sunsetPoint = point(sunsetAngle)
    val sunsetDirection = (sunsetPoint - center) / radius
    // Intersect the ray with whichever of the top, side or bottom it reaches first.
    fun sunsetEdge(height: Float): Offset {
        val verticalSpace = if (sunsetDirection.y > 0) height - cy else cy
        return center + sunsetDirection * minOf(cx / abs(sunsetDirection.x), verticalSpace / abs(sunsetDirection.y))
    }
    val sunsetBorderEnd = sunsetEdge(panelHeight)
    // The line at the top, centred: the sun's altitude today, the date on another day. Only its text blocks the
    // space around it.
    val showsSunAngle = data.showCurrentTime && data.sunAltitudeDeg != null
    val sunAngleLine = run {
        val size = if (showsSunAngle) sizes.sunAngle else sizes.dateLine(data.selectedDateLabel)
        val half = (size.width / 2f).coerceAtMost(panelWidth / 2f - 12f)
        Rect(cx - half, 14f, cx + half, 14f + size.height)
    }
    fun onDaySky(spot: Offset): Boolean = dialAngleAt(spot, center, sunriseAngle) <= sunsetAngle

    val twilightMinutes = minutesBetweenInDay(fajrMinute, data.sunriseMinuteOfDay)
    val twilightSweep = twilightMinutes / (24f * 60f) * 360f
    val nightSweep = (360f - daylightSweep - twilightSweep).coerceAtLeast(0f)
    val nightMinutes = minutesBetweenInDay(maghribMinute, fajrMinute).coerceAtLeast(1)
    fun nightAngle(minuteOfDay: Int): Float =
        sunsetAngle + nightSweep * (minutesBetweenInDay(maghribMinute, minuteOfDay).toFloat() / nightMinutes.toFloat())
    val secondThirdAngle = nightAngle(data.thirds[1].startMinuteOfDay)
    val finalThirdAngle = nightAngle(data.thirds[2].startMinuteOfDay)
    val fajrAngle = nightAngle(fajrMinute)
    fun angleOf(minuteOfDay: Int): Float {
        val fromSunrise = minutesBetweenInDay(data.sunriseMinuteOfDay, minuteOfDay)
        val fromMaghrib = minutesBetweenInDay(maghribMinute, minuteOfDay)
        return when {
            fromSunrise <= daylightMinutes ->
                sunriseAngle + daylightSweep * (fromSunrise.toFloat() / daylightMinutes.coerceAtLeast(1).toFloat())
            fromMaghrib <= nightMinutes -> nightAngle(minuteOfDay)
            else -> fajrAngle + twilightSweep *
                (minutesBetweenInDay(fajrMinute, minuteOfDay).toFloat() / twilightMinutes.coerceAtLeast(1).toFloat())
        }
    }

    val middayMinute = data.timelinePrayers.firstOrNull { it.prayer == Prayer.DHUHR || it.prayer == Prayer.JOMOAA }?.minuteOfDay
        ?: data.sunriseMinuteOfDay
    val asrMinute = data.timelinePrayers.firstOrNull { it.prayer == Prayer.ASR }?.minuteOfDay ?: middayMinute
    val ishaMinute = data.timelinePrayers.firstOrNull { it.prayer == Prayer.ISHA }?.minuteOfDay ?: maghribMinute
    // The arc around "now" runs between the two events next to it on the dial, in the dial's own order: an Isha after
    // the second third begins (Paris in June) would otherwise make it wrap round the whole ring.
    val boundaries = listOf(
        fajrMinute, data.sunriseMinuteOfDay, middayMinute, asrMinute, maghribMinute, ishaMinute,
        data.thirds[1].startMinuteOfDay, data.thirds[2].startMinuteOfDay,
    )
        .distinctBy { normalizedMinuteOfDay(it) }
        .sortedBy { minutesBetweenInDay(data.sunriseMinuteOfDay, it) }
    val segments = boundaries.indices.map { index -> boundaries[index] to boundaries[(index + 1) % boundaries.size] }

    val space = DialSpace(panelWidth, panelHeight, cx, cy, radius)
    val prayerAngles = data.timelinePrayers.map { prayer -> angleOf(prayer.minuteOfDay) }
    val eventAngles = listOf(sunriseAngle, sunsetAngle, secondThirdAngle, finalThirdAngle, fajrAngle)
    val nonAlarmMarkerCenters = (eventAngles + prayerAngles).map { angle -> point(angle) }
    nonAlarmMarkerCenters.forEach { center -> space.addCircle(center, MARKER_RADIUS + 1.5f) }
    // At large sizes give the date a row of its own, clear of the Dhuhr label.
    space.addHard(if (!showsSunAngle && sizes.fontScale > 1.3f) sunAngleLine.copy(left = 0f, right = panelWidth) else sunAngleLine)
    // Text must stay on one side of the horizon and the two edges of the daylight sector.
    space.addSkyEdge(Offset(0f, cy), center)
    space.addSkyEdge(center, sunsetBorderEnd)

    fun clampedCenter(center: Offset, size: DialSize): Offset = Offset(
        center.x.coerceIn(4f + size.width / 2f, (panelWidth - 4f - size.width / 2f).coerceAtLeast(4f + size.width / 2f)),
        center.y.coerceIn(4f + size.height / 2f, (panelHeight - 4f - size.height / 2f).coerceAtLeast(4f + size.height / 2f)),
    )
    fun boxAt(center: Offset, size: DialSize) =
        Rect(center.x - size.width / 2f, center.y - size.height / 2f, center.x + size.width / 2f, center.y + size.height / 2f)
    fun radialExtent(angleDegrees: Float, size: DialSize): Float {
        val radians = angleDegrees * PI / 180.0
        return abs(cos(radians).toFloat()) * size.width / 2f + abs(sin(radians).toFloat()) * size.height / 2f
    }

    val crowdedTexts = mutableListOf<String>()

    // A leader follows a text displaced from its usual spot, or a gap wide enough to make its dot ambiguous.
    fun leaderFor(box: Rect, preferred: Offset, marker: Offset): Pair<Offset, Offset>? =
        leaderEnds(marker, box)?.takeIf { (from, to) ->
            (box.center - preferred).getDistance() > 12f || (to - from).getDistance() >= 7f
        }

    /**
     * A text at [preferred] or the nearest free spot on [side], with its line when it moved away; null if none. With
     * [daySky], it stays on that sky: a day prayer's name on the night half would read as a night event.
     */
    fun tryText(
        preferred: Offset,
        size: DialSize,
        side: RingSide,
        directionDegrees: Float,
        marker: Offset,
        daySky: Boolean? = null,
        sunsetClearance: Float = 0f,
    ): DialLabel? {
        val box = space.place(clampedCenter(preferred, size), size, side, directionDegrees, maxShift = 150f) { candidate ->
            if (daySky != null && onDaySky(candidate.center) != daySky) return@place false
            if (sunsetClearance > 0f && segmentHitsRect(center, sunsetBorderEnd, candidate.inflate(sunsetClearance))) return@place false
            // A text that leaves its dot is joined to it by a line, and that line must cross nothing either.
            val line = leaderFor(candidate, preferred, marker) ?: return@place true
            space.segmentClear(line.first, line.second, ignoring = candidate)
        } ?: return null
        val leader = leaderFor(box, preferred, marker)
        space.addHard(box, padding = 5f)
        leader?.let { (from, to) -> space.addSegment(from, to) }
        return DialLabel(box, leaderFrom = marker.takeIf { leader != null })
    }

    /** No free spot in this panel: the panel is tried taller, and at the tallest the text goes in the list. */
    fun crowdedText(preferred: Offset, size: DialSize, name: String): DialLabel {
        crowdedTexts += name
        return DialLabel(boxAt(clampedCenter(preferred, size), size), inList = true)
    }

    fun placeSunrise(): DialLabel {
        val size = sizes.horizon(DIAL_SUNRISE, data.sunriseTime)
        val preferred = sunrisePoint - Offset(size.width / 2f + RING_CLEAR_OUTSIDE, size.height / 2f + 8f)
        return tryText(preferred, size, RingSide.Either, -90f, sunrisePoint, daySky = true)
            ?: crowdedText(preferred, size, DIAL_SUNRISE)
    }

    /**
     * Fajr and the night's thirds: outside the ring by their dot, else inside it by their dot (a large font), on the
     * night sky either way.
     */
    fun outsideText(label: String, time: String, angleDegrees: Float): DialLabel {
        val size = sizes.horizon(label, time)
        val marker = point(angleDegrees)
        val outside = if (order == PlacementOrder.SHORT_NIGHT && label == DIAL_FINAL_THIRD) {
            Offset(size.width / 2f + 4f, cy + radius + size.height / 2f + 12f)
        } else point(angleDegrees, radius + 7f + radialExtent(angleDegrees, size))
        val inside = point(angleDegrees, (radius - 12f - radialExtent(angleDegrees, size)).coerceAtLeast(20f))
        return tryText(outside, size, RingSide.Outside, angleDegrees, marker, daySky = false)
            ?: tryText(inside, size, RingSide.Inside, angleDegrees + 180f, marker, daySky = false)
            ?: crowdedText(outside, size, label)
    }

    val alarmDots = fitAlarmDots(
        data = data,
        space = space,
        radius = radius,
        sizes = sizes,
        angleOf = ::angleOf,
        point = ::point,
        barrierAngles = (listOf(sunriseAngle, sunriseAngle + 360f) + eventAngles.drop(1) + prayerAngles).distinct().sorted(),
        nonAlarmMarkerCenters = nonAlarmMarkerCenters,
    )

    val fajrTime = data.timelinePrayers.firstOrNull { it.prayer == Prayer.FAJR }?.time ?: data.thirds[2].endTime
    val sunriseLabel = placeSunrise()
    // When the daytime markers bunch up at the top, spread their labels over the rim.
    // On long days only the noon marker needs this space. All placements still respect
    // the same obstacles and leader-line checks as the labels inside the dial.
    val largeText = sizes.fontScale > 1.3f
    val shortDayRow = largeText && daylightSweep in 110f..135f
    fun aboveDial(prayer: Prayer, size: DialSize, marker: Offset): DialLabel? {
        val fraction = when {
            shortDayRow && prayer == Prayer.ASR -> 0.5f
            shortDayRow -> 0.2f
            largeText && daylightSweep > 180f && marker.y < cy - radius / 2f &&
                (prayer == Prayer.DHUHR || prayer == Prayer.JOMOAA) -> marker.x / panelWidth
            else -> return null
        }
        val preferred = Offset(panelWidth * fraction, cy - radius - 17f - size.height / 2f)
        return tryText(preferred, size, RingSide.Outside, -90f, marker, daySky = true)
    }
    // Start just clockwise of the ray, allowing room for the entire label and the glow.
    // On the shortest nights, stagger Maghrib below the thirds to keep their leaders clear.
    val intoNight = Offset(-sunsetDirection.y, sunsetDirection.x)
    val maghribAim = if (order == PlacementOrder.SHORT_NIGHT) {
        Offset(sunsetPoint.x + maghribSize.width / 2f, cy + radius + maghribSize.height * 2.1f)
    } else sunsetPoint + intoNight * (radialExtent(sunsetAngle + 90f, maghribSize) + 6f)
    fun placeMaghrib() = tryText(
        maghribAim, maghribSize, if (wideGutter) RingSide.Outside else RingSide.Either,
        sunsetAngle, sunsetPoint, daySky = false, sunsetClearance = 3f,
    ) ?: crowdedText(maghribAim, maghribSize, DIAL_MAGHRIB)
    fun prayerLabelsPlaced() = data.timelinePrayers.zip(prayerAngles)
        .filter { (prayer, _) -> prayer.prayer != Prayer.FAJR && prayer.prayer != Prayer.MAGHRIB }
        .map { (prayer, angleDegrees) ->
            val size = sizes.prayer(prayer.title, prayer.time)
            val preferred = point(angleDegrees, (radius - 12f - radialExtent(angleDegrees, size)).coerceAtLeast(20f))
            // Inside the ring next to its dot, or the nearest free spot just outside it; when neither is free (a large
            // font), outside it by its dot. On its own sky: the day's prayers on the day half, Isha on the night.
            val marker = point(angleDegrees)
            val daySide = angleDegrees <= sunsetAngle
            val outside = point(angleDegrees, radius + 7f + radialExtent(angleDegrees, size))
            prayer to (
                (if (daySide) aboveDial(prayer.prayer, size, marker) else null)
                    ?: tryText(preferred, size, RingSide.Either, angleDegrees + 180f, marker, daySky = daySide)
                    ?: tryText(outside, size, RingSide.Outside, angleDegrees, marker, daySky = daySide)
                    ?: crowdedText(preferred, size, prayer.title)
                )
        }
    fun thirdsPlaced() = outsideText(DIAL_FINAL_THIRD, data.thirds[2].startTime, finalThirdAngle) to
        outsideText(DIAL_SECOND_THIRD, data.thirds[1].startTime, secondThirdAngle)

    val fajrLabel = outsideText(DIAL_FAJR, fajrTime, fajrAngle)
    val maghribLabel: DialLabel
    val thirds: Pair<DialLabel, DialLabel>
    val prayerLabels: List<Pair<NightTimelinePrayer, DialLabel>>
    when (order) {
        PlacementOrder.MAGHRIB_FIRST, PlacementOrder.SHORT_NIGHT -> {
            maghribLabel = placeMaghrib()
            thirds = thirdsPlaced()
            prayerLabels = prayerLabelsPlaced()
        }
        PlacementOrder.THIRDS_FIRST, PlacementOrder.WIDE_GUTTER -> {
            thirds = thirdsPlaced()
            maghribLabel = placeMaghrib()
            prayerLabels = prayerLabelsPlaced()
        }
        PlacementOrder.PRAYERS_FIRST -> {
            maghribLabel = placeMaghrib()
            prayerLabels = prayerLabelsPlaced()
            thirds = thirdsPlaced()
        }
    }
    val (finalThirdLabel, secondThirdLabel) = thirds
    val alarms = if (labelsOnly) emptyList() else placeAlarmLabels(alarmDots, space, radius, center, sizes)
    // Reserve room only for a complete day/night pair. The two sectors are separated
    // by a sky edge, so neither word can overlap the other.
    fun placeWord(top: Float, size: DialSize, awayDegrees: Float, daySky: Boolean): Rect? =
        space.place(Offset(cx, top + size.height / 2f), size, RingSide.Inside, awayDegrees, maxShift = 42f) {
            onDaySky(it.center) == daySky
        }
    val dayCandidate = if (labelsOnly || sizes.fontScale >= 1.8f) null else
        placeWord(cy - radius * 0.52f, sizes.dayWord, -90f, daySky = true)
    val nightWord = dayCandidate?.let { placeWord(cy + radius * 0.22f, sizes.nightWord, 90f, daySky = false) }
    val dayWord = dayCandidate?.takeIf { nightWord != null }
    dayWord?.let { space.addHard(it) }
    nightWord?.let { space.addHard(it) }
    // The wedge's name, like the big words, only names what the picture shows: it stays inside its wedge, from Fajr
    // to sunrise, and is left out where the wedge has no room for it.
    val twilightLabel = if (labelsOnly) null else run {
        val angle = fajrAngle + twilightSweep * 0.52f
        space.place(clampedCenter(point(angle, radius * 0.58f), sizes.twilight), sizes.twilight, RingSide.Inside, angle + 180f, maxShift = 40f) { candidate ->
            // The corner closest to the Fajr boundary must fit too, or the ray cuts the Arabic text.
            dialAngleAt(candidate.bottomRight, center, sunriseAngle) in fajrAngle..(sunriseAngle + 360f)
        }?.also { space.addHard(it) }
    }

    val moon = if (labelsOnly) null else run {
        val moonSize = 2f * (DIAL_MOON_RADIUS + 3f)
        val nightRays = listOf(point(secondThirdAngle), point(finalThirdAngle), point(fajrAngle))
        // Start in the sky between the centre and Isha on a winter dial, then look deeper into the night.
        val inside = space.place(
            start = Offset(cx + radius * 0.26f, cy - radius * 0.02f),
            size = DialSize(moonSize, moonSize),
            side = RingSide.Inside,
            directionDegrees = sunsetAngle + nightSweep / 2f,
            maxShift = radius,
        ) { box ->
            dialAngleAt(box.center, center, sunriseAngle) in sunsetAngle..fajrAngle &&
                nightRays.none { end -> segmentHitsRect(center, end, box) }
        }
        // Short nights and large alarm labels can fill the sector. Look lower in the night sky, away from the
        // ring and the labels that name its thirds.
        val placed = inside ?: space.place(
            start = Offset(cx + radius * 0.55f, panelHeight - 36f),
            size = DialSize(moonSize, moonSize),
            side = RingSide.Outside,
            directionDegrees = 180f,
            maxShift = radius,
        ) { box -> box.top >= cy + radius + 16f && !onDaySky(box.center) }
        placed?.center?.also { space.addCircle(it, DIAL_MOON_RADIUS + 1f) }
    }

    // At large text sizes extend the lower edge just enough for the waterfront.
    // The positions of the clock, text, taps and leader lines stay fixed.
    val frameHeight = if (largeText && !labelsOnly) {
        maxOf(panelHeight, space.lowestTextEdge + 40f, (moon?.y ?: 0f) + 46f)
    } else panelHeight
    return DayDialLayout(
        panelWidth = panelWidth,
        panelHeight = frameHeight,
        centerX = cx,
        centerY = cy,
        radius = radius,
        sunriseAngle = sunriseAngle,
        daylightSweep = daylightSweep,
        sunsetAngle = sunsetAngle,
        sunsetBorderEnd = sunsetEdge(frameHeight),
        twilightSweep = twilightSweep,
        fajrAngle = fajrAngle,
        secondThirdAngle = secondThirdAngle,
        finalThirdAngle = finalThirdAngle,
        prayerAngles = prayerAngles,
        sunrise = sunriseLabel,
        maghrib = maghribLabel,
        fajr = fajrLabel,
        secondThird = secondThirdLabel,
        finalThird = finalThirdLabel,
        twilight = twilightLabel,
        dayWord = dayWord,
        nightWord = nightWord,
        sunAngleLine = sunAngleLine,
        prayerLabels = prayerLabels,
        alarms = alarms,
        moon = moon,
        markerSpace = space,
        angleOfMinute = ::angleOf,
        segments = segments,
        fallbackSegment = data.sunriseMinuteOfDay to maghribMinute,
        crowdedTexts = crowdedTexts,
    )
}

internal const val DIAL_SUNRISE = "الشروق"
internal const val DIAL_MAGHRIB = "المغرب"
internal const val DIAL_FAJR = "الفجر"
internal const val DIAL_SECOND_THIRD = "الثلث الثاني"
internal const val DIAL_FINAL_THIRD = "الثلث الأخير"

/** The wedge from Fajr to sunrise: the Fajr prayer's time («الشفق» is the evening glow after sunset). */
internal const val DIAL_FAJR_TIME = "وقت الفجر"

/** The drawn part of a leader line from [marker] to [box]: off the marker dot, ending at the box's edge. */
internal fun leaderEnds(marker: Offset, box: Rect, markerRadius: Float = MARKER_RADIUS): Pair<Offset, Offset>? {
    val dx = box.center.x - marker.x
    val dy = box.center.y - marker.y
    val length = hypot(dx, dy)
    if (length < 1f) return null
    val ux = dx / length
    val uy = dy / length
    // The box edge along the line: the smaller of the two slab exits from the centre, backwards.
    val toEdgeX = if (abs(ux) > 1e-4f) (box.width / 2f) / abs(ux) else Float.POSITIVE_INFINITY
    val toEdgeY = if (abs(uy) > 1e-4f) (box.height / 2f) / abs(uy) else Float.POSITIVE_INFINITY
    val endDistance = length - minOf(toEdgeX, toEdgeY) - 2f
    val startDistance = markerRadius + 2f
    if (endDistance <= startDistance) return null
    return Offset(marker.x + ux * startDistance, marker.y + uy * startDistance) to
        Offset(marker.x + ux * endDistance, marker.y + uy * endDistance)
}

/**
 * The alarms' dots on the ring. They depend only on the times, so they go on the dial before any text, and every
 * text keeps clear of them.
 */
private fun fitAlarmDots(
    data: NightTimesCardData,
    space: DialSpace,
    radius: Float,
    sizes: DialTextSizes,
    angleOf: (Int) -> Float,
    point: (Float, Float) -> Offset,
    barrierAngles: List<Float>,
    nonAlarmMarkerCenters: List<Offset>,
): List<AlarmDot> {
    if (data.timelineAlarms.isEmpty()) return emptyList()
    val minMarkerSpacing = DIAL_ALARM_RADIUS * 2f + 2f
    // Non-alarm markers are ordering barriers: alarms on either side of a prayer or event stay on their side.
    fun gapIndex(angleDegrees: Float): Int = barrierAngles.count { barrier -> barrier < angleDegrees }

    class Candidate(val alarm: NightTimelineAlarm, val angleDegrees: Float, val gapIndex: Int)
    class Draft(candidates: List<Candidate>, val desiredAngleDegrees: Float, val gapIndex: Int) {
        val candidates: List<Candidate> = candidates.sortedBy { it.angleDegrees }
        val alarms: List<NightTimelineAlarm> = candidates.map { it.alarm }.sortedBy { it.minuteOfDay }
    }

    val candidates = data.timelineAlarms.map { alarm ->
        val angle = angleOf(alarm.minuteOfDay)
        Candidate(alarm, angle, gapIndex(angle))
    }
    // Only alarms at the same minute and between the same barriers share a marker.
    val clusters = mutableListOf<MutableList<Candidate>>()
    candidates.sortedBy { it.angleDegrees }.forEach { candidate ->
        val previous = clusters.lastOrNull()
        if (previous != null && previous.first().gapIndex == candidate.gapIndex &&
            previous.any { it.alarm.minuteOfDay == candidate.alarm.minuteOfDay }
        ) {
            previous += candidate
        } else {
            clusters += mutableListOf(candidate)
        }
    }
    if (clusters.size > 1) {
        val first = clusters.first()
        val last = clusters.last()
        if (last.first().gapIndex == first.first().gapIndex &&
            last.any { left -> first.any { right -> left.alarm.minuteOfDay == right.alarm.minuteOfDay } }
        ) {
            last += first
            clusters.removeAt(0)
        }
    }

    val markerMinGap = DIAL_ALARM_RADIUS + MARKER_RADIUS + 2f
    val markerMinAngleGap = markerMinGap / radius * (180f / PI.toFloat())
    val alarmMinAngleGap = minMarkerSpacing / radius * (180f / PI.toFloat())
    fun gapBounds(gapIndex: Int): Pair<Float, Float> {
        val lower = if (gapIndex > 0) barrierAngles[gapIndex - 1] else barrierAngles.first() - 360f
        val upper = if (gapIndex < barrierAngles.size) barrierAngles[gapIndex] else barrierAngles.last() + 360f
        return (lower + markerMinAngleGap) to (upper - markerMinAngleGap)
    }

    fun fitAngles(drafts: List<Draft>): List<Pair<Draft, Float>>? {
        if (drafts.isEmpty()) return emptyList()
        val (minAngle, maxAngle) = gapBounds(drafts.first().gapIndex)
        if (minAngle > maxAngle) return null
        val sorted = drafts.sortedBy { it.desiredAngleDegrees }
        val angles = sorted.map { it.desiredAngleDegrees.coerceIn(minAngle, maxAngle) }.toMutableList()
        for (index in 1 until angles.size) {
            angles[index] = angles[index].coerceAtLeast(angles[index - 1] + alarmMinAngleGap)
        }
        if (angles.last() > maxAngle) {
            angles[angles.lastIndex] = maxAngle
            for (index in angles.lastIndex - 1 downTo 0) {
                angles[index] = angles[index].coerceAtMost(angles[index + 1] - alarmMinAngleGap)
            }
        }
        if (angles.first() < minAngle || angles.last() > maxAngle) return null
        return sorted.zip(angles)
    }

    fun mergeClosest(drafts: List<Draft>): List<Draft> {
        if (drafts.size < 2) return drafts
        val sorted = drafts.sortedBy { it.desiredAngleDegrees }
        val mergeIndex = (0 until sorted.lastIndex).minByOrNull { index ->
            sorted[index + 1].desiredAngleDegrees - sorted[index].desiredAngleDegrees
        } ?: return sorted
        val merged = sorted[mergeIndex].candidates + sorted[mergeIndex + 1].candidates
        val mergedDraft = Draft(merged, merged.map { it.angleDegrees }.average().toFloat(), sorted[mergeIndex].gapIndex)
        return sorted.filterIndexed { index, _ -> index != mergeIndex + 1 }
            .mapIndexed { index, draft -> if (index == mergeIndex) mergedDraft else draft }
    }

    fun layoutGap(drafts: List<Draft>): List<Pair<Draft, Float>> {
        var pending = drafts
        while (pending.size > 1) {
            fitAngles(pending)?.let { return it }
            pending = mergeClosest(pending)
        }
        return fitAngles(pending) ?: pending.map { draft ->
            val (minAngle, maxAngle) = gapBounds(draft.gapIndex)
            // Close prayer markers can leave less room than the preferred padding: keep the group between them.
            draft to if (minAngle <= maxAngle) draft.desiredAngleDegrees.coerceIn(minAngle, maxAngle) else (minAngle + maxAngle) / 2f
        }
    }

    val markers = clusters
        .map { cluster ->
            val sorted = cluster.sortedBy { it.angleDegrees }
            val anchor = sorted[sorted.size / 2]
            Draft(sorted, anchor.angleDegrees, anchor.gapIndex)
        }
        .groupBy { it.gapIndex }
        .toSortedMap()
        .flatMap { (_, drafts) -> layoutGap(drafts) }
        .sortedBy { (draft, _) -> draft.desiredAngleDegrees }
    return markers.map { (draft, visualAngle) ->
        val desired = point(draft.desiredAngleDegrees, radius)
        val time = draft.alarms.first().time
        AlarmDot(
            alarms = draft.alarms,
            angle = visualAngle,
            marker = point(visualAngle, radius),
            time = time,
            size = sizes.alarmTime(time),
            nudged = nonAlarmMarkerCenters.any { hypot(it.x - desired.x, it.y - desired.y) < markerMinGap },
        ).also { dot -> space.addCircle(dot.marker, ALARM_DOT_REACH) }
    }
}

/** An alarm's dot on the ring (one or more alarms at one spot) and the time it shows. */
private class AlarmDot(
    val alarms: List<NightTimelineAlarm>,
    val angle: Float,
    val marker: Offset,
    val time: String,
    val size: DialSize,
    val nudged: Boolean,
)

/** The full clock silhouette and some air, kept clear of text and neighbouring drawings. */
private const val ALARM_DOT_REACH = DIAL_ALARM_RADIUS + 0.5f

/** The alarms' times, once every other text is placed. */
private fun placeAlarmLabels(
    dots: List<AlarmDot>,
    space: DialSpace,
    radius: Float,
    center: Offset,
    sizes: DialTextSizes,
): List<NightTimelineAlarmPlacement> {
    /** A placed time: [alarms] are what tapping it opens (one alarm, or the whole run behind a range). */
    class Label(val box: Rect, val leader: Pair<Offset, Offset>?, val text: String, val alarms: List<NightTimelineAlarm>)
    val labels = arrayOfNulls<Label>(dots.size)

    fun box(center: Offset, size: DialSize) =
        Rect(center.x - size.width / 2f, center.y - size.height / 2f, center.x + size.width / 2f, center.y + size.height / 2f)

    fun keep(index: Int, label: Label) {
        labels[index] = label
        space.addSoft(label.box, padding = 3f)
        label.leader?.let { (from, to) -> space.addSegment(from, to) }
    }

    /** Lines that cross no text, dot or line already placed, none of [items] but their own, and not each other. */
    fun linesClear(lines: List<Pair<Offset, Offset>?>, items: List<Rect>): Boolean = lines.indices.all { position ->
        val line = lines[position] ?: return@all true
        space.segmentClear(line.first, line.second) &&
            items.indices.none { other -> other != position && segmentHitsRect(line.first, line.second, items[other]) } &&
            lines.indices.none { other ->
                other != position && lines[other]?.let { segmentsCross(line.first, line.second, it.first, it.second) } == true
            }
    }

    /**
     * Times of alarms whose dots sit close together go one under the other ([stacked], where the ring runs up and
     * down) or side by side (where it runs across), each level with its own dot and pushed apart only as far as the
     * times need, in the dots' order so no line crosses another. [besideEach]: each time the same distance from the
     * ring at its own height, so the list follows the ring's curve; else all in one straight column or row. The
     * nearest free spot wins, outside or inside the ring. False when it fits nowhere.
     */
    fun placeListAs(run: List<Int>, stacked: Boolean, besideEach: Boolean): Boolean {
        fun along(index: Int) = if (stacked) dots[index].marker.y else dots[index].marker.x
        fun across(index: Int) = if (stacked) dots[index].marker.x else dots[index].marker.y
        fun length(index: Int) = if (stacked) dots[index].size.height else dots[index].size.width
        val ordered = run.sortedBy(::along)
        val gap = 3f
        val packed = FloatArray(ordered.size)
        ordered.forEachIndexed { position, index ->
            packed[position] = if (position == 0) {
                along(index)
            } else {
                maxOf(along(index), packed[position - 1] + length(ordered[position - 1]) / 2f + gap + length(index) / 2f)
            }
        }
        // Spread evenly around the dots rather than only downwards.
        val drift = ordered.indices.map { packed[it] - along(ordered[it]) }.average().toFloat()
        val thickness = ordered.maxOf { if (stacked) dots[it].size.width else dots[it].size.height }
        val outwardSign = if (run.map(::across).average() < (if (stacked) center.x else center.y)) -1f else 1f
        // Where the ring itself is at a given height (a given x for a row), on the run's side of the dial.
        fun ringAcross(along: Float): Float {
            val offset = along - (if (stacked) center.y else center.x)
            return (if (stacked) center.x else center.y) + outwardSign * sqrt((radius * radius - offset * offset).coerceAtLeast(0f))
        }
        val outerEdge = if (outwardSign < 0f) run.minOf(::across) else run.maxOf(::across)
        val innerEdge = if (outwardSign < 0f) run.maxOf(::across) else run.minOf(::across)
        val sides = listOf(Triple(RingSide.Outside, outerEdge, outwardSign), Triple(RingSide.Inside, innerEdge, -outwardSign))
        var away = 0f
        while (away <= 90f) {
            for ((side, edge, sign) in sides) {
                for (shift in LIST_SHIFTS) {
                    val items = ordered.mapIndexed { position, index ->
                        val alongCenter = packed[position] - drift + shift
                        val acrossCenter = (if (besideEach) ringAcross(alongCenter) else edge) + sign * (DIAL_ALARM_RADIUS + 4f + thickness / 2f + away)
                        box(if (stacked) Offset(acrossCenter, alongCenter) else Offset(alongCenter, acrossCenter), dots[index].size)
                    }
                    if (items.any { !space.fits(it, side) || !space.clear(it) }) continue
                    val lines = ordered.mapIndexed { position, index -> leaderEnds(dots[index].marker, items[position], DIAL_ALARM_RADIUS) }
                    // A list is for times beside their dots: one that ends up far away gives way to a range.
                    if (lines.any { line -> line != null && hypot(line.second.x - line.first.x, line.second.y - line.first.y) > LIST_MAX_LINE }) continue
                    if (!linesClear(lines, items)) continue
                    ordered.forEachIndexed { position, index ->
                        keep(index, Label(items[position], lines[position], dots[index].time, dots[index].alarms))
                    }
                    return true
                }
            }
            away += 3f
        }
        return false
    }

    /** Beside each dot first, then a straight column or row; the ring's own direction first, then the other. */
    fun placeList(run: List<Int>): Boolean {
        val middle = run.map { dots[it].angle }.average() * PI / 180.0
        val upright = abs(cos(middle)) >= abs(sin(middle))
        return placeListAs(run, upright, besideEach = true) || placeListAs(run, upright, besideEach = false) ||
            placeListAs(run, !upright, besideEach = true) || placeListAs(run, !upright, besideEach = false)
    }

    /**
     * The nearest free spot for a text of [size] joined to [dot], with its line: straight inside, straight outside,
     * then sideways. A spot whose line would cross another text, dot or line is not free. Null when none is.
     */
    fun search(dot: AlarmDot, size: DialSize): Pair<Rect, Pair<Offset, Offset>?>? {
        val radialX = cos(dot.angle * PI / 180.0).toFloat()
        val radialY = sin(dot.angle * PI / 180.0).toFloat()
        val minDistance = ALARM_DOT_REACH + 1f + abs(radialX) * size.width / 2f + abs(radialY) * size.height / 2f
        val inward = atan2((center.y - dot.marker.y).toDouble(), (center.x - dot.marker.x).toDouble())
        var distance = minDistance
        while (distance <= minDistance + ALARM_SEARCH_REACH) {
            for (offset in ALONE_DIRECTIONS) {
                val direction = inward + offset * PI / 180.0
                val labelCenter = Offset(dot.marker.x + distance * cos(direction).toFloat(), dot.marker.y + distance * sin(direction).toFloat())
                val labelBox = box(labelCenter, size)
                if (!space.fits(labelBox, RingSide.Either) || !space.clear(labelBox)) continue
                // The line stops at the time's edge, never inside its digits.
                val leader = leaderEnds(dot.marker, labelBox, DIAL_ALARM_RADIUS)
                if (leader != null && !space.segmentClear(leader.first, leader.second, ignoring = labelBox)) continue
                return labelBox to leader
            }
            distance += 4f
        }
        return null
    }

    /**
     * No room for every time of a run: one label with its first and last times, which opens the run's list. Joined
     * to the middle dot, or to the one nearest it that has room.
     */
    fun placeRange(run: List<Int>): Boolean {
        val text = "${dots[run.first()].time}–${dots[run.last()].time}"
        val size = sizes.alarmTime(text)
        val middle = run.size / 2
        for (anchor in run.indices.sortedBy { abs(it - middle) }.map { run[it] }) {
            val (labelBox, leader) = search(dots[anchor], size) ?: continue
            keep(anchor, Label(labelBox, leader, text, run.flatMap { dots[it].alarms }))
            return true
        }
        return false
    }

    /** A time is never drawn over anything: with no free spot it is left out, and its dot still opens the alarm. */
    fun placeAlone(index: Int) {
        val dot = dots[index]
        val (labelBox, leader) = search(dot, dot.size) ?: return
        keep(index, Label(labelBox, leader, dot.time, dot.alarms))
    }

    // Runs of dots closer than a line of text apart: each time beside its dot when they fit, else one range.
    val runs = mutableListOf<MutableList<Int>>()
    dots.indices.forEach { index ->
        val last = runs.lastOrNull()?.last()
        if (last != null && hypot(dots[index].marker.x - dots[last].marker.x, dots[index].marker.y - dots[last].marker.y) <= ALARM_RUN_GAP) {
            runs.last() += index
        } else {
            runs += mutableListOf(index)
        }
    }
    // The longest runs are the hardest to fit: they choose first.
    runs.sortedByDescending { it.size }.forEach { run ->
        when {
            run.size == 1 -> placeAlone(run.single())
            placeList(run) || placeRange(run) -> Unit
            else -> run.forEach(::placeAlone)
        }
    }

    return dots.mapIndexed { index, dot ->
        val label = labels[index]
        NightTimelineAlarmPlacement(
            id = dot.alarms.joinToString("|") { it.id },
            alarms = dot.alarms,
            iconCenterX = dot.marker.x,
            iconCenterY = dot.marker.y,
            nearNonAlarmMarker = dot.nudged,
            labelCenterX = label?.box?.center?.x ?: dot.marker.x,
            labelCenterY = label?.box?.center?.y ?: dot.marker.y,
            labelX = label?.box?.left ?: dot.marker.x,
            labelY = label?.box?.top ?: dot.marker.y,
            labelWidth = label?.box?.width ?: 0f,
            labelHeight = label?.box?.height ?: 0f,
            time = label?.text ?: dot.time,
            leader = label?.leader,
            showsLabel = label != null,
            labelAlarms = label?.alarms ?: dot.alarms,
        )
    }
}

/** Alarm dots this close (dp) share one column of times. */
private const val ALARM_RUN_GAP = 30f

private val ALONE_DIRECTIONS = listOf(0f, 180f, 20f, -20f, 160f, -160f, 40f, -40f, 140f, -140f, 60f, -60f, 120f, -120f, 90f, -90f)

/** How far (dp) past its dot an alarm's time may go: a line across the whole dial says less than no time at all. */
private const val ALARM_SEARCH_REACH = 110f

/** The longest line (dp) from a dot to its time in a list; further than this, the run shows one range instead. */
private const val LIST_MAX_LINE = 34f

/** How far (dp) a column of times may slide along the ring to find room. */
private val LIST_SHIFTS = listOf(0f) + (1..18).flatMap { step -> listOf(step * 4f, -step * 4f) }

internal enum class RingSide { Outside, Inside, Either }

/** Everything already on the dial that a new text or drawing must keep clear of (dp). */
internal class DialSpace(
    private val width: Float,
    private val height: Float,
    private val centerX: Float,
    private val centerY: Float,
    private val radius: Float,
) {
    private val hard = mutableListOf<Rect>()
    private val soft = mutableListOf<Rect>()
    private val textBounds = mutableListOf<Rect>()
    val lowestTextEdge: Float get() = textBounds.maxOfOrNull { it.bottom } ?: 0f
    private val circles = mutableListOf<Pair<Offset, Float>>()
    private val segments = mutableListOf<Pair<Offset, Offset>>()
    private val skyEdges = mutableListOf<Pair<Offset, Offset>>()

    /** A line where the sky's colour changes: texts and drawings keep off it, lines may cross it. */
    fun addSkyEdge(from: Offset, to: Offset) {
        skyEdges += from to to
    }

    /** A placed text or word. */
    fun addHard(rect: Rect, padding: Float = 2f) {
        hard += rect.inflate(padding)
        textBounds += rect
    }

    /** A placed alarm time: the alarm search may fall back onto one, never onto a hard obstacle. */
    fun addSoft(rect: Rect, padding: Float) {
        soft += rect.inflate(padding)
        textBounds += rect
    }

    fun addCircle(center: Offset, radius: Float) {
        circles += center to radius
    }

    fun addSegment(from: Offset, to: Offset) {
        segments += from to to
    }

    /** Inside the panel and on the asked side of the ring, not touching it. */
    fun fits(box: Rect, side: RingSide, margin: Float = 3f): Boolean {
        if (box.left < margin || box.top < margin || box.right > width - margin || box.bottom > height - margin) return false
        val nearest = hypot(centerX.coerceIn(box.left, box.right) - centerX, centerY.coerceIn(box.top, box.bottom) - centerY)
        val farthest = maxOf(
            hypot(box.left - centerX, box.top - centerY),
            hypot(box.right - centerX, box.top - centerY),
            hypot(box.left - centerX, box.bottom - centerY),
            hypot(box.right - centerX, box.bottom - centerY),
        )
        val outside = nearest >= radius + RING_CLEAR_OUTSIDE
        val inside = farthest <= radius - RING_CLEAR_INSIDE
        return when (side) {
            RingSide.Outside -> outside
            RingSide.Inside -> inside
            RingSide.Either -> outside || inside
        }
    }

    fun clearOfHard(box: Rect): Boolean =
        hard.none { it.overlaps(box) } && circles.none { (center, r) -> circleHitsRect(center, r, box) }

    fun clearOfSoft(box: Rect): Boolean =
        soft.none { it.overlaps(box) } &&
            segments.none { (from, to) -> segmentHitsRect(from, to, box) } &&
            skyEdges.none { (from, to) -> segmentHitsRect(from, to, box) }

    fun clear(box: Rect): Boolean = clearOfHard(box) && clearOfSoft(box)

    /** A line that crosses no text (but [ignoring], its own), no dot (but the one it starts from) and no other line. */
    fun segmentClear(from: Offset, to: Offset, ignoring: Rect? = null): Boolean =
        hard.none { it != ignoring && segmentHitsRect(from, to, it) } &&
            soft.none { it != ignoring && segmentHitsRect(from, to, it) } &&
            circles.none { (center, r) -> hypot(from.x - center.x, from.y - center.y) > r + 1f && distanceToSegment(center, from, to) < r } &&
            segments.none { (p, q) -> segmentsCross(from, to, p, q) }

    /**
     * The nearest free box of [size] around [start]: [start] itself, else spots at growing distances, first in
     * [directionDegrees] and then turning away from it. Null when nothing within [maxShift] is free.
     */
    fun place(
        start: Offset,
        size: DialSize,
        side: RingSide,
        directionDegrees: Float,
        maxShift: Float = 96f,
        accept: (Rect) -> Boolean = { true },
    ): Rect? {
        val initial = Rect(start.x - size.width / 2f, start.y - size.height / 2f, start.x + size.width / 2f, start.y + size.height / 2f)
        if (fits(initial, side) && clear(initial) && accept(initial)) return initial
        // Reuse the directions at each distance. A crowded label may need dozens of passes.
        val directions = FloatArray(FAN.size * 2)
        for (i in FAN.indices) {
            val radians = (directionDegrees + FAN[i]) * PI / 180.0
            directions[2 * i] = cos(radians).toFloat()
            directions[2 * i + 1] = sin(radians).toFloat()
        }
        var distance = 2f
        while (distance <= maxShift) {
            for (i in FAN.indices) {
                val x = start.x + distance * directions[2 * i]
                val y = start.y + distance * directions[2 * i + 1]
                val box = Rect(x - size.width / 2f, y - size.height / 2f, x + size.width / 2f, y + size.height / 2f)
                if (fits(box, side) && clear(box) && accept(box)) return box
            }
            distance += 2f
        }
        return null
    }

    fun textClearance(center: Offset): Float =
        textBounds.minOfOrNull { distanceToRect(center, it) } ?: Float.POSITIVE_INFINITY

    private companion object {
        val FAN = floatArrayOf(
            0f, 30f, -30f, 60f, -60f, 90f, -90f, 120f, -120f, 150f, -150f, 180f,
            15f, -15f, 45f, -45f, 75f, -75f, 105f, -105f, 135f, -135f, 165f, -165f,
        )
    }
}

private fun dialAngleAt(spot: Offset, center: Offset, sunriseAngle: Float): Float {
    var angle = atan2(spot.y - center.y, spot.x - center.x) * 180f / PI.toFloat()
    while (angle < sunriseAngle) angle += 360f
    return angle
}

private fun circleHitsRect(center: Offset, radius: Float, rect: Rect): Boolean =
    distanceToRect(center, rect) < radius

private fun distanceToRect(center: Offset, rect: Rect): Float {
    val nearestX = center.x.coerceIn(rect.left, rect.right)
    val nearestY = center.y.coerceIn(rect.top, rect.bottom)
    return hypot(nearestX - center.x, nearestY - center.y)
}

private fun distanceToSegment(point: Offset, from: Offset, to: Offset): Float {
    val dx = to.x - from.x
    val dy = to.y - from.y
    val lengthSquared = dx * dx + dy * dy
    val t = if (lengthSquared == 0f) 0f else (((point.x - from.x) * dx + (point.y - from.y) * dy) / lengthSquared).coerceIn(0f, 1f)
    return hypot(from.x + t * dx - point.x, from.y + t * dy - point.y)
}

private fun segmentHitsRect(from: Offset, to: Offset, rect: Rect): Boolean {
    if (rect.contains(from) || rect.contains(to)) return true
    val corners = listOf(
        Offset(rect.left, rect.top),
        Offset(rect.right, rect.top),
        Offset(rect.right, rect.bottom),
        Offset(rect.left, rect.bottom),
    )
    return (0 until 4).any { index -> segmentsCross(from, to, corners[index], corners[(index + 1) % 4]) }
}

private fun segmentsCross(a: Offset, b: Offset, c: Offset, d: Offset): Boolean {
    fun cross(o: Offset, p: Offset, q: Offset) = (p.x - o.x) * (q.y - o.y) - (p.y - o.y) * (q.x - o.x)
    val d1 = cross(c, d, a)
    val d2 = cross(c, d, b)
    val d3 = cross(a, b, c)
    val d4 = cross(a, b, d)
    return ((d1 > 0f && d2 < 0f) || (d1 < 0f && d2 > 0f)) && ((d3 > 0f && d4 < 0f) || (d3 < 0f && d4 > 0f))
}

private fun normalizedMinuteOfDay(minuteOfDay: Int): Int =
    ((minuteOfDay % (24 * 60)) + (24 * 60)) % (24 * 60)

internal fun minutesBetweenInDay(startMinuteOfDay: Int, endMinuteOfDay: Int): Int {
    val totalMinutes = 24 * 60
    return (normalizedMinuteOfDay(endMinuteOfDay) - normalizedMinuteOfDay(startMinuteOfDay) + totalMinutes) % totalMinutes
}
