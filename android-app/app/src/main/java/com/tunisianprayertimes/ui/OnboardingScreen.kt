package com.tunisianprayertimes.ui

import android.content.Context
import android.content.Intent
import android.location.LocationManager
import android.net.Uri
import android.provider.Settings
import androidx.core.location.LocationManagerCompat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tunisianprayertimes.CitySearch
import com.tunisianprayertimes.DelegationLocationResult
import com.tunisianprayertimes.DelegationLocator
import com.tunisianprayertimes.FirstRunPlaceChoice
import com.tunisianprayertimes.Gouvernorat
import com.tunisianprayertimes.GouvernoratRepository
import com.tunisianprayertimes.Locality
import com.tunisianprayertimes.LocalityPickerCatalog
import com.tunisianprayertimes.LocalityRepository
import com.tunisianprayertimes.PlaceCatalogue
import com.tunisianprayertimes.PlaceResolution
import com.tunisianprayertimes.PrayerTimesRepository
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.R
import com.tunisianprayertimes.SilenceAccessSettings
import com.tunisianprayertimes.mosque.presence.AutomaticSilenceMode
import com.tunisianprayertimes.place.PrayerPlace
import com.tunisianprayertimes.ui.theme.TextDark
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private enum class LocationSetup {
    Ready, Requesting, Locating, PermissionDenied, NoFix, PreparingManual, ManualFailed, Provisional,
}

@Composable
internal fun OnboardingScreen(skipLocation: Boolean = false, onFinish: () -> Unit) {
    FirstRunPlaceSetup(skipLocation = skipLocation, onFinish = onFinish)
}

