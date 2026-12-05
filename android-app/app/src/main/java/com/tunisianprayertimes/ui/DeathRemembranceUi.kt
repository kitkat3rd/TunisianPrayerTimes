package com.tunisianprayertimes.ui

import android.content.ClipData
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.R
import com.tunisianprayertimes.adhkar.DeathRemembranceTexts
import com.tunisianprayertimes.adhkar.MushafPassages
import com.tunisianprayertimes.quran.QuranMushafText
import com.tunisianprayertimes.remembrance.AdviceBrowsingSession
import com.tunisianprayertimes.remembrance.DeathReminder
import com.tunisianprayertimes.ui.theme.Gold
import com.tunisianprayertimes.ui.theme.TextDark
import com.tunisianprayertimes.ui.theme.TextMuted
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the reminder's notification asked «عباداتي» to open. */
internal object RemembranceRequests {
    var sheet by mutableStateOf(false)
}

/** The enabled reminder's schedule, or the condition currently keeping it from running. */
private fun reminderStatus(context: android.content.Context): String {
    if (!PrefsManager.canUsePlaceForAutomation(context)) return "أكّد مدينتك لتشغيل التذكير."
    DeathReminder.pausedUntil(context)?.let { return "متوقف حتى ${it.dayMonth()}" }
    return "${DeathReminder.frequency(context).label} · نهارًا"
}

/** Turns the reminder on, asking for notifications the first time; off at once. */
@Composable
private fun rememberRemembranceSwitch(
    access: ReminderNotificationAccess,
    onPlaceRequired: () -> Unit,
    onChanged: () -> Unit,
): (Boolean) -> Unit {
    val context = LocalContext.current
    return toggle@{ on ->
        if (!DeathReminder.setEnabled(context, on)) {
            onPlaceRequired()
            return@toggle
        }
        if (on && access.action == ReminderNotificationAction.Request) access.perform()
        onChanged()
    }
}

/** A verse as the mushaf prints it, or a tappable quotation. */
@Composable
private fun RemembranceText(item: DeathRemembranceTexts.Remembrance) {
    if (item.quran) {
        item.attribution?.let { Text(it, color = TextMuted, fontSize = 13.sp, lineHeight = 20.sp) }
        MushafPassages.text(item.id)?.let { mushaf ->
            MushafPassage(mushaf, QuranMushafText.plain(mushaf), 17.sp, 34.sp, AppStrongAccent, Modifier.fillMaxWidth())
        }
        return
    }

    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClickLabel = "نسخ النص") {
                scope.launch {
                    clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("انصحني", item.text)))
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                        Toast.makeText(context, "نُسخ النص.", Toast.LENGTH_SHORT).show()
                    }
                }
            },
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).padding(end = 8.dp)) {
                item.attribution?.let { Text(it, color = TextMuted, fontSize = 13.sp, lineHeight = 20.sp) }
            }
            Icon(painterResource(R.drawable.ic_quran_copy), contentDescription = null,
                modifier = Modifier.size(18.dp), tint = AppAccent)
        }
        Text(item.text, Modifier.fillMaxWidth(), fontFamily = AdhkarReadingFont, fontSize = 16.sp, lineHeight = 31.sp,
            color = TextDark, textAlign = TextAlign.Start)
    }
}

