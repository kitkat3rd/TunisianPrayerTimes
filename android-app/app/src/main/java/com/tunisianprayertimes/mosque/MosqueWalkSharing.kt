package com.tunisianprayertimes.mosque

import android.content.Context
import com.tunisianprayertimes.mosque.presence.PresenceFix
import com.tunisianprayertimes.mosque.presence.SilencePolygon
import java.util.UUID
import java.util.concurrent.Executors
import org.json.JSONArray
import org.json.JSONObject

/**
 * Records the walk of a prayer window, for windows that began after this installation started to share. A walk
 * leaves the phone only when it led to a mosque of the public catalogue and shows something not sent before.
 */
internal object MosqueWalkSharing {
    private const val DAY = 86_400_000L
    private const val LIMIT = 4800
    private val writer = Executors.newSingleThreadExecutor()
    @Volatile private var generation = 0L
    private var active = emptyList<String>()
    private var lastActive = emptyList<String>()
    private var generationSeen = -1L

    private fun since(c: Context): Long = MosqueReportStore.sharingSince(c)

    /** The sharing switch changed. Nothing recorded under the earlier choice is kept or sent. */
    fun choiceChanged(c: Context) {
        generation++
        val db = MosqueReportStore.get(c).db
        db.atomic {
            db.execSQL("DELETE FROM walk_samples")
            db.execSQL("DELETE FROM walk_shapes")
            db.execSQL("DELETE FROM walk_windows")
            db.execSQL("DELETE FROM walk_sample_history")
            db.execSQL("DELETE FROM outbox WHERE kind='walk'")
            db.execSQL("UPDATE receipts SET status='expired' WHERE kind='walk' AND status='queued'")
        }
    }

    private fun write(c: Context, work: MosqueReportStore.() -> Unit) =
        writePrepared(c, { Unit }) { work() }

    private fun <T> writePrepared(c: Context, prepare: () -> T, work: MosqueReportStore.(T) -> Unit) {
        val epoch = since(c)
        val generationAtCall = generation
        if (epoch <= 0L) return
        val app = c.applicationContext
        writer.execute {
            runCatching {
                    if (generationAtCall != generation) return@runCatching
                    // A cold catalogue lookup must not keep the shared report database locked.
                    val prepared = prepare()
                    val store = MosqueReportStore.get(app)
                    store.db.atomic {
                        if (since(app) != epoch || generationAtCall != generation) return@atomic
                        if (generationSeen != generationAtCall) {
                            active = emptyList()
                            lastActive = emptyList()
                            generationSeen = generationAtCall
                        }
                        store.work(prepared)
                    }
                    if (store.newlyQueued.isNotEmpty()) MosqueReportDelivery.scheduleNew(app, store)
                }
                .onFailure { android.util.Log.w("MosqueReports", "Could not record a shared walk") }
        }
    }

