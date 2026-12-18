package com.tunisianprayertimes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tunisianprayertimes.PrayerWakeConfig
import com.tunisianprayertimes.R
import com.tunisianprayertimes.ui.theme.Gold

private val MainHeroCardHeight = 148.dp

@Composable
internal fun WakeNextAlarmPanel(
    wakeConfig: PrayerWakeConfig,
    alarmNow: WakeAlarmNow,
    nowMillis: Long,
) {
    // The rings of the occurrence on show, as it really had them if the alarm was edited meanwhile.
    val ringOffsets = alarmNow.occurrenceRingOffsets(
        wakeAlarmRingOffsets(wakeConfig.subAlarms.map { extra -> extra.signedOffsetMinutes }),
        nowMillis,
    )
    // The hero leads with what comes next: the ring going now, a ring still to come (late or ahead), or the awake
    // check once the last ring is stopped.
    val focus = alarmNow.focus
    val shownRing = alarmNow.highlightedRing
    // The check is set only once the last ring is stopped; while a ring is still to come or going, an alarm with the
    // check on shows it planned after its rings.
    val awakeCheck = alarmNow.awakeCheckAtMillis?.let { atMillis ->
        WakeTimelineAwakeCheck(
            atMillis = atMillis,
            fromMillis = alarmNow.awakeCheckFromMillis,
            running = alarmNow.awakeCheckRunning,
            isNext = focus == WakeAlarmFocus.AWAKE_CHECK,
        )
    } ?: wakeConfig.playback
        .takeIf { playback -> playback.awakeCheckEnabled && shownRing != null }
        ?.let { playback ->
            plannedWakeTimelineAwakeCheck(
                offsets = ringOffsets,
                occurrenceAtMillis = alarmNow.occurrenceAtMillis,
                delayMinutes = playback.awakeCheckDelayMinutes,
                nowMillis = nowMillis,
            )
        }
    // An alarm with extras or the awake check shows every step of the occurrence on show; its rule stays in the row
    // below. Only a lone ring keeps the rule here.
    val showsTimeline = ringOffsets.size > 1 || awakeCheck != null
    val summaryText = if (showsTimeline) null else wakeSummaryText(wakeConfig)
    val shownAtMillis = when (focus) {
        WakeAlarmFocus.AWAKE_CHECK -> alarmNow.awakeCheckAtMillis ?: alarmNow.occurrenceAtMillis
        else -> shownRing?.atMillis ?: alarmNow.occurrenceAtMillis
    }
    val shownDate = calendarLocalDate(shownAtMillis)
    val calendar = rememberTunisianHijriCalendar()
    val hijriDate = remember(shownDate, calendar) { hijriDateLabel(calendar.date(shownDate)) }
    LoadOfficialCalendarYear(algorithmicHijriYear(shownDate))
    val shownIsExtra = focus != WakeAlarmFocus.AWAKE_CHECK && shownRing?.isExtra == true
    val titleRes = when (focus) {
        WakeAlarmFocus.RING ->
            if (shownIsExtra) R.string.wake_editor_hero_extra_title else R.string.wake_alarm_next_title
        WakeAlarmFocus.AWAKE_CHECK -> R.string.wake_alarm_hero_awake_check_title
        WakeAlarmFocus.RINGING ->
            if (alarmNow.ringWaiting) R.string.wake_alarm_hero_waiting_title else R.string.wake_alarm_hero_ringing_title
    }
    // The bell tells an extra alert from the alarm itself, the sun the awake check.
    val iconRes = when {
        focus == WakeAlarmFocus.AWAKE_CHECK -> R.drawable.ic_adhkar_sun
        shownIsExtra -> R.drawable.ic_adhkar_bell
        else -> R.drawable.ic_tab_alarms
    }
    // Counts to what comes next, in the minutes the clock shows; the title already says a ring is going. Android
    // can deliver a ring or start the check a little after its time.
    val countdown = formatWakeCountdownDuration(wakeClockCountdownMillis(shownAtMillis, nowMillis))
    val countdownText = when {
        focus == WakeAlarmFocus.RINGING || shownRing == null && focus == WakeAlarmFocus.RING -> null
        alarmNow.awakeCheckRunning -> stringResource(R.string.wake_alarm_row_in_progress)
        focus == WakeAlarmFocus.AWAKE_CHECK && shownAtMillis <= nowMillis ->
            stringResource(R.string.wake_alarm_hero_awake_check_due)
        focus == WakeAlarmFocus.AWAKE_CHECK -> stringResource(R.string.wake_alarm_hero_awake_check_countdown, countdown)
        shownAtMillis <= nowMillis -> stringResource(R.string.wake_alarm_hero_ring_due)
        else -> stringResource(R.string.wake_editor_hero_countdown, countdown)
    }
    HeroCardSurface(modifier = Modifier.heightIn(min = MainHeroCardHeight)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 17.dp, vertical = 13.dp)
                .heightIn(min = 122.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            WakeNextAlarmDetails(
                titleRes = titleRes,
                iconRes = iconRes,
                timeText = formatPhoneClock(shownAtMillis),
                gregorianDateText = formatWakeAlarmDate(shownAtMillis),
                hijriDateText = hijriDate,
                summaryText = summaryText,
            )
            if (countdownText != null) {
                WakeNextAlarmCountdown(text = countdownText, color = Gold)
            }
            if (showsTimeline) {
                WakeNextAlarmTimeline(
                    stops = wakeTimelineStops(
                        offsets = ringOffsets,
                        occurrenceAtMillis = alarmNow.occurrenceAtMillis,
                        highlightedAtMillis = shownRing?.atMillis,
                        highlightedOngoing = focus == WakeAlarmFocus.RINGING && !alarmNow.ringWaiting,
                        awakeCheck = awakeCheck,
                    ),
                    nowMillis = nowMillis,
                    formatTime = ::formatPhoneClock,
                )
            }
        }
    }
}

