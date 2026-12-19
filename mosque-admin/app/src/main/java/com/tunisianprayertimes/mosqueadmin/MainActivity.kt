package com.tunisianprayertimes.mosqueadmin

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    private val model by viewModels<AdminViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.light(Color.Transparent.toArgb(), Color.Black.toArgb())
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        setContent { MosqueTheme { Admin(model) } }
    }
}

@Composable
private fun MosqueTheme(content: @Composable () -> Unit) {
    val font = remember {
        FontFamily(Font(R.font.readex_pro), Font(R.font.readex_pro, FontWeight.Medium),
            Font(R.font.readex_pro, FontWeight.SemiBold))
    }
    val base = Typography()
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFF1455B8), onPrimary = Color.White, background = Color(0xFFF2F5FA),
            surface = Color.White, onSurface = Color(0xFF15263D), onBackground = Color(0xFF15263D),
            surfaceVariant = Color(0xFFE8F0FF), onSurfaceVariant = Color(0xFF475A70),
            secondaryContainer = Color(0xFFE8F0FF), onSecondaryContainer = Color(0xFF164688),
            outline = Color(0xFF7C8FA7), outlineVariant = Color(0xFFDCE4EF),
            surfaceContainerHigh = Color.White,
        ),
        typography = Typography(
            headlineSmall = base.headlineSmall.copy(fontFamily = font, fontWeight = FontWeight.SemiBold),
            titleLarge = base.titleLarge.copy(fontFamily = font, fontWeight = FontWeight.SemiBold),
            titleMedium = base.titleMedium.copy(fontFamily = font),
            bodyLarge = base.bodyLarge.copy(fontFamily = font),
            bodyMedium = base.bodyMedium.copy(fontFamily = font),
            labelLarge = base.labelLarge.copy(fontFamily = font),
            labelMedium = base.labelMedium.copy(fontFamily = font),
        ),
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl, content = content)
    }
}

