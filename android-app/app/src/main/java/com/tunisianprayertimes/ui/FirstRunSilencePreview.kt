package com.tunisianprayertimes.ui

import androidx.annotation.StringRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tunisianprayertimes.R
import com.tunisianprayertimes.mosque.presence.AutomaticSilenceMode

internal const val previewPeriodStartMs = previewFirstStepMs
// Spend the final simulated minute inside the office, well past the doors closing.
private const val FINAL_MINUTE_MS = 2_500
internal const val previewPeriodEndMs = previewBackAtWorkMs + FINAL_MINUTE_MS
internal const val TIME_PREVIEW_DURATION_MS = previewPeriodEndMs + 1_200
internal const val MOSQUE_DEMO_DURATION_MS = MOSQUE_PREVIEW_DURATION_MS + OFFICE_DURATION_MS
private const val SCENE_SLIDE_MS = 440

private enum class Story {
    Mosque, Time, Upgrade;

    val mosque get() = this != Time
    val visitMs get() = if (mosque) MOSQUE_PREVIEW_DURATION_MS else TIME_PREVIEW_DURATION_MS
    val durationMs get() = visitMs + OFFICE_DURATION_MS

    fun officeProgress(ms: Float) = FastOutSlowInEasing.transform(ms.progressFrom(visitMs, SCENE_SLIDE_MS))
}

private enum class Still(val elapsedMs: Float, @get:StringRes val label: Int) {
    Work(0f, R.string.first_silence_show_work),
    PeriodStart(previewPeriodStartMs + 350f, R.string.first_silence_show_start),
    Prayer(previewPrayerStartMs + 600f, R.string.first_silence_show_mosque),
    Outside(previewDepartureMs + 750f, R.string.first_silence_show_exit),
    LastMinute(previewBackAtWorkMs + 1_000f, R.string.first_silence_last_minute),
    PeriodEnd(previewPeriodEndMs + 700f, R.string.first_silence_show_end),
    Office(OFFICE_PRAYER_MS.toFloat(), R.string.first_silence_show_office);

    fun timeIn(story: Story) = if (this == Office) story.visitMs + elapsedMs else elapsedMs

    fun next(story: Story) = when (this) {
        Work -> if (story.mosque) Prayer else PeriodStart
        PeriodStart -> Prayer
        Prayer -> Outside
        Outside -> if (story.mosque) Office else LastMinute
        LastMinute -> PeriodEnd
        PeriodEnd -> Office
        Office -> Work
    }
}

// Interpolate between actions without stopping the clock at the transitions.
internal fun dhuhrMinuteAt(ms: Float, mosque: Boolean): Float {
    fun between(fromMs: Int, toMs: Int, from: Float, to: Float) =
        from + (ms - fromMs) * (to - from) / (toMs - fromMs)

    val start = DhuhrExample.START.toFloat()
    val prayer = DhuhrExample.PRAYER_START.toFloat()
    val finish = DhuhrExample.PRAYER_END.toFloat()
    val outside = DhuhrExample.EXIT.toFloat()
    val back = DhuhrExample.END - 1f
    return when {
        !mosque && ms < previewPeriodStartMs -> between(0, previewPeriodStartMs, start - 1, start)
        // Keep 12:45 visible from the first step through the office doors.
        ms < previewLeaveWorkMs -> between(if (mosque) 0 else previewPeriodStartMs, previewLeaveWorkMs, start, start + 0.75f)
        ms < previewPrayerStartMs -> between(previewLeaveWorkMs, previewPrayerStartMs, start + 0.75f, prayer)
        ms < previewPrayerEndMs -> between(previewPrayerStartMs, previewPrayerEndMs, prayer, finish)
        ms < previewDepartureMs -> between(previewPrayerEndMs, previewDepartureMs, finish, outside)
        ms < previewBackAtWorkMs -> between(previewDepartureMs, previewBackAtWorkMs, outside, back)
        else -> back + (ms - previewBackAtWorkMs) / FINAL_MINUTE_MS
    }
}

