package com.tunisianprayertimes.mosque

import android.content.Context
import android.provider.Settings
import com.tunisianprayertimes.mosque.presence.SilenceArea
import com.tunisianprayertimes.silence.SilenceWindow
import org.json.JSONArray
import org.json.JSONObject

/** Same-boot recovery for an already-silenced visit. No coordinates are stored. */
internal data class MosqueVisitCheckpoint(
    val areaId: String,
    val areaRevision: Long,
    val windows: Set<String>,
    val supportedAt: Long,
    val cutoff: Long,
    val continuationEnd: Long,
    val recheckUntil: Long? = null,
    val interrupted: Boolean = false,
) {
    fun matches(area: SilenceArea): Boolean = area.enabled && area.id == areaId && area.revision == areaRevision

    fun save(context: Context): Boolean {
        val boot = bootCount(context)
        if (boot < 0) return false
        val record = JSONObject().put("boot", boot).put("area", areaId).put("revision", areaRevision)
            .put("windows", JSONArray(windows)).put("supportedAt", supportedAt).put("cutoff", cutoff)
            .put("continuationEnd", continuationEnd).put("interrupted", interrupted)
        recheckUntil?.let { record.put("recheckUntil", it) }
        return prefs(context).edit().putString(KEY, record.toString()).commit()
    }

    companion object {
        const val RECHECK_MILLIS = 45_000L
        const val MAX_SUPPORT_AGE_MILLIS = 5 * 60_000L
        private const val KEY = "confirmed_silence_checkpoint"

        private fun prefs(context: Context) = context.getSharedPreferences("mosque_presence", Context.MODE_PRIVATE)
        private fun bootCount(context: Context) = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)

        fun windowKey(window: SilenceWindow) =
            "${MosquePrayerActions.key(window)}:${window.start.toEpochMilli()}:${window.end.toEpochMilli()}"

        fun load(context: Context): MosqueVisitCheckpoint? {
            val saved = prefs(context).getString(KEY, null) ?: return null
            return runCatching {
                val record = JSONObject(saved)
                val boot = bootCount(context)
                if (boot < 0 || record.getInt("boot") != boot) return null
                val windows = record.getJSONArray("windows")
                MosqueVisitCheckpoint(record.getString("area"), record.getLong("revision"),
                    (0 until windows.length()).map(windows::getString).toSet(), record.getLong("supportedAt"),
                    record.getLong("cutoff"), record.getLong("continuationEnd"),
                    record.optLong("recheckUntil", -1).takeIf { it >= 0 }, record.optBoolean("interrupted"))
            }.getOrNull()
        }

        fun clear(context: Context) {
            val state = prefs(context)
            if (state.contains(KEY)) state.edit().remove(KEY).commit()
        }
    }
}
