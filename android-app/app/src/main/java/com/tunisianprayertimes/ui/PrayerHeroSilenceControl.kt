package com.tunisianprayertimes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tunisianprayertimes.R
import com.tunisianprayertimes.ui.theme.GoldLight

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PrayerHeroSilenceControl(
    silenced: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val action = stringResource(if (silenced) R.string.manual_silence_action_stop else R.string.manual_silence_action_indefinite)
    val emphasis = if (enabled) 1f else 0.45f
    val fill = if (silenced) 0.34f else 0.09f
    val outline = if (silenced) 0.78f else 0.42f
    Box(modifier) {
        TooltipBox(
            positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
            tooltip = { PlainTooltip { Text(action) } },
            state = rememberTooltipState(),
            enableUserInput = enabled,
        ) {
            Box(
                Modifier.size(48.dp).clip(CircleShape)
                    .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                    .semantics { contentDescription = action }
                    .testTag(TestTags.HERO_PHONE_SILENCE_BUTTON),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier.size(34.dp)
                        .background(GoldLight.copy(alpha = fill * emphasis), CircleShape)
                        .border(1.dp, GoldLight.copy(alpha = outline * emphasis), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painterResource(R.drawable.ic_prayer_hero_crescent),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = HeroIconRingIconTint.copy(alpha = emphasis),
                    )
                }
            }
        }
    }
}
