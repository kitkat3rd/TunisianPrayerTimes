package com.tunisianprayertimes.mosque

import android.content.Context
import android.os.SystemClock
import com.tunisianprayertimes.BuildConfig
import com.tunisianprayertimes.silence.SilenceWindow
import org.json.JSONObject
import java.util.concurrent.Executors
import kotlin.random.Random

/** Voluntary marker times and the local window key never enter the submitted result. */
internal object MosqueFieldTrial {
    private const val KEY = "volunteer_trial"
    private const val LIFETIME = 6 * 3_600_000L
    @Volatile private var cached: Pair<Context, Long>? = null
    private val proofs = Executors.newSingleThreadExecutor()
    // The detector caches this immutable geometry proof for each area while its monitor is running.
    private var lastProof: Pair<Long, Lazy<PublicBoundaryReference?>>? = null

    fun read(c: Context): JSONObject? {
        val now = System.currentTimeMillis()
        return MosqueReportStore.get(c).value(KEY)?.takeIf(String::isNotBlank)?.let(::JSONObject)
            ?.takeIf { now - it.optLong("created") in 0 until LIFETIME }
    }

    fun isActive(c: Context): Boolean {
        val app = c.applicationContext
        val cachedTrial = cached
        if (cachedTrial?.first === app) return System.currentTimeMillis() < cachedTrial.second
        return synchronized(this) {
            val expiry = read(app)?.getLong("created")?.plus(LIFETIME) ?: 0L
            cached = app to expiry
            System.currentTimeMillis() < expiry
        }
    }

    fun begin(c: Context, pass: Boolean) {
        // Draw before inspecting detector or rule state, once per volunteer trial.
        val sampled = Random.nextInt(20) == 0
        val wall = System.currentTimeMillis()
        val elapsed = SystemClock.elapsedRealtime()
        val window = AdaptiveMosqueMonitor.periods(c).targets.singleOrNull()?.let(MosquePrayerActions::key).orEmpty()
        val owned = window.isNotEmpty() && SilenceCoordinator.requested(c, SilenceOwner.MOSQUE)
        val meta = MosqueReportStore.metadata()
        val t = MosqueFieldTrialEvidence.create(window, pass, sampled, wall, elapsed, owned,
            meta.getInt("build"), meta.getInt("detector"), meta.getString("channel"))
        synchronized(this) {
            MosqueReportStore.get(c).put(KEY, t.toString())
            cached = c.applicationContext to (wall + LIFETIME)
        }
        MosqueWalkSharing.fieldTrialStarted(c, wall, pass, sampled, window)
    }

    fun exit(c: Context) {
        val store = MosqueReportStore.get(c)
        val marker = store.db.atomic {
            val t = read(c) ?: return@atomic null
            if (t.has("exit") || t.optBoolean("pass")) return@atomic null
            MosqueFieldTrialEvidence.markExit(t, SystemClock.elapsedRealtime())
            store.put(KEY, t.toString())
            t.optString("window") to t.getLong("created")
        }
        if (marker != null && marker.first.isNotEmpty())
            MosqueWalkSharing.fieldTrialExited(c, System.currentTimeMillis(), marker.first, marker.second)
    }

