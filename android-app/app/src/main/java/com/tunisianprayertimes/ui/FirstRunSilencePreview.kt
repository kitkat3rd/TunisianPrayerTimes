package com.tunisianprayertimes.ui

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.State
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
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

private const val PERIOD_START_MS = 1_100
private const val VISIT_PERIOD_END_MS = MOSQUE_PREVIEW_DURATION_MS + 1_000
private const val OFFICE_PERIOD_END_MS = 4_900
private const val TRANSITION_MS = 360
private const val OFFICE_DURATION_MS = OFFICE_PERIOD_END_MS + 1_200
private const val TIME_VISIT_MS = VISIT_PERIOD_END_MS + 1_100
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
    // Sound has already returned on leaving the mosque. Only time-based silence
    // needs to hold on the road until the end of the prayer window.
    Mosque(Scene.Visit, MOSQUE_PREVIEW_DURATION_MS, MOSQUE_PREVIEW_DURATION_MS + TRANSITION_MS + OFFICE_DURATION_MS),
    Time(Scene.Visit, TIME_VISIT_MS, TIME_VISIT_MS + TRANSITION_MS + OFFICE_DURATION_MS),
    Upgrade(Scene.Office, UPGRADE_OFFICE_MS, MOSQUE_DEMO_DURATION_MS);

    val second get() = if (first == Scene.Visit) Scene.Office else Scene.Visit
    val mosque get() = this != Time
}

private enum class Still(val scene: Scene, val elapsedMs: Float, @get:StringRes val nextLabel: Int) {
    Prayer(Scene.Visit, 5_000f, R.string.first_silence_show_exit),
    Outside(Scene.Visit, previewDepartureMs + 600f, R.string.first_silence_show_work),
    Work(Scene.Office, 3_800f, R.string.first_silence_show_mosque),
}

// Keep the outgoing illustration on its own clock until it has left the screen.
// The clock is read during drawing, so a new frame doesn't recompose the layout.
private data class Illustration(
    val story: Story,
    val scene: Scene,
    val time: State<Float>,
    val still: Still?,
) {
    val elapsedMs: Float get() = when {
        still != null -> still.elapsedMs
        scene == story.second -> (time.value - story.switchMs - TRANSITION_MS).coerceAtLeast(0f)
        else -> time.value.coerceAtMost(story.switchMs.toFloat())
    }
}

