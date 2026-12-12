package com.tunisianprayertimes.ui

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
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
import com.tunisianprayertimes.place.PrayerPlace
import com.tunisianprayertimes.ui.theme.TextDark
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

private enum class LocationSetup {
    Ready, Requesting, Locating, PermissionDenied, NoFix, PreparingManual, ManualFailed, Provisional,
}

@Composable
internal fun OnboardingScreen(skipLocation: Boolean = false, onFinish: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val finish by rememberUpdatedState(onFinish)
    var setup by rememberSaveable { mutableStateOf(LocationSetup.Ready) }
    var pickerOpen by rememberSaveable { mutableStateOf(false) }
    var selection by rememberSaveable { mutableStateOf<FirstRunPlace?>(null) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        if (setup == LocationSetup.Requesting) {
            setup = if (grants.values.any { it } || DelegationLocator.hasLocationPermission(context)) {
                LocationSetup.Locating
            } else {
                LocationSetup.PermissionDenied
            }
        }
    }
    fun useLocation() {
        if (pickerOpen || (setup != LocationSetup.Ready && setup != LocationSetup.NoFix)) return
        if (DelegationLocator.hasLocationPermission(context)) {
            setup = LocationSetup.Locating
        } else {
            setup = LocationSetup.Requesting
            permission.launch(DelegationLocator.requestedPermissions)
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
    val step = if (skipLocation) LocationSetup.Provisional else setup
    LaunchedEffect(step, selection, skipLocation) {
        val choice = when (step) {
            LocationSetup.Locating -> prepareDetectedPlace(context)
            LocationSetup.PreparingManual -> selection?.let { prepareManualPlace(context, it) }
            LocationSetup.Provisional -> prepareProvisionalPlace(context)
            else -> return@LaunchedEffect
        }
        ensureActive()
        if (!skipLocation && setup != step) return@LaunchedEffect
        if (choice == null) {
            setup = if (step == LocationSetup.Locating) LocationSetup.NoFix else LocationSetup.ManualFailed
            return@LaunchedEffect
        }
        PrefsManager.completeFirstRun(
            context,
            choice,
            finishSilenceOffer = !skipLocation && choice is FirstRunPlaceChoice.Browse,
        )
        finish()
    }

    val title = stringResource(R.string.first_run_place_title)
    val recovery = step == LocationSetup.PermissionDenied || step == LocationSetup.NoFix ||
        step == LocationSetup.ManualFailed
    val status = when (step) {
        LocationSetup.Locating -> stringResource(R.string.onboarding_location_locating)
        LocationSetup.PermissionDenied -> stringResource(R.string.first_run_location_denied)
        LocationSetup.NoFix -> stringResource(R.string.location_lookup_failed)
        LocationSetup.ManualFailed -> stringResource(R.string.first_run_source_error)
        LocationSetup.PreparingManual -> selection?.name?.let { stringResource(R.string.first_run_preparing_city, it) }
            ?: stringResource(R.string.first_run_preparing)
        LocationSetup.Provisional -> stringResource(R.string.first_run_preparing)
        else -> null
    }
    Box(
        Modifier.fillMaxSize().background(AppBackground).safeDrawingPadding()
            .testTag("onboarding_place").semantics { paneTitle = title },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.widthIn(max = 504.dp).fillMaxWidth().firstRunEntrance()
                .verticalScroll(rememberScrollState()).animateContentSize(tween(210))
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FirstRunHeader(title = title, art = FirstRunArt.Place, locating = step == LocationSetup.Locating)
            if (status != null) {
                Text(
                    status,
                    color = TextDark,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth().testTag("onboarding_place_status")
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            val cityTag = "onboarding_choose_city"
            val cityLabel = stringResource(R.string.first_run_choose_city)
            if (step == LocationSetup.Ready || step == LocationSetup.Requesting || recovery) {
                Button(
                    onClick = if (recovery) ::chooseCity else ::useLocation,
                    enabled = step != LocationSetup.Requesting,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                        .testTag(if (recovery) cityTag else "onboarding_use_location"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppAccent),
                ) {
                    Text(
                        if (recovery) cityLabel else stringResource(R.string.first_run_use_location),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            if (step == LocationSetup.Ready || step == LocationSetup.Requesting || step == LocationSetup.Locating) {
                TextButton(
                    onClick = ::chooseCity,
                    modifier = Modifier.heightIn(min = 48.dp).testTag(cityTag),
                ) {
                    Text(cityLabel, color = AppStrongAccent)
                }
            }
            if (step == LocationSetup.NoFix || step == LocationSetup.ManualFailed) {
                TextButton(
                    onClick = {
                        if (step == LocationSetup.NoFix) useLocation() else setup = LocationSetup.PreparingManual
                    },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("onboarding_retry_place"),
                ) {
                    Text(stringResource(R.string.first_run_retry), color = AppStrongAccent)
                }
            }
            if (step == LocationSetup.Locating || recovery) {
                TextButton(
                    onClick = { setup = LocationSetup.Provisional },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("onboarding_choose_place_later"),
                ) {
                    Text(stringResource(R.string.first_run_show_provisional), color = AppStrongAccent)
                }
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
