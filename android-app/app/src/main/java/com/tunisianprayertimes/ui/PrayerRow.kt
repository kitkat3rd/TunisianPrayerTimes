package com.tunisianprayertimes.ui

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tunisianprayertimes.OfficialIslamicDates
import com.tunisianprayertimes.Prayer
import com.tunisianprayertimes.PrayerSilenceConfig
import com.tunisianprayertimes.PrayerTimesRepository
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.R
import com.tunisianprayertimes.SilenceMode
import com.tunisianprayertimes.SilenceWindowEdit
import com.tunisianprayertimes.place.PrayerPlace
import com.tunisianprayertimes.silence.SilenceEnd
import com.tunisianprayertimes.silence.SilenceEndpoints
import com.tunisianprayertimes.silence.SilenceFit
import com.tunisianprayertimes.silence.SilenceRule
import com.tunisianprayertimes.silence.SilenceStart
import com.tunisianprayertimes.ui.theme.GoldLight
import com.tunisianprayertimes.ui.theme.SilenceRed
import com.tunisianprayertimes.ui.theme.TextMuted
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class PrayerSilenceUndo(
    val previous: PrayerSilenceConfig,
    val applied: PrayerSilenceConfig,
    val savedBefore: SavedPrayerSilence?,
    val savedAfter: SavedPrayerSilence?,
)

