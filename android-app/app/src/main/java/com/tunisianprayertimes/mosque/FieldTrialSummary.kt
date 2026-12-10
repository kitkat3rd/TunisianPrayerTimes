package com.tunisianprayertimes.mosque

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tunisianprayertimes.R
import com.tunisianprayertimes.ui.AppInfoButton
import com.tunisianprayertimes.ui.AppSelectedFill
import com.tunisianprayertimes.ui.AppStrongAccent
import com.tunisianprayertimes.ui.PrayerSettingsDivider
import com.tunisianprayertimes.ui.PrayerSettingsGroup
import com.tunisianprayertimes.ui.PrayerSilencePalette
import org.json.JSONObject

@Composable
internal fun FieldTrialSummary(counts: JSONObject, fieldMetadata: JSONObject? = null) {
    val bands = stringArrayResource(R.array.mr_durations)
    fun duration(stage: String): String? {
        val index = durations.indexOfFirst { counts.optInt("field_${stage}_$it") > 0 }
        return bands.getOrNull(index)
    }
    val entry = duration("entry")
    val exit = duration("exit")
    val passing = counts.optInt("field_pass") > 0
    val alreadyActive = counts.optInt("field_already_active") > 0
    PrayerSettingsGroup {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(if (passing) R.string.mr_pass_observation else R.string.mr_visit_observation),
                Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            val sentValues = buildList {
                if (fieldMetadata != null) {
                    for (key in fieldMetadata.keys().asSequence().filter { it != "technical" }.sorted())
                        add("$key · ${fieldMetadata.get(key)}")
                }
                for (key in counts.keys().asSequence().sorted()) add("$key · ${counts.getInt(key)}")
            }
            AppInfoButton(stringResource(R.string.mr_values), sentValues.joinToString("\n"))
        }
        val publicAttribution = when (fieldMetadata?.optString("boundary_basis")) {
            "observed_owner" -> R.string.mr_field_boundary_owner
            "nearby_candidate" -> R.string.mr_field_boundary_candidate
            else -> null
        }
        if (publicAttribution != null) {
            Text(stringResource(publicAttribution), Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                style = MaterialTheme.typography.bodyMedium, color = PrayerSilencePalette.PrimaryText)
        }
        if (counts.keys().asSequence().any { it.startsWith("field_detector_") }) {
            PairedTrialResults(counts, passing, entry, exit)
        } else if (passing) {
            val result = when {
                counts.optInt("field_pass_activated") > 0 -> R.string.mr_pass_activated
                alreadyActive -> R.string.mr_already_active
                else -> R.string.mr_no_activation
            }
            TrialResultRow(R.drawable.ic_my_location, R.string.mr_passing, stringResource(result))
        } else {
            TrialResultRow(R.drawable.ic_volume_off, R.string.mr_at_entry, when {
                alreadyActive -> stringResource(R.string.mr_already_active)
                entry != null -> stringResource(R.string.mr_activation_delay, entry)
                else -> stringResource(R.string.mr_no_activation)
            })
            PrayerSettingsDivider()
            TrialResultRow(R.drawable.ic_volume_on, R.string.mr_at_exit, when {
                exit != null -> stringResource(R.string.mr_release_delay, exit)
                counts.optInt("field_early_release") > 0 -> stringResource(R.string.mr_early_release)
                counts.optInt("field_exit") > 0 -> stringResource(R.string.mr_no_release)
                else -> stringResource(R.string.mr_exit_unmarked)
            })
        }
    }
}

@Composable
private fun PairedTrialResults(counts: JSONObject, passing: Boolean, entry: String?, exit: String?) {
    if (passing) {
        TrialResultRow(R.drawable.ic_my_location, R.string.mr_marked_pass,
            stringResource(verdict(counts, "field_detector_pass", R.string.mr_detector_pass_matched,
                R.string.mr_detector_pass_mismatch, R.string.mr_detector_pass_unknown)),
            stringResource(verdict(counts, "field_rule_pass", R.string.mr_rule_pass_matched,
                R.string.mr_rule_pass_mismatch, R.string.mr_rule_pass_unknown)))
    } else {
        val entryRule = when {
            counts.has("field_activation_failed") && !counts.has("field_rule_entry_matched") ->
                stringResource(R.string.mr_rule_activation_failed)
            counts.has("field_rule_entry_matched") && entry != null && !counts.has("field_entry_unknown") ->
                stringResource(R.string.mr_rule_entry_delay, entry)
            else -> stringResource(verdict(counts, "field_rule_entry", R.string.mr_rule_entry_matched,
                R.string.mr_rule_entry_mismatch, R.string.mr_rule_entry_unknown))
        }
        TrialResultRow(R.drawable.ic_volume_off, R.string.mr_marked_entry,
            stringResource(verdict(counts, "field_detector_entry", R.string.mr_detector_entry_matched,
                R.string.mr_detector_entry_mismatch, R.string.mr_detector_entry_unknown)), entryRule)
        if (counts.has("field_exit")) {
            PrayerSettingsDivider()
            val exitRule = when {
                counts.has("field_release_failed") && !counts.has("field_rule_exit_matched") ->
                    stringResource(R.string.mr_rule_release_failed)
                counts.has("field_early_release") && counts.has("field_rule_exit_mismatch") ->
                    stringResource(R.string.mr_rule_early_release)
                exit != null && !counts.has("field_exit_unknown") -> stringResource(R.string.mr_rule_exit_delay, exit)
                else -> stringResource(verdict(counts, "field_rule_exit", R.string.mr_rule_exit_matched,
                    R.string.mr_rule_exit_mismatch, R.string.mr_rule_exit_unknown))
            }
            TrialResultRow(R.drawable.ic_volume_on, R.string.mr_marked_exit,
                stringResource(verdict(counts, "field_detector_exit", R.string.mr_detector_exit_matched,
                    R.string.mr_detector_exit_mismatch, R.string.mr_detector_exit_unknown)), exitRule)
        }
    }
}

@Composable
private fun TrialResultRow(icon: Int, title: Int, result: String, ruleResult: String? = null) {
    Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(shape = CircleShape, color = AppSelectedFill) {
            Icon(painterResource(icon), null, Modifier.padding(10.dp).size(20.dp), tint = AppStrongAccent)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.labelLarge, color = AppStrongAccent)
            Text(result, style = MaterialTheme.typography.bodyLarge, color = PrayerSilencePalette.PrimaryText)
            if (ruleResult != null) Text(ruleResult, style = MaterialTheme.typography.bodyLarge,
                color = PrayerSilencePalette.PrimaryText)
        }
    }
}

private fun verdict(counts: JSONObject, prefix: String, matched: Int, mismatch: Int, unknown: Int): Int =
    when {
        counts.optInt("${prefix}_matched") == 1 -> matched
        counts.optInt("${prefix}_mismatch") == 1 -> mismatch
        else -> unknown
    }