/** The hero when alarms exist but all are off: it says so, in the same scene as the next-alarm hero. */
@Composable
internal fun WakeNoEnabledAlarmPanel() {
    HeroCardSurface(modifier = Modifier.heightIn(min = MainHeroCardHeight)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 17.dp, vertical = 13.dp)
                .heightIn(min = 122.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            HeroIconRing(iconRes = R.drawable.ic_tab_alarms)
            Text(
                text = stringResource(R.string.wake_alarm_hero_none_title),
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
        }
    }
}

/**
 * How long until the next ring, as one gold line under the date. Like the time row above, the icon sits
 * in the bell's column and the text lines up with the title and the date.
 */
@Composable
private fun WakeNextAlarmCountdown(text: String, color: Color, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(modifier = Modifier.width(34.dp), contentAlignment = Alignment.Center) {
            Icon(
                painter = painterResource(R.drawable.ic_adhkar_clock),
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(15.dp),
            )
        }
        Text(
            text = text,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = color,
        )
    }
}

@Composable
internal fun WakeNextAlarmDetails(
    titleRes: Int,
    iconRes: Int,
    timeText: String,
    gregorianDateText: String,
    hijriDateText: String,
    summaryText: String?,
) {
    val largeText = LocalDensity.current.fontScale > 1.3f
    val alarmIconSize = 34.dp
    val alarmTextInset = alarmIconSize + 8.dp
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = stringResource(titleRes),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White.copy(alpha = 0.78f),
            modifier = Modifier.padding(start = alarmTextInset),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            HeroIconRing(iconRes = iconRes)
            Text(
                text = timeText,
                fontSize = 29.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                softWrap = false,
                autoSize = if (largeText) null else TextAutoSize.StepBased(maxFontSize = 29.sp),
                style = TextStyle(fontFamily = AppFontFamily, textDirection = TextDirection.Ltr, fontFeatureSettings = "tnum"),
            )
        }
        Column(modifier = Modifier.padding(start = alarmTextInset)) {
            Text(
                text = hijriDateText,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White.copy(alpha = 0.9f),
            )
            Text(
                text = gregorianDateText,
                fontSize = 14.sp,
                color = Color.White.copy(alpha = 0.9f),
            )
        }
        if (summaryText != null) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.91f))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = summaryText,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AppStrongAccent,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Icon(
                    painter = painterResource(R.drawable.ic_adhkar_bell),
                    contentDescription = null,
                    tint = Gold,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}
