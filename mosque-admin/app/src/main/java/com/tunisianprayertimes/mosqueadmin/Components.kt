package com.tunisianprayertimes.mosqueadmin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlin.math.floor

internal val Success = Color(0xFF17613E)
internal val SuccessSoft = Color(0xFFE3F4EA)
internal val Waiting = Color(0xFF8A5A00)
internal val WaitingSoft = Color(0xFFFFF3D6)

@Composable
internal fun Primary(label: String, enabled: Boolean = true, action: () -> Unit) {
    Button(action, Modifier.fillMaxWidth().heightIn(min = 54.dp), enabled = enabled, shape = RoundedCornerShape(14.dp)) {
        Text(label, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
internal fun Secondary(label: String, enabled: Boolean = true, action: () -> Unit) {
    FilledTonalButton(action, Modifier.fillMaxWidth().heightIn(min = 50.dp), enabled = enabled, shape = RoundedCornerShape(14.dp)) {
        Text(label, textAlign = TextAlign.Center)
    }
}

@Composable
internal fun Quiet(label: String, enabled: Boolean = true, color: Color = Color.Unspecified, action: () -> Unit) {
    TextButton(action, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = enabled) {
        Text(label, textAlign = TextAlign.Center, color = color)
    }
}

@Composable
internal fun Heading(label: String, help: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
        if (help != null) InfoButton(label, help)
    }
}

@Composable
internal fun Lead(text: String, center: Boolean = false) {
    Text(text, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyLarge, textAlign = if (center) TextAlign.Center else TextAlign.Start)
}

@Composable
internal fun Hint(text: String, center: Boolean = false) {
    Text(
        text, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = if (center) TextAlign.Center else TextAlign.Start,
    )
}

@Composable
internal fun InfoButton(label: String, action: () -> Unit) {
    IconButton(action, Modifier.semantics { contentDescription = "معلومات عن $label" }) {
        Text("ⓘ", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
internal fun AlertText(message: String?) {
    if (message != null) Surface(color = Color(0xFFFDE7E5), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Text(
            message, Modifier.padding(12.dp).semantics { liveRegion = LiveRegionMode.Polite },
            color = Color(0xFF7A1D16), style = MaterialTheme.typography.bodyLarge,
        )
    }
}

/** One line of a checklist: a green tick when done, a gold dot while it runs, a red cross when it failed. */
@Composable
internal fun CheckLine(state: ItemState, text: String) {
    val (mark, ground, ink) = when (state) {
        ItemState.DONE -> Triple("✓", Success, Color.White)
        ItemState.RUNNING -> Triple("…", Color(0xFFD9B45C), Color.White)
        ItemState.FAILED -> Triple("!", Color(0xFFB3261E), Color.White)
        ItemState.WAITING -> Triple("", Color(0xFFC3CCD9), Color.White)
    }
    Row(Modifier.fillMaxWidth().heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(24.dp).background(ground, CircleShape).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
            Text(mark, color = ink, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
        Text(
            text, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge,
            color = if (state == ItemState.RUNNING) Waiting else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (state == ItemState.RUNNING) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
internal fun StatusPill(text: String, waiting: Boolean = true) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Surface(color = if (waiting) WaitingSoft else SuccessSoft, shape = CircleShape) {
            Text(
                text, Modifier.padding(horizontal = 16.dp, vertical = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
                color = if (waiting) Waiting else Success, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
            )
        }
    }
}

private val stepLabels = listOf("الشبكة", "التلفاز", "السماح", "التثبيت", "المسجد")

/** Where the person is among the five steps of installing a TV. */
@Composable
internal fun StepBar(current: Int) {
    Row(
        Modifier.fillMaxWidth().semantics { contentDescription = "الخطوة ${current + 1} من ${stepLabels.size}: ${stepLabels[current]}" },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        stepLabels.forEachIndexed { index, label ->
            val color = when {
                index < current -> Success
                index == current -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.outlineVariant
            }
            Column(Modifier.weight(1f).clearAndSetSemantics {}, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    label, style = MaterialTheme.typography.labelMedium, maxLines = 1,
                    color = if (index > current) MaterialTheme.colorScheme.onSurfaceVariant else color,
                    fontWeight = if (index == current) FontWeight.SemiBold else FontWeight.Normal,
                )
                Box(Modifier.padding(top = 4.dp).fillMaxWidth().heightIn(min = 4.dp).background(color, RoundedCornerShape(2.dp)))
            }
        }
    }
}

/** A big choice with a picture: the network question, the start page. */
@Composable
internal fun ChoiceCard(icon: ConnectionIcon, title: String, subtitle: String?, selected: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    Surface(
        Modifier.fillMaxWidth().selectable(selected, enabled = enabled, role = Role.Button, onClick = onClick),
        shape = shape,
        color = if (selected) colors.secondaryContainer else colors.surface,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) colors.primary else colors.outlineVariant),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            IconBadge(icon, size = 52)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
internal fun ActionGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), content = content,
    )
}

@Composable
internal fun ListAction(label: String, enabled: Boolean, icon: ConnectionIcon? = null, detail: String? = null, action: () -> Unit) {
    val ink = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.55f)
    Surface(onClick = action, enabled = enabled, color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (icon != null) DiagramIcon(icon, Modifier.size(24.dp))
            Column(Modifier.weight(1f)) {
                Text(label, color = ink, style = MaterialTheme.typography.titleMedium)
                if (detail != null) Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("‹", Modifier.clearAndSetSemantics {}, color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.titleLarge.copy(textDirection = TextDirection.Ltr))
        }
    }
}

@Composable
internal fun GroupDivider() {
    HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
internal fun RadioChoice(label: String, selected: Boolean, enabled: Boolean = true, action: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = action),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected, onClick = null, enabled = enabled, modifier = Modifier.padding(horizontal = 14.dp))
        Text(label, Modifier.weight(1f).padding(end = 14.dp, top = 8.dp, bottom = 8.dp))
    }
}

/** A field for text that is not Arabic prose: an address, a network name, a password. */
@Composable
internal fun TechField(
    value: String, change: (String) -> Unit, label: String, digits: Boolean = false, secret: Boolean = false,
    placeholder: String? = null, modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value, change, modifier.fillMaxWidth(), singleLine = true, label = { Text(label) },
        placeholder = placeholder?.let { { Text(it, style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr)) } },
        textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            keyboardType = when {
                digits -> KeyboardType.Number
                secret -> KeyboardType.Password
                else -> KeyboardType.Uri
            },
        ),
        shape = RoundedCornerShape(12.dp),
    )
}

/** A QR code with a quiet zone, drawn in whole pixels so a camera reads it at arm's length. */
@Composable
internal fun QrImage(content: String, modifier: Modifier = Modifier) {
    val matrix = remember(content) {
        QRCodeWriter().encode(
            content, BarcodeFormat.QR_CODE, 0, 0,
            mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M, EncodeHintType.MARGIN to 2),
        )
    }
    Canvas(modifier.background(Color.White).clearAndSetSemantics { contentDescription = "رمز للمسح بالهاتف الآخر" }) {
        val cell = floor(minOf(size.width / matrix.width, size.height / matrix.height)).coerceAtLeast(1f)
        val left = floor((size.width - cell * matrix.width) / 2f)
        val top = floor((size.height - cell * matrix.height) / 2f)
        for (y in 0 until matrix.height) {
            for (x in 0 until matrix.width) {
                if (matrix[x, y]) drawRect(Color.Black, Offset(left + x * cell, top + y * cell), Size(cell, cell))
            }
        }
    }
}
