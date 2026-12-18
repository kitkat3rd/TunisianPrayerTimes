package com.tunisianprayertimes.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tunisianprayertimes.MathDifficulty
import com.tunisianprayertimes.Prayer
import com.tunisianprayertimes.PrayerWakeConfig
import com.tunisianprayertimes.R
import com.tunisianprayertimes.WakeMainAlarmMode
import com.tunisianprayertimes.WakeRepeatMode
import com.tunisianprayertimes.formatArabicByDuration
import com.tunisianprayertimes.hasPendingWakeOccurrenceSkip
import com.tunisianprayertimes.isRepeatingWakeAlarm
import com.tunisianprayertimes.ui.theme.Gold
import com.tunisianprayertimes.ui.theme.GoldLight
import com.tunisianprayertimes.ui.theme.SilenceRed
import com.tunisianprayertimes.ui.theme.TextMuted
import com.tunisianprayertimes.wake.hasFutureWakeTriggers

@Composable
internal fun WakeAlarmRow(
    alarmName: String,
    wakeConfig: PrayerWakeConfig,
    // The occurrence on show, the same as the hero's: the one in progress, else the next one.
    alarmNow: WakeAlarmNow?,
    nowMillis: Long,
    onClick: () -> Unit,
    onEnabledChange: (Boolean) -> Unit,
    onDeleteRequest: () -> Unit,
    onSkipNext: () -> Unit,
) {
    val enabled = wakeConfig.enabled
    val isRunning = alarmNow?.inProgress == true
    // The ring still to come (late or ahead); null once every ring of an occurrence in progress has gone.
    val nextAlarmMillis = alarmNow?.nextRing?.atMillis
    // The ring lit in gold, as in the hero: the one going now, else the one coming.
    val highlightedRingAtMillis = alarmNow?.highlightedRing?.atMillis
    val mainAlarmMillis = alarmNow?.occurrenceAtMillis
    val isRepeatingAlarm = wakeConfig.isRepeatingWakeAlarm()
    val isSkipPending = wakeConfig.hasPendingWakeOccurrenceSkip(nowMillis)
    val showSkipNextAction = isRunning ||
        (isRepeatingAlarm && (isSkipPending || (enabled && nextAlarmMillis != null)))
    // A pending skip is undone first, so a stopped alarm offers undo for the rest of its occurrence.
    val skipActionDescription = stringResource(
        when {
            isSkipPending -> R.string.wake_alarm_undo_skip_next
            isRunning -> R.string.wake_alarm_stop
            else -> R.string.wake_alarm_skip_next
        },
    )
    val deleteActionDescription = stringResource(R.string.wake_alarm_delete_action)
    val context = LocalContext.current
    // The card names the alarm by its own time; the ring coming next, maybe an extra, is a detail below it.
    val alarmTimeMillis = mainAlarmMillis
    // What the alarm follows: its days for a fixed time, its rule for a prayer or a timer.
    val isTimer = wakeConfig.mainAlarm.mode == WakeMainAlarmMode.FROM_NOW
    val scheduleText = wakeSummaryText(wakeConfig)
    @Composable
    fun relativeDay(millis: Long): String = when (wakeHeroRelativeDay(millis, nowMillis)) {
        WakeHeroRelativeDay.TODAY -> stringResource(R.string.date_today)
        WakeHeroRelativeDay.TOMORROW -> stringResource(R.string.next_prayer_countdown_tomorrow)
        WakeHeroRelativeDay.LATER -> formatWakeAlarmDate(millis)
    }
    // A state the user must notice replaces the plain "next" note.
    val skippedOccurrenceAtMillis = wakeConfig.skipNextOccurrenceAtMillis.takeIf { isSkipPending }
    // Once the last ring is stopped, what is left of the occurrence is its awake check.
    val awakeCheckAtMillis = alarmNow?.takeIf { now -> now.focus == WakeAlarmFocus.AWAKE_CHECK }?.awakeCheckAtMillis
    val statusText = when {
        !enabled -> stringResource(R.string.wake_alarm_row_off)
        alarmNow?.awakeCheckRunning == true -> stringResource(R.string.wake_alarm_row_awake_check_running)
        awakeCheckAtMillis != null ->
            stringResource(R.string.wake_alarm_row_awake_check_at, formatPhoneClock(awakeCheckAtMillis))
        isRunning -> stringResource(R.string.wake_alarm_row_in_progress)
        skippedOccurrenceAtMillis != null ->
            stringResource(R.string.wake_alarm_row_skipped, relativeDay(skippedOccurrenceAtMillis))
        else -> null
    }
    val nextDayText = nextAlarmMillis?.takeIf { statusText == null }?.let { millis ->
        if (isTimer) {
            stringResource(
                R.string.wake_editor_hero_countdown,
                formatWakeCountdownDuration(wakeClockCountdownMillis(millis, nowMillis)),
            )
        } else {
            stringResource(R.string.wake_alarm_row_next_at, relativeDay(millis))
        }
    }
    // Every ring of the occurrence on show, in time order, the way the hero's timeline lists them.
    val alarmRingOffsets = wakeAlarmRingOffsets(wakeConfig.subAlarms.map { extra -> extra.signedOffsetMinutes })
    val ringTimes = alarmNow?.let { now ->
        now.occurrenceRingOffsets(alarmRingOffsets, nowMillis)
            .takeIf { offsets -> offsets.size > 1 }
            ?.map { offset -> offset to now.occurrenceAtMillis + offset * 60_000L }
    }
    val featureChips = buildList {
        val playback = wakeConfig.playback
        if (playback.wakeUpCheckEnabled) {
            add(
                when (playback.hardestChallengeDifficulty()) {
                    MathDifficulty.HARD -> context.getString(R.string.wake_alarm_feature_challenge_hard)
                    MathDifficulty.INTERMEDIATE -> context.getString(R.string.wake_alarm_feature_challenge_medium)
                    MathDifficulty.EASY -> context.getString(R.string.wake_alarm_feature_challenge_easy)
                    null -> context.getString(R.string.wake_alarm_feature_wake_check)
                },
            )
        }
        if (playback.awakeCheckEnabled) add(context.getString(R.string.wake_alarm_feature_awake_check))
        if (playback.vibrationOnly) add(context.getString(R.string.wake_alarm_feature_vibration))
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(TestTags.wakeAlarmRow(wakeConfig.id))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(
            width = 1.dp,
            color = AppAccent.copy(alpha = 0.14f)
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // An alarm that is off keeps its details, greyed out.
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .alpha(if (enabled) 1f else 0.5f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (alarmTimeMillis != null) {
                        Text(
                            text = formatPhoneClock(alarmTimeMillis),
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            color = AppStrongAccent,
                            maxLines = 1,
                            style = TextStyle(fontFamily = AppFontFamily, textDirection = TextDirection.Ltr, fontFeatureSettings = "tnum"),
                        )
                    }
                    Text(
                        text = listOfNotNull(scheduleText, nextDayText).joinToString(separator = " • "),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AppStrongAccent,
                        lineHeight = 18.sp,
                    )
                    if (statusText != null) {
                        Text(
                            text = statusText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isRunning && enabled) SilenceRed else AppStrongAccent,
                            lineHeight = 18.sp,
                        )
                    }
                    if (ringTimes != null) {
                        WakeAlarmRingStrip(
                            rings = ringTimes,
                            nextRingAtMillis = highlightedRingAtMillis.takeIf { enabled && !isSkipPending },
                            nowMillis = nowMillis,
                        )
                    }
                    if (featureChips.isNotEmpty()) {
                        FlowRow(
                            modifier = Modifier.padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            featureChips.forEach { chip -> WakeAlarmFeatureChip(text = chip) }
                        }
                    }
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = onEnabledChange,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag(TestTags.wakeAlarmEnabledSwitch(wakeConfig.id))
                        .semantics { contentDescription = alarmName },
                )
            }
            if (enabled && isTimer && wakeConfig.silenceUntilAlarm && wakeConfig.hasFutureWakeTriggers(nowMillis)) {
                WakeTimerSilenceNotice(savedTimer = wakeConfig)
            }
            HorizontalDivider(color = AppAccent.copy(alpha = 0.1f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (showSkipNextAction) {
                        TextButton(
                            onClick = onSkipNext,
                            colors = ButtonDefaults.textButtonColors(contentColor = AppStrongAccent),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag(TestTags.wakeAlarmSkipNextButton(wakeConfig.id))
                                .semantics { contentDescription = skipActionDescription },
                        ) {
                            Text(
                                text = stringResource(
                                    when {
                                        isSkipPending -> R.string.wake_alarm_undo_skip_next_short
                                        isRunning -> R.string.wake_alarm_stop_short
                                        else -> R.string.wake_alarm_skip_next_short
                                    },
                                ),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
                TextButton(
                    onClick = onDeleteRequest,
                    colors = ButtonDefaults.textButtonColors(contentColor = SilenceRed),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag(TestTags.wakeAlarmDeleteButton(wakeConfig.id))
                        .semantics { contentDescription = deleteActionDescription },
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_delete),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(text = deleteActionDescription, fontSize = 13.sp)
                }
            }
        }
    }
}

/**
 * The rings of one occurrence as times, e.g. 04:50 • 04:55 • 05:00: the main alarm in bold, the ring
 * coming next in gold, the other extras muted.
 */
@Composable
private fun WakeAlarmRingStrip(rings: List<Pair<Int, Long>>, nextRingAtMillis: Long?, nowMillis: Long) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        rings.forEachIndexed { index, (offset, atMillis) ->
            if (index > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterVertically)
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(TextMuted.copy(alpha = 0.45f)),
                )
            }
            val isMain = offset == 0
            val isNext = atMillis == nextRingAtMillis
            val isPast = atMillis < nowMillis && !isNext
            Text(
                modifier = Modifier.alpha(if (isPast) 0.4f else 1f),
                text = formatPhoneClock(atMillis),
                fontSize = 14.sp,
                fontWeight = if (isMain || isNext) FontWeight.Bold else FontWeight.Medium,
                color = when {
                    isNext -> Gold
                    isMain -> AppStrongAccent
                    else -> TextMuted
                },
                style = TextStyle(fontFamily = AppFontFamily, textDirection = TextDirection.Ltr, fontFeatureSettings = "tnum"),
            )
        }
    }
}

