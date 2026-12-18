package com.tunisianprayertimes.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.tunisianprayertimes.Delegation
import com.tunisianprayertimes.PrayerTimesRepository
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.place.PrayerPlace
import java.time.LocalDate

/** The place, date and open sheets continue to follow the selected place while another tab is visible. */
@Stable
internal class PrayerTabState(
    private val context: Context,
    timesId: MutableIntState,
    settings: MutableState<PrayerTabSettingsPage?>,
    pickedDay: MutableState<Long?>,
    todayState: State<LocalDate>,
) {
    var delegationId by timesId
        private set
    var placeProvisional by mutableStateOf(PrefsManager.isPlaceProvisional(context))
        private set
    var methodQuestion by mutableStateOf(readMethodQuestion())
        private set
    var methodChooserOpen by mutableStateOf(false)
    var locationPickerRequested by mutableStateOf(PrefsManager.consumePlacePickerOnStart(context))
    var settingsPage by settings
    val usesPlaceOnboarding = PrefsManager.usesPlaceOnboarding(context)

    val today by todayState
    private var pickedEpochDay by pickedDay
    val selectedDate get() = pickedEpochDay?.let(LocalDate::ofEpochDay) ?: today
    val browsingAnotherDate get() = selectedDate != today

    fun selectDate(date: LocalDate) {
        pickedEpochDay = date.takeUnless { it == today }?.toEpochDay()
    }

    private fun readMethodQuestion() = runCatching { pendingMethodQuestion(context) }.getOrNull()

    fun refreshPlace() {
        val id = screenTimesId(context)
        placeProvisional = PrefsManager.isPlaceProvisional(context)
        if (delegationId != id) {
            delegationId = id
            methodQuestion = readMethodQuestion()
        }
    }

    fun selectDelegation(delegation: Delegation) {
        PrefsManager.setDelegationId(context, delegation.id)
        refreshPlace()
    }

    fun answerMethod() {
        methodChooserOpen = false
        methodQuestion = null
        refreshPlace()
    }
}

@Composable
internal fun rememberPrayerTabState(isTodayTab: Boolean): PrayerTabState {
    val context = LocalContext.current
    val settings = rememberSaveable { mutableStateOf<PrayerTabSettingsPage?>(null) }
    val pickedDay = rememberSaveable { mutableStateOf<Long?>(null) }
    val timesId = rememberSaveable { mutableIntStateOf(screenTimesId(context)) }
    val zone = remember(context, timesId.intValue) { PrayerTimesRepository.place(context).zone }
    val today = rememberCalendarToday(zone)
    val todayState = rememberUpdatedState(today)
    val state = remember(context) { PrayerTabState(context, timesId, settings, pickedDay, todayState) }

    // A selected date becomes a rolling "today" when midnight catches up with it.
    LaunchedEffect(today) {
        if (pickedDay.value == today.toEpochDay()) pickedDay.value = null
    }
    DisposableEffect(context) {
        val unsubscribe = PrefsManager.observeLocationSelection(context, state::refreshPlace)
        state.refreshPlace()
        onDispose { unsubscribe() }
    }

    // Only established installations auto-open a new country's method question.
    var seen by rememberSaveable { mutableStateOf(setOf<String>()) }
    LaunchedEffect(isTodayTab, state.methodQuestion, state.placeProvisional) {
        val question = state.methodQuestion
        if (isTodayTab && !state.usesPlaceOnboarding && !state.placeProvisional &&
            question != null && question.hasChooser && question.key !in seen
        ) {
            seen = seen + question.key
            state.methodChooserOpen = true
        }
    }
    return state
}

/**
 * The id the screen keys its remembered times on: the delegation in Tunisia, else a negative hash of the
 * times key (6.6), so a new place or method abroad recomputes every remembered time and matches no delegation.
 */
internal fun screenTimesId(context: Context): Int = when (val place = PrayerTimesRepository.place(context)) {
    is PrayerPlace.Inm -> place.delegationId
    is PrayerPlace.Coordinates -> -(PrayerTimesRepository.timesKey(context, place).hashCode() and Int.MAX_VALUE) - 1
}
