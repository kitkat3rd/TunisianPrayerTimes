package com.tunisianprayertimes.ui

import android.content.Context
import android.os.SystemClock
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.tunisianprayertimes.PrayerWakeConfig
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.R
import com.tunisianprayertimes.WakeAlarmComputer
import com.tunisianprayertimes.WakeMainAlarmMode
import com.tunisianprayertimes.hasPendingWakeOccurrenceSkip
import com.tunisianprayertimes.ui.theme.SilenceRed
import com.tunisianprayertimes.ui.theme.TextDark
import com.tunisianprayertimes.wake.AwakeCheckService
import com.tunisianprayertimes.wake.WakeAlarmScheduler
import com.tunisianprayertimes.wake.WakeMotivationCard
import com.tunisianprayertimes.wake.hasFutureWakeTriggers
import java.util.Calendar
import kotlinx.coroutines.delay

@Composable
internal fun WakeAlarmTab(
    activity: AppCompatActivity,
    delegationId: Int,
    exactAlarmsAllowed: Boolean,
    state: WakeAlarmsState,
    onPlaceRequired: () -> Unit,
) {
    val context = LocalContext.current
    val awakeCheckRunning by AwakeCheckService.isRunning.collectAsState()
    val wakeAlarms = state.stored
    var fajrSuggestionDismissed by remember {
        mutableStateOf(PrefsManager.isFajrAlarmSuggestionDismissed(context))
    }
    var fajrSetupOpen by rememberSaveable { mutableStateOf(false) }
    // Moves on the minute, when rings are due, and whenever the state below changes, so countdowns count from
    // the moment shown.
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var alarmPendingDeletion by remember { mutableStateOf<PrayerWakeConfig?>(null) }
    // Every stored alarm, a finished one-off included: its occurrence can still be in progress.
    val storedWakeAlarms = wakeAlarms.orEmpty()
    val canUsePrayerTimes = PrefsManager.canUsePlaceForAutomation(context)
    // An occurrence is in progress from its earliest ring to its latest, so the windows are worked out once a day.
    val todayStartMillis = startOfDayMillis(nowMillis)
    val windowsByAlarm = remember(storedWakeAlarms, delegationId, canUsePrayerTimes, todayStartMillis) {
        storedWakeAlarms.associate { alarm ->
            alarm.id to WakeAlarmScheduler.occurrenceWindows(context, alarm)
        }
    }
    var nextTriggers by remember(storedWakeAlarms, delegationId, canUsePrayerTimes) {
        mutableStateOf(nextWakeAlarmTriggersById(context, delegationId, storedWakeAlarms))
    }
    var runningOccurrences by remember(storedWakeAlarms, windowsByAlarm) {
        mutableStateOf(runningWakeOccurrences(context, storedWakeAlarms, windowsByAlarm))
    }
    // Checked every second: a ring time passing, an alert stopped, or an awake check scheduled, started or
    // confirmed moves the hero and the rows on together. The awake check's start and end re-check at once.
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(storedWakeAlarms, delegationId, windowsByAlarm, awakeCheckRunning, lifecycleOwner) {
        // While the screen shows: back in front, the first pass runs at once.
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val now = System.currentTimeMillis()
                val running = runningWakeOccurrences(context, storedWakeAlarms, windowsByAlarm, now)
                val ringPassed = nextTriggers.values.any { trigger -> trigger != null && trigger.triggerAtMillis <= now }
                if (ringPassed) {
                    nextTriggers = nextWakeAlarmTriggersById(context, delegationId, storedWakeAlarms)
                }
                if (ringPassed || running != runningOccurrences || now / 60_000L != nowMillis / 60_000L) {
                    nowMillis = now
                }
                runningOccurrences = running
                delay(1_000L)
            }
        }
    }
    val displayState = wakeAlarmDisplayState(wakeAlarms, nowMillis, inProgressAlarmIds = runningOccurrences.keys)
    val loadedWakeAlarms = displayState.visibleWakeAlarms
    // The hero and every row read the same state, so they cannot tell different stories.
    val nowByAlarm = loadedWakeAlarms.associate { alarm ->
        val placeReady = canUsePrayerTimes || alarm.mainAlarm.mode != WakeMainAlarmMode.PRAYER_RELATIVE
        val next = nextTriggers[alarm.id].takeIf { placeReady && (exactAlarmsAllowed || !alarm.enabled) }
        alarm.id to wakeAlarmNow(next, runningOccurrences[alarm.id])
    }
    // The hero shows what happens next across the alarms: a ring going or a check asking first, then whatever is
    // late or nearest, whether it belongs to an occurrence in progress or to the next one.
    val heroAlarm = loadedWakeAlarms
        .filter { alarm -> alarm.enabled }
        .mapNotNull { alarm -> nowByAlarm[alarm.id]?.let { alarmNow -> alarm to alarmNow } }
        .minByOrNull { (_, alarmNow) -> alarmNow.focusAtMillis(nowMillis) }
    if (fajrSetupOpen) {
        FajrAlarmSetupSheet(
            delegationId = delegationId,
            nowMillis = nowMillis,
            onAdd = { state.addSuggestedFajr(it, delegationId, onPlaceRequired) },
            onDismiss = { fajrSetupOpen = false },
        )
    }

    alarmPendingDeletion?.let { alarm ->
        WakeAlarmDeleteDialog(
            alarmName = alarm.title.ifBlank { wakeAlarmDisplayName(alarm) },
            hasExtraAlerts = alarm.subAlarms.isNotEmpty(),
            onDismiss = { alarmPendingDeletion = null },
            onConfirm = {
                alarmPendingDeletion = null
                state.delete(alarm.id)
            },
        )
    }

    // Each item above the list carries its own 12dp gap below it, so an item that animates away
    // takes its gap with it instead of leaving a spacedBy gap that snaps shut after the exit.
    Column(
        modifier = Modifier
            .fillMaxWidth(),
    ) {
        val pendingAlarms = loadedWakeAlarms.filter { it.hasFutureWakeTriggers(nowMillis) }
        if (!canUsePrayerTimes && pendingAlarms.any { it.mainAlarm.mode == WakeMainAlarmMode.PRAYER_RELATIVE }) {
            OutlinedButton(onClick = onPlaceRequired, modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                Text(stringResource(R.string.wake_access_confirm_place))
            }
        }
        val eligibleAlarms = pendingAlarms.filter { canUsePrayerTimes || it.mainAlarm.mode != WakeMainAlarmMode.PRAYER_RELATIVE }
        if (eligibleAlarms.isNotEmpty()) {
            WakeAlarmAccessNotice(activity, saved = true, modifier = Modifier.padding(bottom = 12.dp),
                awakeCheckEnabled = eligibleAlarms.any { it.playback.awakeCheckEnabled })
        }
        if (heroAlarm != null) {
            val (alarm, alarmNow) = heroAlarm
            Box(modifier = Modifier.padding(bottom = 12.dp)) {
                WakeNextAlarmPanel(
                    wakeConfig = alarm,
                    alarmNow = alarmNow,
                    nowMillis = nowMillis,
                )
            }
        } else if (loadedWakeAlarms.isNotEmpty() && loadedWakeAlarms.none { alarm -> alarm.enabled }) {
            // The hero stays when every alarm is off, and says so rather than showing an alarm that won't ring.
            Box(modifier = Modifier.padding(bottom = 12.dp)) {
                WakeNoEnabledAlarmPanel()
            }
        }

        AnimatedVisibility(
            visible = awakeCheckRunning,
            enter = expandVertically(),
            exit = shrinkVertically()
        ) {
            Box(modifier = Modifier.padding(bottom = 12.dp)) {
                AwakeCheckBanner(onConfirm = { AwakeCheckService.confirmAwake(context) })
            }
        }

        // Waits for the stored alarms, so it never flashes before a Fajr alarm loads.
        val offerFajrAlarm = !fajrSuggestionDismissed && wakeAlarms?.hasFajrWakeAlarm() == false
        // A new user meets the offer inside the start card; anyone with alarms gets the small row.
        AnimatedVisibility(
            visible = offerFajrAlarm && !displayState.showEmptyState,
            enter = EnterTransition.None,
            // Fade first, then close the space in a fixed short time from the bottom, so the card is
            // gone before its rounded edge is clipped and there is no long spring tail.
            exit = fadeOut(tween(durationMillis = 120)) + shrinkVertically(
                animationSpec = tween(durationMillis = 220, delayMillis = 60, easing = FastOutSlowInEasing),
                shrinkTowards = Alignment.Top,
            ),
        ) {
            FajrAlarmSuggestionRow(
                modifier = Modifier.padding(bottom = 12.dp),
                onOpen = { fajrSetupOpen = true },
                onClose = {
                    PrefsManager.setFajrAlarmSuggestionDismissed(context)
                    fajrSuggestionDismissed = true
                },
            )
        }

        if (displayState.showEmptyState) {
            WakeAlarmEmptyState(
                onPresetSelected = state::create,
                onFajrSetup = if (offerFajrAlarm) {
                    { fajrSetupOpen = true }
                } else {
                    null
                },
            )
        }

        if (loadedWakeAlarms.isNotEmpty()) {
            WakeAlarmListPanel(
                wakeAlarms = loadedWakeAlarms,
                nowByAlarm = nowByAlarm,
                nowMillis = nowMillis,
                onEditAlarm = state::edit,
                onEnabledChange = { alarm, enabled -> state.setEnabled(alarm, enabled, onPlaceRequired) },
                onDeleteRequest = { alarm -> alarmPendingDeletion = alarm },
                onSkipNext = state::skipNext,
                onStop = state::stop,
            )
            // Room for the floating + at the end of the list, so the last alarm's buttons can scroll clear of it.
            Spacer(
                modifier = Modifier.height(
                    WakeAlarmAddButtonSpace + WakeAlarmAddButtonSize,
                ),
            )
        }
    }
}

