package com.tunisianprayertimes.mosqueadmin

import android.Manifest
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

@Composable
internal fun ColumnScope.AdminPage(model: AdminViewModel, busy: Boolean) {
    when (model.page) {
        Page.INVITE -> InvitePage(model, busy)
        Page.ADMINS -> AdminsPage(model, busy)
        Page.SCAN -> ScanPage(model, busy)
        Page.APPROVAL -> {
            Heading("وافق من التلفاز")
            if (model.approvalCode.isNotBlank()) {
                Text(
                    model.approvalCode, Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.displaySmall.copy(textDirection = TextDirection.Ltr), fontWeight = FontWeight.SemiBold,
                )
                Lead("على التلفاز رسالة فيها الرقم نفسه. اختر «السماح بالإدارة».")
            }
            if (busy) StatusPill("ننتظر موافقة التلفاز…")
            AlertText(model.error)
            Secondary(if (busy) "إلغاء" else "مسح رمز آخر", action = model::back)
        }
        else -> Unit
    }
}

@Composable
private fun ColumnScope.InvitePage(model: AdminViewModel, busy: Boolean) {
    val invite = model.invite
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(invite) {
        while (invite != null) {
            now = SystemClock.elapsedRealtime()
            delay(1_000)
        }
    }
    Heading("إضافة مسؤول")
    val left = invite?.let { it.expiresAt - now } ?: 0L
    when {
        invite == null -> {
            if (busy) StatusPill("نجهّز الرمز…")
            AlertText(model.error)
            if (!busy && model.error != null) Primary("إعادة المحاولة", action = model::inviteAdmin)
        }
        left <= 0 -> {
            Lead("انتهت صلاحية الرمز.")
            Primary("رمز جديد", !busy, model::inviteAdmin)
        }
        else -> {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                QrImage(invite.code, Modifier.widthIn(max = 280.dp).fillMaxWidth().aspectRatio(1f))
            }
            Lead("يفتح المسؤول الجديد تطبيق «تلفاز المسجد» في هاتفه، ويختار «الانضمام إلى إدارة تلفاز»، ثم يمسح هذا الرمز.")
            when {
                invite.hosted -> CheckLine(ItemState.DONE, "يتصل هاتفه بشبكة هاتفك بهذا الرمز نفسه، ثم يصبح مسؤولًا. ويُنشئ هاتفه الشبكة نفسها حين يأتي وحده.")
                invite.network != null -> CheckLine(ItemState.DONE, "يجب أن يكون هاتفه متصلًا بشبكة «${invite.network}».")
                else -> CheckLine(ItemState.DONE, "يجب أن يكون هاتفه متصلًا بنقطة اتصال هاتفك: يمسح أولًا رمزها من صفحة نقطة الاتصال في هاتفك، ثم هذا الرمز.")
            }
            Hint("لا يحتاج ذلك إلى التلفاز. يصلح الرمز لهاتف واحد.")
            StatusPill("صالح ${minutes(((left + 59_999) / 60_000).toInt())}")
        }
    }
}

/** "for N minutes" with Arabic's number forms. */
private fun minutes(count: Int): String = when {
    count <= 1 -> "لمدة دقيقة واحدة"
    count == 2 -> "لمدة دقيقتين"
    count <= 10 -> "لمدة $count دقائق"
    else -> "لمدة $count دقيقة"
}

