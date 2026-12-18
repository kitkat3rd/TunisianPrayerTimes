package com.tunisianprayertimes.ui

import android.content.Context
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tunisianprayertimes.LauncherIcon
import com.tunisianprayertimes.ManualSilenceMode
import com.tunisianprayertimes.Prayer
import com.tunisianprayertimes.PrayerTimesRepository
import com.tunisianprayertimes.PrayerWakeConfig
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.R
import com.tunisianprayertimes.access.AppAccessSnapshot
import com.tunisianprayertimes.adhan.AdhanSettings
import com.tunisianprayertimes.mosque.MosqueFeedbackInvitation
import com.tunisianprayertimes.mosque.MosqueReadiness
import com.tunisianprayertimes.mosque.MosqueSettingsActivity
import com.tunisianprayertimes.mosque.presence.AutomaticSilenceMode
import com.tunisianprayertimes.ui.theme.BannerBg
import com.tunisianprayertimes.ui.theme.BannerStroke
import com.tunisianprayertimes.ui.theme.BannerText
import kotlinx.coroutines.delay

@Composable
internal fun ColumnScope.PrayerTab(
    activity: AppCompatActivity,
    tab: PrayerTabState,
    silence: MainSilenceState,
    schedule: MainSchedule,
    access: AppAccessSnapshot?,
    configuredMode: AutomaticSilenceMode?,
    alarms: List<PrayerWakeConfig>?,
    onEditWakeAlarm: (String) -> Unit,
    onPlaceRequired: () -> Unit,
) {
    val context = LocalContext.current
    PrayerHeader(tab, schedule)
    val question = tab.methodQuestion?.takeUnless { tab.placeProvisional }
    val confirmMethod: (@Composable () -> Unit)? = question?.let {
        { MethodConfirmation(tab, question) }
    }
    if (!tab.usesPlaceOnboarding) confirmMethod?.invoke()
    if (tab.placeProvisional) {
        val shownPlace = PrefsManager.getPlace(context)
        ProvisionalPlaceBanner {
            if (PrefsManager.confirmSuggestedPlace(context, shownPlace)) {
                tab.refreshPlace()
                schedule.reschedule()
            }
        }
    }
    MosqueFeedbackInvitation()

    // Wait for Android's answer before showing missing-access UI. Actions still check access at use.
    val hasDnd = access?.platform?.dnd != false
    val setupIssues = if (silence.autoRequested && !silence.autoEnabled) {
        listOf(R.string.mosque_waiting_for_place)
    } else access?.silenceIssues
    val midday = rememberMiddayPrayer(tab, silence, schedule.revision)
    val target = when {
        silence.manualActive && silence.draft.mode == ManualSilenceMode.UNTIL_PRAYER ->
            PrefsManager.activeManualSilencePrayer(context)
        silence.draft.target == Prayer.DHUHR -> midday
        else -> silence.draft.target
    }

    TodayNextPrayerCard(
        delegationId = tab.delegationId,
        browsingAnotherDate = tab.browsingAnotherDate,
        scheduleRevision = schedule.revision,
        silence = silence,
        manualTargetPrayer = target,
        hasDnd = hasDnd,
        configuredMode = configuredMode,
        setupIssues = setupIssues,
        onPlaceRequired = onPlaceRequired,
    )
    PrayerSettingsCard(
        delegationId = tab.delegationId,
        activity = activity,
        placeConfirmed = !tab.placeProvisional && PrefsManager.hasConfirmedPlace(context),
        timetableUncovered = !tab.methodChooserOpen && tab.settingsPage == null && !tab.locationPickerRequested,
        autoSilenceEnabled = silence.autoEnabled,
        onChooseLocation = { tab.locationPickerRequested = true },
        pendingMethodRow = if (tab.usesPlaceOnboarding) confirmMethod else null,
        selectedDate = tab.selectedDate,
        onSelectedDateChange = tab::selectDate,
        onConfigChanged = { schedule.reschedule(silenceEdit = it) },
        onEidChoiceApplied = {
            silence.refresh()
            schedule.requestRefresh()
        },
        silenceSetupIssues = setupIssues,
        onOpenSilenceSetup = {
            when {
                !PrefsManager.hasConfirmedPlace(context) -> onPlaceRequired()
                PrefsManager.isAutomaticSilenceRequested(context) ->
                    context.startActivity(MosqueSettingsActivity.setupIntent(context))
                else -> silence.changeAutoSilence(true, onPlaceRequired)
            }
        },
    )
    if (silence.manualOptionsOpen) {
        ManualSilenceOptionsSheet(
            silence = silence,
            hasDnd = hasDnd,
            hasExactAlarm = access?.platform?.exact != false,
            middayPrayer = midday,
            namedTargetPrayer = target,
            onPlaceRequired = onPlaceRequired,
        )
    }

    SunriseAndNightTimesCard(
        delegationId = tab.delegationId,
        selectedDate = tab.selectedDate,
        wakeAlarms = alarms,
        onEditWakeAlarm = onEditWakeAlarm,
    )
    Box(
        modifier = Modifier
            .align(Alignment.CenterHorizontally)
            .widthIn(max = 430.dp)
            .padding(vertical = 12.dp),
    ) {
        PrayerSettingsGroup {
            PrayerSettingsLink(
                title = stringResource(R.string.manual_silence_title),
                onClick = { silence.manualOptionsOpen = true },
            )
        }
    }

    tab.settingsPage?.let { page ->
        PrayerTabSettingsSheet(
            page = page,
            onPageChange = { tab.settingsPage = it },
            place = PrayerTimesRepository.place(context),
            selectedDate = calendarDateMillis(tab.selectedDate),
            onTimesChanged = {
                tab.refreshPlace()
                schedule.timesChanged(recheckReminders = true)
            },
            autoSilenceEnabled = silence.autoRequested,
            onAutoSilenceChange = { silence.changeAutoSilence(it, onPlaceRequired) },
            access = prayerSettingsAccess(context, access, silence, configuredMode, alarms),
            appearance = LocalAppAppearance.current.icon,
            onAppearanceChange = { LauncherIcon.choose(context, it) },
            onDismiss = { tab.settingsPage = null },
        )
    }
}

