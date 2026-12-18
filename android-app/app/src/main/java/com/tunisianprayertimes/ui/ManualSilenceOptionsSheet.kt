package com.tunisianprayertimes.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tunisianprayertimes.ManualSilenceMode
import com.tunisianprayertimes.Prayer
import com.tunisianprayertimes.R
import com.tunisianprayertimes.SilenceAccessSettings
import com.tunisianprayertimes.WAKE_SUPPORTED_PRAYERS
import com.tunisianprayertimes.mosque.SilenceOwner
import com.tunisianprayertimes.ui.theme.GoldLight
import com.tunisianprayertimes.ui.theme.TextDark

private val SilencedHeroEnd = Color(0xFF6D3543)

/** Durations offered as one-tap choices before the custom hours/minutes fields. */
private val ManualSilenceDurationPresets = listOf(15, 30, 60, 120)

@Composable
internal fun ManualSilenceIssueDialog(issue: ManualSilenceIssue, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val needsDnd = issue == ManualSilenceIssue.Dnd
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (needsDnd) R.string.manual_dnd_access_title else R.string.manual_rule_failed_title)) },
        text = { Text(stringResource(if (needsDnd) R.string.manual_dnd_access_body else R.string.manual_rule_failed_body)) },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                if (needsDnd) SilenceAccessSettings.openDnd(context) else SilenceAccessSettings.openRules(context, SilenceOwner.MANUAL)
            }) {
                Text(stringResource(if (needsDnd) R.string.manual_dnd_open_settings else R.string.manual_rule_settings))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.jomoaa_time_cancel)) }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ManualSilenceOptionsSheet(
    silence: MainSilenceState,
    hasDnd: Boolean,
    hasExactAlarm: Boolean,
    middayPrayer: Prayer,
    namedTargetPrayer: Prayer,
    onPlaceRequired: () -> Unit,
) {
    val draft = silence.draft
    val manualSilenceMode = draft.mode
    val resolvedTotalMinutes = draft.totalMinutes
    val context = LocalContext.current
    val silenceActive = (silence.manualActive || silence.autoActive) && hasDnd
    val targetPrayerName = manualSilencePrayerName(namedTargetPrayer)
    var customDurationOpen by rememberSaveable { mutableStateOf(false) }
    val showCustomDuration = customDurationOpen || resolvedTotalMinutes !in ManualSilenceDurationPresets
    val accent by animateColorAsState(
        targetValue = if (silenceActive) SilencedHeroEnd else PrayerSilencePalette.Interactive,
        label = "manualSilenceAccent",
    )
    val subtitle = when {
        !silenceActive -> null
        !silence.manualActive -> stringResource(R.string.manual_silence_active_auto)
        manualSilenceMode == ManualSilenceMode.UNTIL_PRAYER ->
            stringResource(if (hasExactAlarm) R.string.manual_silence_active_until_prayer else R.string.manual_approximate_prayer, targetPrayerName)
        manualSilenceMode == ManualSilenceMode.DURATION && silence.manualEndsAt > 0L ->
            stringResource(if (hasExactAlarm) R.string.manual_silence_active_until_time else R.string.manual_approximate_time, formatPhoneClock(silence.manualEndsAt))
        else -> stringResource(R.string.manual_silence_active_until_stopped)
    }
    AppModalBottomSheet(
        onDismissRequest = silence::dismissOptions,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = PrayerSilencePalette.Surface,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_bell_off),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(
                            if (silenceActive) R.string.manual_silence_active_title else R.string.manual_silence_title,
                        ),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrayerSilencePalette.PrimaryText,
                    )
                    if (subtitle != null) Text(
                        text = subtitle,
                        fontSize = 12.5.sp,
                        lineHeight = 17.sp,
                        color = PrayerSilencePalette.SecondaryText,
                    )
                }
                IconButton(onClick = silence::dismissOptions) {
                    Icon(painterResource(R.drawable.ic_close), stringResource(R.string.prayer_control_close))
                }
            }

            if (!silenceActive) {
                val modes = listOf(
                    ManualSilenceMode.UNTIL_STOPPED,
                    ManualSilenceMode.DURATION,
                    ManualSilenceMode.UNTIL_PRAYER,
                )
                EndpointModeChoices(
                    choices = listOf(
                        stringResource(R.string.manual_silence_mode_until_short),
                        stringResource(R.string.manual_silence_mode_duration),
                        stringResource(R.string.manual_silence_mode_prayer_short),
                    ),
                    selected = modes.indexOf(manualSilenceMode),
                    enabled = true,
                    onSelected = { index -> silence.selectMode(modes[index]) },
                    optionTestTags = listOf(
                        TestTags.MANUAL_SILENCE_MODE_UNTIL,
                        TestTags.MANUAL_SILENCE_MODE_DURATION,
                        TestTags.MANUAL_SILENCE_MODE_PRAYER,
                    ),
                )
                when (manualSilenceMode) {
                    ManualSilenceMode.DURATION -> {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ManualSilenceDurationPresets.forEach { minutes ->
                                ManualSilenceOptionChip(
                                    text = formatDurationText(minutes),
                                    selected = !showCustomDuration && resolvedTotalMinutes == minutes,
                                    onClick = {
                                        customDurationOpen = false
                                        silence.selectDuration(minutes)
                                    },
                                )
                            }
                            ManualSilenceOptionChip(
                                text = stringResource(R.string.manual_silence_duration_custom),
                                selected = showCustomDuration,
                                onClick = { customDurationOpen = true },
                            )
                        }
                        if (showCustomDuration) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ManualSilenceDurationField(
                                    label = stringResource(R.string.manual_silence_hours_label),
                                    value = draft.hours,
                                    onValueChange = { silence.editDuration(hours = it) },
                                    inputTestTag = TestTags.MANUAL_SILENCE_DURATION_INPUT,
                                    modifier = Modifier.weight(1f),
                                )
                                ManualSilenceDurationField(
                                    label = stringResource(R.string.manual_silence_minutes_label),
                                    value = draft.minutes,
                                    onValueChange = { silence.editDuration(minutes = it) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                    ManualSilenceMode.UNTIL_PRAYER -> {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            WAKE_SUPPORTED_PRAYERS.forEach { prayer ->
                                ManualSilenceOptionChip(
                                    text = manualSilencePrayerName(if (prayer == Prayer.DHUHR) middayPrayer else prayer),
                                    selected = prayer == draft.target,
                                    onClick = { silence.selectTarget(prayer) },
                                    modifier = Modifier.testTag(TestTags.manualSilenceTargetPrayer(prayer.name)),
                                )
                            }
                        }
                    }
                    ManualSilenceMode.UNTIL_STOPPED -> Unit
                }
            }

            if (!hasExactAlarm && manualSilenceMode != ManualSilenceMode.UNTIL_STOPPED && (!silenceActive || silence.manualActive)) {
                Text(stringResource(R.string.manual_exact_delay_detail), color = PrayerSilencePalette.SecondaryText)
                TextButton(onClick = { SilenceAccessSettings.openExactAlarms(context) }) {
                    Text(stringResource(R.string.manual_exact_open_settings))
                }
            }

            Button(
                onClick = {
                    silence.manualOptionsOpen = false
                    silence.toggleManual(manualSilenceMode, onPlaceRequired)
                },
                enabled = silenceActive || manualSilenceMode != ManualSilenceMode.DURATION || resolvedTotalMinutes > 0,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag(TestTags.MANUAL_SILENCE_BUTTON),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
            ) {
                Icon(
                    painter = painterResource(if (silenceActive) R.drawable.ic_adhkar_bell else R.drawable.ic_bell_off),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (!silenceActive && manualSilenceMode == ManualSilenceMode.DURATION && resolvedTotalMinutes <= 0)
                        stringResource(R.string.error_manual_duration_required)
                    else manualSilenceActionLabel(silenceActive, manualSilenceMode, namedTargetPrayer, resolvedTotalMinutes, hasExactAlarm),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** One choice in the duration or prayer row; same visual language as [EndpointModeChoices]. */

@Composable
private fun ManualSilenceOptionChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 48.dp)
            .widthIn(min = 56.dp)
            .clip(shape)
            .background(if (selected) PrayerSilencePalette.Surface else PrayerSilencePalette.TintedStrip)
            .border(1.dp, if (selected) PrayerSilencePalette.Interactive else Color.Transparent, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(
            text = text,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) PrayerSilencePalette.PrimaryText else PrayerSilencePalette.SecondaryText,
        )
    }
}

