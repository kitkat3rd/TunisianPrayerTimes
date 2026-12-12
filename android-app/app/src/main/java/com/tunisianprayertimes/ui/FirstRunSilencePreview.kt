package com.tunisianprayertimes.ui

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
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

private const val PERIOD_START_MS = 1_100
// First steps across the front edge in the shared walk.
private const val VISIT_ARRIVAL_MS = 2_200
private const val VISIT_DEPARTURE_MS = 7_700
private const val VISIT_PERIOD_END_MS = MOSQUE_PREVIEW_DURATION_MS + 1_000
private const val OFFICE_PERIOD_END_MS = 5_800
private const val FADE_MS = 200
private const val VISIT_END_MS = VISIT_PERIOD_END_MS + 1_100
private const val TRANSITION_MS = 2 * FADE_MS
private const val PREVIEW_END_MS = VISIT_END_MS + TRANSITION_MS + OFFICE_PERIOD_END_MS + 1_400
private const val UPGRADE_OFFICE_MS = 2_200
internal const val MOSQUE_DEMO_DURATION_MS = UPGRADE_OFFICE_MS + TRANSITION_MS + MOSQUE_PREVIEW_DURATION_MS
private val AudiblePhone = DemoPhoneState(silenced = false, cue = 1f, focus = 0f)

private enum class Scene(
    val periodEndMs: Int,
    @get:StringRes val mosqueDescription: Int,
    @get:StringRes val timeDescription: Int,
) {
    Visit(VISIT_PERIOD_END_MS, R.string.first_silence_mosque_description, R.string.first_silence_time_description),
    Office(OFFICE_PERIOD_END_MS, R.string.first_silence_office_description, R.string.first_silence_time_office_description),
}

// New users compare the same two scenarios. The upgrade tells one story in chronological order.
private enum class Story(val first: Scene, val switchMs: Int, val endMs: Int) {
    Mosque(Scene.Visit, VISIT_END_MS, PREVIEW_END_MS),
    Time(Scene.Visit, VISIT_END_MS, PREVIEW_END_MS),
    Upgrade(Scene.Office, UPGRADE_OFFICE_MS, MOSQUE_DEMO_DURATION_MS);

    val second get() = if (first == Scene.Visit) Scene.Office else Scene.Visit
    val mosque get() = this != Time
}

private enum class Still(val scene: Scene, val elapsedMs: Float, @get:StringRes val nextLabel: Int) {
    Prayer(Scene.Visit, 5_000f, R.string.first_silence_show_exit),
    Outside(Scene.Visit, VISIT_DEPARTURE_MS + 600f, R.string.first_silence_show_work),
    Work(Scene.Office, 3_800f, R.string.first_silence_show_mosque),
}

private val PreviewTimeSaver = Saver<Animatable<Float, AnimationVector1D>, Float>(
    save = { it.value },
    restore = { Animatable(it) },
)

@Composable
internal fun rememberSilencePreviewTime(
    durationMs: Int,
    motionEnabled: Boolean,
    vararg replayKeys: Any,
): Animatable<Float, AnimationVector1D> {
    val time = rememberSaveable(durationMs, motionEnabled, *replayKeys, saver = PreviewTimeSaver) { Animatable(0f) }
    LaunchedEffect(time) {
        val remaining = durationMs - time.value.toInt()
        if (motionEnabled && remaining > 0) {
            time.animateTo(durationMs.toFloat(), tween(remaining, easing = LinearEasing))
        }
    }
    return time
}

