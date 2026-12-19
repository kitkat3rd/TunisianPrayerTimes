package com.tunisianprayertimes.mosqueadmin

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The install wizard's pages. Each page asks one thing, shows the TV, and goes on by itself when it can. */
@Composable
internal fun ColumnScope.SetupPage(model: AdminViewModel, busy: Boolean, pickApk: () -> Unit) {
    val context = LocalContext.current
    val words = tvWords(model.menuLanguage, model.menus)
    when (model.page) {
        Page.NETWORK -> {
            StepBar(0)
            Heading("هل في المسجد شبكة Wi-Fi؟")
            Hint("يحتاج الهاتف والتلفاز إلى شبكة واحدة.")
            ChoiceCard(ConnectionIcon.Router, "نعم، فيه راوتر", "نستخدم شبكة المسجد.", selected = model.network == SetupNetwork.ROUTER) {
                model.chooseNetwork(SetupNetwork.ROUTER)
            }
            ChoiceCard(ConnectionIcon.Hotspot, "لا توجد شبكة", "يُنشئ هاتفك شبكة للتلفاز.", selected = model.network == SetupNetwork.HOTSPOT) {
                model.chooseNetwork(SetupNetwork.HOTSPOT)
            }
        }
        Page.ROUTER -> {
            val wifi = model.phoneLink.wifi
            StepBar(0)
            Heading("صِل الهاتف والتلفاز بشبكة المسجد")
            CheckLine(
                if (wifi != null) ItemState.DONE else ItemState.RUNNING,
                when {
                    wifi == null -> "صِل هاتفك بشبكة Wi-Fi المسجد."
                    model.phoneLink.wifiName != null -> "هاتفك متصل بشبكة «${model.phoneLink.wifiName}»."
                    else -> "هاتفك متصل بشبكة Wi-Fi."
                },
            )
            if (wifi == null) Secondary("فتح إعدادات Wi-Fi في الهاتف") { context.openWifiSettings() }
            CheckLine(if (wifi != null) ItemState.RUNNING else ItemState.WAITING, "صِل التلفاز بالشبكة نفسها.")
            TvWifiPicture(model.phoneLink.wifiName ?: "Wi-Fi", keyboard = false, language = model.menuLanguage)
            Hint("إن كان التلفاز موصولًا بالراوتر بسلك، فهو متصل.")
            StatusPill("يكمل الهاتف وحده حين يجد التلفاز.")
            Quiet("التلفاز متصل ولا يظهر هنا", !busy, action = model::tvIsConnected)
        }
        Page.HOTSPOT -> {
            StepBar(0)
            Heading("شبكة للتلفاز من هاتفك")
            HostedNetwork(model, busy)
        }
        Page.FOUND -> {
            var help by rememberSaveable { mutableStateOf(false) }
            StepBar(1)
            Heading(if (model.tvs.size == 1) "وجدنا التلفاز" else "اختر تلفاز المسجد")
            if (model.tvs.isEmpty()) StatusPill("نبحث عن التلفاز…")
            model.tvs.forEach { tv ->
                val detail = when {
                    tv.debugOpen || tv.pairing != null -> "جاهز للتثبيت"
                    tv.maker != null && tv.maker != tv.label -> tv.maker
                    else -> null
                }
                ChoiceCard(ConnectionIcon.Tv, tv.label, detail, enabled = !busy) { model.chooseTv(tv) }
            }
            if (model.tvs.isNotEmpty()) Hint("اختر تلفاز المسجد من القائمة.")
            Quiet("لا أرى تلفازي", !busy) { help = true }
            if (help) MissingTvHelp(model) { help = false }
        }
        Page.UNLOCK -> {
            var help by rememberSaveable { mutableStateOf(false) }
            var kinds by rememberSaveable { mutableStateOf(false) }
            StepBar(1)
            Heading("جهّز التلفاز للتثبيت")
            Hint("خطوة واحدة لا تتكرر. نفّذها بجهاز التحكم.")
            model.target?.let { Hint("التلفاز: ${it.label}") }
            StatusPill("ننتظر التلفاز… يكمل الهاتف وحده.")
            MenuLanguageChips(model)
            unlockSteps(model.menus, model.menuLanguage, model.unlockSlow).forEachIndexed { index, step ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        Modifier.size(30.dp).background(MaterialTheme.colorScheme.primary, CircleShape).clearAndSetSemantics {},
                        contentAlignment = Alignment.Center,
                    ) { Text("${index + 1}", color = Color.White, fontWeight = FontWeight.Bold) }
                    Text(step.text, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                }
                step.picture()
            }
            Quiet("شاشة تلفازي مختلفة", !busy) { kinds = true }
            Quiet("لا أرى تلفازي", !busy) { help = true }
            if (help) MissingTvHelp(model) { help = false }
            if (kinds) MenuKinds(model) { kinds = false }
        }
        Page.ALLOW -> {
            var details by rememberSaveable { mutableStateOf(false) }
            StepBar(2)
            Heading("اختر «${words.allow}» على التلفاز")
            TvDialogPicture(words.allowQuestion, "RSA ••:••:••", words.cancel, words.allow, model.menuLanguage == MenuLanguage.ARABIC)
            Lead("تظهر رسالة على التلفاز. انزل إلى «${words.allow}»، ثم اضغط OK.")
            Hint("اترك خانة «السماح دائمًا» فارغة.")
            if (busy) StatusPill("ننتظر موافقة التلفاز…")
            AlertText(model.error)
            if (!busy && model.error != null) {
                Primary("إعادة المحاولة", action = model::retryAllow)
                Quiet("العودة إلى الخطوات", action = model::back)
            }
            if (model.fingerprint.isNotBlank()) {
                Quiet(if (details) "إخفاء التفاصيل" else "التفاصيل") { details = !details }
                if (details) {
                    Hint("الرمز الذي يظهر في رسالة التلفاز:")
                    Text(
                        model.fingerprint.split(':').chunked(8).joinToString("\n") { it.joinToString(":") },
                        style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr, fontFamily = FontFamily.Monospace),
                    )
                }
            }
        }
        Page.CODE -> {
            var code by rememberSaveable { mutableStateOf("") }
            StepBar(2)
            Heading("اكتب الرقم الظاهر على التلفاز")
            TvCodePicture(model.menuLanguage)
            if (model.target?.pairing == null && model.manualPairing == null) {
                Hint("افتح على التلفاز «${words.pairWithCode}».")
            } else {
                Hint("يجد الهاتف عنوان التلفاز وحده.")
            }
            TechField(code, { code = it.filter(Char::isDigit).take(6) }, "الرقم من 6 خانات", digits = true, placeholder = "482913")
            AlertText(model.error)
            Primary("متابعة", !busy && code.length == 6) { model.pairWithCode(code) }
            Quiet("كتابة عنوان التلفاز", !busy, action = model::showManual)
        }
        Page.MANUAL -> {
            var address by rememberSaveable { mutableStateOf("") }
            StepBar(1)
            Heading("اكتب عنوان التلفاز")
            Lead("في التلفاز، افتح «${words.settings}» ثم «${words.network}» ثم اسم الشبكة. ستجد «عنوان IP»، مثل 192.168.1.20.")
            TechField(address, { address = it.take(21) }, "عنوان التلفاز", placeholder = "192.168.1.20")
            Hint("إن كانت صفحة الإقران مفتوحة على التلفاز، فاكتب العنوان الظاهر فيها كما هو، مع النقطتين والرقم بعدهما.")
            AlertText(model.error)
            Primary("متابعة", !busy && address.isNotBlank()) { model.useManualAddress(address) }
        }
        Page.INSTALL -> {
            StepBar(3)
            Heading("يجهّز هاتفك التلفاز")
            Hint("لا تلمس التلفاز. يستغرق ذلك دقيقتين تقريبًا.")
            ItemLines(
                model, SetupItem.DOWNLOAD to "تنزيل تطبيق المواقيت", SetupItem.INSTALL to "تثبيته على التلفاز",
                SetupItem.AUTOSTART to "تشغيله وحده بعد انقطاع الكهرباء", SetupItem.AWAKE to "منع التلفاز من النوم",
                SetupItem.LINK to "ربط هذا الهاتف بالتلفاز",
            )
            Hint("بعد ذلك: موقع المسجد.")
            model.provisionNotice?.let { Hint(it) }
            AlertText(model.error)
            if (!busy && model.error != null) {
                Primary("إعادة المحاولة", action = model::retryInstall)
                if (model.items[SetupItem.DOWNLOAD] == ItemState.FAILED) Secondary("اختيار ملف التطبيق", action = pickApk)
            }
        }
        Page.FINAL -> {
            val failed = model.items.values.any { it == ItemState.FAILED }
            StepBar(4)
            Heading("ننهي إعداد التلفاز")
            ItemLines(model, SetupItem.CLOSE to "إغلاق «${words.developerOptions}»")
            AlertText(model.error)
            if (!busy && failed) Primary("إعادة المحاولة", action = model::retryFinal)
        }
        Page.DONE -> {
            Heading("التلفاز جاهز")
            TvBoardPicture()
            Lead("تظهر المواقيت وحدها بعد كل انقطاع للكهرباء.", center = true)
            Hint("إن انطفأ التلفاز وحده بعد ساعات، فأوقف «الإطفاء التلقائي» من قائمة التلفاز نفسه.", center = true)
            Primary("إضافة مسؤول آخر", !busy, model::inviteAdmin)
            Secondary("تم", !busy, model::leaveDone)
        }
        Page.DISABLE_DEBUG -> {
            Heading("أغلق «${words.developerOptions}» على التلفاز")
            TvMenu(
                model.menuLanguage == MenuLanguage.ARABIC, words.developerOptions,
                listOf("•••", if (model.menus == TvMenus.FIRE_OS) words.adbDebugging else words.usbDebugging, "•••"),
                focused = 1, switchAt = 1, switchValue = false,
            )
            Lead("افتح «${words.developerOptions}» على التلفاز، وأطفئ «${if (model.menus == TvMenus.FIRE_OS) words.adbDebugging else words.usbDebugging}».")
            Hint("هذا يمنع أي جهاز آخر من التحكم في التلفاز.")
            model.provisionNotice?.let { Hint(it) }
            Primary("أغلقته", !busy, model::debugDisabled)
        }
        else -> Unit
    }
}

