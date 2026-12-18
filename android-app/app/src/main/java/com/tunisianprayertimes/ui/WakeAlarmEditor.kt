package com.tunisianprayertimes.ui

import android.content.Context
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tunisianprayertimes.OfficialIslamicDates
import com.tunisianprayertimes.Prayer
import com.tunisianprayertimes.PrayerSilenceConfig
import com.tunisianprayertimes.PrayerTimesRepository
import com.tunisianprayertimes.PrayerWakeConfig
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.R
import com.tunisianprayertimes.SilenceScheduler
import com.tunisianprayertimes.SilenceWindowEdit
import com.tunisianprayertimes.WakeAlarmComputer
import com.tunisianprayertimes.formatArabicMinutes
import com.tunisianprayertimes.silence.SilenceEnd
import com.tunisianprayertimes.silence.SilenceRule
import com.tunisianprayertimes.ui.theme.TextMuted
import com.tunisianprayertimes.wake.WakeAlarmScheduler
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private data class WakeSilenceConflictEditorState(
    val draftConfig: PrayerWakeConfig,
    val originalConflict: WakeSilenceConflictSummary,
    val draftSilenceConfig: PrayerSilenceConfig,
    val followsIshaDefault: Boolean,
    val currentConflict: WakeSilenceConflictSummary? = originalConflict,
    val hasEditedSilenceWindow: Boolean = false,
    val editRevision: Int = 0,
)

@Composable
internal fun WakeAlarmEditor(
    activity: AppCompatActivity,
    editor: WakeAlarmsState,
    delegationId: Int,
    scheduleRevision: Int,
    onPlaceRequired: () -> Unit,
) {
    if (editor.quickAddVisible) {
        WakeQuickAddSheet(
            onDismiss = { editor.quickAddVisible = false },
            onPresetSelected = editor::create,
        )
    }

    val alarm = editor.draft ?: return
    val context = LocalContext.current
    val persisted = editor.stored.orEmpty().any { it.id == alarm.id }
    var conflict by remember(editor) { mutableStateOf<WakeSilenceConflictEditorState?>(null) }
    val officialDates by OfficialIslamicDates.updates.collectAsStateWithLifecycle()
    LaunchedEffect(officialDates) {
        conflict?.takeIf { it.hasEditedSilenceWindow }?.let {
            conflict = refreshWakeSilenceConflictEditor(context, it)
        }
    }

    WakeEditorSheet(
        activity = activity,
        onPlaceRequired = { draft ->
            editor.edit(draft)
            onPlaceRequired()
        },
        delegationId = delegationId,
        initialConfig = alarm,
        isNewAlarm = !persisted,
        silenceConfigRevision = scheduleRevision + (conflict?.editRevision ?: 0),
        silenceConflictResolverState = conflict?.let { state ->
            WakeSilenceConflictResolverState(
                conflict = state.currentConflict ?: state.originalConflict,
                resolved = state.hasEditedSilenceWindow && state.currentConflict == null,
            )
        },
        silenceConflictResolverContent = {
            conflict?.let { state ->
                WakeSilenceConflictPrayerEditor(delegationId, state) { config ->
                    conflict = conflict?.withSilenceDraft(context, config)
                }
            }
        },
        onDismissRequest = editor::dismiss,
        onSave = { edited ->
            val edit = conflict?.takeIf { it.hasEditedSilenceWindow && !edited.ringDuringSilenceWindow }
                ?.saveSilenceWindow(context)
            editor.save(edited, edit)
        },
        onEditSilenceWindowRequest = { draft, summary ->
            editor.quickAddVisible = false
            conflict = WakeSilenceConflictEditorState(
                draftConfig = draft,
                originalConflict = summary,
                draftSilenceConfig = summary.effectiveSilence(context),
                followsIshaDefault = summary.usesIshaDefault(context),
            )
        },
        onCancelSilenceWindowEdit = { conflict = null },
        onDelete = if (persisted) { { editor.delete(alarm.id) } } else null,
    )
}

private fun WakeSilenceConflictSummary.usesIshaDefault(context: Context): Boolean =
    silencePrayer == Prayer.ISHA && PrefsManager.getSilenceRule(context, Prayer.ISHA).end == SilenceEnd.Unset

private fun WakeSilenceConflictEditorState.withSilenceDraft(
    context: Context,
    config: PrayerSilenceConfig,
): WakeSilenceConflictEditorState {
    val followsDefault = originalConflict.usesIshaDefault(context) && sameSilenceEnd(
        SilenceRule.of(originalConflict.effectiveSilence(context)).end,
        SilenceRule.of(config).end,
    )
    return refreshWakeSilenceConflictEditor(context, copy(draftSilenceConfig = config, followsIshaDefault = followsDefault))
}

private fun WakeSilenceConflictEditorState.saveSilenceWindow(context: Context): SilenceWindowEdit? {
    val prayer = originalConflict.silencePrayer
    val day = originalConflict.prayerDayAt(context)
    return SilenceWindowEdit.record(context, prayer) {
        persistPrayerSilenceConfig(
            context = context,
            prayer = prayer,
            config = effectiveSilenceDraft(context),
            anchor = timelineAnchorFor(context, prayer, day),
            prayerDay = day,
        )
    }
}

