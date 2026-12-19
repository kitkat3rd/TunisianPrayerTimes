package com.tunisianprayertimes.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.tunisianprayertimes.CitySearch
import com.tunisianprayertimes.Delegation
import com.tunisianprayertimes.DelegationLocationResult
import com.tunisianprayertimes.DelegationLocator
import com.tunisianprayertimes.GouvernoratRepository
import com.tunisianprayertimes.LocalityPickerCatalog
import com.tunisianprayertimes.LocalityRepository
import com.tunisianprayertimes.PlaceCatalogue
import com.tunisianprayertimes.PlaceResolution
import com.tunisianprayertimes.PrayerTimesRepository
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.R
import com.tunisianprayertimes.place.CountryResolver as PlaceCountry
import com.tunisianprayertimes.place.PrayerPlace
import com.tunisianprayertimes.ui.theme.TextMuted
import com.tunisianprayertimes.withAvailablePrayerSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** How long after the prayer tab shows the place picker prepares its names (unless it opens first). */
private const val PICKER_PREPARE_DELAY_MS = 3_000L

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LocationPickerCard(
    onDelegationSelected: (Delegation) -> Unit,
    openRequested: Boolean = false,
    onOpenRequestHandled: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val gouvernorats = remember { GouvernoratRepository.loadAll(context) }
    // Show the lightweight name list immediately while current-period timetable
    // availability is checked in the background. Selection always rechecks it.
    var allDelegations by remember { mutableStateOf(gouvernorats.flatMap { it.delegations }) }
    var sourcesChecked by remember { mutableStateOf(false) }
    val availableIds = remember(allDelegations) { allDelegations.map { it.id }.toSet() }
    val scope = rememberCoroutineScope()
    var sourceRefreshJob by remember { mutableStateOf<Job?>(null) }
    var selectionJob by remember { mutableStateOf<Job?>(null) }
    fun refreshSources() {
        sourceRefreshJob?.cancel()
        sourceRefreshJob = scope.launch {
            allDelegations = withContext(Dispatchers.IO) {
                GouvernoratRepository.loadAllDelegations(context)
            }
            sourcesChecked = true
        }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(context, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshSources()
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) = refreshSources()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        ContextCompat.registerReceiver(context, receiver, IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }, ContextCompat.RECEIVER_NOT_EXPORTED)
        refreshSources()
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            context.unregisterReceiver(receiver)
        }
    }
    // Prepare names while the main screen is visible; opening the sheet never waits for polygons. Not with the launch's
    // first frames, which it slowed (seconds of CPU at every start): a moment later, or at once when the sheet opens.
    var pickerWanted by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(PICKER_PREPARE_DELAY_MS)
        pickerWanted = true
    }
    val pickerCatalog by produceState(LocalityPickerCatalog.empty, allDelegations, pickerWanted) {
        if (!pickerWanted) return@produceState
        value = withContext(Dispatchers.Default) { LocalityRepository.preparePicker(context, allDelegations) }
    }
    // Every country's cities (owner, 2026-10-19: all regions open), their names folded once, so the picker's search
    // never folds 26,000 names per key.
    val openRegionCities by produceState(CitySearch.Index.EMPTY, pickerWanted) {
        if (!pickerWanted) return@produceState
        value = withContext(Dispatchers.IO) { PlaceCatalogue.get(context).pickerIndex }
    }

    var selectedLocation by remember { mutableStateOf(PrefsManager.getLocationSelection(context)) }
    DisposableEffect(context) {
        val unsubscribe = PrefsManager.observeLocationSelection(context) {
            selectedLocation = PrefsManager.getLocationSelection(context)
        }
        selectedLocation = PrefsManager.getLocationSelection(context)
        onDispose { unsubscribe() }
    }
    val savedPlace = selectedLocation.place
    val delegationId = (savedPlace as? PrayerPlace.Inm)?.delegationId
    val savedDelegation = remember(delegationId, allDelegations) { allDelegations.find { it.id == delegationId } }
    // Only the most recent pick, lookup or locality repair is allowed to publish its result.
    var placeChoice by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(sourcesChecked, allDelegations, selectedLocation) {
        val saved = selectedLocation
        // The source repair is for a Tunisian locality only (6.8).
        if (!sourcesChecked || saved.fromGps || saved.place !is PrayerPlace.Inm) return@LaunchedEffect
        val choice = placeChoice
        val id = saved.localityId ?: return@LaunchedEffect
        val sources = allDelegations
        val repaired = withContext(Dispatchers.Default) {
            // Manual groups and raw localities both have retained representatives.
            // Recompute after source changes even when the old source is usable;
            // GPS selections keep the result of their actual fix and are skipped.
            runCatching { LocalityRepository.manualSelection(context, id, saved.manualReferenceId) }.getOrNull()
                ?.takeIf { it.lat != null && it.lng != null }
                ?.let { withAvailablePrayerSource(it, sources) }
        } ?: return@LaunchedEffect
        if (repaired.delegationId == saved.delegationId) return@LaunchedEffect
        val source = sources.find { it.id == repaired.delegationId } ?: return@LaunchedEffect
        if (choice != placeChoice || PrefsManager.getLocationSelection(context) != saved) return@LaunchedEffect
        PrefsManager.setLocality(context, repaired)
        onDelegationSelected(source)
        selectedLocation = PrefsManager.getLocationSelection(context)
    }
    val savedSourceUnavailable = sourcesChecked && savedPlace is PrayerPlace.Inm &&
        selectedLocation.delegationId !in availableIds
    var showSheet by remember { mutableStateOf(false) }
    var locating by remember { mutableStateOf(false) }
    // A city abroad picked by hand, its first days being computed before it is stored.
    var preparingPlace by remember { mutableStateOf(false) }

    fun openPicker() {
        placeChoice++
        preparingPlace = false
        refreshSources()
        pickerWanted = true
        showSheet = true
    }

    LaunchedEffect(openRequested) {
        if (openRequested) {
            openPicker()
            onOpenRequestHandled()
        }
    }

    fun startLocationLookup() {
        if (locating || preparingPlace) {
            return
        }

        locating = true
        val choice = ++placeChoice
        val initialSelection = PrefsManager.getLocationSelection(context)
        scope.launch {
            val detected = DelegationLocator.detectNearestDelegation(context)
            if (choice != placeChoice || PrefsManager.getLocationSelection(context) != initialSelection) {
                // A place picked by hand during the lookup stays.
                locating = false
                return@launch
            }
            val result = if (DelegationLocator.hasLocationPermission(context)) detected else DelegationLocationResult.PermissionDenied
            if (result is DelegationLocationResult.Abroad) {
                // Stored from the process's scope: leaving the tab while the new place's first days are computed (off the
                // main thread: abroad they may scan a year of times, 6.5) must not lose the fix.
                PlaceResolution.changes.launch {
                    try {
                        withContext(Dispatchers.Default) { runCatching { PrayerTimesRepository.warm(context, result.place) } }
                    } finally {
                        locating = false
                    }
                    if (choice != placeChoice || PrefsManager.getLocationSelection(context) != initialSelection ||
                        !DelegationLocator.hasLocationPermission(context)
                    ) return@launch
                    val saved = PrefsManager.getPlace(context)
                    val savedLabel = PrefsManager.getPlaceNameSnapshot(context)
                    PrefsManager.setPlace(context, result.place, result.label, fromGps = true)
                    selectedLocation = PrefsManager.getLocationSelection(context)
                    PlaceResolution.onPlaceChanged(context, saved, result.place, savedLabel, result.label)
                }
                return@launch
            }
            locating = false

            when (result) {
                is DelegationLocationResult.Success -> {
                    onDelegationSelected(result.delegation)
                    PrefsManager.setGpsLocation(context, result)
                    selectedLocation = PrefsManager.getLocationSelection(context)
                }
                DelegationLocationResult.PermissionDenied -> {
                    Toast.makeText(
                        context,
                        context.getString(R.string.location_permission_denied),
                        Toast.LENGTH_SHORT
                    ).show()
                }

                DelegationLocationResult.LocationUnavailable -> {
                    Toast.makeText(
                        context,
                        context.getString(R.string.location_lookup_failed),
                        Toast.LENGTH_SHORT
                    ).show()
                }

                DelegationLocationResult.NoDelegationFound -> {
                    Toast.makeText(
                        context,
                        context.getString(R.string.location_no_match),
                        Toast.LENGTH_SHORT
                    ).show()
                }

                is DelegationLocationResult.Abroad -> Unit // stored above
            }
        }
    }

    val abroad = savedPlace as? PrayerPlace.Coordinates
    val locationTitle = if (abroad != null) {
        selectedLocation.placeName ?: stringResource(R.string.location_current_place)
    } else selectedLocation.name ?: savedDelegation?.nomAr ?: stringResource(when {
        savedPlace == PrayerPlace.Inm(PlaceResolution.TUNIS_DELEGATION_ID) -> R.string.location_default_tunis
        selectedLocation.fromGps -> R.string.location_current_position
        else -> R.string.hint_search_delegation
    })
    val hasLocation = abroad != null || savedDelegation != null || selectedLocation.name != null || selectedLocation.fromGps
    val governorateName = remember(gouvernorats, delegationId) {
        gouvernorats.firstOrNull { gov -> gov.delegations.any { it.id == delegationId } }?.nomAr
    }
    // Where the timetable comes from: the delegation (unless it is already the title)
    // and its governorate, so repeated neighbourhood names stay unambiguous.
    val placeContext = listOfNotNull(
        savedDelegation?.nomAr?.takeIf { it != locationTitle },
        governorateName?.takeIf { it != locationTitle && it != savedDelegation?.nomAr },
    ).joinToString("، ")
    // A place abroad found by GPS is named by its catalogue city («قرب X»), a delegation by its neighbourhood.
    val gpsSource = stringResource(R.string.location_header_from_gps)
        .takeIf { selectedLocation.fromGps && (selectedLocation.name != null || abroad != null) }
    val sourceContext = if (selectedLocation.name != null && savedDelegation != null &&
        savedDelegation.nomAr != locationTitle && placeContext.isNotBlank()
    ) stringResource(R.string.prayer_entry_time_reference, placeContext) else placeContext
    val locationSubtitle = if (abroad != null) {
        val area = if (selectedLocation.fromGps) null else abroad.catalogueId?.let(openRegionCities::areaOf)
        listOfNotNull(
            gpsSource, area?.let { cityAreaLabel(it) },
            abroad.countryCode?.let { CitySearch.countryName(PlaceCountry.normalize(it)) },
        ).joinToString(" · ")
    } else listOfNotNull(gpsSource, sourceContext.takeIf { it.isNotEmpty() })
        .joinToString(" · ")

    Column(modifier = modifier.testTag(TestTags.LOCATION_PICKER)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Full name, never truncated: a long name wraps instead of being cut off.
            Column(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(
                        role = Role.Button,
                        onClickLabel = stringResource(R.string.location_change_action),
                        onClick = ::openPicker,
                    )
                    .padding(vertical = 2.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = locationTitle,
                        fontSize = 22.sp,
                        lineHeight = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (hasLocation) LocalAppAppearance.current.strongAccent else TextMuted,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Icon(
                        painter = painterResource(R.drawable.ic_expand_more),
                        contentDescription = null,
                        tint = LocalAppAppearance.current.secondaryText,
                        modifier = Modifier.size(22.dp),
                    )
                }
                if (locationSubtitle.isNotEmpty()) {
                    Text(
                        text = locationSubtitle,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = PrayerSilencePalette.SecondaryText,
                    )
                }
            }
            PrayerHeaderGpsAction(
                placeChoice = placeChoice,
                locating = locating,
                preparingPlace = preparingPlace,
                onLocate = ::startLocationLookup,
                onChooseCity = ::openPicker,
            )
        }
        if (savedSourceUnavailable) {
            Text(
                text = stringResource(if (allDelegations.isEmpty()) {
                    R.string.location_no_current_prayer_data
                } else R.string.location_saved_source_unavailable),
                fontSize = 12.sp,
                color = TextMuted,
                modifier = Modifier.padding(top = 6.dp),
            )
        } else if (abroad == null && selectedLocation.fromGps && selectedLocation.name == null) {
            // Tunisia only: a delegation found by GPS whose neighbourhood polygons have no name there. Abroad there are
            // no neighbourhoods, and the catalogue city is the name.
            Text(
                text = stringResource(R.string.location_neighborhood_unavailable),
                fontSize = 12.sp,
                color = TextMuted,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }

    if (showSheet) {
        LocalityPickerSheet(
            catalog = pickerCatalog,
            gouvernorats = gouvernorats,
            selectedId = selectedLocation.localityId.orEmpty(),
            onDismiss = {
                selectionJob?.cancel()
                showSheet = false
            },
            onSelect = { locality ->
                // The latest choice of place wins: a city still being prepared or a lookup still running is dropped.
                placeChoice++
                preparingPlace = false
                // A sheet can stay open across a month boundary; selection must
                // use sources with prayer data for the current period.
                selectionJob?.cancel()
                selectionJob = scope.launch {
                    val currentDelegations = withContext(Dispatchers.IO) {
                        GouvernoratRepository.loadAllDelegations(context)
                    }
                    if (!showSheet) return@launch
                    allDelegations = currentDelegations
                    sourcesChecked = true
                    val mapped = withAvailablePrayerSource(locality, currentDelegations)
                    val delegation = mapped?.let { selection -> currentDelegations.firstOrNull { it.id == selection.delegationId } }
                    if (delegation != null) {
                        showSheet = false
                        onDelegationSelected(delegation)
                        PrefsManager.setLocality(context, mapped)
                        selectedLocation = PrefsManager.getLocationSelection(context)
                    } else {
                        Toast.makeText(context, R.string.location_no_match, Toast.LENGTH_SHORT).show()
                    }
                }
            },
            cities = openRegionCities,
            loading = pickerCatalog === LocalityPickerCatalog.empty,
            citiesLoading = openRegionCities === CitySearch.Index.EMPTY,
            selectedCityId = abroad?.catalogueId,
            onSelectCity = { row ->
                showSheet = false
                val choice = ++placeChoice
                val initialSelection = PrefsManager.getLocationSelection(context)
                preparingPlace = true
                PlaceResolution.changes.launch {
                    val place = PlaceResolution.placeFromCatalogue(context, row)
                    val label = PlaceResolution.catalogueLabel(row)
                    // The new place's first days off the main thread: abroad they may scan a year of times (6.5).
                    try {
                        withContext(Dispatchers.Default) { runCatching { PrayerTimesRepository.warm(context, place) } }
                    } finally {
                        if (choice == placeChoice) preparingPlace = false
                    }
                    // A later choice of place wins.
                    if (choice != placeChoice || PrefsManager.getLocationSelection(context) != initialSelection) return@launch
                    val old = PrefsManager.getPlace(context)
                    val oldLabel = PrefsManager.getPlaceNameSnapshot(context)
                    PrefsManager.setPlace(context, place, label, fromGps = false)
                    selectedLocation = PrefsManager.getLocationSelection(context)
                    PlaceResolution.onPlaceChanged(context, old, place, oldLabel, label)
                }
            },
        )
    }
}

/**
 * Scores a delegation against search terms for ranking.
 * 4 = exact name match, 3 = name starts with query, 2 = name contains a term, 0 = no name match.
 */
internal fun delegationSearchScore(delegation: Delegation, terms: List<String>): Int {
    if (terms.isEmpty()) return 0
    val query = terms.joinToString(" ")
    val names = listOf(delegation.nomFr.lowercase(), delegation.nomAr, delegation.nomEn.lowercase())
    return when {
        names.any { it == query } -> 4
        names.any { it.startsWith(query) } -> 3
        names.any { n -> terms.any { n.contains(it) } } -> 2
        else -> 0
    }
}
