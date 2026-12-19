package com.tunisianprayertimes.mosque

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tunisianprayertimes.R
import com.tunisianprayertimes.mosque.presence.AutomaticSilenceMode
import com.tunisianprayertimes.ui.AppInfoButton
import com.tunisianprayertimes.ui.PrayerSilencePalette

@Composable
internal fun MosqueMethodChoices(
    mode: AutomaticSilenceMode?,
    supportsMosque: Boolean,
    onSelect: (AutomaticSilenceMode) -> Unit,
) {
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AutomaticSilenceMode.entries.forEach { option ->
            val timeOnly = option == AutomaticSilenceMode.TIME_ONLY
            SilenceMethodRow(
                title = stringResource(if (timeOnly) R.string.mosque_mode_time else R.string.mosque_mode_combined),
                selected = option == mode,
                enabled = timeOnly || supportsMosque,
                tag = if (timeOnly) "silence_method_time" else "silence_method_mosque",
                summary = when {
                    timeOnly -> null
                    supportsMosque -> stringResource(R.string.mosque_method_arrival_summary)
                    else -> stringResource(R.string.mosque_needs_android)
                },
                detail = if (!timeOnly && supportsMosque) stringResource(R.string.mosque_method_arrival_detail) else null,
                onSelect = { onSelect(option) },
            )
        }
    }
}

@Composable
internal fun SilenceMethodRow(
    title: String,
    selected: Boolean,
    enabled: Boolean,
    tag: String,
    summary: String? = null,
    detail: String? = null,
    compact: Boolean = false,
    onSelect: () -> Unit,
) {
    val target = if (selected) 1f else 0f
    val selection = if (compact) {
        animateFloatAsState(target, tween(170), label = "Silence method selection").value
    } else target
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = lerp(PrayerSilencePalette.Surface, PrayerSilencePalette.TintedStrip, selection),
        border = BorderStroke(1.dp, lerp(PrayerSilencePalette.SoftBorder, PrayerSilencePalette.Interactive, selection)),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val inset = if (compact) 4.dp else 10.dp
            Row(
                Modifier.weight(1f)
                    .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onSelect)
                    .testTag(tag)
                    .heightIn(min = if (compact) 50.dp else 56.dp)
                    .padding(start = 14.dp, end = 8.dp, top = inset, bottom = inset),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(
                    selected = selected, onClick = null, enabled = enabled,
                    colors = RadioButtonDefaults.colors(selectedColor = PrayerSilencePalette.Interactive),
                )
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                        color = PrayerSilencePalette.PrimaryText,
                    )
                    if (summary != null) {
                        Text(summary, style = MaterialTheme.typography.bodySmall, color = PrayerSilencePalette.SecondaryText)
                    }
                }
            }
            if (detail != null) {
                AppInfoButton(title = title, text = detail, modifier = Modifier.testTag("mosque_method_info"))
            }
        }
    }
}
