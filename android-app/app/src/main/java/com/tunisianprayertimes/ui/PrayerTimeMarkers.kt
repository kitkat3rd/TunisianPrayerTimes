package com.tunisianprayertimes.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tunisianprayertimes.PrayerTimesRepository
import com.tunisianprayertimes.R
import com.tunisianprayertimes.engine.RuleName
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.abs

/**
 * Shows the date offset and offers an explanation when a calculation rule set the time.
 */
@Composable
internal fun PrayerTimeMarkers(prayerName: String, anchor: PrayerTimelineAnchor) {
    val key = anchor.prayer.name
    PrayerDayMarker(key, prayerDayOffset(anchor.minutes))
    if (anchor.estimated) {
        AppInfoButton(
            title = prayerName,
            text = estimatedExplanation(LocalContext.current, prayerName, anchor.rule),
        )
    }
}

@Composable
internal fun PrayerDayMarker(key: String, shift: Int) {
    if (shift != 0) {
        MarkerChip(stringResource(if (shift < 0) R.string.marker_before_midnight else R.string.marker_after_midnight), "marker_day_$key")
    }
}

@Composable
private fun MarkerChip(text: String, tag: String) {
    Text(
        text = text,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        color = PrayerSilencePalette.GoldAccent,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(PrayerSilencePalette.TintedStrip)
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .testTag(tag),
    )
}

/** The one-line reason of an estimated time (6.11); the wording is settled with the mockups. */
internal fun estimatedExplanation(context: Context, prayerName: String, rule: RuleName?): String = when (rule) {
    RuleName.MIN_DAY_NIGHT_5H, RuleName.POLAR_ASR_MIDPOINT, RuleName.DIYANET_CLAMP, RuleName.IRN_MECCA_CYCLE ->
        context.getString(R.string.estimated_polar, prayerName)
    RuleName.ISHA_LATEST -> context.getString(R.string.estimated_isha_latest, prayerName)
    RuleName.VALIDITY_ENVELOPE -> context.getString(R.string.estimated_envelope, prayerName)
    RuleName.ADJUSTMENT_HELD -> context.getString(R.string.estimated_adjustment, prayerName)
    RuleName.HELD_IN_ORDER -> context.getString(R.string.estimated_order, prayerName)
    RuleName.NIGHT_LOWEST_POINT -> context.getString(R.string.estimated_night_middle)
    null -> context.getString(R.string.estimated_short_night, prayerName, context.getString(R.string.estimated_rule_generic))
    else -> context.getString(R.string.estimated_short_night, prayerName, shortNightRuleName(rule))
}

private fun shortNightRuleName(rule: RuleName): String = when (rule) {
    RuleName.ANGLE_BASED, RuleName.ANGLE_BASED_ABSENT_NIGHTS -> "نسبة الزاوية من الليل"
    RuleName.LOCAL_RELATIVE_ESTIMATION -> "التقدير النسبي المحلي"
    RuleName.ONE_SEVENTH -> "سُبع الليل"
    RuleName.MIDDLE_OF_NIGHT -> "منتصف الليل"
    RuleName.NEAREST_DAY -> "أقرب يوم تظهر فيه العلامة"
    RuleName.CLOCK_CAPS -> "حدود بالساعة"
    RuleName.MOONSIGHTING_SEASONAL -> "منحنى لجنة رؤية الهلال"
    RuleName.DIYANET_TAKDIR -> "تقدير رئاسة الشؤون الدينية"
    RuleName.DUM_RF -> "قاعدة الإدارة الدينية لمسلمي روسيا"
    RuleName.DUM_RT -> "قاعدة الإدارة الدينية لمسلمي تتارستان"
    RuleName.SUMMER_FORM -> "الصيغة الصيفية للطريقة"
    RuleName.IRN_SOUTHERN_SUMMER -> "قاعدة المجلس الإسلامي في النرويج"
    else -> "الليالي القصيرة"
}

internal fun timetablePlaceOffset(context: Context, date: LocalDate, phoneZone: ZoneId): String? {
    val placeZone = PrayerTimesRepository.place(context).zone
    val noon = ZonedDateTime.of(date, LocalTime.NOON, placeZone).toInstant()
    return placeOffsetLabel(placeZone, phoneZone, noon)
}

/** The place's UTC offset at [at], e.g. «UTC+4» in an LTR isolate, or null when the phone keeps the same offset (D8). */
internal fun placeOffsetLabel(placeZone: ZoneId, phoneZone: ZoneId, at: java.time.Instant): String? {
    val placeOffset = placeZone.rules.getOffset(at)
    if (placeOffset == phoneZone.rules.getOffset(at)) return null
    val seconds = placeOffset.totalSeconds
    val sign = if (seconds < 0) "−" else "+"
    val hours = abs(seconds) / 3600
    val minutes = abs(seconds) % 3600 / 60
    return "⁦UTC$sign$hours" + (if (minutes != 0) String.format(java.util.Locale.US, ":%02d", minutes) else "") + "⁩"
}
