package com.tunisianprayertimes.access

import android.app.NotificationManager
import android.content.Context
import android.os.PowerManager
import android.util.Log
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.R
import com.tunisianprayertimes.adhkar.DhikrReminderScheduler
import com.tunisianprayertimes.mosque.MosqueReadiness
import com.tunisianprayertimes.mosque.MosqueSilenceSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class AppAccessSnapshot(
    val silenceIssues: List<Int>?,
    val platform: PlatformAccess?,
)

internal data class PlatformAccess(
    val dnd: Boolean,
    val exact: Boolean,
    val batteryExempt: Boolean,
)

/** Inspect access used by the Prayer screen without scheduling or activating silence. */
internal suspend fun readAppAccess(context: Context): AppAccessSnapshot = withContext(Dispatchers.IO) {
    val app = context.applicationContext
    val platform = readAccessPart("Android access") {
        PlatformAccess(
            dnd = app.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted,
            exact = DhikrReminderScheduler.exactAlarmsEnabled(app),
            batteryExempt = app.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(app.packageName),
        )
    }
    val silenceIssues = readAccessPart("prayer silence") {
        when {
            !PrefsManager.isAutomaticSilenceRequested(app) -> null
            !PrefsManager.canUsePlaceForAutomation(app) -> listOf(R.string.mosque_waiting_for_place)
            else -> MosqueSilenceSettings.mode(app)?.let { MosqueReadiness.forMode(app, it) }
                ?: listOf(R.string.mosque_invalid_mode)
        }
    }
    AppAccessSnapshot(silenceIssues, platform)
}

/** A failed settings/store read leaves that part unknown, and the other checks can still finish. */
private inline fun <T> readAccessPart(feature: String, read: () -> T): T? = try {
    read()
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (failure: Exception) {
    Log.w("AppAccess", "Could not inspect $feature", failure)
    null
}