// Both modes follow the same clock. Hold briefly at the moments when a phone changes state
// without slowing the visitor's footsteps or the turn into prayer.
private fun Scene.minuteAt(ms: Float, upgrade: Boolean): Float {
    val start = DhuhrExample.START.toFloat()
    val end = DhuhrExample.END.toFloat()
    val prayer = (start + end) / 2f
    val prayerStart = if (upgrade) previewPrayerStartMs else 4_750
    val prayerEnd = if (upgrade) previewPrayerEndMs else 5_300
    fun advance(from: Int, until: Int, a: Float, b: Float) =
        a + (b - a) * ((ms - from) / (until - from)).coerceIn(0f, 1f)

    // The upgrade never rewinds the clock between scenes or waits for the interval to end.
    if (upgrade) {
        if (this == Scene.Office) return advance(0, PERIOD_START_MS, start - 1, start)
        if (ms < VISIT_ARRIVAL_MS) return advance(600, VISIT_ARRIVAL_MS, start + 3, start + 5)
        if (ms >= VISIT_DEPARTURE_MS) return end - 5
    }
    return when {
        ms < PERIOD_START_MS -> advance(0, PERIOD_START_MS, start - 3, start)
        this == Scene.Office -> advance(1_800, periodEndMs, start, end)
        ms < VISIT_ARRIVAL_MS -> advance(PERIOD_START_MS + 450, VISIT_ARRIVAL_MS, start, start + 5)
        ms < prayerStart -> advance(VISIT_ARRIVAL_MS + 500, prayerStart, start + 5, prayer)
        ms < VISIT_DEPARTURE_MS -> advance(prayerEnd, VISIT_DEPARTURE_MS, prayer, end - 5)
        else -> advance(VISIT_DEPARTURE_MS + 600, periodEndMs, end - 5, end)
    }
}

private enum class Example(@get:StringRes val location: Int?, @get:StringRes val action: Int) {
    Approach(R.string.first_silence_approach, R.string.first_silence_audible),
    ApproachMuted(R.string.first_silence_approach, R.string.first_silence_started),
    Inside(R.string.first_silence_mosque_short, R.string.mosque_demo_arrival),
    Prayer(null, R.string.mosque_demo_prayer),
    Outside(R.string.first_silence_left, R.string.first_silence_restored),
    OutsideMuted(R.string.first_silence_left, R.string.first_silence_still_muted),
    RoadEnd(R.string.first_silence_approach, R.string.first_silence_ended),
    Office(R.string.first_silence_office, R.string.first_silence_audible),
    OfficeStart(R.string.first_silence_office, R.string.first_silence_started),
    OfficeMuted(R.string.first_silence_office, R.string.mosque_demo_arrival),
    OfficeEnd(R.string.first_silence_office, R.string.first_silence_ended),
    OfficeUnchanged(R.string.first_silence_office, R.string.first_silence_office_end),
}

