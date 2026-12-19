package com.tunisianprayertimes.mosqueadmin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp

private const val tvAddress = "عنوان IP للتلفاز"
private const val addressExample = "10.0.0.5"
private const val pairingExample = "$addressExample:37123"
private const val codeExample = "123456"
private const val portExample = "40555"

@Composable
internal fun TvConnection(
    mode: DebugMode,
    address: String,
    pairingCode: String,
    port: String,
    enabled: Boolean,
    guided: Boolean = false,
    onMode: (DebugMode) -> Unit,
    onAddress: (String) -> Unit,
    onPairingCode: (String) -> Unit,
    onPort: (String) -> Unit,
    onConnect: () -> Unit,
) {
    val wireless = mode == DebugMode.WIRELESS
    val palette = MaterialTheme.colorScheme
    var networkHelp by rememberSaveable { mutableStateOf(false) }
    var setupHelp by rememberSaveable { mutableStateOf(false) }

    if (!guided) Surface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = palette.secondaryContainer,
        contentColor = palette.onSecondaryContainer,
    ) {
        Box(Modifier.fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 46.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                NetworkDiagram()
                Text("شبكة واحدة للهاتف والتلفاز", style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            }
            Box(Modifier.align(Alignment.TopEnd)) {
                InfoButton("شبكة الاتصال") { networkHelp = true }
            }
        }
    }

    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ConnectionMethod("عنوان IP", ConnectionIcon.Tv, !wireless, enabled, Modifier.weight(1f)) {
            onMode(DebugMode.FIRE_OR_NETWORK)
        }
        ConnectionMethod("رمز الربط", ConnectionIcon.Code, wireless, enabled, Modifier.weight(1f)) {
            onMode(DebugMode.WIRELESS)
        }
    }

    Surface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, palette.outlineVariant),
    ) {
        Column(
            Modifier.padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (guided && wireless) {
                    TvMenuPreview("Wireless debugging", "Pair device with pairing code", Modifier.weight(1f))
                } else {
                    Text(
                        if (wireless) "اعرض رمز الربط على التلفاز" else "يتطلّب تصحيح ADB عبر الشبكة",
                        Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                    )
                }
                InfoButton("خطوات إعداد التلفاز") { setupHelp = true }
            }
            ConnectionField(
                address, onAddress,
                if (wireless) "عنوان IP ومنفذ الربط" else tvAddress,
                if (wireless) pairingExample else addressExample, enabled,
            )
            if (wireless) {
                ConnectionField(pairingCode, onPairingCode, "رمز الربط", codeExample, enabled, digits = true)
                ConnectionField(port, onPort, "منفذ الاتصال", portExample, enabled, digits = true, optional = true)
            }
        }
    }
    Primary(
        if (guided) "اتصال وتثبيت" else "اتصال",
        enabled && address.isNotBlank() && (!guided || !wireless || pairingCode.length == 6),
        onConnect,
    )

    if (networkHelp) {
        AlertDialog(
            onDismissRequest = { networkHelp = false },
            title = { Text("شبكة الاتصال") },
            text = {
                Column(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    NetworkDiagram()
                    Text("الشبكة المحلية", style = MaterialTheme.typography.bodyMedium)
                    GuideStep(ConnectionIcon.Phone, "نقطة اتصال الهاتف", "بديل عند غياب شبكة مشتركة.")
                }
            },
            confirmButton = { TextButton({ networkHelp = false }) { Text("تم") } },
        )
    }
    if (setupHelp) ConnectionGuide(wireless) { setupHelp = false }
}

@Composable
private fun ConnectionMethod(
    label: String, icon: ConnectionIcon, selected: Boolean, enabled: Boolean, modifier: Modifier, onClick: () -> Unit,
) {
    val palette = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    Surface(
        modifier.clip(shape).selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onClick),
        color = if (selected) palette.secondaryContainer else palette.surface,
        contentColor = if (selected) palette.onSecondaryContainer else palette.onSurface,
        shape = shape,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) palette.primary else palette.outlineVariant),
    ) {
        Box(Modifier.fillMaxWidth().heightIn(min = 76.dp)) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                DiagramIcon(icon)
                Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            }
            if (selected) DiagramIcon(ConnectionIcon.Check, Modifier.align(Alignment.TopEnd).padding(6.dp).size(16.dp))
        }
    }
}

@Composable
private fun ConnectionField(
    value: String, onChange: (String) -> Unit, label: String, example: String,
    enabled: Boolean, digits: Boolean = false, optional: Boolean = false,
) {
    val type = MaterialTheme.typography
    OutlinedTextField(
        value, onChange, Modifier.fillMaxWidth(), enabled = enabled, singleLine = true,
        label = { Text(label) },
        placeholder = { Text(example, style = type.bodyMedium.copy(textDirection = TextDirection.Ltr), maxLines = 1) },
        supportingText = if (optional) ({ Text("اختياري", style = type.labelMedium) }) else null,
        textStyle = type.bodyLarge.copy(textDirection = TextDirection.Ltr),
        keyboardOptions = KeyboardOptions(keyboardType = if (digits) KeyboardType.Number else KeyboardType.Uri),
        shape = RoundedCornerShape(12.dp),
    )
}