@Composable
private fun Admin(model: AdminViewModel) {
    val context = LocalContext.current
    var mode by rememberSaveable { mutableStateOf(DebugMode.FIRE_OR_NETWORK) }
    var address by rememberSaveable { mutableStateOf("") }
    var pairingCode by rememberSaveable { mutableStateOf("") }
    var port by rememberSaveable { mutableStateOf("") }
    var preferUpdate by rememberSaveable { mutableStateOf(true) }
    var info by remember { mutableStateOf<String?>(null) }
    val getApk = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(model::selectApk) }
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(model::previewRestore) }
    val saveBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json"), model::saveBackup)
    val requestLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (context.hasSetupLocationPermission()) model.detectLocation()
    }
    val requestHotspot = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (context.hasHotspotPermission()) model.startHotspot() else model.hotspotPermissionDenied()
    }
    val busy = model.working != null
    val screen = model.current
    val status = model.status
    val operation = model.working
    val inset = if (LocalConfiguration.current.screenWidthDp < 360) 12.dp else 20.dp
    val pageScroll = rememberScrollState()
    LaunchedEffect(model.page) { pageScroll.scrollTo(0) }
    LaunchedEffect(model.page, busy) {
        if (!busy && model.claimAutomaticLocation()) {
            if (context.hasSetupLocationPermission()) {
                model.detectLocation()
            } else if (model.claimLocationPermissionRequest()) {
                requestLocation.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            }
        }
    }
    fun pickTvApk() {
        getApk.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream"))
    }
    fun startSetup(target: SavedScreen?, update: Boolean = target == null) {
        model.beginSetup(target)
        preferUpdate = update
        mode = if (target == null) DebugMode.WIRELESS else DebugMode.FIRE_OR_NETWORK
        address = target?.endpoint?.host.orEmpty()
        pairingCode = ""
        port = ""
    }
    LaunchedEffect(model.backup) { if (model.backup != null) saveBackup.launch("mosque-tv.json") }
    BackHandler(enabled = model.page != Page.SCREENS, onBack = model::back)
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
            Header(model.page, screen?.name, model::back)
            if (operation != null) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(operation, Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodyMedium)
            }
            if (model.page == Page.DASHBOARD) {
                model.dashboard?.let { DashboardView(it, model.dashboardSection, Modifier.weight(1f).fillMaxWidth(), model::back) }
            } else {
                Column(
                    Modifier.weight(1f).align(Alignment.CenterHorizontally).widthIn(max = 620.dp).fillMaxWidth()
                        .verticalScroll(pageScroll).padding(horizontal = inset, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (model.page != Page.AUTHORIZE && model.page != Page.APPROVAL) AlertText(model.error)
                    when (model.page) {
                        Page.SCREENS -> {
                            if (model.screens.isNotEmpty()) {
                                ActionGroup {
                                    model.screens.forEachIndexed { index, saved ->
                                        if (index > 0) GroupDivider()
                                        ListAction(saved.name, !busy) { model.open(saved) }
                                    }
                                }
                            }
                            Primary("إضافة تلفاز جديد", enabled = !busy) { startSetup(null) }
                            Secondary("ربط تلفاز جاهز", enabled = !busy) { model.beginScan() }
                        }
                        Page.PREPARE_APK -> {
                            InstallerDiagram(ConnectionIcon.File, "ملف تطبيق التلفاز")
                            if (!busy) {
                                Primary("اختيار ملف APK", action = ::pickTvApk)
                                Secondary("إعادة البحث عن التطبيق", action = model::prepareApk)
                            }
                        }
                        Page.SETUP_NETWORK -> {
                            InstallerDiagram(
                                ConnectionIcon.Wifi, "ربط الهاتف بالتلفاز",
                                "بلا إنترنت على التلفاز",
                            )
                            if (model.cachedApkFallback) {
                                Text("التحديث غير متاح. ستُستخدم النسخة المحفوظة.", style = MaterialTheme.typography.bodyMedium)
                            }
                            Text(
                                "يُفعّل التثبيت البدء والتحديث التلقائيين، ويمنع السكون عند توصيل الكهرباء.",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Primary("إنشاء نقطة اتصال", !busy) {
                                if (context.hasHotspotPermission()) model.startHotspot()
                                else requestHotspot.launch(hotspotPermissions())
                            }
                            Secondary("استخدام شبكة مشتركة", !busy, model::continueToConnection)
                        }
                        Page.JOIN_HOTSPOT -> {
                            val credentials = model.hotspot
                            if (credentials == null) {
                                Primary("العودة إلى إعداد الشبكة", !busy, model::back)
                            } else {
                                HotspotJoinGuide(credentials)
                                Primary("اتّصل التلفاز بالشبكة", !busy, model::continueToConnection)
                            }
                        }
                        Page.CONNECT -> {
                            TvConnection(
                                mode = mode,
                                address = address,
                                pairingCode = pairingCode,
                                port = port,
                                enabled = !busy,
                                guided = model.guidedSetup,
                                onMode = {
                                    if (mode != it) {
                                        mode = it
                                        address = if (it == DebugMode.FIRE_OR_NETWORK) model.setupHost else ""
                                        port = ""
                                    }
                                },
                                onAddress = { address = it },
                                onPairingCode = { pairingCode = it.take(6) },
                                onPort = { port = it.take(5) },
                                onConnect = { model.connect(mode, address, pairingCode, port) },
                            )
                        }
                        Page.AUTHORIZE -> {
                            if (model.guidedSetup && model.fingerprint.isBlank()) {
                                InstallerDiagram(ConnectionIcon.Code, "ربط الهاتف بالتلفاز")
                            }
                            if (model.fingerprint.isNotBlank()) {
                                DebugApproval(model.fingerprint)
                            }
                            AlertText(model.error)
                            Secondary(if (busy) "إلغاء" else "العودة إلى الاتصال", action = model::back)
                        }
                        Page.INSTALL_TV -> {
                            InstallerDiagram(ConnectionIcon.File, "نقل التطبيق إلى التلفاز")
                            if (!busy && model.error != null) {
                                Primary("إعادة المحاولة", action = model::retryGuidedInstall)
                                if (model.television?.installed != null) {
                                    Secondary("فتح التطبيق المثبّت", action = model::launchAfterSetupWarning)
                                }
                                Secondary("العودة إلى الاتصال", action = model::back)
                            }
                        }
                        Page.APPLY -> {
                            if (operation == AdbSetup.RECONNECTING && model.fingerprint.isNotBlank()) {
                                DebugApproval(model.fingerprint)
                            } else model.television?.let { tv ->
                                val installed = tv.installed
                                val canDeliver = installed == null || installed.github || tv.allowsPlay
                                if (installed == null || !preferUpdate || !canDeliver) {
                                    Text("تفعيل البدء التلقائي ومنع السكون أثناء توصيل التلفاز بالكهرباء.")
                                    if (installed?.github != false) Text("السماح بتثبيت التحديثات تلقائيًا حيثما أمكن.")
                                }
                                val delivery = when {
                                    installed == null && model.setupApk != null -> "تثبيت التطبيق وتجهيز التلفاز"
                                    installed == null -> "تثبيت التطبيق"
                                    tv.allowsPlay -> "فتح Google Play للتحديث"
                                    else -> "تحديث تطبيق التلفاز"
                                }
                                if (installed == null || preferUpdate && canDeliver) {
                                    Primary(delivery, !busy, model::deliver)
                                    if (installed != null) Secondary("تجهيز التشغيل التلقائي", !busy, model::provision)
                                } else {
                                    Primary("تطبيق الإعدادات", !busy, model::provision)
                                    if (canDeliver) Secondary(delivery, !busy, model::deliver)
                                }
                                if (installed == null || installed.github) {
                                    val label = when {
                                        model.setupApk != null -> "تغيير ملف التطبيق"
                                        installed == null -> "اختيار ملف التطبيق"
                                        else -> "اختيار ملف التحديث"
                                    }
                                    Secondary(label, !busy, ::pickTvApk)
                                } else if (installed == TelevisionApp.PLAY && !tv.allowsPlay) {
                                    Text("فعّل Google Play على التلفاز للتحديث.")
                                }
                            }
                        }
                        Page.PLAY -> {
                            val install = model.television?.installed == null
                            Text(if (install) "اختر «تثبيت» في Google Play على التلفاز." else "اختر «تحديث» في Google Play على التلفاز.")
                            Primary("التحقّق من الإصدار", !busy, model::confirmPlay)
                            if (install) Secondary("اختيار ملف التطبيق", !busy, ::pickTvApk)
                            else Secondary("العودة إلى تطبيق الأوقات", !busy, model::endPlay)
                        }
                        Page.DISABLE_DEBUG -> {
                            if (model.guidedSetup) InstallerDiagram(ConnectionIcon.Check, "تطبيق التلفاز جاهز")
                            Heading("أوقف تصحيح الأخطاء من التلفاز") {
                                info = "من «خيارات المطوّر»، أوقف خيار التصحيح الذي فعّلته. إذا استخدمت رمز الربط، أزل ربط الهاتف أولًا."
                            }
                            AlertText(model.provisionNotice)
                            if (model.guidedSetup) {
                                Primary("ربط الإدارة بعد إيقاف التصحيح", !busy, model::debugDisabled)
                                Secondary("إنهاء من دون ربط الإدارة", !busy, model::finishGuidedSetup)
                            } else {
                                Text("تظلّ إعدادات التشغيل محفوظة. يُغلق اتصال ضبط الجهاز.")
                                Primary("متابعة بعد الإيقاف", !busy, model::debugDisabled)
                            }
                        }
                        Page.SCAN -> ScanPage(firstStart = model.pairingAfterSetup, onScan = model::scan)
                        Page.APPROVAL -> {
                            Heading("وافق من التلفاز")
                            Text(model.approvalCode, style = MaterialTheme.typography.headlineSmall.copy(textDirection = TextDirection.Ltr))
                            Text("طابق الرمز ثم اختر «السماح بالإدارة» على التلفاز.")
                            AlertText(model.error)
                            Secondary(if (busy) "إلغاء" else "مسح رمز جديد", action = model::back)
                        }
                        Page.SCREEN -> if (screen != null) {
                            if (model.guidedSetup) Secondary("إنهاء الإعداد", !busy, model::finishGuidedSetup)
                            ScreenDetails(
                                status = status,
                                busy = busy,
                                manage = model::manage,
                                beginTest = model::beginRestartTest,
                                setup = { startSetup(screen) },
                                update = { model.showUpdate() },
                                reconnect = model::refresh,
                                save = model::readBackup,
                                restore = { openBackup.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                                forget = model::forget,
                            )
                        }
                        Page.UPDATE -> {
                            val tvUpdate = model.updateInfo
                            if (tvUpdate != null) {
                                if (tvUpdate.versionName.isNotBlank()) Heading("الإصدار ${tvUpdate.versionName}")
                                if (tvUpdate.message.isNotBlank()) Text(tvUpdate.message)
                                if (tvUpdate.edition.github && screen != null) {
                                    if (tvUpdate.acceptsUpdateFile) {
                                        Primary("تحديث من ملف", !busy, ::pickTvApk)
                                    } else {
                                        Primary("الاتصال بالتلفاز", !busy) { startSetup(screen, update = true) }
                                    }
                                    Secondary("البحث عن تحديث", !busy) { model.showUpdate(start = true) }
                                } else if (tvUpdate.canOpenPlay) {
                                    Primary("فتح Google Play على التلفاز", !busy) { model.showUpdate(start = true) }
                                }
                                if (tvUpdate.edition == TelevisionApp.PLAY && !tvUpdate.canOpenPlay && screen != null) {
                                    Primary("الاتصال بالتلفاز", !busy) { startSetup(screen, update = true) }
                                }
                                if (tvUpdate.canRequest) TextButton({ model.showUpdate() }, enabled = !busy) {
                                    Text("التحقّق من الإصدار")
                                }
                            } else if (model.error != null) {
                                Primary("إعادة المحاولة", !busy) { model.showUpdate() }
                            }
                        }
                        Page.LOCATION -> {
                            model.locationSuggestion?.let { suggestion ->
                                Heading("${suggestion.place.name} · ${suggestion.place.governorate}") {
                                    info = "يبحث الهاتف محليًا. عند الحفظ يصل إلى التلفاز اسم المسجد والمعتمدية. بيانات المساجد © مساهمو OpenStreetMap."
                                }
                                LocationFields(suggestion, model.locationName, !busy, model::editLocationName, model::saveLocation)
                            }
                            Secondary("اختيار الموقع يدويًا", !busy || model.findingLocation, model::manualLocation)
                        }
                        Page.RESTART -> {
                            if (model.restartResult) {
                                Heading("ظهرت المواقيت تلقائيًا بعد إعادة التشغيل")
                                Primary("إدارة التلفاز", !busy, model::manage)
                            } else {
                                Heading("اختبار التشغيل التلقائي") {
                                    info = "من إعدادات التلفاز، ابحث عن «إعادة التشغيل» في «النظام» أو «حول»."
                                }
                                Text("أعد تشغيل التلفاز وانتظر ظهور المواقيت تلقائيًا.")
                                Primary("التحقّق من التشغيل", !busy, model::checkRestart)
                            }
                        }
                        Page.FINISH_SETUP -> {
                            InstallerDiagram(ConnectionIcon.Check, "تم تجهيز تطبيق التلفاز")
                            if (model.usedSetupHotspot) {
                                TvMenuPreview("إذا بقي التلفاز دون اتصال", "اختر شبكته السابقة من إعدادات Wi‑Fi")
                            }
                            Primary("تم", !busy, model::leaveFinishedSetup)
                        }
                        Page.DASHBOARD -> Unit
                    }
                }
            }
        }
    }
    info?.let { explanation ->
        AlertDialog(onDismissRequest = { info = null },
            text = { Text(explanation, Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = { TextButton({ info = null }) { Text("حسنًا") } })
    }
    model.restore?.let { draft ->
        AlertDialog(
            onDismissRequest = model::dismissRestore,
            title = { Text("معاينة الاستعادة") },
            text = {
                Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    draft.lines.ifEmpty { listOf("لا تغييرات") }.forEach { Text(it) }
                }
            },
            confirmButton = {
                if (draft.accepted) TextButton(model::applyRestore) { Text("تطبيق على التلفاز") }
                else TextButton(model::dismissRestore) { Text("حسنًا") }
            },
            dismissButton = { if (draft.accepted) TextButton(model::dismissRestore) { Text("إلغاء") } },
        )
    }
}

@Composable
private fun Header(page: Page, name: String?, back: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            if (page == Page.SCREENS) {
                Image(painterResource(R.drawable.ic_mosque_screen), null, Modifier.padding(end = 8.dp).size(34.dp))
            } else {
                IconButton(back, Modifier.semantics { contentDescription = "رجوع" }) { Text("→", style = MaterialTheme.typography.titleMedium) }
            }
            val title = when (page) {
                Page.SCREEN, Page.RESTART, Page.DASHBOARD -> name ?: "تلفاز المسجد"
                Page.PREPARE_APK -> "إضافة تلفاز جديد"
                Page.SETUP_NETWORK -> "طريقة الاتصال"
                Page.JOIN_HOTSPOT -> "اتصال التلفاز بالشبكة"
                Page.CONNECT -> "الاتصال بالتلفاز"
                Page.INSTALL_TV -> "تثبيت التطبيق"
                Page.FINISH_SETUP -> "إنهاء الإعداد"
                Page.APPLY -> "التلفاز"
                Page.PLAY -> "Google Play"
                Page.UPDATE -> "تحديث التطبيق"
                Page.LOCATION -> "موقع المسجد"
                else -> "تلفاز المسجد"
            }
            Text(title, Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun LocationFields(
    suggestion: LocationSuggestion,
    name: String,
    enabled: Boolean,
    rename: (String) -> Unit,
    save: (Boolean) -> Unit,
) {
    var showNearby by remember(suggestion) { mutableStateOf(suggestion.proposedName.isBlank()) }
    var shareLocation by remember(suggestion) { mutableStateOf(false) }
    val canShareLocation = suggestion.report(name) != null
    OutlinedTextField(
        value = name,
        onValueChange = rename,
        modifier = Modifier.fillMaxWidth(),
        label = { Text("اسم المسجد (اختياري)") },
        enabled = enabled,
        maxLines = 2,
    )
    if (suggestion.nearby.isNotEmpty()) {
        TextButton(onClick = { showNearby = !showNearby }, enabled = enabled) {
            Text(if (showNearby) "إخفاء المساجد القريبة" else "مساجد قريبة")
        }
        if (showNearby) suggestion.nearby.forEach { mosque ->
            RadioChoice("${mosque.name} · ${mosque.distanceMetres} م", name == mosque.name, enabled = enabled) {
                rename(mosque.name)
                showNearby = false
            }
        }
    }
    Text("ستُعرض أوقات إقامة افتراضية حتى يضبطها المسجد.")
    if (suggestion.setupPoint != null) {
        val checked = shareLocation && canShareLocation
        val canToggle = enabled && canShareLocation
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .toggleable(checked, enabled = canToggle, role = Role.Checkbox) { shareLocation = it }
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked, onCheckedChange = null, enabled = canToggle)
            Text("إرسال اسم المسجد وموقع الهاتف إلى فريق التطبيق", Modifier.weight(1f))
        }
    }
    Primary("حفظ موقع المسجد", enabled) { save(shareLocation && canShareLocation) }
}

@Composable
private fun ColumnScope.ScreenDetails(
    status: ScreenStatus?, busy: Boolean, manage: () -> Unit, beginTest: () -> Unit,
    setup: () -> Unit, update: () -> Unit, reconnect: () -> Unit, save: () -> Unit, restore: () -> Unit, forget: () -> Unit,
) {
    var confirmingRemoval by remember { mutableStateOf(false) }
    if (status == null) {
        Primary("إعادة الاتصال", !busy, reconnect)
    } else {
        Primary(if (status.configured) "إدارة التلفاز" else "اختيار موقع المسجد", !busy, manage)
        if (status.configured && status.automaticStartup && status.canStart) {
            Text("بدأ عرض المواقيت تلقائيًا بعد آخر تشغيل.", Modifier.padding(horizontal = 4.dp),
                style = MaterialTheme.typography.bodyMedium, color = Color(0xFF17613E))
        }
        if (!status.canStart) Text("قد تحتاج إلى فتح التطبيق يدويًا بعد انقطاع الكهرباء.")
    }
    ActionGroup {
        if (status?.configured == true && status.canStart) {
            ListAction("اختبار التشغيل التلقائي", !busy, beginTest)
            GroupDivider()
        }
        if (status != null) {
            ListAction("تحديث التطبيق", !busy, update)
            GroupDivider()
        }
        ListAction("تجهيز التشغيل التلقائي", !busy, setup)
    }
    if (status?.configured == true) {
        ActionGroup {
            ListAction("حفظ نسخة من الإعدادات", !busy, save)
            GroupDivider()
            ListAction("استعادة نسخة من الإعدادات", !busy, restore)
        }
    }
    TextButton({ confirmingRemoval = true }, enabled = !busy) {
        Text("إلغاء ربط الهاتف", color = MaterialTheme.colorScheme.error)
    }
    if (confirmingRemoval) {
        AlertDialog(onDismissRequest = { confirmingRemoval = false },
            text = { Text("ستحتاج إلى موافقة من التلفاز لربط الهاتف مجددًا.") },
            confirmButton = { TextButton({ confirmingRemoval = false; forget() }) { Text("إلغاء الربط") } },
            dismissButton = { TextButton({ confirmingRemoval = false }) { Text("رجوع") } },
        )
    }
}

@Composable
private fun ScanPage(firstStart: Boolean, onScan: (String) -> Unit) {
    val context = LocalContext.current
    var permitted by remember { mutableStateOf(context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var cameraFailed by remember { mutableStateOf(false) }
    var manual by rememberSaveable { mutableStateOf(false) }
    var code by rememberSaveable { mutableStateOf("") }
    var showingGuide by rememberSaveable { mutableStateOf(false) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permitted = it }
    Heading("امسح رمز الربط من التلفاز") { showingGuide = true }
    if (permitted && !cameraFailed && !manual) {
        Box(Modifier.fillMaxWidth().heightIn(min = 250.dp, max = 370.dp)) {
            CodeScanner(Modifier.fillMaxSize(), { if (!showingGuide) onScan(it) }) { cameraFailed = true }
        }
    }
    if (!permitted && !manual) Primary("فتح الكاميرا") { camera.launch(Manifest.permission.CAMERA) }
    if (cameraFailed) Text("تعذّر فتح الكاميرا.")
    if (manual) {
        TechField(code, { code = it.take(200) }, "رمز الربط")
        Primary("ربط التلفاز", code.isNotBlank()) { onScan(code) }
    }
    TextButton({ manual = !manual }) { Text(if (manual) "المسح بالكاميرا" else "لصق رمز الربط") }
    if (showingGuide) PairingGuide(firstStart) { showingGuide = false }
}

@Composable
private fun Heading(label: String, help: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        if (help != null) InfoButton(label, help)
    }
}

@Composable
internal fun InfoButton(label: String, action: () -> Unit) {
    IconButton(action, Modifier.semantics { contentDescription = "معلومات عن $label" }) {
        Text("ⓘ", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun DebugApproval(fingerprint: String) {
    Heading("السماح بالاتصال من التلفاز")
    Text("طابق الرمز ثم اختر «Allow» أو «سماح». اترك السماح الدائم غير محدّد.")
    val halves = fingerprint.split(':').chunked(8).joinToString("\n") { it.joinToString(":\u200B") }
    Text(halves, style = MaterialTheme.typography.bodyMedium.copy(
        textDirection = TextDirection.Ltr, fontFamily = FontFamily.Monospace),
    )
    Text("يمنح الاتصال الهاتف صلاحية ضبط إعدادات الجهاز.")
}

@Composable
internal fun Primary(label: String, enabled: Boolean = true, action: () -> Unit) {
    Button(action, Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = enabled, shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
        Text(label, textAlign = TextAlign.Center)
    }
}

@Composable
private fun Secondary(label: String, enabled: Boolean = true, action: () -> Unit) {
    FilledTonalButton(action, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = enabled, shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)) {
        Text(label, textAlign = TextAlign.Center)
    }
}

@Composable
private fun ActionGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), content = content,
    )
}

@Composable
private fun ListAction(label: String, enabled: Boolean, action: () -> Unit) {
    val ink = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.55f)
    Surface(onClick = action, enabled = enabled, color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), color = ink, style = MaterialTheme.typography.titleMedium)
            Text("‹", Modifier.padding(start = 12.dp).clearAndSetSemantics {}, color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.titleLarge.copy(textDirection = TextDirection.Ltr))
        }
    }
}

@Composable
private fun GroupDivider() {
    HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun RadioChoice(label: String, selected: Boolean, enabled: Boolean = true, action: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = action),
        verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected, onClick = null, enabled = enabled, modifier = Modifier.padding(horizontal = 14.dp))
        Text(label, Modifier.weight(1f).padding(end = 14.dp, top = 8.dp, bottom = 8.dp))
    }
}

@Composable
private fun TechField(value: String, change: (String) -> Unit, label: String, digits: Boolean = false) {
    OutlinedTextField(
        value, change, Modifier.fillMaxWidth(), singleLine = true, label = { Text(label) },
        textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
        keyboardOptions = KeyboardOptions(keyboardType = if (digits) KeyboardType.Number else KeyboardType.Uri),
    )
}

@Composable
private fun AlertText(message: String?) {
    if (message != null) Text(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyLarge)
}