    fun scope(c: Context, periods: MosquePeriods) {
        if (since(c) <= 0L) return
        write(c) {
            val eligible = periods.targets.filter { MosquePeriods.earlyStart(it) >= since(c) }
            val ids = eligible.map(MosquePrayerActions::key)
            if (ids != active) {
                if (active.isNotEmpty()) lastActive = active
                active = ids
            }
            val meta = MosqueReportStore.metadata()
            for (w in eligible) {
                val k = MosquePrayerActions.key(w)
                val end = periods.continuationEnd ?: w.end.toEpochMilli()
                val retained = keys("SELECT meta FROM walk_windows WHERE key=?", k).singleOrNull()
                if (retained == null) {
                    val fields =
                        JSONObject().put("prayer", w.prayer.name).put("day", w.prayerDay.toString())
                    for (field in
                        listOf("device_model", "android_api_level", "channel", "build", "detector")) fields.put(
                        field,
                        meta.get(field),
                    )
                    val start = MosquePeriods.earlyStart(w)
                    fields.put("started", start)
                    // When the timetable silences, counted from the start of the walk.
                    fields.put("silence_window", JSONArray().put((w.start.toEpochMilli() - start).coerceAtLeast(0))
                        .put((w.end.toEpochMilli() - start).coerceAtLeast(0)))
                    db.execSQL(
                        "INSERT INTO walk_windows VALUES(?,?,?,?,?)",
                        arrayOf<Any>(k, UUID.randomUUID().toString(), start, end, fields.toString()),
                    )
                    // A field trial can begin just before the detector's first callback. Restore
                    // the original draw and marker; neither depends on what the detector found.
                    value("volunteer_trial")?.takeIf { it.isNotBlank() }?.let(::JSONObject)?.let { trial ->
                        if (trial.has("sampled") && trial.optString("window") == k &&
                            trial.optLong("created") >= maxOf(start, since(c))) {
                            markTrial(k, trial.getLong("created"), trial.optBoolean("pass"), trial.getBoolean("sampled"))
                        }
                    }
                } else {
                    val opened = JSONObject(retained)
                    if (!opened.optBoolean("_mixedBuild") && listOf("detector", "build", "channel").any {
                            opened.opt(it) != meta.opt(it)
                        }) {
                        opened.put("_mixedBuild", true)
                        db.execSQL("UPDATE walk_windows SET meta=? WHERE key=?", arrayOf(opened.toString(), k))
                    }
                    db.execSQL(
                        "UPDATE walk_windows SET end=? WHERE key=? AND end!=?",
                        arrayOf<Any>(end, k, end),
                    )
                }
            }
        }
    }

    /** [age] is how old the reading was when it arrived, in milliseconds. */
    fun fix(c: Context, fix: PresenceFix, at: Long, used: Boolean, age: Long? = null) {
        if (since(c) <= 0 || !fix.point.isValid()) return
        write(c) {
            for (k in active) {
                sample(
                    k,
                    at,
                    if (used) "used" else "rejected",
                    fix.point.longitude,
                    fix.point.latitude,
                    fix.accuracyMeters,
                    age?.takeIf { it in 0..DAY },
                    fix.speedMetersPerSecond?.takeIf { it.isFinite() && it in 0.0..200.0 },
                )
            }
        }
    }

    /** The power state of the phone during this window. A saver that was on at any time stays recorded. */
    fun power(c: Context, power: PhonePower) = write(c) {
        for (key in active) updateMeta(key) { meta ->
            meta.put("battery_saver", power.saver || meta.optBoolean("battery_saver"))
            meta.put("location_saver_mode", maxOf(power.locationMode, meta.optInt("location_saver_mode")))
            meta.put("battery_exempt", power.exempt)
        }
    }

    fun event(c: Context, at: Long, kind: String) =
        write(c) {
            val ids = if (active.isEmpty() && kind.startsWith("release")) lastActive else active
            for (k in ids) {
                sample(k, at, kind, null, null, null)
                if (kind == "release") {
                    val deadline = keys("SELECT end FROM walk_windows WHERE key=?", k).singleOrNull()?.toLongOrNull()
                    val lastWrite = keys("""SELECT kind FROM walk_samples WHERE window=? AND
                        kind IN ('release','release_failed') AND at<? ORDER BY at DESC,rowid DESC LIMIT 1""", k, at.toString()).singleOrNull()
                    val failedAt = if (lastWrite == "release_failed") keys(
                        "SELECT max(at) FROM walk_samples WHERE window=? AND kind='release_failed' AND at<?",
                        k, at.toString(),
                    ).singleOrNull()?.toLongOrNull() else null
                    if ((deadline != null && at > deadline + 5_000) || (failedAt != null && at - failedAt >= 5_000))
                        sample(k, at, "release_overdue", null, null, null)
                }
            }
        }

