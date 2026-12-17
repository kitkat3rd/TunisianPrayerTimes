package com.tunisianprayertimes.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.R
import com.tunisianprayertimes.fasting.FastingReminder
import com.tunisianprayertimes.formatArabicDuration
import com.tunisianprayertimes.remembrance.AdviceSchedule
import com.tunisianprayertimes.remembrance.AdviceSchedule.Days
import com.tunisianprayertimes.remembrance.AdviceSchedule.Timing
import com.tunisianprayertimes.remembrance.DeathReminder
import com.tunisianprayertimes.remembrance.DeathReminder.Frequency
import com.tunisianprayertimes.ui.theme.TextDark
import com.tunisianprayertimes.ui.theme.TextMuted
import java.time.LocalDate
import kotlinx.coroutines.launch

/** One snapshot for the card, the settings sheet and entry from a notification. */
internal data class AdviceReminderSettings(
    val today: LocalDate,
    val enabled: Boolean,
    val placeReady: Boolean,
    val pausedUntil: LocalDate?,
    val preset: Frequency?,
    val schedule: AdviceSchedule,
    val previousCustom: AdviceSchedule?,
) {
    val title = preset?.label ?: when (val days = schedule.days) {
        is Days.Weekdays -> if (days.selected.size == 7) "كل يوم" else
            days.selected.sortedBy { it.value % 7 }.joinToString(if (days.selected.size == 2) " و" else "، ",
                transform = FastingReminder::dayName)
        is Days.Every -> when (days.period) {
            1 -> "كل يوم"
            2 -> "كل يومين"
            14 -> "كل أسبوعين"
            else -> "كل ${days.period} " + if (days.period % 100 in 3..10) "أيام" else "يومًا"
        }
        is Days.Weekly -> when (days.count) {
            1 -> "يوم واحد في الأسبوع"
            2 -> "يومان في الأسبوع"
            else -> "${days.count} أيام في الأسبوع"
        }
        is Days.Monthly -> "يوم ${days.day} من كل شهر"
    }
    val detail = if (preset != null) "نهارًا" else {
        val window = schedule.window?.let { bidiClock("${prayerClockText(it.start)}–${prayerClockText(it.end)}") } ?: "نهارًا"
        when (val timing = schedule.timing) {
            is Timing.Fixed -> if (timing.minutes.size <= 4) timing.minutes.joinToString("، ", transform = ::prayerClockText)
                else "${timing.minutes.size} " + if (timing.minutes.size <= 10) "مواعيد" else "موعدًا"
            is Timing.Interval -> "كل ${formatArabicDuration(timing.minutes)} · $window"
            is Timing.Spread -> when (timing.count) {
                1 -> window
                2 -> "مرتان · $window"
                in 3..10 -> "${timing.count} مرات · $window"
                else -> "${timing.count} مرة · $window"
            }
        }
    }
    val pauseLabel = pausedUntil?.let { "متوقّف حتى ${gregorianDateWithoutWeekday(it, it.year != today.year)}" }
    val status get() = pauseLabel ?: if (placeReady) "$title · $detail" else "أكّد مدينتك لتشغيل التذكير."
}

internal fun adviceReminderSettings(context: Context): AdviceReminderSettings {
    val custom = DeathReminder.customSchedule(context)
    return AdviceReminderSettings(
        today = DeathReminder.today(context),
        enabled = DeathReminder.isEnabled(context),
        placeReady = PrefsManager.canUsePlaceForAutomation(context),
        pausedUntil = DeathReminder.pausedUntil(context),
        preset = if (custom == null) DeathReminder.frequency(context) else null,
        schedule = custom ?: DeathReminder.schedule(context),
        previousCustom = if (custom == null) DeathReminder.customSchedule(context, includeInactive = true) else null,
    )
}

private enum class AdvicePage { Settings, Schedule, Pause }