    fun observed(c: Context, windows: () -> List<SilenceWindow>, elapsed: Long, inside: Boolean, departed: Boolean,
                 boundary: Lazy<PublicBoundaryReference?>? = null, accurate: Boolean = true,
                 nearby: Lazy<PublicBoundaryReference?>? = null, ambiguousNearby: Boolean = false,
                 ruleEligible: Boolean = true) {
        if (!isActive(c)) return
        val window = windows().singleOrNull()?.let(MosquePrayerActions::key) ?: return
        var resolve = false
        val owner = inside || departed
        val selected = if (owner) boundary else nearby.takeIf { accurate }
        update(c, window, elapsed) { t ->
            MosqueFieldTrialEvidence.observe(t, window, elapsed, inside, departed, accurate, ruleEligible)
            if (t.optBoolean("ambiguousBoundary")) return@update
            if (ambiguousNearby && accurate || owner && selected == null) {
                MosqueFieldTrialEvidence.attribute(t, null)
            } else if (selected != null) {
                MosqueFieldTrialEvidence.noteBoundaryFix(t, elapsed, owner)
                val trial = t.getLong("created")
                if (lastProof?.first != trial || lastProof?.second !== selected) {
                    lastProof = trial to selected
                    t.put("pendingProofs", t.optInt("pendingProofs") + 1)
                    resolve = true
                }
            }
        }
        if (resolve) {
            val app = c.applicationContext
            proofs.execute {
                val ref = runCatching { selected?.value }.getOrNull()
                runCatching { update(app, window, elapsed) { t ->
                    MosqueFieldTrialEvidence.attribute(t, ref)
                    t.put("pendingProofs", (t.optInt("pendingProofs") - 1).coerceAtLeast(0))
                } }
            }
        }
    }

    fun changed(c: Context, on: Boolean, success: Boolean, elapsed: Long, windows: List<SilenceWindow>) {
        if (!isActive(c)) return
        val window = windows.singleOrNull()?.let(MosquePrayerActions::key) ?: return
        update(c, window, elapsed) { t -> MosqueFieldTrialEvidence.changed(t, window, elapsed, on, success) }
    }

    private fun update(c: Context, window: String, elapsed: Long, action: (JSONObject) -> Unit) {
        val store = MosqueReportStore.get(c)
        store.db.atomic {
            val t = read(c) ?: return@atomic
            if (t.optString("window") != window || elapsed < t.getLong("start")) return@atomic
            if (t.optInt("build") != BuildConfig.VERSION_CODE || t.optString("channel") != BuildConfig.MOSQUE_REPORT_CHANNEL) return@atomic
            // A reboot changes the origin of elapsedRealtime. A resumed trial must never borrow its timings.
            val wallAge = System.currentTimeMillis() - t.getLong("created")
            val clockAge = SystemClock.elapsedRealtime() - t.getLong("start")
            if (kotlin.math.abs(wallAge - clockAge) > 60_000L) return@atomic
            action(t)
            store.put(KEY, t.toString())
        }
    }

    @Synchronized
    private fun remove(c: Context, created: Long): JSONObject? {
        val store = MosqueReportStore.get(c)
        return store.db.atomic {
            val t = read(c)?.takeIf { it.getLong("created") == created } ?: return@atomic null
            store.put(KEY, "")
            cached = c.applicationContext to 0L
            t
        }
    }

    fun discard(c: Context, created: Long) {
        val window = remove(c, created)?.optString("window")?.takeIf(String::isNotEmpty) ?: return
        MosqueWalkSharing.fieldTrialDiscarded(c, window, created)
    }

    fun submitted(c: Context, created: Long, fields: JSONObject) {
        val t = remove(c, created) ?: return
        val window = t.optString("window").takeIf(String::isNotEmpty) ?: return
        val counts = fields.getJSONObject("technical")
        val incident = counts.keys().asSequence().any {
            (it.endsWith("_mismatch") || it.endsWith("_failed") || it == "field_exit_ge60" ||
                it == "field_early_release") && counts.optInt(it) == 1
        }
        MosqueWalkSharing.fieldTrialSubmitted(c, window, incident, created)
    }
}

internal object MosqueFieldTrialEvidence {
    private const val FRESH = 30_000L
    private const val COVERAGE = 60_000L
    // The volunteer can press “left” a few seconds after the crossing.
    private const val MARKER_TOLERANCE = 10_000L

    fun create(window: String, pass: Boolean, sampled: Boolean, wall: Long, elapsed: Long, owned: Boolean,
               build: Int, detector: Int, channel: String): JSONObject {
        val counts = JSONObject().put(if (pass) "field_pass" else "field_entry", 1)
        if (owned && window.isNotEmpty()) counts.put("field_already_active", 1)
        return JSONObject().put("created", wall).put("start", elapsed).put("window", window)
            .put("sampled", sampled).put("pass", pass).put("counts", counts)
            .put("build", build).put("detector", detector).put("channel", channel)
    }