    /** [polygons] is the outline the detector used. A non-null proof says it is the catalogue's own outline. */
    fun boundary(
        c: Context, at: Long, kind: String, reference: Lazy<PublicBoundaryReference?>, sector: String,
        polygons: List<SilencePolygon>,
    ) =
        writePrepared(c, { reference.value }) { ref ->
            if (kind !in setOf("arrival", "departure", "approach")) return@writePrepared
            if (ref == null) {
                if (kind != "approach") markAmbiguous()
                return@writePrepared
            }
            // The only outline a walk may carry: this public one. A person's own areas are never stored here.
            val geometry = reportGeometry(polygons)
            if (vertices(geometry) <= LIMIT) {
                val outline = JSONObject().put("id", ref.catalogueId).put("revision", ref.revision)
                    .put("geometry", geometry).toString()
                for (key in active) db.execSQL("INSERT OR IGNORE INTO walk_shapes VALUES(?,?)", arrayOf(key, outline))
            }
            for (key in active) updateMeta(key) { meta ->
                val value = WalkEvidenceSelection.Boundary(ref.catalogueId, ref.revision, sector, at)
                if (kind != "approach") {
                    for (field in listOf("_arrival", "_departure")) {
                        val old = meta.optJSONObject(field) ?: continue
                        if (old.getString("id") != value.id || old.getString("revision") != value.revision ||
                            (field == "_" + kind && old.getString("sector") != sector))
                            meta.put("_ambiguous", true)
                    }
                }
                // Keep the first transition to align with the earliest event of that kind used for clipping.
                if (kind == "approach" || !meta.has("_" + kind)) meta.put("_" + kind, value.json())
            }
        }

    fun ambiguousBoundary(c: Context) = write(c) { markAmbiguous() }

    private fun MosqueReportStore.markAmbiguous() {
        for (key in active) updateMeta(key) { it.put("_ambiguous", true) }
    }

    private fun MosqueReportStore.updateMeta(key: String, update: (JSONObject) -> Unit) {
        val raw = keys("SELECT meta FROM walk_windows WHERE key=?", key).singleOrNull() ?: return
        val meta = JSONObject(raw)
        update(meta)
        db.execSQL("UPDATE walk_windows SET meta=? WHERE key=?", arrayOf(meta.toString(), key))
    }

    fun fieldTrialStarted(c: Context, at: Long, passing: Boolean, sampled: Boolean, window: String) =
        write(c) { if (window.isNotEmpty()) markTrial(window, at, passing, sampled) }

    private fun MosqueReportStore.markTrial(window: String, at: Long, passing: Boolean, sampled: Boolean) {
        updateMeta(window) { meta ->
            if (at < meta.getLong("started")) return@updateMeta
            val trials = meta.optJSONObject("_trials") ?: JSONObject().also { meta.put("_trials", it) }
            if (trials.has(at.toString())) return@updateMeta
            trials.put(at.toString(), JSONObject().put("start", at).put("pass", passing).put("sampled", sampled)
                .put("id", UUID.randomUUID().toString()))
            sample(window, at, if (passing) "trial_pass" else "trial_start", null, null, null)
        }
    }

    private fun JSONObject.trial(start: Long?): JSONObject? {
        val trials = optJSONObject("_trials") ?: return null
        val key = start?.toString() ?: trials.keys().asSequence().singleOrNull() ?: return null
        return trials.optJSONObject(key)
    }

    fun fieldTrialExited(c: Context, at: Long, window: String, trialStart: Long? = null) = write(c) {
        if (window.isNotEmpty()) updateMeta(window) { meta ->
            val trial = meta.trial(trialStart) ?: return@updateMeta
            if (!trial.has("exit") && !trial.optBoolean("discarded")) {
                trial.put("exit", at)
                sample(window, at, "trial_exit", null, null, null)
            }
        }
    }

    fun fieldTrialSubmitted(c: Context, window: String, incident: Boolean, trialStart: Long? = null) = write(c) {
        if (window.isNotEmpty()) updateMeta(window) { meta ->
            val trial = meta.trial(trialStart) ?: return@updateMeta
            if (!trial.optBoolean("discarded")) {
                trial.put("submitted", true).put("incident", incident).put("completed", System.currentTimeMillis())
            }
        }
        finishDue(c, System.currentTimeMillis(), false)
    }

    fun fieldTrialDiscarded(c: Context, window: String, trialStart: Long) = write(c) {
        if (window.isNotEmpty()) updateMeta(window) { meta ->
            meta.trial(trialStart)?.put("discarded", true)?.put("completed", System.currentTimeMillis())
        }
        finishDue(c, System.currentTimeMillis(), false)
    }

