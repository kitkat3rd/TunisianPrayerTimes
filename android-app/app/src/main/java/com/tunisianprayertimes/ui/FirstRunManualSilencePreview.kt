package com.tunisianprayertimes.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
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

private const val REVEAL_DURATION_MS = 1_600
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
        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        ) {
            Box(Modifier.weight(1f, fill = false).fillMaxWidth().height(IllustrationHeight)) {
                ManualCrescentIllustration(elapsed, Modifier.fillMaxSize()
                    .absolutePadding(right = if (showCornerReplay) 40.dp else 0.dp))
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
private fun ManualCrescentIllustration(elapsed: () -> Float, modifier: Modifier) {
    val palette = LocalAppAppearance.current
    val description = stringResource(R.string.first_silence_manual_preview_description)
    val density = LocalDensity.current
    // Typeset labels inside the drawn phone at the scale of the illustration. The caption
    // below it follows the user's font size, and TalkBack gets one description of the drawing.
    val prayerSize = with(density) { 23.dp.toSp() }
    val tipSize = with(density) { 14.dp.toSp() }
    BoxWithConstraints(
        modifier.clipToBounds().clearAndSetSemantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        // Crop around the crescent before scaling the handset down on a short screen.
        val fit = minOf(1f, maxHeight / 100.dp, maxWidth / 288.dp)
        if (fit <= 0f) return@BoxWithConstraints
        val croppedHeight = (IllustrationHeight * fit - maxHeight).coerceAtLeast(0.dp)
        val width = minOf(400.dp, maxWidth / fit)
        val phoneWidth = width * 0.75f
        val left = (width - phoneWidth) / 2
        val top = 43.dp
        val crescentX = left + 9.dp + 12.dp + 17.dp
        Box(
            Modifier.wrapContentSize(unbounded = true).size(width, IllustrationHeight)
                .graphicsLayer {
                    scaleX = fit
                    scaleY = fit
                }
                .background(Brush.radialGradient(listOf(palette.selectedFill, palette.background))),
        ) {
            Box(Modifier.matchParentSize().graphicsLayer {
                val enter = FastOutSlowInEasing.transform(elapsed().progressFrom(110, 640))
                val zoom = 0.96f + 0.13f * enter
                transformOrigin = TransformOrigin(crescentX / width, 0.5f)
                scaleX = zoom
                scaleY = zoom
                translationY = 6.dp.toPx() * (1f - enter)
            }) {
                val shell = RoundedCornerShape(28.dp)
                Box(
                    Modifier.align(AbsoluteAlignment.TopLeft).absoluteOffset(x = left, y = top)
                        .width(phoneWidth).height(IllustrationHeight).background(palette.background, shell)
                        .border(3.dp, lerp(palette.background, palette.strongAccent, 0.78f), shell),
                ) {
                    Box(Modifier.align(Alignment.TopCenter).padding(top = 8.dp).size(24.dp, 4.dp)
                        .background(lerp(palette.background, palette.strongAccent, 0.35f), CircleShape))
                    HeroCardSurface(
                        modifier = Modifier.padding(horizontal = 9.dp).padding(top = 20.dp).height(112.dp),
                        crescentCenter = DpOffset((-24).dp, 28.dp),
                        overlay = Brush.horizontalGradient(listOf(palette.heroShade.copy(alpha = 0.06f),
                            palette.heroShade.copy(alpha = 0.35f))),
                    ) {
                        Box(Modifier.align(AbsoluteAlignment.TopLeft).absoluteOffset(x = 12.dp, y = 12.dp).drawBehind {
                            val pulse = elapsed().progressFrom(810, 790)
                            if (pulse > 0f && pulse < 1f) {
                                val opacity = minOf(pulse * 8f, 1f - pulse)
                                drawCircle(HeroIconRingIconTint.copy(alpha = 0.78f * opacity),
                                    radius = size.minDimension / 2f * (1f + 0.68f * LinearOutSlowInEasing.transform(pulse)),
                                    style = Stroke(1.6.dp.toPx()))
                            }
                        }) {
                            Box(Modifier.graphicsLayer {
                                val t = elapsed()
                                val press = FastOutSlowInEasing.transform(t.progressFrom(690, 130)) -
                                    LinearOutSlowInEasing.transform(t.progressFrom(820, 220))
                                scaleX = 1f - 0.14f * press
                                scaleY = scaleX
                            }) { PrayerHeroCrescent(silenced = false) }
                        }
                        Text(stringResource(R.string.prayer_dhuhr),
                            Modifier.align(AbsoluteAlignment.TopRight).padding(horizontal = 13.dp, vertical = 13.dp),
                            color = Color.White, fontWeight = FontWeight.Bold, fontSize = prayerSize, lineHeight = prayerSize * 1.3f)
                    }
                }
                // Place the tooltip above the crescent, outside the handset's clipped hero.
                Box(
                    Modifier.align(AbsoluteAlignment.TopLeft).size(crescentX * 2, top + 27.dp).graphicsLayer {
                        val reveal = LinearOutSlowInEasing.transform(elapsed().progressFrom(840, 290))
                        transformOrigin = TransformOrigin(0.5f, 1f)
                        alpha = reveal
                        scaleX = 0.86f + 0.14f * reveal
                        scaleY = scaleX
                        translationY = 5.dp.toPx() * (1f - reveal)
                    },
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Text(
                        stringResource(R.string.manual_silence_action_indefinite),
                        Modifier.padding(bottom = 5.dp).drawBehind {
                            val tail = Path().apply {
                                moveTo(center.x - 6.dp.toPx(), size.height - 1f)
                                lineTo(center.x + 6.dp.toPx(), size.height - 1f)
                                lineTo(center.x, size.height + 5.dp.toPx())
                                close()
                            }
                            drawPath(tail, palette.strongAccent)
                        }.background(palette.strongAccent, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 3.dp),
                        color = palette.background, fontWeight = FontWeight.SemiBold,
                        fontSize = tipSize, lineHeight = tipSize * 1.5f,
                    )
                }
            }
        }
        val fadeStart = if (croppedHeight > 0.dp) 0.84f else 0.72f
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(
            fadeStart to palette.background.copy(alpha = 0f), 1f to palette.background,
        )))
    }
}
