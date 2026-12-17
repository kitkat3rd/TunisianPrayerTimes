package com.tunisianprayertimes.ui

import android.Manifest
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.telephony.TelephonyManager
import android.graphics.Paint
import android.graphics.Typeface
import android.view.Surface
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.core.content.res.ResourcesCompat
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.tunisianprayertimes.COMPASS_READING_TIMEOUT_MS
import com.tunisianprayertimes.CompassState
import com.tunisianprayertimes.CompassTrust
import com.tunisianprayertimes.Delegation
import com.tunisianprayertimes.DelegationLocator
import com.tunisianprayertimes.GeomagneticFieldValues
import com.tunisianprayertimes.GouvernoratRepository
import com.tunisianprayertimes.HEADING_ACCURACY_WARNING_DEGREES
import com.tunisianprayertimes.MagneticFieldZone
import com.tunisianprayertimes.PrayerTimesRepository
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.QIBLA_ALIGNMENT_DEGREES
import com.tunisianprayertimes.QiblaCompassSession
import com.tunisianprayertimes.QiblaMapPoint
import com.tunisianprayertimes.QiblaMethod
import com.tunisianprayertimes.R
import com.tunisianprayertimes.WorldMagneticModel
import com.tunisianprayertimes.calculateQibla
import com.tunisianprayertimes.isPhoneLikelyAtPlace
import com.tunisianprayertimes.locationBearingUncertaintyDegrees
import com.tunisianprayertimes.locationPermissionState
import com.tunisianprayertimes.magneticFieldZone
import com.tunisianprayertimes.nearbyKaabaZoom
import com.tunisianprayertimes.normalizeDegrees
import com.tunisianprayertimes.place.PrayerPlace
import com.tunisianprayertimes.shortestSignedAngleDegrees
import com.tunisianprayertimes.validCoordinates
import com.tunisianprayertimes.withinQiblaTolerance
import com.tunisianprayertimes.ui.theme.Gold
import com.tunisianprayertimes.ui.theme.GoldLight
import com.tunisianprayertimes.ui.theme.TextDark
import com.tunisianprayertimes.ui.theme.TextMuted
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// A last-known position is shown while a live fix is found, but only if it is this recent.
private const val QIBLA_LAST_KNOWN_LOCATION_MAX_AGE_MS = 60 * 60 * 1_000L
// A first fix whose own error moves the bearing by less than this is kept as it is.
private const val QIBLA_PRECISE_FIX_TARGET_DEGREES = 1.0
// Within this distance the Kaaba is usually in sight, and GPS error dominates the bearing.
private const val QIBLA_NEAR_KAABA_METERS = 500.0

// Without a strong character, an RTL paragraph would show "--°" as "°--".
private const val QIBLA_NO_DEGREES = "\u200E--°"

private val QIBLA_DIAL_SIZE = 300.dp
// From the dial's edge to the bezel, which carries the Kaaba badge on its line.
private val QIBLA_BEZEL_INSET = 34.dp
private val QIBLA_KAABA_BADGE_SIZE = 40.dp

private val QiblaHeroBottom = Color(0xFF00352D)
private val QiblaDialInk = Color(0xFFFFF8F0)
private val QiblaHubAligned = Color(0xFFE0F2F1)
private val QiblaToggleTrack = Color(0xFFE6F0EA)
private val QiblaNoticeBackground = Color(0xFFFFF6E0)
private val QiblaNoticeIcon = Color(0xFFB7862A)
private val QiblaChoiceSelected = Color(0xFFF1F7F4)

// Explains the methods with a real route when the phone's own position is not known yet.
private const val QIBLA_EXAMPLE_LATITUDE = 36.8
private const val QIBLA_EXAMPLE_LONGITUDE = 10.183

private val QIBLA_CARDINAL_LABELS = listOf(
    "شمال" to 0.0,
    "شرق" to 90.0,
    "جنوب" to 180.0,
    "غرب" to 270.0,
)

private enum class QiblaLocationSource {
    CurrentLocation,
    LastKnownLocation,
    SelectedDelegation,
    MapPin,
}

// Reaching the mark and having a reliable compass are separate observations.
private enum class QiblaAlignment(val reached: Boolean) {
    OffTarget(false), Settling(false), Unverified(true), Approximate(true), ByMap(true), Confirmed(true);

    val confirmed get() = this == Confirmed || this == ByMap
}

private data class QiblaLocationState(
    val latitude: Double,
    val longitude: Double,
    val altitudeMeters: Double,
    val accuracyMeters: Float?,
    val source: QiblaLocationSource = QiblaLocationSource.CurrentLocation,
    val delegationName: String? = null,
)

private var qiblaLocationPermissionRequestedThisSession = false

/** [askLocation] is true only after the user explicitly opens the compass. */
@Composable
fun QiblaCard(placeRevision: Int, askLocation: Boolean = false) {
    val context = LocalContext.current
    val map = remember(context, placeRevision) { QiblaMapSession() }
    QiblaCardContent(placeRevision, askLocation, map)
}

