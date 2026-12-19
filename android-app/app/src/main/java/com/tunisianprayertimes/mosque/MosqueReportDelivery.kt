package com.tunisianprayertimes.mosque

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.work.*
import com.tunisianprayertimes.BuildConfig
import com.tunisianprayertimes.telemetry.AlarmOutcomes
import java.net.InetAddress
import java.util.UUID
import java.util.concurrent.TimeUnit
import okhttp3.Call
import okhttp3.Dns
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

/**
 * Two ways out of the phone.
 *
 * Automatic reports (counts, public boundary observations and walks) all leave the same way: one job sends
 * everything that waits, on an unmetered network only. Nothing automatic is sent the moment it happens.
 *
 * What a person sends by hand (an answer, a map correction, a withdrawal) goes out on any connection.
 */
internal object MosqueReportDelivery {
    private const val AUTOMATIC_TAG = "mosque-reliability-metric"
    internal const val UPLOAD_WORK = "automatic-report-upload"
    private const val ROUTINE_WORK = "automatic-report-routine"
    // Later reports of the same visit join the first one's upload.
    private const val UPLOAD_DELAY_MINUTES = 10L
    private const val ROUTINE_HOURS = 6L
    // What builds scheduled before all automatic reports shared one job.
    private const val RETIRED_BATCH_WORK = "first-party-metric-batches"
    private const val RETIRED_WALK_TAG = "mosque-shared-walk"
    private val automaticCalls = mutableSetOf<Call>()
    private val client =
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .callTimeout(20, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()

    /** A default-network handoff must not move an automatic report to a mobile connection. */
    fun boundTo(network: Network): OkHttpClient =
        client.newBuilder().socketFactory(network.socketFactory)
            .dns(object : Dns {
                override fun lookup(hostname: String): List<InetAddress> = network.getAllByName(hostname).toList()
            }).build()

    fun unmeteredNetwork(c: Context): Network? =
        c.getSystemService(ConnectivityManager::class.java)?.activeNetwork?.takeIf { isUnmetered(c, it) }

    /** Wi-Fi (or a cable) that the system does not count as metered. Mobile data never qualifies. */
    fun isUnmetered(c: Context, network: Network): Boolean {
        val capabilities =
            c.getSystemService(ConnectivityManager::class.java)?.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) &&
            (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
    }

    /** [automaticAllowed] marks an automatic report. It is asked again just before the request leaves. */
    fun request(
        path: String,
        method: String,
        body: JSONObject?,
        secret: String? = null,
        transport: OkHttpClient = client,
        automaticAllowed: (() -> Boolean)? = null,
        onCall: ((Call) -> Unit)? = null,
    ): Pair<Int, JSONObject> {
        val request =
            Request.Builder()
                .url(BuildConfig.MOSQUE_REPORT_ORIGIN + path)
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/156.0.0.0 Safari/537.36",
                )
        if (secret != null) request.header("Authorization", "Bearer " + secret)
        val payload = body?.toString()?.toRequestBody("application/json".toMediaType())
        val call = transport.newCall(request.method(method, payload).build())
        if (automaticAllowed != null) synchronized(automaticCalls) {
            if (!automaticAllowed()) throw java.io.IOException("Automatic reporting stopped")
            automaticCalls.add(call)
        }
        onCall?.invoke(call)
        try {
            call.execute().use { response ->
                val result = response.body?.string().orEmpty()
                return response.code to (runCatching { JSONObject(result) }.getOrNull() ?: JSONObject())
            }
        } finally {
            if (automaticAllowed != null) synchronized(automaticCalls) { automaticCalls.remove(call) }
        }
    }

    internal fun waitsForUpload(kind: String): Boolean = MosqueReportStore.isAutomatic(kind) || kind == "walk"

    fun scheduleNew(c: Context, store: MosqueReportStore) {
        var automatic = false
        while (true) {
            val report = store.newlyQueued.poll() ?: break
            if (waitsForUpload(report.kind)) automatic = true else scheduleSubmission(c, report.id, report.kind)
        }
        if (automatic) scheduleUpload(c)
        ensureRoutineWork(c, store)
    }

    /** Called when the app starts: a report whose process ended before its work was scheduled still goes out. */
    fun recover(c: Context, store: MosqueReportStore) {
        expire(store, System.currentTimeMillis())
        if (scheduleSubmissions(c, store)) scheduleUpload(c)
        ensureRoutineWork(c, store)
    }