@Composable
private fun WakeSilenceConflictPrayerEditor(
    delegationId: Int,
    editorState: WakeSilenceConflictEditorState,
    onConfigChanged: (PrayerSilenceConfig) -> Unit,
) {
    val context = LocalContext.current
    val targetPrayer = editorState.originalConflict.silencePrayer
    val prayerDay = editorState.originalConflict.prayerDayAt(context)
    val anchors = remember(delegationId, prayerDay, targetPrayer) {
        val anchor = timelineAnchorFor(context, targetPrayer, prayerDay)
        anchor to anchor?.let { nextTimelineAnchor(context, it) }
    }
    val (anchor, nextAnchor) = anchors
    if (anchor == null) {
        Text(
            text = stringResource(R.string.no_prayer_data),
            fontSize = 12.sp,
            color = TextMuted,
            lineHeight = 17.sp,
        )
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        PrayerRow(
            prayer = targetPrayer,
            prayerName = prayerName(context, targetPrayer),
            anchor = anchor,
            nextAnchor = nextAnchor,
            isNextPrayer = false,
            highlighted = false,
            draftSilenceConfig = editorState.effectiveSilenceDraft(context),
            onDraftSilenceConfigChange = onConfigChanged,
            onConfigChanged = {},
            showEnableSwitch = false,
        )
    }
}

private fun WakeSilenceConflictSummary.prayerDayAt(context: Context): LocalDate =
    silencePrayerDay ?: Instant.ofEpochMilli(silenceStartAtMillis)
        .atZone(PrayerTimesRepository.place(context).zone).toLocalDate()

private fun WakeSilenceConflictSummary.effectiveSilence(context: Context) =
    PrefsManager.getEffectiveConfig(context, silencePrayer, prayerDay = prayerDayAt(context))

private fun WakeSilenceConflictEditorState.effectiveSilenceDraft(context: Context): PrayerSilenceConfig {
    if (!followsIshaDefault) return draftSilenceConfig
    val effectiveEnd = originalConflict.effectiveSilence(context)
    return draftSilenceConfig.copy(
        mode = effectiveEnd.mode, afterMinutes = effectiveEnd.afterMinutes, endOffsetMinutes = effectiveEnd.endOffsetMinutes,
        fixedHour = effectiveEnd.fixedHour, fixedMinute = effectiveEnd.fixedMinute,
    )
}

private fun refreshWakeSilenceConflictEditor(
    context: Context,
    editorState: WakeSilenceConflictEditorState,
): WakeSilenceConflictEditorState = editorState.copy(
    currentConflict = findWakeSilenceConflictForGuide(
        context = context,
        config = editorState.draftConfig,
        targetPrayer = editorState.originalConflict.silencePrayer,
        stagedSilenceConfig = editorState.effectiveSilenceDraft(context),
        prayerDay = editorState.originalConflict.prayerDayAt(context),
    ),
    hasEditedSilenceWindow = true,
    editRevision = editorState.editRevision + 1,
)

private fun findWakeSilenceConflictForGuide(
    context: Context,
    config: PrayerWakeConfig,
    targetPrayer: Prayer,
    stagedSilenceConfig: PrayerSilenceConfig?,
    prayerDay: LocalDate,
): WakeSilenceConflictSummary? {
    if (!config.enabled || !PrefsManager.isEnabled(context)) return null

    val now = Calendar.getInstance()
    val prayerDays = WakeAlarmScheduler.loadPrayerDayContexts(context, now)
    // The windows the scheduler arms (6.9), with the editor's draft in place of the target prayer's.
    val planner = SilenceScheduler.plannerWithDraft(context, targetPrayer, stagedSilenceConfig, prayerDay)

    return WakeAlarmComputer.compute(now, config, prayerDays)
        .allTriggers
        .asSequence()
        .mapNotNull { trigger ->
            planner.containing(Instant.ofEpochMilli(trigger.triggerAtMillis))
                .firstOrNull { window -> window.prayer == targetPrayer }
                ?.let { window ->
                    WakeSilenceConflictSummary(
                        detail = context.getString(
                            R.string.wake_editor_warning_silence_overlap,
                            wakeGuideTriggerLabel(context, trigger),
                            formatWakeAlarmDateTime(trigger.triggerAtMillis),
                            prayerName(context, window.prayer),
                            formatWakeAlarmDateTime(window.start.toEpochMilli()),
                            formatWakeAlarmDateTime(window.end.toEpochMilli()),
                        ),
                        silencePrayer = window.prayer,
                        silenceStartAtMillis = window.start.toEpochMilli(),
                        silenceEndAtMillis = window.end.toEpochMilli(),
                        triggerAtMillis = trigger.triggerAtMillis,
                        silencePrayerDay = window.prayerDay,
                    )
                }
        }
        .firstOrNull()
}

private fun wakeGuideTriggerLabel(
    context: Context,
    trigger: WakeAlarmComputer.ScheduledWakeTrigger,
): String = if (trigger.isSubAlarm) {
    context.getString(
        R.string.wake_editor_warning_trigger_subalarm,
        context.getString(
            if (trigger.signedOffsetMinutes < 0) {
                R.string.wake_alarm_offset_before
            } else {
                R.string.wake_alarm_offset_after
            },
            formatArabicMinutes(abs(trigger.signedOffsetMinutes)),
        ),
    )
} else {
    context.getString(R.string.wake_editor_warning_trigger_main)
}

private fun formatWakeAlarmDateTime(timeInMillis: Long): String {
    val formatter = SimpleDateFormat("EEE d MMM - HH:mm", Locale.forLanguageTag("ar-TN-u-nu-latn"))
    return formatter.format(Date(timeInMillis))
}