/**
 * The phone makes the TV's network by itself. The person only acts on the phone when Android needs a switch turned
 * on (Wi-Fi or location) or a permission, and on the TV to choose the network and type its password once.
 */
@Composable
private fun HostedNetwork(model: AdminViewModel, busy: Boolean) {
    val context = LocalContext.current
    val code = model.hosted
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { model.retryHosting() }
    var asked by rememberSaveable { mutableStateOf(false) }
    // Android's own question comes first, once; the button stays for a second try.
    LaunchedEffect(model.hostState) {
        if (model.hostState == HostState.PERMISSION && !asked) {
            asked = true
            ask.launch(ownNetworkPermission())
        }
    }
    when (model.hostState) {
        HostState.IDLE, HostState.STARTING -> StatusPill("يُنشئ هاتفك شبكة للتلفاز…")
        HostState.PERMISSION -> {
            CheckLine(ItemState.RUNNING, "اسمح للتطبيق بالوصول إلى «الأجهزة القريبة» لينشئ الشبكة.")
            Primary("السماح") { ask.launch(ownNetworkPermission()) }
        }
        HostState.WIFI_OFF -> {
            CheckLine(ItemState.RUNNING, "شغّل Wi-Fi في هاتفك. لا يلزم الاتصال بأي شبكة.")
            Primary("تشغيل Wi-Fi") { context.openWifiSwitch() }
        }
        HostState.LOCATION_OFF -> {
            CheckLine(ItemState.RUNNING, "شغّل الموقع في هاتفك لينشئ الشبكة.")
            Primary("تشغيل الموقع") { context.openLocationSettings() }
        }
        HostState.RUNNING -> if (code != null) {
            CheckLine(ItemState.DONE, if (model.hostedFixed) "أنشأ هاتفك شبكة للتلفاز." else "أنشأ هاتفك شبكة للتلفاز لهذه الزيارة.")
            NetworkCard(code)
            CheckLine(ItemState.RUNNING, "على التلفاز: اختر هذه الشبكة، واكتب كلمة المرور.")
            TvWifiPicture(code.ssid, keyboard = true, language = model.menuLanguage, digits = code.password.all(Char::isDigit))
            Hint(
                if (model.hostedFixed) "مرة واحدة فقط: يحفظها التلفاز، ويتصل وحده كلما أنشأ هاتفك أو هاتف مسؤول آخر هذه الشبكة."
                else "هاتفك يغيّر اسم هذه الشبكة وكلمة مرورها في كل مرة، فسيطلبها التلفاز في الزيارة القادمة.",
            )
            StatusPill("يكمل الهاتف وحده حين يتصل التلفاز.")
        }
        HostState.SETTINGS_HOTSPOT -> {
            CheckLine(ItemState.DONE, "نقطة اتصال هاتفك تعمل.")
            CheckLine(ItemState.RUNNING, "صِل التلفاز بها.")
            TvWifiPicture("نقطة اتصال هاتفك", keyboard = true, language = model.menuLanguage)
            Hint("اسمها وكلمة مرورها في صفحة نقطة الاتصال في هاتفك.")
            StatusPill("يكمل الهاتف وحده حين يجد التلفاز.")
        }
        HostState.FAILED -> {
            CheckLine(ItemState.FAILED, "لم يستطع هاتفك إنشاء الشبكة.")
            Lead("شغّل نقطة الاتصال من الإعدادات السريعة في هاتفك، ثم صِل بها التلفاز.")
            Secondary("فتح إعدادات نقطة الاتصال") { context.openHotspotSettings() }
            Quiet("إعادة المحاولة", !busy, action = model::retryHosting)
        }
    }
    Quiet("التلفاز متصل ولا يظهر هنا", !busy, action = model::tvIsConnected)
}

