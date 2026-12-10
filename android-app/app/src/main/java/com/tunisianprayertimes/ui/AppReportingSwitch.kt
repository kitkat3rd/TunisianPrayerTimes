package com.tunisianprayertimes.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.tunisianprayertimes.FirstRunTimetableSession
import com.tunisianprayertimes.R
import com.tunisianprayertimes.mosque.MosqueMetrics
import com.tunisianprayertimes.mosque.MosqueReportStore

@Composable
internal fun AppReportingSwitch(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val title = stringResource(R.string.mr_participation)
    val detail = stringResource(R.string.mr_data_detail)
    var checked by remember { mutableStateOf(MosqueReportStore.enabled(context)) }
    var earlierChoice by remember {
        mutableStateOf(checked && !MosqueReportStore.publicBoundaryEnabled(context))
    }
    var showConsent by rememberSaveable { mutableStateOf(false) }
    fun refreshChoice() {
        checked = MosqueReportStore.enabled(context)
        earlierChoice = checked && !MosqueReportStore.publicBoundaryEnabled(context)
    }
    LifecycleResumeEffect(context) {
        refreshChoice()
        onPauseOrDispose { }
    }

    fun applyChoice(enabled: Boolean) {
        MosqueMetrics.setEnabled(context, enabled)
        refreshChoice()
        activity?.taskId?.let { FirstRunTimetableSession.sharingChangedInTask(it, checked) }
    }

    PrayerSettingsSwitch(
        title = title,
        checked = checked,
        modifier = modifier,
        summary = stringResource(R.string.mr_effect),
        onCheckedChange = { enabled ->
            if (enabled) showConsent = true else applyChoice(false)
        },
        summaryAction = { AppInfoButton(stringResource(R.string.mr_data_info), detail) },
    )
    if (earlierChoice) {
        PrayerSettingsLink(
            title = stringResource(R.string.mr_add_boundary_reports),
            onClick = { showConsent = true },
        )
    }
    if (showConsent) {
        ScrollableAppDialog(
            title = if (earlierChoice) stringResource(R.string.mr_add_boundary_reports) else title,
            confirmLabel = stringResource(if (earlierChoice) R.string.mr_add_boundary_reports else R.string.mr_enable_telemetry),
            secondaryLabel = stringResource(if (earlierChoice) R.string.mr_keep_previous_reports else R.string.mr_keep_telemetry_off),
            onConfirm = {
                applyChoice(true)
                showConsent = false
            },
            onDismissRequest = { showConsent = false },
        ) { Text(if (earlierChoice) stringResource(R.string.mr_boundary_agreement_detail) else detail) }
    }
}
