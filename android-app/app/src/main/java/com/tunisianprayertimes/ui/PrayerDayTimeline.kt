package com.tunisianprayertimes.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.tunisianprayertimes.InmLocation
import com.tunisianprayertimes.Prayer
import com.tunisianprayertimes.PrayerTimesRepository
import com.tunisianprayertimes.PrayerWakeConfig
import com.tunisianprayertimes.R
import com.tunisianprayertimes.WakeAlarmComputer
import com.tunisianprayertimes.WakeMainAlarmMode
import com.tunisianprayertimes.WakeRepeatMode
import com.tunisianprayertimes.engine.PrayerDay
import com.tunisianprayertimes.engine.TimeEvent
import com.tunisianprayertimes.place.PrayerPlace
import com.tunisianprayertimes.platform.PrayerDataLoader
import com.tunisianprayertimes.wake.WakeAlarmScheduler
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Calendar
import kotlinx.coroutines.delay

@Composable
internal fun SunriseAndNightTimesCard(
    delegationId: Int,
    selectedDate: LocalDate,
    wakeAlarms: List<PrayerWakeConfig>?,
    onEditWakeAlarm: (String) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var currentTimeMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val placeZone = remember(delegationId) { PrayerTimesRepository.place(context).zone }
    val currentDay = Instant.ofEpochMilli(currentTimeMillis).atZone(placeZone).toLocalDate()
    val selectedDayMillis = calendarDateMillis(selectedDate)
    val selectedCalendar = remember(selectedDayMillis) {
        Calendar.getInstance().apply { timeInMillis = selectedDayMillis }
    }

    // The prayer days around the selected date, as instants shown in the phone's clock.
    val selectedTimes = remember(delegationId, selectedDayMillis) {
        runCatching { PrayerTimesRepository.prayerDay(context, selectedDate) }.getOrNull()
    }
    val previousTimes = remember(delegationId, selectedDayMillis) {
        runCatching { PrayerTimesRepository.prayerDay(context, selectedDate.minusDays(1)) }.getOrNull()
    }
    val nextTimes = remember(delegationId, selectedDayMillis) {
        runCatching { PrayerTimesRepository.prayerDay(context, selectedDate.plusDays(1)) }.getOrNull()
    }
    // The sun's altitude at the saved place: a delegation's INM point, or a place abroad's own point.
    val solarLocation = remember(context, delegationId) {
        when (val place = PrayerTimesRepository.place(context)) {
            is PrayerPlace.Inm -> PrayerDataLoader.prayerTimes(context).location(delegationId)
            is PrayerPlace.Coordinates ->
                InmLocation(place.point.latitude, place.point.longitude, (place.elevationM ?: 0).toDouble())
        }
    }

    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val now = System.currentTimeMillis()
                currentTimeMillis = now
                // A tenth of a degree can change within a minute. Stop refreshing in the background.
                delay(5_000L - now % 5_000L)
            }
        }
    }

    val selectedTimesForDay = selectedTimes ?: return
    fun atMillis(day: PrayerDay?, event: TimeEvent): Long? =
        day?.get(event)?.at?.toEpochMilli()
    val selectedFajrMillis = atMillis(selectedTimesForDay, TimeEvent.FAJR) ?: return
    val isToday = selectedDate == currentDay
    val usePreviousNight = isToday &&
        currentTimeMillis < selectedFajrMillis && previousTimes != null
    val nightStartTimes = if (usePreviousNight) requireNotNull(previousTimes) else selectedTimesForDay
    val nightEndTimes = if (usePreviousNight) selectedTimesForDay else (nextTimes ?: return)

    val nightStartMillis = atMillis(nightStartTimes, TimeEvent.MAGHRIB) ?: return
    val nightEndMillis = atMillis(nightEndTimes, TimeEvent.FAJR) ?: return
    if (nightEndMillis <= nightStartMillis) return

    val thirdDurationMillis = (nightEndMillis - nightStartMillis) / 3L
    val firstEndMillis = nightStartMillis + thirdDurationMillis
    val secondEndMillis = nightStartMillis + thirdDurationMillis * 2L
    // A time's minute counted from the selected day's midnight in the phone's clock: an Isha after midnight
    // (Paris in June) sorts after Maghrib in the details, at the same place on the dial.
    fun minuteOfSelectedDay(millis: Long): Int {
        val date = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
        return minuteOfDay(millis) + 1440 * ChronoUnit.DAYS.between(selectedDate, date).toInt()
    }
    // The rings shown are those of the 24 hours the dial draws: the day shown and the night after it (its Fajr to
    // the next), or, before today's Fajr, the night now running and the day after it. So the night arc holds
    // tonight's rings, not this morning's, and a ring that already rang today keeps its place.
    val dayMillis = 24L * 60L * 60L * 1000L
    val windowStartMillis = if (usePreviousNight) nightStartMillis else nightEndMillis - dayMillis
    val windowEndMillis = windowStartMillis + dayMillis
    val timelineAlarms = remember(wakeAlarms, delegationId, windowStartMillis) {
        val days = (-1..1).map { offset -> (selectedCalendar.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, offset) } }
        wakeAlarms.orEmpty()
            .flatMap { wakeAlarm ->
                days.flatMap { day -> scheduledWakeAlarmTriggersForDay(context, delegationId, wakeAlarm, day) }
                    .filter { trigger -> trigger.triggerAtMillis >= windowStartMillis && trigger.triggerAtMillis < windowEndMillis }
                    .distinctBy { trigger -> listOf(trigger.alarmId, trigger.subAlarmId, trigger.triggerAtMillis) }
                    .map { trigger ->
                        NightTimelineAlarm(
                            id = listOfNotNull(trigger.alarmId, trigger.subAlarmId, trigger.triggerAtMillis.toString()).joinToString(":"),
                            wakeAlarmId = trigger.alarmId,
                            title = wakeAlarm.title.ifBlank {
                                when (wakeAlarm.mainAlarm.mode) {
                                    WakeMainAlarmMode.FROM_NOW -> context.getString(R.string.wake_editor_mode_from_now)
                                    WakeMainAlarmMode.FIXED_TIME -> context.getString(R.string.wake_editor_mode_fixed)
                                    WakeMainAlarmMode.PRAYER_RELATIVE -> prayerName(context, trigger.effectivePrayer)
                                }
                            },
                            time = formatPhoneClock(trigger.triggerAtMillis),
                            minuteOfDay = minuteOfSelectedDay(trigger.triggerAtMillis),
                            isSubAlarm = trigger.isSubAlarm,
                        )
                    }
            }
            .sortedBy { alarm -> alarm.minuteOfDay }
    }
    fun timelinePrayer(prayer: Prayer, millis: Long): NightTimelinePrayer = NightTimelinePrayer(
        prayer = prayer,
        title = prayerName(context, prayer),
        time = formatPhoneClock(millis),
        minuteOfDay = minuteOfSelectedDay(millis),
    )
    val isFriday = selectedDate.dayOfWeek == DayOfWeek.FRIDAY
    val dhuhrMillis = atMillis(selectedTimesForDay, TimeEvent.DHUHR) ?: return
    // Jumu'a at its resolved time on a Friday (A18).
    val jumuaMillis = if (isFriday) PrayerTimesRepository.jumuaTime(context, selectedDate)?.toEpochMilli() else null
    // The day overview shows the selected day's own prayers.
    val timelinePrayers = listOfNotNull(
        timelinePrayer(Prayer.FAJR, selectedFajrMillis),
        timelinePrayer(if (jumuaMillis != null) Prayer.JOMOAA else Prayer.DHUHR, jumuaMillis ?: dhuhrMillis),
        atMillis(selectedTimesForDay, TimeEvent.ASR)?.let { timelinePrayer(Prayer.ASR, it) },
        atMillis(selectedTimesForDay, TimeEvent.MAGHRIB)?.let { timelinePrayer(Prayer.MAGHRIB, it) },
        atMillis(selectedTimesForDay, TimeEvent.ISHA)?.let { timelinePrayer(Prayer.ISHA, it) },
    )
    val sunriseMillis = atMillis(selectedTimesForDay, TimeEvent.SUNRISE) ?: return
    fun third(startMillis: Long, endMillis: Long) = NightThirdSegment(
        startTime = formatPhoneClock(startMillis),
        endTime = formatPhoneClock(endMillis),
        startMinuteOfDay = minuteOfSelectedDay(startMillis),
        endMinuteOfDay = minuteOfSelectedDay(endMillis),
    )
    val data = NightTimesCardData(
        selectedDateLabel = formatWakeAlarmDate(selectedDayMillis),
        sunAltitudeDeg = if (isToday) solarLocation?.let { solarAltitudeDegAt(it, currentTimeMillis) } else null,
        sunriseTime = formatPhoneClock(sunriseMillis),
        sunriseMinuteOfDay = minuteOfSelectedDay(sunriseMillis),
        currentMinuteOfDay = minuteOfDay(currentTimeMillis),
        showCurrentTime = isToday,
        thirds = listOf(
            third(nightStartMillis, firstEndMillis),
            third(firstEndMillis, secondEndMillis),
            third(secondEndMillis, nightEndMillis),
        ),
        timelinePrayers = timelinePrayers,
        timelineAlarms = timelineAlarms,
    )
    PrayerDayOverviewCard(data = data, onEditWakeAlarm = onEditWakeAlarm)
}