// Both modes follow the same clock. Hold briefly at the moments when a phone changes state
// without slowing the visitor's footsteps or the turn into prayer.
private fun Scene.minuteAt(ms: Float, upgrade: Boolean): Float {
    val start = DhuhrExample.START.toFloat()
    val end = DhuhrExample.END.toFloat()
    val prayer = (start + end) / 2f
    fun advance(from: Int, until: Int, a: Float, b: Float): Float {
        val t = ms.progressFrom(from, until - from)
        // Ease the hands into and out of each hold. Don't round up to the end
        // minute while the phone is still muted.
        return if (t == 1f) b else minOf(a + (b - a) * t * t * (3f - 2f * t), Math.nextDown(b))
    }

    // The upgrade never rewinds the clock between scenes or waits for the interval to end.
    if (upgrade) {
        if (this == Scene.Office) return advance(0, PERIOD_START_MS, start - 1, start)
        if (ms < previewArrivalMs) return advance(0, previewArrivalMs, start, start + 5)
        if (ms >= previewDepartureMs) return end - 5
    }
    return when {
        ms < PERIOD_START_MS -> advance(0, PERIOD_START_MS, start - 3, start)
        this == Scene.Office -> advance(1_650, periodEndMs, start, end)
        ms < previewArrivalMs -> advance(PERIOD_START_MS + 450, previewArrivalMs, start, start + 5)
        ms < 4_750 -> advance(previewArrivalMs + 420, 4_750, start + 5, prayer)
        ms < previewDepartureMs -> advance(5_300, previewDepartureMs, prayer, end - 5)
        else -> advance(previewDepartureMs + 500, periodEndMs, end - 5, end)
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
        ms < previewArrivalMs -> if (story.mosque) Example.Approach else Example.ApproachMuted
        story == Story.Upgrade && ms >= previewPrayerStartMs && ms < previewPrayerEndMs -> Example.Prayer
        ms < previewDepartureMs -> Example.Inside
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
    val motionEnabled = firstRunMotionEnabled()
    var replay by remember { mutableIntStateOf(0) }
    var still by rememberSaveable(story, playRequest) { mutableStateOf(if (upgrade) Still.Work else Still.Prayer) }
    val time = rememberFirstRunTime(story.endMs, motionEnabled, story, playRequest, replay)
    val playing by remember(time) {
        derivedStateOf { if (time.value >= story.switchMs) story.second else story.first }
    }
    val scene = if (motionEnabled) playing else still.scene
    val illustration = Illustration(story, scene, time, if (motionEnabled) null else still)
    val replayOrAdvance = {
        if (motionEnabled) replay += 1 else still = Still.entries[(still.ordinal + 1) % Still.entries.size]
    }
    val caption by remember(illustration) { derivedStateOf { scene.exampleAt(illustration.elapsedMs, story) } }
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
                    story.mosque -> scene.mosqueDescription
                    else -> scene.timeDescription
                },
            )
            // Replace stills immediately, even when the previous image was in another scene.
            key(illustration.still) {
                ExampleIllustration(
                    illustration,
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

private fun Scene.phoneAt(ms: Float, mosque: Boolean) = when {
    !mosque -> demoPhoneState(ms, PERIOD_START_MS, periodEndMs)
    this == Scene.Visit -> demoPhoneState(ms, previewArrivalMs, previewDepartureMs)
    else -> AudiblePhone
}

@Composable
private fun ExampleIllustration(illustration: Illustration, modifier: Modifier) {
    val (story, scene) = illustration
    val mosque = story.mosque
    val upgrade = story == Story.Upgrade
    val palette = LocalAppAppearance.current
    val dial = remember(palette) { DhuhrPreviewClock(palette) }
    val caseColor by animateColorAsState(
        if (scene == Scene.Office) Color(0xFF344960) else palette.heroShade,
        tween(TRANSITION_MS), label = "Phone case",
    )
    Box(modifier) {
        AnimatedContent(
            targetState = illustration,
            // The left 70% holds the scenery. Mask the moving edge before the clock.
            modifier = Modifier.matchParentSize().drawWithContent {
                clipRect(right = size.width * 0.7f) { this@drawWithContent.drawContent() }
            },
            transitionSpec = {
                if (initialState.scene == targetState.scene) {
                    // Replay or switch rule in the same setting without moving the building.
                    fadeIn(tween(180)) togetherWith fadeOut(tween(180))
                } else {
                    (fadeIn(tween(240)) + slideInHorizontally(tween(TRANSITION_MS)) { -it * 7 / 10 })
                        .togetherWith(fadeOut(tween(240, delayMillis = 100)) +
                            slideOutHorizontally(tween(TRANSITION_MS)) { it * 7 / 10 })
                        .using(null)
                }
            },
            label = "Mosque and office",
        ) { shown ->
            val art = if (shown.scene == Scene.Visit) painterResource(R.drawable.mosque_upgrade_art) else null
            Canvas(Modifier.fillMaxSize()) {
                inSilenceScene {
                    val ms = shown.elapsedMs
                    if (art == null) {
                        drawOffice(ms)
                    } else {
                        val frame = mosqueDemoFrame(mosquePreviewTime(ms), shown.scene.phoneAt(ms, shown.story.mosque))
                        drawMosqueVisit(frame, art, palette, showBoundary = shown.story.mosque)
                    }
                }
            }
        }
        // Keep the clock and the phone anchored while the surroundings change.
        Canvas(Modifier.matchParentSize()) {
            inSilenceScene {
                val ms = illustration.elapsedMs
                val phone = scene.phoneAt(ms, mosque)
                translate(left = -2f, top = 32f) {
                    drawPhoneReadout(palette, phone, phoneScale = 1.20f, caseColor = caseColor)
                }
                val highlight = when {
                    !mosque -> 1f - phone.cue
                    upgrade && scene == Scene.Office && ms >= PERIOD_START_MS ->
                        1f - ms.progressFrom(PERIOD_START_MS, 580)
                    else -> 0f
                }
                dial.draw(this, scene.minuteAt(ms, upgrade), highlight)
            }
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
        Text(
            stringResource(example.action), Modifier.weight(1f, fill = false)
                .testTag(if (upgrade) "mosque_upgrade_caption" else "onboarding_silence_caption"),
            color = AppStrongAccent, fontSize = if (large) 14.sp else 15.sp, lineHeight = 20.sp,
            fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
        )
    }
}