private enum class Example(
    @get:StringRes val action: Int,
    @get:StringRes val location: Int = R.string.first_silence_outside,
) {
    Audible(R.string.first_silence_audible),
    PeriodStart(R.string.first_silence_started),
    Muted(R.string.mosque_demo_arrival),
    Inside(R.string.mosque_demo_arrival, R.string.first_silence_mosque_preview),
    Prayer(R.string.mosque_demo_prayer, R.string.first_silence_mosque_preview),
    Restored(R.string.first_silence_restored),
    StillMuted(R.string.first_silence_still_muted),
    LastMinute(R.string.first_silence_last_minute),
    PeriodEnd(R.string.first_silence_ended),
    NeverMuted(R.string.first_silence_never_muted),
}

private fun Story.exampleAt(ms: Float): Example = when {
    ms >= visitMs + OFFICE_PERIOD_END_MS -> if (mosque) Example.NeverMuted else Example.Restored
    ms >= visitMs + OFFICE_PERIOD_START_MS && !mosque -> Example.Muted
    officeProgress(ms) >= 0.5f -> Example.Audible
    !mosque && ms >= previewPeriodStartMs && ms < previewPeriodStartMs + 2_000 -> Example.PeriodStart
    ms < previewLeaveWorkMs -> Example.Audible
    ms < previewArrivalMs -> if (mosque) Example.Audible else Example.Muted
    this == Story.Upgrade && ms >= previewPrayerStartMs && ms < previewPrayerEndMs -> Example.Prayer
    ms < previewDepartureMs -> Example.Inside
    mosque -> Example.Restored
    ms < previewBackAtWorkMs -> Example.StillMuted
    ms < previewPeriodEndMs -> Example.LastMinute
    else -> Example.PeriodEnd
}

@Composable
internal fun FirstRunSilencePreview(
    selected: AutomaticSilenceMode,
    playRequest: Int,
    modifier: Modifier = Modifier,
) {
    val story = if (selected == AutomaticSilenceMode.TIME_AND_MOSQUE) Story.Mosque else Story.Time
    DhuhrPreview(story, playRequest, modifier)
}

@Composable
internal fun MosqueUpgradePreview(modifier: Modifier, inlineReplay: Boolean) {
    DhuhrPreview(Story.Upgrade, playRequest = 0, modifier = modifier, inlineReplay = inlineReplay)
}

@Composable
private fun DhuhrPreview(
    story: Story,
    playRequest: Int,
    modifier: Modifier,
    inlineReplay: Boolean = true,
) {
    val upgrade = story == Story.Upgrade
    val motionEnabled = firstRunMotionEnabled()
    var replay by remember { mutableIntStateOf(0) }
    var still by rememberSaveable(story, playRequest) { mutableStateOf(Still.Work) }
    val time = rememberFirstRunTime(story.durationMs, motionEnabled, story, playRequest, replay)
    val elapsed = remember(time) { { if (motionEnabled) time.value else still.timeIn(story) } }
    val replayOrAdvance = {
        if (motionEnabled) replay += 1 else still = still.next(story)
    }
    val caption by remember(time) { derivedStateOf { story.exampleAt(elapsed()) } }
    val office by remember(time) { derivedStateOf { story.officeProgress(elapsed()) >= 0.5f } }
    val palette = LocalAppAppearance.current
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            Modifier.weight(1f, fill = false).fillMaxWidth().clip(RoundedCornerShape(22.dp))
                .background(lerp(palette.selectedFill, PrayerSilencePalette.Surface, 0.28f)),
        ) {
            DhuhrHeader(story, motionEnabled, still, inlineReplay, replayOrAdvance)
            val description = stringResource(
                when {
                    office && story.mosque -> R.string.first_silence_office_description
                    office -> R.string.first_silence_time_office_description
                    upgrade -> R.string.mosque_demo_description
                    story.mosque -> R.string.first_silence_mosque_description
                    else -> R.string.first_silence_time_description
                },
            )
            key(still) {
                ExampleIllustration(
                    story, elapsed, motionEnabled,
                    Modifier.weight(1f, fill = false).align(Alignment.CenterHorizontally)
                        .testTag(if (upgrade) "mosque_upgrade_scene" else "onboarding_silence_scene")
                        .semantics { contentDescription = description },
                )
                PreviewReadout(caption, story, office, elapsed, motionEnabled)
            }
        }
        if (!inlineReplay) {
            TextButton(onClick = replayOrAdvance, modifier = Modifier.testTag("mosque_upgrade_replay")) {
                Icon(
                    painterResource(if (motionEnabled) R.drawable.ic_silence_replay else R.drawable.ic_adhkar_next),
                    contentDescription = null, modifier = Modifier.size(20.dp), tint = AppStrongAccent,
                )
                Text(
                    stringResource(if (motionEnabled) R.string.mosque_demo_replay else R.string.mosque_demo_next),
                    Modifier.padding(start = 8.dp), color = AppStrongAccent,
                )
            }
        }
    }
}

