package com.tunisianprayertimes.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.tunisianprayertimes.FirstRunTimetableSession
import com.tunisianprayertimes.R
import com.tunisianprayertimes.mosque.MosqueMetrics
import com.tunisianprayertimes.mosque.MosqueReportStore

/** The one switch for everything the app sends on its own. Onboarding and the settings show the same switch. */
@Composable
internal fun AppReportingSwitch(modifier: Modifier = Modifier, showInvitation: Boolean = true) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var checked by remember { mutableStateOf(MosqueReportStore.enabled(context)) }
    LifecycleResumeEffect(context) {
        checked = MosqueReportStore.enabled(context)
        onPauseOrDispose { }
    }

    val change: (Boolean) -> Unit = { enabled ->
        MosqueMetrics.setEnabled(context, enabled)
        checked = MosqueReportStore.enabled(context)
        activity?.taskId?.let { FirstRunTimetableSession.sharingChangedInTask(it, checked) }
    }
    val info: @Composable () -> Unit = {
        AppInfoButton(stringResource(R.string.mr_data_info), stringResource(R.string.mr_data_detail))
    }
    val effect = stringResource(R.string.mr_effect)
    if (showInvitation) {
        PrayerSettingsSwitch(
            title = stringResource(R.string.mr_help_us_improve),
            checked = checked,
            modifier = modifier,
            onCheckedChange = change,
            summary = effect,
            summaryAction = info,
        )
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            info()
            val palette = LocalAppAppearance.current
            Row(
                modifier.weight(1f).heightIn(min = 52.dp)
                    .toggleable(value = checked, role = Role.Switch, onValueChange = change)
                    .padding(end = 8.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(effect, Modifier.weight(1f), fontSize = 14.sp, lineHeight = 20.sp, color = palette.secondaryText)
                Switch(
                    checked = checked,
                    onCheckedChange = null,
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = palette.accent,
                        uncheckedThumbColor = palette.secondaryText,
                        uncheckedBorderColor = palette.secondaryText,
                        uncheckedTrackColor = palette.background,
                    ),
                )
            }
        }
    }
}
