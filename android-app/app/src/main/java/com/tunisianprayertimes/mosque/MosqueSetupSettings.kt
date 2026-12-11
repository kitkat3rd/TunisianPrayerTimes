package com.tunisianprayertimes.mosque

import android.content.Intent
import android.os.Build
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tunisianprayertimes.R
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
    onPrecise: () -> Unit,
    onBackground: () -> Unit,
    onExact: () -> Unit,
    onLocation: () -> Unit,
    onAppSettings: () -> Unit,
    onAreas: () -> Unit,
    onAddFirstArea: (() -> Unit)?,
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
    if (enrollmentFailed) {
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
    val required = buildList {
        for (issue in issues) {
            val row = when (issue) {
                R.string.mosque_needs_dnd -> {
                    if (enrollmentFailed && supportsRules) continue
                    SetupRow(R.string.mosque_allow_dnd, issue.takeUnless { activating }, onDnd)
                }
                R.string.mosque_needs_rules -> {
                    if (enrollmentFailed || !supportsRules) continue
                    SetupRow(R.string.mosque_prepare_rules, issue, onPrepareRules)
                }
                R.string.mosque_needs_precise -> SetupRow(R.string.mosque_allow_precise, onClick = onPrecise)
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
                R.string.mosque_no_areas -> if (onAddFirstArea != null) {
                    SetupRow(R.string.mosque_add_area, onClick = onAddFirstArea)
                } else SetupRow(R.string.mosque_areas_title, issue, onAreas)
                R.string.mosque_too_many_areas, R.string.mosque_store_unavailable ->
                    SetupRow(R.string.mosque_areas_title, issue, onAreas)
                R.string.mosque_needs_android -> {
                    if (enrollmentFailed) continue
                    SetupRow(issue)
                }
                else -> SetupRow(issue)
            }
            add(row)
        }
    }.distinctBy { it.title }.sortedBy {
        when (it.title) {
            R.string.mosque_allow_dnd -> 0
            R.string.mosque_allow_exact -> 1
            else -> 2
        }
    }
    if (required.isNotEmpty()) {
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
        PrayerSettingsGroup {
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

private data class SetupRow(val title: Int, val detail: Int? = null, val onClick: (() -> Unit)? = null)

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
