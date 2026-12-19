package com.tunisianprayertimes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tunisianprayertimes.R
import com.tunisianprayertimes.fasting.FastingReminder
import com.tunisianprayertimes.remembrance.AdviceSchedule
import com.tunisianprayertimes.remembrance.AdviceSchedule.Days
import com.tunisianprayertimes.remembrance.AdviceSchedule.Timing
import com.tunisianprayertimes.ui.theme.TextDark
import com.tunisianprayertimes.ui.theme.TextMuted
import java.time.DayOfWeek
import java.time.LocalDate

private enum class DayChoice(val label: String) {
    Daily("كل يوم"), Selected("أيام محدّدة"), Interval("كل بضعة أيام"), Weekly("أسبوعيًا"), Monthly("شهريًا"),
}

private enum class TimeChoice(val label: String) {
    Count("عدد المرّات"), Interval("فاصل زمني"), Fixed("أوقات محدّدة"),
}

private const val ADD_TIME = -1
private const val START_TIME = -2
private const val END_TIME = -3

/** Draft fields are saved across recreation. Only Save can change the active alarms. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AdviceScheduleEditor(
    initial: AdviceSchedule,
    today: LocalDate,
    onCancel: () -> Unit,
    onSave: (AdviceSchedule) -> Unit,
) {
    val days = initial.days
    val timing = initial.timing
    var dayChoice by rememberSaveable {
        mutableStateOf(when (days) {
            is Days.Every -> if (days.period == 1) DayChoice.Daily else DayChoice.Interval
            is Days.Weekdays -> DayChoice.Selected
            is Days.Weekly -> DayChoice.Weekly
            is Days.Monthly -> DayChoice.Monthly
        })
    }
    var weekdays by rememberSaveable { mutableStateOf((days as? Days.Weekdays)?.selected.orEmpty().map { it.value }.toIntArray()) }
    var period by rememberSaveable { mutableStateOf(((days as? Days.Every)?.period?.takeIf { it > 1 } ?: 3).toString()) }
    var weekly by rememberSaveable { mutableStateOf(((days as? Days.Weekly)?.count ?: 2).toString()) }
    var monthly by rememberSaveable { mutableStateOf(((days as? Days.Monthly)?.day ?: today.dayOfMonth).toString()) }

    var timeChoice by rememberSaveable {
        mutableStateOf(when (timing) {
            is Timing.Spread -> TimeChoice.Count
            is Timing.Interval -> TimeChoice.Interval
            is Timing.Fixed -> TimeChoice.Fixed
        })
    }
    var count by rememberSaveable { mutableStateOf(((timing as? Timing.Spread)?.count ?: 1).toString()) }
    val minutes = (timing as? Timing.Interval)?.minutes ?: 60
    var hours by rememberSaveable { mutableStateOf(minutes % 60 == 0) }
    var minuteValue by rememberSaveable { mutableStateOf(minutes.toString()) }
    var hourValue by rememberSaveable { mutableStateOf(((minutes + 30) / 60).coerceAtLeast(1).toString()) }
    val interval = if (hours) hourValue else minuteValue
    var fixed by rememberSaveable { mutableStateOf((timing as? Timing.Fixed)?.minutes.orEmpty().toIntArray()) }
    var daylight by rememberSaveable { mutableStateOf(initial.window == null) }
    var start by rememberSaveable { mutableIntStateOf(initial.window?.start ?: 9 * 60) }
    var end by rememberSaveable { mutableIntStateOf(initial.window?.end ?: 17 * 60) }
    var editing by rememberSaveable { mutableStateOf<Int?>(null) }

    val intervalRange = if (hours) 1..24 else 15..1440
    val customWindow = timeChoice != TimeChoice.Fixed && !daylight
    val dayField = remember { BringIntoViewRequester() }
    val timeField = remember { BringIntoViewRequester() }
    val windowField = remember { BringIntoViewRequester() }
    var revealWindow by remember { mutableStateOf(false) }
    val dayError = when {
        dayChoice == DayChoice.Selected && weekdays.isEmpty() -> "اختر يومًا واحدًا على الأقل."
        dayChoice == DayChoice.Interval && period.toIntOrNull() !in 2..365 -> "اختر فاصلًا من يومين إلى 365 يومًا."
        dayChoice == DayChoice.Weekly && weekly.toIntOrNull() !in 1..6 -> "اختر من يوم واحد إلى 6 أيام، أو اختر «كل يوم»."
        dayChoice == DayChoice.Monthly && monthly.toIntOrNull() !in 1..31 -> "اختر يومًا من 1 إلى 31."
        else -> null
    }
    val timeError = when {
        timeChoice == TimeChoice.Count && count.toIntOrNull() !in 1..24 -> "اختر من تذكير واحد إلى 24 تذكيرًا."
        timeChoice == TimeChoice.Interval && interval.toIntOrNull() !in intervalRange ->
            if (hours) "اختر فاصلًا من ساعة إلى 24 ساعة." else "اختر فاصلًا من 15 إلى 1440 دقيقة."
        timeChoice == TimeChoice.Fixed && fixed.isEmpty() -> "أضف وقتًا واحدًا على الأقل."
        else -> null
    }
    val windowError = when {
        customWindow && end <= start -> "اختر وقت نهاية بعد البداية في اليوم نفسه."
        customWindow && timeChoice == TimeChoice.Count && end - start < (count.toIntOrNull() ?: 0) ->
            "وسّع الفترة أو قلّل عدد التذكيرات."
        else -> null
    }
    val errorField = when {
        dayError != null -> dayField
        timeError != null -> timeField
        else -> windowField
    }
    AdviceEditor("تخصيص الجدول", "حفظ", dayError ?: timeError ?: windowError, onCancel, errorField = errorField, onConfirm = {
        val selectedDays = when (dayChoice) {
            DayChoice.Daily -> Days.Every()
            DayChoice.Selected -> Days.Weekdays(weekdays.map(DayOfWeek::of).toSet())
            DayChoice.Interval -> (days as? Days.Every)?.takeIf { it.period == period.toInt() }
                ?: Days.Every(period.toInt(), today.toEpochDay())
            DayChoice.Weekly -> Days.Weekly(weekly.toInt())
            DayChoice.Monthly -> Days.Monthly(monthly.toInt())
        }
        val selectedTime = when (timeChoice) {
            TimeChoice.Count -> Timing.Spread(count.toInt())
            TimeChoice.Interval -> Timing.Interval(interval.toInt() * if (hours) 60 else 1)
            TimeChoice.Fixed -> Timing.Fixed(fixed.toList())
        }
        onSave(AdviceSchedule(selectedDays, selectedTime, if (customWindow) AdviceSchedule.Window(start, end) else null))
    }) {
        AdviceDaySelector(dayChoice) { dayChoice = it }
        when (dayChoice) {
            DayChoice.Selected -> {
                FlowRow(Modifier.fillMaxWidth().bringIntoViewRequester(dayField)
                    .background(AppBackground, RoundedCornerShape(14.dp)).padding(8.dp), maxItemsInEachRow = 4,
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DayOfWeek.entries.sortedBy { it.value % 7 }.forEach { day ->
                        val active = day.value in weekdays
                        Choice(FastingReminder.dayName(day), active, multiple = true) {
                            weekdays = if (active) weekdays.filter { it != day.value }.toIntArray() else weekdays + day.value
                        }
                    }
                }
            }
            DayChoice.Interval -> AdviceNumber("الفاصل بالأيام", period, 2..365, Modifier.bringIntoViewRequester(dayField)) { period = it }
            DayChoice.Weekly -> AdviceNumber("أيام متغيّرة أسبوعيًا", weekly, 1..6, Modifier.bringIntoViewRequester(dayField)) { weekly = it }
            DayChoice.Monthly -> {
                AdviceNumber("اليوم من الشهر", monthly, 1..31, Modifier.bringIntoViewRequester(dayField)) { monthly = it }
                if (monthly.toIntOrNull() in 29..31) {
                    Text("في الأشهر الأقصر، يصلك التذكير في آخر يوم.", fontSize = 13.sp, color = TextMuted)
                }
            }
            DayChoice.Daily -> Unit
        }
        HorizontalDivider(Modifier.padding(vertical = 4.dp), color = AppBorder)
        SectionTitle("التذكير خلال اليوم")
        EndpointModeChoices(TimeChoice.entries.map { it.label }, timeChoice.ordinal, enabled = true,
            onSelected = { timeChoice = TimeChoice.entries[it] })
        when (timeChoice) {
            TimeChoice.Count -> AdviceNumber("عدد التذكيرات", count, 1..24, Modifier.bringIntoViewRequester(timeField)) { count = it }
            TimeChoice.Interval -> AdviceNumber(
                if (hours) "الفاصل بالساعات" else "الفاصل بالدقائق", interval, intervalRange,
                modifier = Modifier.bringIntoViewRequester(timeField),
                units = {
                    Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Choice("دقائق", !hours) { hours = false }
                        Choice("ساعات", hours) { hours = true }
                    }
                },
            ) { if (hours) hourValue = it else minuteValue = it }
            TimeChoice.Fixed -> {
                FlowRow(Modifier.bringIntoViewRequester(timeField), horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    fixed.forEach { minute ->
                        ClockButton(prayerClockText(minute), "تعديل موعد ${prayerClockText(minute)}") { editing = minute }
                    }
                    TextButton(onClick = { editing = ADD_TIME }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(painterResource(R.drawable.ic_add), null, Modifier.size(20.dp))
                        Text("إضافة وقت", Modifier.padding(start = 4.dp))
                    }
                }
            }
        }
        if (timeChoice != TimeChoice.Fixed) {
            HorizontalDivider(Modifier.padding(vertical = 4.dp), color = AppBorder)
            SectionTitle("فترة التذكير")
            EndpointModeChoices(listOf("نهارًا", "فترة محدّدة"), if (daylight) 0 else 1, enabled = true,
                onSelected = { daylight = it == 0; revealWindow = !daylight })
            if (!daylight) {
                LaunchedEffect(revealWindow) {
                    if (revealWindow) {
                        windowField.bringIntoView()
                        revealWindow = false
                    }
                }
                FlowRow(Modifier.fillMaxWidth().bringIntoViewRequester(windowField), horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ClockButton("من ${prayerClockText(start)}", modifier = Modifier.weight(1f)) { editing = START_TIME }
                    ClockButton("إلى ${prayerClockText(end)}", modifier = Modifier.weight(1f)) { editing = END_TIME }
                }
            }
        }
    }

    editing?.let { target ->
        val value = when (target) {
            START_TIME -> start
            END_TIME -> end
            ADD_TIME -> (0 until 24).map { (it + 9) % 24 * 60 }.firstOrNull { it !in fixed } ?: 0
            else -> target
        }
        val title = when (target) {
            START_TIME -> "وقت البداية"
            END_TIME -> "وقت النهاية"
            else -> "وقت التذكير"
        }
        AdviceClockDialog(title, value,
            duplicate = { time -> timeChoice == TimeChoice.Fixed && time != target && time in fixed },
            onDismiss = { editing = null },
            onRemove = if (target >= 0) ({
                fixed = fixed.filter { it != target }.toIntArray()
                editing = null
            }) else null,
        ) { time ->
            when (target) {
                START_TIME -> start = time
                END_TIME -> end = time
                else -> fixed = (fixed.filter { it != target } + time).sorted().toIntArray()
            }
            editing = null
        }
    }
}

@Composable
private fun AdviceDaySelector(choice: DayChoice, onSelect: (DayChoice) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button) { open = true }
        .heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("أيام التذكير", Modifier.weight(1f), color = TextDark, fontSize = 15.sp,
            lineHeight = 22.sp, fontWeight = FontWeight.Bold)
        Box(Modifier.weight(1f)) {
            Row(Modifier.fillMaxWidth().background(AppSelectedFill, RoundedCornerShape(12.dp)).heightIn(min = 48.dp)
                .padding(start = 14.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(choice.label, Modifier.weight(1f), color = AppStrongAccent, fontSize = 15.sp,
                    lineHeight = 21.sp, fontWeight = FontWeight.SemiBold)
                Icon(painterResource(R.drawable.ic_expand_more), null, Modifier.size(18.dp), tint = AppAccent)
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = Color.White,
                shape = RoundedCornerShape(16.dp), modifier = Modifier.selectableGroup()) {
                DayChoice.entries.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option.label, color = if (option == choice) AppStrongAccent else TextDark) },
                        trailingIcon = {
                            if (option == choice) Icon(painterResource(R.drawable.ic_check), null, tint = AppAccent)
                        },
                        onClick = { open = false; onSelect(option) },
                        modifier = Modifier.background(if (option == choice) AppSelectedFill else Color.White)
                            .semantics { selected = option == choice },
                    )
                }
            }
        }
    }
}

@Composable
internal fun AdvicePauseEditor(today: LocalDate, until: LocalDate?, onCancel: () -> Unit, onPause: (Int) -> Unit) {
    var days by rememberSaveable { mutableStateOf(until?.let { (it.toEpochDay() - today.toEpochDay()).toString() } ?: "7") }
    val amount = days.toIntOrNull()?.takeIf { it in 1..365 }
    AdviceEditor("إيقاف مؤقّت", if (until == null) "إيقاف" else "حفظ", if (amount == null) "اختر من يوم واحد إلى 365 يومًا." else null,
        onCancel = onCancel, onConfirm = { amount?.let(onPause) }) {
        ChoiceRow {
            Choice("حتى الغد", amount == 1) { days = "1" }
            Choice("أسبوع", amount == 7) { days = "7" }
            Choice("30 يومًا", amount == 30) { days = "30" }
        }
        AdviceNumber("عدد الأيام", days, 1..365) { days = it }
        if (amount != null) {
            val date = today.plusDays(amount.toLong())
            Text("ينتهي الإيقاف في ${gregorianDateWithoutWeekday(date, date.year != today.year)}.", color = AppStrongAccent,
                fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun AdviceEditor(
    title: String, confirm: String, error: String?, onCancel: () -> Unit, onConfirm: () -> Unit,
    errorField: BringIntoViewRequester? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    var attempted by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding()) {
        Column(
            Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(title, Modifier.semantics { heading() }.padding(bottom = 4.dp), color = AppStrongAccent,
                fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold)
            content()
        }
        HorizontalDivider(color = AppBorder)
        if (attempted && error != null) {
            LaunchedEffect(error) { errorField?.bringIntoView() }
            Text(error, Modifier.padding(horizontal = 18.dp).padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
                color = MaterialTheme.colorScheme.error, fontSize = 13.sp, lineHeight = 19.sp)
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = {
                focus.clearFocus()
                if (error == null) onConfirm() else attempted = true
            },
                modifier = Modifier.weight(1f).heightIn(min = 50.dp), shape = RoundedCornerShape(14.dp)) {
                Text(confirm, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = onCancel, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("إلغاء", fontSize = 15.sp, color = AppAccent)
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, Modifier.semantics { heading() }, color = TextDark, fontWeight = FontWeight.Bold,
        fontSize = 15.sp, lineHeight = 22.sp)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChoiceRow(content: @Composable () -> Unit) {
    FlowRow(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) { content() }
}

@Composable
private fun Choice(label: String, active: Boolean, multiple: Boolean = false, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    val action = if (multiple) Modifier.toggleable(active, role = Role.Checkbox) { onClick() }
        else Modifier.selectable(active, role = Role.RadioButton, onClick = onClick)
    Box(
        Modifier.heightIn(min = 48.dp).clip(shape).background(if (active) AppAccent else Color.White)
            .border(1.dp, if (active) AppAccent else AppBorder, shape).then(action).padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontSize = 14.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold,
            color = if (active) Color.White else TextDark, textAlign = TextAlign.Center)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdviceNumber(
    label: String, value: String, range: IntRange, modifier: Modifier = Modifier,
    units: (@Composable () -> Unit)? = null, onChange: (String) -> Unit,
) {
    val current = value.toIntOrNull()
    val focus = LocalFocusManager.current
    FlowRow(
        modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically, verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (units != null) units()
        else Text(label, Modifier.padding(end = 8.dp), color = TextMuted, fontSize = 14.sp, lineHeight = 21.sp)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            val shape = RoundedCornerShape(14.dp)
            Row(Modifier.clip(shape).background(AppBackground), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onChange(((current ?: range.first) - 1).coerceIn(range).toString()) },
                    enabled = current == null || current > range.first) {
                    Icon(painterResource(R.drawable.ic_remove), "تقليل $label", Modifier.size(20.dp))
                }
                BasicTextField(
                    value = value,
                    onValueChange = { input ->
                        val digits = normalizeEndpointNumber(input)
                        if (digits.length <= range.last.toString().length) onChange(digits)
                    },
                    modifier = Modifier.width(56.dp * LocalDensity.current.fontScale.coerceAtLeast(1f))
                        .heightIn(min = 48.dp).semantics { contentDescription = label },
                    textStyle = LocalTextStyle.current.copy(color = AppStrongAccent, fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center, textDirection = TextDirection.Ltr, fontSize = 18.sp),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                    decorationBox = { field -> Box(contentAlignment = Alignment.Center) { field() } },
                )
                IconButton(onClick = { onChange(((current ?: (range.first - 1)) + 1).coerceIn(range).toString()) },
                    enabled = current == null || current < range.last) {
                    Icon(painterResource(R.drawable.ic_add), "زيادة $label", Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun ClockButton(text: String, description: String? = null, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).background(AppSelectedFill)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { if (description != null) contentDescription = description }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_adhkar_clock), null, Modifier.size(18.dp), tint = AppAccent)
        Text(text, color = AppStrongAccent, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
    }
}

@Composable
private fun AdviceClockDialog(
    title: String, minute: Int, duplicate: (Int) -> Boolean, onDismiss: () -> Unit,
    onRemove: (() -> Unit)?, onConfirm: (Int) -> Unit,
) {
    var h by rememberSaveable { mutableStateOf((minute / 60).toString().padStart(2, '0')) }
    var m by rememberSaveable { mutableStateOf((minute % 60).toString().padStart(2, '0')) }
    val hour = h.toIntOrNull()
    val part = m.toIntOrNull()
    val time = if (hour != null && hour in 0..23 && part != null && part in 0..59) hour * 60 + part else null
    val error = when {
        time == null -> "أدخل وقتًا من ${prayerClockText(0)} إلى ${prayerClockText(1439)}."
        duplicate(time) -> "هذا الوقت مضاف بالفعل."
        else -> null
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.widthIn(max = 400.dp).fillMaxWidth().padding(16.dp),
            shape = RoundedCornerShape(22.dp), color = Color.White) {
            Column(Modifier.padding(top = 16.dp)) {
                AdviceEditor(title, "تم", error, onDismiss, onConfirm = { time?.let(onConfirm) }) {
                    EndpointInlineClockInput(h, m, enabled = true,
                        onHourValueChange = { h = normalizeEndpointNumber(it).take(2) },
                        onMinuteValueChange = { m = normalizeEndpointNumber(it).take(2) })
                    if (onRemove != null) TextButton(onClick = onRemove) {
                        Text("حذف الوقت", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}
