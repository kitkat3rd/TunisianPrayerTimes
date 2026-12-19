package com.tunisianprayertimes.mosqueadmin

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** A mosque: its settings for all its TVs, its TVs one by one, a new TV, its name and a new admin. */
@Composable
internal fun ColumnScope.MosquePage(model: AdminViewModel, busy: Boolean) {
    val mosque = model.currentMosque ?: return
    if (mosque.place.isNotEmpty()) Hint(mosque.place)
    Primary("إدارة المسجد", !busy, model::manageMosque)
    if (mosque.screens.size > 1) Hint("تختار عند كل تغيير: تلفازات المسجد كلّها، أو تلفازًا واحدًا.")
    Hint("التلفازات")
    ActionGroup {
        mosque.screens.forEachIndexed { index, tv ->
            if (index > 0) GroupDivider()
            val state = when (model.reachable[tv.pin]) {
                true -> "متصل"
                false -> "لا يجيب"
                null -> null
            }
            ListAction(mosque.labelOf(tv), !busy, ConnectionIcon.Tv, state) { model.open(tv) }
        }
        GroupDivider()
        ListAction("إضافة تلفاز لهذا المسجد", !busy) { model.beginSetup(null, mosque.key) }
    }
    ActionGroup {
        ListAction("اسم المسجد", !busy, action = model::chooseMosqueNameForMosque)
        GroupDivider()
        ListAction("إضافة مسؤول", !busy, ConnectionIcon.Code, action = model::inviteToMosque)
    }
}

/** During an install, when the phone knows mosques: the new TV joins one of them, or starts another. */
@Composable
internal fun ColumnScope.JoinMosquePage(model: AdminViewModel, busy: Boolean) {
    // null: «مسجد آخر».
    var chosen by rememberSaveable { mutableStateOf(model.joinChoices.firstOrNull()?.key) }
    Heading("لأيّ مسجد هذا التلفاز؟")
    model.joinChoices.forEach { mosque ->
        RadioChoice("${mosque.title} · ${mosque.countText}", chosen == mosque.key, enabled = !busy) { chosen = mosque.key }
    }
    RadioChoice("مسجد آخر", chosen == null, enabled = !busy) { chosen = null }
    Hint(
        if (chosen != null) "ينسخ الهاتف إعدادات المسجد من تلفاز آخر له: الموقع والاسم وأوقات الإقامة والإعلانات والمظهر."
        else "تختار موقع المسجد واسمه في الخطوة التالية.",
    )
    Primary("متابعة", !busy) { chosen?.let(model::joinMosque) ?: model.newMosque() }
}

/** Above the settings pages of a mosque with several TVs: save for all of them, or for one. */
@Composable
internal fun DashboardTargets(model: AdminViewModel, busy: Boolean) {
    val tv = model.current ?: return
    val mosque = model.mosques.firstOrNull { it.key == tv.mosqueKey }?.takeIf { it.screens.size > 1 } ?: return
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(model.dashboardForAll, { model.dashboardTarget(true, tv) }, { Text("كل تلفازات المسجد") }, enabled = !busy)
        mosque.screens.forEach { screen ->
            FilterChip(!model.dashboardForAll && screen.pin == tv.pin, { model.dashboardTarget(false, screen) },
                { Text(mosque.labelOf(screen)) }, enabled = !busy)
        }
    }
    if (model.dashboardForAll && model.missedTvs.isNotEmpty()) {
        Text(
            "لا يصل الحفظ إلى: ${model.missedTvs.joinToString("، ")}. شغّله وصِله بالشبكة نفسها.",
            Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium,
        )
    }
}

/** The TV's own label in its mosque: «قاعة الصلاة», «مصلى النساء». */
@Composable
internal fun ScreenLabelDialog(current: String, save: (String) -> Unit, dismiss: () -> Unit) {
    var label by rememberSaveable { mutableStateOf(current) }
    val clean = label.trim()
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text("اسم التلفاز") },
        text = {
            OutlinedTextField(label, { if (it.length <= 40) label = it }, singleLine = true,
                placeholder = { Text("مثل: مصلى النساء") })
        },
        confirmButton = {
            TextButton({ save(clean); dismiss() }, enabled = clean.isNotEmpty() && clean != current) { Text("حفظ") }
        },
        dismissButton = { TextButton(dismiss) { Text("إلغاء") } },
    )
}