    fun expire(store: MosqueReportStore, now: Long) {
        val expired = now - MosqueReportStore.OUTBOX_RETENTION_MS
        store.db.atomic {
            store.expireAppCounts(now)
            store.db.execSQL(
                "UPDATE receipts SET status='expired' WHERE status IN ('queued','withdrawing') AND created<?",
                arrayOf(expired),
            )
            for (id in store.keys("SELECT id FROM outbox WHERE kind IN ('metrics','app_metrics') AND created<?", expired.toString())) {
                store.removeMetric(id, "expired")
            }
            store.db.execSQL("DELETE FROM outbox WHERE created<?", arrayOf(expired))
        }
    }

    /** Schedules what a person sent by hand. Returns true when automatic reports wait as well. */
    fun scheduleSubmissions(c: Context, store: MosqueReportStore): Boolean {
        val waiting = store.db.rawQuery("SELECT id,kind FROM outbox", null).use { rows ->
            buildList { while (rows.moveToNext()) add(rows.getString(0) to rows.getString(1)) }
        }
        for ((id, kind) in waiting) if (!waitsForUpload(kind)) scheduleSubmission(c, id, kind)
        return waiting.any { waitsForUpload(it.second) }
    }

    private val unmetered get() = Constraints.Builder().setRequiredNetworkType(NetworkType.UNMETERED).build()

    private fun scheduleUpload(c: Context) {
        if (!MosqueReportStore.enabled(c)) return
        val job =
            OneTimeWorkRequestBuilder<AutomaticReportWorker>()
                .setConstraints(unmetered)
                .setInitialDelay(UPLOAD_DELAY_MINUTES, TimeUnit.MINUTES)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
                .addTag(AUTOMATIC_TAG)
                .build()
        // A job that already waits takes the new report with it.
        WorkManager.getInstance(c).enqueueUniqueWork(UPLOAD_WORK, ExistingWorkPolicy.KEEP, job)
    }

    /**
     * Counts start no upload of their own. They leave with the next one. This run makes sure there is one a few
     * times a day, also on an unmetered network only, for a phone that makes no other report.
     */
    @Synchronized
    fun ensureRoutineWork(c: Context, store: MosqueReportStore) {
        if (store.batchWorkEnqueued || !store.sharing) return
        val workPending = store.db.rawQuery("""
            SELECT 1 FROM app_counts
            UNION ALL SELECT 1 FROM boundary_counts
            UNION ALL SELECT 1 FROM alarm_occurrences WHERE armed=1 AND terminal IS NULL LIMIT 1
        """.trimIndent(), null).use { it.moveToFirst() }
        if (!workPending) return
        val job = PeriodicWorkRequestBuilder<AutomaticReportWorker>(ROUTINE_HOURS, TimeUnit.HOURS)
            .setConstraints(unmetered)
            .setInitialDelay(15, TimeUnit.MINUTES)
            .addTag(AUTOMATIC_TAG)
            .build()
        val work = WorkManager.getInstance(c)
        work.cancelUniqueWork(RETIRED_BATCH_WORK)
        work.enqueueUniquePeriodicWork(ROUTINE_WORK, ExistingPeriodicWorkPolicy.KEEP, job)
        store.batchWorkEnqueued = true
    }

    /**
     * What every upload run does first: the counts gathered since the last run become reports, so that they leave
     * in this run with everything else. Call it only when the run has an unmetered network.
     */
    internal fun closeCounts(c: Context, store: MosqueReportStore, now: Long) {
        expire(store, now)
        scheduleSubmissions(c, store)
        AlarmOutcomes.reconcile(c, now)
        store.sealAppCounts(now)
    }

    /** How long a report waited on the phone for the shared upload. Every report waits, so seconds say nothing. */
    internal fun waitBand(millis: Long): String =
        when {
            millis < 3_600_000L -> "lt1h"
            millis < 6 * 3_600_000L -> "lt6h"
            millis < 24 * 3_600_000L -> "lt24h"
            millis < 72 * 3_600_000L -> "lt72h"
            else -> "ge72h"
        }

