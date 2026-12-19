package com.tunisianprayertimes.ui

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.tunisianprayertimes.R
import com.tunisianprayertimes.quran.QuranMushafText
import com.tunisianprayertimes.remembrance.AdviceBrowsingSession
import com.tunisianprayertimes.remembrance.AdviceCard
import com.tunisianprayertimes.remembrance.AdviceEvidenceIndex
import com.tunisianprayertimes.remembrance.DeathReminder
import com.tunisianprayertimes.remembrance.adviceCitation
import com.tunisianprayertimes.ui.theme.Gold
import com.tunisianprayertimes.ui.theme.TextDark
import com.tunisianprayertimes.ui.theme.TextMuted
import kotlinx.coroutines.delay

/** What the reminder's notification asked «عباداتي» to open. */
internal object RemembranceRequests {
    var sheet by mutableStateOf(false)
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

@Composable
private fun RemembranceReading(item: AdviceCard) {
    val context = LocalContext.current
    val evidence = remember(context, item) { AdviceEvidenceIndex.forCard(context, item) }
    Text(item.title, color = AppStrongAccent, fontSize = 18.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.fillMaxWidth().semantics { heading(); liveRegion = LiveRegionMode.Polite })
    if (evidence.isEmpty()) AdviceCitation(item.source)
    evidence.forEach { source ->
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (source.quran) {
                MushafPassage(source.text, QuranMushafText.plain(source.text), 17.sp, 31.sp,
                    AppStrongAccent, Modifier.fillMaxWidth())
            } else {
                Text(source.text, Modifier.fillMaxWidth(), fontFamily = AdhkarReadingFont,
                    fontSize = 17.sp, lineHeight = 30.sp, color = TextDark)
            }
            AdviceCitation(source.citation)
        }
    }
}

@Composable
private fun AdviceCitation(citation: String) {
    Text(citation.adviceCitation(), color = TextMuted, fontSize = 14.sp, lineHeight = 21.sp,
        modifier = Modifier.fillMaxWidth())
}

/**
 * Opens the exact advice from a notification. A retired or missing ID opens the advice browser.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DeathRemembranceNoticeCard(
    item: AdviceCard?,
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
                if (item == null) {
                    AdviceBrowser(DeathReminder.today(LocalContext.current).toEpochDay())
                } else {
                    RemembranceReading(item)
                }
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onSettings) {
                    Text("إعدادات التذكير", color = AppAccent, fontSize = 13.sp)
                }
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
    LifecycleResumeEffect(session) {
        item = session.current
        onPauseOrDispose { }
    }
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(8.dp),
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
    val settings = remember(revision) { adviceReminderSettings(context) }
    val canDeliver = settings.enabled && settings.placeReady && settings.pausedUntil == null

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
        key(settings.today) { AdviceBrowser(settings.today.toEpochDay()) }
        HorizontalDivider(color = AppBorder)
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                .clickable(role = Role.Button, onClickLabel = "إعدادات التذكير") { sheet = true }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                Text("إعدادات التذكير", color = AppAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                if (settings.enabled && (!canDeliver || access.action == ReminderNotificationAction.None)) {
                    Text(settings.status, color = TextMuted, fontSize = 12.sp, lineHeight = 18.sp)
                }
            }
            ReminderSwitchDivider()
            AdviceSwitch(settings.enabled, switch)
        }
        if (canDeliver) ReminderNotificationRepair(access)
    }
    if (sheet) AdviceReminderSheet(
        settings, access, switch, onPlaceRequired = { placeRequired = true }, onDismiss = { sheet = false }, onChanged = { revision++ },
    )
    if (placeRequired) PrayerPlaceRequiredDialog(
        onPlaceConfirmed = { revision++; sheet = true },
        onDismiss = { placeRequired = false },
    )
}
