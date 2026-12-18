package com.tunisianprayertimes.ui

import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.timepicker.TimeFormat
import com.tunisianprayertimes.DateSource
import com.tunisianprayertimes.EidSilenceWindows
import com.tunisianprayertimes.Prayer
import com.tunisianprayertimes.PrayerTimesRepository
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.R
import com.tunisianprayertimes.RamadanNight
import com.tunisianprayertimes.SilenceWindowEdit
import com.tunisianprayertimes.engine.TimeEvent
import com.tunisianprayertimes.mosque.MosqueSilenceSettings
import com.tunisianprayertimes.place.PrayerPlace
import com.tunisianprayertimes.ui.theme.TextDark
import com.tunisianprayertimes.ui.theme.TextMuted
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun PrayerSettingsCard(
    delegationId: Int,
    activity: AppCompatActivity,
    placeConfirmed: Boolean,
    timetableUncovered: Boolean,
    autoSilenceEnabled: Boolean,
    onChooseLocation: () -> Unit,
    pendingMethodRow: (@Composable () -> Unit)?,
    selectedDate: LocalDate,
    onSelectedDateChange: (LocalDate) -> Unit,
    onConfigChanged: (SilenceWindowEdit?) -> Unit,
    onEidChoiceApplied: () -> Unit,
    silenceSetupIssues: List<Int>?,
    onOpenSilenceSetup: () -> Unit,
) {
    val context = LocalContext.current
    var refreshTick by remember { mutableIntStateOf(0) }

    val correctedCalendar = rememberTunisianHijriCalendar()
    val selectedHijriYear = correctedCalendar.date(selectedDate).year
    val lifecycleOwner = LocalLifecycleOwner.current
    val displayedPlace = remember(delegationId) { PrayerTimesRepository.place(context) }
    val choiceScope = rememberCoroutineScope()
    var currentTimeMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val placeTime = Instant.ofEpochMilli(currentTimeMillis).atZone(displayedPlace.zone)
    val isToday = selectedDate == placeTime.toLocalDate()

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                currentTimeMillis = System.currentTimeMillis()
                refreshTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(lifecycleOwner) {
        // While the screen shows; back in front, the minute is brought up to date before the first wait.
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            currentTimeMillis = System.currentTimeMillis()
            while (true) {
                val now = System.currentTimeMillis()
                val nextMinuteMillis = ((now / 60_000L) + 1L) * 60_000L
                delay((nextMinuteMillis - now).coerceAtLeast(1L))
                currentTimeMillis = System.currentTimeMillis()
            }
        }
    }

    // The anchors show the phone's clock (D8): the zone is read again at each recomposition (every minute and on
    // resume), so a zone change re-anchors the rows as it does the hero and the night card.
    val phoneZone = ZoneId.systemDefault()
    // The five adhans of the prayer day shown, as instants (6.6).
    val dailyAnchors = remember(delegationId, selectedDate, refreshTick, phoneZone) {
        runCatching { prayerTimelineAnchors(context, selectedDate, displayedPlace) }.getOrDefault(emptyMap())
    }
    // Evaluate the Eid cutoff on the place's civil day even when the phone is across midnight.
    val placeDhuhr = dailyAnchors[Prayer.DHUHR]?.adhan?.atZone(displayedPlace.zone)

    val dateRange = remember(displayedPlace) { PrayerTimesRepository.getDateRange(displayedPlace) }
    val previousDay = selectedDate.minusDays(1)
    val nextDay = selectedDate.plusDays(1)

    val pastDhuhr = isToday && placeTime.toLocalTime() >= (placeDhuhr?.toLocalTime() ?: LocalTime.of(13, 0))
    val eidDates = remember(displayedPlace, selectedDate, correctedCalendar, pastDhuhr) {
        buildMap<Prayer, LocalDate> {
            if (displayedPlace is PrayerPlace.Inm) {
                eidTimetableDate(correctedCalendar.eventDates(selectedHijriYear, 10), selectedDate, pastDhuhr)
                    ?.let { put(Prayer.AID_FITR, it) }
                eidTimetableDate(correctedCalendar.eventDates(selectedHijriYear, 12), selectedDate, pastDhuhr)
                    ?.let { put(Prayer.AID_ADHA, it) }
            }
        }
    }
    val estimatedEids = eidDates.filter { (prayer, day) -> EidSilenceWindows.dateSource(prayer, day) == DateSource.ESTIMATE }
    val chosenEids = remember(context, refreshTick, estimatedEids) {
        estimatedEids.filter { (prayer, day) -> EidSilenceWindows.isChosen(context, prayer, day) }
    }

    // Jumu'a and Eid times are edited from their rows: shown in the phone's clock, stored in the place's (6.6).
    var silenceTimesRevision by remember { mutableIntStateOf(0) }
    // Jumu'a's chooser (6.9, A18): the default, an hour before Asr (about one Tunisian user in ten), or a fixed time.
    var jumuaChooserOpen by rememberSaveable { mutableStateOf(false) }
    var editorPrayer by rememberSaveable(delegationId, selectedDate) { mutableStateOf<Prayer?>(null) }

    // Across midnight the hero can still be counting down to yesterday's Isha, or tomorrow's Fajr.
    val nextPrayer = remember(delegationId, refreshTick, currentTimeMillis, correctedCalendar, dailyAnchors.isNotEmpty()) {
        if (dailyAnchors.isEmpty()) null else resolveNextPrayerCountdown(context, currentTimeMillis)
    }?.prayerOn(selectedDate)

    // The editors' anchors (6.9, D8): each adhan as an instant; Jumu'a on the Friday on or after the date shown.
    val sectionAnchors: Map<Prayer, PrayerTimelineAnchor> = remember(
        delegationId, selectedDate, refreshTick, silenceTimesRevision, eidDates, phoneZone,
    ) {
        if (dailyAnchors.isEmpty()) return@remember emptyMap()
        val place = PrayerTimesRepository.place(context)
        buildMap {
            putAll(dailyAnchors)
            jumuaTimelineAnchor(context, selectedDate, place)?.let { put(Prayer.JOMOAA, it) }
            for ((prayer, day) in eidDates) {
                eidTimelineAnchor(context, prayer, day, place)?.let { put(prayer, it) }
            }
        }
    }
    val sunrise = remember(displayedPlace, selectedDate, dailyAnchors, refreshTick) {
        if (dailyAnchors.isEmpty()) null else PrayerTimesRepository.prayerDay(context, selectedDate, displayedPlace)
            ?.get(TimeEvent.SUNRISE)
    }
    val timetable = remember(selectedDate, sectionAnchors, sunrise, eidDates) {
        prayerTimetableOrder(selectedDate, sectionAnchors, sunrise?.at, Prayer.AID_FITR in eidDates, Prayer.AID_ADHA in eidDates)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .testTag(TestTags.PRAYER_SETTINGS)
                .clip(RoundedCornerShape(PrayerSilenceDimens.ContainerCorner))
                .background(PrayerSilencePalette.Surface)
                .border(
                    width = 1.dp,
                    color = PrayerSilencePalette.SoftBorder,
                    shape = RoundedCornerShape(PrayerSilenceDimens.ContainerCorner),
                ),
        ) {
            Box(modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)) {
                DateNavigationRow(
                    delegationId = delegationId,
                    selectedDate = calendarDateMillis(selectedDate),
                    isToday = isToday,
                    canGoBack = previousDay in dateRange,
                    canGoForward = nextDay in dateRange,
                    onPrevious = { onSelectedDateChange(previousDay) },
                    onNext = { onSelectedDateChange(nextDay) },
                    onDateSelected = { onSelectedDateChange(calendarLocalDate(it)) },
                )
            }
            // Show the place's UTC offset when the phone uses another zone.
            val placeOffset = remember(delegationId, selectedDate, phoneZone, refreshTick) {
                runCatching { timetablePlaceOffset(context, selectedDate, phoneZone) }.getOrNull()
            }
            pendingMethodRow?.invoke()
            placeOffset?.let { offset ->
                Text(
                    text = stringResource(R.string.today_phone_clock, offset),
                    fontSize = 12.sp,
                    color = PrayerSilencePalette.SecondaryText,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp).testTag("times_place_offset"),
                )
            }

            if (dailyAnchors.isNotEmpty()) {
                val mosqueMode = MosqueSilenceSettings.combined(context)
                timetable.forEachIndexed { index, prayer ->
                    if (index > 0) HorizontalDivider(color = PrayerSilencePalette.SoftBorder)
                    if (prayer == null) {
                        CompactSunriseRow(sunrise, selectedDate, phoneZone)
                    } else key(prayer) {
                        val anchor = sectionAnchors[prayer]
                        val canSilence = prayer !in estimatedEids || prayer in chosenEids
                        val summary = if (autoSilenceEnabled && canSilence && anchor != null) {
                            val config = remember(anchor, refreshTick, correctedCalendar) {
                                PrefsManager.getEffectiveConfig(context, prayer, displayedPlace, anchor.prayerDay)
                            }
                            val night = remember(anchor, refreshTick, correctedCalendar) {
                                if (prayer == Prayer.ISHA) PrefsManager.defaultIshaNight(
                                    context, displayedPlace, anchor.prayerDay, PrefsManager.getSilenceRule(context, prayer),
                                ) else RamadanNight.ORDINARY
                            }
                            val enabled = remember(prayer, refreshTick) { PrefsManager.isPrayerSilenceEnabled(context, prayer) }
                            timetableSilenceSummary(anchor, config, enabled, silenceSetupIssues?.isEmpty() == true, mosqueMode, night)
                        } else null
                        CompactPrayerTimeRow(
                            prayer = prayer,
                            name = prayerName(context, prayer),
                            anchor = anchor,
                            isNext = nextPrayer == prayer && anchor?.prayerDay == selectedDate,
                            onOpenEditor = anchor?.let { { editorPrayer = prayer } },
                            silenceSummary = summary,
                            otherDate = anchor?.prayerDay?.takeIf { it != selectedDate },
                            modifier = if (isToday && timetableUncovered && editorPrayer == null && anchor != null) {
                                firstTimetableRowModifier(activity, displayedPlace, placeConfirmed)
                            } else Modifier,
                        )
                    }
                }
            } else {
                Box(modifier = Modifier.padding(vertical = 12.dp)) {
                    PrayerDataUnavailable(
                        isToday = isToday,
                        onReturnToToday = { onSelectedDateChange(LocalDate.now(displayedPlace.zone)) },
                        onChooseLocation = onChooseLocation,
                        onRetry = { refreshTick++ },
                    )
                }
            }
        }
    }

    editorPrayer?.let { prayer ->
        val anchor = sectionAnchors[prayer]
        if (anchor != null) {
            val nextAnchor = remember(anchor) { nextTimelineAnchor(context, anchor) }
            val scale = remember(sectionAnchors, refreshTick, correctedCalendar) {
                val windows = sectionAnchors.values.map { entry ->
                    entry to resolvePrayerTimelineWindow(entry, PrefsManager.getEffectiveConfig(context, entry.prayer, displayedPlace, entry.prayerDay))
                }.filter { (_, window) -> window.endMinutes >= window.startMinutes }
                sharedPrayerTimelineScale(windows)
            }
            val offerDatedChoice = prayer in estimatedEids && anchor.prayerDay >= placeTime.toLocalDate() &&
                (prayer in chosenEids || autoSilenceEnabled && PrefsManager.isPrayerSilenceEnabled(context, prayer))
            TimetablePrayerEditor(
                onDismiss = { editorPrayer = null },
                otherDate = anchor.prayerDay.takeIf { it != selectedDate && !offerDatedChoice },
            ) {
                val setupIssue = firstPrayerSilenceIssue(silenceSetupIssues)
                if (setupIssue != null || !autoSilenceEnabled) {
                    PrayerSettingsLink(
                        title = stringResource(if (setupIssue != null) R.string.hero_finish_silence_setup else R.string.mosque_enable_auto),
                        summary = stringResource(setupIssue ?: R.string.timetable_rules_saved_while_off),
                        onClick = onOpenSilenceSetup,
                    )
                }
                if (offerDatedChoice) {
                    var choice by remember(prayer, anchor.prayerDay, refreshTick) { mutableStateOf(prayer in chosenEids) }
                    EidDateSilenceSwitch(prayerName(context, prayer), anchor.prayerDay, choice) { chosen ->
                        choiceScope.launch {
                            val saved = EidSilenceWindows.setChosen(context, prayer, anchor.prayerDay, chosen)
                            choice = EidSilenceWindows.isChosen(context, prayer, anchor.prayerDay)
                            if (!saved) Toast.makeText(context, R.string.prayer_silence_save_failed, Toast.LENGTH_LONG).show()
                            refreshTick++
                            onEidChoiceApplied()
                        }
                    }
                }
                PrayerRow(
                    prayer = prayer,
                    prayerName = prayerName(context, prayer, prayer in estimatedEids && !offerDatedChoice),
                    anchor = anchor,
                    nextAnchor = nextAnchor,
                    timelineScale = scale,
                    isNextPrayer = nextPrayer == prayer && anchor.prayerDay == selectedDate,
                    onConfigChanged = { edit ->
                        refreshTick++
                        onConfigChanged(edit)
                    },
                    onPrayerTimeClick = when (prayer) {
                        Prayer.JOMOAA -> { { jumuaChooserOpen = true } }
                        Prayer.AID_FITR, Prayer.AID_ADHA -> { {
                            val shown = Math.floorMod(anchor.minutes, 1440)
                            val fitr = prayer == Prayer.AID_FITR
                            val picker = appTimePickerBuilder(activity)
                                .setTimeFormat(TimeFormat.CLOCK_24H)
                                .setHour(shown / 60).setMinute(shown % 60)
                                .setTitleText(context.getString(if (fitr) R.string.pick_aid_fitr_time else R.string.pick_aid_adha_time))
                                .build()
                            picker.addOnPositiveButtonClickListener {
                                val clock = pickedPlaceClock(anchor, picker.hour, picker.minute)
                                val edit = SilenceWindowEdit.record(context, prayer) {
                                    if (fitr) PrefsManager.setAidFitrTime(context, clock.hour, clock.minute)
                                    else PrefsManager.setAidAdhaTime(context, clock.hour, clock.minute)
                                }
                                silenceTimesRevision++
                                refreshTick++
                                onConfigChanged(edit)
                            }
                            picker.show(activity.supportFragmentManager, "aid_time_picker")
                        } }
                        else -> null
                    },
                )
            }
        }
    }
    if (jumuaChooserOpen) {
        // Per country abroad (6.9, A18), today's keys in Tunisia; times shown in the phone's clock, as the rows.
        val place = PrayerTimesRepository.place(context)
        val jumua = sectionAnchors[Prayer.JOMOAA]
        val friday = jumua?.prayerDay ?: selectedDate
        val fixed = PrefsManager.getJumuaTime(context, place)
        fun shown(at: Instant?) = at?.let { formatPhoneClock(it.toEpochMilli()) }
        fun saveTime(save: () -> Unit) {
            val edit = SilenceWindowEdit.record(context, Prayer.JOMOAA, save)
            silenceTimesRevision++
            refreshTick++
            onConfigChanged(edit)
        }
        JumuaTimeDialog(
            current = when {
                fixed != null -> JumuaMode.FIXED
                PrefsManager.getJumuaMinutesBeforeAsr(context, place) != null -> JumuaMode.BEFORE_ASR
                else -> JumuaMode.DEFAULT
            },
            defaultAt = shown(PrayerTimesRepository.defaultJumuaTime(context, place, friday)),
            defaultHint = if (place is PrayerPlace.Inm) stringResource(R.string.jomoaa_time_default_tunisia_hint) else null,
            beforeAsrAt = shown(PrayerTimesRepository.jumuaBeforeAsr(context, friday, place, PrayerTimesRepository.JUMUA_MINUTES_BEFORE_ASR)),
            fixedAt = if (fixed != null) shown(jumua?.adhan) else null,
            onPick = { mode ->
                jumuaChooserOpen = false
                when (mode) {
                    JumuaMode.DEFAULT -> saveTime {
                        PrefsManager.setJumuaTime(context, place, null)
                    }
                    JumuaMode.BEFORE_ASR -> saveTime {
                        PrefsManager.setJumuaMinutesBeforeAsr(context, place, PrayerTimesRepository.JUMUA_MINUTES_BEFORE_ASR)
                    }
                    JumuaMode.FIXED -> {
                        val start = jumua?.let { Math.floorMod(it.minutes, 1440) } ?: (13 * 60)
                        val picker = appTimePickerBuilder(activity)
                            .setTimeFormat(TimeFormat.CLOCK_24H)
                            .setHour(start / 60)
                            .setMinute(start % 60)
                            .setTitleText(context.getString(R.string.pick_jomoaa_time))
                            .build()
                        picker.addOnPositiveButtonClickListener {
                            saveTime {
                                PrefsManager.setJumuaTime(context, place, pickedPlaceClock(jumua, picker.hour, picker.minute))
                            }
                        }
                        picker.show(activity.supportFragmentManager, "jomoaa_time_picker")
                    }
                }
            },
            onDismiss = { jumuaChooserOpen = false },
        )
    }
}

