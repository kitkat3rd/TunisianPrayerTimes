package com.tunisianprayertimes.mosque

import android.content.Context
import android.os.SystemClock
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.R
import com.tunisianprayertimes.mosque.presence.AutomaticSilenceMode
import com.tunisianprayertimes.ui.AppInfoButton
import com.tunisianprayertimes.ui.AppStrongAccent
import com.tunisianprayertimes.ui.PrayerSettingsGroup
import com.tunisianprayertimes.ui.PrayerSettingsLink
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

private typealias Receipt = MosqueReportDelivery.Receipt

@Composable
internal fun ReceiptList() {
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    var revision by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf("") }
    var replyTo by remember { mutableStateOf<Receipt?>(null) }
    var reply by rememberSaveable { mutableStateOf("") }
    val items by
        produceState<List<Receipt>>(emptyList(), revision) {
            value = withContext(Dispatchers.IO) { MosqueReportDelivery.receipts(c) }
        }
    val labels = stringArrayResource(R.array.mr_states)
    fun update(item: Receipt, withdraw: Boolean) {
        busy = true
        error = false
        info = ""
        scope.launch {
            val result =
                withContext(Dispatchers.IO) {
                    runCatching { MosqueReportDelivery.updateReceipt(c, item, withdraw) }
                }
            busy = false
            result
                .onSuccess {
                    info =
                        listOf(it.optString("reason"), it.optString("version"))
                            .filter(String::isNotBlank)
                            .joinToString(" · ")
                    revision++
                }
                .onFailure { error = true }
        }
    }
    if (items.isEmpty()) Text(stringResource(R.string.mr_empty))
    if (error) Text(stringResource(R.string.mr_error), color = MaterialTheme.colorScheme.error)
    if (info.isNotBlank()) Text(info)
    for (item in items) {
        val label =
            when (item.kind) {
                "walk" -> R.string.mr_shared_walk
                "missing" -> R.string.mr_missing
                "boundary" -> R.string.mr_boundary
                else -> R.string.mr_outcome_report
            }
        Text(
            stringResource(label) +
                " · " +
                labels.getOrElse(receiptStates.indexOf(item.status)) { item.status }
        )
        Text(item.id.take(8), style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(enabled = !busy, onClick = { update(item, false) }) {
                Text(stringResource(R.string.mr_refresh))
            }
            if (item.status == "held")
                TextButton(
                    enabled = !busy,
                    onClick = {
                        replyTo = item
                        reply = ""
                    },
                ) {
                    Text(stringResource(R.string.mr_answer))
                }
            if (item.status in setOf("queued", "received", "held"))
                TextButton(enabled = !busy, onClick = { update(item, true) }) {
                    Text(stringResource(R.string.mr_withdraw))
                }
        }
        HorizontalDivider()
    }
    val target = replyTo
    if (target != null)
        AlertDialog(
            onDismissRequest = { replyTo = null },
            title = { Text(stringResource(R.string.mr_answer)) },
            text = {
                OutlinedTextField(
                    reply,
                    { reply = it.take(240) },
                    label = { Text("توضيح لفريق المراجعة") },
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !busy && reply.isNotBlank(),
                    onClick = {
                        val answer = reply.trim()
                        scope.launch {
                            busy = true
                            val accepted =
                                withContext(Dispatchers.IO) {
                                    runCatching {
                                            MosqueReportDelivery.request(
                                                    "/v1/tickets/" + target.id,
                                                    "PATCH",
                                                    JSONObject().put("reply", answer),
                                                    target.secret,
                                                )
                                                .first in 200..299
                                        }
                                        .getOrDefault(false)
                                }
                            busy = false
                            if (accepted) {
                                replyTo = null
                                update(target, false)
                            } else error = true
                        }
                    },
                ) {
                    Text(stringResource(R.string.mr_send))
                }
            },
            dismissButton = {
                TextButton(onClick = { replyTo = null }) {
                    Text(stringResource(R.string.mosque_cancel))
                }
            },
        )
}

