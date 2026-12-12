package com.tunisianprayertimes.ui

import androidx.annotation.DrawableRes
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

internal enum class FirstRunArt(@DrawableRes val image: Int) {
    Place(R.drawable.first_run_place_art),
    Silence(R.drawable.first_run_silence_art),
}

@Composable
internal fun FirstRunHeader(
    title: String,
    art: FirstRunArt?,
    modifier: Modifier = Modifier,
    titleModifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val windowHeight = with(density) { LocalWindowInfo.current.containerSize.height.toDp() }
    Column(modifier.fillMaxWidth()) {
        // Reserve the first viewport for the choices in landscape and when text is enlarged.
        if (art != null && windowHeight >= 460.dp * density.fontScale.coerceAtLeast(1f)) {
            Image(
                painterResource(art.image), contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().aspectRatio(3f).clip(RoundedCornerShape(18.dp)),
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