    /**
     * The service has enough healthy examples of this side of this mosque. The walk is not sent, and this phone
     * counts the side as shown, so that it does not offer the same walk again.
     */
    internal fun dropUnneededWalk(store: MosqueReportStore, id: String) = store.db.atomic {
        WalkEvidenceSelection.delivered(store.db, id)
        store.db.execSQL("DELETE FROM outbox WHERE id=? AND kind='walk'", arrayOf(id))
        store.db.execSQL("DELETE FROM receipts WHERE id=? AND kind='walk'", arrayOf(id))
    }

    private fun scheduleSubmission(c: Context, id: String, kind: String) {
        val job =
            OneTimeWorkRequestBuilder<MosqueReportWorker>()
                .setInputData(workDataOf("id" to id, "kind" to kind))
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
        WorkManager.getInstance(c)
            .enqueueUniqueWork("mosque-report-" + kind + "-" + id, ExistingWorkPolicy.KEEP, job)
    }

    /** Sharing was turned off: stop every automatic upload, waiting or under way. */
    @Synchronized
    fun cancelAutomatic(c: Context) {
        MosqueReportStore.get(c).batchWorkEnqueued = false
        synchronized(automaticCalls) { automaticCalls.forEach { it.cancel() } }
        val work = WorkManager.getInstance(c)
        work.cancelAllWorkByTag(AUTOMATIC_TAG)
        work.cancelAllWorkByTag(RETIRED_WALK_TAG)
    }

    fun submit(c: Context, kind: String, fields: JSONObject, id: String): String {
        val store = MosqueReportStore.get(c)
        store.db.atomic { queueSubmission(store, kind, fields, id) }
        scheduleNew(c, store)
        return id
    }

    /** Returns false for a walk that finds the walk queue full. A person's own submission is never refused for walks. */
    internal fun queueSubmission(
        store: MosqueReportStore,
        kind: String,
        fields: JSONObject,
        id: String,
    ): Boolean {
        if (store.keys("SELECT id FROM receipts WHERE id=?", id).isNotEmpty()) return true
        val walk = kind == "walk"
        if (walk) {
            if (store.keys("SELECT id FROM outbox WHERE kind='walk'").size >= 16) return false
        } else {
            require(store.keys("SELECT id FROM outbox WHERE kind NOT IN ('metrics','app_metrics','walk')").size < 32)
        }
        val secret = UUID.randomUUID().toString() + UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        store.db.execSQL(
            "INSERT INTO receipts VALUES(?,?,?,?,?)",
            arrayOf<Any>(id, secret, kind, "queued", now),
        )
        store.queue(
            if (walk) "walk" else "ticket",
            JSONObject().put("id", id).put("kind", kind).put("fields", fields),
            now,
        )
        return true
    }

    data class Receipt(val id: String, val kind: String, val status: String, val secret: String)

    fun receipts(c: Context): List<Receipt> =
        MosqueReportStore.get(c)
            .db
            .rawQuery(
                "SELECT id,kind,status,secret FROM receipts ORDER BY created DESC LIMIT 40",
                null,
            )
            .use {
                buildList {
                    while (it.moveToNext()) add(
                        Receipt(it.getString(0), it.getString(1), it.getString(2), it.getString(3))
                    )
                }
            }

    fun updateReceipt(c: Context, receipt: Receipt, withdraw: Boolean): JSONObject {
        val store = MosqueReportStore.get(c)
        if (withdraw) {
            store.db.atomic {
                store.db.execSQL("DELETE FROM outbox WHERE id=?", arrayOf(receipt.id))
                store.db.execSQL(
                    "UPDATE receipts SET status='withdrawing' WHERE id=?",
                    arrayOf(receipt.id),
                )
                store.queue(
                    "withdraw",
                    JSONObject().put("id", receipt.id),
                    System.currentTimeMillis(),
                )
            }
            scheduleNew(c, store)
            return JSONObject().put("status", "withdrawing")
        }
        val (code, result) = request("/v1/tickets/" + receipt.id, "GET", null, receipt.secret)
        check(code in 200..299)
        val status = result.getString("status")
        store.db.atomic {
            store.db.execSQL(
                "UPDATE receipts SET status=? WHERE id=? AND status!='withdrawing'",
                arrayOf(status, receipt.id),
            )
        }
        return result
    }
}

