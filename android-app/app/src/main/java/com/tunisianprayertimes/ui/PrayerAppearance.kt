package com.tunisianprayertimes.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tunisianprayertimes.LauncherIcon
import com.tunisianprayertimes.R
import com.tunisianprayertimes.ui.theme.GoldLight

private val AppearanceIconSize = 22.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PrayerAppearanceChoice(
    appearance: LauncherIcon,
    onAppearanceChange: (LauncherIcon) -> Unit,
) {
    val icons = LauncherIcon.entries
    val labels = icons.map { stringResource(it.label) }
    val labelStyle = MaterialTheme.typography.bodyMedium.copy(
        fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.Bold,
    )
    val measurer = rememberTextMeasurer()
    val labelWidth = with(LocalDensity.current) {
        labels.maxOf { measurer.measure(it, style = labelStyle, maxLines = 1).size.width }.toDp()
    }
    val inset = 8.dp
    val spacing = 8.dp
    val labelGap = 4.dp
    val minimumWidth = maxOf(84.dp, labelWidth + AppearanceIconSize + labelGap + inset * 2)
    BoxWithConstraints(Modifier.fillMaxWidth().selectableGroup().padding(horizontal = 12.dp, vertical = 10.dp)) {
        val maxColumns = ((maxWidth + spacing) / (minimumWidth + spacing)).toInt().coerceIn(1, icons.size)
        val rows = (icons.size + maxColumns - 1) / maxColumns
        val columns = (icons.size + rows - 1) / rows
        val tileWidth = with(LocalDensity.current) {
            ((maxWidth.roundToPx() - spacing.roundToPx() * (columns - 1)) / columns).toDp()
        }
        FlowRow(
            maxItemsInEachRow = columns,
            horizontalArrangement = Arrangement.spacedBy(spacing),
            verticalArrangement = Arrangement.spacedBy(spacing),
        ) {
            icons.forEachIndexed { index, icon ->
                val selected = icon == appearance
                val palette = icon.appPalette
                val shape = RoundedCornerShape(14.dp)
                Column(
                    modifier = Modifier
                        .width(tileWidth)
                        .clip(shape)
                        .border(if (selected) 2.dp else 1.dp,
                            if (selected) palette.accent else PrayerSilencePalette.SoftBorder, shape)
                        .selectable(selected = selected, role = Role.RadioButton) { onAppearanceChange(icon) }
                        .padding(inset),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    PrayerAppearancePreview(palette, selected)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(labelGap),
                    ) {
                        LauncherIconPicture(icon)
                        Text(
                            text = labels[index],
                            modifier = Modifier.weight(1f),
                            style = labelStyle,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = palette.primaryText,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PrayerAppearancePreview(palette: AppAppearancePalette, selected: Boolean) {
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp))
            .background(palette.background).padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        HeroCardSurface(
            modifier = Modifier.height(34.dp),
            crescentCenter = DpOffset(15.dp, 12.dp),
            appearance = palette,
        ) {
            Column(
                Modifier.align(Alignment.CenterStart).padding(start = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(Modifier.size(25.dp, 3.dp).background(Color.White, RoundedCornerShape(2.dp)))
                Box(Modifier.size(34.dp, 4.dp).background(GoldLight, RoundedCornerShape(2.dp)))
            }
        }
        Box(
            Modifier.fillMaxWidth().height(12.dp).background(palette.selectedFill, RoundedCornerShape(4.dp))
                .padding(horizontal = 6.dp),
        ) {
            Box(
                Modifier.align(Alignment.CenterStart).size(21.dp, 2.dp)
                    .background(palette.accent, RoundedCornerShape(1.dp)),
            )
            if (selected) {
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.align(Alignment.CenterEnd).size(12.dp),
                )
            }
        }
    }
}

@Composable
private fun LauncherIconPicture(icon: LauncherIcon) {
    val tile = RoundedCornerShape(7.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(AppearanceIconSize)
            .clip(tile)
            .background(colorResource(R.color.ic_launcher_background))
            .border(1.dp, PrayerSilencePalette.SoftBorder, tile),
    ) {
        // The launcher shows the middle 72 of the drawing's 108.
        Image(
            painter = painterResource(icon.foreground),
            contentDescription = null,
            modifier = Modifier.requiredSize(AppearanceIconSize * 1.5f),
        )
    }
}
