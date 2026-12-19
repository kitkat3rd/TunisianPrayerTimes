package com.tunisianprayertimes.tv.ui.remote

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tunisianprayertimes.tv.remote.CompanionPairings
import com.tunisianprayertimes.tv.ui.TvStrings
import com.tunisianprayertimes.tv.ui.common.Digits
import com.tunisianprayertimes.tv.ui.common.FocusableListItem
import com.tunisianprayertimes.tv.ui.common.adminPanel
import com.tunisianprayertimes.tv.ui.common.initialFocus
import com.tunisianprayertimes.tv.ui.common.rtl
import com.tunisianprayertimes.tv.ui.theme.Midad
import com.tunisianprayertimes.tv.ui.theme.midadStyle
import com.tunisianprayertimes.tv.ui.theme.wall
import kotlinx.coroutines.delay

@Composable
internal fun CompanionPhoneMenu(
    phones: List<CompanionPairings.Phone>,
    banned: List<CompanionPairings.Banned>,
    onPair: () -> Unit,
    onBrowser: () -> Unit,
    onRevoke: (String) -> Unit,
    onBan: (String) -> Unit,
    onUnban: (String) -> Unit,
    onBack: () -> Unit,
) {
    var page by remember { mutableStateOf(PhonePage.MENU) }
    var chosen by remember { mutableStateOf<String?>(null) }
    // The phone list refreshes on its own: a phone removed meanwhile closes its page.
    val phone = phones.firstOrNull { it.hash == chosen }
    if (page == PhonePage.PHONE && phone == null) page = PhonePage.LINKED
    if (page == PhonePage.BANNED && banned.isEmpty()) page = PhonePage.MENU
    val up = {
        page = if (page == PhonePage.PHONE) PhonePage.LINKED else PhonePage.MENU
    }
    BackHandler(enabled = page != PhonePage.MENU, onBack = up)
    val title = when (page) {
        PhonePage.MENU -> TvStrings.SETTINGS_PHONE
        PhonePage.LINKED -> "الهواتف المرتبطة"
        PhonePage.PHONE -> phone?.name.orEmpty()
        PhonePage.BANNED -> "الهواتف الممنوعة"
    }
    val empty = page == PhonePage.LINKED && phones.isEmpty()
    PhonePanel(title = title) {
        when (page) {
            PhonePage.MENU -> {
                FocusableListItem("ربط هاتف بتطبيق تلفاز المسجد", onPair, Modifier.initialFocus())
                FocusableListItem("الهواتف المرتبطة (${phones.size})", { page = PhonePage.LINKED })
                if (banned.isNotEmpty()) FocusableListItem("الهواتف الممنوعة (${banned.size})", { page = PhonePage.BANNED })
                FocusableListItem("فتح جلسة في المتصفح", onBrowser)
            }
            PhonePage.LINKED -> {
                if (empty) Text("لا توجد هواتف مرتبطة", style = midadStyle(19.sp).rtl())
                phones.forEachIndexed { index, item ->
                    val addedBy = item.addedBy?.let { " · أضافه $it" }.orEmpty()
                    FocusableListItem("${item.name}$addedBy", {
                        chosen = item.hash
                        page = PhonePage.PHONE
                    }, Modifier.initialFocus(index == 0))
                }
            }
            PhonePage.PHONE -> if (phone != null) {
                FocusableListItem("إلغاء الربط", { onRevoke(phone.hash) }, Modifier.initialFocus())
                FocusableListItem("منع هذا الهاتف من الارتباط من جديد", { onBan(phone.hash) })
            }
            PhonePage.BANNED -> banned.forEachIndexed { index, item ->
                FocusableListItem("رفع المنع عن ${item.name}", { onUnban(item.id) }, Modifier.initialFocus(index == 0))
            }
        }
        FocusableListItem(TvStrings.BACK, if (page == PhonePage.MENU) onBack else up, Modifier.initialFocus(empty))
    }
}

private enum class PhonePage { MENU, LINKED, PHONE, BANNED }