@Composable
internal fun FieldReportForm(review: (JSONObject, Long) -> Unit) {
    val c = LocalContext.current
    var marker by remember { mutableStateOf(MosqueFieldTrial.read(c)?.toString()) }
    val action = Modifier.fillMaxWidth().heightIn(min = 52.dp)
    if (marker == null) {
        var status by remember { mutableStateOf<Int?>(null) }
        val scope = rememberCoroutineScope()
        LifecycleResumeEffect(c) {
            val job = scope.launch {
                status = withContext(Dispatchers.IO) {
                    when {
                        !PrefsManager.isEnabled(c) || MosqueSilenceSettings.mode(c) != AutomaticSilenceMode.TIME_AND_MOSQUE -> R.string.mr_trial_off
                        !MosqueReadiness.ready(c) -> R.string.mr_trial_incomplete
                        !MosqueSilenceMonitor.canObserve(c) -> R.string.mr_trial_window
                        else -> null
                    }
                }
            }
            onPauseOrDispose { job.cancel() }
        }
        status?.let { message ->
            PrayerSettingsGroup {
                Text(stringResource(message), Modifier.padding(16.dp))
                if (message != R.string.mr_trial_window)
                    PrayerSettingsLink(stringResource(R.string.mr_trial_setup), {
                        c.startActivity(MosqueSettingsActivity.enableIntent(c, AutomaticSilenceMode.TIME_AND_MOSQUE))
                    })
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.mr_mark_crossing), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            AppInfoButton(stringResource(R.string.mr_field), stringResource(R.string.mr_field_notice))
        }
        Button(
            modifier = action, shape = RoundedCornerShape(16.dp),
            onClick = {
                MosqueFieldTrial.begin(c, false)
                marker = MosqueFieldTrial.read(c)?.toString()
            }
        ) {
            Text(stringResource(R.string.mr_field_enter))
        }
        OutlinedButton(
            modifier = action, shape = RoundedCornerShape(16.dp),
            onClick = {
                MosqueFieldTrial.begin(c, true)
                marker = MosqueFieldTrial.read(c)?.toString()
            }
        ) {
            Text(stringResource(R.string.mr_field_pass))
        }
    } else {
        val trial = JSONObject(marker!!)
        val awaitingExit = !trial.has("exit") && !trial.optBoolean("pass")
        val marked = when {
            trial.optBoolean("pass") -> R.string.mr_marked_pass
            trial.has("exit") -> R.string.mr_marked_exit
            else -> R.string.mr_marked_entry
        }
        PrayerSettingsGroup {
            Text(stringResource(marked), Modifier.padding(16.dp), style = MaterialTheme.typography.titleMedium, color = AppStrongAccent)
        }
        if (awaitingExit)
            Button(
                modifier = action, shape = RoundedCornerShape(16.dp),
                onClick = {
                    MosqueFieldTrial.exit(c)
                    marker = MosqueFieldTrial.read(c)?.toString()
                }
            ) {
                Text(stringResource(R.string.mr_field_exit))
            }
        val finish = {
            val t = MosqueFieldTrial.read(c)
            if (t == null) marker = null
            else {
                review(MosqueFieldTrialEvidence.report(t, SystemClock.elapsedRealtime()), t.getLong("created"))
            }
        }
        if (awaitingExit)
            OutlinedButton(onClick = finish, modifier = action, shape = RoundedCornerShape(16.dp)) { Text(stringResource(R.string.mr_field_finish)) }
        else Button(onClick = finish, modifier = action, shape = RoundedCornerShape(16.dp)) { Text(stringResource(R.string.mr_field_finish)) }
        TextButton(
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                MosqueFieldTrial.discard(c, trial.getLong("created"))
                marker = null
            }
        ) {
            Text(stringResource(R.string.mosque_cancel))
        }
    }
}