@Composable
internal fun AdviceSwitch(enabled: Boolean, onSwitch: (Boolean) -> Unit) {
    Switch(
        checked = enabled,
        onCheckedChange = onSwitch,
        modifier = Modifier.semantics { contentDescription = "إشعارات النصائح" },
        colors = SwitchDefaults.colors(
            uncheckedTrackColor = AppBackground,
            uncheckedThumbColor = LocalAppAppearance.current.secondaryText,
            uncheckedBorderColor = LocalAppAppearance.current.secondaryText,
        ),
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun AdviceReminderSheet(
    settings: AdviceReminderSettings,
    access: ReminderNotificationAccess,
    onSwitch: (Boolean) -> Unit,
    onPlaceRequired: () -> Unit,
    onDismiss: () -> Unit,
    onChanged: () -> Unit,
) {
    val context = LocalContext.current
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var page by rememberSaveable { mutableStateOf(AdvicePage.Settings) }
    val back = { page = AdvicePage.Settings }
    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false),
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        BackHandler {
            if (page != AdvicePage.Settings) back()
            else scope.launch {
                sheet.hide()
                if (!sheet.isVisible) onDismiss()
            }
        }
        when (page) {
            AdvicePage.Schedule -> AdviceScheduleEditor(settings.schedule, settings.today, onCancel = back) { choice ->
                if (choice != settings.schedule) {
                    DeathReminder.saveSchedule(context, choice)
                    onChanged()
                }
                back()
            }
            AdvicePage.Pause -> AdvicePauseEditor(settings.today, settings.pausedUntil, onCancel = back) { days ->
                DeathReminder.pause(context, days)
                onChanged()
                back()
            }
            AdvicePage.Settings -> Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding()
                    .padding(horizontal = 18.dp).padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("إشعارات النصائح", Modifier.weight(1f).semantics { heading() }, color = AppStrongAccent,
                        fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold)
                    AppInfoButton(
                        title = "موعد التذكير",
                        text = "تصل النصائح بلا صوت، خارج أوقات الصلاة وقراءة القرآن، ولا نرسلها في العيدين. " +
                            "يبدأ التذكير النهاري بعد الشروق بساعة وينتهي قبل المغرب بـ 45 دقيقة. " +
                            "إذا حدّدت أوقاتًا بنفسك، نعتمدها بتوقيت مدينتك.",
                    )
                    AdviceSwitch(settings.enabled, onSwitch)
                }
                ScheduleChoices(
                    settings = settings,
                    onCustomize = { page = AdvicePage.Schedule },
                    onRestore = { previous -> DeathReminder.saveSchedule(context, previous); onChanged() },
                    onPreset = { choice -> DeathReminder.setFrequency(context, choice); onChanged() },
                )
                if (settings.enabled) {
                    if (!settings.placeReady) {
                        TextButton(onClick = onPlaceRequired, modifier = Modifier.fillMaxWidth()) {
                            Text("أكّد مدينتك لتشغيل التذكير", color = AppAccent)
                        }
                    }
                    ReminderNotificationsWarning(access, stringResource(R.string.advise_me))
                    if (settings.pauseLabel != null) {
                        Column(Modifier.fillMaxWidth().background(AppBackground, RoundedCornerShape(16.dp))
                            .padding(horizontal = 10.dp).padding(top = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(settings.pauseLabel, color = TextDark, fontSize = 14.sp, textAlign = TextAlign.Center)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                                TextButton(onClick = { DeathReminder.resume(context); onChanged() }) {
                                    Text("استئناف التذكير", color = AppAccent, fontWeight = FontWeight.Bold)
                                }
                                TextButton(onClick = { page = AdvicePage.Pause }) {
                                    Text("تعديل المدّة", color = AppAccent)
                                }
                            }
                        }
                    } else {
                        TextButton(onClick = { page = AdvicePage.Pause }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Icon(painterResource(R.drawable.ic_quran_pause), null, Modifier.size(19.dp), tint = AppAccent)
                            Text("إيقاف مؤقّت", Modifier.padding(start = 6.dp), color = AppAccent, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduleChoices(
    settings: AdviceReminderSettings,
    onCustomize: () -> Unit,
    onRestore: (AdviceSchedule) -> Unit,
    onPreset: (Frequency) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val shape = RoundedCornerShape(18.dp)
    Column(Modifier.fillMaxWidth().clip(shape).border(1.dp, AppBorder, shape)) {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button) { expanded = !expanded }
                .semantics { stateDescription = if (expanded) "مفتوح" else "مطويّ" }
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.size(40.dp).background(AppSelectedFill, CircleShape), contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_quran_repeat), null, Modifier.size(22.dp), tint = AppAccent)
            }
            Column(Modifier.weight(1f)) {
                Text("تكرار التذكير", color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp, fontWeight = FontWeight.Medium)
                if (!expanded || settings.preset == null) {
                    Text(settings.title, color = AppStrongAccent, fontSize = 18.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold)
                    Text(settings.detail, color = TextMuted, fontSize = 14.sp, lineHeight = 21.sp)
                }
            }
            Icon(painterResource(if (expanded) R.drawable.ic_expand_less else R.drawable.ic_expand_more), null, tint = AppAccent)
        }
        if (expanded) {
            PresetGrid(settings.preset) { choice ->
                expanded = false
                if (choice != settings.preset) onPreset(choice)
            }
            settings.previousCustom?.let { previous ->
                TextButton(onClick = { expanded = false; onRestore(previous) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(painterResource(R.drawable.ic_adhkar_undo), null, Modifier.size(18.dp), tint = AppAccent)
                    Text("استعادة الجدول المخصّص", Modifier.padding(start = 8.dp), color = AppAccent)
                }
            }
        }
        HorizontalDivider(color = AppBorder)
        Row(
            Modifier.fillMaxWidth().background(AppBackground).clickable(role = Role.Button, onClick = onCustomize)
                .heightIn(min = 54.dp).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(painterResource(R.drawable.ic_edit), null, Modifier.size(19.dp), tint = AppAccent)
            Text(if (settings.preset == null) "تعديل الجدول" else "تخصيص الجدول", Modifier.weight(1f),
                color = AppAccent, fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
            Icon(painterResource(R.drawable.ic_qibla_chevron), null, Modifier.size(19.dp), tint = AppAccent)
        }
    }
}

@Composable
private fun PresetGrid(selected: Frequency?, onSelect: (Frequency) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 14.dp)) {
        val columns = if (maxWidth >= 248.dp * LocalDensity.current.fontScale) 2 else 1
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Frequency.entries.chunked(columns).forEach { choices ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    choices.forEach { choice ->
                        val active = choice == selected
                        val shape = RoundedCornerShape(12.dp)
                        Row(
                            Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp).clip(shape)
                                .background(if (active) AppAccent else Color.White)
                                .border(1.dp, if (active) AppAccent else AppBorder, shape)
                                .selectable(active, role = Role.RadioButton) { onSelect(choice) }
                                .padding(horizontal = 6.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (active) Icon(painterResource(R.drawable.ic_check), null, Modifier.size(17.dp), tint = Color.White)
                            Text(choice.label, Modifier.weight(1f, fill = false), color = if (active) Color.White else TextDark,
                                fontSize = 14.sp, lineHeight = 21.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }
    }
}