@Composable
internal fun QiblaCardContent(placeRevision: Int, askLocation: Boolean, map: QiblaMapSession) {
    val context = LocalContext.current
    var locationAccess by remember { mutableStateOf(locationPermissionState(context)) }
    var resumed by remember { mutableStateOf(false) }
    val locationPermissionGranted = locationAccess.hasAny
    var locationPermissionDeniedThisSession by rememberSaveable { mutableStateOf(false) }
    var preciseLocationRequested by rememberSaveable { mutableStateOf(false) }
    var qiblaMethod by remember { mutableStateOf(PrefsManager.getQiblaMethod(context)) }
    var methodSheetOpen by rememberSaveable { mutableStateOf(false) }
    var phoneRegionRevision by remember(context) { mutableIntStateOf(0) }
    var locationRetry by remember { mutableIntStateOf(0) }
    // A resume, region change or permission downgrade must revalidate even a previously live fix.
    var deviceLocation by remember(locationAccess, phoneRegionRevision) { mutableStateOf<QiblaLocationState?>(null) }
    var locating by remember(locationAccess, phoneRegionRevision) { mutableStateOf(false) }

    LifecycleResumeEffect(context) {
        val regionChanges = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                phoneRegionRevision++
            }
        }
        ContextCompat.registerReceiver(
            context,
            regionChanges,
            IntentFilter().apply {
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    addAction(TelephonyManager.ACTION_NETWORK_COUNTRY_CHANGED)
                }
            },
            // Telephony broadcasts can come from a privileged app outside the system UID.
            ContextCompat.RECEIVER_EXPORTED,
        )
        phoneRegionRevision++
        locationAccess = locationPermissionState(context)
        if (!locationAccess.hasAny) map.finishLocation(found = false)
        if (locationAccess.hasAny) locationPermissionDeniedThisSession = false
        if (locationAccess.hasFine) preciseLocationRequested = false
        resumed = true
        onPauseOrDispose {
            context.unregisterReceiver(regionChanges)
            resumed = false
        }
    }
    // The saved place stands in only where the phone probably is (6.8): elsewhere it would point the qibla the wrong way.
    val savedPlace = remember(context, placeRevision) { PrayerTimesRepository.place(context) }
    val phoneLikelyAtPlace = remember(context, savedPlace, phoneRegionRevision) {
        isPhoneLikelyAtPlace(context, savedPlace)
    }
    val eligibleDelegationId = (savedPlace as? PrayerPlace.Inm)?.delegationId?.takeIf { phoneLikelyAtPlace }
    // Reset the result in the same composition that stops using the old delegation.
    var selectedDelegation by remember(context, eligibleDelegationId) { mutableStateOf<Delegation?>(null) }
    var delegationLookupFinished by remember(context, eligibleDelegationId) {
        mutableStateOf(eligibleDelegationId == null)
    }
    LaunchedEffect(context, eligibleDelegationId) {
        if (eligibleDelegationId == null) return@LaunchedEffect
        selectedDelegation = withContext(Dispatchers.IO) {
            runCatching { GouvernoratRepository.loadAll(context) }.getOrNull()
                ?.asSequence()
                ?.flatMap { gouvernorat -> gouvernorat.delegations.asSequence() }
                ?.firstOrNull { delegation ->
                    delegation.id == eligibleDelegationId &&
                        !(delegation.lat == 0.0 && delegation.lng == 0.0) &&
                        validCoordinates(delegation.lat, delegation.lng)
                }
        }
        delegationLookupFinished = true
    }
    val placeLocation = remember(context, savedPlace, phoneLikelyAtPlace) {
        (savedPlace as? PrayerPlace.Coordinates)?.takeIf { phoneLikelyAtPlace }?.let { place ->
            QiblaLocationState(
                latitude = place.point.latitude,
                longitude = place.point.longitude,
                altitudeMeters = (place.elevationM ?: 0).toDouble(),
                accuracyMeters = null,
                source = QiblaLocationSource.SelectedDelegation,
                delegationName = PrefsManager.getPlaceNameSnapshot(context),
            )
        }
    }
    val selectedDelegationLocation = remember(selectedDelegation) {
        selectedDelegation?.let { delegation ->
            QiblaLocationState(
                latitude = delegation.lat,
                longitude = delegation.lng,
                altitudeMeters = 0.0,
                accuracyMeters = null,
                source = QiblaLocationSource.SelectedDelegation,
                delegationName = delegation.nomAr,
            )
        }
    }
    val delegationLocation = placeLocation ?: selectedDelegationLocation
    // The bearing moves only about 0.2° per 10 km, so the selected delegation gives usable
    // guidance straight away, and whenever the phone's own location is unavailable.
    val pin = map.pin
    val pinnedLocation = remember(pin) {
        pin?.let {
            QiblaLocationState(it.latitude, it.longitude, 0.0, null, QiblaLocationSource.MapPin)
        }
    }
    val activeLocation = pinnedLocation ?: deviceLocation ?: delegationLocation
    val mapOrigin = remember(activeLocation) {
        activeLocation?.let { QiblaMapPoint(it.latitude, it.longitude) }
    }

    val useLocation = pin == null || map.locating
    LaunchedEffect(resumed, locationAccess, phoneRegionRevision, locationRetry, useLocation) {
        val grantedAccess = locationAccess
        if (!resumed || !grantedAccess.hasAny || !useLocation) return@LaunchedEffect

        fun stillAllowed(): Boolean {
            ensureActive()
            locationAccess = locationPermissionState(context)
            return resumed && locationAccess == grantedAccess
        }
        fun display(location: Location, source: QiblaLocationSource) {
            deviceLocation = QiblaLocationState(
                latitude = location.latitude, longitude = location.longitude,
                altitudeMeters = if (location.hasAltitude() && location.altitude.isFinite()) location.altitude else 0.0,
                accuracyMeters = if (location.hasAccuracy()) location.accuracy else null,
                source = source,
            )
        }
        locating = true
        try {
            val known = DelegationLocator.lastKnownLocation(context, QIBLA_LAST_KNOWN_LOCATION_MAX_AGE_MS)
            if (!stillAllowed()) return@LaunchedEffect
            if (known != null && deviceLocation == null) display(known, QiblaLocationSource.LastKnownLocation)
            val firstFix = DelegationLocator.detectFirstLocation(context, lastKnown = known)
            if (!stillAllowed()) return@LaunchedEffect
            if (firstFix != null) {
                display(firstFix, QiblaLocationSource.CurrentLocation)
                map.finishLocation(found = true)
            }
            // Close to Mecca a coarse fix skews the bearing, so wait for the most accurate one.
            val refinedFix = if (firstFix != null && needsPreciserQiblaFix(firstFix)) {
                DelegationLocator.detectCurrentLocation(context)
                    ?.takeIf { location -> isMoreAccurate(location, than = firstFix) }
            } else {
                null
            }
            if (refinedFix != null) {
                if (!stillAllowed()) return@LaunchedEffect
                display(refinedFix, QiblaLocationSource.CurrentLocation)
            }

            if (firstFix == null) {
                // A failed manual retry must not leave the previous reading labelled current.
                deviceLocation = null
                if (known != null) display(known, QiblaLocationSource.LastKnownLocation)
                if (map.pin == null || map.locating) {
                    map.finishLocation(found = false)
                    Toast.makeText(context, R.string.qibla_location_unavailable, Toast.LENGTH_SHORT).show()
                }
            }
        } catch (_: SecurityException) {
            map.finishLocation(found = false)
            locationAccess = locationPermissionState(context)
        } finally {
            locating = false
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        locationAccess = locationPermissionState(context)
        locationPermissionDeniedThisSession = !granted
        if (!granted) {
            map.finishLocation(found = false)
            Toast.makeText(context, R.string.location_permission_denied, Toast.LENGTH_SHORT).show()
        }
    }

    fun requestQiblaLocationPermission(fromWarning: Boolean = false) {
        val activity = context.findActivity()
        val upgrading = locationAccess.hasCoarse && !locationAccess.hasFine
        val shouldOpenSettings = fromWarning &&
            (if (upgrading) preciseLocationRequested else locationPermissionDeniedThisSession) &&
            activity != null &&
            !activity.shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION) &&
            !activity.shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_COARSE_LOCATION)

        qiblaLocationPermissionRequestedThisSession = true
        if (shouldOpenSettings) {
            context.openAppPermissionSettings()
        } else {
            if (upgrading) preciseLocationRequested = true
            locationPermissionLauncher.launch(DelegationLocator.requestedPermissions)
        }
    }

    LaunchedEffect(askLocation) {
        if (askLocation && !locationPermissionGranted && !qiblaLocationPermissionRequestedThisSession) {
            requestQiblaLocationPermission()
        }
    }

    val magneticField = remember(activeLocation, phoneRegionRevision) {
        activeLocation?.let(::magneticFieldAt)
    }
    val magneticDeclinationDegrees = magneticField?.declinationDegrees ?: 0.0
    val magneticZone = magneticField
        ?.let { field -> magneticFieldZone(field.horizontalIntensityNanoTesla) }
        ?: MagneticFieldZone.Normal
    val qiblaSolution = remember(activeLocation, qiblaMethod) {
        activeLocation?.let { location -> calculateQibla(location.latitude, location.longitude, qiblaMethod) }
    }
    val locationBearingUncertainty = if (qiblaSolution != null && activeLocation != null) {
        locationBearingUncertaintyDegrees(qiblaSolution.distanceMeters, activeLocation.accuracyMeters)
    } else {
        null
    }
    // Apply the same limit to an uncertain target as to an uncertain compass. A
    // kilometre-wide location estimate in Mecca can put the Kaaba in any direction.
    val unreliableBearing = (locationBearingUncertainty ?: 0.0) > HEADING_ACCURACY_WARNING_DEGREES
    val qiblaBearing = qiblaSolution?.bearingDegrees?.takeUnless { unreliableBearing }
    val nearKaabaDistanceMeters = qiblaSolution?.distanceMeters?.takeIf { distance ->
        distance + (activeLocation?.accuracyMeters ?: 0f) < QIBLA_NEAR_KAABA_METERS
    }
    val locationTooCoarse = nearKaabaDistanceMeters == null &&
        (locationBearingUncertainty ?: 0.0) > QIBLA_ALIGNMENT_DEGREES
    val usableTarget = qiblaBearing.takeIf { nearKaabaDistanceMeters == null }
    LaunchedEffect(mapOrigin, usableTarget != null) {
        if (map.tool == QiblaMapTool.Align || map.tool == QiblaMapTool.Walls) {
            // A late GPS fix can move the pin to a different footprint. Keep
            // the picker open but never reuse a line relative to the old pin.
            when {
                usableTarget == null -> map.cancelEdit()
                map.pin != null -> Unit
                map.tool == QiblaMapTool.Walls || map.previewingWall -> map.chooseWall()
                else -> map.cancelEdit()
            }
        }
        if (map.tracking || map.staticDirection) map.resetNorth()
    }
    ObserveQiblaReference(map, usableTarget)
    val correction = map.corrected
    val magneticCompass = rememberCompassState(
        enabled = usableTarget != null && magneticZone != MagneticFieldZone.Blackout && correction == null &&
            (!map.visible || (map.tool == QiblaMapTool.View && !map.staticDirection)),
        magneticTargetDegrees = normalizeDegrees((qiblaBearing ?: 0.0) - magneticDeclinationDegrees),
        expectedField = magneticField,
    )
    val compassState = correction ?: magneticCompass
    // Use one sample for the needle, phone heading, turn instruction and alignment. In
    // particular, never infer the phone heading by subtracting a rounded turn from the target.
    val headingDegrees = correction?.headingDegrees
        ?: magneticCompass.headingDegrees?.let { normalizeDegrees(it + magneticDeclinationDegrees) }
    val turnDegrees = if (qiblaBearing != null && headingDegrees != null) {
        shortestSignedAngleDegrees(headingDegrees, qiblaBearing)
    } else null
    val alignmentIsApproximate = compassState.isApproximate ||
        (correction == null && magneticZone != MagneticFieldZone.Normal) || locationTooCoarse ||
        activeLocation?.source == QiblaLocationSource.LastKnownLocation ||
        (activeLocation?.source == QiblaLocationSource.CurrentLocation && locationBearingUncertainty == null) ||
        (locating && activeLocation?.source == QiblaLocationSource.SelectedDelegation)
    val alignment = when {
        turnDegrees == null || !withinQiblaTolerance(turnDegrees) -> QiblaAlignment.OffTarget
        !compassState.settledOnTarget -> QiblaAlignment.Settling
        compassState.trust != CompassTrust.Good -> QiblaAlignment.Unverified
        alignmentIsApproximate -> QiblaAlignment.Approximate
        correction != null -> QiblaAlignment.ByMap
        else -> QiblaAlignment.Confirmed
    }
    val directionText = qiblaDirectionText(
        compassState = compassState,
        turnDegrees = turnDegrees,
        hasLocation = activeLocation != null || !delegationLookupFinished,
        locating = locating,
        unreliableBearing = unreliableBearing,
        nearKaabaDistanceMeters = nearKaabaDistanceMeters,
        magneticZone = if (correction != null) MagneticFieldZone.Normal else magneticZone,
        alignment = alignment,
        alignmentIsApproximate = alignmentIsApproximate,
    )
    val haptics = LocalHapticFeedback.current
    var feedbackArmed by remember { mutableStateOf(true) }
    val activeGuidance = resumed && !methodSheetOpen && map.tool == QiblaMapTool.View &&
        (askLocation || map.tracking || (map.visible && !map.staticDirection))
    val turnedAway = turnDegrees != null && abs(turnDegrees) > 2 * QIBLA_ALIGNMENT_DEGREES
    LaunchedEffect(activeGuidance, alignment.confirmed, turnedAway) {
        // A single touch confirmation, respecting Android's haptics setting.
        // Re-arm only after leaving the target, not on a confidence fluctuation.
        if (turnedAway) feedbackArmed = true
        if (activeGuidance && alignment.confirmed && feedbackArmed) {
            feedbackArmed = false
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(TestTags.QIBLA_CARD)
            .padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        QiblaHeroCard(
            map = map,
            mapContent = {
                QiblaMapPanel(
                    session = map,
                    point = mapOrigin,
                    initialZoom = when {
                        activeLocation == null -> 1.5
                        nearKaabaDistanceMeters != null -> nearbyKaabaZoom(nearKaabaDistanceMeters)
                        activeLocation.source == QiblaLocationSource.SelectedDelegation -> 14.0
                        (activeLocation.accuracyMeters ?: 0f) > 250f -> 14.0
                        else -> 16.25
                    },
                    accuracyMeters = activeLocation?.accuracyMeters,
                    nearKaaba = nearKaabaDistanceMeters != null,
                    bearing = usableTarget,
                    heading = headingDegrees.takeIf { compassState.trust == CompassTrust.Good },
                    approximate = alignmentIsApproximate,
                    onTarget = alignment.confirmed,
                    directionText = directionText,
                    onLocate = {
                        map.requestLocation()
                        if (locationPermissionGranted) {
                            locationRetry++
                        } else requestQiblaLocationPermission(fromWarning = true)
                    },
                )
            },
            locationText = if (map.locating) stringResource(R.string.qibla_locating) else {
                activeLocation?.let { qiblaLocationText(location = it, locating = locating) }
            },
            selectedMethod = qiblaMethod,
            onMethodClick = { methodSheetOpen = true },
            directionText = directionText,
            isAligned = alignment.reached,
            suggestMap = compassState.trust == CompassTrust.Interference && mapOrigin?.canDisplay == true,
            compassWarning = when {
                headingDegrees == null -> null
                compassState.trust == CompassTrust.Interference -> stringResource(
                    if (mapOrigin?.canDisplay == true) R.string.qibla_compass_interference
                    else R.string.qibla_interference_outside_map,
                )
                compassState.trust == CompassTrust.NeedsCalibration -> stringResource(R.string.qibla_compass_calibrate)
                else -> null
            },
            bearingValue = usableTarget?.let(::roundedCompassDegree)
                ?.let { stringResource(R.string.qibla_degrees_value, it.toDouble()) }
                ?: QIBLA_NO_DEGREES,
            headingValue = headingDegrees?.let(::roundedCompassDegree)
                ?.let { stringResource(R.string.qibla_degrees_value, it.toDouble()) }
                ?: QIBLA_NO_DEGREES,
            distanceValue = qiblaSolution?.let { solution -> qiblaDistanceText(solution.distanceMeters) }
                ?: AnnotatedString("--"),
        ) {
            QiblaCompassDial(
                turnDegrees = turnDegrees,
                phoneHeadingDegrees = headingDegrees?.toFloat(),
                alignment = alignment,
            )
        }

        // A persistent sensor advisory must not displace the action to get a current fix.
        when {
            !locationPermissionGranted && map.pin == null && !map.visible ->
                QiblaGuidanceBar(stringResource(R.string.qibla_location_permission_required)) {
                    requestQiblaLocationPermission(fromWarning = true)
                }
            locationTooCoarse && !locationAccess.hasFine ->
                QiblaGuidanceBar(stringResource(R.string.qibla_location_too_coarse)) {
                    requestQiblaLocationPermission(fromWarning = true)
                }
            locationTooCoarse && !locating ->
                QiblaGuidanceBar(stringResource(R.string.qibla_location_retry)) { locationRetry++ }
            !map.visible && correction == null && magneticZone == MagneticFieldZone.Caution ->
                QiblaGuidanceBar(stringResource(R.string.qibla_weak_field_caution))
        }
    }

    if (methodSheetOpen) {
        val methodBearings = remember(activeLocation, unreliableBearing) {
            activeLocation?.takeUnless { unreliableBearing }?.let { location ->
                QiblaMethod.entries.associateWith { method ->
                    calculateQibla(location.latitude, location.longitude, method).bearingDegrees
                }
            }
        }
        QiblaMethodSheet(
            selected = qiblaMethod,
            onSelected = { method ->
                if (method != qiblaMethod) {
                    qiblaMethod = method
                    PrefsManager.setQiblaMethod(context, method)
                }
            },
            latitude = activeLocation?.latitude,
            longitude = activeLocation?.longitude,
            bearings = methodBearings,
            onDismiss = { methodSheetOpen = false },
        )
    }
}