@Composable
internal fun FirstRunPlaceSetup(
    skipLocation: Boolean = false,
    inPermissions: Boolean = false,
    silenceMode: AutomaticSilenceMode? = null,
    temporaryTimes: State<Boolean>? = null,
    onFinish: () -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val finish by rememberUpdatedState(onFinish)
    var setup by rememberSaveable { mutableStateOf(LocationSetup.Ready) }
    var pickerOpen by rememberSaveable { mutableStateOf(false) }
    var selection by rememberSaveable { mutableStateOf<FirstRunPlace?>(null) }
    val activityContext = LocalContext.current
    fun locationEnabled() = LocationManagerCompat.isLocationEnabled(context.getSystemService(LocationManager::class.java))
    fun resumeLookup() {
        if (setup != LocationSetup.Requesting || temporaryTimes?.value == true) return
        setup = when {
            !DelegationLocator.hasLocationPermission(context) -> LocationSetup.PermissionDenied
            inPermissions && !locationEnabled() -> LocationSetup.NoFix
            else -> LocationSetup.Locating
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { resumeLookup() }
    val settings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { resumeLookup() }
    fun useLocation() {
        if (pickerOpen || temporaryTimes?.value == true || setup !in listOf(LocationSetup.Ready, LocationSetup.NoFix, LocationSetup.PermissionDenied)) return
        val denied = setup == LocationSetup.PermissionDenied
        val granted = DelegationLocator.hasLocationPermission(context)
        setup = LocationSetup.Requesting
        try {
            when {
                !granted && denied -> settings.launch(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null)))
                !granted -> permission.launch(DelegationLocator.requestedPermissions)
                inPermissions && !locationEnabled() -> settings.launch(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                else -> setup = LocationSetup.Locating
            }
        } catch (_: RuntimeException) {
            setup = if (granted) LocationSetup.NoFix else LocationSetup.PermissionDenied
            SilenceAccessSettings.openAppSettingsPage(activityContext, Intent(Settings.ACTION_SETTINGS))
        }
    }

    fun chooseCity() {
        // A result already on its way back from the provider must give way to the picker.
        if (setup == LocationSetup.Requesting || setup == LocationSetup.Locating) setup = LocationSetup.Ready
        pickerOpen = true
    }

    fun prepareSelection(place: FirstRunPlace) {
        selection = place
        pickerOpen = false
        setup = LocationSetup.PreparingManual
    }

    // An explicit city-picker link opens the regular picker without asking for location.
    fun currentStep() = if (skipLocation || temporaryTimes?.value == true) LocationSetup.Provisional else setup
    val step = currentStep()
    LaunchedEffect(step, selection, skipLocation) {
        val choice = when (step) {
            LocationSetup.Locating -> withTimeoutOrNull(20_000L) { prepareDetectedPlace(context) }
            LocationSetup.PreparingManual -> selection?.let { prepareManualPlace(context, it) }
            LocationSetup.Provisional -> prepareProvisionalPlace(context)
            else -> return@LaunchedEffect
        }
        ensureActive()
        // The footer tap can land between a GPS callback and the next composition.
        // Re-read the same state the button just wrote before committing any result.
        if (step != currentStep()) return@LaunchedEffect
        if (choice == null) {
            setup = if (step == LocationSetup.Locating) LocationSetup.NoFix else LocationSetup.ManualFailed
            return@LaunchedEffect
        }
        val saved = PrefsManager.completeFirstRun(
            context,
            choice,
            finishSilenceOffer = !skipLocation &&
                (choice is FirstRunPlaceChoice.Browse || inPermissions && silenceMode == null),
        )
        if (!saved && inPermissions) {
            if (choice is FirstRunPlaceChoice.Browse) PrefsManager.declineFirstRunSilence(context)
            else PrefsManager.choosePlaceForFeature(context, choice)
        }
        finish()
    }

    val title = stringResource(R.string.first_run_place_title)
    // Keep the form in place while the system permission dialog is on top.
    val form = if (step == LocationSetup.Requesting) LocationSetup.Ready else step
    val options: @Composable () -> Unit = {
        val useLocationLabel = if (silenceMode == AutomaticSilenceMode.TIME_AND_MOSQUE &&
            !DelegationLocator.hasLocationPermission(context)
        ) {
            R.string.mosque_allow_precise
        } else R.string.first_run_use_location
        val rise = with(LocalDensity.current) { 8.dp.roundToPx() }
        Box(Modifier.fillMaxWidth()) {
            AnimatedContent(
                targetState = form,
                transitionSpec = {
                    (fadeIn(tween(180, easing = LinearOutSlowInEasing), initialAlpha = 0.65f) +
                        slideInVertically(tween(220, easing = LinearOutSlowInEasing)) { rise })
                        .togetherWith(ExitTransition.None)
                        .using(SizeTransform(clip = false) { _, _ -> tween(220) })
                },
                contentAlignment = Alignment.TopCenter,
                label = "Place selection",
            ) { shown ->
                val active = shown == form
                PlaceOptions(
                    shown, selection?.name, active, requesting = step == LocationSetup.Requesting,
                    inPermissions = inPermissions, useLocationLabel = useLocationLabel,
                    enableLocation = inPermissions && !locationEnabled(),
                    onUseLocation = ::useLocation, onChoose = ::chooseCity,
                    onRetry = {
                        if (step == LocationSetup.NoFix) useLocation() else setup = LocationSetup.PreparingManual
                    },
                    onLater = { setup = LocationSetup.Provisional },
                )
            }
        }
    }
    if (inPermissions) {
        val density = LocalDensity.current
        val height = with(density) { LocalWindowInfo.current.containerSize.height.toDp() }
        val illustrated = if (silenceMode == null) firstRunArtFits()
            else height >= 700.dp && density.fontScale <= 1.35f
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (illustrated) FirstRunIllustration(FirstRunArt.Place, step == LocationSetup.Locating)
            if (silenceMode != null) {
                Text(title, color = AppStrongAccent, fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 4.dp))
            }
            options()
        }
    } else {
        Box(
            Modifier.fillMaxSize().background(AppBackground).safeDrawingPadding()
                .testTag("onboarding_place").semantics { paneTitle = title },
            contentAlignment = Alignment.Center,
        ) {
            Column(
                // Keep the viewport full height while recovery actions animate in.
                Modifier.widthIn(max = 504.dp).fillMaxSize().firstRunEntrance()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
            ) {
                FirstRunHeader(title = title, art = FirstRunArt.Place, locating = step == LocationSetup.Locating)
                options()
            }
        }
    }
    if (pickerOpen && !skipLocation) {
        FirstRunPicker(
            onDismiss = { pickerOpen = false },
            onLocality = { prepareSelection(FirstRunPlace.Local(it.id, it.manualReferenceId, it.name)) },
            onCity = { prepareSelection(FirstRunPlace.City(it.ref.id, PlaceResolution.catalogueLabel(it))) },
        )
    }
}