/** The network's name and password, large, as the TV will show them. */
@Composable
private fun NetworkCard(code: WifiCode) {
    ActionGroup {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Hint("اسم الشبكة")
            Text(code.ssid, style = MaterialTheme.typography.titleLarge.copy(textDirection = TextDirection.Ltr), fontWeight = FontWeight.SemiBold)
            Hint("كلمة المرور")
            val grouped = if (code.password.all(Char::isDigit)) code.password.chunked(4).joinToString(" ") else code.password
            Text(grouped, style = MaterialTheme.typography.headlineSmall.copy(textDirection = TextDirection.Ltr, letterSpacing = 2.sp), fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ItemLines(model: AdminViewModel, vararg lines: Pair<SetupItem, String>) {
    ActionGroup {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            lines.forEach { (item, text) -> CheckLine(model.items[item] ?: ItemState.WAITING, text) }
        }
    }
}

@Composable
private fun MenuLanguageChips(model: AdminViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Hint("لغة قوائم التلفاز:")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val options = buildList {
                if (model.menus != TvMenus.FIRE_OS) add(MenuLanguage.ARABIC to "العربية")
                add(MenuLanguage.FRENCH to "Français")
                add(MenuLanguage.ENGLISH to "English")
            }
            options.forEach { (language, label) ->
                FilterChip(model.menuLanguage == language, { model.chooseLanguage(language) }, label = { Text(label) })
            }
        }
    }
}

