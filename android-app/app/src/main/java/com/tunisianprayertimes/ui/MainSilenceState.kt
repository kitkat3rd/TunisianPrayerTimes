package com.tunisianprayertimes.ui

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.tunisianprayertimes.ManualSilenceMode
import com.tunisianprayertimes.ManualSilenceScheduler
import com.tunisianprayertimes.Prayer
import com.tunisianprayertimes.PrayerTimesRepository
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.R
import com.tunisianprayertimes.ScheduleRefreshCoordinator
import com.tunisianprayertimes.SilenceModeController
import com.tunisianprayertimes.SilenceScheduler
import com.tunisianprayertimes.SilenceStatus
import com.tunisianprayertimes.WAKE_SUPPORTED_PRAYERS
import com.tunisianprayertimes.mosque.MosqueReadiness
import com.tunisianprayertimes.mosque.MosqueSettingsActivity
import com.tunisianprayertimes.mosque.MosqueSilenceMonitor
import com.tunisianprayertimes.mosque.MosqueSilenceSettings
import com.tunisianprayertimes.mosque.presence.AutomaticSilenceMode
import com.tunisianprayertimes.wake.WakeAlarmScheduler
import java.io.Serializable
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal enum class ManualSilenceIssue { Dnd, Rule }

/** Keep partially typed durations across recreation. Preferences hold the last valid selection. */
internal data class ManualSilenceDraft(
    val mode: ManualSilenceMode,
    val target: Prayer,
    val hours: String,
    val minutes: String,
) : Serializable {
    val totalMinutes: Int get() = (hours.toIntOrNull() ?: 0) * 60 + (minutes.toIntOrNull() ?: 0)

    fun withDuration(total: Int) = copy(hours = (total / 60).toString(), minutes = (total % 60).toString())
}

private fun savedDraft(context: Context, suggestNext: Boolean = false): ManualSilenceDraft {
    val mode = PrefsManager.getManualSilenceMode(context)
    val upcoming = if (suggestNext && mode != ManualSilenceMode.UNTIL_PRAYER) upcomingManualPrayer(context) else null
    val duration = PrefsManager.getManualSilenceDurationMinutes(context)
    return ManualSilenceDraft(
        mode = mode,
        target = upcoming ?: PrefsManager.getManualSilenceTargetPrayer(context),
        hours = (duration / 60).toString(),
        minutes = (duration % 60).toString(),
    )
}

@Composable
internal fun rememberMainSilenceState(): MainSilenceState {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    val enabled = rememberSaveable { mutableStateOf(PrefsManager.isEnabled(context)) }
    val draft = rememberSaveable { mutableStateOf(savedDraft(context, suggestNext = true)) }
    val optionsOpen = rememberSaveable { mutableStateOf(false) }
    val issue = rememberSaveable { mutableStateOf<ManualSilenceIssue?>(null) }
    return remember(context, lifecycle, scope) {
        MainSilenceState(context, lifecycle, scope, enabled, draft, optionsOpen, issue)
    }
}

