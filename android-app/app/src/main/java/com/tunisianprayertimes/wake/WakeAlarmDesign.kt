package com.tunisianprayertimes.wake

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import com.tunisianprayertimes.ui.AppFontFamily
import com.tunisianprayertimes.ui.appearanceColor

internal object WakeAlarmColors {
    val Background: Color
        @Composable @ReadOnlyComposable get() = appearanceColor(Color(0xFF0B211F), Color(0xFF0C192B), Color(0xFF291522), Color(0xFF1D142B))
    val BackgroundTop: Color
        @Composable @ReadOnlyComposable get() = appearanceColor(Color(0xFF183B34), Color(0xFF162C4D), Color(0xFF442236), Color(0xFF34244A))
    val Halo: Color
        @Composable @ReadOnlyComposable get() = appearanceColor(Color(0xFF315A46), Color(0xFF254169), Color(0xFF6A354F), Color(0xFF543B72))
    val Ink = Color(0xFFF2F7F3)
    val Muted: Color
        @Composable @ReadOnlyComposable get() = appearanceColor(Color(0xFFB5C9BE), Color(0xFFB6C8E2), Color(0xFFDABBC8), Color(0xFFCBBADC))
    val Card: Color
        @Composable @ReadOnlyComposable get() = appearanceColor(Color(0xFF204139), Color(0xFF223A5E), Color(0xFF4C2B3D), Color(0xFF422F5B))
    val Border: Color
        @Composable @ReadOnlyComposable get() = appearanceColor(Color(0xFF3C5A4E), Color(0xFF426083), Color(0xFF755064), Color(0xFF645078))
    val Accent = Color(0xFFD8C596)
    val Stop: Color
        @Composable @ReadOnlyComposable get() = appearanceColor(Color(0xFFD7EBDC), Color(0xFFD9E8FD), Color(0xFFF4DCE6), Color(0xFFEBE1F8))
    val OnStop: Color
        @Composable @ReadOnlyComposable get() = appearanceColor(Color(0xFF183B2E), Color(0xFF193350), Color(0xFF482639), Color(0xFF39284F))
    val LockedStop: Color
        @Composable @ReadOnlyComposable get() = appearanceColor(Color(0xFF2C443B), Color(0xFF2A3F5D), Color(0xFF553448), Color(0xFF49375F))
    val OnLockedStop: Color
        @Composable @ReadOnlyComposable get() = appearanceColor(Color(0xFFA6B8AB), Color(0xFFA7BCD7), Color(0xFFD2ACBC), Color(0xFFBFAED1))
}

internal val WakeAlarmFont: FontFamily get() = AppFontFamily

/** A quiet, continuous background also keeps every challenge's light text legible. */
@Composable
internal fun Modifier.wakeAlarmBackground(): Modifier {
    val gradient = Brush.verticalGradient(listOf(WakeAlarmColors.BackgroundTop, WakeAlarmColors.Background))
    val halo = WakeAlarmColors.Halo.copy(alpha = 0.5f)
    return drawBehind {
        drawRect(gradient)
        drawRect(
            Brush.radialGradient(
                colors = listOf(halo, Color.Transparent),
                center = Offset(size.width * 0.85f, size.height * 0.12f),
                radius = size.width * 1.15f,
            ),
        )
    }
}
