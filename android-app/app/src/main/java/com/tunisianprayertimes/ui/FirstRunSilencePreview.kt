package com.tunisianprayertimes.ui

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tunisianprayertimes.R
import com.tunisianprayertimes.mosque.presence.AutomaticSilenceMode

private const val PERIOD_START_MS = 900
// Spend the final simulated minute inside the office, well past the doors closing.
internal const val previewPeriodEndMs = previewBackAtWorkMs + 2_500
internal const val MOSQUE_DEMO_DURATION_MS = MOSQUE_PREVIEW_DURATION_MS

private enum class Story {
    Mosque, Time, Upgrade;

    val mosque get() = this != Time
    val durationMs get() = if (mosque) MOSQUE_PREVIEW_DURATION_MS else previewPeriodEndMs + 1_200
}

private enum class Still(val elapsedMs: Float, @get:StringRes val label: Int) {
    Work(0f, R.string.first_silence_show_work),
    PeriodStart(PERIOD_START_MS + 650f, R.string.first_silence_show_start),
    Prayer(previewPrayerStartMs + 600f, R.string.first_silence_show_mosque),
    Outside(previewDepartureMs + 750f, R.string.first_silence_show_exit),
    LastMinute(previewBackAtWorkMs + 1_000f, R.string.first_silence_show_return),
    PeriodEnd(previewPeriodEndMs + 700f, R.string.first_silence_show_end);

    fun next(story: Story) = when (this) {
        Work -> if (story.mosque) Prayer else PeriodStart
        PeriodStart -> Prayer
        Prayer -> Outside
        Outside -> if (story.mosque) Work else LastMinute
        LastMinute -> PeriodEnd
        PeriodEnd -> Work
    }
}

// Show a single trip within the Dhuhr window. In mosque mode the clock is already
// in the window at work and still in it when sound returns outside the mosque.
internal fun dhuhrMinuteAt(ms: Float, mosque: Boolean): Float {
    val start = DhuhrExample.START.toFloat()
    val end = DhuhrExample.END.toFloat()
    val prayer = (start + end) / 2f
    fun advance(from: Int, until: Int, a: Float, b: Float): Float {
        val t = ms.progressFrom(from, until - from)
        return if (t == 1f) b else minOf(a + (b - a) * t * t * (3f - 2f * t), Math.nextDown(b))
    }
    return when {
        !mosque && ms < PERIOD_START_MS -> advance(0, PERIOD_START_MS, start - 3, start)
        ms < previewArrivalMs -> advance(previewLeaveWorkMs, previewArrivalMs, start, start + 5)
        ms < previewPrayerStartMs -> advance(previewArrivalMs + 400, previewPrayerStartMs, start + 5, prayer)
        ms < previewDepartureMs -> advance(previewPrayerEndMs, previewDepartureMs, prayer, end - 5)
        mosque -> end - 5
        ms < previewBackAtWorkMs -> advance(previewDepartureMs + 400, previewBackAtWorkMs, end - 5, end - 1)
        else -> advance(previewBackAtWorkMs, previewPeriodEndMs, end - 1, end)
    }
}

private enum class Example(@get:StringRes val location: Int?, @get:StringRes val action: Int) {
    Work(R.string.first_silence_office, R.string.first_silence_audible),
    PeriodStart(null, R.string.first_silence_started),
    Approach(R.string.first_silence_approach, R.string.first_silence_audible),
    ApproachMuted(R.string.first_silence_approach, R.string.mosque_demo_arrival),
    Inside(R.string.first_silence_mosque_short, R.string.mosque_demo_arrival),
    Prayer(null, R.string.mosque_demo_prayer),
    Outside(R.string.first_silence_left, R.string.first_silence_restored),
    OutsideMuted(R.string.first_silence_left, R.string.first_silence_still_muted),
    LastMinute(null, R.string.first_silence_last_minute),
    PeriodEnd(null, R.string.first_silence_ended),
}