@Composable
private fun PrayerHeader(tab: PrayerTabState, schedule: MainSchedule) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LocationPickerCard(
            openRequested = tab.locationPickerRequested,
            onOpenRequestHandled = { tab.locationPickerRequested = false },
            onDelegationSelected = { delegation ->
                tab.selectDelegation(delegation)
                schedule.reschedule()
            },
            modifier = Modifier.weight(1f),
        )
        PrayerTabSettingsButton(onClick = { tab.settingsPage = PrayerTabSettingsPage.Overview })
    }
}

@Composable
private fun MethodConfirmation(tab: PrayerTabState, question: MethodQuestion) {
    val context = LocalContext.current
    MethodConfirmBanner(
        question = question,
        compact = tab.usesPlaceOnboarding,
        onChoose = {
            if (question.hasChooser) tab.methodChooserOpen = true
            else tab.settingsPage = PrayerTabSettingsPage.Calculation
        },
        onConfirm = {
            answerMethodQuestion(context, question, methodId = null, asrShadow = null)
            tab.answerMethod()
        },
    )
}

@Composable
internal fun PrayerMethodChooser(tab: PrayerTabState, schedule: MainSchedule) {
    val question = tab.methodQuestion ?: return
    if (tab.methodChooserOpen) {
        MethodChooserSheet(
            question = question,
            onAnswered = {
                tab.answerMethod()
                schedule.timesChanged(recheckReminders = false)
            },
            onDismiss = { tab.methodChooserOpen = false },
        )
    }
}

/** Manual silence calls the upcoming midday prayer Jumu'a on Fridays. */
@Composable
private fun rememberMiddayPrayer(tab: PrayerTabState, silence: MainSilenceState, revision: Int): Prayer {
    val context = LocalContext.current
    var middayRevision by remember { mutableIntStateOf(0) }
    val next = remember(silence.draft.mode, silence.manualActive, tab.delegationId, tab.today, revision, middayRevision) {
        if (silence.draft.mode == ManualSilenceMode.UNTIL_PRAYER && !silence.manualActive) {
            nextManualSilenceOccurrence(context, Prayer.DHUHR)
        } else null
    }
    LaunchedEffect(next) {
        if (next != null) {
            delay((next.at.toEpochMilli() - System.currentTimeMillis()).coerceAtLeast(1L))
            middayRevision++
        }
    }
    return next?.prayer ?: Prayer.DHUHR
}

private fun prayerSettingsAccess(
    context: Context,
    access: AppAccessSnapshot?,
    silence: MainSilenceState,
    mode: AutomaticSilenceMode?,
    alarms: List<PrayerWakeConfig>?,
): PrayerSettingsAccess {
    val issue = firstPrayerSilenceIssue(access?.silenceIssues)
    return PrayerSettingsAccess(
        silenceSetupIssue = issue,
        silenceStatus = when {
            !silence.autoRequested -> null
            !silence.autoEnabled -> R.string.mosque_waiting_for_place
            access?.silenceIssues == null -> R.string.mosque_setup_checking
            issue != null && mode == AutomaticSilenceMode.TIME_AND_MOSQUE &&
                MosqueReadiness.locationIssue(issue) -> R.string.prayer_silence_location_fallback
            issue != null -> R.string.prayer_silence_waiting_for_setup
            else -> null
        },
        offerBatteryHelp = access?.platform?.batteryExempt == false &&
            (silence.autoEnabled || alarms.orEmpty().any { it.enabled } || AdhanSettings.enabledPrayers(context).isNotEmpty()),
    )
}

/** «تأكيد الموقع» (6.8): the place a skipped first run chose, until the user confirms it or picks another. */
@Composable
private fun ProvisionalPlaceBanner(onConfirm: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(BannerBg)
            .border(1.dp, BannerStroke, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("provisional_place_banner"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = stringResource(R.string.today_provisional_times),
            fontSize = 15.sp, fontWeight = FontWeight.Bold, color = BannerText,
        )
        TextButton(onClick = onConfirm, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.location_confirm_title), color = AppStrongAccent, fontWeight = FontWeight.SemiBold)
        }
    }
}