@Composable
private fun QiblaHeroCard(
    map: QiblaMapSession,
    mapContent: @Composable () -> Unit,
    locationText: String?,
    selectedMethod: QiblaMethod,
    onMethodClick: () -> Unit,
    directionText: String,
    isAligned: Boolean,
    suggestMap: Boolean,
    compassWarning: String?,
    bearingValue: String,
    headingValue: String,
    distanceValue: AnnotatedString,
    dial: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.verticalGradient(listOf(
                AppAccent, AppStrongAccent, appearanceColor(QiblaHeroBottom, LocalAppAppearance.current.heroShade),
            )))
            .border(1.dp, Gold.copy(alpha = 0.24f), shape)
            .padding(top = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 5.dp),
        ) {
            QiblaViewSelector(map.visible, map::showMap, Modifier.weight(1f))
            QiblaSettingsButton(selected = selectedMethod, onClick = onMethodClick)
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = if (map.visible) 0.dp else 6.dp)
                .heightIn(min = if (map.visible) 48.dp else 0.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.weight(1f),
            ) {
                if (locationText != null) {
                    Icon(
                        painter = painterResource(R.drawable.ic_location),
                        contentDescription = null,
                        tint = GoldLight,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = locationText,
                        fontSize = 12.sp,
                        autoSize = WholeWords(12.sp, maxLines = 2),
                        color = Color.White.copy(alpha = 0.8f),
                        textAlign = TextAlign.Center,
                        lineHeight = 1.35.em,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
            }
            if (map.visible && map.tool != QiblaMapTool.Position && bearingValue != QIBLA_NO_DEGREES) {
                Row(
                    Modifier.clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button) { map.editPosition() }
                        .heightIn(min = 48.dp).padding(horizontal = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(painterResource(R.drawable.ic_edit), null, Modifier.size(15.dp), tint = GoldLight)
                    Text(
                        stringResource(R.string.qibla_map_edit_pin),
                        color = GoldLight, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        autoSize = WholeWords(12.sp, maxLines = 1), lineHeight = 1.35.em,
                        modifier = Modifier.widthIn(max = 82.dp),
                    )
                }
            }
            if (map.pin != null && (!map.visible || map.tool != QiblaMapTool.Position)) {
                IconButton(modifier = Modifier.size(48.dp), onClick = map::clearPin) {
                    Icon(
                        painterResource(R.drawable.ic_close), stringResource(R.string.qibla_map_clear_pin),
                        modifier = Modifier.size(18.dp), tint = GoldLight,
                    )
                }
            }
        }

        if (selectedMethod != QiblaMethod.GreatCircle) {
            QiblaMethodChip(onClick = onMethodClick)
            Spacer(Modifier.height(8.dp))
        }

        if (map.tracking && !map.visible) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp).clip(RoundedCornerShape(16.dp))
                    .background(Gold.copy(alpha = .18f))
                    .clickable(role = Role.Button, onClickLabel = stringResource(R.string.qibla_map_stop_tracking)) {
                        map.resetNorth()
                    }.heightIn(min = 48.dp).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    stringResource(R.string.qibla_map_tracking), color = GoldLight,
                    fontSize = 14.sp, lineHeight = 19.sp, modifier = Modifier.weight(1f, fill = false),
                    autoSize = WholeWords(14.sp, maxLines = 1), textAlign = TextAlign.Center,
                )
                Icon(painterResource(R.drawable.ic_close), null, modifier = Modifier.size(16.dp), tint = GoldLight)
            }
            Spacer(Modifier.height(6.dp))
        }
        if (map.visible) {
            mapContent()
            return@Column
        }
        if (map.expired) {
            Text(
                stringResource(R.string.qibla_map_expired), fontSize = 13.sp,
                lineHeight = 19.sp, color = GoldLight, textAlign = TextAlign.Center,
            )
        }
        Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) { dial() }
        Spacer(Modifier.height(6.dp))

        Text(
            text = directionText,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = if (isAligned) GoldLight else Color.White,
            textAlign = TextAlign.Center,
            lineHeight = 25.sp,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = if (compassWarning == null) 50.dp else 25.dp)
                .padding(horizontal = 14.dp),
        )
        if (compassWarning != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 4.dp, start = 12.dp, end = 12.dp)
                    .then(
                        if (suggestMap) Modifier.clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = .10f))
                            .clickable(role = Role.Button) { map.showMap(true) }
                            .heightIn(min = 48.dp).padding(horizontal = 10.dp, vertical = 4.dp)
                        else Modifier,
                    ),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_warning),
                    contentDescription = null,
                    tint = GoldLight,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = compassWarning,
                    color = GoldLight,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (suggestMap) {
                    Icon(painterResource(R.drawable.ic_qibla_chevron), null, Modifier.size(16.dp), tint = GoldLight)
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 14.dp, bottom = 14.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(alpha = 0.08f))
                .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(16.dp))
                .padding(vertical = 12.dp)
                .drawBehind {
                    for (i in 1..2) {
                        val x = size.width * i / 3
                        drawLine(
                            Color.White.copy(alpha = .14f), Offset(x, 4.dp.toPx()),
                            Offset(x, size.height - 4.dp.toPx()), 1.dp.toPx(),
                        )
                    }
                },
            verticalAlignment = Alignment.Bottom,
        ) {
            QiblaHeroStat(
                label = stringResource(R.string.qibla_bearing_label),
                value = bearingValue,
                modifier = Modifier.weight(1f),
                valueTestTag = TestTags.QIBLA_BEARING_VALUE,
            )
            QiblaHeroStat(
                label = stringResource(R.string.qibla_heading_label),
                value = headingValue,
                modifier = Modifier.weight(1f),
            )
            QiblaHeroStat(
                label = stringResource(R.string.qibla_distance_label),
                value = distanceValue,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun QiblaHeroStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueTestTag: String? = null,
) {
    QiblaHeroStat(label = label, value = AnnotatedString(value), modifier = modifier, valueTestTag = valueTestTag)
}

@Composable
private fun QiblaHeroStat(
    label: String,
    value: AnnotatedString,
    modifier: Modifier = Modifier,
    valueTestTag: String? = null,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.padding(horizontal = 4.dp),
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            autoSize = WholeWords(11.sp, maxLines = 2),
            color = Color.White.copy(alpha = 0.66f),
            textAlign = TextAlign.Center,
            lineHeight = 14.sp,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = value,
            fontSize = 19.sp,
            autoSize = WholeWords(19.sp, maxLines = 1),
            style = if (value.text.endsWith('°')) {
                LocalTextStyle.current.copy(textDirection = TextDirection.Ltr)
            } else LocalTextStyle.current,
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            lineHeight = 23.sp,
            modifier = if (valueTestTag != null) Modifier.testTag(valueTestTag) else Modifier,
        )
    }
}