@Composable
private fun AwakeCheckBanner(onConfirm: () -> Unit) {
    val motivation by AwakeCheckService.motivation.collectAsState()
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF3E0)),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_tab_alarms),
                contentDescription = null,
                tint = Color(0xFFE65100),
                modifier = Modifier.size(32.dp),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.awake_check_confirm_prompt),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFE65100),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onConfirm,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AppAccent)
            ) {
                Text(
                    text = stringResource(R.string.awake_check_confirm),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }
            motivation?.let { message ->
                Spacer(Modifier.height(12.dp))
                key(message.reviewId) {
                    WakeMotivationCard(message, Modifier.fillMaxWidth().heightIn(max = 240.dp), compact = true)
                }
            }
        }
    }
}

// A second tap on the skip/stop button, meant for the action it just had, must not trigger the one it turns into.
private const val WAKE_ACTION_DEBOUNCE_MILLIS = 1_200L

/** The ring each alarm would sound next by the clock, an alarm that is off included so its row can still show it. */
private fun nextWakeAlarmTriggersById(
    context: Context,
    delegationId: Int,
    wakeAlarms: List<PrayerWakeConfig>,
): Map<String, WakeAlarmComputer.ScheduledWakeTrigger?> =
    wakeAlarms.associate { alarm ->
        alarm.id to nextWakeAlarmTrigger(context, delegationId, alarm.copy(enabled = true))
    }

