package com.tunisianprayertimes.mosque

import android.content.Intent
import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tunisianprayertimes.R
import com.tunisianprayertimes.ui.AppStrongAccent
import com.tunisianprayertimes.ui.PrayerSettingsDivider
import com.tunisianprayertimes.ui.PrayerSettingsGroup
import com.tunisianprayertimes.ui.PrayerSettingsLink
import com.tunisianprayertimes.ui.PrayerSilencePalette

@Composable
internal fun MosqueSetupSettings(
    combined: Boolean,
    autostart: Intent?,
    issues: List<Int>?,
    enrollmentFailed: Boolean,
    repairOwner: SilenceOwner?,
    onManageDisabledRule: (() -> Unit)?,
    onPrepareRules: () -> Unit,
    onDnd: () -> Unit,
    onPrecise: (() -> Unit)?,
    onBackground: () -> Unit,
    onExact: () -> Unit,
    onLocation: () -> Unit,
    onAppSettings: () -> Unit,
    onAreas: () -> Unit,
    onboarding: Boolean,
    activating: Boolean,
) {
    val supportsRules = Build.VERSION.SDK_INT >= 29
    if (repairOwner != null) SetupMessage(repairOwner.title)
    if (onManageDisabledRule != null) {
        PrayerSettingsGroup {
            PrayerSettingsLink(
                title = stringResource(R.string.mosque_open_disabled_rule),
                summary = stringResource(if (Build.VERSION.SDK_INT >= 35) R.string.mosque_disabled_rule_hint else R.string.mosque_disabled_rule_legacy_hint),
                onClick = onManageDisabledRule,
            )
        }
    }
    if (enrollmentFailed && !onboarding) {
        PrayerSettingsGroup(title = stringResource(R.string.mosque_setup_enrollment_failed)) {
            if (supportsRules) {
                PrayerSettingsLink(
                    title = stringResource(R.string.mosque_allow_dnd),
                    summary = stringResource(R.string.mosque_setup_dnd_recovery),
                    onClick = onDnd,
                )
                PrayerSettingsDivider()
                PrayerSettingsLink(
                    title = stringResource(R.string.mosque_prepare_rules),
                    summary = stringResource(R.string.mosque_setup_rules_recovery),
                    onClick = onPrepareRules,
                )
            } else {
                SetupMessage(R.string.mosque_needs_android)
            }
        }
    }
    if (issues == null) {
        SetupMessage(R.string.mosque_setup_checking)
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = PrayerSilencePalette.Interactive)
        return
    }

    val needsPrecise = R.string.mosque_needs_precise in issues
    val needsDisclosure = R.string.mosque_needs_disclosure in issues
    val needsDnd = R.string.mosque_needs_dnd in issues
    val required = buildList {
        for (issue in issues) {
            val row = when (issue) {
                R.string.mosque_needs_dnd -> {
                    if (!onboarding && enrollmentFailed && supportsRules) continue
                    SetupRow(R.string.mosque_allow_dnd, issue.takeUnless { activating }, onDnd)
                }
                R.string.mosque_needs_rules -> {
                    if (!supportsRules || if (onboarding) needsDnd || onManageDisabledRule != null else enrollmentFailed) continue
                    SetupRow(R.string.mosque_prepare_rules,
                        if (enrollmentFailed) R.string.first_run_rules_retry else issue.takeUnless { activating }, onPrepareRules)
                }
                R.string.mosque_needs_precise -> {
                    if (onPrecise == null) continue
                    SetupRow(R.string.mosque_allow_precise, onClick = onPrecise)
                }
                R.string.mosque_needs_disclosure -> {
                    if (needsPrecise) continue
                    SetupRow(R.string.mosque_disclosure_title, onClick = onBackground)
                }
                R.string.mosque_needs_background -> {
                    if (needsPrecise || needsDisclosure) continue
                    SetupRow(R.string.mosque_allow_background, issue, onBackground)
                }
                R.string.mosque_needs_exact -> SetupRow(R.string.mosque_allow_exact, onClick = onExact)
                R.string.mosque_needs_location -> SetupRow(R.string.mosque_location_settings, onClick = onLocation)
                // The battery settings row shows this issue with its direct repair action.
                R.string.mosque_background_restricted -> continue
                R.string.mosque_store_unavailable ->
                    SetupRow(R.string.mosque_areas_title, issue, onAreas)
                R.string.mosque_needs_android -> {
                    if (enrollmentFailed) continue
                    SetupRow(issue)
                }
                else -> SetupRow(issue)
            }
            add(row)
        }
        if (onboarding) {
            if (!needsDnd) add(SetupRow(R.string.first_run_dnd_ready, complete = true))
            if (Build.VERSION.SDK_INT >= 31 && R.string.mosque_needs_exact !in issues)
                add(SetupRow(R.string.first_run_exact_ready, complete = true))
            if (combined && !needsPrecise && !needsDisclosure && R.string.mosque_needs_background !in issues)
                add(SetupRow(R.string.first_run_background_ready, complete = true))
            if (combined && R.string.mosque_needs_rules !in issues)
                add(SetupRow(R.string.first_run_rules_ready, complete = true))
        }
    }.distinctBy { it.title }.sortedBy {
        when (it.title) {
            R.string.mosque_allow_dnd, R.string.first_run_dnd_ready -> 0
            R.string.mosque_allow_exact, R.string.first_run_exact_ready -> 1
            R.string.mosque_prepare_rules, R.string.first_run_rules_ready -> if (onboarding) 3 else 2
            else -> 2
        }
    }
    if (onboarding && required.isNotEmpty()) {
        PrayerSettingsGroup(stringResource(if (combined) R.string.first_run_mosque_setup else R.string.first_silence_by_time)) {
            required.forEachIndexed { index, row ->
                if (index > 0) PrayerSettingsDivider()
                OnboardingAccessRow(row)
            }
        }
    } else if (required.isNotEmpty()) {
        SetupGroup(R.string.mosque_status_setup.takeUnless { activating }, required)
    } else if (issues.isEmpty() && !enrollmentFailed && !activating) {
        PrayerSettingsGroup {
            SetupMessage(when {
                repairOwner != null -> R.string.mosque_owned_rule_ready
                autostart != null -> R.string.mosque_android_permissions_ready
                combined -> R.string.mosque_setup_mosque_ready
                else -> R.string.mosque_setup_time_ready
            })
        }
    }

    if (combined) {
        PrayerSettingsGroup(if (onboarding && R.string.mosque_background_restricted !in issues)
            stringResource(R.string.first_run_optional) else null) {
            MosqueBackgroundSettingsLinks(
                autostart = autostart,
                batteryRestricted = R.string.mosque_background_restricted in issues,
            )
        }
    }

    // Keep system settings accessible when a permission prompt cannot be shown again.
    val system = buildList {
        if (!enrollmentFailed || !supportsRules) add(SetupRow(R.string.mosque_allow_dnd, onClick = onDnd))
        if (supportsRules && !enrollmentFailed) add(SetupRow(R.string.mosque_prepare_rules, onClick = onPrepareRules))
        add(SetupRow(R.string.prayer_open_app_settings, onClick = onAppSettings))
    }.filter { row -> required.none { it.title == row.title } }
    if (!activating && system.isNotEmpty()) SetupGroup(R.string.mosque_setup_phone_settings, system)
}