@Composable
private fun QiblaCompassDial(
    turnDegrees: Double?,
    phoneHeadingDegrees: Float?,
    alignment: QiblaAlignment,
) {
    val isAligned = alignment.reached
    val rotationDegrees = turnDegrees?.toFloat()
    val alignmentProgress by animateFloatAsState(
        targetValue = if (isAligned) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "qiblaAlignmentRing",
    )
    val labelContext = LocalContext.current
    val labelTypeface = remember(labelContext) {
        ResourcesCompat.getFont(labelContext, R.font.ibm_plex_sans_arabic_bold) ?: Typeface.DEFAULT_BOLD
    }

    BoxWithConstraints(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
        val dialSize = minOf(maxWidth, QIBLA_DIAL_SIZE)
        val scale = dialSize / QIBLA_DIAL_SIZE
        val badgeSize = QIBLA_KAABA_BADGE_SIZE * scale
        val bezelInset = QIBLA_BEZEL_INSET * scale
        val roseRotation = -(phoneHeadingDegrees ?: 0f)

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                // Only the top needs room outside the bezel, for the badge and the phone marker.
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    val unusedBottom = ((QIBLA_BEZEL_INSET - 6.dp) * scale).roundToPx()
                    layout(placeable.width, placeable.height - unusedBottom) { placeable.place(0, 0) }
                }
                .size(dialSize),
        ) {
            val hubColor = AppBackground
            val alignedHubColor = appearanceColor(QiblaHubAligned, AppSelectedFill)
            val alignedRingColor = AppAccent
            Canvas(modifier = Modifier.matchParentSize()) {
                val px = { value: Dp -> value.toPx() * scale }
                val bezelRadius = size.minDimension / 2f - px(QIBLA_BEZEL_INSET)
                val hubRadius = px(46.dp)

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.12f), Color.White.copy(alpha = 0.03f)),
                        center = center,
                        radius = bezelRadius,
                    ),
                    radius = bezelRadius,
                    center = center,
                )
                drawCircle(
                    color = Gold.copy(alpha = 0.55f),
                    radius = bezelRadius,
                    center = center,
                    style = Stroke(width = px(1.5.dp)),
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.08f),
                    radius = bezelRadius - px(22.dp),
                    center = center,
                    style = Stroke(width = px(1.dp)),
                )
                if (alignmentProgress > 0f) {
                    drawCircle(
                        color = GoldLight.copy(alpha = 0.25f + alignmentProgress * 0.55f),
                        radius = bezelRadius,
                        center = center,
                        style = Stroke(width = px(2.dp) + px(4.dp) * alignmentProgress),
                    )
                }

                // The rose turns with the phone, so north stays north.
                rotate(degrees = roseRotation, pivot = center) {
                    val tickAlpha = if (phoneHeadingDegrees != null) 1f else 0.45f
                    for (tickIndex in 0 until 72) {
                        val tickDegrees = tickIndex * 5
                        val (tickLength, tickWidth, alpha) = when {
                            tickDegrees % 90 == 0 -> Triple(px(13.dp), px(2.5.dp), 0.95f)
                            tickDegrees % 30 == 0 -> Triple(px(11.dp), px(2.dp), 0.8f)
                            tickDegrees % 10 == 0 -> Triple(px(7.dp), px(1.2.dp), 0.45f)
                            else -> Triple(px(4.dp), px(1.dp), 0.25f)
                        }
                        val angle = Math.toRadians(tickDegrees - 90.0)
                        val outer = bezelRadius - px(4.dp)
                        val inner = outer - tickLength
                        drawLine(
                            color = QiblaDialInk.copy(alpha = alpha * tickAlpha),
                            start = Offset(
                                center.x + cos(angle).toFloat() * inner,
                                center.y + sin(angle).toFloat() * inner,
                            ),
                            end = Offset(
                                center.x + cos(angle).toFloat() * outer,
                                center.y + sin(angle).toFloat() * outer,
                            ),
                            strokeWidth = tickWidth,
                            cap = StrokeCap.Round,
                        )
                    }
                }

                if (phoneHeadingDegrees != null) {
                    val labelRadius = bezelRadius - px(34.dp)
                    val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        textAlign = Paint.Align.CENTER
                        textSize = minOf(12.sp.toPx(), 15.dp.toPx()) * scale
                        typeface = labelTypeface
                    }
                    val baselineOffset = -(labelPaint.ascent() + labelPaint.descent()) / 2f
                    QIBLA_CARDINAL_LABELS.forEach { (label, bearingDegrees) ->
                        labelPaint.color = if (bearingDegrees == 0.0) {
                            Gold.toArgb()
                        } else {
                            QiblaDialInk.copy(alpha = 0.72f).toArgb()
                        }
                        val labelAngle = Math.toRadians(bearingDegrees + roseRotation - 90.0)
                        drawContext.canvas.nativeCanvas.drawText(
                            label,
                            center.x + cos(labelAngle).toFloat() * labelRadius,
                            center.y + sin(labelAngle).toFloat() * labelRadius + baselineOffset,
                            labelPaint,
                        )
                    }
                }

                // Where the top of the phone points.
                val lubberTip = size.minDimension / 2f - bezelRadius - px(QIBLA_KAABA_BADGE_SIZE) / 2f - px(3.dp)
                drawPath(
                    path = Path().apply {
                        moveTo(center.x, lubberTip)
                        lineTo(center.x - px(7.dp), lubberTip - px(9.dp))
                        lineTo(center.x + px(7.dp), lubberTip - px(9.dp))
                        close()
                    },
                    color = if (isAligned) GoldLight else Color.White.copy(alpha = 0.9f),
                )

                if (rotationDegrees != null) rotate(degrees = rotationDegrees, pivot = center) {
                    val needleTip = center.y - bezelRadius + px(QIBLA_KAABA_BADGE_SIZE) / 2f + px(2.dp)
                    drawPath(
                        path = Path().apply {
                            moveTo(center.x, needleTip)
                            lineTo(center.x - px(13.dp), center.y)
                            lineTo(center.x + px(13.dp), center.y)
                            close()
                        },
                        brush = Brush.verticalGradient(
                            colors = listOf(Gold, Gold.copy(alpha = Gold.alpha * 0.55f)),
                            startY = needleTip,
                            endY = center.y,
                        ),
                    )
                }

                drawCircle(
                    color = if (isAligned) alignedHubColor else hubColor,
                    radius = hubRadius,
                    center = center,
                )
                drawCircle(
                    color = if (isAligned) alignedRingColor else Gold.copy(alpha = 0.6f),
                    radius = hubRadius,
                    center = center,
                    style = Stroke(width = px(1.5.dp)),
                )
            }

            if (rotationDegrees != null) Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { rotationZ = rotationDegrees },
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = bezelInset - badgeSize / 2)
                        .size(badgeSize)
                        .graphicsLayer { rotationZ = -rotationDegrees }
                        .clip(CircleShape)
                        .background(AppBackground)
                        .border(1.5.dp, if (isAligned) GoldLight else Gold, CircleShape),
                ) {
                    Image(
                        painter = painterResource(R.drawable.kaaba_marker),
                        contentDescription = stringResource(R.string.qibla_kaaba_marker),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(badgeSize * 0.66f),
                    )
                }
            }

            QiblaDialHub(turnDegrees = turnDegrees, alignment = alignment, scale = scale)
        }
    }
}

