package com.tunisianprayertimes.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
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

internal enum class FirstRunArt(@get:DrawableRes val image: Int) {
    Place(R.drawable.first_run_place_art),
    Silence(R.drawable.first_run_silence_art),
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
    val windowHeight = with(density) { LocalWindowInfo.current.containerSize.height.toDp() }
    Column(modifier.fillMaxWidth()) {
        // Reserve the first viewport for the choices in landscape and when text is enlarged.
        if (art != null && windowHeight >= 460.dp * density.fontScale.coerceAtLeast(1f)) {
            Image(
                painterResource(art.image), contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().aspectRatio(3f).clip(RoundedCornerShape(18.dp))
                    .then(if (art == FirstRunArt.Place) Modifier.placeMarker(locating) else Modifier),
            )
            Spacer(Modifier.height(16.dp))
        }
        val compactTitle = art == null && density.fontScale >= 1.4f
        Text(title, titleModifier.fillMaxWidth().semantics { heading() }, color = AppStrongAccent,
            textAlign = if (art == null) TextAlign.Center else TextAlign.Start,
            fontWeight = FontWeight.Bold, fontSize = if (compactTitle) 23.sp else 29.sp,
            lineHeight = if (compactTitle) 29.sp else 39.sp)
    }
}

/** Land once over the rooftops. Only a pending GPS lookup keeps the ripple moving. */
@Composable
private fun Modifier.placeMarker(locating: Boolean): Modifier {
    val motion = firstRunMotionEnabled()
    val time = rememberFirstRunTime(1_200, motion)
    val search = if (locating && motion) {
        rememberInfiniteTransition(label = "Location lookup").animateFloat(
            0f, 1f, infiniteRepeatable(tween(1_350, easing = LinearEasing)), label = "Search radius",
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
        onDrawWithContent {
            drawContent()
            val ms = if (motion) time.value else 1_200f
            val drop = FastOutSlowInEasing.transform(ms.progressFrom(110, 340))
            val pulse = search?.value ?: ms.progressFrom(420, 780)
            if (pulse > 0f && pulse < 1f) {
                val opacity = minOf(pulse * 6f, 1f - pulse)
                drawCircle(ink.copy(alpha = 0.18f * opacity), r * (0.6f + 2.2f * pulse), point)
                drawCircle(ink.copy(alpha = 0.85f * opacity), r * (0.6f + 2.2f * pulse), point, style = Stroke(r * 0.16f))
            }
            drawCircle(ink.copy(alpha = 0.32f * drop), 0.58f * r, point)
            translate(point.x, point.y - (1f - drop) * 1.65f * r) {
                drawPath(pin, Color.White, alpha = drop, style = outline)
                drawPath(pin, ink, alpha = drop)
                drawCircle(Color.White, r * 0.41f, Offset(0f, -1.8f * r), alpha = drop)
            }
        }
    }
}