@Composable
private fun ConnectionGuide(wireless: Boolean, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("على التلفاز") },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (wireless) {
                    GuideStep(ConnectionIcon.Switch, "خيارات المطوّر", "Wireless debugging")
                    GuideStep(ConnectionIcon.Code, "Pair device with pairing code", "عنوان IP ومنفذ الربط", pairingExample, codeExample)
                    GuideStep(ConnectionIcon.Tv, "Wireless debugging", "منفذ الاتصال (اختياري)", portExample)
                    Text(
                        "إذا غابت خيارات المطوّر، افتح «حول» واضغط على رقم الإصدار ٧ مرّات.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    GuideStep(ConnectionIcon.Switch, "تصحيح ADB عبر الشبكة", "مفعّل على التلفاز")
                    GuideStep(ConnectionIcon.Wifi, "إعدادات الشبكة", tvAddress, addressExample)
                    Text(
                        "لخيار «Wireless debugging»، اختر «رمز الربط».",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text("تم") } },
    )
}

@Composable
private fun GuideStep(
    icon: ConnectionIcon, title: String, subtitle: String, example: String? = null, code: String? = null,
) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DiagramIcon(icon)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium)
                if (example != null) {
                    GuideExample(example)
                }
                if (code != null) {
                    Text("رمز الربط", style = MaterialTheme.typography.bodyMedium)
                    GuideExample(code)
                }
            }
        }
    }
}

@Composable
private fun GuideExample(value: String) {
    val type = MaterialTheme.typography
    Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
            Text("مثال", style = type.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = type.bodyMedium.copy(textDirection = TextDirection.Ltr))
        }
    }
}

@Composable
private fun NetworkDiagram() {
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DiagramIcon(ConnectionIcon.Tv, Modifier.size(36.dp))
        DiagramIcon(ConnectionIcon.Link, Modifier.size(20.dp))
        DiagramIcon(ConnectionIcon.Wifi, Modifier.size(30.dp))
        DiagramIcon(ConnectionIcon.Link, Modifier.size(20.dp))
        DiagramIcon(ConnectionIcon.Phone, Modifier.size(30.dp))
    }
}

internal enum class ConnectionIcon { Tv, Wifi, Phone, Link, Code, Check, Switch, File }

@Composable
internal fun DiagramIcon(icon: ConnectionIcon, modifier: Modifier = Modifier.size(24.dp)) {
    val color = MaterialTheme.colorScheme.primary
    Canvas(modifier) {
        val unit = size.minDimension / 24f
        val stroke = unit * 1.65f
        fun point(x: Float, y: Float) = Offset(x * unit, y * unit)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
            drawLine(color, point(x1, y1), point(x2, y2), stroke, StrokeCap.Round)
        fun frame(x: Float, y: Float, width: Float, height: Float) =
            drawRoundRect(color, point(x, y), Size(width * unit, height * unit), CornerRadius(2f * unit), style = Stroke(stroke))

        when (icon) {
            ConnectionIcon.Tv -> {
                frame(2f, 4f, 20f, 13f)
                line(12f, 17f, 12f, 21f)
                line(8f, 21f, 16f, 21f)
            }
            ConnectionIcon.Phone -> {
                frame(6f, 2f, 12f, 20f)
                line(10f, 18.5f, 14f, 18.5f)
            }
            ConnectionIcon.Wifi -> {
                for (radius in listOf(10f, 6f, 2f)) {
                    drawArc(color, 225f, 90f, false, point(12f - radius, 17f - radius),
                        Size(2f * radius * unit, 2f * radius * unit), style = Stroke(stroke, cap = StrokeCap.Round))
                }
                drawCircle(color, unit, point(12f, 19f))
            }
            ConnectionIcon.Link -> {
                for (x in listOf(4f, 12f, 20f)) drawCircle(color, unit * 1.2f, point(x, 12f))
            }
            ConnectionIcon.Code -> {
                frame(2f, 5f, 20f, 14f)
                for (x in listOf(7f, 12f, 17f)) drawCircle(color, unit * 1.25f, point(x, 12f))
            }
            ConnectionIcon.Check -> {
                line(4f, 12f, 9f, 17f)
                line(9f, 17f, 20f, 6f)
            }
            ConnectionIcon.Switch -> {
                drawRoundRect(color, point(2f, 6f), Size(20f * unit, 12f * unit), CornerRadius(6f * unit), style = Stroke(stroke))
                drawCircle(color, 3.5f * unit, point(16f, 12f))
            }
            ConnectionIcon.File -> {
                frame(5f, 2f, 14f, 20f)
                line(9f, 9f, 15f, 9f)
                line(9f, 14f, 15f, 14f)
                line(9f, 18f, 12f, 18f)
            }
        }
    }
}