@Composable
private fun QiblaDialHub(turnDegrees: Double?, alignment: QiblaAlignment, scale: Float) {
    val turnAmount = turnDegrees?.let { abs(it).roundToInt() }
    // Keep even 180° and both Arabic direction labels inside the fixed circle. The
    // full-size instruction below the dial has space to wrap at any text scale.
    val degreeSize = with(LocalDensity.current) { minOf(26.sp.toPx(), 30.dp.toPx() * scale).toSp() }
    val labelSize = with(LocalDensity.current) { minOf(11.sp.toPx(), 14.dp.toPx() * scale).toSp() }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        if (alignment.confirmed) {
            Icon(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = null,
                tint = AppAccent,
                modifier = Modifier.size(30.dp * scale),
            )
        } else {
            Text(
                text = turnAmount?.let { amount -> "$amount°" } ?: QIBLA_NO_DEGREES,
                fontSize = degreeSize,
                style = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr),
                color = if (turnAmount != null) AppStrongAccent else TextMuted,
                fontWeight = FontWeight.Bold,
                lineHeight = degreeSize * (30f / 26f),
            )
        }
        Text(
            text = stringResource(
                when {
                    turnAmount == null -> R.string.qibla_hub_idle
                    alignment != QiblaAlignment.OffTarget -> R.string.qibla_hub_ahead
                    (turnDegrees ?: 0.0) > 0 -> R.string.qibla_hub_turn_right
                    else -> R.string.qibla_hub_turn_left
                },
            ),
            fontSize = labelSize,
            color = if (alignment.reached) AppAccent else TextMuted,
            fontWeight = FontWeight.SemiBold,
            lineHeight = labelSize * (14f / 11f),
        )
    }
}