/** A custom-duration number field with its unit, e.g. "[ 1 ] ساعة". */
@Composable
private fun ManualSilenceDurationField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    inputTestTag: String? = null,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(PrayerSilencePalette.TintedStrip)
            .padding(start = 6.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        NumberInput(
            value = value,
            onValueChange = onValueChange,
            inputDescription = label,
            modifier = Modifier
                .weight(1f)
                .then(if (inputTestTag != null) Modifier.testTag(inputTestTag) else Modifier),
        )
        Text(
            text = label,
            fontSize = 13.sp,
            color = PrayerSilencePalette.SecondaryText,
        )
    }
}

@Composable
private fun manualSilenceActionLabel(
    active: Boolean,
    mode: ManualSilenceMode,
    targetPrayer: Prayer,
    minutes: Int,
    exact: Boolean,
): String = when {
    active -> stringResource(R.string.manual_silence_action_stop)
    mode == ManualSilenceMode.DURATION -> stringResource(
        if (exact) R.string.manual_silence_action_duration else R.string.manual_silence_approx_duration,
        formatDurationText(minutes),
    )
    mode == ManualSilenceMode.UNTIL_PRAYER -> stringResource(
        if (exact) R.string.manual_silence_action_prayer else R.string.manual_silence_approx_prayer,
        manualSilencePrayerName(targetPrayer),
    )
    else -> stringResource(R.string.manual_silence_action_indefinite)
}