private fun Story.exampleAt(ms: Float): Example = when {
    !mosque && ms >= PERIOD_START_MS && ms < PERIOD_START_MS + 2_000 -> Example.PeriodStart
    ms < previewLeaveWorkMs -> Example.Work
    ms < previewArrivalMs -> if (mosque) Example.Approach else Example.ApproachMuted
    this == Story.Upgrade && ms >= previewPrayerStartMs && ms < previewPrayerEndMs -> Example.Prayer
    ms < previewDepartureMs -> Example.Inside
    mosque -> Example.Outside
    ms < previewBackAtWorkMs -> Example.OutsideMuted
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
    val elapsed = { if (motionEnabled) time.value else still.elapsedMs }
    val replayOrAdvance = {
        if (motionEnabled) replay += 1 else still = still.next(story)
    }
    val caption by remember(time) { derivedStateOf { story.exampleAt(elapsed()) } }
    val palette = LocalAppAppearance.current
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            Modifier.weight(1f, fill = false).fillMaxWidth().clip(RoundedCornerShape(22.dp))
                .background(lerp(palette.selectedFill, PrayerSilencePalette.Surface, 0.28f)),
        ) {
            DhuhrHeader(story, motionEnabled, still, inlineReplay, replayOrAdvance)
            val description = stringResource(
                when {
                    upgrade -> R.string.mosque_demo_description
                    story.mosque -> R.string.first_silence_mosque_description
                    else -> R.string.first_silence_time_description
                },
            )
            key(still) {
                ExampleIllustration(
                    story, elapsed, motionEnabled,
                    Modifier.weight(1f, fill = false).align(Alignment.CenterHorizontally)
                        .aspectRatio(SILENCE_SCENE_ASPECT_RATIO)
                        .testTag(if (upgrade) "mosque_upgrade_scene" else "onboarding_silence_scene")
                        .semantics { contentDescription = description },
                )
                PreviewCaption(caption, upgrade)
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
        Row(
            Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val example = when {
                !large -> R.string.first_silence_dhuhr_example
                inlineReplay -> R.string.prayer_dhuhr
                else -> R.string.mosque_upgrade_intro_dhuhr
            }
            Text(
                stringResource(example),
                color = AppStrongAccent, fontWeight = FontWeight.Bold, fontSize = if (large) 13.sp else 16.sp,
                lineHeight = 19.sp,
            )
            Text(
                DhuhrExample.range, Modifier.testTag(if (upgrade) "mosque_upgrade_period" else "onboarding_silence_period"),
                style = TextStyle(textDirection = TextDirection.Rtl, fontFeatureSettings = "tnum"),
                color = AppStrongAccent, fontSize = if (large) 12.sp else 15.sp, lineHeight = 18.sp,
                fontWeight = FontWeight.SemiBold,
            )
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
    val dial = remember(palette) { DhuhrPreviewClock(palette) }
    val city = painterResource(R.drawable.dhuhr_city)
    val roof = painterResource(R.drawable.dhuhr_roof)
    Canvas(modifier) {
        inSilenceScene {
            val ms = elapsedMs()
            val frame = if (story.mosque) {
                cityWalkerAt(ms)
            } else {
                cityWalkerAt(ms, demoPhoneState(ms, PERIOD_START_MS, previewPeriodEndMs))
            }
            drawMosqueVisit(frame, palette, city, roof, showBoundary = story.mosque, motionMs = if (motionEnabled) ms else null)
            translate(left = -2f, top = 32f) {
                drawPhoneReadout(palette, frame.phone, phoneScale = 1.20f)
            }
            dial.draw(this, dhuhrMinuteAt(ms, story.mosque), if (story.mosque) 0f else 1f - frame.phone.cue)
        }
    }
}

@Composable
private fun PreviewCaption(example: Example, upgrade: Boolean) {
    AnimatedContent(
        targetState = example,
        modifier = Modifier.fillMaxWidth().background(AppAccent.copy(alpha = 0.06f)),
        transitionSpec = {
            (fadeIn(tween(125, delayMillis = 65)) + slideInVertically(tween(190)) { it / 6 })
                .togetherWith(fadeOut(tween(85)) + slideOutVertically(tween(110)) { -it / 8 })
        },
        contentAlignment = Alignment.Center,
        label = "Phone status",
    ) { shown ->
        CaptionRow(shown, upgrade, if (shown == example) Modifier else Modifier.clearAndSetSemantics { })
    }
}

@Composable
private fun CaptionRow(example: Example, upgrade: Boolean, modifier: Modifier) {
    val large = LocalDensity.current.fontScale >= 1.4f
    Row(
        modifier.fillMaxWidth().heightIn(min = 44.dp).padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val label = if (!large && example == Example.Inside) R.string.first_silence_mosque_preview else example.location
        if (label != null) {
            Text(
                stringResource(label), Modifier.background(PrayerSilencePalette.Surface, RoundedCornerShape(50))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                color = AppStrongAccent, fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold,
            )
        }
        val action = when (example) {
            Example.PeriodStart -> stringResource(example.action, DhuhrExample.startText)
            Example.PeriodEnd -> stringResource(example.action, DhuhrExample.endText)
            else -> stringResource(example.action)
        }
        Text(
            action, Modifier.weight(1f, fill = false)
                .testTag(if (upgrade) "mosque_upgrade_caption" else "onboarding_silence_caption"),
            color = AppStrongAccent, fontSize = if (large) 14.sp else 15.sp, lineHeight = 20.sp,
            fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
        )
    }
}
