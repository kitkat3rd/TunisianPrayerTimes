package com.tunisianprayertimes.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.tunisianprayertimes.DelegationLocator
import com.tunisianprayertimes.NotificationAccess
import com.tunisianprayertimes.PlaceResolution
import com.tunisianprayertimes.R
import com.tunisianprayertimes.SilenceAccessSettings
import com.tunisianprayertimes.SilencedCallNotification
import com.tunisianprayertimes.access.TravelLocationAccess
import com.tunisianprayertimes.access.travelLocationAccess

@Composable
internal fun SilencedCallAccessRow() {
    val context = LocalContext.current
    fun hasPhoneAccess() =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED

    var phoneGranted by remember(context) { mutableStateOf(hasPhoneAccess()) }
    val requestPhone = rememberOptionalPermissionAction { phoneGranted = hasPhoneAccess() }
    val channel = SilencedCallNotification.CHANNEL_ID
    val notification = rememberReminderNotificationAccess(listOf(channel))
    LifecycleResumeEffect(context) {
        phoneGranted = hasPhoneAccess()
        onPauseOrDispose { }
    }

    val status = if (phoneGranted) notification.action.label else R.string.prayer_allow_phone
    PrayerSettingsLink(
        title = stringResource(R.string.prayer_call_feedback_action),
        summary = status?.let { stringResource(it) },
        onClick = {
            when {
                !hasPhoneAccess() -> requestPhone(arrayOf(Manifest.permission.READ_PHONE_STATE))
                notification.action != ReminderNotificationAction.None -> notification.perform()
                else -> SilenceAccessSettings.openAppSettingsPage(context, NotificationAccess.settingsIntent(context, channel))
            }
        },
    )
}

@Composable
internal fun TravelAccessSettings() {
    val context = LocalContext.current
    var location by remember(context) { mutableStateOf(travelLocationAccess(context)) }
    var showDisclosure by rememberSaveable { mutableStateOf(false) }
    val requestLocation = rememberOptionalPermissionAction { location = travelLocationAccess(context) }
    val channel = PlaceResolution.LOCATION_CHANNEL
    val notification = rememberReminderNotificationAccess(listOf(channel))
    LifecycleResumeEffect(context) {
        location = travelLocationAccess(context)
        onPauseOrDispose { }
    }

    PrayerSettingsGroup(title = stringResource(R.string.prayer_location_settings_group)) {
        PrayerSettingsLink(
            title = stringResource(R.string.prayer_travel_background_title),
            summary = stringResource(when (location) {
                TravelLocationAccess.ForegroundPermission -> R.string.prayer_allow_location
                TravelLocationAccess.DeviceLocation -> R.string.mosque_location_settings
                TravelLocationAccess.BackgroundPermission -> R.string.travel_allow_background
                TravelLocationAccess.Ready -> R.string.prayer_travel_background_ready
            }),
            onClick = {
                when (travelLocationAccess(context)) {
                    TravelLocationAccess.ForegroundPermission -> requestLocation(DelegationLocator.requestedPermissions)
                    TravelLocationAccess.DeviceLocation ->
                        SilenceAccessSettings.openAppSettingsPage(context, Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                    TravelLocationAccess.BackgroundPermission -> showDisclosure = true
                    TravelLocationAccess.Ready -> openPermissionsInSettings(context)
                }
            },
        )
        PrayerSettingsDivider()
        PrayerSettingsLink(
            title = stringResource(R.string.access_city_change_alerts),
            summary = notification.action.label?.let { stringResource(it) },
            onClick = {
                if (notification.action == ReminderNotificationAction.None) {
                    SilenceAccessSettings.openAppSettingsPage(context, NotificationAccess.settingsIntent(context, channel))
                } else notification.perform()
            },
        )
    }
    if (showDisclosure) {
        BackgroundLocationDisclosure(onDone = {
            showDisclosure = false
            location = travelLocationAccess(context)
        })
    }
}

@Composable
private fun rememberOptionalPermissionAction(onReturn: () -> Unit): (Array<String>) -> Unit {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var denied by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        if (grants.isNotEmpty()) denied = grants.values.none { it }
        onReturn()
    }
    return { permissions ->
        if (activity == null || denied && permissions.none(activity::shouldShowRequestPermissionRationale)) {
            openPermissionsInSettings(context)
        } else launcher.launch(permissions)
    }
}

private fun openPermissionsInSettings(context: Context) {
    val app = Uri.fromParts("package", context.packageName, null)
    SilenceAccessSettings.openAppSettingsPage(context, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app))
}