    fun markExit(t: JSONObject, elapsed: Long) {
        if (t.optBoolean("pass") || t.has("exit") || elapsed < t.getLong("start")) return
        t.put("exit", elapsed)
        t.getJSONObject("counts").put("field_exit", 1)
    }

    private fun phase(t: JSONObject, elapsed: Long): String = when {
        t.optBoolean("pass") -> "pass"
        t.has("exit") && elapsed >= t.getLong("exit") -> "exit"
        else -> "entry"
    }

    private fun matches(t: JSONObject, window: String?, elapsed: Long) =
        !window.isNullOrEmpty() && window == t.optString("window") && elapsed >= t.getLong("start")

    fun observe(t: JSONObject, window: String?, elapsed: Long, inside: Boolean, departed: Boolean,
                accurate: Boolean = true, ruleEligible: Boolean = true) {
        if (!matches(t, window, elapsed)) return
        val stage = phase(t, elapsed)
        if (!ruleEligible) t.put(stage + "OutsideRulePeriod", true)
        val marker = if (stage == "exit") t.getLong("exit") else t.getLong("start")
        val last = t.optLong(stage + "LastFix", marker)
        if (elapsed < last) return
        if (accurate) {
            val gapLimit = if (t.has(stage + "LastFix")) COVERAGE else FRESH
            if (elapsed - last > gapLimit) t.put(stage + "Gap", true)
            t.put(stage + "LastFix", elapsed)
        }
        if (inside && stage != "exit") {
            t.put("detectedInside", true)
            t.remove("precedingDeparture")
        }
        if (departed && stage == "entry" && t.optBoolean("detectedInside")) t.put("precedingDeparture", elapsed)
        if (departed && stage == "exit") t.put("detectedExit", true)
    }

    fun changed(t: JSONObject, window: String?, elapsed: Long, on: Boolean, success: Boolean) {
        if (!matches(t, window, elapsed)) return
        val stage = phase(t, elapsed)
        val n = t.getJSONObject("counts")
        if (!success) {
            n.put(if (on) "field_activation_failed" else "field_release_failed", 1)
            if (on && stage == "entry") t.put("entryActivationFailed", true)
            if (!on && stage == "exit") t.put("exitReleaseFailed", true)
            return
        }
        if (on && stage == "pass") n.put("field_pass_activated", 1)
        if (on && stage == "entry" && !t.has("on")) {
            n.put("field_entry_" + delayBand(elapsed - t.getLong("start")), 1)
            t.put("on", true)
        }
        if (!on && stage == "exit" && !t.has("off")) {
            n.put("field_exit_" + delayBand(elapsed - t.getLong("exit")), 1)
            t.put("off", true)
        }
        if (!on && stage == "entry" && (t.has("on") || n.has("field_already_active"))) {
            t.put("precedingRelease", elapsed)
        }
    }

    /** A negative is meaningful only across one observable trial phase, including both ends. */
    private fun covered(t: JSONObject, stage: String, end: Long): Boolean {
        val marker = if (stage == "exit") t.getLong("exit") else t.getLong("start")
        val last = t.optLong(stage + "LastFix", -1)
        return t.optString("window").isNotEmpty() && !t.optBoolean(stage + "Gap") &&
            last - marker >= COVERAGE && end - last in 0..FRESH
    }

    fun attribute(t: JSONObject, boundary: PublicBoundaryReference?) {
        if (t.optBoolean("ambiguousBoundary")) return
        if (boundary == null || t.has("publicId") &&
            (t.getString("publicId") != boundary.catalogueId || t.getString("publicRevision") != boundary.revision)) {
            t.put("ambiguousBoundary", true)
            t.remove("publicId")
            t.remove("publicRevision")
        } else {
            t.put("publicId", boundary.catalogueId).put("publicRevision", boundary.revision)
        }
    }