    private fun MosqueReportStore.sample(
        k: String,
        at: Long,
        kind: String,
        lon: Double?,
        lat: Double?,
        accuracy: Double?,
        age: Long? = null,
        speed: Double? = null,
    ) {
        db.execSQL(
            """INSERT INTO walk_samples(window,at,kind,lon,lat,accuracy,age,speed)
                SELECT key,?,?,?,?,?,?,? FROM walk_windows WHERE key=? AND ? BETWEEN start AND start+86400000""",
            arrayOf<Any?>(
                at,
                kind,
                lon,
                lat,
                accuracy?.takeIf { it.isFinite() && it in 0.0..100000.0 },
                age,
                speed,
                k,
                at,
            ),
        )
    }

    fun finish(c: Context, now: Long, recovering: Boolean = false) = write(c) { finishDue(c, now, recovering) }

    private fun MosqueReportStore.finishDue(c: Context, now: Long, recovering: Boolean) {
        val cutoff = if (recovering) now - MosquePeriods.CONTINUATION_MILLIS else now
        for (key in keys("SELECT key FROM walk_windows WHERE end<=? ORDER BY end,key", cutoff.toString())) {
            if (!recovering && key in active) continue
            val deferred = db.rawQuery("SELECT id,start,end,meta FROM walk_windows WHERE key=?", arrayOf(key)).use { row ->
                if (!row.moveToFirst()) return@use false
                val start = row.getLong(1)
                val end = row.getLong(2)
                if (start < since(c) || now - start >= 14 * DAY) return@use false
                val meta = JSONObject(row.getString(3))
                if (!meta.has("detector") || meta.optBoolean("_mixedBuild")) return@use false
                val trialMap = meta.optJSONObject("_trials")
                val trials = trialMap?.keys()?.asSequence()?.map { trialMap.getJSONObject(it) }?.toList().orEmpty()
                if (now - end < DAY && trials.any { !it.has("completed") }) return@use true
                var sharedTrial = false
                val ordered = trials.sortedBy { it.getLong("start") }
                // Each trial gets the part of the recording since the one before it, so no part is sent twice.
                var after = start
                for ((index, trial) in ordered.withIndex()) {
                    val nextTrial = ordered.getOrNull(index + 1)?.getLong("start")
                    sharedTrial =
                        shareSelected(key, start, end, meta, trial.getString("id"), now, trial, nextTrial, after) || sharedTrial
                    after = maxOf(after, trialThrough(trial, end, nextTrial) + 1)
                }
                if (!sharedTrial) shareSelected(key, start, end, meta, row.getString(0), now, null)
                false
            }
            if (deferred) continue
            db.delete("walk_samples", "window=?", arrayOf(key))
            db.delete("walk_shapes", "window=?", arrayOf(key))
            db.delete("walk_windows", "key=?", arrayOf(key))
        }
    }

    /** Where the part of the recording that belongs to [trial] ends. */
    private fun trialThrough(trial: JSONObject, end: Long, nextTrial: Long?): Long {
        val trialAt = trial.getLong("start")
        val trialEnd = if (trial.has("exit")) trial.getLong("exit") else trial.optLong("completed", end)
        return minOf(nextTrial?.minus(1) ?: Long.MAX_VALUE, maxOf(trialAt, minOf(end, trialEnd)) + 120_000L)
    }