/** How the place's country sets Jumu'a (6.9, A18). */
private enum class JumuaMode { DEFAULT, BEFORE_ASR, FIXED }

/**
 * Jumu'a's time: the default (Dhuhr in Tunisia, A18 abroad), an hour before each Friday's Asr (about one Tunisian user
 * in ten, whose mosque prays then), or a fixed time. Each choice shows this Friday's time.
 */
@Composable
private fun JumuaTimeDialog(
    current: JumuaMode,
    defaultAt: String?,
    defaultHint: String?,
    beforeAsrAt: String?,
    fixedAt: String?,
    onPick: (JumuaMode) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(16.dp),
        containerColor = Color.White,
        title = {
            Text(
                text = stringResource(R.string.jomoaa_time_choice_title),
                color = AppStrongAccent,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                JumuaChoice(stringResource(R.string.jomoaa_time_default), defaultHint, defaultAt, current == JumuaMode.DEFAULT) { onPick(JumuaMode.DEFAULT) }
                JumuaChoice(stringResource(R.string.jomoaa_time_before_asr), null, beforeAsrAt, current == JumuaMode.BEFORE_ASR) {
                    onPick(JumuaMode.BEFORE_ASR)
                }
                JumuaChoice(stringResource(R.string.jomoaa_time_fixed), null, fixedAt, current == JumuaMode.FIXED) { onPick(JumuaMode.FIXED) }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.jomoaa_time_cancel))
            }
        },
    )
}

@Composable
private fun JumuaChoice(title: String, hint: String?, time: String?, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = TextDark, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
            hint?.let { Text(text = it, color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp) }
        }
        // A clock in Arabic text, isolated left to right.
        time?.let { Text(text = "⁦$it⁩", color = AppStrongAccent, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp)) }
    }
}

/** A clock picked in the phone's clock for [anchor]'s day, as the place's clock it is stored in (6.6). */
private fun pickedPlaceClock(anchor: PrayerTimelineAnchor?, hour: Int, minute: Int): LocalTime =
    anchor?.placeClockAt(Math.floorDiv(anchor.minutes, 1440) * 1440 + hour * 60 + minute) ?: LocalTime.of(hour, minute)