private fun Scene.exampleAt(ms: Float, story: Story): Example = when (this) {
    Scene.Visit -> when {
        ms < PERIOD_START_MS -> Example.Approach
        ms < VISIT_ARRIVAL_MS -> if (story.mosque) Example.Approach else Example.ApproachMuted
        story == Story.Upgrade && ms >= previewPrayerStartMs && ms < previewPrayerEndMs -> Example.Prayer
        ms < VISIT_DEPARTURE_MS -> Example.Inside
        story.mosque -> Example.Outside
        ms < periodEndMs -> Example.OutsideMuted
        else -> Example.RoadEnd
    }
    Scene.Office -> when {
        story == Story.Mosque && ms >= periodEndMs -> Example.OfficeUnchanged
        story.mosque || ms < PERIOD_START_MS -> Example.Office
        ms < PERIOD_START_MS + 1_100f -> Example.OfficeStart
        ms < periodEndMs -> Example.OfficeMuted
        else -> Example.OfficeEnd
    }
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
    val motionEnabled = rememberCoroutineScope().coroutineContext[MotionDurationScale]?.scaleFactor != 0f
    var replay by remember { mutableIntStateOf(0) }
    var still by rememberSaveable(story, playRequest) { mutableStateOf(if (upgrade) Still.Work else Still.Prayer) }
    val time = rememberSilencePreviewTime(story.endMs, motionEnabled, story, playRequest, replay)
    val scene by remember(time) {
        derivedStateOf {
            when {
                !motionEnabled -> still.scene
                time.value >= story.switchMs -> story.second
                else -> story.first
            }
        }
    }
    val replayOrAdvance = {
        if (motionEnabled) replay += 1 else still = Still.entries[(still.ordinal + 1) % Still.entries.size]
    }
    val palette = LocalAppAppearance.current
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            Modifier.weight(1f, fill = false).fillMaxWidth().clip(RoundedCornerShape(22.dp))
                .background(lerp(palette.selectedFill, PrayerSilencePalette.Surface, 0.28f)),
        ) {
            DhuhrHeader(story, motionEnabled, still, inlineReplay, replayOrAdvance)
            key(story, playRequest, replay, motionEnabled) {
                AnimatedContent(
                    targetState = scene,
                    modifier = Modifier.weight(1f, fill = false).fillMaxWidth(),
                    transitionSpec = {
                        fadeIn(tween(FADE_MS, delayMillis = FADE_MS)) togetherWith fadeOut(tween(FADE_MS))
                    },
                    label = "Dhuhr examples",
                ) { shown ->
                    // Freeze the incoming scene until it is fully visible.
                    val localTime = {
                        when {
                            !motionEnabled -> still.elapsedMs
                            shown == story.second -> (time.value - story.switchMs - TRANSITION_MS).coerceAtLeast(0f)
                            else -> time.value
                        }
                    }
                    val caption by remember(time, shown) { derivedStateOf { shown.exampleAt(localTime(), story) } }
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        val description = stringResource(
                            when {
                                upgrade -> R.string.mosque_demo_description
                                story.mosque -> shown.mosqueDescription
                                else -> shown.timeDescription
                            },
                        )
                        ExampleIllustration(
                            scene = shown,
                            story = story,
                            modifier = Modifier.weight(1f, fill = false).aspectRatio(SILENCE_SCENE_ASPECT_RATIO)
                                .testTag(if (upgrade) "mosque_upgrade_scene" else "onboarding_silence_scene")
                                .semantics { contentDescription = description },
                            elapsedMs = localTime,
                        )
                        PreviewCaption(caption, upgrade)
                    }
                }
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
                style = TextStyle(textDirection = TextDirection.Ltr, fontFeatureSettings = "tnum"),
                color = AppStrongAccent, fontSize = if (large) 12.sp else 15.sp, lineHeight = 18.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        if (inlineReplay) {
            val action = when {
                !motionEnabled -> still.nextLabel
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
private fun ExampleIllustration(scene: Scene, story: Story, modifier: Modifier, elapsedMs: () -> Float) {
    val mosque = story.mosque
    val upgrade = story == Story.Upgrade
    val palette = LocalAppAppearance.current
    val dial = remember(palette) { DhuhrPreviewClock(palette) }
    val art = if (scene == Scene.Visit) painterResource(R.drawable.mosque_upgrade_art) else null
    val soundOn = painterResource(R.drawable.ic_volume_on)
    val soundOff = painterResource(R.drawable.ic_silence_muted)
    Canvas(modifier) {
        inSilenceScene {
            val elapsed = elapsedMs()
            val minutes = scene.minuteAt(elapsed, upgrade)
            val phone = when {
                !mosque -> demoPhoneState(elapsed, PERIOD_START_MS, scene.periodEndMs)
                scene == Scene.Visit -> demoPhoneState(elapsed, VISIT_ARRIVAL_MS, VISIT_DEPARTURE_MS)
                else -> AudiblePhone
            }
            if (art != null) {
                val frame = mosqueDemoFrame(mosquePreviewTime(elapsed), phone)
                drawMosqueVisit(frame, art, palette, showBoundary = mosque)
            } else {
                drawOffice(elapsed)
            }
            translate(left = -2f, top = 32f) {
                drawPhoneReadout(
                    palette, phone, if (phone.silenced) soundOff else soundOn,
                    phoneScale = 1.20f,
                    caseColor = if (scene == Scene.Office) Color(0xFF344960) else palette.heroShade,
                )
            }
            val highlight = when {
                !mosque -> 1f - phone.cue
                upgrade && scene == Scene.Office && elapsed >= PERIOD_START_MS ->
                    (1f - (elapsed - PERIOD_START_MS) / 580f).coerceAtLeast(0f)
                else -> 0f
            }
            dial.draw(this, minutes, highlight)
        }
    }
}

@Composable
private fun PreviewCaption(example: Example, upgrade: Boolean) {
    val large = LocalDensity.current.fontScale >= 1.4f
    Row(
        Modifier.fillMaxWidth().background(AppAccent.copy(alpha = 0.06f))
            .heightIn(min = 44.dp).padding(horizontal = 8.dp, vertical = 4.dp),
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
        Text(
            stringResource(example.action), Modifier.weight(1f, fill = false)
                .testTag(if (upgrade) "mosque_upgrade_caption" else "onboarding_silence_caption"),
            color = AppStrongAccent, fontSize = if (large) 14.sp else 15.sp, lineHeight = 20.sp,
            fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
        )
    }
}
