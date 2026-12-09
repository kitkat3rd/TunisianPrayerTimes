package com.tunisianprayertimes.mosque

import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tunisianprayertimes.R
import com.tunisianprayertimes.SilenceAccessSettings
import com.tunisianprayertimes.ui.AppInfoButton
import com.tunisianprayertimes.ui.PrayerSettingsDivider
import com.tunisianprayertimes.ui.PrayerSettingsLink
import com.tunisianprayertimes.ui.calendarLocale
import com.tunisianprayertimes.wake.displayName
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private val noticeDateFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy", calendarLocale)
    .withDecimalStyle(DecimalStyle.STANDARD)

@Composable
internal fun rememberMosqueInterruption(): MosqueObservationInterruption? {
    val app = LocalContext.current.applicationContext
    return produceState<MosqueObservationInterruption?>(null, app) {
        callbackFlow {
            val unsubscribe = MosqueObservationInterruptions.observe(app) { trySend(Unit) }
            trySend(Unit)
            awaitClose { unsubscribe() }
        }.conflate().map { MosqueObservationInterruptions.pending(app) }
            .flowOn(Dispatchers.IO).collect { value = it }
    }.value
}

@Composable
internal fun MosqueInterruptionNotice(notice: MosqueObservationInterruption, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val occasion = listOfNotNull(notice.prayer?.displayName(context), notice.prayerDay?.format(noticeDateFormatter))
        .joinToString(" · ")
    OutlinedCard(modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 12.dp, end = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.mosque_interruption_title),
                    modifier = Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                IconButton(onClick = {
                    scope.launch(Dispatchers.IO) { MosqueObservationInterruptions.acknowledge(context, notice.id) }
                }) {
                    Icon(
                        painterResource(R.drawable.ic_close), stringResource(R.string.mosque_interruption_dismiss),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            if (occasion.isNotEmpty()) Text(occasion, style = MaterialTheme.typography.labelMedium)
            Text(
                stringResource(R.string.mosque_interruption_message),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(end = 8.dp),
            )
        }
        PrayerSettingsLink(
            title = stringResource(R.string.mosque_interruption_settings),
            onClick = { SilenceAccessSettings.openAppSettingsPage(context, MosqueSettingsActivity.setupIntent(context)) },
        )
    }
}

@Composable
internal fun rememberMosqueAutostartPage(): Intent? {
    val context = LocalContext.current
    return remember(context) { SilenceAccessSettings.backgroundAutostartPage(context) }
}

@Composable
internal fun MosqueBackgroundAutostartLink(autostart: Intent) {
    val context = LocalContext.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        PrayerSettingsLink(
            title = stringResource(R.string.mosque_background_autostart),
            onClick = { SilenceAccessSettings.openAppSettingsPage(context, autostart) },
            modifier = Modifier.weight(1f),
        )
        AppInfoButton(
            title = stringResource(R.string.mosque_background_autostart),
            text = stringResource(R.string.mosque_background_autostart_help, stringResource(R.string.app_name)),
        )
    }
}

@Composable
internal fun MosqueBackgroundSettingsLinks(
    autostart: Intent? = rememberMosqueAutostartPage(),
    batteryRestricted: Boolean = false,
) {
    val context = LocalContext.current
    val opensBatteryMenu = !batteryRestricted && SilenceAccessSettings.usesOnePlusBatteryManagement()
    if (autostart != null) {
        MosqueBackgroundAutostartLink(autostart)
        PrayerSettingsDivider()
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        val title = stringResource(R.string.mosque_battery_settings)
        PrayerSettingsLink(
            title = title,
            onClick = { SilenceAccessSettings.openAppBattery(context, preferOnePlusManagement = opensBatteryMenu) },
            modifier = Modifier.weight(1f),
            summary = if (batteryRestricted) stringResource(R.string.mosque_background_restricted) else null,
        )
        AppInfoButton(
            title = title,
            text = stringResource(if (opensBatteryMenu) R.string.mosque_battery_management_help
                else R.string.mosque_battery_guidance_body),
        )
    }
}