/**
 * Sends every automatic report that waits (counts, public boundary observations and walks) in one run, over
 * one connection, on an unmetered network only. Every run first closes the counts gathered since the last one.
 */
class AutomaticReportWorker(c: Context, args: WorkerParameters) : Worker(c, args) {
    @Volatile private var call: Call? = null

    override fun onStopped() {
        super.onStopped()
        call?.cancel()
    }

    override fun doWork(): Result {
        val app = applicationContext
        val store = MosqueReportStore.get(app)
        if (!store.sharing) return Result.success()
        // WorkManager checks the constraint when the job starts. The connection itself is then held to this network.
        val network = MosqueReportDelivery.unmeteredNetwork(app) ?: return Result.retry()
        MosqueReportDelivery.closeCounts(app, store, System.currentTimeMillis())
        val sent = sendWaiting(store, MosqueReportDelivery.boundTo(network), network)
        // A lost report is itself counted. Make sure a later run will send that count.
        MosqueReportDelivery.ensureRoutineWork(app, store)
        return if (sent) Result.success() else Result.retry()
    }

    /** Returns false when reports still wait at the end. */
    private fun sendWaiting(store: MosqueReportStore, transport: OkHttpClient, network: Network): Boolean {
        // A report queued while this run sends is taken by the next pass.
        repeat(3) {
            // First faults, then the oldest.
            val waiting = store.keys(
                "SELECT id FROM outbox WHERE kind IN ('metrics','app_metrics','walk') ORDER BY urgent DESC,created,rowid"
            )
            if (waiting.isEmpty()) return true
            val taken = waiting.toSet()
            store.newlyQueued.removeAll { it.id in taken }
            for (id in waiting) if (isStopped || !send(store, transport, network, id)) return false
        }
        return false
    }

    private fun allowed(store: MosqueReportStore, network: Network, id: String, kind: String) =
        store.sharing && MosqueReportDelivery.isUnmetered(applicationContext, network) &&
            store.keys("SELECT id FROM outbox WHERE id=? AND kind=?", id, kind).isNotEmpty()

    private fun track(request: Call) {
        call = request
        if (isStopped) request.cancel()
    }

    /**
     * Many phones walk to the same side of the same mosque. Before a healthy example leaves, the service is asked
     * whether it still needs one. The question names the mosque and the side only. Null when it could not be asked.
     */
    private fun referenceWanted(
        store: MosqueReportStore, transport: OkHttpClient, network: Network, id: String, fields: JSONObject,
    ): Boolean? {
        val offer = JSONObject()
        for (name in listOf("catalogue_id", "boundary_revision", "detector", "entry_sector", "exit_sector"))
            offer.put(name, fields.opt(name))
        val (code, response) =
            try {
                MosqueReportDelivery.request(
                    "/v1/walks/wanted", "POST", offer, null, transport,
                    automaticAllowed = { allowed(store, network, id, "walk") },
                    onCall = ::track,
                )
            } catch (_: java.io.IOException) {
                return null
            }
        if (code == 408 || code == 429 || code >= 500) return null
        // A service that does not know the question takes the walk.
        return !(code in 200..299 && response.has("wanted") && !response.optBoolean("wanted", true))
    }

