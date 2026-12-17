package com.tunisianprayertimes.ui

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.material.timepicker.MaterialTimePicker
import com.tunisianprayertimes.LauncherIcon
import com.tunisianprayertimes.R
import com.tunisianprayertimes.ui.theme.BgCream
import com.tunisianprayertimes.ui.theme.CardBorder
import com.tunisianprayertimes.ui.theme.GreenPrimary
import com.tunisianprayertimes.ui.theme.GreenPrimaryDark
import com.tunisianprayertimes.ui.theme.NextPrayerBg
import com.tunisianprayertimes.ui.theme.TunisianPrayerTimesTheme

@Immutable
internal class AppAppearancePalette(
    val icon: LauncherIcon,
    val background: Color,
    val accent: Color,
    val strongAccent: Color,
    val selectedFill: Color,
    val border: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val heroShade: Color,
    val heroArtworkFilter: ColorFilter? = null,
)

private val TealAppPalette = AppAppearancePalette(
    icon = LauncherIcon.Teal,
    background = BgCream,
    accent = GreenPrimary,
    strongAccent = GreenPrimaryDark,
    selectedFill = NextPrayerBg,
    border = CardBorder,
    primaryText = Color(0xFF164E46),
    secondaryText = Color(0xFF4F6B65),
    heroShade = Color(0xFF002A29),
)

private val BlueAppPalette by lazy {
    AppAppearancePalette(
        icon = LauncherIcon.Blue,
        background = Color(0xFFF1F5FB),
        accent = Color(0xFF22518D),
        strongAccent = Color(0xFF183C70),
        selectedFill = Color(0xFFE6EFFB),
        border = Color(0xFFD8E3F0),
        primaryText = Color(0xFF203F68),
        secondaryText = Color(0xFF526780),
        heroShade = Color(0xFF071C3C),
        // Move the skyline's green towards blue while retaining the moon's warm highlights.
        heroArtworkFilter = ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
            0.87f, 0.13f, 0f, 0f, 5f,
            0.29f, 0.71f, 0f, 0f, 0f,
            -0.52f, 0.52f, 1f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        ))),
    )
}

private val RoseAppPalette by lazy {
    AppAppearancePalette(
        icon = LauncherIcon.Rose,
        background = Color(0xFFFCF4F7),
        accent = Color(0xFF893C58),
        strongAccent = Color(0xFF602740),
        selectedFill = Color(0xFFF8E6ED),
        border = Color(0xFFEDD8E0),
        primaryText = Color(0xFF59293C),
        secondaryText = Color(0xFF73525E),
        heroShade = Color(0xFF2B1021),
        // Warm the skyline while preserving the crescent and stars in gold.
        heroArtworkFilter = ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
            0.45f, 0.85f, 0.05f, 0f, 12f,
            0.45f, 0.30f, 0.12f, 0f, 0f,
            -0.10f, 0.22f, 0.57f, 0f, 12f,
            0f, 0f, 0f, 1f, 0f,
        ))),
    )
}

private val LilacAppPalette by lazy {
    AppAppearancePalette(
        icon = LauncherIcon.Lilac,
        background = Color(0xFFF5F0FA),
        accent = Color(0xFF684A8F),
        strongAccent = Color(0xFF452E66),
        selectedFill = Color(0xFFEDE3F8),
        border = Color(0xFFE1D5EF),
        primaryText = Color(0xFF422F5B),
        secondaryText = Color(0xFF62516F),
        heroShade = Color(0xFF231535),
        heroArtworkFilter = ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
            0.48f, 0.46f, 0.20f, 0f, 9f,
            0.38f, 0.45f, 0.05f, 0f, 0f,
            -0.23f, 0.46f, 0.72f, 0f, 10f,
            0f, 0f, 0f, 1f, 0f,
        ))),
    )
}

internal val LauncherIcon.appPalette: AppAppearancePalette
    get() = when (this) {
        LauncherIcon.Teal -> TealAppPalette
        LauncherIcon.Blue -> BlueAppPalette
        LauncherIcon.Rose -> RoseAppPalette
        LauncherIcon.Lilac -> LilacAppPalette
    }

internal val LocalAppAppearance = compositionLocalOf { TealAppPalette }

internal val AppBackground: Color
    @Composable @ReadOnlyComposable get() = LocalAppAppearance.current.background
internal val AppAccent: Color
    @Composable @ReadOnlyComposable get() = LocalAppAppearance.current.accent
internal val AppStrongAccent: Color
    @Composable @ReadOnlyComposable get() = LocalAppAppearance.current.strongAccent
internal val AppSelectedFill: Color
    @Composable @ReadOnlyComposable get() = LocalAppAppearance.current.selectedFill
internal val AppBorder: Color
    @Composable @ReadOnlyComposable get() = LocalAppAppearance.current.border

@Composable
@ReadOnlyComposable
internal fun appearanceColor(teal: Color, themed: Color): Color =
    if (LocalAppAppearance.current.icon == LauncherIcon.Teal) teal else themed

@Composable
@ReadOnlyComposable
internal fun appearanceColor(teal: Color, blue: Color, rose: Color, lilac: Color): Color =
    when (LocalAppAppearance.current.icon) {
        LauncherIcon.Teal -> teal
        LauncherIcon.Blue -> blue
        LauncherIcon.Rose -> rose
        LauncherIcon.Lilac -> lilac
    }

internal fun appTimePickerBuilder(context: Context, lightSurface: Boolean = false): MaterialTimePicker.Builder {
    val theme = when (LauncherIcon.current(context)) {
        LauncherIcon.Teal -> if (lightSurface) R.style.ThemeOverlay_Adhkar_TimePicker else null
        LauncherIcon.Blue -> if (lightSurface) R.style.ThemeOverlay_Adhkar_TimePicker_Blue
            else R.style.ThemeOverlay_TunisianPrayerTimes_BlueTimePicker
        LauncherIcon.Rose -> if (lightSurface) R.style.ThemeOverlay_Adhkar_TimePicker_Rose
            else R.style.ThemeOverlay_TunisianPrayerTimes_RoseTimePicker
        LauncherIcon.Lilac -> if (lightSurface) R.style.ThemeOverlay_Adhkar_TimePicker_Lilac
            else R.style.ThemeOverlay_TunisianPrayerTimes_LilacTimePicker
    }
    return MaterialTimePicker.Builder().apply { theme?.let { setTheme(it) } }
}

@Composable
internal fun AndroidAppTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val revision = LauncherIcon.changes.collectAsStateWithLifecycle().value
    val appearance = remember(context, revision) { LauncherIcon.current(context).appPalette }
    CompositionLocalProvider(LocalAppAppearance provides appearance) {
        TunisianPrayerTimesTheme(fontFamily = AppFontFamily) {
            val base = MaterialTheme.colorScheme
            val colors = remember(base, appearance) {
                if (appearance.icon == LauncherIcon.Teal) base else base.copy(
                    primary = appearance.accent,
                    onPrimary = Color.White,
                    primaryContainer = appearance.strongAccent,
                    onPrimaryContainer = Color.White,
                    background = appearance.background,
                    secondaryContainer = appearance.selectedFill,
                    onSecondaryContainer = appearance.primaryText,
                    surfaceTint = appearance.accent,
                    outline = appearance.border,
                    outlineVariant = appearance.border,
                )
            }
            MaterialTheme(colorScheme = colors, content = content)
        }
    }
}