@Composable
internal fun wakeSummaryText(wakeConfig: PrayerWakeConfig): String {
    if (wakeConfig.mainAlarm.mode == WakeMainAlarmMode.FROM_NOW) {
        return stringResource(R.string.wake_editor_mode_from_now)
    }
    val schedule = if (wakeConfig.repeatMode == WakeRepeatMode.ONCE) {
        stringResource(R.string.wake_schedule_once)
    } else {
        formatWakeScheduleDaysSummary(LocalContext.current, wakeConfig.scheduledDays)
    }
    if (wakeConfig.mainAlarm.mode == WakeMainAlarmMode.FIXED_TIME) return schedule

    val prayerName = wakeAlarmPrayerName(wakeConfig.prayer)
    val offset = wakeConfig.mainAlarm.prayerOffset
    val prayerRule = when {
        offset.minutes == 0 -> stringResource(R.string.wake_editor_hero_rule_prayer_at, prayerName)
        else -> stringResource(
            if (offset.minutes < 0) R.string.wake_summary_relative_before else R.string.wake_summary_relative_after,
            prayerName,
            formatArabicByDuration(offset.absoluteMinutes),
        )
    }
    return if (wakeConfig.repeatMode != WakeRepeatMode.ONCE && isEveryWakeScheduleDay(wakeConfig.scheduledDays)) {
        prayerRule
    } else {
        stringResource(R.string.wake_summary_with_days, prayerRule, schedule)
    }
}

