package com.tunisianprayertimes.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tunisianprayertimes.Prayer
import com.tunisianprayertimes.R
import com.tunisianprayertimes.ui.theme.Divider
import com.tunisianprayertimes.ui.theme.Gold
import com.tunisianprayertimes.ui.theme.GoldLight
import com.tunisianprayertimes.ui.theme.TextMuted
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot

internal data class NightThirdSegment(
    val startTime: String,
    val endTime: String,
    val startMinuteOfDay: Int,
    val endMinuteOfDay: Int,
)

internal data class NightTimelineAlarm(
    val id: String,
    val wakeAlarmId: String,
    val title: String,
    val time: String,
    val minuteOfDay: Int,
    val isSubAlarm: Boolean,
)

internal data class NightTimelinePrayer(
    val prayer: Prayer,
    val title: String,
    val time: String,
    /** Counted from the selected day's midnight, so past 1440 for an Isha after midnight. */
    val minuteOfDay: Int,
)

internal data class NightTimesCardData(
    val sunriseTime: String,
    val sunriseMinuteOfDay: Int,
    val currentMinuteOfDay: Int,
    val showCurrentTime: Boolean,
    /** The night shown, from its Maghrib to its Fajr, in thirds. */
    val thirds: List<NightThirdSegment>,
    val timelinePrayers: List<NightTimelinePrayer>,
    val timelineAlarms: List<NightTimelineAlarm>,
    /** The day shown, written at the top of the dial on another day than today. */
    val selectedDateLabel: String,
    val sunAltitudeDeg: Double?,
)

