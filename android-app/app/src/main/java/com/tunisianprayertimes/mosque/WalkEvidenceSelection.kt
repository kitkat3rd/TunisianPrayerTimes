package com.tunisianprayertimes.mosque

import android.database.sqlite.SQLiteDatabase
import org.json.JSONObject

/** History belongs to this phone's precise-walk choice. Keys never appear in a report. */
internal object WalkEvidenceSelection {
    private const val DAY = 86_400_000L

    fun createTable(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE IF NOT EXISTS walk_sample_history(
            evidence TEXT NOT NULL, receipt TEXT NOT NULL, touched INTEGER NOT NULL, captured INTEGER NOT NULL,
            pending INTEGER NOT NULL, delivered INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(evidence,receipt,pending))""")
    }

    internal data class Boundary(val id: String, val revision: String, val sector: String, val at: Long) {
        fun json() = JSONObject().put("id", id).put("revision", revision).put("sector", sector).put("at", at)
        fun sameShape(other: Boundary) = id == other.id && revision == other.revision
    }

    internal data class Choice(
        val reason: String,
        val anchors: List<Long>,
        val boundary: Boundary?,
        val entrySector: String,
        val exitSector: String,
        val healthyKeys: Set<String>,
        val faultKey: String?,
        val comparisonKey: String?,
        /** What went wrong, when the walk shows a fault. */
        val incident: String? = null,
    )

    private fun JSONObject.boundary(key: String) = optJSONObject(key)?.let {
        Boundary(it.getString("id"), it.getString("revision"), it.getString("sector"), it.getLong("at"))
    }

    private data class History(val shared: Long, val pending: Boolean)

    private fun history(db: SQLiteDatabase, key: String) =
        db.rawQuery("""SELECT COALESCE(MAX(CASE WHEN pending=0 THEN captured END),0),
            COALESCE(MAX(CASE WHEN pending=1 THEN rowid END),0) > COALESCE(MAX(CASE WHEN pending=0 THEN rowid END),0)
            FROM walk_sample_history WHERE evidence=?""", arrayOf(key)).use {
            it.moveToFirst()
            History(it.getLong(0), it.getInt(1) != 0)
        }

    fun select(
        store: MosqueReportStore,
        window: String,
        meta: JSONObject,
        times: Map<String, Long>,
        now: Long,
    ): Choice? {
        val db = store.db
        db.execSQL("""DELETE FROM walk_sample_history WHERE touched<? OR
            (delivered=0 AND NOT EXISTS (SELECT 1 FROM outbox WHERE kind='walk' AND id=walk_sample_history.receipt))""",
            arrayOf(now - 90 * DAY))
        val detector = meta.optInt("detector")
        val entry = meta.boundary("_arrival")
        val exit = meta.boundary("_departure")
        val near = meta.boundary("_approach")
        val submitted = meta.optBoolean("_submitted")
        val passing = times["trial_pass"]
        val trial = times["trial_start"] ?: passing
        val left = times["trial_exit"]
        val labeledIncident = submitted && meta.optBoolean("_incident")
        val failure = when {
            "release_overdue" in times -> "release_overdue"
            "release_failed" in times -> "release_failed"
            "activation_failed" in times -> "activation_failed"
            labeledIncident && passing != null -> "false_activation"
            labeledIncident && left != null && "activation" in times -> "reported_exit"
            labeledIncident -> "reported_entry"
            // Silence that ended, or passed to the timetable, with no departure seen. The location stopped
            // answering during a visit, or its readings could not tell where the phone was.
            "visit_handover" in times -> "visit_handover"
            "visit_lapsed" in times -> "visit_lapsed"
            "look_unsure" in times -> "look_unsure"
            "visit_quiet" in times -> "visit_quiet"
            else -> null
        }
        val phase = when (failure) {
            "release_overdue", "release_failed", "reported_exit",
            "visit_handover", "visit_lapsed", "look_unsure", "visit_quiet" -> "exit"
            "false_activation" -> "pass"
            else -> "entry"
        }
        val incidentAt = failure?.let(times::get) ?: if (phase == "exit") left else trial
        fun nearAt(time: Long?): Boundary? =
            near?.takeIf { time != null && kotlin.math.abs(it.at - time) <= 120_000L }
        val mixed = entry != null && exit != null && !entry.sameShape(exit)
        val boundary = when {
            meta.optBoolean("_ambiguous") || mixed -> null
            phase == "exit" && failure != null -> exit ?: nearAt(incidentAt) ?: entry
            else -> entry ?: exit ?: nearAt(incidentAt ?: trial)
        }
        val arrival = entry?.takeIf { boundary?.sameShape(it) == true }
        val departure = exit?.takeIf { boundary?.sameShape(it) == true }
        fun context(stage: String, b: Boundary?, at: Long): String {
            if (b != null) return "${b.id}|${b.revision}|$detector|$stage|${b.sector}"
            // Unattributed technical incidents may still have a comparable local segment.
            val cell = db.rawQuery(
                """SELECT CAST(lat*500 AS INTEGER),CAST(lon*500 AS INTEGER) FROM walk_samples
                   WHERE window=? AND lon IS NOT NULL AND at BETWEEN ? AND ?
                   ORDER BY abs(at-?),rowid LIMIT 1""",
                arrayOf(window, (at-120_000).toString(), (at+120_000).toString(), at.toString()),
            ).use { if (it.moveToFirst()) "${it.getInt(0)}|${it.getInt(1)}" else "unlocated" }
            return "local|$cell|$detector|$stage"
        }
        val healthy = mutableSetOf<String>()
        if (failure == null) {
            if ("arrival" in times && "activation" in times)
                healthy += context("entry", arrival, times.getValue("arrival"))
            if ("departure" in times && "release" in times)
                healthy += context("exit", departure, times.getValue("departure"))
            if (submitted && passing != null && "activation" !in times)
                healthy += context("pass", boundary, passing)
        }
        // An exit that no reading showed has no place of its own. It belongs to the mosque that was entered.
        val unseenExit = failure in setOf("visit_handover", "visit_lapsed", "look_unsure", "visit_quiet")
        val phaseBoundary = if (boundary == null) null else when (phase) {
            "exit" -> departure ?: nearAt(incidentAt) ?: arrival.takeIf { unseenExit }
            "pass" -> nearAt(incidentAt) ?: boundary
            else -> arrival ?: nearAt(incidentAt)
        }
        val compareKey = if (failure != null && incidentAt != null) context(phase, phaseBoundary, incidentAt) else null
        val faultKey = compareKey?.let { "$it|$failure" }
        val status = healthy.associateWith { history(db, it) }
        for (key in healthy) db.execSQL("UPDATE walk_sample_history SET touched=? WHERE evidence=?", arrayOf<Any>(now, key))
        val reason = when {
            meta.optBoolean("_sampled") -> "field_sample"
            faultKey != null && history(db, faultKey).shared.let { it == 0L || now - it >= 7 * DAY } -> "incident"
            status.values.any { it.pending } -> "comparison"
            status.any { (key, record) -> !key.startsWith("local|") && record.shared == 0L } -> "reference"
            else -> return null
        }
        val anchors = listOfNotNull(
            times["arrival"], times["departure"], times["activation"], times["release"],
            times["activation_failed"], times["release_failed"], times["release_overdue"], trial, left,
            times["visit_quiet"], times["visit_heard"], times["visit_handover"], times["visit_lapsed"],
            times["timetable"], times["look_unsure"], times["timetable_end_visit"], times["timetable_end_away"],
            times["extra_time"],
        ).distinct()
        return Choice(reason, anchors, boundary, arrival?.sector ?: "unknown", departure?.sector ?: "unknown",
            healthy, faultKey, compareKey, failure)
    }

    /** Reserve an example while waiting for transport. An expired or rejected upload frees the slot. */
    fun saved(db: SQLiteDatabase, choice: Choice, now: Long, receipt: String) {
        fun record(key: String, pending: Boolean) {
            db.execSQL("INSERT OR IGNORE INTO walk_sample_history(evidence,receipt,touched,captured,pending) VALUES(?,?,?,?,?)",
                arrayOf<Any>(key, receipt, now, now, if (pending) 1 else 0))
        }
        for (key in choice.healthyKeys) record(key, false)
        choice.faultKey?.let { record(it, false) }
        choice.comparisonKey?.let { record(it, true) }
        db.execSQL("""DELETE FROM walk_sample_history WHERE rowid IN
            (SELECT rowid FROM walk_sample_history ORDER BY touched DESC,rowid DESC LIMIT -1 OFFSET 256)""")
    }

    fun delivered(db: SQLiteDatabase, receipt: String) {
        db.execSQL("UPDATE walk_sample_history SET delivered=1 WHERE receipt=?", arrayOf(receipt))
    }
}