@Composable
private fun ColumnScope.AdminsPage(model: AdminViewModel, busy: Boolean) {
    var removing by remember { mutableStateOf<Admin?>(null) }
    Heading("المسؤولون")
    Hint("كل مسؤول يستطيع إدارة التلفاز وإضافة مسؤول آخر.")
    if (model.admins.isNotEmpty()) ActionGroup {
        model.admins.forEachIndexed { index, admin ->
            if (index > 0) GroupDivider()
            Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (admin.you) "${admin.name} · أنت" else admin.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        when (admin.via) {
                            "install" -> "ركّب التلفاز"
                            "admin" -> admin.addedBy?.let { "أضافه $it" } ?: "أضافه مسؤول"
                            else -> "رُبط من التلفاز"
                        },
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton({ removing = admin }, enabled = !busy) {
                    Text(if (admin.you) "إلغاء ربط هاتفي" else "إزالة", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
    AlertText(model.error)
    Primary("إضافة مسؤول", !busy, model::inviteAdmin)
    removing?.let { admin ->
        AlertDialog(
            onDismissRequest = { removing = null },
            text = {
                Text(if (admin.you) "لن يستطيع هاتفك إدارة التلفاز حتى يضيفه مسؤول آخر."
                    else "لن يستطيع ${admin.name} إدارة التلفاز.")
            },
            confirmButton = {
                TextButton({
                    removing = null
                    model.removeAdmin(admin)
                }) { Text(if (admin.you) "إلغاء الربط" else "إزالة", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton({ removing = null }) { Text("رجوع") } },
        )
    }
}

@Composable
private fun ColumnScope.ScanPage(model: AdminViewModel, busy: Boolean) {
    val context = LocalContext.current
    var permitted by remember { mutableStateOf(context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var cameraFailed by remember { mutableStateOf(false) }
    var manual by rememberSaveable { mutableStateOf(false) }
    var code by rememberSaveable { mutableStateOf("") }
    var help by rememberSaveable { mutableStateOf(false) }
    var tvGuide by rememberSaveable { mutableStateOf(false) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permitted = it }
    // Joining another phone's hotspot asks for the Wi-Fi permission first (location before Android 13).
    var pendingWifi by remember { mutableStateOf<String?>(null) }
    val wifiPermission = if (android.os.Build.VERSION.SDK_INT >= 33) Manifest.permission.NEARBY_WIFI_DEVICES
        else if (android.os.Build.VERSION.SDK_INT >= 29) Manifest.permission.ACCESS_FINE_LOCATION else null
    val askWifi = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        pendingWifi?.let(model::scan)
        pendingWifi = null
    }
    fun handle(text: String) {
        val needs = wifiPermission != null && text.trim().lines().any { WifiCode.parse(it.trim()) != null } &&
            context.checkSelfPermission(wifiPermission) != PackageManager.PERMISSION_GRANTED
        if (needs && pendingWifi == null) {
            pendingWifi = text
            askWifi.launch(wifiPermission)
        } else if (!needs) model.scan(text)
    }
    Heading("امسح رمز المسؤول") { help = true }
    Lead("اطلب من أحد مسؤولي التلفاز أن يختار «إضافة مسؤول» في هاتفه، ثم امسح الرمز الظاهر فيه.")
    model.joinedNetwork?.let { CheckLine(ItemState.DONE, "هاتفك متصل بنقطة الاتصال «$it». امسح الآن رمز المسؤول.") }
    if (permitted && !cameraFailed && !manual) {
        Box(Modifier.fillMaxWidth().heightIn(min = 250.dp, max = 370.dp)) {
            CodeScanner(Modifier.fillMaxSize(), { if (!help && !tvGuide) handle(it) }) { cameraFailed = true }
        }
    }
    if (!permitted && !manual) Primary("فتح الكاميرا") { camera.launch(Manifest.permission.CAMERA) }
    if (cameraFailed) Hint("تعذّر فتح الكاميرا.")
    if (busy) StatusPill(model.working ?: "")
    AlertText(model.error)
    if (manual) {
        TechField(code, { code = it.take(300) }, "الرمز")
        Primary("متابعة", !busy && code.isNotBlank()) { handle(code) }
    }
    Quiet(if (manual) "المسح بالكاميرا" else "لصق الرمز") { manual = !manual }
    if (help) AlertDialog(
        onDismissRequest = { help = false },
        title = { Text("الانضمام إلى إدارة تلفاز") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CheckLine(ItemState.WAITING, "يجب أن يكون هاتفك على الشبكة نفسها التي يتصل بها التلفاز.")
                CheckLine(ItemState.WAITING, "لا يوجد راوتر في المسجد؟ امسح أولًا رمز نقطة الاتصال من صفحة نقطة الاتصال في هاتف المسؤول، ثم رمز المسؤول.")
                CheckLine(ItemState.WAITING, "لا يوجد مسؤول قريب؟ يمكن عرض رمز على التلفاز نفسه بجهاز التحكم، ويوافق عليه من يقف أمام التلفاز.")
            }
        },
        confirmButton = { TextButton({ help = false }) { Text("حسنًا") } },
        dismissButton = {
            TextButton({
                help = false
                tvGuide = true
            }) { Text("عرض الرمز على التلفاز") }
        },
    )
    if (tvGuide) PairingGuide(startWithSetup = false) { tvGuide = false }
}