@Composable
internal fun CompanionPairScreen(
    pairings: CompanionPairings,
    firstSetup: Boolean,
    codeFor: (String?) -> String?,
    serverReady: Boolean,
    hostError: Boolean,
    onRetry: () -> Unit,
    onOpenWifi: (() -> Unit)?,
    onPhonesChanged: () -> Unit,
    onBack: () -> Unit,
) {
    var secret by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<CompanionPairings.Pending?>(null) }
    var linkedName by remember { mutableStateOf<String?>(null) }
    val allowFirstPhone = remember(pairings, firstSetup) { firstSetup && pairings.phones().isEmpty() }
    DisposableEffect(pairings, allowFirstPhone) {
        secret = pairings.begin(allowFirstPhone)
        onDispose { pairings.cancel() }
    }
    LaunchedEffect(pairings, allowFirstPhone) {
        while (true) {
            secret = pairings.invitation()
            pending = pairings.pending()
            if (allowFirstPhone && linkedName == null && secret == null) {
                pairings.phones().singleOrNull()?.let { phone ->
                    linkedName = phone.name
                    onPhonesChanged()
                }
            }
            delay(300)
        }
    }
    BackHandler(onBack = onBack)
    val code = codeFor(secret)
    PhonePanel("ربط هاتف") {
        val request = pending
        val name = linkedName
        when {
            name != null -> Text("رُبط هاتف $name", style = midadStyle(21.sp).rtl())
            request != null -> key(request.hash) {
                PhoneApproval(
                    request = request,
                    onReject = {
                        pairings.reject(request.hash)
                        secret = pairings.invitation()
                        pending = pairings.pending()
                    },
                    onApprove = {
                        if (pairings.approve(request.hash)) {
                            linkedName = request.name
                            onPhonesChanged()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            hostError -> FocusableListItem("تعذّر فتح الربط. أعد المحاولة", onRetry, Modifier.initialFocus())
            !serverReady -> Text("جارٍ فتح الربط…", style = midadStyle(18.sp))
            secret == null -> FocusableListItem("عرض رمز جديد", { secret = pairings.begin(allowFirstPhone) }, Modifier.initialFocus())
            code == null -> {
                Text("صِل التلفاز والهاتف بالشبكة نفسها.", style = midadStyle(20.sp).rtl())
                if (onOpenWifi != null) FocusableListItem(TvStrings.WIFI_SETTINGS, onOpenWifi, Modifier.initialFocus())
            }
            else -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    PairingQr(code)
                    Text(
                        if (allowFirstPhone) "امسح الرمز بتطبيق تلفاز المسجد لمنح هاتفك إدارة التلفاز."
                        else "امسح الرمز من تطبيق تلفاز المسجد.",
                        style = midadStyle(20.sp).rtl(),
                    )
                }
            }
        }
        FocusableListItem(TvStrings.BACK, onBack, Modifier.initialFocus(request == null && !hostError && (!serverReady || code != null || name != null)))
    }
}

@Composable
private fun PairingQr(code: String) {
    Box(Modifier.background(Midad.Text, RoundedCornerShape(10.dp)).padding(8.dp)) {
        QrCode(code, Modifier.size(205.dp), background = Midad.Text, modules = Midad.OnGold)
    }
}

@Composable
private fun PhoneApproval(
    request: CompanionPairings.Pending,
    onReject: () -> Unit,
    onApprove: () -> Unit,
    modifier: Modifier,
) {
    Column(modifier.adminPanel(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("يمكن لهاتف ${request.name} إدارة هذا التلفاز.", style = midadStyle(20.sp).rtl())
        Text("طابق الرمز مع الهاتف.", style = midadStyle(17.sp).rtl())
        Digits(
            request.code,
            style = midadStyle(32.sp, FontWeight.SemiBold),
            modifier = Modifier.semantics { contentDescription = "رمز الربط ${request.code}" },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FocusableListItem("رفض", onReject, Modifier.weight(1f).initialFocus())
            FocusableListItem("السماح بالإدارة", onApprove, Modifier.weight(1f))
        }
    }
}

@Composable
private fun PhonePanel(title: String, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().wall().padding(horizontal = 48.dp, vertical = 27.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title, style = midadStyle(27.sp, FontWeight.SemiBold))
        content()
    }
}
