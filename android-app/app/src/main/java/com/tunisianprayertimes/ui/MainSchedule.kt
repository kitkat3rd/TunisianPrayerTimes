package com.tunisianprayertimes.ui

import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.tunisianprayertimes.DelegationLocator
import com.tunisianprayertimes.ManualSilenceScheduler
import com.tunisianprayertimes.OfficialIslamicDates
import com.tunisianprayertimes.PrayerWakeConfig
import com.tunisianprayertimes.R
import com.tunisianprayertimes.ScheduleRefreshCoordinator
import com.tunisianprayertimes.SilenceWindowEdit
import com.tunisianprayertimes.access.AppAccessSnapshot
import com.tunisianprayertimes.access.inspectAccessWhenResumed
import com.tunisianprayertimes.access.readAppAccess
import com.tunisianprayertimes.adhkar.DhikrReminderScheduler
import com.tunisianprayertimes.mosque.presence.AutomaticSilenceMode
import com.tunisianprayertimes.wake.WakeAlarmScheduler
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Stable
internal class MainSchedule(
    private val context: Context,
    private val lifecycle: Lifecycle,
    private val scope: CoroutineScope,
    private val silence: MainSilenceState,
) {
    var revision by mutableIntStateOf(0)
        private set
    private var locationRefreshPending = true

    fun onResume() {
        locationRefreshPending = true
        requestRefresh()
    }

    fun requestRefresh() {
        revision++
    }

    // Only a resume can request a location fix. An edit or timer expiry must preserve a manual city pick.
    suspend fun synchronize(onLocationChanged: () -> Unit) {
        withContext(ScheduleRefreshCoordinator.scheduling) { ManualSilenceScheduler.restoreTimer(context) }
        if (locationRefreshPending && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            locationRefreshPending = false
            if (DelegationLocator.updateDelegationFromLastLocation(context)) onLocationChanged()
        }
        withContext(ScheduleRefreshCoordinator.scheduling) {
            ScheduleRefreshCoordinator.syncSilence(context, skipWhileManualSilence = true)
            ScheduleRefreshCoordinator.syncWake(context)
        }
        withContext(Dispatchers.IO) { DhikrReminderScheduler.refresh(context, rearm = true) }
        silence.refresh()
    }

    fun reschedule(editedWake: PrayerWakeConfig? = null, silenceEdit: SilenceWindowEdit? = null) {
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            // Runs even if the screen goes before its turn comes: the change it follows is already saved.
            val silenceApplied = withContext(NonCancellable + ScheduleRefreshCoordinator.scheduling) {
                if (silenceEdit == null) {
                    ScheduleRefreshCoordinator.syncSilence(context)
                } else {
                    ScheduleRefreshCoordinator.syncSilenceAfterEdit(context, silenceEdit) {
                        lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
                    }
                }
                ScheduleRefreshCoordinator.syncWake(context)
                editedWake == null || WakeAlarmScheduler.applyEditedTimerSilence(context, editedWake)
            }
            if (!silenceApplied) Toast.makeText(context, R.string.wake_timer_silence_unapplied, Toast.LENGTH_LONG).show()
            // Sync UI after rescheduling — scheduleAll may have silenced the phone
            // if the current time now falls inside a silence window.
            silence.refresh()
            requestRefresh()
        }
    }

    fun timesChanged(recheckReminders: Boolean) {
        scope.launch {
            ScheduleRefreshCoordinator.syncAll(context)
            if (recheckReminders) {
                withContext(Dispatchers.Default) { DhikrReminderScheduler.recheckSavedReminders(context) }
            }
        }
    }
}

@Composable
internal fun rememberMainSchedule(silence: MainSilenceState, onLocationChanged: () -> Unit): MainSchedule {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    val schedule = remember(context, lifecycle, scope, silence) { MainSchedule(context, lifecycle, scope, silence) }
    val latestLocationChanged by rememberUpdatedState(onLocationChanged)

    DisposableEffect(lifecycle, schedule) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) schedule.onResume()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(schedule, schedule.revision) {
        schedule.synchronize { latestLocationChanged() }
    }

    // The application schedules calendar changes. The UI only needs to refresh its visible controls.
    val records by OfficialIslamicDates.updates.collectAsStateWithLifecycle()
    val currentDates = records[algorithmicHijriYear(LocalDate.now())]
    LaunchedEffect(silence, currentDates) {
        if (currentDates != null) silence.refresh()
    }

    val endsAt = silence.manualEndsAt
    LaunchedEffect(schedule, endsAt) {
        if (endsAt <= 0L) return@LaunchedEffect
        delay(endsAt - System.currentTimeMillis())
        schedule.requestRefresh()
    }
    LaunchedEffect(lifecycle, silence) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                delay(1_000L)
                silence.refresh()
            }
        }
    }
    return schedule
}

@Composable
internal fun rememberMainAccess(
    schedule: MainSchedule,
    silence: MainSilenceState,
    configuredMode: AutomaticSilenceMode?,
    placeProvisional: Boolean,
): AppAccessSnapshot? {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var access by remember(context) { mutableStateOf<AppAccessSnapshot?>(null) }
    LaunchedEffect(
        lifecycle, schedule.revision, silence.autoEnabled, silence.autoRequested, configuredMode, placeProvisional,
    ) {
        lifecycle.inspectAccessWhenResumed { access = readAppAccess(context) }
    }
    return access
}
