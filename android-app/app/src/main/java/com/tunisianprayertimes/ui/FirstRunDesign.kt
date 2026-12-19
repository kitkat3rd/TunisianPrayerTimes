package com.tunisianprayertimes.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tunisianprayertimes.R
import kotlin.math.PI
import kotlin.math.sin

internal enum class FirstRunArt(@get:DrawableRes val image: Int) {
    Place(R.drawable.first_run_place_art),
    Silence(R.drawable.first_run_silence_art),
}

// Reserve the first viewport for the choices in landscape and when text is enlarged.
@Composable
internal fun firstRunArtFits(): Boolean {
    val density = LocalDensity.current
    val windowHeight = with(density) { LocalWindowInfo.current.containerSize.height.toDp() }
    return windowHeight >= 460.dp * density.fontScale.coerceAtLeast(1f)
}

@Composable
internal fun FirstRunIllustration(art: FirstRunArt, locating: Boolean) {
    Image(
        painterResource(art.image), contentDescription = null, contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxWidth().aspectRatio(3f).clip(RoundedCornerShape(18.dp))
            .then(if (art == FirstRunArt.Place) Modifier.placeMarker(locating) else Modifier),
    )
}

@Composable
internal fun FirstRunHeader(
    title: String,
    art: FirstRunArt?,
    modifier: Modifier = Modifier,
    titleModifier: Modifier = Modifier,
    locating: Boolean = false,
) {
    val density = LocalDensity.current
    Column(modifier.fillMaxWidth()) {
        if (art != null && firstRunArtFits()) {
            FirstRunIllustration(art, locating)
            Spacer(Modifier.height(16.dp))
        }
        val compactTitle = art == null && density.fontScale >= 1.4f
        Text(title, titleModifier.fillMaxWidth().semantics { heading() }, color = AppStrongAccent,
            textAlign = if (art == null) TextAlign.Center else TextAlign.Start,
            fontWeight = FontWeight.Bold, fontSize = if (compactTitle) 23.sp else 29.sp,
            autoSize = if (compactTitle) WholeWords(23.sp, maxLines = 1) else null,
            lineHeight = if (compactTitle) 29.sp else 39.sp)
    }
}

/** The pin lands once. A pending lookup keeps two soft waves travelling out from its tip. */
@Composable
private fun Modifier.placeMarker(locating: Boolean): Modifier {
    val motion = firstRunMotionEnabled()
    val time = rememberFirstRunTime(1_200, motion)
    val strength = animateFloatAsState(
        if (motion && locating) 1f else 0f, tween(220), label = "Location wave visibility",
    )
    // Let the last waves fade where they are before releasing the repeating animation.
    val fading = remember { derivedStateOf { strength.value > 0f } }
    val search = if (motion && (locating || fading.value)) {
        rememberInfiniteTransition(label = "Location lookup").animateFloat(
            0f, 1f, infiniteRepeatable(tween(1_900, easing = LinearEasing)), label = "Search radius",
        )
    } else null
    val ink = AppStrongAccent
    return drawWithCache {
        // The illustration has a fixed 3:1 crop, regardless of layout direction.
        val point = Offset(size.width * 0.59f, size.height * 0.69f)
        val r = minOf(11.dp.toPx(), size.height * 0.10f)
        val pin = Path().apply {
            moveTo(0f, 0f)
            cubicTo(-0.3f * r, -0.45f * r, -r, -1.08f * r, -r, -1.8f * r)
            cubicTo(-r, -3.13f * r, r, -3.13f * r, r, -1.8f * r)
            cubicTo(r, -1.08f * r, 0.3f * r, -0.45f * r, 0f, 0f)
        }
        val outline = Stroke(0.33f * r, join = StrokeJoin.Round)
        val waveOutline = Stroke(0.29f * r)
        val waveStroke = Stroke(0.14f * r)
        onDrawWithContent {
            drawContent()
            val ms = if (motion) time.value else 1_200f
            val opacity = FastOutSlowInEasing.transform(ms.progressFrom(80, 190))
            val fall = ms.progressFrom(80, 300)
            val height = 1f - fall * fall
            // Compress and rebound about the contact point, leaving the tip on the roof.
            val settle = ms.progressFrom(380, 300)
            val squash = 0.14f * (1f - settle) * sin(2 * PI * settle).toFloat()
            fun wave(phase: Float, intensity: Float) {
                if (phase <= 0f || phase >= 1f || intensity <= 0f) return
                val alpha = intensity * minOf(phase * 6f, 1f - phase)
                val radius = r * (0.55f + 2.25f * phase)
                drawCircle(ink, radius, point, alpha = 0.14f * alpha)
                drawCircle(Color.White, radius, point, alpha = 0.8f * alpha, style = waveOutline)
                drawCircle(ink, radius, point, alpha = alpha, style = waveStroke)
            }
            val scanning = strength.value * ms.progressFrom(380, 200)
            wave(ms.progressFrom(380, 820), 1f - scanning)
            search?.value?.let { phase ->
                wave(phase, scanning)
                wave((phase + 0.5f) % 1f, scanning)
            }
            val shadowRadius = r * (0.68f + 0.25f * height)
            drawOval(ink, point - Offset(shadowRadius, 0.22f * r), Size(2f * shadowRadius, 0.48f * r),
                alpha = opacity * (0.46f - 0.28f * height))
            translate(point.x, point.y - height * 1.7f * r) {
                scale(1f + squash, 1f - squash, pivot = Offset.Zero) {
                    drawPath(pin, Color.White, alpha = opacity, style = outline)
                    drawPath(pin, ink, alpha = opacity)
                    drawCircle(Color.White, r * 0.41f, Offset(0f, -1.8f * r), alpha = opacity)
                }
            }
        }
    }
}
