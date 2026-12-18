package com.tunisianprayertimes.ui

import android.content.Context
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.tunisianprayertimes.MainTabNavigation
import com.tunisianprayertimes.MainTabRequests
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.access.AppAccessLayout
import com.tunisianprayertimes.mosque.MosqueSilenceSettings
import com.tunisianprayertimes.mosque.presence.AutomaticSilenceMode

@Composable
internal fun MainScreen(activity: AppCompatActivity, request: MainTabRequests.Request) {
    val context = LocalContext.current
    var destination by rememberSaveable {
        mutableStateOf(requestedMainTab(request.destination) ?: MainDestination.Today)
    }
    LaunchedEffect(request.sequence, request.destination) {
        requestedMainTab(request.destination)?.let { destination = it }
    }

    // Only ordinary Prayer entry runs setup. Notifications can open their own tab or the city picker.
    var firstRunStep by remember { mutableStateOf(pendingFirstRunStep(context)) }
    fun refreshFirstRun() {
        firstRunStep = pendingFirstRunStep(context)
    }
    if (firstRunStep != null) {
        DisposableEffect(context) {
            val unsubscribe = PrefsManager.observeFirstRunDecisions(context, ::refreshFirstRun)
            refreshFirstRun()
            onDispose { unsubscribe() }
        }
    }
    var handledPickerSequence by rememberSaveable { mutableIntStateOf(-1) }
    var deferSilenceOffer by rememberSaveable { mutableStateOf(false) }
    val directedPicker = request.destination == MainTabNavigation.DESTINATION_PRAYERS &&
        request.prayersAction == MainTabNavigation.PRAYERS_ACTION_CHOOSE_PLACE &&
        handledPickerSequence != request.sequence
    val isToday = destination == MainDestination.Today
    LaunchedEffect(destination) {
        if (!isToday && !directedPicker) deferSilenceOffer = false
    }
    if (isToday && (firstRunStep == FirstRunStep.Place || directedPicker && PrefsManager.isFirstLaunch(context))) {
        OnboardingScreen(skipLocation = directedPicker, onFinish = ::refreshFirstRun)
        return
    }
    if (isToday && !directedPicker && !deferSilenceOffer && firstRunStep == FirstRunStep.Silence) {
        FirstRunSilenceScreen(onContinue = ::refreshFirstRun)
        return
    }

    val prayerTab = rememberPrayerTabState(isToday)
    LaunchedEffect(request.destination, request.sequence) {
        if (directedPicker) {
            prayerTab.locationPickerRequested = true
            deferSilenceOffer = true
            handledPickerSequence = request.sequence
        }
        if (request.destination == MainTabNavigation.DESTINATION_WORSHIP) {
            when (request.worshipAction) {
                MainTabNavigation.WORSHIP_ACTION_FASTING -> FastingRequests.sheet = true
                MainTabNavigation.WORSHIP_ACTION_SUHOOR -> FastingRequests.suhoor = true
                MainTabNavigation.WORSHIP_ACTION_REMEMBRANCE -> RemembranceRequests.sheet = true
            }
        }
    }
    MainTabs(activity, request, prayerTab, destination, onSelect = { destination = it })
}

@Composable
private fun MainTabs(
    activity: AppCompatActivity,
    request: MainTabRequests.Request,
    prayerTab: PrayerTabState,
    destination: MainDestination,
    onSelect: (MainDestination) -> Unit,
) {
    val context = LocalContext.current
    val silence = rememberMainSilenceState()
    val schedule = rememberMainSchedule(silence, prayerTab::refreshPlace)
    val mode = remember(schedule.revision) { MosqueSilenceSettings.mode(context) }
    val access = rememberMainAccess(schedule, silence, mode, prayerTab.placeProvisional)
    val alarms = rememberWakeAlarmsState(request.sequence, schedule) { onSelect(MainDestination.Today) }
    var needsPlace by rememberSaveable(request.sequence, destination) { mutableStateOf(false) }
    val onPlaceRequired = { needsPlace = true }
    MainTabWarmUp(destination)

    silence.manualIssue?.let { issue ->
        ManualSilenceIssueDialog(issue, onDismiss = { silence.manualIssue = null })
    }
    AppAccessLayout(
        showMosqueInterruption = destination == MainDestination.Today && silence.autoEnabled &&
            mode == AutomaticSilenceMode.TIME_AND_MOSQUE,
    ) {
        MainTabLayout(
            activity = activity,
            request = request,
            destination = destination,
            onSelect = onSelect,
            showAddAlarm = alarms.showAddButton,
            onAddAlarm = { alarms.quickAddVisible = true },
            today = {
                PrayerTab(
                    activity = activity,
                    tab = prayerTab,
                    silence = silence,
                    schedule = schedule,
                    access = access,
                    configuredMode = mode,
                    alarms = alarms.stored,
                    onEditWakeAlarm = { id ->
                        alarms.editFromTimeline(id) { onSelect(MainDestination.Alarms) }
                    },
                    onPlaceRequired = onPlaceRequired,
                )
            },
            alarms = {
                WakeAlarmTab(
                    activity = activity,
                    delegationId = prayerTab.delegationId,
                    exactAlarmsAllowed = access?.platform?.exact != false,
                    state = alarms,
                    onPlaceRequired = onPlaceRequired,
                )
            },
            worship = { WorshipPage(placeRevision = prayerTab.delegationId) },
        )
        PrayerMethodChooser(prayerTab, schedule)
        WakeAlarmEditor(activity, alarms, prayerTab.delegationId, schedule.revision, onPlaceRequired)
    }
    if (needsPlace) {
        PrayerPlaceRequiredDialog(onPlaceConfirmed = schedule::requestRefresh) { needsPlace = false }
    }
}

private enum class FirstRunStep { Place, ProvisionalPlace, Silence }

private fun pendingFirstRunStep(context: Context): FirstRunStep? = when {
    PrefsManager.isFirstRunSilencePending(context) ->
        if (PrefsManager.isFirstLaunch(context) || PrefsManager.hasConfirmedPlace(context)) {
            FirstRunStep.Silence
        } else FirstRunStep.ProvisionalPlace
    PrefsManager.isFirstLaunch(context) -> FirstRunStep.Place
    else -> null
}
