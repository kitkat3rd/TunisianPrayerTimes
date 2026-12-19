package com.tunisianprayertimes

import android.content.Context
import android.os.Bundle
import android.os.SystemClock
import com.tunisianprayertimes.mosque.MosqueReportDelivery
import com.tunisianprayertimes.mosque.MosqueReportStore
import com.tunisianprayertimes.mosque.atomic
import com.tunisianprayertimes.place.PrayerPlace
import java.time.LocalDate
import java.time.ZoneOffset
import org.json.JSONObject

/** Counts an opted-in first launcher task. A later task cannot replace an abandoned start. */
internal class FirstRunTimetableSession private constructor(
    private val app: Context,
    private val taskId: Int,
    private val elapsedRealtime: () -> Long,
    private val cohortDay: () -> String,
    private var enrolled: Boolean,
) {
    private var closed = false

    fun save(outState: Bundle) {
        if (closed) return
        outState.putBoolean(STATE_CANDIDATE, true)
        outState.putBoolean(STATE_ENROLLED, enrolled)
    }

    fun detach() {
        if (active === this) active = null
    }

    private fun close() {
        closed = true
        detach()
    }

    private fun sharingChanged(enabled: Boolean) {
        if (!enabled) {
            close()
            return
        }
        if (closed || enrolled) return
        enrolled = update { store ->
            if (store.value(KEY_SESSION) == null) {
                val day = cohortDay()
                val build = BuildConfig.VERSION_CODE
                val state = JSONObject()
                    .put("day", day)
                    .put("build", build)
                    .put("channel", BuildConfig.MOSQUE_REPORT_CHANNEL)
                    .put("elapsedStart", elapsedRealtime())
                    .put("suggested", false)
                store.put(KEY_SESSION, state.toString())
                store.addAppCounts("onboarding", day, build, mapOf("started" to 1))
            }
        }
    }

    /** The input must match the timetable actually visible, including during place changes. */
    fun timetableShown(context: Context, displayedPlace: PrayerPlace, confirmed: Boolean, hasPrayerTime: Boolean) {
        if (closed || !hasPrayerTime || displayedPlace != PrefsManager.getPlace(context)) return
        if (PrefsManager.isFirstLaunch(context) || confirmed != PrefsManager.hasConfirmedPlace(context)) return
        if (!enrolled) {
            close() // The first timetable preceded consent. A later change must never backfill it.
            return
        }
        val committed = update { store ->
            val raw = store.value(KEY_SESSION) ?: return@update
            if (raw == COMPLETE) return@update
            val state = JSONObject(raw)
            if (!confirmed && state.getBoolean("suggested")) return@update
            val elapsed = elapsedRealtime() - state.getLong("elapsedStart")
            if (elapsed < 0) return@update
            val stage = if (confirmed) "confirmed" else "suggested"
            val counts = mapOf(stage to 1, (stage + "_" + elapsedBucket(elapsed)) to 1)
            store.addAppCounts(
                "onboarding", state.getString("day"), state.getInt("build"), counts, state.getString("channel"),
            )
            store.put(KEY_SESSION, if (confirmed) COMPLETE else state.put("suggested", true).toString())
        }
        if (confirmed && committed) close()
    }

    /** Advance the local task and add its aggregate in the same commit, independent of delivery. */
    private fun update(action: (MosqueReportStore) -> Unit): Boolean = runCatching {
        val store = MosqueReportStore.get(app)
        val committed = store.db.atomic {
            if (!MosqueReportStore.enabled(app)) return@atomic false
            action(store)
            true
        }
        // Startup recovery can arrange delivery if WorkManager is temporarily unavailable.
        if (committed) runCatching { MosqueReportDelivery.scheduleNew(app, store) }
        committed
    }.getOrDefault(false)

    companion object {
        private const val KEY_SESSION = "first_party_timetable_session"
        private const val COMPLETE = "complete"
        private const val STATE_CANDIDATE = "first_party_timetable_candidate"
        private const val STATE_ENROLLED = "first_party_timetable_enrolled"
        // Accessed only from activity lifecycle and consent callbacks on the main thread.
        private var active: FirstRunTimetableSession? = null

        fun sharingChangedInTask(taskId: Int, enabled: Boolean) {
            active?.takeIf { it.taskId == taskId }?.sharingChanged(enabled)
        }

        fun open(
            context: Context,
            taskId: Int,
            freshOrdinaryLaunch: Boolean,
            savedInstanceState: Bundle?,
            elapsedRealtime: () -> Long = SystemClock::elapsedRealtime,
            cohortDay: () -> String = { LocalDate.now(ZoneOffset.UTC).toString() },
        ): FirstRunTimetableSession? {
            if (savedInstanceState != null) {
                if (!savedInstanceState.getBoolean(STATE_CANDIDATE)) return null
            } else if (!freshOrdinaryLaunch || !PrefsManager.claimFirstLauncherTask(context)) {
                return null
            }
            val app = context.applicationContext
            val savedEnrollment = savedInstanceState?.getBoolean(STATE_ENROLLED) == true
            val state = runCatching { MosqueReportStore.get(app).value(KEY_SESSION) }.getOrNull()
            if (state == COMPLETE || savedEnrollment && state == null) return null
            val session = FirstRunTimetableSession(app, taskId, elapsedRealtime, cohortDay, state != null)
            active = session
            if (savedInstanceState == null && MosqueReportStore.enabled(app)) session.sharingChanged(true)
            return session
        }

        private fun elapsedBucket(millis: Long): String = when {
            millis < 10_000 -> "0_9s"
            millis < 30_000 -> "10_29s"
            millis < 60_000 -> "30_59s"
            millis < 120_000 -> "60_119s"
            millis < 300_000 -> "120_299s"
            else -> "300s_plus"
        }
    }
}