/** The three kinds of settings menus, each shown by the page the person would see, to pick the one that looks like theirs. */
@Composable
private fun MenuKinds(model: AdminViewModel, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("أيّ هذه يشبه إعدادات تلفازك؟") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                TvMenus.entries.forEach { kind ->
                    val language = if (kind == TvMenus.FIRE_OS && model.menuLanguage == MenuLanguage.ARABIC) MenuLanguage.FRENCH else model.menuLanguage
                    val w = tvWords(language, kind)
                    val caption = when (kind) {
                        TvMenus.ANDROID_TV -> "في الإعدادات: «${w.devicePreferences}»"
                        TvMenus.GOOGLE_TV -> "في الإعدادات: «${w.system}»"
                        TvMenus.FIRE_OS -> "الإعدادات خانات عليها صور"
                    }
                    Column(
                        Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        unlockSteps(kind, language, slow = false)[1].picture()
                        RadioChoice(caption, model.menus == kind) {
                            model.chooseMenus(kind)
                            onDismiss()
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text("إغلاق") } },
    )
}

@Composable
private fun MissingTvHelp(model: AdminViewModel, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("لا أرى تلفازي") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CheckLine(ItemState.WAITING, "تأكّد أن التلفاز يعمل، ومتصل بالشبكة نفسها التي يتصل بها هاتفك.")
                CheckLine(ItemState.WAITING, "يعمل تطبيق المواقيت على تلفازات أندرويد فقط. إن كان تلفازك من نوع آخر، فصِل به علبة أندرويد للتلفاز.")
                CheckLine(ItemState.WAITING, "بعض التلفازات لا تظهر هنا قبل الخطوة التالية.")
            }
        },
        confirmButton = {
            TextButton({
                onDismiss()
                model.tvIsConnected()
            }) { Text("التلفاز متصل، تابِع", textAlign = TextAlign.Center) }
        },
        dismissButton = {
            TextButton({
                onDismiss()
                model.showManual()
            }) { Text("كتابة عنوان التلفاز") }
        },
    )
}