@Composable
private fun manualSilencePrayerName(prayer: Prayer): String = when (prayer) {
    Prayer.FAJR -> stringResource(R.string.prayer_fajr)
    Prayer.DHUHR -> stringResource(R.string.prayer_dhuhr)
    Prayer.ASR -> stringResource(R.string.prayer_asr)
    Prayer.MAGHRIB -> stringResource(R.string.prayer_maghrib)
    Prayer.ISHA -> stringResource(R.string.prayer_isha)
    Prayer.JOMOAA -> stringResource(R.string.prayer_jomoaa)
    Prayer.AID_FITR -> stringResource(R.string.prayer_aid_fitr)
    Prayer.AID_ADHA -> stringResource(R.string.prayer_aid_adha)
}

@Composable
private fun NumberInput(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    allowNegative: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Number,
    enabled: Boolean = true,
    inputDescription: String? = null,
) {
    val focusManager = LocalFocusManager.current
    // Intermediate edits belong to the field, never to saved scheduling settings.
    // Keying by the committed value also reflects changes from another editor.
    var editingValue by remember(value) { mutableStateOf(value) }
    var lastValidValue by remember(value) { mutableStateOf(value) }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BasicTextField(
            value = editingValue,
            enabled = enabled,
            onValueChange = { new ->
                // Normalize Eastern Arabic (٠-٩) and Extended Arabic-Indic (۰-۹) to 0-9
                val normalized = normalizeDigits(new)
                val filtered = if (allowNegative) {
                    // Allow optional leading '-' followed by up to 3 digits
                    val negative = normalized.startsWith("-")
                    val digits = normalized.filter { it in '0'..'9' }.take(3)
                    if (negative) "-$digits" else digits
                } else {
                    // Only allow digits, max 3 chars
                    normalized.filter { it in '0'..'9' }.take(3)
                }
                editingValue = filtered
                if (filtered.toIntOrNull() != null) {
                    lastValidValue = filtered
                    if (filtered != value) onValueChange(filtered)
                }
            },
            modifier = modifier
                .heightIn(min = 48.dp)
                .onFocusChanged { focusState ->
                    if (!focusState.isFocused) editingValue = lastValidValue
                }
                .semantics { inputDescription?.let { contentDescription = it } }
                .clip(RoundedCornerShape(6.dp))
                .background(Color.White)
                .then(
                    Modifier.background(
                        color = Color.White,
                        shape = RoundedCornerShape(6.dp)
                    )
                )
                .padding(4.dp),
            textStyle = TextStyle(
                fontFamily = AppFontFamily,
                fontSize = 14.sp,
                color = TextDark,
                textAlign = TextAlign.Center,
                textDirection = TextDirection.Ltr
            ),
            keyboardOptions = KeyboardOptions(
                keyboardType = if (allowNegative) KeyboardType.Phone else keyboardType,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = {
                editingValue = lastValidValue
                focusManager.clearFocus()
            }),
            singleLine = true,
            decorationBox = { innerTextField ->
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 40.dp)
                        .background(
                            color = Color.White,
                            shape = RoundedCornerShape(6.dp)
                        )
                        .then(
                            Modifier
                                .background(
                                    color = GoldLight.copy(alpha = 0.3f),
                                    shape = RoundedCornerShape(6.dp)
                                )
                        )
                ) {
                    innerTextField()
                }
            }
        )
    }
}

/** Normalizes Eastern Arabic (٠-٩) and Extended Arabic-Indic (۰-۹) digits to Western 0-9. */
private fun normalizeDigits(input: String): String = buildString(input.length) {
    for (c in input) {
        when (c) {
            in '\u0660'..'\u0669' -> append('0' + (c - '\u0660')) // ٠١٢٣٤٥٦٧٨٩
            in '\u06F0'..'\u06F9' -> append('0' + (c - '\u06F0')) // ۰۱۲۳۴۵۶۷۸۹
            else -> append(c)
        }
    }
}