@Composable
private fun wakeAlarmPrayerName(prayer: Prayer): String = when (prayer) {
    Prayer.FAJR -> stringResource(R.string.prayer_fajr)
    Prayer.DHUHR -> stringResource(R.string.prayer_dhuhr)
    Prayer.ASR -> stringResource(R.string.prayer_asr)
    Prayer.MAGHRIB -> stringResource(R.string.prayer_maghrib)
    Prayer.ISHA -> stringResource(R.string.prayer_isha)
    Prayer.JOMOAA -> stringResource(R.string.prayer_jomoaa)
    Prayer.AID_FITR -> stringResource(R.string.prayer_aid_fitr)
    Prayer.AID_ADHA -> stringResource(R.string.prayer_aid_adha)
}

@Composable
internal fun wakeAlarmDisplayName(wakeConfig: PrayerWakeConfig): String = when (wakeConfig.mainAlarm.mode) {
    WakeMainAlarmMode.FROM_NOW -> stringResource(R.string.wake_editor_mode_from_now)
    WakeMainAlarmMode.FIXED_TIME -> stringResource(R.string.wake_editor_mode_fixed)
    WakeMainAlarmMode.PRAYER_RELATIVE -> wakeAlarmPrayerName(wakeConfig.prayer)
}

@Composable
private fun WakeAlarmFeatureChip(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(GoldLight.copy(alpha = 0.26f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Text(
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = AppStrongAccent,
            text = text,
        )
    }
}
