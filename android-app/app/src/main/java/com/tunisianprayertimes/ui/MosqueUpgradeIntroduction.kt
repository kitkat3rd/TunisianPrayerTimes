package com.tunisianprayertimes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tunisianprayertimes.R

@Composable
internal fun MosqueUpgradeIntroduction(onSetup: () -> Unit, onContinue: () -> Unit) {
    Dialog(
        onDismissRequest = onContinue,
        properties = DialogProperties(
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        MosqueUpgradeIntroductionContent(onSetup, onContinue)
    }
}

@Composable
private fun MosqueUpgradeIntroductionContent(onSetup: () -> Unit, onContinue: () -> Unit) {
    val title = stringResource(R.string.mosque_upgrade_intro_title)
    BoxWithConstraints(
        Modifier.fillMaxSize().background(AppBackground).safeDrawingPadding()
            .semantics { paneTitle = title },
        contentAlignment = Alignment.Center,
    ) {
        val large = LocalDensity.current.fontScale >= 1.5f
        val compact = maxHeight < 660.dp || large
        if (maxWidth > maxHeight && maxWidth >= 560.dp) {
            val inlineReplay = maxHeight < 310.dp || large
            Row(
                Modifier.widthIn(max = 960.dp).fillMaxSize().firstRunEntrance().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    UpgradeHeading(title, compact = true, small = large)
                    UpgradeActions(onSetup, onContinue, compact = true)
                }
                MosqueUpgradePreview(Modifier.weight(1f), inlineReplay)
            }
        } else {
            Column(Modifier.widthIn(max = 520.dp).fillMaxSize().firstRunEntrance()) {
                // Keep both decisions in reach. On very short screens scroll the story before
                // letting large text take the entire illustration's space.
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                    val tight = maxHeight < 480.dp
                    val smallHeading = large && (tight || maxWidth < 345.dp)
                    val bodyHeight = maxOf(maxHeight, if (large) 390.dp else 320.dp)
                    Column(
                        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).height(bodyHeight)
                            .padding(horizontal = 12.dp, vertical = if (compact) 6.dp else 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(
                            if (tight) 8.dp else if (compact) 12.dp else 26.dp, Alignment.CenterVertically,
                        ),
                    ) {
                        UpgradeHeading(title, compact, small = smallHeading)
                        MosqueUpgradePreview(Modifier.weight(1f, fill = false), inlineReplay = tight)
                    }
                }
                UpgradeActions(onSetup, onContinue, compact, Modifier.padding(horizontal = 16.dp))
            }
        }
    }
}

@Composable
private fun UpgradeHeading(title: String, compact: Boolean, small: Boolean) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp),
    ) {
        Text(
            stringResource(R.string.mosque_upgrade_intro_new),
            Modifier.background(AppAccent.copy(alpha = 0.10f), RoundedCornerShape(50))
                .padding(horizontal = 16.dp, vertical = 3.dp),
            color = AppStrongAccent, fontSize = if (small) 12.sp else 14.sp,
            lineHeight = if (small) 16.sp else 20.sp, fontWeight = FontWeight.Bold,
        )
        Text(
            title,
            Modifier.padding(horizontal = if (small) 0.dp else 8.dp).semantics { heading() },
            color = AppStrongAccent,
            fontSize = when {
                small -> 18.sp
                compact -> 21.sp
                else -> 27.sp
            },
            fontWeight = FontWeight.Bold,
            lineHeight = when {
                small -> 23.sp
                compact -> 27.sp
                else -> 35.sp
            },
            textAlign = TextAlign.Center,
            style = LocalTextStyle.current.copy(lineBreak = LineBreak.Heading),
        )
    }
}

@Composable
private fun UpgradeActions(
    onSetup: () -> Unit,
    onContinue: () -> Unit,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val buttonPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
    val large = LocalDensity.current.fontScale >= 1.5f
    Column(
        modifier.fillMaxWidth().padding(vertical = if (compact) 4.dp else 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Button(
            onClick = onSetup,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            shape = RoundedCornerShape(16.dp),
            contentPadding = buttonPadding,
            colors = ButtonDefaults.buttonColors(containerColor = AppAccent),
        ) {
            Text(
                stringResource(R.string.mosque_upgrade_intro_setup),
                fontSize = if (large) 14.sp else 16.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
            )
        }
        TextButton(
            onClick = onContinue,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            contentPadding = buttonPadding,
            colors = ButtonDefaults.textButtonColors(contentColor = AppStrongAccent),
        ) {
            Text(
                stringResource(R.string.mosque_upgrade_intro_continue),
                fontSize = if (large) 14.sp else 15.sp, textAlign = TextAlign.Center,
            )
        }
    }
}