private fun runningWakeOccurrences(
    context: Context,
    wakeAlarms: List<PrayerWakeConfig>,
    windowsByAlarm: Map<String, List<WakeAlarmScheduler.OccurrenceWindow>>,
    nowMillis: Long = System.currentTimeMillis(),
): Map<String, WakeAlarmScheduler.RunningOccurrence> =
    wakeAlarms
        .filter { alarm -> alarm.enabled }
        .mapNotNull { alarm ->
            WakeAlarmScheduler.runningOccurrence(context, alarm, windowsByAlarm[alarm.id].orEmpty(), nowMillis)
                ?.let { running -> alarm.id to running }
        }
        .toMap()

@Composable
private fun WakeAlarmListPanel(
    wakeAlarms: List<PrayerWakeConfig>,
    nowByAlarm: Map<String, WakeAlarmNow?>,
    nowMillis: Long,
    onEditAlarm: (PrayerWakeConfig) -> Unit,
    onEnabledChange: (PrayerWakeConfig, Boolean) -> Unit,
    onDeleteRequest: (PrayerWakeConfig) -> Unit,
    onSkipNext: (PrayerWakeConfig) -> Unit,
    onStop: (PrayerWakeConfig) -> Unit,
) {
    val context = LocalContext.current
    var lastActionAtMillis by remember { mutableLongStateOf(0L) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(TestTags.WAKE_ALARM_LIST),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // By what comes next, like the hero, so the list reads in time order and an alarm in progress stays first;
        // alarms that are off go last.
        val sortedAlarms = wakeAlarms.sortedWith(
            compareBy<PrayerWakeConfig>(
                { alarm -> !alarm.enabled },
                { alarm -> nowByAlarm[alarm.id]?.focusAtMillis(nowMillis) ?: Long.MAX_VALUE },
            ),
        )
        // A named alarm («منبه السحور») keeps its name; the user's own are numbered among themselves.
        val unnamedNumbers = sortedAlarms.filter { it.title.isBlank() }.withIndex().associate { it.value.id to it.index + 1 }
        sortedAlarms.forEach { wakeAlarm ->
            val alarmNow = nowByAlarm[wakeAlarm.id]
            val isRunning = alarmNow?.inProgress == true
            WakeAlarmRow(
                alarmName = wakeAlarm.title.ifBlank {
                    context.getString(R.string.wake_alarm_row_title, unnamedNumbers[wakeAlarm.id] ?: 1)
                },
                wakeConfig = wakeAlarm,
                alarmNow = alarmNow,
                nowMillis = nowMillis,
                onClick = { onEditAlarm(wakeAlarm) },
                onEnabledChange = { enabled -> onEnabledChange(wakeAlarm, enabled) },
                onDeleteRequest = { onDeleteRequest(wakeAlarm) },
                onSkipNext = {
                    val tappedAtMillis = SystemClock.elapsedRealtime()
                    if (tappedAtMillis - lastActionAtMillis >= WAKE_ACTION_DEBOUNCE_MILLIS) {
                        lastActionAtMillis = tappedAtMillis
                        // The label decides: a pending skip is undone, a running alarm is stopped, else the next one is skipped.
                        if (isRunning && !wakeAlarm.hasPendingWakeOccurrenceSkip(nowMillis)) {
                            onStop(wakeAlarm)
                        } else {
                            onSkipNext(wakeAlarm)
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun WakeAlarmDeleteDialog(
    alarmName: String,
    hasExtraAlerts: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(16.dp),
        containerColor = Color.White,
        title = {
            Text(
                text = stringResource(R.string.wake_alarm_delete_title, alarmName),
                color = AppStrongAccent,
                fontWeight = FontWeight.Bold,
            )
        },
        text = if (hasExtraAlerts) {
            { Text(text = stringResource(R.string.wake_alarm_delete_message), color = TextDark) }
        } else null,
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.wake_alarm_delete_keep))
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = SilenceRed),
                shape = RoundedCornerShape(10.dp),
            ) {
                Text(text = stringResource(R.string.wake_alarm_delete_confirm))
            }
        },
    )
}

internal fun nextWakeAlarmTrigger(
    context: Context,
    delegationId: Int,
    config: PrayerWakeConfig,
): WakeAlarmComputer.ScheduledWakeTrigger? {
    if (!config.enabled) return null
    val now = Calendar.getInstance()
    val prayerDays = WakeAlarmScheduler.loadPrayerDayContexts(context, now)
    return WakeAlarmComputer.compute(now, config, prayerDays).allTriggers.firstOrNull()
}