/** Shared by the prayer hero, manual options and settings for the lifetime of the main tabs. */
@Stable
internal class MainSilenceState(
    private val context: Context,
    private val lifecycle: Lifecycle,
    private val scope: CoroutineScope,
    enabled: MutableState<Boolean>,
    draftState: MutableState<ManualSilenceDraft>,
    optionsOpen: MutableState<Boolean>,
    issue: MutableState<ManualSilenceIssue?>,
) {
    private val notificationManager = context.getSystemService(NotificationManager::class.java)
    private var checkingSilenceOptIn = false
    var autoEnabled by enabled
        private set
    var autoRequested by mutableStateOf(PrefsManager.isAutomaticSilenceRequested(context))
        private set
    var autoActive by mutableStateOf(PrefsManager.isAutoSilenceActive(context))
        private set
    var manualActive by mutableStateOf(PrefsManager.isManualSilenceActive(context))
        private set
    var phoneSilenced by mutableStateOf(SilenceStatus.isPhoneSilenced(context))
        private set
    var dndActive by mutableStateOf(SilenceStatus.isDoNotDisturbActive(context))
        private set
    var wakeSilenceActive by mutableStateOf(WakeAlarmScheduler.isSilenceUntilAlarmActive(context))
        private set
    var manualEndsAt by mutableLongStateOf(PrefsManager.getManualSilenceEndsAtMillis(context))
        private set
    var actionPending by mutableStateOf(false)
        private set
    var draft by draftState
        private set
    var manualOptionsOpen by optionsOpen
    var manualIssue by issue

    fun refresh() {
        autoEnabled = PrefsManager.isEnabled(context)
        autoRequested = PrefsManager.isAutomaticSilenceRequested(context)
        autoActive = PrefsManager.isAutoSilenceActive(context)
        manualActive = PrefsManager.isManualSilenceActive(context)
        if (!manualOptionsOpen || manualActive) draft = savedDraft(context)
        phoneSilenced = SilenceStatus.isPhoneSilenced(context)
        dndActive = SilenceStatus.isDoNotDisturbActive(context)
        wakeSilenceActive = WakeAlarmScheduler.isSilenceUntilAlarmActive(context)
        manualEndsAt = PrefsManager.getManualSilenceEndsAtMillis(context)
    }

    fun selectMode(mode: ManualSilenceMode) {
        draft = draft.copy(mode = mode)
        PrefsManager.setManualSilenceMode(context, mode)
        if (mode == ManualSilenceMode.UNTIL_PRAYER) selectTarget(upcomingManualPrayer(context) ?: draft.target)
    }

    fun selectTarget(prayer: Prayer) {
        draft = draft.copy(target = prayer)
        PrefsManager.setManualSilenceTargetPrayer(context, prayer)
    }

    fun editDuration(hours: String = draft.hours, minutes: String = draft.minutes) {
        draft = draft.copy(hours = hours, minutes = minutes)
        if (draft.totalMinutes > 0) PrefsManager.setManualSilenceDurationMinutes(context, draft.totalMinutes)
    }

    fun selectDuration(total: Int) {
        draft = draft.withDuration(total)
        PrefsManager.setManualSilenceDurationMinutes(context, total)
    }

    fun dismissOptions() {
        draft = draft.withDuration(PrefsManager.getManualSilenceDurationMinutes(context))
        manualOptionsOpen = false
    }

    fun toggleManual(mode: ManualSilenceMode, onPlaceRequired: () -> Unit) {
        val stopping = manualActive || autoActive
        if (!stopping && mode == ManualSilenceMode.UNTIL_PRAYER && !PrefsManager.hasConfirmedPlace(context)) {
            onPlaceRequired()
            return
        }
        if (!notificationManager.isNotificationPolicyAccessGranted) {
            manualIssue = ManualSilenceIssue.Dnd
            return
        }
        if (actionPending) return
        if (stopping) {
            runManualAction {
                val restored = withContext(NonCancellable + ScheduleRefreshCoordinator.scheduling) {
                    releaseSilence(context)
                }
                if (!restored) return@runManualAction null
                context.getString(
                    if (MosqueSilenceSettings.usesOwnedRules(context)) R.string.mosque_request_released
                    else R.string.toast_normal_restored,
                )
            }
        } else {
            startManual(mode)
        }
    }

    private fun startManual(mode: ManualSilenceMode) {
        val total = draft.totalMinutes
        if (mode == ManualSilenceMode.DURATION && total <= 0) {
            Toast.makeText(context, R.string.error_manual_duration_required, Toast.LENGTH_SHORT).show()
            return
        }
        val occurrence = if (mode == ManualSilenceMode.UNTIL_PRAYER) {
            nextManualSilenceOccurrence(context, draft.target)
        } else null
        if (mode == ManualSilenceMode.UNTIL_PRAYER && occurrence == null) {
            Toast.makeText(context, R.string.error_manual_prayer_time_unavailable, Toast.LENGTH_SHORT).show()
            return
        }
        runManualAction {
            val endsAt = withContext(NonCancellable + ScheduleRefreshCoordinator.scheduling) {
                ManualSilenceScheduler.start(context, mode, total, occurrence)
            } ?: return@runManualAction null
            val inexact = endsAt > 0L && !ManualSilenceScheduler.canScheduleExact(context)
            when (mode) {
                ManualSilenceMode.DURATION ->
                    if (inexact) context.getString(R.string.manual_inexact_started)
                    else context.getString(R.string.toast_silent_enabled_timed, formatDurationText(total))
                ManualSilenceMode.UNTIL_PRAYER -> context.getString(
                    if (inexact) R.string.manual_approximate_prayer else R.string.toast_silent_enabled_until_prayer,
                    prayerName(context, requireNotNull(occurrence).prayer),
                )
                ManualSilenceMode.UNTIL_STOPPED -> context.getString(R.string.toast_silent_enabled)
            }
        }
    }

    // Both entry points share this guard. A null result means Android rejected the action.
    private fun runManualAction(action: suspend () -> String?) {
        actionPending = true
        scope.launch {
            try {
                val message = action()
                refresh()
                if (message != null) {
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                } else {
                    manualIssue = if (notificationManager.isNotificationPolicyAccessGranted) {
                        ManualSilenceIssue.Rule
                    } else ManualSilenceIssue.Dnd
                }
            } finally {
                actionPending = false
            }
        }
    }

    fun changeAutoSilence(enabled: Boolean, onPlaceRequired: () -> Unit) {
        if (checkingSilenceOptIn || PrefsManager.isAutomaticSilenceRequested(context) == enabled) return
        if (enabled && !PrefsManager.hasConfirmedPlace(context)) {
            onPlaceRequired()
            return
        }
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            if (enabled) {
                val mode = MosqueSilenceSettings.mode(context)
                if (mode == null) {
                    context.startActivity(Intent(context, MosqueSettingsActivity::class.java))
                    return@launch
                }
                checkingSilenceOptIn = true
                val ready = try {
                    withContext(Dispatchers.IO) { MosqueReadiness.forMode(context, mode).isEmpty() }
                } finally {
                    checkingSilenceOptIn = false
                }
                if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return@launch
                if (!ready) {
                    context.startActivity(MosqueSettingsActivity.enableIntent(context, mode))
                    return@launch
                }
                if (!PrefsManager.activateConfiguredSilence(context, mode, firstRun = false)) return@launch
                if (mode == AutomaticSilenceMode.TIME_AND_MOSQUE) MosqueSilenceMonitor.reconcile(context, canStart = true)
            } else {
                PrefsManager.setEnabled(context, false)
            }
            autoEnabled = enabled
            autoRequested = enabled
            Toast.makeText(context, if (enabled) R.string.toast_auto_enabled else R.string.toast_auto_disabled, Toast.LENGTH_SHORT).show()
            withContext(NonCancellable + ScheduleRefreshCoordinator.scheduling) {
                ScheduleRefreshCoordinator.syncSilence(context)
            }
            refresh()
        }
    }
}

