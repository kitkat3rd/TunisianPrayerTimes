package com.tunisianprayertimes.mosque

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tunisianprayertimes.GouvernoratRepository
import com.tunisianprayertimes.MethodPresentation
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.R
import com.tunisianprayertimes.SilenceScheduler
import com.tunisianprayertimes.adhan.AdhanSettings
import com.tunisianprayertimes.silence.SilenceWindow
import com.tunisianprayertimes.ui.MethodChooserSheet
import com.tunisianprayertimes.ui.AppStrongAccent
import com.tunisianprayertimes.ui.MethodQuestion
import com.tunisianprayertimes.ui.PrayerSettingsGroup
import com.tunisianprayertimes.ui.PrayerSettingsLink
import com.tunisianprayertimes.ui.pendingMethodQuestion
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** An example from the same enabled prayers and endpoint rules that the scheduler will use. */
@Composable
internal fun OnboardingPrayerWindow(firstRun: Boolean) {
    val context = LocalContext.current
    if (!PrefsManager.hasConfirmedPlace(context)) return
    val place = PrefsManager.getPlace(context)
    var methodRevision by remember(place) { mutableIntStateOf(0) }
    var methodChooserOpen by rememberSaveable { mutableStateOf(false) }
    val question by produceState<MethodQuestion?>(null, place, methodRevision) {
        value = withContext(Dispatchers.Default) {
            runCatching { pendingMethodQuestion(context) }.getOrNull()?.takeIf { it.hasChooser }
        }
    }
    val sample by produceState<SilenceWindow?>(null, place, methodRevision) {
        value = try {
            withContext(Dispatchers.Default) {
                val now = Instant.now()
                SilenceScheduler.planner(context, place).windows(now).firstOrNull { it.end > now }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }
    if (firstRun) {
        val name by produceState<String?>(null, place) {
            value = withContext(Dispatchers.IO) {
                val location = PrefsManager.getLocationSelection(context)
                location.placeName ?: location.name ?: if (place is com.tunisianprayertimes.place.PrayerPlace.Inm)
                    GouvernoratRepository.findDelegationById(context, location.delegationId)?.nomAr else null
            }
        }
        PrayerSettingsGroup {
            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(painterResource(R.drawable.ic_location), null, Modifier.size(22.dp), tint = AppStrongAccent)
                Column(Modifier.weight(1f)) {
                    Text(name ?: stringResource(R.string.first_run_place_title), fontWeight = FontWeight.Bold,
                        color = AppStrongAccent)
                    sample?.let { window ->
                        val zone = ZoneId.systemDefault()
                        Text(stringResource(R.string.first_run_window, AdhanSettings.prayerName(context, window.prayer),
                            clock.format(window.start.atZone(zone)), clock.format(window.end.atZone(zone))),
                            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("onboarding_silence_window"))
                    }
                }
                Icon(painterResource(R.drawable.ic_check), stringResource(R.string.first_run_complete),
                    Modifier.size(20.dp), tint = AppStrongAccent)
            }
        }
    } else sample?.let { window ->
        val phoneZone = ZoneId.systemDefault()
        val start = window.start.atZone(phoneZone)
        val end = window.end.atZone(phoneZone)
        val endLabel = if (start.toLocalDate() == end.toLocalDate()) clock.format(end) else dayAndClock.format(end)
        Text(
            stringResource(R.string.mosque_onboarding_window_example, AdhanSettings.prayerName(context, window.prayer),
                dayAndClock.format(start), endLabel),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.testTag("onboarding_silence_window"),
        )
    }
    question?.let { pending ->
        PrayerSettingsGroup {
            PrayerSettingsLink(
                title = stringResource(R.string.prayer_settings_calculation_title),
                summary = MethodPresentation.name(pending.defaults.preselected ?: pending.defaults.fallback),
                onClick = { methodChooserOpen = true },
            )
        }
        if (methodChooserOpen) {
            MethodChooserSheet(
                question = pending,
                onAnswered = {
                    methodChooserOpen = false
                    methodRevision++
                },
                onDismiss = { methodChooserOpen = false },
            )
        }
    }
}

private val dayAndClock = DateTimeFormatter.ofPattern("EEEE d MMMM، HH:mm", Locale.forLanguageTag("ar-TN-u-nu-latn"))
private val clock = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
