package com.tunisianprayertimes.ui

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tunisianprayertimes.AnalyticsTracker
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

private enum class LocationSetup { Start, Requesting, Locating, Provisional }

@Composable
internal fun OnboardingScreen(skipLocation: Boolean = false, onFinish: () -> Unit) {
    val context = LocalContext.current
    val finish by rememberUpdatedState(onFinish)
    var setup by rememberSaveable { mutableStateOf(LocationSetup.Start) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        if (setup == LocationSetup.Requesting) {
            setup = if (grants.values.any { it }) LocationSetup.Locating else LocationSetup.Provisional
        }
    }

    // An explicit city-picker link opens the regular picker without asking for location.
    val step = if (skipLocation) LocationSetup.Provisional else setup
    LaunchedEffect(step) {
        val choice = when (step) {
            LocationSetup.Start -> {
                if (DelegationLocator.hasLocationPermission(context)) {
                    setup = LocationSetup.Locating
                } else {
                    setup = LocationSetup.Requesting
                    permission.launch(DelegationLocator.requestedPermissions)
                }
                return@LaunchedEffect
            }
            LocationSetup.Requesting -> return@LaunchedEffect
            LocationSetup.Locating -> {
                val detected = prepareDetectedPlace(context)
                ensureActive()
                if (setup != LocationSetup.Locating) return@LaunchedEffect
                if (detected == null) {
                    setup = LocationSetup.Provisional
                    return@LaunchedEffect
                }
                detected
            }
            LocationSetup.Provisional -> prepareProvisionalPlace(context)
        }
        ensureActive()
        if (PrefsManager.completeFirstRun(context, choice)) {
            val source = when (choice) {
                is FirstRunPlaceChoice.Gps -> "onboarding_gps"
                is FirstRunPlaceChoice.Abroad -> "onboarding_gps_abroad"
                else -> "onboarding_skipped"
            }
            AnalyticsTracker.markDelegationSource(context, source)
        }
        finish()
    }

    Box(
        Modifier.fillMaxSize().background(AppBackground).safeDrawingPadding().testTag("onboarding_place"),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier.widthIn(max = 504.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            FirstRunHeader(
                title = stringResource(R.string.first_run_place_title),
                description = stringResource(R.string.first_run_place_description),
                art = FirstRunArt.Place,
            )
            val status = when (step) {
                LocationSetup.Locating -> R.string.onboarding_location_locating
                LocationSetup.Provisional -> R.string.first_run_preparing
                else -> null
            }
            if (status != null) {
                Text(stringResource(status), color = TextDark,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
            if (step == LocationSetup.Locating) {
                TextButton(
                    onClick = { setup = LocationSetup.Provisional },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("onboarding_choose_place_later"),
                ) {
                    Text(stringResource(R.string.first_run_choose_place_later), color = AppStrongAccent)
                }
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
