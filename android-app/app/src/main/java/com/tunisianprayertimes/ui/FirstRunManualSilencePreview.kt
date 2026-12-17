package com.tunisianprayertimes.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tunisianprayertimes.R
import com.tunisianprayertimes.ui.theme.GoldLight

private const val SILENCE_MS = 1_300
private const val RESTORE_MS = 3_120
private const val REVEAL_DURATION_MS = RESTORE_MS + 780
private val IllustrationHeight = 166.dp

@Composable
internal fun FirstRunManualSilencePreview(playRequest: Int, onReplay: () -> Unit, modifier: Modifier = Modifier) {
    val motionEnabled = firstRunMotionEnabled()
    val time = rememberFirstRunTime(REVEAL_DURATION_MS, motionEnabled, playRequest)
    val elapsed = { if (motionEnabled) time.value else REVEAL_DURATION_MS.toFloat() }
    val large = LocalDensity.current.fontScale >= 1.4f
    BoxWithConstraints(modifier.fillMaxWidth().testTag("onboarding_manual_preview")) {
        val captionSize = when {
            large && (maxWidth < 320.dp || maxHeight < 195.dp) -> 14.sp
            large -> 15.sp
            else -> 18.sp
        }
        val inlineReplay = maxHeight < (if (large) 310.dp else 220.dp)
        val showCornerReplay = motionEnabled && inlineReplay
        val belowHeading = maxWidth < 280.dp || LocalDensity.current.fontScale > 1.3f
        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        ) {
            Box(Modifier.weight(1f, fill = false).fillMaxWidth().height(IllustrationHeight)) {
                ManualCrescentIllustration(
                    elapsed,
                    belowHeading = belowHeading,
                    modifier = Modifier.fillMaxSize().absolutePadding(right = if (showCornerReplay) 40.dp else 0.dp),
                )
                if (showCornerReplay) {
                    IconButton(onClick = onReplay, modifier = Modifier.align(AbsoluteAlignment.TopRight)
                        .size(48.dp).testTag("onboarding_manual_replay")) {
                        Icon(painterResource(R.drawable.ic_silence_replay),
                            stringResource(R.string.first_silence_manual_replay), tint = AppStrongAccent)
                    }
                }
            }
            Text(
                stringResource(R.string.first_silence_manual_hint),
                Modifier.widthIn(max = 332.dp).fillMaxWidth().padding(horizontal = 4.dp),
                color = AppStrongAccent, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
                fontSize = captionSize, lineHeight = captionSize * 1.36f,
                style = LocalTextStyle.current.copy(lineBreak = LineBreak.Heading),
            )
            if (motionEnabled && !inlineReplay) {
                TextButton(onClick = onReplay, modifier = Modifier.testTag("onboarding_manual_replay")) {
                    Icon(painterResource(R.drawable.ic_silence_replay), null, Modifier.size(19.dp), tint = AppStrongAccent)
                    Text(stringResource(R.string.mosque_demo_replay), Modifier.padding(start = 7.dp), color = AppStrongAccent)
                }
            }
        }
    }
}

@Composable
private fun ManualCrescentIllustration(elapsed: () -> Float, belowHeading: Boolean, modifier: Modifier) {
    val palette = LocalAppAppearance.current
    val description = stringResource(R.string.first_silence_manual_preview_description)
    // Only the two releases change the illustrated card. Draw the motion without
    // relaying out its Arabic labels, and never invoke the real silence action.
    val silenced by remember(elapsed) {
        derivedStateOf { elapsed() >= SILENCE_MS && elapsed() < RESTORE_MS }
    }
    BoxWithConstraints(
        modifier.clipToBounds().clearAndSetSemantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        // Keep the entire callout and crescent in the picture as the slot shrinks.
        val requiredHeight = if (belowHeading) 148.dp else 119.dp
        val fit = minOf(1f, maxHeight / requiredHeight, maxWidth / 304.dp)
        if (fit <= 0f) return@BoxWithConstraints
        val height = minOf(IllustrationHeight, maxHeight / fit)
        val width = minOf(410.dp, maxWidth / fit)
        val phoneWidth = width * 0.8f
        val left = (width - phoneWidth) / 2
        val top = 37.dp
        val bezel = 9.dp
        val screenTop = 18.dp
        // Match NextPrayerHeroCard's physical left padding and 48 dp tap target.
        val button = DpOffset(16.dp + 24.dp, if (belowHeading) 57.dp else 4.dp + 24.dp)
        val focus = DpOffset(left + bezel + button.x, top + screenTop + button.y)
        Box(
            Modifier.wrapContentSize(unbounded = true).size(width, height)
                .graphicsLayer {
                    scaleX = fit
                    scaleY = fit
                }
                .background(Brush.radialGradient(listOf(palette.selectedFill, palette.background))),
        ) {
            Box(Modifier.matchParentSize().graphicsLayer {
                val t = elapsed()
                val approach = FastOutSlowInEasing.transform(t.progressFrom(100, 720))
                val settle = FastOutSlowInEasing.transform(t.progressFrom(RESTORE_MS + 180, 600))
                transformOrigin = TransformOrigin(focus.x / width, focus.y / height)
                scaleX = 0.96f + 0.1f * approach - 0.06f * settle
                scaleY = scaleX
                translationY = 7.dp.toPx() * (1f - approach)
            }) {
                val shell = RoundedCornerShape(28.dp)
                Box(
                    Modifier.align(AbsoluteAlignment.TopLeft).absoluteOffset(x = left, y = top)
                        .width(phoneWidth).height(IllustrationHeight).background(palette.background, shell)
                        .border(3.dp, lerp(palette.background, palette.strongAccent, 0.78f), shell),
                ) {
                    Box(Modifier.align(Alignment.TopCenter).padding(top = 7.dp).size(24.dp, 4.dp)
                        .background(lerp(palette.background, palette.strongAccent, 0.35f), CircleShape))
                    ManualPrayerCard(
                        elapsed, silenced, button,
                        Modifier.padding(horizontal = bezel).padding(top = screenTop).height(112.dp),
                    )
                }
            }
            // Keep the label steady above the earpiece during the close-up.
            ManualActionLabel(
                elapsed, silenced,
                Modifier.align(AbsoluteAlignment.TopLeft).width(focus.x * 2).height(top),
            )
        }
        val fadeStart = if (belowHeading) 0.87f else 0.8f
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(
            fadeStart to palette.background.copy(alpha = 0f), 1f to palette.background,
        )))
    }
}