@Composable
private fun DhuhrHeader(
    story: Story,
    motionEnabled: Boolean,
    still: Still,
    inlineReplay: Boolean,
    onAction: () -> Unit,
) {
    val large = LocalDensity.current.fontScale >= 1.4f
    val upgrade = story == Story.Upgrade
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .padding(start = if (inlineReplay) 14.dp else 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BoxWithConstraints(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            val label = stringResource(R.string.first_silence_dhuhr_example)
            val shortLabel = stringResource(R.string.mosque_upgrade_intro_dhuhr)
            val titleStyle = LocalTextStyle.current.copy(
                color = AppStrongAccent, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 19.sp,
            )
            val clockStyle = LocalTextStyle.current.copy(
                color = AppStrongAccent, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 18.sp,
                textDirection = TextDirection.Rtl, fontFeatureSettings = "tnum",
            )
            val measurer = rememberTextMeasurer()
            val space = constraints.maxWidth - with(LocalDensity.current) { 10.dp.roundToPx() }
            val compact = large || measurer.measure(label, titleStyle).size.width +
                measurer.measure(DhuhrExample.range, clockStyle).size.width > space
            val title = if (compact) shortLabel else label
            val heading = if (compact) titleStyle.copy(fontSize = 13.sp) else titleStyle
            val period = if (compact) clockStyle.copy(fontSize = 12.sp) else clockStyle
            val tight = compact && measurer.measure(title, heading).size.width +
                measurer.measure(DhuhrExample.range, period).size.width > space
            val tag = if (upgrade) "mosque_upgrade_period" else "onboarding_silence_period"
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                // Both parts share a single line even on a 320 dp phone at double text size.
                Text(
                    title, if (tight) Modifier.weight(0.39f) else Modifier, style = heading,
                    autoSize = if (tight) WholeWords(heading.fontSize, maxLines = 1) else null,
                )
                Text(
                    DhuhrExample.range, Modifier.testTag(tag).then(if (tight) Modifier.weight(0.61f) else Modifier),
                    style = period, autoSize = if (tight) WholeWords(period.fontSize, maxLines = 1) else null,
                )
            }
        }
        if (inlineReplay) {
            val action = when {
                !motionEnabled -> still.next(story).label
                upgrade -> R.string.mosque_demo_replay
                story.mosque -> R.string.first_silence_replay_mosque
                else -> R.string.first_silence_replay_time
            }
            val tag = if (upgrade) "mosque_upgrade_replay" else "onboarding_silence_replay"
            IconButton(onClick = onAction, modifier = Modifier.size(48.dp).testTag(tag)) {
                Icon(
                    painterResource(if (motionEnabled) R.drawable.ic_silence_replay else R.drawable.ic_adhkar_next),
                    stringResource(action), Modifier.size(23.dp), tint = AppStrongAccent,
                )
            }
        }
    }
}

@Composable
private fun ExampleIllustration(story: Story, elapsedMs: () -> Float, motionEnabled: Boolean, modifier: Modifier) {
    val palette = LocalAppAppearance.current
    val city = painterResource(R.drawable.dhuhr_city)
    val roof = painterResource(R.drawable.dhuhr_roof)
    BoxWithConstraints(modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))) {
        Canvas(Modifier.fillMaxWidth().height(maxWidth / 1.25f)) {
            val elapsed = elapsedMs()
            val slide = story.officeProgress(elapsed)
            if (slide < 1f) translate(left = size.width * slide) {
                val ms = elapsed.coerceAtMost(story.visitMs.toFloat())
                val frame = cityWalkerAt(ms, mosque = story.mosque)
                clipRect {
                    drawMosqueVisit(
                        frame, palette, city, roof, showBoundary = story.mosque,
                        motionMs = if (motionEnabled) ms else null,
                    )
                }
            }
            if (slide > 0f) translate(left = size.width * (slide - 1f)) {
                clipRect { drawOffice(elapsed - story.visitMs) }
            }
        }
    }
}