    private fun MosqueReportStore.shareSelected(
        key: String, start: Long, end: Long, raw: JSONObject, id: String, now: Long, trial: JSONObject?, nextTrial: Long? = null,
        after: Long = start,
    ): Boolean {
        val meta = JSONObject(raw.toString())
        val trialAt = trial?.getLong("start")
        val exitAt = trial?.takeIf { it.has("exit") }?.getLong("exit")
        val submitted = trial?.optBoolean("submitted") == true
        val from = trialAt ?: start
        val through = if (trial == null) start + DAY else trialThrough(trial, end, nextTrial)
        if (trial != null) {
            meta.put("_sampled", trial.getBoolean("sampled")).put("_submitted", submitted)
                .put("_incident", trial.optBoolean("incident"))
            for (position in listOf("_arrival", "_departure", "_approach")) {
                val at = meta.optJSONObject(position)?.getLong("at") ?: continue
                if (at !in from..through) meta.remove(position)
            }
        }
        val times = db.rawQuery("""SELECT kind,min(at) FROM walk_samples
            WHERE window=? AND lon IS NULL AND at BETWEEN ? AND ? AND kind NOT IN ('trial_start','trial_pass','trial_exit')
            GROUP BY kind""", arrayOf(key, from.toString(), through.toString())).use { rows ->
            mutableMapOf<String, Long>().apply { while (rows.moveToNext()) put(rows.getString(0), rows.getLong(1)) }
        }
        if (trialAt != null) times[if (trial.getBoolean("pass")) "trial_pass" else "trial_start"] = trialAt
        if (exitAt != null) times["trial_exit"] = exitAt
        val choice = WalkEvidenceSelection.select(this, key, meta, times, now) ?: return false
        // A walk leaves the phone only for a mosque of the public catalogue: one that a reviewer can check against
        // a known outline. A walk to a person's own area, or one with no known mosque, is never sent.
        val public = choice.boundary ?: return false
        val outline = publicOutline(key, public) ?: return false
        val markers = listOfNotNull(trialAt, exitAt).toSet()
        val span = if (trial == null) start..start + DAY else after..through
        // From the first sign of a visit to the last word on it, every reading is sent: how often the location
        // answered there, and how well, is what explains a silence that began late or ended early.
        val visit = db.rawQuery("""SELECT min(at),max(at) FROM walk_samples WHERE window=? AND lon IS NULL
            AND at BETWEEN ? AND ? AND kind IN ('provisional','arrival','activation','release','departure',
            'visit_quiet','visit_heard','visit_lapsed','visit_handover','timetable','timetable_end_visit',
            'timetable_end_away')""", arrayOf(key, span.first.toString(), span.last.toString())).use {
            if (it.moveToFirst() && !it.isNull(0)) it.getLong(0)..it.getLong(1) else null
        }
        val segment = buildWalkSegment(key, start, choice.anchors, submitted, outline, markers, span, visit) ?: return false
        val fields = JSONObject()
        for (name in listOf("prayer", "day", "device_model", "android_api_level", "channel", "build", "started", "detector"))
            fields.put(name, meta.get(name))
        fields.put("selection", choice.reason).put("points", segment.points).put("events", segment.events)
            .put("boundaries", segment.boundaries)
        // The readings of a stay that are not points: when the location answered, never where. Sent even when
        // empty: the field tells the reviewer that this walk lists every reading.
        fields.put("heard", segment.heard)
        fields.put("catalogue_id", public.id).put("boundary_revision", public.revision)
            .put("entry_sector", choice.entrySector).put("exit_sector", choice.exitSector)
        if (choice.reason == "incident") choice.incident?.let { fields.put("incident", it) }
        for (name in listOf("silence_window", "battery_saver", "location_saver_mode", "battery_exempt"))
            if (meta.has(name)) fields.put(name, meta.get(name))
        if (!MosqueReportDelivery.queueSubmission(this, "walk", fields, id)) return false
        WalkEvidenceSelection.saved(db, choice, now, id)
        return true
    }

    private fun MosqueReportStore.publicOutline(window: String, boundary: WalkEvidenceSelection.Boundary) =
        keys("SELECT shape FROM walk_shapes WHERE window=?", window).firstNotNullOfOrNull { raw ->
            val saved = JSONObject(raw)
            if (saved.optString("id") != boundary.id || saved.optString("revision") != boundary.revision) null
            else reportPolygons(saved.optJSONObject("geometry")).takeIf { it.isNotEmpty() }
        }

    private fun vertices(shape: JSONObject): Int {
        fun count(a: JSONArray): Int =
            if (a.optJSONArray(0) == null) 1
            else (0 until a.length()).sumOf { count(a.getJSONArray(it)) }
        return count(shape.getJSONArray("coordinates"))
    }

    internal fun awaitWrites() {
        writer.submit {}.get(15, java.util.concurrent.TimeUnit.SECONDS)
    }
}
