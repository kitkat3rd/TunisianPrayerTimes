package com.tunisianprayertimes.mosque

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.os.Process
import com.tunisianprayertimes.Prayer
import com.tunisianprayertimes.silence.SilenceWindow
import com.tunisianprayertimes.toEnumOrNull
import org.json.JSONObject
import java.time.LocalDate
import java.util.UUID

internal data class MosqueObservationInterruption(
    val id: String,
    val prayer: Prayer?,
    val prayerDay: LocalDate?,
)

/** Local-only journal alongside the existing mosque recovery state, excluded from Android backup. */
internal object MosqueObservationInterruptions {
    private const val ACTIVE = "active_location_observation"
    private const val LEGACY_PENDING = "interrupted_location_observation"
    private const val PENDING = "mosque_silence_ended_early"
    private const val INSTALL_TIME = "packageUpdatedAt"

    data class Recovery(val wasObserving: Boolean, val unexpectedInterruption: Boolean)

    private fun prefs(context: Context) = context.getSharedPreferences("mosque_presence", Context.MODE_PRIVATE)
    private fun installTime(context: Context): Long =
        context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime

    // The monitor serializes transitions and records the first accepted request or usable fix.
    fun observing(context: Context) {
        val record = JSONObject()
            .put(INSTALL_TIME, installTime(context))
            .put("pid", Process.myPid())
            .put("recordedAt", System.currentTimeMillis())
        prefs(context).edit().putString(ACTIVE, record.toString()).commit()
    }

    fun finished(context: Context) {
        prefs(context).edit().remove(ACTIVE).commit()
    }

    fun silenceEndedEarly(context: Context, windows: List<SilenceWindow>) {
        val record = JSONObject().put("id", UUID.randomUUID().toString())
            .put("prayer", windows.map { it.prayer }.distinct().singleOrNull()?.name)
            .put("day", windows.map { it.prayerDay }.distinct().singleOrNull()?.toString())
        prefs(context).edit().putString(PENDING, record.toString()).commit()
    }

    fun recover(context: Context): Recovery {
        val state = prefs(context)
        val active = state.getString(ACTIVE, null)
        val unexpected = active?.let { raw ->
            val record = runCatching { JSONObject(raw) }.getOrNull()
            record != null && record.has(INSTALL_TIME) && !endedByUpdate(context, record, state)
        } ?: false
        // Earlier notices recorded a stopped request, regardless of what happened to silence.
        if (active != null || state.contains(LEGACY_PENDING)) {
            state.edit().remove(ACTIVE).remove(LEGACY_PENDING).commit()
        }
        return Recovery(wasObserving = active != null, unexpectedInterruption = unexpected)
    }

    private fun endedByUpdate(context: Context, record: JSONObject, state: SharedPreferences): Boolean {
        val updatedAt = installTime(context)
        if (record.optLong(INSTALL_TIME) == updatedAt) return false
        val recordedAt = record.optLong("recordedAt")
        val pid = record.optInt("pid")
        // A genuine process loss may have preceded an update while the app was closed.
        if (Build.VERSION.SDK_INT >= 34 && pid > 0) {
            val exit = runCatching {
                context.getSystemService(ActivityManager::class.java)
                    .getHistoricalProcessExitReasons(context.packageName, pid, 1)
                    .firstOrNull()
            }.getOrNull()
            if (exit != null && exit.timestamp >= recordedAt && exit.reason != ApplicationExitInfo.REASON_UNKNOWN) {
                return exit.reason == ApplicationExitInfo.REASON_PACKAGE_UPDATED
            }
        }
        // Older Android versions do not identify package updates in process exit history.
        return updatedAt in recordedAt..state.getLong("window_end", Long.MAX_VALUE)
    }

    fun pending(context: Context): MosqueObservationInterruption? {
        val raw = prefs(context).getString(PENDING, null) ?: return null
        return runCatching {
            val record = JSONObject(raw)
            MosqueObservationInterruption(
                record.getString("id"),
                record.optString("prayer").toEnumOrNull<Prayer>(),
                record.optString("day").takeIf { it.isNotEmpty() }?.let(LocalDate::parse),
            )
        }.getOrNull()
    }

    fun acknowledge(context: Context, id: String) = synchronized(SilenceCoordinator.serial) {
        if (pending(context)?.id == id) prefs(context).edit().remove(PENDING).commit()
        Unit
    }

    fun observe(context: Context, onChange: () -> Unit): () -> Unit {
        val state = prefs(context)
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == PENDING || key == null) onChange()
        }
        state.registerOnSharedPreferenceChangeListener(listener)
        return { state.unregisterOnSharedPreferenceChangeListener(listener) }
    }
}
