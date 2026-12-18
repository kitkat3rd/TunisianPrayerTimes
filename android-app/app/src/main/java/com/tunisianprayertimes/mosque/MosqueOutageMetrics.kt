package com.tunisianprayertimes.mosque

import com.tunisianprayertimes.mosque.presence.NO_FIX_FALLBACK_MILLIS
import org.json.JSONArray
import org.json.JSONObject

/** Anonymous diagnostics for no-fix checks that reached the former 90-second cutoff. */
internal object MosqueOutageMetrics {
    private const val OLD_CUTOFF_MS = 90_000L
    private const val MAX_DETAILS = 4
    private const val MAX_OFFSET_SECONDS = 86_400L

    fun note(
        window: JSONObject,
        counts: JSONObject,
        event: String,
        at: Long,
        wall: Long,
        power: PhonePower?,
        availabilityLost: Boolean,
    ) {
        if (event.startsWith("outage_start_")) {
            archive(window)
            window.put("outage", JSONObject().put("clock", at).put("detail", JSONObject()
                .put("window_s", ((wall - window.getLong("start")) / 1000).coerceIn(-MAX_OFFSET_SECONDS, MAX_OFFSET_SECONDS))
                .put("mode", event.removePrefix("outage_start_"))))
            return
        }
        val state = window.optJSONObject("outage") ?: return
        val detail = state.getJSONObject("detail")
        val delay = at - state.getLong("clock")
        if (delay !in 0..MAX_OFFSET_SECONDS * 1000) return
        val offset = delay / 1000
        if (state.optBoolean("ended")) return
        val fellBack = detail.has("fallback_s")
        if (event.startsWith("outage_fix_")) {
            val away = event.startsWith("outage_fix_away_")
            detail.put("fix_s", offset).put("fix_away", away).put("fix_accuracy", event.substringAfterLast('_'))
            if (!fellBack && delay >= OLD_CUTOFF_MS) {
                counts.increment("outage_at_90")
                if (delay < NO_FIX_FALLBACK_MILLIS) {
                    counts.increment("outage_fix_90_120")
                    if (away) counts.increment("outage_away_90_120")
                }
            }
            return
        }
        when (event) {
            "outage_retry" -> detail.put("retry_s", offset)
            "outage_retry_accepted" -> first(detail, "retry_accepted_s", offset)
            "outage_callback" -> first(detail, if (fellBack) "callback_after_fallback_s" else "callback_s", offset)
            "outage_fallback" -> {
                counts.increment("outage_at_90")
                counts.increment("outage_fallback_120")
                detail.put("fallback_s", offset)
                if (availabilityLost) detail.put("provider_unavailable", true)
                if (power != null) detail.put("power", JSONObject()
                    .put("doze", power.idle).put("screen_on", power.screenOn)
                    .put("battery_saver", power.saver).put("battery_exempt", power.exempt)
                    .put("location_saver_mode", power.locationMode))
            }
            "timetable_end_away", "timetable_end_visit" -> if (fellBack) {
                detail.put("decision_s", offset)
                    .put("decision", event.removePrefix("timetable_end_"))
            }
            "outage_end" -> {
                detail.put("end_s", offset)
                if (!fellBack && !detail.has("fix_s") && delay >= OLD_CUTOFF_MS)
                    counts.increment("outage_interrupted_after_90")
                state.put("ended", true)
            }
        }
    }

    fun rule(window: JSONObject, result: String, at: Long) {
        val state = window.optJSONObject("outage") ?: return
        val detail = state.getJSONObject("detail")
        if (!detail.has("fallback_s") || detail.optString("decision") == "visit") return
        val delay = at - state.getLong("clock")
        if (delay !in 0..MAX_OFFSET_SECONDS * 1000) return
        when (result) {
            "activation_ok", "activation_failed" -> if (!state.optBoolean("ended")) {
                detail.put("activation_s", delay / 1000).put("activation", result == "activation_ok")
            }
            "release_ok", "release_failed" -> if (detail.optBoolean("activation") && !detail.optBoolean("release")) {
                detail.put("release_s", delay / 1000).put("release", result == "release_ok")
            }
        }
    }

    fun details(window: JSONObject): JSONArray? {
        val saved = window.optJSONArray("outages")
        val current = window.optJSONObject("outage")?.getJSONObject("detail")?.takeIf(::reachedOldCutoff)
        if (saved == null && current == null) return null
        val result = JSONArray()
        if (saved != null) {
            val slots = if (current == null) MAX_DETAILS else MAX_DETAILS - 1
            for (i in maxOf(0, saved.length() - slots) until saved.length()) result.put(saved.getJSONObject(i))
        }
        if (current != null) result.put(current)
        return result
    }

    private fun archive(window: JSONObject) {
        val current = window.optJSONObject("outage")?.getJSONObject("detail")?.takeIf(::reachedOldCutoff) ?: return
        val saved = window.optJSONArray("outages") ?: JSONArray().also { window.put("outages", it) }
        if (saved.length() == MAX_DETAILS) saved.remove(0)
        saved.put(current)
    }

    private fun reachedOldCutoff(detail: JSONObject): Boolean =
        listOf("fallback_s", "fix_s", "end_s").any { detail.optLong(it, -1) >= OLD_CUTOFF_MS / 1000 }

    private fun first(detail: JSONObject, key: String, value: Long) {
        if (!detail.has(key)) detail.put(key, value)
    }
}