private data class SetupRow(val title: Int, val detail: Int? = null, val onClick: (() -> Unit)? = null,
    val complete: Boolean = false)

@Composable
private fun OnboardingAccessRow(row: SetupRow) {
    val icon = when (row.title) {
        R.string.mosque_allow_dnd, R.string.first_run_dnd_ready -> R.drawable.ic_adhkar_moon
        R.string.mosque_allow_exact, R.string.first_run_exact_ready -> R.drawable.ic_tab_alarms_outline
        R.string.mosque_prepare_rules, R.string.first_run_rules_ready -> R.drawable.ic_bell_off
        else -> R.drawable.ic_location
    }
    val done = stringResource(R.string.first_run_complete)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .then(if (row.onClick != null) Modifier.clickable(role = Role.Button, onClick = row.onClick)
                else Modifier.semantics(mergeDescendants = true) { if (row.complete) stateDescription = done })
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(painterResource(icon), null, Modifier.size(22.dp), tint = AppStrongAccent)
        Column(Modifier.weight(1f)) {
            Text(stringResource(row.title), color = if (row.complete) AppStrongAccent else PrayerSilencePalette.PrimaryText,
                fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            row.detail?.let { Text(stringResource(it), style = MaterialTheme.typography.bodySmall) }
        }
        if (row.complete || row.onClick != null) Icon(
            painterResource(if (row.complete) R.drawable.ic_check else R.drawable.ic_qibla_chevron), null,
            Modifier.size(20.dp), tint = AppStrongAccent,
        )
    }
}

@Composable
private fun SetupGroup(title: Int?, rows: List<SetupRow>) {
    PrayerSettingsGroup(title = title?.let { stringResource(it) }) {
        rows.forEachIndexed { index, row ->
            if (index > 0) PrayerSettingsDivider()
            if (row.onClick == null) {
                SetupMessage(row.title)
            } else {
                PrayerSettingsLink(
                    title = stringResource(row.title),
                    summary = row.detail?.let { stringResource(it) },
                    onClick = row.onClick,
                )
            }
        }
    }
}

@Composable
private fun SetupMessage(text: Int) {
    Text(
        text = stringResource(text),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = PrayerSilencePalette.SecondaryText,
    )
}