    fun noteBoundaryFix(t: JSONObject, elapsed: Long, owner: Boolean) {
        if (owner) {
            t.put("observedOwner", true)
            return
        }
        val previous = t.optLong("nearbyLast", -1)
        if (elapsed < previous) return
        if (previous < 0 || elapsed - previous > COVERAGE) t.put("nearbyStart", elapsed)
        t.put("nearbyLast", elapsed)
        if (elapsed - t.getLong("nearbyStart") >= 10_000L) t.put("stableNearby", true)
    }

    private fun justBeforeExit(t: JSONObject, key: String) = t.has("exit") && t.has(key) &&
        t.getLong("exit") - t.getLong(key) in 0..MARKER_TOLERANCE

    fun report(t: JSONObject, elapsed: Long): JSONObject {
        val n = JSONObject(t.getJSONObject("counts").toString())
        if (!t.optBoolean("pass") && !t.has("on") && !n.has("field_already_active")) n.put("field_entry_unknown", 1)
        if (t.has("exit") && !t.has("off")) n.put("field_exit_unknown", 1)
        if (!t.has("window")) {
            return JSONObject().put("answer", "unsure").put("question", "field_v1").put("technical", n)
        }
        val nearExitRelease = justBeforeExit(t, "precedingRelease")
        if (t.has("precedingRelease") && t.has("exit") && !nearExitRelease) n.put("field_early_release", 1)
        for (stage in listOf("entry", "exit", "pass")) {
            if (!n.has("field_" + stage)) continue
            val end = if (stage == "entry" && t.has("exit")) t.getLong("exit") else elapsed
            val complete = covered(t, stage, end)
            val ruleCovered = complete && !t.optBoolean(stage + "OutsideRulePeriod")
            val positive = if (stage == "exit") t.optBoolean("detectedExit") else t.optBoolean("detectedInside")
            val detector = when {
                positive -> if (stage == "pass") "mismatch" else "matched"
                stage == "exit" && justBeforeExit(t, "precedingDeparture") -> "unknown"
                !complete || stage == "exit" && !t.optBoolean("detectedInside") -> "unknown"
                stage == "pass" -> "matched"
                else -> "mismatch"
            }
            val rule = when (stage) {
                "entry" -> when {
                    t.has("on") -> "matched"
                    n.has("field_already_active") -> "unknown"
                    ruleCovered || t.optBoolean("entryActivationFailed") -> "mismatch"
                    else -> "unknown"
                }
                "exit" -> when {
                    t.has("off") -> "matched"
                    nearExitRelease -> "unknown"
                    n.has("field_early_release") || t.optBoolean("exitReleaseFailed") -> "mismatch"
                    ruleCovered && (t.has("on") || n.has("field_already_active")) -> "mismatch"
                    else -> "unknown"
                }
                else -> when {
                    n.has("field_pass_activated") -> "mismatch"
                    !ruleCovered || n.has("field_already_active") -> "unknown"
                    else -> "matched"
                }
            }
            n.put("field_detector_${stage}_$detector", 1)
            n.put("field_rule_${stage}_$rule", 1)
        }
        return JSONObject().put("question", "field_v2").put("answer", if (t.optBoolean("pass")) "passed" else "inside")
            .put("build", t.getInt("build")).put("detector", t.getInt("detector")).put("channel", t.getString("channel"))
            .put("sampling", if (t.optBoolean("sampled")) "random" else "ordinary").put("technical", n)
            .apply {
                if (t.has("publicId") && t.optInt("pendingProofs") == 0 && (t.optBoolean("observedOwner") || t.optBoolean("stableNearby"))) {
                    put("catalogue_id", t.getString("publicId")).put("boundary_revision", t.getString("publicRevision"))
                    put("boundary_basis", if (t.optBoolean("observedOwner")) "observed_owner" else "nearby_candidate")
                }
            }
    }
}
