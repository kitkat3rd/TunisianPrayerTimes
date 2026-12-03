package com.tunisianprayertimes.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun ScrollableAppDialog(
    title: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismissRequest: () -> Unit,
    secondaryLabel: String? = null,
    properties: DialogProperties = DialogProperties(),
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    content: @Composable ColumnScope.() -> Unit,
) {
    BasicAlertDialog(onDismissRequest = onDismissRequest, properties = properties) {
        val scroll = rememberScrollState()
        val colors = MaterialTheme.colorScheme
        val thumbColor = colors.onSurfaceVariant.copy(alpha = 0.55f)
        Surface(shape = MaterialTheme.shapes.extraLarge, color = colors.surface) {
            Column(Modifier.fillMaxWidth().padding(top = 18.dp)) {
                Text(
                    title,
                    modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 12.dp).semantics { heading() },
                    color = titleColor,
                    style = MaterialTheme.typography.headlineSmall,
                )
                Box(
                    Modifier.weight(1f, fill = false).drawWithContent {
                        drawContent()
                        val range = scroll.maxValue
                        if (range > 0 && range != Int.MAX_VALUE && size.height > 0f) {
                            val width = 3.dp.toPx()
                            val height = (size.height * size.height / (size.height + range))
                                .coerceIn(24.dp.toPx().coerceAtMost(size.height), size.height)
                            val edge = 8.dp.toPx()
                            val left = if (layoutDirection == LayoutDirection.Rtl) edge else size.width - edge - width
                            val top = (size.height - height) * (scroll.value.toFloat() / range)
                            drawRoundRect(thumbColor, Offset(left, top), Size(width, height), CornerRadius(width / 2))
                        }
                    },
                ) {
                    ProvideTextStyle(MaterialTheme.typography.bodyMedium.copy(color = colors.onSurfaceVariant)) {
                        Column(
                            Modifier.fillMaxWidth().semantics { isTraversalGroup = true }.verticalScroll(scroll)
                                .padding(horizontal = 20.dp).padding(bottom = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            content = content,
                        )
                    }
                }
                HorizontalDivider(color = colors.outlineVariant)
                FlowRow(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
                        .semantics { isTraversalGroup = true },
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                ) {
                    if (secondaryLabel != null) {
                        TextButton(onClick = onDismissRequest, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(secondaryLabel)
                        }
                    }
                    TextButton(onClick = onConfirm, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(confirmLabel)
                    }
                }
            }
        }
    }
}