@Composable
internal fun PrayerDayOverviewCard(
    data: NightTimesCardData,
    onEditWakeAlarm: (String) -> Unit,
) {
    var selectedAlarmCluster by remember(data.selectedDateLabel) { mutableStateOf<List<NightTimelineAlarm>?>(null) }

    selectedAlarmCluster?.let { alarms ->
        TimelineAlarmClusterSheet(
            alarms = alarms,
            onDismiss = { selectedAlarmCluster = null },
            onEditAlarm = { alarmId ->
                selectedAlarmCluster = null
                onEditWakeAlarm(alarmId)
            },
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Card(
            modifier = Modifier
                .widthIn(max = 430.dp)
                .fillMaxWidth()
                .testTag("prayer_day_overview"),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            border = BorderStroke(1.dp, Gold.copy(alpha = 0.18f)),
        ) {
            Column(modifier = Modifier.padding(8.dp)) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    val dialTextSizes = rememberDialTextSizes()
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val panelWidth = maxWidth.value
                        // The layout ignores what changes every few seconds (the time, the sun's altitude), so it is
                        // worked out again only when the day, the place, the alarms or the text size change.
                        val layoutData = remember(data) {
                            data.copy(currentMinuteOfDay = 0, sunAltitudeDeg = data.sunAltitudeDeg?.let { 0.0 })
                        }
                        val layout = remember(layoutData, panelWidth, dialTextSizes) {
                            layoutDayDial(layoutData, panelWidth, dialTextSizes)
                        }
                        DayDialContents(
                            layout = layout,
                            data = data,
                            onEditWakeAlarm = onEditWakeAlarm,
                            onSelectCluster = { selectedAlarmCluster = it },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayDialContents(
    layout: DayDialLayout,
    data: NightTimesCardData,
    onEditWakeAlarm: (String) -> Unit,
    onSelectCluster: (List<NightTimelineAlarm>) -> Unit,
) {
    val panelWidth = layout.panelWidth
    // The panel is as tall as the layout needs: taller at a large text size.
    val panelHeight = layout.panelHeight
    // TalkBack reads the dial, and the list under it, in the day's order: from Fajr round to the last
    // third of the night.
    val fajrMinute = data.timelinePrayers.firstOrNull { it.prayer == Prayer.FAJR }?.minuteOfDay ?: data.thirds[2].endMinuteOfDay
    fun readOrder(minuteOfDay: Int): Float = minutesBetweenInDay(fajrMinute, minuteOfDay).toFloat()
    Column(modifier = Modifier.fillMaxWidth().semantics { isTraversalGroup = true }) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(panelHeight.dp)
                .clip(RoundedCornerShape(22.dp))
                .border(BorderStroke(1.dp, Divider), RoundedCornerShape(22.dp)),
        ) {
            DayDialArtwork(
                layout = layout,
                currentMinute = data.currentMinuteOfDay.takeIf { data.showCurrentTime },
                sunRays = data.showDialSunRays(),
                lighting = data.dialLighting(),
            )
            val timelineAlarmPlacements = layout.alarms
            val readByLabel = timelineAlarmPlacements.filter { it.showsLabel }.flatMap { it.labelAlarms }.map { it.id }.toSet()

            timelineAlarmPlacements.forEach { placement ->
                key(placement.id) {
                    val accessibilityDescription = timelineAlarmAccessibilityDescription(placement.alarms)
                    val actionLabel = timelineAlarmActionLabel(placement.alarms)
                    // Transparent hit target over the alarm clock (the clock itself is drawn in the
                    // Canvas below the non-alarm markers). Single → edit directly; cluster → sheet.
                    // A dot whose time is written next to it is read once, with that time.
                    // Its target is as large as it can be without reaching a neighbouring alarm dot's, so a
                    // tap between two dots never opens the wrong alarm.
                    val nearestDot = timelineAlarmPlacements.filter { it !== placement }
                        .minOfOrNull { other -> hypot(other.iconCenterX - placement.iconCenterX, other.iconCenterY - placement.iconCenterY) }
                    val touchSize = (nearestDot ?: 30f).coerceIn(12f, 30f)
                    val readByItsTime = placement.alarms.all { it.id in readByLabel }
                    Box(
                        modifier = Modifier
                            .offset(x = (placement.iconCenterX - touchSize / 2f).dp, y = (placement.iconCenterY - touchSize / 2f).dp)
                            .size(touchSize.dp)
                            .testTag("prayer_original_alarm")
                            // Cleared before the click: a dot TalkBack reads through its time is not a second,
                            // unnamed button. A finger still opens it.
                            .then(if (readByItsTime) Modifier.clearAndSetSemantics {} else Modifier)
                            .clip(CircleShape)
                            .clickable(role = Role.Button, onClickLabel = actionLabel) {
                                if (placement.isCluster) {
                                    onSelectCluster(placement.alarms)
                                } else {
                                    onEditWakeAlarm(placement.alarms.first().wakeAlarmId)
                                }
                            }
                            .then(
                                if (readByItsTime) {
                                    Modifier
                                } else {
                                    Modifier.semantics {
                                        contentDescription = accessibilityDescription
                                        traversalIndex = readOrder(placement.alarms.first().minuteOfDay)
                                    }
                                },
                            ),
                    )
                }
            }

            // The line at the top: the sun's altitude now, or, on another day, which day the dial shows.
            val altitude = data.sunAltitudeDeg.takeIf { data.showCurrentTime }
            if (altitude != null) {
                // A real minus sign (U+2212), kept left of the digits by the isolate around it.
                val formattedAngle = String.format(Locale.US, "%.1f°", if (abs(altitude) < 0.05) 0.0 else altitude).replace('-', '−')
                val altitudeDescription = stringResource(R.string.prayer_day_overview_sun_angle_description, "⁦$formattedAngle⁩")
                Text(
                    text = "${stringResource(R.string.prayer_day_overview_sun_angle)}  ⁦$formattedAngle⁩",
                    modifier = Modifier.offset(x = 12.dp, y = 14.dp).width((panelWidth - 24f).dp)
                        .testTag("prayer_day_sun_angle")
                        .semantics {
                            contentDescription = altitudeDescription
                            traversalIndex = -1f
                        },
                    color = DialDayInk,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    style = TextStyle(fontFamily = AppFontFamily, textDirection = TextDirection.Rtl).merge(SunAngleStyle),
                )
            } else {
                Text(
                    text = data.selectedDateLabel,
                    modifier = Modifier.offset(x = 12.dp, y = 14.dp).width((panelWidth - 24f).dp)
                        .testTag("prayer_day_date")
                        .semantics { traversalIndex = -1f },
                    color = DialDayInk,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    style = TextStyle(fontFamily = AppFontFamily, textDirection = TextDirection.Rtl).merge(SunAngleStyle),
                )
            }

            // Each text sits in the box the layout measured and placed for it; one spare dp on each side
            // keeps a rounding step from cutting its last letter.
            fun Modifier.placedAt(box: Rect): Modifier = offset(x = (box.left - 1f).dp, y = box.top.dp).width((box.width + 2f).dp)
            // The period names and the wedge's name only name what the picture shows: TalkBack skips them.
            layout.dayWord?.let { word ->
                Text(
                    text = "النهار",
                    modifier = Modifier.placedAt(word).clearAndSetSemantics {},
                    color = DialDayInk,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    style = LocalTextStyle.current.merge(PeriodNameStyle),
                )
            }
            layout.nightWord?.let { word ->
                Text(
                    text = "الليل",
                    modifier = Modifier.placedAt(word).clearAndSetSemantics {},
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    style = LocalTextStyle.current.merge(PeriodNameStyle),
                )
            }
            layout.twilight?.let { wedgeName ->
                Text(
                    text = DIAL_FAJR_TIME,
                    modifier = Modifier.placedAt(wedgeName).clearAndSetSemantics {},
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    // The wedge brightens towards sunrise: a dark halo keeps the white name readable on it.
                    style = LocalTextStyle.current.merge(TwilightStyle).merge(TextStyle(shadow = NightTextHalo)),
                )
            }
            // Each text takes the colour that reads on the sky it sits on: navy on day, white on night.
            @Composable
            fun horizonTime(label: String, time: String, placed: DialLabel, minuteOfDay: Int) {
                if (placed.inList) return
                DayNightHorizonTime(
                    label = label,
                    time = time,
                    dark = layout.onDaySky(placed.rect.center),
                    modifier = Modifier.placedAt(placed.rect).semantics { traversalIndex = readOrder(minuteOfDay) },
                )
            }
            horizonTime(DIAL_SUNRISE, data.sunriseTime, layout.sunrise, data.sunriseMinuteOfDay)
            val maghrib = data.timelinePrayers.firstOrNull { it.prayer == Prayer.MAGHRIB }
            horizonTime(DIAL_MAGHRIB, maghrib?.time ?: data.thirds[0].startTime, layout.maghrib, maghrib?.minuteOfDay ?: data.thirds[0].startMinuteOfDay)
            val fajr = data.timelinePrayers.firstOrNull { it.prayer == Prayer.FAJR }
            horizonTime(DIAL_FAJR, fajr?.time ?: data.thirds[2].endTime, layout.fajr, fajrMinute)
            horizonTime(DIAL_FINAL_THIRD, data.thirds[2].startTime, layout.finalThird, data.thirds[2].startMinuteOfDay)
            horizonTime(DIAL_SECOND_THIRD, data.thirds[1].startTime, layout.secondThird, data.thirds[1].startMinuteOfDay)
            // A time stands for one dot, or, as a range, for a run of dots too close to show each time.
            timelineAlarmPlacements.filter { it.showsLabel }.forEach { placement ->
                key("label_${placement.id}") {
                    val accessibilityDescription = timelineAlarmAccessibilityDescription(placement.labelAlarms)
                    val actionLabel = timelineAlarmActionLabel(placement.labelAlarms)
                    val labelBox = Rect(placement.labelX, placement.labelY, placement.labelX + placement.labelWidth, placement.labelY + placement.labelHeight)
                    val labelModifier = Modifier
                        .placedAt(labelBox)
                        .then(
                            if (placement.labelAlarms.size > 1) {
                                Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(role = Role.Button, onClickLabel = actionLabel) { onSelectCluster(placement.labelAlarms) }
                            } else {
                                Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(role = Role.Button, onClickLabel = actionLabel) { onEditWakeAlarm(placement.labelAlarms.first().wakeAlarmId) }
                            },
                        )
                        .semantics {
                            contentDescription = accessibilityDescription
                            traversalIndex = readOrder(placement.labelAlarms.first().minuteOfDay)
                        }
                    DayNightHorizonAlarmTime(
                        time = placement.time,
                        onDaySky = layout.onDaySky(labelBox.center),
                        modifier = labelModifier,
                    )
                }
            }
            layout.prayerLabels.filterNot { (_, label) -> label.inList }.forEach { (prayer, label) ->
                key(prayer.prayer.name) {
                    DayNightHorizonPrayerTime(
                        label = prayer.title,
                        time = prayer.time,
                        dark = layout.onDaySky(label.rect.center),
                        modifier = Modifier.placedAt(label.rect).semantics { traversalIndex = readOrder(prayer.minuteOfDay) },
                    )
                }
            }
        }
        // The names the dial had no room for (the largest text sizes): listed under it, in the day's order.
        val maghribPrayer = data.timelinePrayers.firstOrNull { it.prayer == Prayer.MAGHRIB }
        val fajrPrayer = data.timelinePrayers.firstOrNull { it.prayer == Prayer.FAJR }
        val unplaced = buildList {
            if (layout.sunrise.inList) add(DialListEntry(DIAL_SUNRISE, data.sunriseTime, data.sunriseMinuteOfDay))
            if (layout.maghrib.inList) {
                add(DialListEntry(DIAL_MAGHRIB, maghribPrayer?.time ?: data.thirds[0].startTime, maghribPrayer?.minuteOfDay ?: data.thirds[0].startMinuteOfDay))
            }
            if (layout.fajr.inList) add(DialListEntry(DIAL_FAJR, fajrPrayer?.time ?: data.thirds[2].endTime, fajrMinute))
            if (layout.secondThird.inList) add(DialListEntry(DIAL_SECOND_THIRD, data.thirds[1].startTime, data.thirds[1].startMinuteOfDay))
            if (layout.finalThird.inList) add(DialListEntry(DIAL_FINAL_THIRD, data.thirds[2].startTime, data.thirds[2].startMinuteOfDay))
            layout.prayerLabels.filter { (_, label) -> label.inList }.forEach { (prayer, _) ->
                add(DialListEntry(prayer.title, prayer.time, prayer.minuteOfDay))
            }
        }.sortedBy { readOrder(it.minuteOfDay) }
        if (unplaced.isNotEmpty()) {
            DialUnplacedList(unplaced, readOrder = ::readOrder)
        }
    }
}

private val DialDayInk = Color(0xFF133C49)
private val DialPrayerInk = Color(0xFF113B4A)

/** Pass only the visual intensities so altitude updates outside twilight need not repaint the sky. */
@Composable
private fun DayDialArtwork(layout: DayDialLayout, currentMinute: Int?, sunRays: Boolean, lighting: DialLighting) {
    val prayerColor = AppStrongAccent
    val live = remember(layout, currentMinute) { currentMinute?.let(layout::liveSun) }
    val labels = remember(layout) {
        listOf(layout.sunrise, layout.maghrib, layout.fajr, layout.secondThird, layout.finalThird) +
            layout.prayerLabels.map { it.second }
    }
    val leaders = remember(layout) {
        labels.mapNotNull { label ->
            label.leaderFrom?.let { marker ->
                leaderEnds(marker, label.rect)?.let { ends -> ends to layout.onDaySky(label.rect.center) }
            }
        }
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        drawCoastalDial(layout, currentMinute, lighting, labels, live)
        // Lines, clocks and markers share the exact coordinate system used to place the text.
        withTransform({ scale(size.width / layout.panelWidth, size.height / layout.panelHeight, Offset.Zero) }) {
            layout.alarms.forEach { alarm ->
                alarm.leader?.let { (from, to) ->
                    val color = if (layout.onDaySky(Offset(alarm.labelCenterX, alarm.labelCenterY))) {
                        DialPrayerInk.copy(alpha = 0.45f)
                    } else {
                        Color(0xFFFFC247).copy(alpha = if (alarm.nearNonAlarmMarker) 0.72f else 0.46f)
                    }
                    drawLine(color, from, to, strokeWidth = 1.15f)
                }
            }
            leaders.forEach { (ends, day) ->
                val color = if (day) DialDayInk else Color.White
                drawLine(color.copy(alpha = 0.45f), ends.first, ends.second, strokeWidth = 1.1f)
            }
            // The sun covers guide lines, but never a prayer or an alarm.
            live?.let { drawDialCurrentTime(it, sunRays) }
            layout.alarms.forEach { alarm ->
                drawDayDialAlarm(Offset(alarm.iconCenterX, alarm.iconCenterY), 1f, alarm.isCluster, alarm.hasSubAlarm)
            }
            listOf(layout.sunriseAngle, layout.secondThirdAngle, layout.finalThirdAngle, layout.sunsetAngle, layout.fajrAngle)
                .forEach { angle ->
                    val point = layout.point(angle)
                    // Let the sun pass through sunrise without a second dot cutting into its face.
                    val radius = if (angle == layout.sunriseAngle && live != null) {
                        val clearance = (live.center - point).getDistance() - live.radius(sunRays)
                        clearance.coerceIn(0f, 4.1f)
                    } else 4.1f
                    if (radius > 0f) {
                        drawCircle(Color.White.copy(alpha = 0.96f), radius, point)
                        drawCircle(DialPrayerInk, radius * 0.54f, point)
                    }
                }
            layout.prayerAngles.forEach { angle ->
                val point = layout.point(angle)
                drawCircle(Color.White.copy(alpha = 0.96f), 5f, point)
                drawCircle(prayerColor.copy(alpha = 0.94f), 3.45f, point)
                drawCircle(Color(0xFFFFDC86), 1.45f, point)
            }
        }
    }
}

/** A soft dark halo round light text on the night sky, which brightens towards sunrise. */
private val NightTextHalo = Shadow(color = Color(0xFF061D32).copy(alpha = 0.9f), offset = Offset.Zero, blurRadius = 4f)

// The dial's text styles: the texts below are drawn with them and the layout measures them, so the two agree.
private val DialNameStyle = TextStyle(fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold)
private val DialTimeStyle = TextStyle(fontSize = 12.sp, lineHeight = 13.sp, fontWeight = FontWeight.Black)
// Alarm times stay at 10 sp: a run of close alarms then still fits as one time per dot.
private val AlarmTimeStyle = TextStyle(fontSize = 10.sp, lineHeight = 11.sp, fontWeight = FontWeight.Black)
private val TwilightStyle = TextStyle(fontSize = 11.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold)
private val PeriodNameStyle = TextStyle(fontSize = 15.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold)
private val SunAngleStyle = TextStyle(fontSize = 11.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold)

/** The dial's text sizes (dp) at the phone's font and font size. */
@Composable
internal fun rememberDialTextSizes(): DialTextSizes {
    val textMeasurer = rememberTextMeasurer(cacheSize = 32)
    val density = LocalDensity.current
    val baseStyle = LocalTextStyle.current
    val sunAngleLabel = stringResource(R.string.prayer_day_overview_sun_angle)
    return remember(textMeasurer, density, baseStyle, sunAngleLabel) {
        fun line(text: String, style: TextStyle): DialSize {
            val size = textMeasurer.measure(text, style = style, softWrap = false, maxLines = 1, density = density).size
            return with(density) { DialSize(size.width.toDp().value, size.height.toDp().value) }
        }
        fun twoLines(top: DialSize, bottom: DialSize, gap: Float) =
            DialSize(maxOf(top.width, bottom.width), top.height + gap + bottom.height)
        val nameStyle = baseStyle.merge(DialNameStyle)
        val timeStyle = baseStyle.merge(DialTimeStyle)
        val alarmTime = TextStyle(fontFamily = AppFontFamily).merge(AlarmTimeStyle)
        val periodName = baseStyle.merge(PeriodNameStyle)
        DialTextSizes(
            fontScale = density.fontScale,
            horizon = { name, time -> twoLines(line(name, nameStyle), line(time, timeStyle), 1f) },
            prayer = { name, time -> twoLines(line(name, nameStyle), line(time, timeStyle), 0f) },
            alarmTime = { time -> line(time, alarmTime) },
            twilight = line(DIAL_FAJR_TIME, baseStyle.merge(TwilightStyle)),
            dayWord = line("النهار", periodName),
            nightWord = line("الليل", periodName),
            // Measured with its widest value, so it never grows past the space kept for it.
            sunAngle = line("$sunAngleLabel  ⁦−88.8°⁩", TextStyle(fontFamily = AppFontFamily).merge(SunAngleStyle)),
            dateLine = { date -> line(date, TextStyle(fontFamily = AppFontFamily).merge(SunAngleStyle)) },
        )
    }
}

@Composable
private fun timelineAlarmAccessibilityDescription(alarms: List<NightTimelineAlarm>): String {
    val mainAlarm = stringResource(R.string.prayer_day_overview_main_alarm)
    val extraAlarm = stringResource(R.string.prayer_day_overview_extra_alarm)
    val described = alarms.joinToString("؛ ") { alarm ->
        "${if (alarm.isSubAlarm) extraAlarm else mainAlarm}، ${alarm.title}، ${alarm.time}"
    }
    return if (alarms.size > 1) {
        "${stringResource(R.string.prayer_day_overview_alarm_count, alarms.size)}. $described"
    } else described
}

@Composable
private fun timelineAlarmActionLabel(alarms: List<NightTimelineAlarm>): String? =
    if (alarms.size > 1) null else stringResource(
        R.string.prayer_day_overview_edit_named_alarm,
        alarms.first().title,
        alarms.first().time,
    )

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimelineAlarmClusterSheet(
    alarms: List<NightTimelineAlarm>,
    onDismiss: () -> Unit,
    onEditAlarm: (String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sortedAlarms = remember(alarms) { alarms.sortedBy { alarm -> alarm.minuteOfDay } }

    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = pluralStringResource(
                    R.plurals.prayer_day_alarm_cluster_title,
                    sortedAlarms.size,
                    sortedAlarms.size,
                ),
                fontSize = 18.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.Bold,
                color = AppStrongAccent,
            )
            sortedAlarms.forEach { alarm ->
                TimelineAlarmClusterRow(
                    alarm = alarm,
                    onEditAlarm = onEditAlarm,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun TimelineAlarmClusterRow(
    alarm: NightTimelineAlarm,
    onEditAlarm: (String) -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable { onEditAlarm(alarm.wakeAlarmId) }
            .background(if (alarm.isSubAlarm) GoldLight.copy(alpha = 0.12f) else AppAccent.copy(alpha = 0.08f))
            .border(BorderStroke(1.dp, if (alarm.isSubAlarm) Gold.copy(alpha = 0.22f) else AppAccent.copy(alpha = 0.24f)), shape)
            .padding(horizontal = 13.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = alarm.time,
                fontSize = 18.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.Black,
                color = AppStrongAccent,
                maxLines = 1,
            )
            Text(
                text = alarm.title,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Bold,
                color = TextMuted,
                maxLines = 1,
            )
        }
        TextButton(onClick = { onEditAlarm(alarm.wakeAlarmId) }) {
            Text(text = "تعديل")
        }
    }
}

/** A name and time the dial had no free spot for. */
private data class DialListEntry(val label: String, val time: String, val minuteOfDay: Int)

private val DialListNameStyle = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold)
private val DialListTimeStyle = TextStyle(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Black)

/**
 * At the largest text sizes, the names and times the dial had no free spot for: under the dial, each name with its
 * time, in the day's order. TalkBack reads each at its place in the day.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DialUnplacedList(entries: List<DialListEntry>, readOrder: (Int) -> Float) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 2.dp)
                .testTag("prayer_day_unplaced"),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            entries.forEach { entry ->
                Row(
                    // Read as one: its name, then its time.
                    modifier = Modifier.semantics(mergeDescendants = true) { traversalIndex = readOrder(entry.minuteOfDay) },
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(text = entry.label, color = DialDayInk, maxLines = 1, style = LocalTextStyle.current.merge(DialListNameStyle))
                    Text(text = entry.time, color = DialDayInk, maxLines = 1, style = LocalTextStyle.current.merge(DialListTimeStyle))
                }
            }
        }
    }
}

@Composable
private fun DayNightHorizonTime(
    label: String,
    time: String,
    dark: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        // Read as one: its name, then its time.
        modifier = modifier.semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        Text(
            text = label,
            color = if (dark) DialDayInk else Color.White,
            textAlign = TextAlign.Center,
            maxLines = 1,
            style = LocalTextStyle.current.merge(DialNameStyle).merge(TextStyle(shadow = if (dark) null else NightTextHalo)),
        )
        Text(
            text = time,
            color = if (dark) DialDayInk else Color.White,
            textAlign = TextAlign.Center,
            maxLines = 1,
            style = LocalTextStyle.current.merge(DialTimeStyle).merge(TextStyle(shadow = if (dark) null else NightTextHalo)),
        )
    }
}

@Composable
private fun DayNightHorizonAlarmTime(
    time: String,
    onDaySky: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Amber with a dark shadow reads on the night; on the day sky the time is navy, as the prayers there are.
        Text(
            text = time,
            color = if (onDaySky) DialPrayerInk else Color(0xFFFFD479),
            textAlign = TextAlign.Center,
            maxLines = 1,
            style = TextStyle(
                fontFamily = AppFontFamily,
                shadow = if (onDaySky) null else NightTextHalo,
            ).merge(AlarmTimeStyle),
        )
    }
}

@Composable
private fun DayNightHorizonPrayerTime(
    label: String,
    time: String,
    dark: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        // Read as one: its name, then its time.
        modifier = modifier.semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        Text(
            text = label,
            color = if (dark) DialPrayerInk else Color.White.copy(alpha = 0.92f),
            textAlign = TextAlign.Center,
            maxLines = 1,
            style = LocalTextStyle.current.merge(DialNameStyle).merge(TextStyle(shadow = if (dark) null else NightTextHalo)),
        )
        Text(
            text = time,
            modifier = Modifier.offset(y = (-2).dp),
            color = if (dark) DialPrayerInk else Color.White,
            textAlign = TextAlign.Center,
            maxLines = 1,
            style = LocalTextStyle.current.merge(DialTimeStyle).merge(TextStyle(shadow = if (dark) null else NightTextHalo)),
        )
    }
}