@Composable
private fun PreviewPhone(story: Story, office: Boolean, elapsed: () -> Float) {
    val palette = LocalAppAppearance.current
    val caseColor = if (office) Color(0xFF344960) else palette.heroShade
    val tag = if (story == Story.Upgrade) "mosque_upgrade_phone" else "onboarding_silence_phone"
    // The handset and caption switch examples together, halfway through the slide.
    // Recompose only on minute changes. The speaker and its pulse draw at frame rate.
    val minute by remember(elapsed, office) {
        derivedStateOf {
            val ms = elapsed()
            if (office) officeMinuteAt(ms - story.visitMs).toInt()
            else dhuhrMinuteAt(ms.coerceAtMost(story.visitMs.toFloat()), story.mosque).toInt()
        }
    }
    fun phone(): DemoPhoneState {
        val ms = elapsed()
        return if (office) officePhoneAt(ms - story.visitMs, story.mosque) else visitPhoneAt(ms, story.mosque)
    }
    val digits = with(LocalDensity.current) { 17.dp.toSp() }
    Box(
        Modifier.size(width = 64.dp, height = 96.dp).testTag(tag)
            .drawBehind { drawPhoneReadout(palette, phone(), caseColor) },
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = remember(minute) { DhuhrExample.timeText(minute) },
            modifier = Modifier.offset(y = (-21).dp).testTag("${tag}_time"),
            style = LocalTextStyle.current.copy(
                fontSize = digits, lineHeight = digits * 1.2f, fontWeight = FontWeight.Bold,
                textDirection = TextDirection.Ltr, fontFeatureSettings = "tnum",
            ),
            maxLines = 1,
            color = { if (phone().focus > 0.5f) Color.White else palette.strongAccent },
        )
    }
}

@Composable
private fun Example.actionText() = when (this) {
    Example.PeriodStart -> stringResource(action, DhuhrExample.startText)
    Example.PeriodEnd -> stringResource(action, DhuhrExample.endText)
    else -> stringResource(action)
}

@Composable
private fun PreviewReadout(
    example: Example,
    story: Story,
    office: Boolean,
    elapsed: () -> Float,
    motionEnabled: Boolean,
) {
    val large = LocalDensity.current.fontScale >= 1.4f
    val actionSize = if (large) 14.sp else 15.sp
    val base = LocalTextStyle.current.copy(
        color = AppStrongAccent, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
    )
    Box(
        Modifier.fillMaxWidth().background(AppAccent.copy(alpha = 0.06f))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        // Keep the handset anchored across both stories. Only the longest
        // time-specific captions need to fit themselves to the remaining space.
        Row(
            Modifier.width(if (large) 276.dp else 232.dp),
            horizontalArrangement = Arrangement.spacedBy(if (large) 12.dp else 22.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    stringResource(example.location),
                    Modifier.background(PrayerSilencePalette.Surface, RoundedCornerShape(50))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    style = base.copy(fontSize = 12.sp, lineHeight = 17.sp),
                )
                val entrance = rememberFirstRunTime(170, motionEnabled, example.action)
                Text(
                    example.actionText(),
                    Modifier.testTag(if (story == Story.Upgrade) "mosque_upgrade_caption" else "onboarding_silence_caption")
                        .graphicsLayer {
                            val t = LinearOutSlowInEasing.transform(entrance.value / 170f)
                            translationY = 3.dp.toPx() * (1f - t)
                            alpha = 0.78f + 0.22f * t
                        },
                    style = base.copy(fontSize = actionSize, lineHeight = 20.sp),
                    autoSize = WholeWords(actionSize, maxLines = 1),
                )
            }
            PreviewPhone(story, office, elapsed)
        }
    }
}