@Composable
internal fun PrayerRow(
    prayer: Prayer,
    prayerName: String,
    modifier: Modifier = Modifier,
    anchor: PrayerTimelineAnchor?,
    nextAnchor: PrayerTimelineAnchor?,
    isNextPrayer: Boolean,
    highlighted: Boolean = false,
    draftSilenceConfig: PrayerSilenceConfig? = null,
    onDraftSilenceConfigChange: ((PrayerSilenceConfig) -> Unit)? = null,
    onConfigChanged: (SilenceWindowEdit?) -> Unit,
    onPrayerTimeClick: (() -> Unit)? = null,
    timelineScale: PrayerTimelineScale? = null,
    showEnableSwitch: Boolean = true,
) {
    val context = LocalContext.current
    val usesDraft = draftSilenceConfig != null && onDraftSilenceConfigChange != null
    val place = PrayerTimesRepository.place(context)
    val prayerDay = anchor?.prayerDay ?: LocalDate.now(place.zone)
    val announcements by OfficialIslamicDates.updates.collectAsStateWithLifecycle()
    fun effective() = PrefsManager.getEffectiveConfig(context, prayer, place, prayerDay)
    var savedConfig by remember(context, prayer, place, prayerDay, announcements) { mutableStateOf(effective()) }
    val config = if (usesDraft) requireNotNull(draftSilenceConfig) else savedConfig
    var prayerEnabled by remember(context, prayer) {
        mutableStateOf(PrefsManager.isPrayerSilenceEnabled(context, prayer))
    }
    var editorEndpoint by rememberSaveable(prayer) { mutableStateOf<SilenceEndpoint?>(null) }
    var placeRequired by rememberSaveable(prayer) { mutableStateOf(false) }
    if (placeRequired) PrayerPlaceRequiredDialog { placeRequired = false }
    var previewWindow by remember(prayer) { mutableStateOf<PrayerTimelineWindow?>(null) }
    var undo by remember(prayer, prayerDay, place, usesDraft) { mutableStateOf<PrayerSilenceUndo?>(null) }
    // The overlap warning below uses the next prayer's saved window, which can change from that prayer's row.
    val nextPrayer = nextAnchor?.prayer
    fun effectiveNext() = nextAnchor?.let { PrefsManager.getEffectiveConfig(context, it.prayer, place, it.prayerDay) }
    var nextPrayerConfig by remember(context, nextAnchor, place, announcements) { mutableStateOf(effectiveNext()) }

    DisposableEffect(context, prayer, usesDraft, place, prayerDay, announcements) {
        val stopObservingConfig = if (usesDraft) {
            ({})
        } else {
            PrefsManager.observeConfigChanges(context, prayer) {
                savedConfig = effective()
            }
        }
        val stopObservingEnabled = if (usesDraft) {
            ({})
        } else {
            PrefsManager.observePrayerEnabledChanges(context, prayer) {
                prayerEnabled = PrefsManager.isPrayerSilenceEnabled(context, prayer)
            }
        }
        onDispose {
            stopObservingConfig()
            stopObservingEnabled()
        }
    }
    DisposableEffect(context, nextAnchor, place, announcements) {
        val stopObservingNextConfig = if (nextPrayer == null) {
            ({})
        } else {
            PrefsManager.observeConfigChanges(context, nextPrayer) {
                nextPrayerConfig = effectiveNext()
            }
        }
        onDispose { stopObservingNextConfig() }
    }
    LaunchedEffect(config) {
        previewWindow = null
        if (undo?.applied != config) undo = null
    }
    LaunchedEffect(undo) {
        if (undo != null) {
            delay(6_000L)
            undo = null
        }
    }

    fun applyConfig(updated: PrayerSilenceConfig): Boolean {
        val windowEdit = if (usesDraft) {
            onDraftSilenceConfigChange?.invoke(updated)
            null
        } else {
            val edit = SilenceWindowEdit.record(context, prayer) {
                persistPrayerSilenceConfig(context, prayer, updated, anchor)
            }
            val persisted = effective()
            savedConfig = persisted
            // Compared by the window armed: an endpoint left at its default is stored as unset (6.9).
            val matches = anchor?.let { resolvePrayerTimelineWindow(it, persisted) == resolvePrayerTimelineWindow(it, updated) }
                ?: (persisted == updated)
            if (!matches) {
                undo = null
                Toast.makeText(
                    context,
                    context.getString(R.string.prayer_silence_save_failed),
                    Toast.LENGTH_LONG,
                ).show()
                onConfigChanged(null)
                return false
            }
            edit
        }
        onConfigChanged(windowEdit)
        return true
    }

    fun commitConfig(updated: PrayerSilenceConfig): Boolean {
        val previous = if (usesDraft) config else effective()
        if (updated == previous) return true
        val before = if (usesDraft) null else SavedPrayerSilence.capture(context, prayer)
        if (!applyConfig(updated)) return false
        undo = PrayerSilenceUndo(
            previous, if (usesDraft) updated else effective(), before,
            if (usesDraft) null else SavedPrayerSilence.capture(context, prayer),
        )
        return true
    }

    // D16's year run (6.9): a window with a clock endpoint is checked over the coming year before it is saved.
    var pendingYearFit by remember(prayer) { mutableStateOf<Pair<PrayerSilenceConfig, SilenceFit>?>(null) }
    val rowScope = rememberCoroutineScope()
    fun commitChecked(updated: PrayerSilenceConfig) {
        val checkedAnchor = anchor
        val hasClock = updated.startRuleMode() == EndpointRuleMode.FIXED_TIME || updated.endRuleMode() == EndpointRuleMode.FIXED_TIME
        if (usesDraft || checkedAnchor == null || !hasClock) {
            commitConfig(updated)
            return
        }
        rowScope.launch {
            val fit = withContext(Dispatchers.Default) { silenceYearFit(context, checkedAnchor, updated) }
            if (fit.fitsAllYear) commitConfig(updated) else pendingYearFit = updated to fit
        }
    }

    val savedEnds = remember(anchor, config) { anchor?.let { silenceEndsAt(it, config) } }
    val savedWindow = if (anchor != null && savedEnds != null)
        PrayerTimelineWindow(anchor.axisOf(savedEnds.start), anchor.axisOf(savedEnds.end)) else null
    val window = previewWindow ?: savedWindow
    val scale = timelineScale ?: remember(anchor, savedWindow) {
        if (anchor != null && savedWindow != null) {
            sharedPrayerTimelineScale(listOf(anchor to savedWindow))
        } else {
            PrayerTimelineScale(
                DEFAULT_TIMELINE_START_OFFSET_MINUTES,
                DEFAULT_TIMELINE_END_OFFSET_MINUTES,
            )
        }
    }
    val warningRes = if (anchor != null && savedEnds != null) {
        val start = previewWindow?.let { anchor.instantAt(it.startMinutes) } ?: savedEnds.start
        val end = previewWindow?.let { anchor.instantAt(it.endMinutes) } ?: savedEnds.end
        if (end <= start) R.string.prayer_timeline_invalid_window else if (nextAnchor != null) {
            // The next prayer's silence can start before its adhan, so compare with whichever comes first.
            val nextSilenceStart = nextPrayerConfig?.let { silenceEndsAt(nextAnchor, it).start }
            val nextStart = minOf(nextAnchor.adhan, nextSilenceStart ?: nextAnchor.adhan)
            R.string.warning_overlaps_next_prayer.takeIf { end > nextStart }
        } else null
    } else null
    Column(
        modifier = modifier.fillMaxWidth()
            .background(if (highlighted) GoldLight.copy(alpha = 0.30f) else Color.Transparent),
    ) {
        if (anchor != null && window != null) {
            PrayerSilenceSection(
                prayer = prayer,
                prayerName = prayerName,
                anchor = anchor,
                config = config,
                window = window,
                scale = scale,
                enabled = if (usesDraft) true else prayerEnabled,
                showSwitch = showEnableSwitch && !usesDraft,
                isNextPrayer = isNextPrayer,
                onEnabledChange = changePrayer@{ newValue ->
                    if (newValue && !PrefsManager.hasConfirmedPlace(context)) {
                        placeRequired = true
                        return@changePrayer
                    }
                    prayerEnabled = newValue
                    val edit = SilenceWindowEdit.record(context, prayer) {
                        PrefsManager.setPrayerSilenceEnabled(context, prayer, newValue)
                    }
                    onConfigChanged(edit)
                },
                onPreviewWindow = { previewWindow = it },
                onCommitWindow = { candidate ->
                    previewWindow = null
                    val keepNightDuration = prayer == Prayer.ISHA && config.endOffsetMinutes == null &&
                        config.mode == SilenceMode.DURATION && PrefsManager.getSilenceRule(context, prayer).end == SilenceEnd.Unset
                    prayerTimelineConfigForWindow(anchor, config, candidate, keepNightDuration)?.let { commitChecked(it) }
                },
                onEditEndpoint = { endpoint -> editorEndpoint = endpoint },
                onPrayerTimeClick = onPrayerTimeClick,
            )
        } else {
            Text(
                text = stringResource(R.string.no_prayer_data),
                fontSize = 13.sp,
                color = TextMuted,
                modifier = Modifier.padding(
                    horizontal = PrayerSilenceDimens.SectionHorizontalPadding,
                    vertical = PrayerSilenceDimens.SectionVerticalPadding,
                ),
            )
        }
        warningRes?.let {
            Text(
                text = stringResource(it),
                modifier = Modifier.fillMaxWidth().testTag(TestTags.OVERLAP_WARNING)
                    .clip(RoundedCornerShape(8.dp)).background(SilenceRed.copy(alpha = 0.06f))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                fontSize = 12.sp,
                color = SilenceRed,
                lineHeight = 18.sp,
            )
        }
        undo?.takeIf { it.applied == config }?.let { edit ->
            FlowRow(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                    .background(AppAccent.copy(alpha = 0.06f)).padding(horizontal = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(R.string.prayer_silence_saved),
                    modifier = Modifier.align(Alignment.CenterVertically),
                    fontSize = 12.sp,
                    color = TextMuted,
                )
                TextButton(
                    onClick = {
                        if (usesDraft) {
                            applyConfig(edit.previous)
                        } else if (SavedPrayerSilence.capture(context, prayer) == edit.savedAfter) {
                            val windowEdit = SilenceWindowEdit.record(context, prayer) {
                                edit.savedBefore?.restore(context, prayer)
                            }
                            savedConfig = effective()
                            onConfigChanged(windowEdit)
                        }
                        undo = null
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("prayer_timeline_undo_${prayer.name}"),
                ) {
                    Text(stringResource(R.string.prayer_silence_undo), color = AppStrongAccent)
                }
            }
        }
    }
    val currentEditorEndpoint = editorEndpoint
    if (currentEditorEndpoint != null && anchor != null) {
        val canUseDefaultEnd = currentEditorEndpoint == SilenceEndpoint.END && !usesDraft && prayer == Prayer.ISHA &&
            place is PrayerPlace.Inm && PrefsManager.getSilenceRule(context, prayer).end != SilenceEnd.Unset
        fun useDefaultEnd() {
            val previous = effective()
            val before = SavedPrayerSilence.capture(context, prayer)
            val edit = SilenceWindowEdit.record(context, prayer) { PrefsManager.useDefaultIshaEnd(context) }
            savedConfig = effective()
            undo = PrayerSilenceUndo(previous, savedConfig, before, SavedPrayerSilence.capture(context, prayer))
            editorEndpoint = null
            onConfigChanged(edit)
        }
        PrayerSilenceEditorSheet(
            prayer = prayer,
            prayerName = prayerName,
            anchor = anchor,
            config = config,
            endpoint = currentEditorEndpoint,
            onUseDefaultEnd = if (canUseDefaultEnd) ::useDefaultEnd else null,
            onDismiss = { editorEndpoint = null },
            onSave = { updated ->
                editorEndpoint = null
                commitChecked(updated)
                true
            },
        )
    }
    val yearFit = pendingYearFit
    if (yearFit != null && anchor != null) {
        val (draft, fit) = yearFit
        SilenceYearFitDialog(
            fit = fit,
            anchor = anchor,
            onAdhanRelative = fit.adhanRelativeEnd?.let { offset ->
                {
                    pendingYearFit = null
                    commitConfig(draft.copy(mode = SilenceMode.DURATION, endOffsetMinutes = offset).withLegacyDurationSynced(anchor))
                }
            },
            onLaterFixedEnd = fit.laterFixedEnd?.let { time ->
                {
                    pendingYearFit = null
                    commitConfig(draft.copy(mode = SilenceMode.FIXED_TIME, fixedHour = time.hour, fixedMinute = time.minute, endOffsetMinutes = null))
                }
            },
            onKeep = {
                pendingYearFit = null
                commitConfig(draft)
            },
            onDismiss = { pendingYearFit = null },
        )
    }
}

/** Two ends are the same setting; a fixed end by its clock alone, its saved offset being the day's (D16). */
internal fun sameSilenceEnd(a: SilenceEnd, b: SilenceEnd): Boolean =
    if (a is SilenceEnd.Clock && b is SilenceEnd.Clock) a.time == b.time else a == b

/**
 * Stores a prayer's window as the user left it (plan 6.9): only the endpoint that moved, so the other keeps following
 * its default (D12, A18); a Dhuhr or Jumu'a endpoint moved back to its default follows it again; and a fixed end's
 * offset from the adhan on the day shown ([anchor], else today), which D16 falls back on.
 */
internal fun persistPrayerSilenceConfig(
    context: Context,
    prayer: Prayer,
    config: PrayerSilenceConfig,
    anchor: PrayerTimelineAnchor? = null,
    prayerDay: LocalDate? = anchor?.prayerDay,
) {
    val place = PrayerTimesRepository.place(context)
    val inm = place is PrayerPlace.Inm
    val day = prayerDay ?: LocalDate.now(place.zone)
    val previous = SilenceRule.of(PrefsManager.getEffectiveConfig(context, prayer, place, day))
    val defaults = SilenceEndpoints.withDefaults(SilenceRule(SilenceStart.Unset, SilenceEnd.Unset), prayer, inm)
    val next = SilenceRule.of(config)
    val followsDefaults = prayer == Prayer.DHUHR || prayer == Prayer.JOMOAA
    fun save(moved: Boolean, isDefault: Boolean) = when {
        !moved -> PrefsManager.EndpointSave.KEEP
        followsDefaults && isDefault -> PrefsManager.EndpointSave.CLEAR
        else -> PrefsManager.EndpointSave.WRITE
    }
    val shownOn = anchor ?: timelineAnchorFor(context, prayer, day, place)
    val savedOffset = if (config.endRuleMode() == EndpointRuleMode.FIXED_TIME) {
        shownOn?.let { it.offsetAt(resolvePrayerTimelineWindow(it, config).endMinutes) }
    } else null
    PrefsManager.setConfig(
        context, prayer, config,
        start = save(next.start != previous.start, next.start == defaults.start),
        end = save(!sameSilenceEnd(next.end, previous.end), sameSilenceEnd(next.end, defaults.end)),
        savedEndOffsetMinutes = savedOffset,
    )
}
