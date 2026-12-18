package com.tunisianprayertimes.mosque

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.os.Build
import com.tunisianprayertimes.BuildConfig
import com.tunisianprayertimes.telemetry.AlarmOutcomes
import java.io.File
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import org.json.JSONObject

/** One database in noBackupFilesDir. No table carries an account or installation identifier. */
internal class MosqueReportStore
private constructor(private val app: Context, val db: SQLiteDatabase) {
    init {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS windows (key TEXT PRIMARY KEY, end_ms INTEGER NOT NULL, state TEXT NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS outbox (id TEXT PRIMARY KEY, kind TEXT NOT NULL, created INTEGER NOT NULL, body TEXT NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS receipts (id TEXT PRIMARY KEY, secret TEXT NOT NULL, kind TEXT NOT NULL, status TEXT NOT NULL, created INTEGER NOT NULL)"
        )
        db.execSQL("CREATE TABLE IF NOT EXISTS local (key TEXT PRIMARY KEY, value TEXT NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS walk_windows (key TEXT PRIMARY KEY, id TEXT NOT NULL, start INTEGER, end INTEGER, meta TEXT)")
        db.execSQL("CREATE TABLE IF NOT EXISTS walk_samples (window TEXT, at INTEGER, kind TEXT, lon REAL, lat REAL, accuracy REAL)")
        db.execSQL("CREATE INDEX IF NOT EXISTS walk_sample_window ON walk_samples(window,at)")
        db.execSQL("CREATE TABLE IF NOT EXISTS walk_shapes (window TEXT, shape TEXT, PRIMARY KEY(window,shape))")
        db.atomic {
            WalkEvidenceSelection.createTable(db)
            db.execSQL("""CREATE TABLE IF NOT EXISTS boundary_counts (
                dimensions TEXT PRIMARY KEY, observations INTEGER NOT NULL, created INTEGER NOT NULL)""")
            db.execSQL(
                """CREATE TABLE IF NOT EXISTS app_counts (
                    feature TEXT NOT NULL, day TEXT NOT NULL, build INTEGER NOT NULL, channel TEXT NOT NULL,
                    counts TEXT NOT NULL, PRIMARY KEY(feature,day,build,channel))"""
            )
            AlarmOutcomes.createTables(db)
            if (db.version < 2) {
                db.execSQL("ALTER TABLE outbox ADD COLUMN urgent INTEGER NOT NULL DEFAULT 0")
                // Legacy participation covered a different recipient for app usage statistics.
                clearMetrics()
                db.version = 2
            }
            if (db.version < 3) {
                db.execSQL("ALTER TABLE app_counts ADD COLUMN created INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE app_counts SET created=CAST(strftime('%s', day) AS INTEGER)*1000")
                db.version = 3
            }
            if (db.version < 4) {
                // Preserve capacity for general app counters when many public boundary groups are queued.
                db.execSQL("ALTER TABLE outbox ADD COLUMN metric_schema INTEGER NOT NULL DEFAULT 0")
                db.version = 4
            }
            if (db.version < 5) {
                // How old a reading was when it arrived, and the speed Android gave with it.
                db.execSQL("ALTER TABLE walk_samples ADD COLUMN age INTEGER")
                db.execSQL("ALTER TABLE walk_samples ADD COLUMN speed REAL")
                db.version = 5
            }
        }
    }

    fun value(key: String): String? =
        db.rawQuery("SELECT value FROM local WHERE key=?", arrayOf(key)).use {
            if (it.moveToFirst()) it.getString(0) else null
        }

    fun put(key: String, value: String) {
        db.execSQL("INSERT OR REPLACE INTO local VALUES (?,?)", arrayOf(key, value))
        if (key == "participation" || key == "participation_since") sharedSince = null
    }

    // Read on every location fix, so the answer stays in memory between changes.
    @Volatile private var sharedSince: Long? = null

    /**
     * The one choice behind every automatic report: counts, public boundary observations and walks.
     * Returns when this installation began to share, or 0 when it does not share.
     */
    fun sharingSince(): Long = sharedSince ?: db.atomic {
        val on = when (value("participation")) {
            SHARING_ON -> true
            SHARING_OFF -> false
            // No choice yet, or a choice made for an earlier and narrower description.
            else -> SHARING_BY_DEFAULT
        }
        if (!on) 0L
        else value("participation_since")?.toLongOrNull()?.takeIf { it > 0 }
            ?: System.currentTimeMillis().also { put("participation_since", it.toString()) }
    }.also { sharedSince = it }

    val sharing: Boolean get() = sharingSince() > 0

    /** Caller holds the transaction. Records the person's own choice. Sharing that is already on keeps its start. */
    fun chooseSharing(on: Boolean, now: Long) {
        val since = if (on) sharingSince().takeIf { it > 0 } ?: now else 0L
        put("participation", if (on) SHARING_ON else SHARING_OFF)
        put("participation_since", since.toString())
    }

    fun window(key: String): JSONObject? =
        db.rawQuery("SELECT state FROM windows WHERE key=?", arrayOf(key)).use {
            if (it.moveToFirst()) JSONObject(it.getString(0)) else null
        }

    fun save(key: String, state: JSONObject) {
        db.execSQL(
            "INSERT OR REPLACE INTO windows VALUES (?,?,?)",
            arrayOf<Any>(key, state.getLong("end"), state.toString()),
        )
    }

    fun keys(sql: String, vararg args: String): List<String> =
        db.rawQuery(sql, arrayOf(*args)).use {
            buildList { while (it.moveToNext()) add(it.getString(0)) }
        }

    data class Queued(val id: String, val kind: String)

    val newlyQueued = java.util.concurrent.ConcurrentLinkedQueue<Queued>()
    var batchWorkEnqueued = false // accessed under the MosqueReportDelivery scheduling lock

    /** Caller holds the transaction that advances the measured operation or first-run stage. */
    fun addAppCounts(
        feature: String,
        day: String,
        build: Int,
        counts: Map<String, Int>,
        channel: String = BuildConfig.MOSQUE_REPORT_CHANNEL,
        observedAt: Long = System.currentTimeMillis(),
    ) {
        if (!sharing || counts.isEmpty()) return
        val args = arrayOf(feature, day, build.toString(), channel)
        val previous = db.rawQuery(
            "SELECT counts,created FROM app_counts WHERE feature=? AND day=? AND build=? AND channel=?",
            args,
        ).use { rows -> if (rows.moveToFirst()) rows.getString(0) to rows.getLong(1) else null }
        val current = previous?.takeIf { it.second >= observedAt - OUTBOX_RETENTION_MS }
        val merged = current?.first?.let(::JSONObject) ?: JSONObject()
        for ((key, amount) in counts) {
            require(amount > 0)
            merged.increment(key, amount)
        }
        db.execSQL(
            "INSERT OR REPLACE INTO app_counts(feature,day,build,channel,counts,created) VALUES(?,?,?,?,?,?)",
            arrayOf<Any>(feature, day, build, channel, merged.toString(), current?.second ?: observedAt),
        )
        if (feature != "delivery" && previous != null && current == null) recordLoss("expired", 1, observedAt)
    }

    /** Caller holds the transaction. Only geometry verified against the shipped catalogue reaches here. */
    fun addBoundaryObservation(
        catalogueId: String,
        boundaryRevision: String,
        transition: String,
        sector: String,
        position: String,
        accuracy: String,
        observedAt: Long,
    ) {
        if (!sharing) return
        val dimensions = JSONObject()
            .put("schema", 3)
            .put("day", Instant.ofEpochMilli(observedAt).atZone(ZoneOffset.UTC).toLocalDate().toString())
            .put("channel", BuildConfig.MOSQUE_REPORT_CHANNEL)
            .put("build", BuildConfig.VERSION_CODE)
            .put("detector", DETECTOR_VERSION)
            .put("catalogue_id", catalogueId)
            .put("boundary_revision", boundaryRevision)
            .put("transition", transition)
            .put("sector", sector)
            .put("position", position)
            .put("accuracy", accuracy)
            .toString()
        db.execSQL(
            "INSERT OR IGNORE INTO boundary_counts(dimensions,observations,created) VALUES (?,0,?)",
            arrayOf<Any>(dimensions, observedAt),
        )
        db.execSQL(
            "UPDATE boundary_counts SET observations=MIN(1000000,observations+1),created=MIN(created,?) WHERE dimensions=?",
            arrayOf<Any>(observedAt, dimensions),
        )
        // Keep the most recent contexts when an offline phone observes many distinct boundaries.
        val evicted = db.delete("boundary_counts", """rowid IN (
            SELECT rowid FROM boundary_counts ORDER BY created DESC,rowid DESC LIMIT -1 OFFSET 128)""", null)
        if (evicted > 0) recordLoss("evicted", evicted, observedAt)
    }

    fun expireAppCounts(now: Long) {
        val cutoff = now - OUTBOX_RETENTION_MS
        val expired = db.rawQuery(
            "SELECT COUNT(*) FROM app_counts WHERE created<? AND feature!='delivery'",
            arrayOf(cutoff.toString()),
        ).use { it.moveToFirst(); it.getInt(0) }
        db.execSQL("DELETE FROM app_counts WHERE created<?", arrayOf(cutoff))
        val expiredBoundaries = db.delete("boundary_counts", "created<?", arrayOf(cutoff.toString()))
        if (expired + expiredBoundaries > 0) recordLoss("expired", expired + expiredBoundaries, now)
    }

    /** Transfer each day's accumulated deltas into immutable, independently retryable reports. */
    fun sealAppCounts(now: Long) = db.atomic {
        if (!sharing) {
            db.execSQL("DELETE FROM app_counts")
            db.execSQL("DELETE FROM boundary_counts")
            return@atomic
        }
        expireAppCounts(now)
        val batches = db.rawQuery("SELECT feature,day,build,channel,counts,created FROM app_counts", null).use { rows ->
            buildList {
                while (rows.moveToNext()) {
                    add(
                        JSONObject().put("schema", 2)
                            .put("feature", rows.getString(0))
                            .put("day", rows.getString(1))
                            .put("build", rows.getInt(2))
                            .put("channel", rows.getString(3))
                            .put("counts", JSONObject(rows.getString(4))) to rows.getLong(5)
                    )
                }
            }
        }
        db.execSQL("DELETE FROM app_counts")
        batches.forEach { (body, created) -> queue(APP_METRICS, body, created) }
        db.rawQuery("SELECT dimensions,observations,created FROM boundary_counts", null).use { rows ->
            while (rows.moveToNext()) {
                val body = JSONObject(rows.getString(0))
                    .put("counts", JSONObject().put("observations", rows.getInt(1)))
                queue(APP_METRICS, body, rows.getLong(2))
            }
        }
        db.execSQL("DELETE FROM boundary_counts")
    }

    fun queue(kind: String, body: JSONObject, now: Long): String {
        val id = body.optString("id").ifBlank { UUID.randomUUID().toString() }
        body.put("id", id)
        val urgent = kind == "metrics" && body.optString("kind") == "fault"
        db.execSQL(
            "INSERT OR IGNORE INTO outbox(id,kind,created,body,urgent,metric_schema) VALUES (?,?,?,?,?,?)",
            arrayOf<Any>(id, kind, now, body.toString(), if (urgent) 1 else 0, body.optInt("schema")),
        )
        if (isAutomatic(kind)) {
            // Independent limits keep routine app batches from displacing mosque faults.
            val limit = if (kind == "metrics") 256 else 128
            val overflow = keys(
                "SELECT id FROM outbox WHERE kind=? ORDER BY urgent DESC,(metric_schema=3) ASC,created DESC,rowid DESC LIMIT -1 OFFSET ?",
                kind,
                limit.toString(),
            )
            overflow.forEach { removeMetric(it, "evicted") }
        }
        newlyQueued.add(Queued(id, kind))
        return id
    }

    /** Called under a transaction. Loss of a delivery diagnostic never generates another one. */
    fun removeMetric(id: String, reason: String) {
        val raw = keys("SELECT body FROM outbox WHERE id=? AND kind IN ('metrics','app_metrics')", id)
            .singleOrNull() ?: return
        db.execSQL("DELETE FROM outbox WHERE id=?", arrayOf(id))
        if (JSONObject(raw).optString("feature") != "delivery") recordLoss(reason, 1, System.currentTimeMillis())
    }

    private fun recordLoss(reason: String, count: Int, now: Long) {
        val day = Instant.ofEpochMilli(now).atZone(ZoneOffset.UTC).toLocalDate().toString()
        addAppCounts("delivery", day, BuildConfig.VERSION_CODE, mapOf(reason to count), observedAt = now)
    }

    fun clearMetrics() {
        db.execSQL("DELETE FROM windows")
        db.execSQL("DELETE FROM outbox WHERE kind IN ('metrics','app_metrics')")
        db.execSQL("DELETE FROM app_counts")
        db.execSQL("DELETE FROM boundary_counts")
        db.execSQL("DELETE FROM alarm_occurrences")
        db.execSQL(
            "DELETE FROM local WHERE key NOT IN ('participation','participation_since','volunteer_trial','lastQuestion')"
        )
    }

    companion object {
        const val APP_METRICS = "app_metrics"
        // Not "on": an earlier scheme stored that for a narrower description, and it must not carry over.
        const val SHARING_ON = "sharing_on"
        const val SHARING_OFF = "off"

        /** Development builds (debug and daily) share until the switch is turned off. Release builds ask first. */
        fun sharesByDefault(channel: String): Boolean = channel == "dev"
        private val SHARING_BY_DEFAULT = sharesByDefault(BuildConfig.MOSQUE_REPORT_CHANNEL)
        // 6: a silent location no longer ends a confirmed visit, and the timetable holds until a clear answer.
        // 7: a reading that comes late is used, not dropped, and a precise request that is slow to start is
        //    left running.
        const val DETECTOR_VERSION = 8
        const val OUTBOX_RETENTION_MS = 14 * 24 * 60 * 60_000L
        fun isAutomatic(kind: String): Boolean = kind == "metrics" || kind == APP_METRICS

        @Volatile private var singleton: MosqueReportStore? = null

        fun get(c: Context): MosqueReportStore {
            val app = c.applicationContext
            return singleton?.takeIf { it.app === app }
                ?: synchronized(this) {
                    singleton?.takeIf { it.app === app }
                        ?: MosqueReportStore(
                                app,
                                SQLiteDatabase.openOrCreateDatabase(
                                    File(app.noBackupFilesDir, "mosque-reports-v1.db"),
                                    null,
                                ),
                            )
                            .also { singleton = it }
                }
        }

        fun sharingSince(c: Context): Long = runCatching { get(c).sharingSince() }.getOrDefault(0L)

        fun enabled(c: Context): Boolean = sharingSince(c) > 0

        fun metadata() =
            JSONObject().apply {
                put("schema", 1)
                put("channel", BuildConfig.MOSQUE_REPORT_CHANNEL)
                put("build", BuildConfig.VERSION_CODE)
                put("detector", DETECTOR_VERSION)
                put("catalogue", BuildConfig.MOSQUE_CATALOG_VERSION)
                put("android_api_level", Build.VERSION.SDK_INT)
                put(
                    "manufacturer",
                    Build.MANUFACTURER.orEmpty().trim().take(100).ifBlank { "Unknown" },
                )
                put("device_model", Build.MODEL.orEmpty().trim().take(100).ifBlank { "Unknown" })
            }
    }
}

internal inline fun <T> SQLiteDatabase.atomic(block: () -> T): T {
    beginTransaction()
    return try {
        block().also { setTransactionSuccessful() }
    } finally {
        endTransaction()
    }
}

internal fun JSONObject.increment(name: String, amount: Int = 1) {
    put(name, (optLong(name) + amount).coerceAtMost(1_000_000))
}

internal fun delayBand(millis: Long): String =
    when {
        millis < 0 -> "unknown"
        millis < 10_000 -> "lt10"
        millis < 30_000 -> "lt30"
        millis < 60_000 -> "lt60"
        else -> "ge60"
    }
