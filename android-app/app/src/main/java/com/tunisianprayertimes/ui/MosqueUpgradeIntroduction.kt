package com.tunisianprayertimes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
        val short = maxHeight < 650.dp
        val compact = short || maxWidth < 345.dp || LocalDensity.current.fontScale >= 1.5f
        val diagramHeight = when {
            short -> 140.dp
            compact -> 152.dp
            else -> 210.dp
        }
        Column(
            Modifier.widthIn(max = 480.dp).fillMaxSize()
                .verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 16.dp else 20.dp, Alignment.CenterVertically),
        ) {
            Text(
                title,
                Modifier.semantics { heading() },
                color = AppStrongAccent,
                fontSize = if (compact) 26.sp else 28.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = if (compact) 34.sp else 36.sp,
                textAlign = TextAlign.Center,
                style = LocalTextStyle.current.copy(lineBreak = LineBreak.Heading),
            )
            MosqueArrivalDemo(diagramHeight = diagramHeight)
            Column(
                Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Button(
                    onClick = onSetup,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppAccent),
                ) {
                    Text(stringResource(R.string.mosque_upgrade_intro_setup), textAlign = TextAlign.Center)
                }
                TextButton(
                    onClick = onContinue,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = AppStrongAccent),
                ) {
                    Text(stringResource(R.string.mosque_upgrade_intro_continue), textAlign = TextAlign.Center)
                }
            }
        }
    }
}
