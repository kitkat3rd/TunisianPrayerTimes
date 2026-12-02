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
internal fun FieldTrialSummary(counts: JSONObject) {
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
            AppInfoButton(stringResource(R.string.mr_values),
                counts.keys().asSequence().sorted().joinToString("\n") { "$it · ${counts.getInt(it)}" })
        }
        if (passing) {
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
private fun TrialResultRow(icon: Int, title: Int, result: String) {
    Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(shape = CircleShape, color = AppSelectedFill) {
            Icon(painterResource(icon), null, Modifier.padding(10.dp).size(20.dp), tint = AppStrongAccent)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.labelLarge, color = AppStrongAccent)
            Text(result, style = MaterialTheme.typography.bodyLarge, color = PrayerSilencePalette.PrimaryText)
        }
    }
}
