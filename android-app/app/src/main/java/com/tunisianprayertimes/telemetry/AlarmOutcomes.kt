package com.tunisianprayertimes.telemetry

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import com.tunisianprayertimes.BuildConfig
import com.tunisianprayertimes.mosque.MosqueReportDelivery
import com.tunisianprayertimes.mosque.MosqueReportStore
import com.tunisianprayertimes.mosque.atomic
import java.time.Instant
import java.time.ZoneOffset

/** Counts successfully armed occurrences. Keys and exact alarm times stay in the no-backup ledger. */
internal object AlarmOutcomes {
    private const val ON_TIME_MS = 60_000L
    // The wake scheduler can recover a delivery after reboot or process death within twelve hours.
    private const val DELIVERY_GRACE_MS = 12 * 60 * 60_000L
    private const val RETENTION_MS = 14 * 24 * 60 * 60_000L

    enum class Outcome(val counter: String) {
        PLAYBACK_STARTED("playback_started"), VIBRATION_STARTED("vibration_started"),
        SUPPRESSED("suppressed"), FAILED("failed")
    }

    fun createTables(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE IF NOT EXISTS alarm_occurrences (
                feature TEXT NOT NULL, alarm_key TEXT NOT NULL, due_ms INTEGER NOT NULL,
                build INTEGER NOT NULL, channel TEXT NOT NULL, armed INTEGER NOT NULL DEFAULT 0,
                schedule_failed INTEGER NOT NULL DEFAULT 0, last_failure_ms INTEGER,
                counted_due INTEGER NOT NULL DEFAULT 0,
                received INTEGER NOT NULL DEFAULT 0, terminal TEXT, PRIMARY KEY(feature,alarm_key,due_ms)
            )"""
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS alarm_occurrences_due ON alarm_occurrences(due_ms)")
    }

    private data class Occurrence(val feature: String, val key: String, val at: Long) {
        fun arguments() = arrayOf(feature, key, at.toString())
        val valid get() = (feature == "wake" || feature == "adhan") && key.isNotEmpty() && at > 0
    }

    private data class State(
        val build: Int, val channel: String, val armed: Boolean, val scheduleFailed: Boolean, val latestArmFailed: Boolean, val due: Boolean,
        val received: Boolean, val terminal: Boolean,
    )

    private data class Due(val alarm: Occurrence, val build: Int, val channel: String, val counted: Boolean)

    private const val MATCH = "feature=? AND alarm_key=? AND due_ms=?"

    private fun state(db: SQLiteDatabase, alarm: Occurrence): State? =
        db.rawQuery(
            "SELECT build,armed,schedule_failed,last_failure_ms,counted_due,received,terminal,channel FROM alarm_occurrences WHERE " + MATCH,
            alarm.arguments(),
        ).use { cursor ->
            if (!cursor.moveToFirst()) null else State(
                cursor.getInt(0), cursor.getString(7), cursor.getInt(1) != 0, cursor.getInt(2) != 0,
                !cursor.isNull(3), cursor.getInt(4) != 0, cursor.getInt(5) != 0, !cursor.isNull(6),
            )
        }

    private fun day(at: Long): String = Instant.ofEpochMilli(at).atZone(ZoneOffset.UTC).toLocalDate().toString()

    private fun update(c: Context, action: (MosqueReportStore) -> Boolean) {
        try {
            val store = MosqueReportStore.get(c)
            val changed = store.db.atomic { MosqueReportStore.enabled(c) && action(store) }
            if (changed) MosqueReportDelivery.scheduleNew(c, store)
        } catch (error: Exception) {
            // A full database or unavailable WorkManager must never interrupt the alarm itself.
            Log.w("AlarmOutcomes", "Could not update alarm telemetry", error)
        }
    }

    fun armed(c: Context, feature: String, key: String, at: Long) {
        val alarm = Occurrence(feature, key, at)
        if (!alarm.valid) return
        update(c) { store ->
            val existing = state(store.db, alarm)
            when {
                existing == null -> store.db.execSQL(
                    "INSERT INTO alarm_occurrences(feature,alarm_key,due_ms,build,channel,armed) VALUES(?,?,?,?,?,1)",
                    arrayOf<Any>(feature, key, at, BuildConfig.VERSION_CODE, BuildConfig.MOSQUE_REPORT_CHANNEL),
                )
                existing.armed && !existing.latestArmFailed -> return@update false
                else -> store.db.execSQL(
                    "UPDATE alarm_occurrences SET armed=1,build=?,channel=?,last_failure_ms=NULL WHERE " + MATCH,
                    arrayOf<Any>(
                        if (existing.armed) existing.build else BuildConfig.VERSION_CODE,
                        if (existing.armed) existing.channel else BuildConfig.MOSQUE_REPORT_CHANNEL, feature, key, at,
                    ),
                )
            }
            true
        }
    }

    fun scheduleFailed(c: Context, feature: String, key: String, at: Long, now: Long = System.currentTimeMillis()) {
        val alarm = Occurrence(feature, key, at)
        if (!alarm.valid) return
        update(c) { store ->
            val existing = state(store.db, alarm)
            if (existing?.latestArmFailed == true) return@update false
            if (existing == null) {
                store.db.execSQL(
                    "INSERT INTO alarm_occurrences(feature,alarm_key,due_ms,build,channel,schedule_failed,last_failure_ms) VALUES(?,?,?,?,?,1,?)",
                    arrayOf<Any>(feature, key, at, BuildConfig.VERSION_CODE, BuildConfig.MOSQUE_REPORT_CHANNEL, now),
                )
            } else {
                store.db.execSQL(
                    "UPDATE alarm_occurrences SET schedule_failed=1,last_failure_ms=? WHERE " + MATCH,
                    arrayOf<Any>(now, feature, key, at),
                )
            }
            if (existing?.scheduleFailed == true) return@update false
            store.addAppCounts(feature, day(now), BuildConfig.VERSION_CODE, mapOf("schedule_failed" to 1))
            true
        }
    }

    fun received(c: Context, feature: String, key: String, at: Long, now: Long = System.currentTimeMillis()) {
        val alarm = Occurrence(feature, key, at)
        if (!alarm.valid) return
        update(c) { store ->
            val existing = state(store.db, alarm) ?: return@update false
            if (!existing.armed || existing.received || existing.terminal) return@update false
            val timing = if (now - at <= ON_TIME_MS) "receiver_on_time" else "receiver_late"
            val counts = mutableMapOf(timing to 1)
            if (!existing.due) counts["due"] = 1
            store.addAppCounts(feature, day(at), existing.build, counts, existing.channel)
            store.db.execSQL("UPDATE alarm_occurrences SET received=1,counted_due=1 WHERE " + MATCH, alarm.arguments())
            true
        }
    }

    fun finished(c: Context, feature: String, key: String, at: Long, outcome: Outcome) {
        val alarm = Occurrence(feature, key, at)
        if (!alarm.valid) return
        update(c) { store ->
            val existing = state(store.db, alarm) ?: return@update false
            if (!existing.armed || existing.terminal) return@update false
            val counts = mutableMapOf(outcome.counter to 1)
            if (!existing.due) counts["due"] = 1
            store.addAppCounts(feature, day(at), existing.build, counts, existing.channel)
            store.db.execSQL(
                "UPDATE alarm_occurrences SET terminal=?,counted_due=1 WHERE " + MATCH,
                arrayOf<Any>(outcome.counter, feature, key, at),
            )
            true
        }
    }

    fun cancel(c: Context, feature: String, key: String, at: Long, now: Long = System.currentTimeMillis()) {
        val alarm = Occurrence(feature, key, at)
        if (!alarm.valid || at <= now) return
        update(c) { store ->
            val existing = state(store.db, alarm) ?: return@update false
            if (!existing.armed || existing.due) return@update false
            discardRegistration(store.db, alarm, existing.latestArmFailed)
            store.addAppCounts(feature, day(now), BuildConfig.VERSION_CODE, mapOf("cancelled" to 1))
            true
        }
    }

    private fun discardRegistration(db: SQLiteDatabase, alarm: Occurrence, latestArmFailed: Boolean) {
        if (latestArmFailed) {
            // Repeated failed repairs of the same cancelled platform slot count only once.
            db.execSQL("UPDATE alarm_occurrences SET armed=0 WHERE " + MATCH, alarm.arguments())
        } else {
            db.delete("alarm_occurrences", MATCH, alarm.arguments())
        }
    }

    /** Called with the scheduler's complete set. Never infer cancellation from disappearance after the due time. */
    fun retainFuture(c: Context, feature: String, scheduled: Map<String, Long>, now: Long = System.currentTimeMillis()) {
        if (feature != "wake" && feature != "adhan") return
        update(c) { store ->
            val removed = store.db.rawQuery(
                "SELECT alarm_key,due_ms,last_failure_ms FROM alarm_occurrences WHERE feature=? AND armed=1 AND counted_due=0 AND due_ms>?",
                arrayOf(feature, now.toString()),
            ).use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        val key = cursor.getString(0)
                        val at = cursor.getLong(1)
                        if (scheduled[key] != at) add(Occurrence(feature, key, at) to !cursor.isNull(2))
                    }
                }
            }
            for ((alarm, latestArmFailed) in removed) discardRegistration(store.db, alarm, latestArmFailed)
            val cancellations = removed.count { !it.second }
            if (cancellations > 0) {
                store.addAppCounts(feature, day(now), BuildConfig.VERSION_CODE, mapOf("cancelled" to cancellations))
            }
            removed.isNotEmpty()
        }
    }

    /** Run after startup/repair and periodically. Cohorts beyond transport retention are discarded locally. */
    fun reconcile(c: Context, now: Long = System.currentTimeMillis()) {
        update(c) { store ->
            val oldest = (now - RETENTION_MS).toString()
            store.db.delete("alarm_occurrences", "due_ms<? OR (armed=0 AND last_failure_ms<?)", arrayOf(oldest, oldest))
            val staleAt = now - DELIVERY_GRACE_MS
            val due = store.db.rawQuery(
                """SELECT feature,alarm_key,due_ms,build,channel,counted_due FROM alarm_occurrences
                   WHERE armed=1 AND terminal IS NULL AND due_ms<=? AND (counted_due=0 OR due_ms<=?)""",
                arrayOf(now.toString(), staleAt.toString()),
            ).use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        add(Due(Occurrence(cursor.getString(0), cursor.getString(1), cursor.getLong(2)),
                            cursor.getInt(3), cursor.getString(4), cursor.getInt(5) != 0))
                    }
                }
            }
            for ((alarm, build, channel, counted) in due) {
                val counts = mutableMapOf<String, Int>()
                if (!counted) counts["due"] = 1
                if (alarm.at <= staleAt) counts["unresolved"] = 1
                store.addAppCounts(alarm.feature, day(alarm.at), build, counts, channel)
                store.db.execSQL(
                    "UPDATE alarm_occurrences SET counted_due=1, terminal=? WHERE " + MATCH,
                    arrayOf<Any?>(if (alarm.at <= staleAt) "unresolved" else null, alarm.feature, alarm.key, alarm.at),
                )
            }
            due.isNotEmpty()
        }
    }
}