/** A compact header button opens the method explanation and choice. */
@Composable
private fun QiblaSettingsButton(selected: QiblaMethod, onClick: () -> Unit) {
    val selectedMethodName = stringResource(qiblaMethodNameRes(selected))
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(48.dp)
            .testTag(TestTags.QIBLA_SETTINGS_BUTTON)
            .semantics { stateDescription = selectedMethodName },
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_settings),
            contentDescription = stringResource(R.string.qibla_method_sheet_title),
            tint = GoldLight,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun QiblaStandardBadge() {
    Text(
        text = stringResource(R.string.qibla_method_standard),
        fontSize = 11.sp,
        color = AppAccent,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 14.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(appearanceColor(QiblaToggleTrack, AppSelectedFill))
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

/** Shown on the compass only while the less common method is on, so it is never on unnoticed. */
@Composable
private fun QiblaMethodChip(onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .testTag(TestTags.QIBLA_METHOD_CHIP)
            .clip(RoundedCornerShape(50))
            .background(Gold.copy(alpha = 0.18f))
            .border(1.dp, Gold.copy(alpha = 0.55f), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(width = 14.dp, height = 3.dp)
                .clip(RoundedCornerShape(50))
                .background(Gold),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = stringResource(R.string.qibla_method_active_chip),
            fontSize = 12.sp,
            color = GoldLight,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 16.sp,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QiblaMethodSheet(
    selected: QiblaMethod,
    onSelected: (QiblaMethod) -> Unit,
    latitude: Double?,
    longitude: Double?,
    bearings: Map<QiblaMethod, Double>?,
    onDismiss: () -> Unit,
) {
    val routes = remember(latitude, longitude) {
        qiblaRoutes(latitude ?: QIBLA_EXAMPLE_LATITUDE, longitude ?: QIBLA_EXAMPLE_LONGITUDE)
    }
    val methodDifference = bearings?.let { methodBearings ->
        abs(
            shortestSignedAngleDegrees(
                methodBearings.getValue(QiblaMethod.GreatCircle),
                methodBearings.getValue(QiblaMethod.RhumbLine),
            ),
        ).roundToInt()
    }
    AppModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.qibla_method_sheet_title),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = AppStrongAccent,
                    modifier = Modifier.weight(1f),
                )
                AppInfoButton(
                    title = stringResource(R.string.qibla_method_info_title),
                    text = stringResource(R.string.qibla_method_info_text),
                )
            }
            Spacer(Modifier.height(8.dp))
            QiblaRoutesIllustration(routes = routes, selected = selected)
            Spacer(Modifier.height(16.dp))
            Column(
                modifier = Modifier.selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QiblaMethodChoice(
                    method = QiblaMethod.GreatCircle,
                    selected = selected == QiblaMethod.GreatCircle,
                    bearingDegrees = bearings?.get(QiblaMethod.GreatCircle),
                    note = null,
                    onClick = { onSelected(QiblaMethod.GreatCircle) },
                )
                QiblaMethodChoice(
                    method = QiblaMethod.RhumbLine,
                    selected = selected == QiblaMethod.RhumbLine,
                    bearingDegrees = bearings?.get(QiblaMethod.RhumbLine),
                    note = methodDifference?.let { difference ->
                        if (difference < 1) {
                            stringResource(R.string.qibla_method_difference_negligible)
                        } else {
                            stringResource(R.string.qibla_method_difference, difference)
                        }
                    },
                    onClick = { onSelected(QiblaMethod.RhumbLine) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QiblaMethodChoice(
    method: QiblaMethod,
    selected: Boolean,
    bearingDegrees: Double?,
    note: String?,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(
                when (method) {
                    QiblaMethod.GreatCircle -> TestTags.QIBLA_METHOD_GREAT_CIRCLE
                    QiblaMethod.RhumbLine -> TestTags.QIBLA_METHOD_RHUMB_LINE
                },
            )
            .clip(shape)
            .background(if (selected) appearanceColor(QiblaChoiceSelected, AppBackground) else Color.White)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) AppAccent else AppBorder, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(14.dp),
    ) {
        QiblaRadioMark(selected = selected)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            FlowRow(
                itemVerticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(width = 16.dp, height = 4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (method == QiblaMethod.GreatCircle) QiblaGreatCircleColor else QiblaRhumbLineColor,
                            ),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(qiblaMethodNameRes(method)),
                        fontSize = 15.sp,
                        autoSize = WholeWords(15.sp, maxLines = 1),
                        color = AppStrongAccent,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (method == QiblaMethod.GreatCircle) QiblaStandardBadge()
            }
            if (note != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = note,
                    fontSize = 12.5.sp,
                    color = QiblaNoticeIcon,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 18.sp,
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = bearingDegrees
                ?.let { degrees -> stringResource(R.string.qibla_degrees_value, roundedCompassDegree(degrees).toDouble()) }
                ?: QIBLA_NO_DEGREES,
            style = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr),
            fontSize = 18.sp,
            color = if (selected) AppStrongAccent else TextMuted,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun QiblaRadioMark(selected: Boolean) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(20.dp)
            .border(2.dp, if (selected) AppStrongAccent else AppBorder, CircleShape),
    ) {
        if (selected) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(AppStrongAccent),
            )
        }
    }
}

private fun qiblaMethodNameRes(method: QiblaMethod): Int = when (method) {
    QiblaMethod.GreatCircle -> R.string.qibla_method_great_circle
    QiblaMethod.RhumbLine -> R.string.qibla_method_rhumb_line
}

@Composable
private fun QiblaGuidanceBar(message: String, onClick: (() -> Unit)? = null) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(QiblaNoticeBackground)
            .border(1.dp, Gold.copy(alpha = 0.35f), shape)
            .then(if (onClick != null) Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_warning),
            contentDescription = null,
            tint = QiblaNoticeIcon,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = message,
            fontSize = 12.5.sp,
            color = TextDark,
            fontWeight = FontWeight.Medium,
            lineHeight = 18.sp,
            modifier = Modifier.weight(1f),
        )
        if (onClick != null) {
            Icon(
                painter = painterResource(R.drawable.ic_qibla_chevron),
                contentDescription = null,
                tint = QiblaNoticeIcon,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun qiblaDistanceText(distanceMeters: Double): AnnotatedString {
    val (amount, unit) = if (distanceMeters < 1_000.0) {
        distanceMeters.roundToInt() to stringResource(R.string.qibla_distance_unit_meters)
    } else {
        (distanceMeters / 1_000.0).roundToInt() to stringResource(R.string.qibla_distance_unit_kilometers)
    }
    return buildAnnotatedString {
        append(amount.toString())
        append(' ')
        withStyle(SpanStyle(fontSize = .64.em, color = Color.White.copy(alpha = 0.7f))) {
            append(unit)
        }
    }
}

@Composable
private fun qiblaDirectionText(
    compassState: CompassState,
    turnDegrees: Double?,
    hasLocation: Boolean,
    locating: Boolean,
    unreliableBearing: Boolean,
    nearKaabaDistanceMeters: Double?,
    magneticZone: MagneticFieldZone,
    alignment: QiblaAlignment,
    alignmentIsApproximate: Boolean,
): String {
    if (!hasLocation) {
        return stringResource(if (locating) R.string.qibla_locating else R.string.qibla_location_required)
    }
    if (nearKaabaDistanceMeters != null) {
        if (nearKaabaDistanceMeters < 1.0) return stringResource(R.string.qibla_at_kaaba)
        return stringResource(R.string.qibla_near_kaaba, nearKaabaDistanceMeters.roundToInt())
    }
    if (unreliableBearing) {
        return stringResource(if (locating) R.string.qibla_locating else R.string.qibla_location_inaccurate)
    }
    if (!compassState.hasCompass) {
        return stringResource(R.string.qibla_compass_unavailable)
    }
    if (magneticZone == MagneticFieldZone.Blackout) {
        return stringResource(R.string.qibla_weak_field_blackout)
    }
    if (compassState.isTooTilted) {
        return stringResource(R.string.qibla_hold_phone_flat)
    }
    if (turnDegrees == null) {
        return stringResource(R.string.qibla_compass_waiting)
    }
    when (alignment) {
        QiblaAlignment.Settling -> return stringResource(R.string.qibla_compass_settling)
        QiblaAlignment.Unverified -> return stringResource(R.string.qibla_aligned_unverified)
        QiblaAlignment.Approximate -> return stringResource(R.string.qibla_aligned_approximate)
        QiblaAlignment.ByMap, QiblaAlignment.Confirmed -> return stringResource(R.string.qibla_aligned)
        QiblaAlignment.OffTarget -> Unit
    }
    val instruction = when {
        turnDegrees > 0 && alignmentIsApproximate -> R.string.qibla_turn_right_approximate
        turnDegrees > 0 -> R.string.qibla_turn_right
        alignmentIsApproximate -> R.string.qibla_turn_left_approximate
        else -> R.string.qibla_turn_left
    }
    return stringResource(instruction, abs(turnDegrees).roundToInt().toDouble())
}

@Composable
private fun qiblaLocationText(location: QiblaLocationState, locating: Boolean): String {
    return when {
        location.source == QiblaLocationSource.MapPin -> stringResource(R.string.qibla_map_pin)
        location.source == QiblaLocationSource.SelectedDelegation -> {
            val delegationName = location.delegationName.orEmpty()
            if (locating) {
                stringResource(R.string.qibla_location_selected_locating, delegationName)
            } else {
                stringResource(R.string.qibla_location_selected, delegationName)
            }
        }
        location.source == QiblaLocationSource.LastKnownLocation -> {
            if (locating) {
                stringResource(R.string.qibla_location_last_known_locating)
            } else {
                stringResource(R.string.qibla_location_last_known)
            }
        }
        location.accuracyMeters != null ->
            stringResource(R.string.qibla_location_current_with_accuracy, location.accuracyMeters)
        else -> stringResource(R.string.qibla_location_current)
    }
}

@Composable
private fun rememberCompassState(
    enabled: Boolean,
    magneticTargetDegrees: Double,
    expectedField: GeomagneticFieldValues?,
): CompassState {
    val context = LocalContext.current
    val view = LocalView.current
    val manager = remember(context) { context.getSystemService(Context.SENSOR_SERVICE) as SensorManager }
    val sensors = remember(manager) {
        listOfNotNull(
            manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR),
            manager.getDefaultSensor(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR),
            manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER),
            manager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD),
        )
    }
    fun hasCompass(available: List<Sensor>): Boolean {
        val types = available.map { it.type }
        return Sensor.TYPE_ROTATION_VECTOR in types || Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR in types ||
            (Sensor.TYPE_ACCELEROMETER in types && Sensor.TYPE_MAGNETIC_FIELD in types)
    }
    val idle = remember(sensors) { CompassState(hasCompass = hasCompass(sensors)) }
    var state by remember(enabled, view, manager) { mutableStateOf(idle) }
    val currentField by rememberUpdatedState(expectedField)
    val currentTarget by rememberUpdatedState(magneticTargetDegrees)
    LifecycleResumeEffect(enabled, view, manager) {
        val startedMs = SystemClock.elapsedRealtime()
        val listener = object : SensorEventListener, Runnable {
            private var session = QiblaCompassSession()

            override fun onSensorChanged(event: SensorEvent) {
                val nowMs = SystemClock.elapsedRealtime()
                val sampleMs = (event.timestamp / 1_000_000L).coerceAtMost(nowMs)
                if (sampleMs < startedMs || nowMs - sampleMs >= COMPASS_READING_TIMEOUT_MS) return
                val first = session.lastHeadingMs == null
                state = session.update(
                    sensorType = event.sensor.type,
                    values = event.values,
                    accuracy = event.accuracy,
                    sampleMs = sampleMs,
                    displayRotation = view.display?.rotation ?: Surface.ROTATION_0,
                    magneticTargetDegrees = currentTarget,
                    expectedField = currentField,
                ) ?: return
                if (first) run()
            }

            // Schedule one expiry per stream.
            // If all the sources stop, remove the arrow and its alignment confirmation.
            override fun run() {
                val lastMs = session.lastHeadingMs ?: return
                val remainingMs = lastMs + COMPASS_READING_TIMEOUT_MS - SystemClock.elapsedRealtime()
                if (remainingMs > 0) {
                    view.postDelayed(this, remainingMs)
                } else {
                    session = QiblaCompassSession()
                    state = idle
                }
            }

            // The magnetic sample carries its own calibration status.
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (enabled && idle.hasCompass) {
            val registered = sensors.filter { manager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
            if (!hasCompass(registered)) {
                manager.unregisterListener(listener)
                state = CompassState(hasCompass = false)
            }
        }
        onPauseOrDispose {
            manager.unregisterListener(listener)
            view.removeCallbacks(listener)
            state = idle
        }
    }
    return state
}

private fun magneticFieldAt(location: QiblaLocationState): GeomagneticFieldValues {
    return WorldMagneticModel.fieldAt(
        latitudeDegrees = location.latitude,
        longitudeDegrees = location.longitude,
        altitudeMeters = location.altitudeMeters,
        timeMillis = System.currentTimeMillis(),
    )
}

private fun needsPreciserQiblaFix(location: Location): Boolean {
    if (!location.hasAccuracy()) return true
    val distanceMeters = calculateQibla(location.latitude, location.longitude).distanceMeters
    val uncertaintyDegrees = locationBearingUncertaintyDegrees(distanceMeters, location.accuracy) ?: return true
    return uncertaintyDegrees > QIBLA_PRECISE_FIX_TARGET_DEGREES
}

private fun isMoreAccurate(candidate: Location, than: Location): Boolean {
    if (!candidate.hasAccuracy()) return false
    return !than.hasAccuracy() || candidate.accuracy < than.accuracy
}

private fun roundedCompassDegree(degrees: Double): Int {
    val roundedDegrees = normalizeDegrees(degrees).roundToInt()
    return if (roundedDegrees == 360) 0 else roundedDegrees
}

private tailrec fun Context.findActivity(): Activity? {
    return when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}

private fun Context.openAppPermissionSettings() {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = "package:$packageName".toUri()
        if (findActivity() == null) {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
    startActivity(intent)
}