private fun minuteOfDay(targetTimeInMillis: Long): Int {
    val calendar = Calendar.getInstance().apply { timeInMillis = targetTimeInMillis }
    return calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
}

internal fun scheduledWakeAlarmTriggersForDay(
    context: Context,
    delegationId: Int,
    config: PrayerWakeConfig,
    day: Calendar,
): List<WakeAlarmComputer.ScheduledWakeTrigger> {
    if (!config.enabled) return emptyList()
    val isOneOff = config.mainAlarm.mode == WakeMainAlarmMode.FROM_NOW || config.repeatMode == WakeRepeatMode.ONCE
    if (isOneOff && config.mainAlarm.oneOffTriggerAtMillis <= 0L) return emptyList()
    val dayStart = startOfDayMillis(day.timeInMillis)
    val dayEnd = (day.clone() as Calendar).apply {
        timeInMillis = dayStart
        add(Calendar.DAY_OF_YEAR, 1)
    }.timeInMillis
    // Work backwards from each ring's offset to find its possible prayer dates. A ring just after
    // midnight can belong to yesterday's occurrence; a pre-alarm can belong to tomorrow's. The prayer itself
    // can fall on another calendar day than its prayer day (an Isha after midnight in Paris in June), so each
    // range takes one more day on both sides; rings outside [day] are filtered out below.
    val prayerOffset = if (config.mainAlarm.mode == WakeMainAlarmMode.PRAYER_RELATIVE) {
        config.mainAlarm.prayerOffset.minutes.toLong()
    } else {
        0L
    }
    val candidateDays = linkedSetOf<Long>()
    (listOf(0L) + config.subAlarms.map { it.signedOffsetMinutes.toLong() }).forEach { ringOffset ->
        val totalOffsetMillis = (prayerOffset + ringOffset) * 60_000L
        val firstDay = startOfDayMillis(dayStart - totalOffsetMillis)
        val lastDay = (day.clone() as Calendar).apply {
            timeInMillis = startOfDayMillis(dayEnd - 1L - totalOffsetMillis)
            add(Calendar.DAY_OF_YEAR, 1)
        }.timeInMillis
        val candidate = (day.clone() as Calendar).apply {
            timeInMillis = firstDay
            add(Calendar.DAY_OF_YEAR, -1)
        }
        while (candidate.timeInMillis <= lastDay) {
            candidateDays.add(candidate.timeInMillis)
            candidate.add(Calendar.DAY_OF_YEAR, 1)
        }
    }
    if (isOneOff) {
        candidateDays.add(startOfDayMillis(config.mainAlarm.oneOffTriggerAtMillis))
    }
    // Each candidate date as its prayer day of instants at the saved place (6.6), by its day offset from [day].
    val zone = ZoneId.systemDefault()
    val firstDate = Instant.ofEpochMilli(dayStart).atZone(zone).toLocalDate()
    val dayCalendar = (day.clone() as Calendar).apply { timeInMillis = dayStart }
    val prayerDays = candidateDays.sorted().flatMap { dateMillis ->
        val date = Instant.ofEpochMilli(dateMillis).atZone(zone).toLocalDate()
        val offset = ChronoUnit.DAYS.between(firstDate, date).toInt()
        WakeAlarmScheduler.loadPrayerDayContexts(context, dayCalendar, offset..offset)
    }
    return WakeAlarmComputer.scheduledTriggers(config, prayerDays)
        .filter { trigger -> trigger.triggerAtMillis >= dayStart && trigger.triggerAtMillis < dayEnd }
}

internal fun startOfDayMillis(sourceTimeInMillis: Long): Long {
    val calendar = Calendar.getInstance().apply {
        timeInMillis = sourceTimeInMillis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return calendar.timeInMillis
}
