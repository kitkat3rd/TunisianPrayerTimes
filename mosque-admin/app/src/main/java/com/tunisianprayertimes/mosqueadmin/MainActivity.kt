package com.tunisianprayertimes.mosqueadmin

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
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
            displaySmall = base.displaySmall.copy(fontFamily = font),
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

private val setupPages = setOf(
    Page.NETWORK, Page.ROUTER, Page.HOTSPOT, Page.FOUND, Page.UNLOCK, Page.ALLOW, Page.CODE, Page.MANUAL,
    Page.INSTALL, Page.FINAL, Page.DONE, Page.DISABLE_DEBUG,
)
private val adminPages = setOf(Page.SCAN, Page.APPROVAL, Page.ADMINS, Page.INVITE)
/** Pages that show the error next to their own retry button; the others show it at the top. */
private val pagesShowingErrors = setOf(
    Page.ALLOW, Page.CODE, Page.MANUAL, Page.INSTALL, Page.FINAL,
    Page.SCAN, Page.APPROVAL, Page.ADMINS, Page.INVITE,
)

@Composable
private fun Admin(model: AdminViewModel) {
    val context = LocalContext.current
    var preferUpdate by rememberSaveable { mutableStateOf(false) }
    var info by remember { mutableStateOf<String?>(null) }
    val getApk = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(model::selectApk) }
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(model::previewRestore) }
    val saveBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json"), model::saveBackup)
    val requestLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (context.hasSetupLocationPermission() && model.page == Page.LOCATION) model.detectLocation()
    }
    val locationPermissions = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
    val busy = model.working != null
    val screen = model.current
    val inset = if (LocalConfiguration.current.screenWidthDp < 360) 12.dp else 20.dp
    val pageScroll = rememberScrollState()
    LaunchedEffect(model.page) { pageScroll.scrollTo(0) }
    LaunchedEffect(model.page, busy) {
        if (!busy && model.claimAutomaticLocation()) {
            if (context.hasSetupLocationPermission()) {
                model.detectLocation()
            } else if (model.claimLocationPermissionRequest()) {
                requestLocation.launch(locationPermissions)
            }
        }
    }
    // The Wi-Fi's name needs the location permission, which the mosque's location needs anyway.
    LaunchedEffect(model.page) {
        if (model.page == Page.ROUTER && !context.hasSetupLocationPermission() && model.claimLocationPermissionRequest()) {
            requestLocation.launch(locationPermissions)
        }
    }
    // A TV in a mosque without a router: this phone remakes its network, which Android asks permission for.
    val askOwnNetwork = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (model.page == Page.SCREEN) model.refresh()
    }
    var ownNetworkAsked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(model.page, screen?.network) {
        if (model.page == Page.SCREEN && screen?.network != null && !context.hasOwnNetworkPermission() && !ownNetworkAsked) {
            ownNetworkAsked = true
            askOwnNetwork.launch(ownNetworkPermission())
        }
    }
    fun pickTvApk() {
        getApk.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream"))
    }
    LaunchedEffect(model.backup) { if (model.backup != null) saveBackup.launch("mosque-tv.json") }
    BackHandler(enabled = model.page != Page.SCREENS, onBack = model::back)
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
            Header(model, screen?.name)
            if (busy) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(model.working.orEmpty(), Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodyMedium)
            }
            if (model.page == Page.DASHBOARD) {
                DashboardTargets(model, busy)
                model.dashboard?.let { proxy ->
                    // A new proxy (another TV, or all of them) loads the pages again.
                    key(proxy) { DashboardView(proxy, model.dashboardSection, Modifier.weight(1f).fillMaxWidth(), model::back) }
                }
            } else {
                Column(
                    Modifier.weight(1f).align(Alignment.CenterHorizontally).widthIn(max = 620.dp).fillMaxWidth()
                        .verticalScroll(pageScroll).padding(horizontal = inset, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    val page = model.page
                    val ownErrors = page in pagesShowingErrors
                    if (!ownErrors) AlertText(model.error)
                    when {
                        page == Page.SCREENS -> Home(model, busy)
                        page == Page.MOSQUE -> MosquePage(model, busy)
                        page == Page.JOIN_MOSQUE -> JoinMosquePage(model, busy)
                        page in setupPages -> SetupPage(model, busy, ::pickTvApk)
                        page in adminPages -> AdminPage(model, busy)
                        page == Page.SCREEN && screen != null -> ScreenDetails(
                            model, busy,
                            repair = {
                                preferUpdate = false
                                model.beginSetup(screen)
                            },
                            restore = { openBackup.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                        )
                        page == Page.APPLY -> ApplyPage(model, busy, preferUpdate, ::pickTvApk)
                        page == Page.PLAY -> {
                            val install = model.television?.installed == null
                            Lead(if (install) "اختر «تثبيت» في Google Play على التلفاز." else "اختر «تحديث» في Google Play على التلفاز.")
                            Primary("التحقّق من الإصدار", !busy, model::confirmPlay)
                            if (install) Secondary("اختيار ملف التطبيق", !busy, ::pickTvApk)
                            else Secondary("العودة إلى تطبيق الأوقات", !busy, model::endPlay)
                        }
                        page == Page.UPDATE -> UpdatePage(model, busy, ::pickTvApk) {
                            preferUpdate = true
                            screen?.let(model::beginSetup)
                        }
                        page == Page.LOCATION -> LocationPage(model, busy) { info = it }
                        page == Page.RESTART -> {
                            if (model.restartResult) {
                                StatusPill("ظهرت المواقيت وحدها بعد إعادة التشغيل.", waiting = false)
                                Primary("إدارة التلفاز", !busy, model::manage)
                            } else {
                                Heading("تجربة التلفاز بعد انقطاع الكهرباء")
                                TvBoardPicture()
                                Lead("أطفئ التلفاز من زر الكهرباء، ثم شغّله، ولا تلمس جهاز التحكم.")
                                Primary("التحقّق من ظهور المواقيت", !busy, model::checkRestart)
                            }
                        }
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
private fun Header(model: AdminViewModel, name: String?) {
    val page = model.page
    Surface(color = MaterialTheme.colorScheme.surface) {
        Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            if (page == Page.SCREENS) {
                Image(painterResource(R.drawable.ic_mosque_screen), null, Modifier.padding(end = 8.dp).size(34.dp))
            } else {
                IconButton(model::back, Modifier.semantics { contentDescription = "رجوع" }) { Text("→", style = MaterialTheme.typography.titleMedium) }
            }
            val title = when (page) {
                Page.SCREENS -> "تلفاز المسجد"
                Page.SCAN, Page.APPROVAL -> "الانضمام إلى إدارة تلفاز"
                Page.APPLY, Page.PLAY -> "التلفاز"
                Page.JOIN_MOSQUE -> "إضافة تلفاز جديد"
                Page.MOSQUE -> model.currentMosque?.title ?: "تلفاز المسجد"
                Page.SCREEN, Page.ADMINS, Page.UPDATE -> model.current?.let { tv -> model.mosques.firstOrNull { it.key == tv.mosqueKey }?.labelOf(tv) } ?: name ?: "تلفاز المسجد"
                in setupPages -> if (model.guidedSetup || page == Page.DONE) {
                    if (page == Page.DONE) name ?: "تلفاز المسجد" else "إضافة تلفاز جديد"
                } else "إصلاح التلفاز"
                else -> name ?: "تلفاز المسجد"
            }
            Text(title, Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun ColumnScope.Home(model: AdminViewModel, busy: Boolean) {
    ChoiceCard(ConnectionIcon.Tv, "إضافة تلفاز جديد", "يثبّت هاتفك تطبيق المواقيت على التلفاز ويضبطه.", enabled = !busy) {
        model.beginSetup(null)
    }
    ChoiceCard(ConnectionIcon.People, "الانضمام إلى إدارة تلفاز", "امسح الرمز من هاتف مسؤول آخر.", enabled = !busy) {
        model.beginScan()
    }
    val mosques = model.mosques
    if (mosques.isNotEmpty()) {
        Hint("مساجدي")
        ActionGroup {
            mosques.forEachIndexed { index, mosque ->
                if (index > 0) GroupDivider()
                val detail = listOf(mosque.place, mosque.countText).filter(String::isNotBlank).joinToString(" · ")
                ListAction(mosque.title, !busy, ConnectionIcon.Tv, detail) { model.openMosque(mosque.key) }
            }
        }
    }
}

@Composable
private fun ColumnScope.ScreenDetails(model: AdminViewModel, busy: Boolean, repair: () -> Unit, restore: () -> Unit) {
    val status = model.status
    var confirmingRemoval by remember { mutableStateOf(false) }
    if (model.justJoined && status != null) StatusPill("أصبحت من مسؤولي تلفاز «${model.current?.name.orEmpty()}».", waiting = false)
    if (status == null) {
        if (!busy) Hint("صِل هاتفك بالشبكة التي يتصل بها التلفاز، وتأكّد أن التلفاز يعمل.")
        Primary("إعادة الاتصال", !busy, model::refresh)
    } else {
        Primary(if (status.configured) "إدارة التلفاز" else "اختيار موقع المسجد", !busy, model::manage)
        if (status.configured && status.automaticStartup && status.canStart) {
            StatusPill("بدأ عرض المواقيت وحده بعد آخر تشغيل.", waiting = false)
        }
        if (!status.canStart) {
            Hint("قد تحتاج إلى فتح التطبيق بجهاز التحكم بعد انقطاع الكهرباء. اختر «إصلاح التشغيل التلقائي».")
        }
    }
    val tv = model.current
    val mosque = tv?.let { model.mosques.firstOrNull { group -> group.key == it.mosqueKey } }
    var renaming by remember { mutableStateOf(false) }
    if (status != null && tv != null && mosque != null) ActionGroup {
        ListAction("اسم التلفاز", !busy, ConnectionIcon.Tv, mosque.labelOf(tv)) { renaming = true }
        GroupDivider()
        ListAction("المسؤولون", !busy, ConnectionIcon.People, action = model::openAdmins)
    }
    if (renaming && tv != null && mosque != null) ScreenLabelDialog(mosque.labelOf(tv), model::renameScreen) { renaming = false }
    ActionGroup {
        if (status?.configured == true && status.canStart) {
            ListAction("تجربة التلفاز بعد انقطاع الكهرباء", !busy, ConnectionIcon.Restart, action = model::beginRestartTest)
            GroupDivider()
        }
        if (status != null) {
            ListAction("تحديث التطبيق", !busy, ConnectionIcon.File) { model.showUpdate() }
            GroupDivider()
        }
        ListAction("إصلاح التشغيل التلقائي", !busy, ConnectionIcon.Switch, "يحتاج إلى «خيارات المطوّر» مرة أخرى", repair)
    }
    if (status?.configured == true) {
        ActionGroup {
            ListAction("حفظ نسخة من الإعدادات", !busy, action = model::readBackup)
            GroupDivider()
            ListAction("استعادة نسخة من الإعدادات", !busy, action = restore)
        }
    }
    Quiet("إلغاء ربط هاتفي", !busy, MaterialTheme.colorScheme.error) { confirmingRemoval = true }
    if (confirmingRemoval) {
        AlertDialog(onDismissRequest = { confirmingRemoval = false },
            text = { Text("لن يستطيع هاتفك إدارة التلفاز حتى يضيفه مسؤول آخر.") },
            confirmButton = { TextButton({ confirmingRemoval = false; model.forget() }) { Text("إلغاء الربط") } },
            dismissButton = { TextButton({ confirmingRemoval = false }) { Text("رجوع") } },
        )
    }
}

@Composable
private fun ColumnScope.ApplyPage(model: AdminViewModel, busy: Boolean, preferUpdate: Boolean, pickTvApk: () -> Unit) {
    val tv = model.television ?: return
    val installed = tv.installed
    val canDeliver = installed == null || installed.github || tv.allowsPlay
    Heading("الهاتف متصل بالتلفاز")
    if (installed == null || !preferUpdate || !canDeliver) {
        Hint("يضبط الهاتف التشغيل التلقائي ويمنع التلفاز من النوم، ثم يغلق «خيارات المطوّر».")
    }
    val delivery = when {
        installed == null && model.setupApk != null -> "تثبيت التطبيق وتجهيز التلفاز"
        installed == null -> "تثبيت التطبيق"
        tv.allowsPlay -> "فتح Google Play للتحديث"
        else -> "تحديث تطبيق التلفاز"
    }
    if (installed == null || preferUpdate && canDeliver) {
        Primary(delivery, !busy, model::deliver)
        if (installed != null) Secondary("إصلاح التشغيل التلقائي", !busy, model::provision)
    } else {
        Primary("إصلاح التشغيل التلقائي", !busy, model::provision)
        if (canDeliver) Secondary(delivery, !busy, model::deliver)
    }
    if (installed == null || installed.github) {
        Quiet(if (installed == null) "اختيار ملف التطبيق" else "اختيار ملف التحديث", !busy, action = pickTvApk)
    } else if (installed == TelevisionApp.PLAY && !tv.allowsPlay) {
        Hint("فعّل Google Play على التلفاز للتحديث.")
    }
}

@Composable
private fun ColumnScope.UpdatePage(model: AdminViewModel, busy: Boolean, pickTvApk: () -> Unit, connect: () -> Unit) {
    val tvUpdate = model.updateInfo
    if (tvUpdate != null) {
        if (tvUpdate.versionName.isNotBlank()) Heading("الإصدار ${tvUpdate.versionName}")
        if (tvUpdate.message.isNotBlank()) Lead(tvUpdate.message)
        if (tvUpdate.edition.github) {
            if (tvUpdate.acceptsUpdateFile) Primary("تحديث من ملف", !busy, pickTvApk) else Primary("الاتصال بالتلفاز", !busy, connect)
            Secondary("البحث عن تحديث", !busy) { model.showUpdate(start = true) }
        } else if (tvUpdate.canOpenPlay) {
            Primary("فتح Google Play على التلفاز", !busy) { model.showUpdate(start = true) }
        }
        if (tvUpdate.edition == TelevisionApp.PLAY && !tvUpdate.canOpenPlay) Primary("الاتصال بالتلفاز", !busy, connect)
        if (tvUpdate.canRequest) Quiet("التحقّق من الإصدار", !busy) { model.showUpdate() }
    } else if (model.error != null) {
        Primary("إعادة المحاولة", !busy) { model.showUpdate() }
    }
}

@Composable
private fun ColumnScope.LocationPage(model: AdminViewModel, busy: Boolean, explain: (String) -> Unit) {
    val context = LocalContext.current
    val requestLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (context.hasSetupLocationPermission()) model.detectLocation()
    }
    val suggestion = model.locationSuggestion
    if (suggestion != null) {
        Heading("اسم المسجد") {
            explain("يحدّد الهاتف موقع الصلاة من موقعه، ويقترح مساجد المكان. بيانات المساجد © مساهمو OpenStreetMap.")
        }
        Hint(suggestion.placeLine)
        MosqueNameField(suggestion, model.locationName, !busy, model::editLocationName)
        Primary(if (model.mosqueStepContinues) "متابعة" else "حفظ", !busy && model.locationName.trim().length >= 2, model::saveLocation)
    } else {
        Heading("أين المسجد؟")
        Hint("يحدّد الهاتف المعتمدية من موقعه.")
        if (!busy) Primary("تحديد الموقع من الهاتف") {
            if (context.hasSetupLocationPermission()) model.detectLocation()
            else requestLocation.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        }
        Secondary("اختيار الموقع يدويًا", !busy || model.findingLocation, model::manualLocation)
    }
}

/** One field for the name: a mosque of the place fills it, and the admin can correct it or write another. */
@Composable
private fun MosqueNameField(suggestion: LocationSuggestion, name: String, enabled: Boolean, rename: (String) -> Unit) {
    OutlinedTextField(
        value = name,
        onValueChange = rename,
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text("اكتب اسم المسجد") },
        enabled = enabled,
        maxLines = 2,
    )
    suggestion.choices.forEach { mosque ->
        // The mosque the phone stands in is «هنا», not «0 م».
        val label = when {
            !suggestion.fromPhone -> mosque.name
            mosque.distanceMetres < 15 -> "${mosque.name} · هنا"
            else -> "${mosque.name} · ${mosque.distanceMetres} م"
        }
        RadioChoice(label, name.trim() == mosque.name, enabled = enabled) { rename(mosque.name) }
    }
}