// Check the stored flags on the scheduler thread. A timer may already have released the ringer.
private fun releaseSilence(context: Context): Boolean = when {
    PrefsManager.isManualSilenceActive(context) ->
        if (MosqueSilenceSettings.usesOwnedRules(context)) SilenceModeController.setManualNormal(context)
        else SilenceModeController.endManualSilenceIfActive(context)
    PrefsManager.isAutoSilenceActive(context) -> synchronized(SilenceScheduler) {
        val prayer = SilenceScheduler.currentSilenceWindowPrayer(context)
        SilenceModeController.disableAutoSilence(context).also { released ->
            if (released) SilenceScheduler.dismissCurrentWindows(context, prayer)
        }
    }
    else -> false
}

private fun upcomingManualPrayer(context: Context): Prayer? =
    PrayerTimesRepository.upcomingPrayers(context, Instant.now())
        .firstOrNull()?.prayer?.let { if (it == Prayer.JOMOAA) Prayer.DHUHR else it }

/** The next adhan of [prayer] after now (6.9), Jumu'a standing for Dhuhr on a Friday. */
internal fun nextManualSilenceOccurrence(
    context: Context,
    prayer: Prayer,
    nowMillis: Long = System.currentTimeMillis()
): PrayerTimesRepository.PrayerOccurrence? {
    if (prayer !in WAKE_SUPPORTED_PRAYERS) return null
    return PrayerTimesRepository.upcomingPrayers(context, Instant.ofEpochMilli(nowMillis))
        .firstOrNull { (if (it.prayer == Prayer.JOMOAA) Prayer.DHUHR else it.prayer) == prayer }
}
