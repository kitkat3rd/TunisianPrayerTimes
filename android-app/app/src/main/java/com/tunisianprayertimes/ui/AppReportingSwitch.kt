package com.tunisianprayertimes.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.tunisianprayertimes.FirstRunTimetableSession
import com.tunisianprayertimes.R
import com.tunisianprayertimes.mosque.MosqueMetrics
import com.tunisianprayertimes.mosque.MosqueReportStore

private enum class ReportingConsent { General, PublicBoundaries }

@Composable
internal fun AppReportingSwitch(modifier: Modifier = Modifier, compact: Boolean = false) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val title = stringResource(R.string.mr_participation)
    var checked by remember { mutableStateOf(MosqueReportStore.enabled(context)) }
    var sharesBoundaries by remember { mutableStateOf(MosqueReportStore.publicBoundaryEnabled(context)) }
    var consent by rememberSaveable { mutableStateOf<ReportingConsent?>(null) }
    fun refreshChoice() {
        checked = MosqueReportStore.enabled(context)
        sharesBoundaries = MosqueReportStore.publicBoundaryEnabled(context)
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

    if (compact) {
        TextButton(
            onClick = { if (checked) applyChoice(false) else consent = ReportingConsent.General },
            modifier = modifier.heightIn(min = 48.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
        ) {
            Text(
                stringResource(if (checked) R.string.mr_stop_telemetry else R.string.mr_share_statistics),
                color = PrayerSilencePalette.SecondaryText,
                fontSize = 12.sp, lineHeight = 17.sp,
                textAlign = TextAlign.Center,
            )
        }
    } else {
        PrayerSettingsSwitch(
            title = title,
            checked = checked,
            modifier = modifier,
            summary = stringResource(if (sharesBoundaries) R.string.mr_effect_with_boundaries else R.string.mr_effect),
            onCheckedChange = { enabled ->
                if (enabled) consent = ReportingConsent.General else applyChoice(false)
            },
            summaryAction = { AppInfoButton(stringResource(R.string.mr_data_info), stringResource(R.string.mr_data_detail)) },
        )
        if (checked && !sharesBoundaries) {
            PrayerSettingsLink(
                title = stringResource(R.string.mr_add_boundary_reports),
                onClick = { consent = ReportingConsent.PublicBoundaries },
            )
        }
    }
    if (consent != null) {
        val boundaries = consent == ReportingConsent.PublicBoundaries
        ScrollableAppDialog(
            title = if (boundaries) stringResource(R.string.mr_boundary_agreement_title) else title,
            confirmLabel = stringResource(if (boundaries) R.string.mr_add_boundary_reports else R.string.mr_enable_telemetry),
            secondaryLabel = stringResource(if (boundaries) R.string.mr_keep_previous_reports else R.string.mr_keep_telemetry_off),
            onConfirm = {
                if (boundaries) {
                    MosqueMetrics.enablePublicBoundaryReports(context)
                    refreshChoice()
                } else applyChoice(true)
                consent = null
            },
            onDismissRequest = { consent = null },
        ) {
            Text(stringResource(if (boundaries) R.string.mr_boundary_agreement_detail else R.string.mr_general_agreement_detail))
        }
    }
}