@Composable
private fun ManualPrayerCard(elapsed: () -> Float, silenced: Boolean, button: DpOffset, modifier: Modifier) {
    val palette = LocalAppAppearance.current
    val density = LocalDensity.current
    // The handset scales as an illustration. The caption and replay control
    // outside it use the system font scale.
    val headingSize = with(density) { 22.dp.toSp() }
    HeroCardSurface(
        modifier = modifier,
        crescentCenter = DpOffset((-24).dp, 28.dp),
        overlay = Brush.horizontalGradient(listOf(
            palette.heroShade.copy(alpha = 0.06f),
            palette.heroShade.copy(alpha = 0.35f),
        )),
    ) {
        val shade = Color(0xFF302536)
        Box(Modifier.matchParentSize().graphicsLayer {
            val t = elapsed()
            alpha = FastOutSlowInEasing.transform(t.progressFrom(SILENCE_MS, 260)) -
                FastOutSlowInEasing.transform(t.progressFrom(RESTORE_MS, 260))
        }.background(Brush.horizontalGradient(listOf(shade.copy(alpha = 0.18f), shade.copy(alpha = 0.3f)))))
        Row(
            Modifier.align(AbsoluteAlignment.TopRight).padding(horizontal = 13.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.prayer_dhuhr), color = Color.White, fontWeight = FontWeight.Bold,
                fontSize = headingSize, lineHeight = headingSize * 1.3f)
            Text(DhuhrExample.startText, color = GoldLight, fontWeight = FontWeight.Bold,
                fontSize = headingSize, lineHeight = headingSize * 1.3f)
        }
        Box(
            Modifier.align(AbsoluteAlignment.TopLeft)
                .absoluteOffset(x = button.x - 24.dp, y = button.y - 24.dp)
                .size(48.dp)
                .drawBehind {
                    val t = elapsed()
                    val pulse = t.progressFrom(if (t < RESTORE_MS) SILENCE_MS else RESTORE_MS, 640)
                    if (pulse > 0f && pulse < 1f) {
                        val radius = 16.dp.toPx() + 10.dp.toPx() * LinearOutSlowInEasing.transform(pulse)
                        drawCircle(HeroIconRingIconTint, radius, alpha = 0.8f * (1f - pulse),
                            style = Stroke(1.7.dp.toPx()))
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.graphicsLayer {
                val t = elapsed()
                val release = if (t < SILENCE_MS + 600) SILENCE_MS else RESTORE_MS
                val press = FastOutSlowInEasing.transform(t.progressFrom(release - 155, 155)) -
                    LinearOutSlowInEasing.transform(t.progressFrom(release, 230))
                scaleX = 1f - 0.16f * press
                scaleY = scaleX
            }) { PrayerHeroCrescent(silenced) }
        }
    }
}

@Composable
private fun ManualActionLabel(elapsed: () -> Float, silenced: Boolean, modifier: Modifier) {
    val palette = LocalAppAppearance.current
    val labelSize = with(LocalDensity.current) { 14.dp.toSp() }
    Box(
        modifier.graphicsLayer {
            val t = elapsed()
            // Change the wording only under cover of the press, then reveal
            // the next available action as the button springs back.
            val release = if (t < SILENCE_MS + 600) SILENCE_MS else RESTORE_MS
            val hide = FastOutSlowInEasing.transform(t.progressFrom(release - 135, 135))
            val reveal = LinearOutSlowInEasing.transform(t.progressFrom(release, 240))
            val visible = LinearOutSlowInEasing.transform(t.progressFrom(390, 280)) - hide + reveal
            transformOrigin = TransformOrigin(0.5f, 1f)
            alpha = visible
            scaleX = 0.9f + 0.1f * visible
            scaleY = scaleX
            translationY = 4.dp.toPx() * (1f - visible)
        },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Text(
            stringResource(if (silenced) R.string.manual_silence_action_stop else R.string.manual_silence_action_indefinite),
            Modifier.padding(bottom = 8.dp).drawWithCache {
                val middle = size.width / 2f
                val tail = Path().apply {
                    moveTo(middle - 6.dp.toPx(), size.height - 1f)
                    lineTo(middle + 6.dp.toPx(), size.height - 1f)
                    lineTo(middle, size.height + 5.dp.toPx())
                    close()
                }
                onDrawBehind { drawPath(tail, palette.strongAccent) }
            }.background(palette.strongAccent, RoundedCornerShape(9.dp))
                .padding(horizontal = 10.dp, vertical = 3.dp),
            color = palette.background, fontWeight = FontWeight.SemiBold,
            fontSize = labelSize, lineHeight = labelSize * 1.5f,
        )
    }
}
