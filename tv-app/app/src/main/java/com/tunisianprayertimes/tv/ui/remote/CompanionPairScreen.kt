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
import kotlinx.coroutines.delay

@Composable
internal fun CompanionPhoneMenu(
    phones: List<CompanionPairings.Phone>,
    onPair: () -> Unit,
    onBrowser: () -> Unit,
    onRevoke: (String) -> Unit,
    onBack: () -> Unit,
) {
    var linked by remember { mutableStateOf(false) }
    BackHandler(enabled = linked) { linked = false }
    PhonePanel(title = if (linked) "الهواتف المرتبطة" else TvStrings.SETTINGS_PHONE) {
        if (linked) {
            if (phones.isEmpty()) Text("لا توجد هواتف مرتبطة", style = midadStyle(19.sp).rtl())
            phones.forEachIndexed { index, phone ->
                FocusableListItem("إلغاء ربط ${phone.name}", { onRevoke(phone.hash) }, Modifier.initialFocus(index == 0))
            }
        } else {
            FocusableListItem("ربط هاتف بتطبيق تلفاز المسجد", onPair, Modifier.initialFocus())
            FocusableListItem("الهواتف المرتبطة (${phones.size})", { linked = true })
            FocusableListItem("فتح جلسة في المتصفح", onBrowser)
        }
        FocusableListItem(TvStrings.BACK, if (linked) ({ linked = false }) else onBack, Modifier.initialFocus(linked && phones.isEmpty()))
    }
}

@Composable
internal fun CompanionPairScreen(
    pairings: CompanionPairings,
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
    DisposableEffect(pairings) {
        secret = pairings.begin()
        onDispose { pairings.cancel() }
    }
    LaunchedEffect(pairings) {
        while (true) {
            secret = pairings.invitation()
            pending = pairings.pending()
            delay(300)
        }
    }
    BackHandler(onBack = onBack)
    PhonePanel("ربط هاتف") {
        val request = pending
        val name = linkedName
        val code = codeFor(secret)
        when {
            name != null -> Text("رُبط هاتف $name", style = midadStyle(21.sp).rtl())
            request != null -> {
                Column(Modifier.fillMaxWidth().adminPanel(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("سيتمكّن هاتف ${request.name} من تغيير إعدادات هذا التلفاز.", style = midadStyle(20.sp).rtl())
                    Text("طابق الرمز مع الهاتف.", style = midadStyle(17.sp).rtl())
                    Digits(
                        request.code,
                        style = midadStyle(32.sp, FontWeight.SemiBold),
                        modifier = Modifier.semantics { contentDescription = "رمز الربط ${request.code}" },
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        FocusableListItem("رفض", {
                            secret = pairings.begin()
                            pending = null
                        }, Modifier.weight(1f).initialFocus())
                        FocusableListItem("السماح بالإدارة", {
                            if (pairings.approve(request.hash)) {
                                linkedName = request.name
                                onPhonesChanged()
                            }
                            pending = null
                        }, Modifier.weight(1f))
                    }
                }
            }
            hostError -> FocusableListItem("تعذّر فتح الربط. أعد المحاولة", onRetry, Modifier.initialFocus())
            !serverReady -> Text("جارٍ فتح الربط…", style = midadStyle(18.sp))
            secret == null -> FocusableListItem("عرض رمز جديد", { secret = pairings.begin() }, Modifier.initialFocus())
            code == null -> {
                Text("صِل التلفاز والهاتف بالشبكة نفسها.", style = midadStyle(20.sp).rtl())
                if (onOpenWifi != null) FocusableListItem(TvStrings.WIFI_SETTINGS, onOpenWifi, Modifier.initialFocus())
            }
            else -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    Box(Modifier.background(Midad.Text, RoundedCornerShape(10.dp)).padding(8.dp)) {
                        QrCode(code, Modifier.size(205.dp), background = Midad.Text, modules = Midad.OnGold)
                    }
                    Text("امسح الرمز من تطبيق تلفاز المسجد.", style = midadStyle(20.sp).rtl())
                }
            }
        }
        FocusableListItem(TvStrings.BACK, onBack, Modifier.initialFocus(pending == null && !hostError && (!serverReady || code != null || name != null)))
    }
}

@Composable
private fun PhonePanel(title: String, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Midad.Ground).padding(horizontal = 48.dp, vertical = 27.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title, style = midadStyle(27.sp, FontWeight.SemiBold))
        content()
    }
}
