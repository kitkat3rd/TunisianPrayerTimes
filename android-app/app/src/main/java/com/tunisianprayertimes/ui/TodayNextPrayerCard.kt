package com.tunisianprayertimes.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.tunisianprayertimes.ManualSilenceMode
import com.tunisianprayertimes.OfficialIslamicDates
import com.tunisianprayertimes.Prayer
import com.tunisianprayertimes.PrayerTimesRepository
import com.tunisianprayertimes.ScheduleRefreshCoordinator
import com.tunisianprayertimes.SilenceScheduler
import com.tunisianprayertimes.mosque.AdaptiveMosqueMonitor
import com.tunisianprayertimes.mosque.MosqueSettingsActivity
import com.tunisianprayertimes.mosque.presence.AutomaticSilenceMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Its scheduled instant can fall on a different civil date from the prayer day that owns it. */
internal data class NextPrayerCountdownInfo(
    val prayer: Prayer,
    val at: Instant,
    val prayerDay: LocalDate,
    val placeZone: ZoneId,
) {
    val triggerAtMillis: Long get() = at.toEpochMilli()
    fun prayerOn(date: LocalDate): Prayer? = prayer.takeIf { prayerDay == date }
}

@Composable
internal fun TodayNextPrayerCard(
    delegationId: Int,
    browsingAnotherDate: Boolean,
    scheduleRevision: Int,
    silence: MainSilenceState,
    manualTargetPrayer: Prayer,
    hasDnd: Boolean,
    configuredMode: AutomaticSilenceMode?,
    setupIssues: List<Int>?,
    onPlaceRequired: () -> Unit,
) {
    val doNotDisturbActive = silence.dndActive
    val isPhoneSilenced = silence.phoneSilenced || doNotDisturbActive
    val autoSilenceActive = silence.autoActive
    val manualSilenceActive = silence.manualActive
    val manualSilenceMode = silence.draft.mode
    val manualSilenceEndsAtMillis = silence.manualEndsAt
    val wakeSilenceUntilAlarmActive = silence.wakeSilenceActive
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var currentTimeMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val timesKey = remember(delegationId) { PrayerTimesRepository.timesKey(context) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                currentTimeMillis = System.currentTimeMillis()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val officialDateRecords by OfficialIslamicDates.updates.collectAsStateWithLifecycle()
    val countdown = remember(timesKey, currentTimeMillis, scheduleRevision, officialDateRecords) {
        runCatching { resolveNextPrayerCountdown(context, currentTimeMillis) }.getOrNull()
    }
    val combined = configuredMode == AutomaticSilenceMode.TIME_AND_MOSQUE
    val showAutomaticReason = isPhoneSilenced && autoSilenceActive && !manualSilenceActive
    val scheduledSilence = if (showAutomaticReason && !combined) {
        val minute = currentTimeMillis / 60_000L
        key(timesKey, scheduleRevision) {
            produceState<PhoneSilenceReason?>(null, minute) {
                value = withContext(Dispatchers.IO) {
                    val now = Instant.ofEpochMilli(currentTimeMillis)
                    currentScheduledSilence(SilenceScheduler.undismissedWindows(context, now), now)
                }
            }
        }.value
    } else null
    val mosqueContinuationEnd = if (showAutomaticReason && combined) {
        produceState<Long?>(null, context, currentTimeMillis) {
            value = withContext(ScheduleRefreshCoordinator.scheduling) {
                AdaptiveMosqueMonitor.periods(context).continuationEnd
            }
        }.value
    } else null
    val silenceReason = remember(
        isPhoneSilenced,
        doNotDisturbActive,
        autoSilenceActive,
        manualSilenceActive,
        manualSilenceMode,
        manualTargetPrayer,
        manualSilenceEndsAtMillis,
        wakeSilenceUntilAlarmActive,
        currentTimeMillis,
        configuredMode,
        mosqueContinuationEnd,
        scheduledSilence,
    ) {
        scheduledSilence ?: resolvePhoneSilenceReason(
            isPhoneSilenced = isPhoneSilenced,
            autoSilenceActive = autoSilenceActive,
            activeAutoSilencePrayer = null,
            manualSilenceActive = manualSilenceActive,
            manualSilenceMode = manualSilenceMode,
            manualTargetPrayer = manualTargetPrayer,
            manualSilenceEndsAtMillis = manualSilenceEndsAtMillis,
            wakeSilenceUntilAlarmActive = wakeSilenceUntilAlarmActive,
            currentTimeMillis = currentTimeMillis,
            combinedMode = combined,
            mosqueContinuationEnd = mosqueContinuationEnd,
            doNotDisturbActive = doNotDisturbActive,
        )
    }

    LaunchedEffect(countdown?.triggerAtMillis, lifecycleOwner) {
        // While the screen shows; back in front, the countdown is brought up to date before the first wait.
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            currentTimeMillis = System.currentTimeMillis()
            while (true) {
                val now = System.currentTimeMillis()
                delay(nextCountdownRefreshDelayMillis(countdown?.triggerAtMillis, now))
                currentTimeMillis = System.currentTimeMillis()
            }
        }
    }

    NextPrayerHeroCard(
        countdown = countdown,
        browsingAnotherDate = browsingAnotherDate,
        currentTimeMillis = currentTimeMillis,
        isPhoneSilenced = isPhoneSilenced,
        hasDnd = hasDnd,
        silenceReason = silenceReason,
        autoSilenceEnabled = silence.autoRequested,
        configuredMode = configuredMode,
        setupIssues = setupIssues,
        onRepairSilence = {
            if (!silence.autoEnabled) onPlaceRequired()
            else context.startActivity(MosqueSettingsActivity.setupIntent(context))
        },
        silenceActionPending = silence.actionPending,
        silenceActive = (manualSilenceActive || autoSilenceActive) && hasDnd,
        scheduleRevision = scheduleRevision,
        onManualSilenceClick = { silence.toggleManual(ManualSilenceMode.UNTIL_STOPPED, onPlaceRequired) },
    )
}

/**
 * The next prayer by instant over prayer days D − 1..D + 1 (6.6, 6.9): at 00:30 yesterday's 01:07 Isha is
 * still next. Jumu'a and Tunisian Eid prayers use the same times as the timetable rows.
 */
internal fun resolveNextPrayerCountdown(
    context: Context,
    nowMillis: Long,
): NextPrayerCountdownInfo? {
    val place = PrayerTimesRepository.place(context)
    val now = Instant.ofEpochMilli(nowMillis)
    val next = PrayerTimesRepository.nextTimetablePrayer(context, now, place) ?: return null
    return NextPrayerCountdownInfo(
        prayer = next.prayer,
        at = next.at,
        prayerDay = next.prayerDay,
        placeZone = place.zone,
    )
}

private fun nextCountdownRefreshDelayMillis(targetAtMillis: Long?, currentTimeMillis: Long): Long {
    val remainingMillis = targetAtMillis?.let { target -> target - currentTimeMillis }
    val nextTickMillis = if (remainingMillis != null && remainingMillis in 1L..60_000L) {
        ((currentTimeMillis / 1_000L) + 1L) * 1_000L
    } else {
        ((currentTimeMillis / 60_000L) + 1L) * 60_000L
    }
    return (nextTickMillis - currentTimeMillis).coerceAtLeast(1L)
}