    /** Returns false when the report must wait for a later run. */
    private fun send(store: MosqueReportStore, transport: OkHttpClient, network: Network, id: String): Boolean {
        val (kind, created, data) =
            store.db.rawQuery("SELECT kind,created,body FROM outbox WHERE id=?", arrayOf(id)).use {
                if (it.moveToFirst()) Triple(it.getString(0), it.getLong(1), JSONObject(it.getString(2))) else null
            } ?: return true
        val walk = kind == "walk"
        val now = System.currentTimeMillis()
        val expired = now - created > MosqueReportStore.OUTBOX_RETENTION_MS
        val secret = if (walk) store.keys("SELECT secret FROM receipts WHERE id=?", id).singleOrNull() else null
        // A walk recorded before the present choice, or one whose receipt is gone, is never sent.
        if (expired || walk && (secret == null || store.sharingSince() !in 1L..created)) {
            store.db.atomic {
                if (!walk) store.removeMetric(id, "expired")
                else {
                    store.db.execSQL("DELETE FROM outbox WHERE id=? AND kind=?", arrayOf(id, kind))
                    store.db.execSQL("UPDATE receipts SET status='expired' WHERE id=? AND status='queued'", arrayOf(id))
                }
            }
            return true
        }
        if (walk && data.optJSONObject("fields")?.optString("selection") == "reference") {
            when (referenceWanted(store, transport, network, id, data.getJSONObject("fields"))) {
                null -> return false
                false -> {
                    MosqueReportDelivery.dropUnneededWalk(store, id)
                    return true
                }
                true -> Unit
            }
        }
        if (!walk && !data.has("age")) {
            data.put("age", MosqueReportDelivery.waitBand(now - created))
            if (kind == MosqueReportStore.APP_METRICS) {
                // Retries of a sealed batch retain even its first-attempt delivery age.
                store.db.execSQL("UPDATE outbox SET body=? WHERE id=? AND kind=?", arrayOf(data.toString(), id, kind))
            }
        }
        val (code, response) =
            try {
                MosqueReportDelivery.request(
                    if (walk) "/v1/walks" else "/v1/metrics",
                    "POST",
                    data,
                    secret,
                    transport,
                    automaticAllowed = { allowed(store, network, id, kind) },
                    onCall = ::track,
                )
            } catch (_: java.io.IOException) {
                return false
            }
        if (code == 408 || code == 429 || code >= 500) return false
        val accepted = code in 200..299
        if (accepted && (if (walk) !response.has("status") else !response.optBoolean("accepted"))) return false
        store.db.atomic {
            if (walk && accepted && response.optString("status") == "received")
                WalkEvidenceSelection.delivered(store.db, id)
            if (!walk && !accepted) store.removeMetric(id, "rejected")
            else store.db.execSQL("DELETE FROM outbox WHERE id=? AND kind=?", arrayOf(id, kind))
            if (walk)
                store.db.execSQL(
                    "UPDATE receipts SET status=? WHERE id=? AND status='queued'",
                    arrayOf(if (accepted) response.optString("status", "received") else "rejected", id),
                )
        }
        return true
    }
}

/** Sends what a person sent by hand: an answer, a map correction, or the withdrawal of one. */
class MosqueReportWorker(c: Context, args: WorkerParameters) : Worker(c, args) {
    override fun doWork(): Result {
        val id = inputData.getString("id") ?: return Result.failure()
        val store = MosqueReportStore.get(applicationContext)
        val (kind, created, data) =
            store.db.rawQuery("SELECT kind,created,body FROM outbox WHERE id=?", arrayOf(id)).use {
                if (it.moveToFirst())
                    Triple(it.getString(0), it.getLong(1), JSONObject(it.getString(2)))
                else null
            } ?: return Result.success()
        // An older build gave each automatic report its own job. The shared upload job owns those now.
        if (inputData.getString("kind") != kind || MosqueReportDelivery.waitsForUpload(kind)) return Result.success()
        val withdraw = kind == "withdraw"
        if (System.currentTimeMillis() - created > MosqueReportStore.OUTBOX_RETENTION_MS) {
            store.db.atomic {
                store.db.execSQL("DELETE FROM outbox WHERE id=? AND kind=?", arrayOf(id, kind))
                store.db.execSQL("UPDATE receipts SET status='expired' WHERE id=?", arrayOf(id))
            }
            return Result.success()
        }
        val secret = store.keys("SELECT secret FROM receipts WHERE id=?", id).singleOrNull() ?: return Result.failure()
        val (code, response) =
            try {
                if (isStopped) return Result.retry()
                if (withdraw) MosqueReportDelivery.request("/v1/tickets/" + id, "DELETE", null, secret)
                else MosqueReportDelivery.request("/v1/tickets", "POST", data, secret)
            } catch (_: java.io.IOException) {
                return Result.retry()
            }
        if (code == 408 || code == 429 || code >= 500) return Result.retry()
        if (code in 200..299 && !response.has("status")) return Result.retry()
        store.db.atomic {
            store.db.execSQL("DELETE FROM outbox WHERE id=? AND kind=?", arrayOf(id, kind))
            store.db.execSQL(
                "UPDATE receipts SET status=? WHERE id=? AND status=?",
                arrayOf(
                    if (code in 200..299) response.optString("status", "received") else "rejected",
                    id,
                    if (withdraw) "withdrawing" else "queued",
                ),
            )
        }
        return if (code in 200..299) Result.success() else Result.failure()
    }
}