/** Source context stays available without making every day's reading longer. */
@Composable
private fun RemembranceSource(item: DeathRemembranceTexts.Remembrance) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    var expanded by remember(item.id) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(item.reference, color = TextMuted, fontSize = 12.sp, lineHeight = 19.sp,
                modifier = Modifier.weight(1f).padding(end = 8.dp))
            RemembranceDisclosure("المصدر", expanded, onClick = { expanded = !expanded })
        }
        if (expanded) {
            if (item.quran) {
                Text("نعرض النص وترقيم الآيات كما في مصحف قالون المعتمد في التطبيق. وقد يختلف رقم الآية بين المصاحف باختلاف طريقة عدّ الآيات.",
                    color = TextMuted, fontSize = 13.sp, lineHeight = 21.sp)
            }
            item.sourceNote?.let { note ->
                Text(note, color = TextMuted, fontSize = 13.sp, lineHeight = 21.sp)
            }
            item.sourceLinks.forEach { link ->
                TextButton(onClick = {
                    runCatching { uriHandler.openUri(link.url) }.onFailure {
                        Toast.makeText(context, "تعذّر فتح رابط المصدر.", Toast.LENGTH_SHORT).show()
                    }
                }) {
                    Text(link.label, color = AppAccent, fontSize = 13.sp)
                }
            }
            item.sourceUrl?.let { url ->
                TextButton(onClick = {
                    runCatching { uriHandler.openUri(url) }.onFailure {
                        Toast.makeText(context, "تعذّر فتح رابط المصدر.", Toast.LENGTH_SHORT).show()
                    }
                }) {
                    Text("اقرأ المصدر في المتصفّح", color = AppAccent, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun RemembranceDisclosure(label: String, expanded: Boolean, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.semantics { stateDescription = if (expanded) "مفتوح" else "مطويّ" },
    ) {
        Text(label, color = AppAccent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f, fill = false))
        Icon(painterResource(if (expanded) R.drawable.ic_expand_less else R.drawable.ic_expand_more),
            contentDescription = null, tint = AppAccent, modifier = Modifier.padding(start = 4.dp).size(18.dp))
    }
}

/** The same headline and suggestion as the notification, followed by the day's sourced reading. */
@Composable
private fun RemembranceReading(item: DeathRemembranceTexts.Remembrance) {
    var reflectionExpanded by remember(item.id) { mutableStateOf(false) }
    Text(item.title, color = AppStrongAccent, fontSize = 18.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.fillMaxWidth().semantics { heading(); liveRegion = LiveRegionMode.Polite })
    Text(item.deed, color = TextDark, fontSize = 16.sp, lineHeight = 25.sp)
    Column(
        Modifier.fillMaxWidth().background(AppAccent.copy(alpha = 0.05f), RoundedCornerShape(12.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        RemembranceText(item)
        RemembranceSource(item)
    }
    item.reflection?.let { reflection ->
        RemembranceDisclosure("سؤال للتأمل", reflectionExpanded, onClick = { reflectionExpanded = !reflectionExpanded })
        if (reflectionExpanded) {
            Text(reflection, color = TextDark, fontSize = 14.sp, lineHeight = 23.sp,
                modifier = Modifier.fillMaxWidth())
        }
    }
}

/**
 * The day's advice opened from its notification, as a card over whatever was on screen rather than the app: the
 * same reading as the card in «عباداتي». A tap outside or «إغلاق» closes it; the reminder's choices stay in the app.
 */
@Composable
internal fun DeathRemembranceNoticeCard(
    item: DeathRemembranceTexts.Remembrance,
    onSettings: () -> Unit,
    onClose: () -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f))
            .pointerInput(onClose) { detectTapGestures(onTap = { onClose() }) }
            .systemBarsPadding()
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .clip(shape)
                .background(Color.White)
                .border(BorderStroke(1.dp, Gold.copy(alpha = 0.25f)), shape)
                // A tap on the card is not a tap outside it.
                .pointerInput(Unit) { detectTapGestures(onTap = {}) }
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
        ) {
            Column(
                Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RemembranceReading(item)
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onSettings) {
                    Text("إعدادات التذكير", color = AppAccent, fontSize = 13.sp)
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onClose) {
                    Text("إغلاق", color = AppAccent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdviceBrowser(epochDay: Long) {
    val context = LocalContext.current
    val session = remember(context, epochDay) { AdviceBrowsingSession(context, epochDay) }
    var item by remember(session) { mutableStateOf(session.current) }
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.padding(end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(painterResource(R.drawable.ic_adhkar_leaf), null, Modifier.size(22.dp), tint = AppAccent)
            Text(stringResource(R.string.advise_me), color = AppStrongAccent, fontSize = 20.sp,
                fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
        }
        OutlinedButton(
            onClick = { item = session.advance() },
            border = BorderStroke(1.dp, AppAccent.copy(alpha = 0.4f)),
        ) {
            Text("نصيحة أخرى", color = AppAccent, fontWeight = FontWeight.SemiBold)
        }
    }
    RemembranceReading(item)
}

/** Advice reader and optional reminder controls in «عباداتي». */
@Composable
internal fun AdviseMeCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var revision by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        revision++
        onPauseOrDispose { }
    }
    LaunchedEffect(Unit) {
        while (true) { delay(60_000); revision++ }
    }
    var sheet by rememberSaveable { mutableStateOf(false) }
    var placeRequired by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(RemembranceRequests.sheet) {
        if (RemembranceRequests.sheet) { RemembranceRequests.sheet = false; sheet = true }
    }
    val access = rememberReminderNotificationAccess(listOf(DeathReminder.CHANNEL_ID)) {
        if (DeathReminder.isEnabled(context)) DeathReminder.refreshLater(context)
        revision++
    }
    val switch = rememberRemembranceSwitch(access, onPlaceRequired = { placeRequired = true }) { revision++ }
    val today = remember(revision) { DeathReminder.today(context) }
    val enabled = remember(revision) { DeathReminder.isEnabled(context) }

    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White)
            .border(BorderStroke(1.dp, AppBorder), shape)
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        key(today) { AdviceBrowser(today.toEpochDay()) }
        HorizontalDivider(color = AppBorder)
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                .clickable(role = Role.Button, onClickLabel = "إعدادات التذكير") { sheet = true }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                Text("إعدادات التذكير", color = AppAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                if (enabled && access.action == ReminderNotificationAction.None) {
                    Text(remember(revision) { reminderStatus(context) }, color = TextMuted, fontSize = 12.sp, lineHeight = 18.sp)
                }
            }
            ReminderSwitchDivider()
            Switch(checked = enabled, onCheckedChange = switch,
                modifier = Modifier.semantics { contentDescription = "إشعارات النصائح" })
        }
        if (enabled) ReminderNotificationsWarning(access, stringResource(R.string.advise_me))
    }
    if (sheet) DeathRemembranceSheet(
        access, onPlaceRequired = { placeRequired = true }, onDismiss = { sheet = false }, onChanged = { revision++ },
    )
    if (placeRequired) PrayerPlaceRequiredDialog(
        onPlaceConfirmed = { revision++; sheet = true },
        onDismiss = { placeRequired = false },
    )
}