@Composable
private fun PlaceOptions(
    step: LocationSetup,
    placeName: String?,
    active: Boolean,
    requesting: Boolean,
    inPermissions: Boolean,
    useLocationLabel: Int,
    enableLocation: Boolean,
    onUseLocation: () -> Unit,
    onChoose: () -> Unit,
    onRetry: () -> Unit,
    onLater: () -> Unit,
) {
    val recovery = step == LocationSetup.PermissionDenied || step == LocationSetup.NoFix ||
        step == LocationSetup.ManualFailed
    val status = when (step) {
        LocationSetup.Locating -> stringResource(R.string.onboarding_location_locating)
        LocationSetup.PermissionDenied -> stringResource(R.string.first_run_location_denied)
        LocationSetup.NoFix -> if (enableLocation) null else stringResource(R.string.location_lookup_failed)
        LocationSetup.ManualFailed -> stringResource(R.string.first_run_source_error)
        LocationSetup.PreparingManual -> placeName?.let { stringResource(R.string.first_run_preparing_city, it) }
            ?: stringResource(R.string.first_run_preparing)
        LocationSetup.Provisional -> stringResource(R.string.first_run_preparing)
        else -> null
    }
    // Outgoing buttons must stop accepting taps and leave the accessibility tree immediately.
    Column(
        Modifier.fillMaxWidth().then(if (active) Modifier else Modifier.alpha(0f).clearAndSetSemantics { }),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (status != null) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // The pin supplies the progress cue while it fits above the controls.
                if (!recovery && firstRunMotionEnabled() &&
                    (inPermissions || step != LocationSetup.Locating || !firstRunArtFits())
                ) {
                    CircularProgressIndicator(
                        Modifier.size(16.dp).clearAndSetSemantics { }, color = AppAccent, strokeWidth = 2.dp,
                    )
                }
                Text(
                    status,
                    color = TextDark,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f).testTag("onboarding_place_status")
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
        val cityTag = "onboarding_choose_city"
        val cityLabel = stringResource(R.string.first_run_choose_city)
        if (step == LocationSetup.Ready || recovery) {
            Button(
                onClick = if (recovery && !inPermissions) onChoose else onUseLocation,
                enabled = active && !requesting,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                    .testTag(when {
                        recovery && !inPermissions -> cityTag
                        step == LocationSetup.NoFix -> "onboarding_retry_place"
                        else -> "onboarding_use_location"
                    }),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AppAccent),
            ) {
                Text(
                    when {
                        recovery && !inPermissions -> cityLabel
                        step == LocationSetup.PermissionDenied -> stringResource(R.string.prayer_open_app_settings)
                        step == LocationSetup.NoFix && enableLocation -> stringResource(R.string.mosque_location_settings)
                        step == LocationSetup.NoFix -> stringResource(R.string.first_run_retry)
                        else -> stringResource(useLocationLabel)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
            }
        }
        if (inPermissions) return@Column
        if (step == LocationSetup.Ready || step == LocationSetup.Locating) {
            TextButton(
                onClick = onChoose,
                enabled = active,
                modifier = Modifier.heightIn(min = 48.dp).testTag(cityTag),
            ) {
                Text(cityLabel, color = AppStrongAccent)
            }
        }
        if (step == LocationSetup.NoFix || step == LocationSetup.ManualFailed) {
            TextButton(
                onClick = onRetry,
                enabled = active,
                modifier = Modifier.heightIn(min = 48.dp).testTag("onboarding_retry_place"),
            ) {
                Text(stringResource(R.string.first_run_retry), color = AppStrongAccent)
            }
        }
        if (step == LocationSetup.Locating || recovery) {
            TextButton(
                onClick = onLater,
                enabled = active && !requesting,
                modifier = Modifier.heightIn(min = 48.dp).testTag("onboarding_choose_place_later"),
            ) {
                Text(stringResource(R.string.first_run_show_provisional), color = AppStrongAccent)
            }
        }
    }
}

private suspend fun prepareDetectedPlace(context: Context): FirstRunPlaceChoice? {
    return try {
        val (place, choice) = when (val result = DelegationLocator.detectNearestDelegation(context)) {
            is DelegationLocationResult.Success ->
                PrayerPlace.Inm(result.delegation.id) to FirstRunPlaceChoice.Gps(result)
            is DelegationLocationResult.Abroad ->
                result.place to FirstRunPlaceChoice.Abroad(result.place, result.label, fromGps = true)
            else -> return null
        }
        withContext(Dispatchers.Default) { PrayerTimesRepository.warm(context, place) }
        choice
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }
}

private suspend fun prepareManualPlace(context: Context, selected: FirstRunPlace): FirstRunPlaceChoice? {
    return try {
        val choice = withContext(Dispatchers.IO) { selected.resolve(context) } ?: return null
        val place = when (choice) {
            is FirstRunPlaceChoice.Local -> PrayerPlace.Inm(choice.locality.delegationId)
            is FirstRunPlaceChoice.Abroad -> choice.place
            else -> return null
        }
        withContext(Dispatchers.Default) { PrayerTimesRepository.warm(context, place) }
        choice
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }
}

private suspend fun prepareProvisionalPlace(context: Context): FirstRunPlaceChoice.Browse {
    val (place, label) = withContext(Dispatchers.IO) {
        runCatching { PlaceResolution.provisionalPlace(context) }
            .getOrElse { PrayerPlace.Inm(PlaceResolution.TUNIS_DELEGATION_ID) to null }
    }
    withContext(Dispatchers.Default) { runCatching { PrayerTimesRepository.warm(context, place) } }
    return FirstRunPlaceChoice.Browse(place, label)
}

@Composable
internal fun FirstRunPicker(onDismiss: () -> Unit, onLocality: (Locality) -> Unit, onCity: (PlaceCatalogue.Row) -> Unit) {
    val context = LocalContext.current
    var attempt by remember { mutableIntStateOf(0) }
    var localLoading by remember { mutableStateOf(true) }
    var cityLoading by remember { mutableStateOf(true) }
    var governors by remember { mutableStateOf(emptyList<Gouvernorat>()) }
    var catalog by remember { mutableStateOf(LocalityPickerCatalog.empty) }
    var cities by remember { mutableStateOf(CitySearch.Index.EMPTY) }
    LaunchedEffect(attempt) {
        localLoading = true
        try {
            val result = withContext(Dispatchers.IO) {
                GouvernoratRepository.loadAll(context) to LocalityRepository.preparePicker(context, GouvernoratRepository.loadAllDelegations(context))
            }
            governors = result.first
            catalog = result.second
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            catalog = LocalityPickerCatalog.empty
        } finally { localLoading = false }
    }
    LaunchedEffect(attempt) {
        cityLoading = true
        try {
            cities = withContext(Dispatchers.IO) { PlaceCatalogue.get(context).pickerIndex }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            cities = CitySearch.Index.EMPTY
        } finally { cityLoading = false }
    }
    val missingSource = (!localLoading && catalog.groups.isEmpty()) || (!cityLoading && cities.isEmpty)
    LocalityPickerSheet(
        catalog = catalog, gouvernorats = governors, selectedId = "", onDismiss = onDismiss, onSelect = onLocality,
        cities = cities, onSelectCity = onCity, loading = localLoading, citiesLoading = cityLoading,
        onRetrySources = if (missingSource) ({ attempt++ }) else null,
    )
}
