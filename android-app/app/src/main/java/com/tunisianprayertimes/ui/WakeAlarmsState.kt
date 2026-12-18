package com.tunisianprayertimes.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.tunisianprayertimes.PrayerWakeConfig
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.SilenceWindowEdit
import com.tunisianprayertimes.WakeMainAlarmMode
import com.tunisianprayertimes.WakeRepeatMode
import com.tunisianprayertimes.fasting.FastingReminder
import com.tunisianprayertimes.wake.PrayerWakeRepository
import com.tunisianprayertimes.wake.WakeAlarmScheduler
import com.tunisianprayertimes.wake.prayerWakeJson
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private val WakeDraftSaver = Saver<PrayerWakeConfig?, String>(
    save = { config -> config?.let { prayerWakeJson.encodeToString(PrayerWakeConfig.serializer(), it) } },
    restore = { prayerWakeJson.decodeFromString(PrayerWakeConfig.serializer(), it) },
)

@Composable
internal fun rememberWakeAlarmsState(
    requestSequence: Int,
    schedule: MainSchedule,
    onReturnToPrayers: () -> Unit,
): WakeAlarmsState {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember(context) { PrayerWakeRepository(context) }
    val alarms: State<List<PrayerWakeConfig>?> = repository.wakeAlarms.collectAsState(initial = null)
    val draft = rememberSaveable(requestSequence, stateSaver = WakeDraftSaver) {
        mutableStateOf<PrayerWakeConfig?>(null)
    }
    val quickAdd = rememberSaveable { mutableStateOf(false) }
    val returnToPrayers = rememberSaveable(requestSequence) { mutableStateOf(false) }
    val state = remember(context, requestSequence, schedule) {
        WakeAlarmsState(context, scope, repository, alarms, draft, quickAdd, returnToPrayers, schedule)
    }
    LaunchedEffect(state, state.draft) {
        if (state.draft == null && returnToPrayers.value) {
            returnToPrayers.value = false
            onReturnToPrayers()
        }
    }
    return state
}

@Stable
internal class WakeAlarmsState(
    private val context: Context,
    private val scope: CoroutineScope,
    private val repository: PrayerWakeRepository,
    storedAlarms: State<List<PrayerWakeConfig>?>,
    currentDraft: MutableState<PrayerWakeConfig?>,
    quickAdd: MutableState<Boolean>,
    returnAfterEdit: MutableState<Boolean>,
    private val schedule: MainSchedule,
) {
    val stored by storedAlarms
    var draft by currentDraft
        private set
    var quickAddVisible by quickAdd
    private var returnToPrayers by returnAfterEdit
    val showAddButton get() = stored?.isNotEmpty() == true && draft == null

    fun create(preset: WakeQuickPreset) = edit(newWakeAlarmConfig(preset))

    fun edit(config: PrayerWakeConfig) {
        quickAddVisible = false
        draft = config
    }

    fun editFromTimeline(alarmId: String, onOpenAlarms: () -> Unit) {
        val alarm = stored?.firstOrNull { it.id == alarmId } ?: return
        returnToPrayers = true
        onOpenAlarms()
        edit(alarm)
    }

    fun dismiss() {
        draft = null
    }

    fun addSuggestedFajr(config: PrayerWakeConfig, delegationId: Int, onPlaceRequired: () -> Unit) {
        when {
            !PrefsManager.hasConfirmedPlace(context) -> onPlaceRequired()
            hasUnresolvedWakeSilenceConflict(context, delegationId, config) -> edit(config)
            else -> scope.launch {
                repository.saveWakeConfig(config)
                schedule.reschedule()
            }
        }
    }

    fun save(edited: PrayerWakeConfig, silenceEdit: SilenceWindowEdit?) {
        // A repeating suhoor alarm becomes a personal alarm that the fasting card cannot replace.
        val madePersonal = edited.id == FastingReminder.SUHOOR_ALARM_ID && edited.repeatMode != WakeRepeatMode.ONCE
        val config = if (madePersonal) edited.copy(id = UUID.randomUUID().toString(), title = "") else edited
        scope.launch {
            if (madePersonal) repository.deleteWakeAlarm(edited.id)
            repository.saveWakeConfig(config)
            dismiss()
            schedule.reschedule(config, silenceEdit)
        }
    }

    fun setEnabled(alarm: PrayerWakeConfig, enabled: Boolean, onPlaceRequired: () -> Unit) {
        if (enabled && alarm.mainAlarm.mode == WakeMainAlarmMode.PRAYER_RELATIVE && !PrefsManager.hasConfirmedPlace(context)) {
            onPlaceRequired()
            return
        }
        val updated = alarm.copy(enabled = enabled)
        scope.launch {
            repository.saveWakeConfig(updated)
            schedule.reschedule(editedWake = updated)
        }
    }

    fun skipNext(alarm: PrayerWakeConfig) {
        scope.launch {
            WakeAlarmScheduler.toggleSkipNextWakeOccurrence(context, alarm.id)
            // A fasting reminder on screen may depend on this ring.
            FastingReminder.refreshLater(context)
        }
    }

    fun stop(alarm: PrayerWakeConfig) {
        scope.launch {
            WakeAlarmScheduler.stopWakeAlarm(context, alarm.id)
            schedule.reschedule()
        }
    }

    fun delete(id: String) {
        WakeAlarmScheduler.removeSilenceUntilAlarm(context, id)
        scope.launch {
            repository.deleteWakeAlarm(id)
            if (draft?.id == id) dismiss()
            schedule.reschedule()
        }
    }
}