/** Delivery frequency, pause and permission settings. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeathRemembranceSheet(
    access: ReminderNotificationAccess,
    onPlaceRequired: () -> Unit,
    onDismiss: () -> Unit,
    onChanged: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var revision by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        revision++
        onPauseOrDispose { }
    }
    val changed = { revision++; onChanged() }
    val switch = rememberRemembranceSwitch(access, onPlaceRequired, changed)
    val enabled = remember(revision) { DeathReminder.isEnabled(context) }
    val frequency = remember(revision) { DeathReminder.frequency(context) }
    val pausedUntil = remember(revision) { DeathReminder.pausedUntil(context) }
    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("إشعارات النصائح", color = AppStrongAccent, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f).semantics { heading() })
                AppInfoButton(
                    title = "موعد التذكير",
                    text = "يصلك التذكير دون صوت في وقت متغيّر من النهار، بعيدًا عن أوقات الصلاة وقراءتك للقرآن.",
                )
                Switch(checked = enabled, onCheckedChange = switch,
                    modifier = Modifier.semantics { contentDescription = "إشعارات النصائح" })
            }
            if (enabled) {
                ReminderFrequencyPicker(frequency) { choice ->
                    DeathReminder.setFrequency(context, choice)
                    changed()
                }
                if (!PrefsManager.canUsePlaceForAutomation(context)) {
                    Text("أكّد مدينتك لتحديد ساعات النهار.", color = TextDark, fontSize = 13.sp)
                    TextButton(onClick = onPlaceRequired) { Text("اختيار المدينة") }
                }
                ReminderNotificationsWarning(access, stringResource(R.string.advise_me))
                if (pausedUntil != null) {
                    Text("متوقف حتى ${pausedUntil.dayMonth()}", color = TextDark, fontSize = 14.sp)
                    TextButton(onClick = { DeathReminder.resume(context); changed() }) {
                        Text("استأنف التذكير", color = AppAccent, fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                withContext(Dispatchers.IO) { DeathReminder.pauseMonth(context) }
                                changed()
                            }
                        },
                        border = BorderStroke(1.dp, AppAccent.copy(alpha = .4f)),
                    ) { Text("أوقف التذكير شهرًا", color = AppAccent) }
                }
            }
        }
    }
}

@Composable
private fun ReminderFrequencyPicker(
    frequency: DeathReminder.Frequency,
    onFrequencyChange: (DeathReminder.Frequency) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    Column(Modifier.fillMaxWidth().border(1.dp, AppBorder, shape).clip(shape)) {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button) { expanded = !expanded }
                .semantics { stateDescription = if (expanded) "مفتوح" else "مطويّ" }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text("تكرار التذكير", color = TextDark, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                if (!expanded) Text(frequency.label, color = AppAccent, fontSize = 16.sp)
            }
            Icon(painterResource(if (expanded) R.drawable.ic_expand_less else R.drawable.ic_expand_more),
                contentDescription = null, tint = AppAccent)
        }
        if (expanded) {
            HorizontalDivider(color = AppBorder)
            Column(Modifier.selectableGroup()) {
                DeathReminder.Frequency.entries.forEach { choice ->
                    val selected = choice == frequency
                    Row(
                        Modifier.fillMaxWidth()
                            .selectable(selected = selected, role = Role.RadioButton) {
                                expanded = false
                                if (!selected) onFrequencyChange(choice)
                            }
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        RadioButton(selected = selected, onClick = null,
                            colors = RadioButtonDefaults.colors(selectedColor = AppAccent))
                        Text(choice.label, color = TextDark, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
