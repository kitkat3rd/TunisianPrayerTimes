package com.tunisianprayertimes.mosqueadmin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp

@Composable
internal fun InstallerDiagram(kind: ConnectionIcon, caption: String, detail: String? = null) {
    val colors = MaterialTheme.colorScheme
    Surface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = colors.secondaryContainer,
        contentColor = colors.onSecondaryContainer,
    ) {
        Column(
            Modifier.padding(horizontal = 16.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DiagramIcon(ConnectionIcon.Phone, Modifier.size(34.dp))
                DiagramIcon(ConnectionIcon.Link, Modifier.size(18.dp))
                Surface(color = colors.surface, shape = RoundedCornerShape(12.dp)) {
                    DiagramIcon(kind, Modifier.padding(8.dp).size(28.dp))
                }
                DiagramIcon(ConnectionIcon.Link, Modifier.size(18.dp))
                DiagramIcon(ConnectionIcon.Tv, Modifier.size(38.dp))
            }
            Text(caption, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        }
    }
}

@Composable
internal fun TvMenuPreview(menu: String, selected: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier,
        color = colors.background,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                DiagramIcon(ConnectionIcon.Tv, Modifier.size(20.dp))
                Text(menu, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            }
            Surface(
                Modifier.fillMaxWidth(),
                color = colors.secondaryContainer,
                contentColor = colors.onSecondaryContainer,
                shape = RoundedCornerShape(8.dp),
            ) {
                Text(selected, Modifier.padding(8.dp), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
internal fun HotspotJoinGuide(hotspot: HotspotCredentials) {
    InstallerDiagram(ConnectionIcon.Wifi, "نقطة اتصال الهاتف", "شبكة محلية بلا إنترنت للتلفاز")
    TvMenuPreview("الشبكة والإنترنت على التلفاز", "Wi‑Fi")
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    Surface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("اسم الشبكة", style = type.labelLarge)
            Text(hotspot.name, style = type.titleMedium.copy(textDirection = TextDirection.Ltr))
            Text("كلمة المرور", Modifier.padding(top = 5.dp), style = type.labelLarge)
            Text(hotspot.password, style = type.titleMedium.copy(textDirection = TextDirection.Ltr))
        }
    }
}
