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

internal object MosqueReportDelivery {
    private const val METRICS_TAG = "mosque-reliability-metric"
    private const val WALK_TAG = "mosque-shared-walk"
    internal const val UNMETERED_WALK = "unmetered_walk"
    private const val BATCH_WORK = "first-party-metric-batches"
    private val metricCalls = mutableSetOf<okhttp3.Call>()
    private val client =
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .callTimeout(20, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()

    fun request(
        path: String,
        method: String,
        body: JSONObject?,
        secret: String? = null,
        metricAllowed: (() -> Boolean)? = null,
        walkNetwork: Network? = null,
        onWalkCall: ((Call) -> Unit)? = null,
    ): Pair<Int, JSONObject> {
        val request =
            Request.Builder()
                .url(BuildConfig.MOSQUE_REPORT_ORIGIN + path)
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/156.0.0.0 Safari/537.36",
                )
        if (secret != null) request.header("Authorization", "Bearer " + secret)
        if (path == "/v1/metrics") request.tag(String::class.java, METRICS_TAG)
        if (path == "/v1/walks") request.tag(String::class.java, WALK_TAG)
        val payload = body?.toString()?.toRequestBody("application/json".toMediaType())
        val transport = if (path == "/v1/walks") {
            // A default-network handoff must not move this volunteered route to a mobile connection.
            val network = requireNotNull(walkNetwork)
            client.newBuilder().socketFactory(network.socketFactory)
                .dns(object : Dns {
                    override fun lookup(hostname: String): List<InetAddress> = network.getAllByName(hostname).toList()
                }).build()
        } else client
        val call = transport.newCall(request.method(method, payload).build())
        onWalkCall?.invoke(call)
        if (metricAllowed != null) synchronized(metricCalls) {
            if (!metricAllowed()) throw java.io.IOException("Automatic reporting disabled")
            metricCalls.add(call)
        }
        try {
            call.execute().use { response ->
                val result = response.body?.string().orEmpty()
                return response.code to (runCatching { JSONObject(result) }.getOrNull() ?: JSONObject())
            }
        } finally {
            if (metricAllowed != null) synchronized(metricCalls) { metricCalls.remove(call) }
        }
    }

    fun scheduleNew(c: Context, store: MosqueReportStore) {
        while (true) {
            val report = store.newlyQueued.poll() ?: break
            schedule(c, report.id, report.kind, report.urgent)
        }
        ensureBatchWork(c, store)
    }

    fun recover(c: Context, store: MosqueReportStore) {
        val now = System.currentTimeMillis()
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
        store.db.rawQuery("SELECT id,kind,urgent FROM outbox", null).use { rows ->
            while (rows.moveToNext()) schedule(c, rows.getString(0), rows.getString(1), rows.getInt(2) != 0)
        }
        ensureBatchWork(c, store)
    }

    @Synchronized
    private fun ensureBatchWork(c: Context, store: MosqueReportStore) {
        if (store.batchWorkEnqueued || !MosqueReportStore.enabled(c)) return
        val workPending = store.db.rawQuery("""
            SELECT 1 FROM app_counts
            UNION ALL SELECT 1 FROM boundary_counts
            UNION ALL SELECT 1 FROM alarm_occurrences WHERE armed=1 AND terminal IS NULL LIMIT 1
        """.trimIndent(), null).use { it.moveToFirst() }
        if (!workPending) return
        val job = PeriodicWorkRequestBuilder<AppMetricBatchWorker>(6, TimeUnit.HOURS)
            .setInitialDelay(15, TimeUnit.MINUTES)
            .addTag(METRICS_TAG)
            .build()
        WorkManager.getInstance(c).enqueueUniquePeriodicWork(BATCH_WORK, ExistingPeriodicWorkPolicy.KEEP, job)
        store.batchWorkEnqueued = true
    }

    internal fun reportNetwork(kind: String): NetworkType =
        if (kind == "walk") NetworkType.UNMETERED else NetworkType.CONNECTED

    internal fun scheduleUnmeteredWalk(c: Context, id: String) = schedule(c, id, "walk", urgent = false)

    private fun schedule(c: Context, id: String, kind: String, urgent: Boolean) {
        if (MosqueReportStore.isAutomatic(kind) && !MosqueReportStore.enabled(c)) return
        val job =
            OneTimeWorkRequestBuilder<MosqueReportWorker>()
                .setInputData(workDataOf("id" to id, "kind" to kind, UNMETERED_WALK to (kind == "walk")))
                .setConstraints(
                    Constraints.Builder().setRequiredNetworkType(reportNetwork(kind)).build()
                )
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
        if (urgent && android.os.Build.VERSION.SDK_INT >= 31)
            job.setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
        if (MosqueReportStore.isAutomatic(kind)) job.addTag(METRICS_TAG)
        if (kind == "walk") job.addTag(WALK_TAG)
        WorkManager.getInstance(c)
            .enqueueUniqueWork(
                if (kind == "walk") "mosque-report-unmetered-walk-" + id else "mosque-report-" + kind + "-" + id,
                ExistingWorkPolicy.KEEP,
                job.build(),
            )
    }

    @Synchronized
    fun cancelMetrics(c: Context) {
        MosqueReportStore.get(c).batchWorkEnqueued = false
        synchronized(metricCalls) { metricCalls.forEach { it.cancel() } }
        cancel(c, METRICS_TAG)
    }

    fun cancelWalks(c: Context) = cancel(c, WALK_TAG)

    private fun cancel(c: Context, tag: String) {
        WorkManager.getInstance(c).cancelAllWorkByTag(tag)
        (client.dispatcher.queuedCalls() + client.dispatcher.runningCalls()).forEach { call ->
            if (call.request().tag(String::class.java) == tag) call.cancel()
        }
    }

    fun submit(c: Context, kind: String, fields: JSONObject, id: String): String {
        val store = MosqueReportStore.get(c)
        store.db.atomic { queueSubmission(store, kind, fields, id) }
        scheduleNew(c, store)
        return id
    }

    internal fun queueSubmission(
        store: MosqueReportStore,
        kind: String,
        fields: JSONObject,
        id: String,
    ) {
        if (store.keys("SELECT id FROM receipts WHERE id=?", id).isEmpty()) {
            require(store.keys("SELECT id FROM outbox WHERE kind NOT IN ('metrics','app_metrics')").size < 32)
            val secret = UUID.randomUUID().toString() + UUID.randomUUID().toString()
            val now = System.currentTimeMillis()
            store.db.execSQL(
                "INSERT INTO receipts VALUES(?,?,?,?,?)",
                arrayOf<Any>(id, secret, kind, "queued", now),
            )
            store.queue(
                if (kind == "walk") "walk" else "ticket",
                JSONObject().put("id", id).put("kind", kind).put("fields", fields),
                now,
            )
        }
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

class AppMetricBatchWorker(c: Context, args: WorkerParameters) : Worker(c, args) {
    override fun doWork(): Result {
        val store = MosqueReportStore.get(applicationContext)
        if (!MosqueReportStore.enabled(applicationContext)) return Result.success()
        // Reschedule any committed report whose original process exited before enqueueing work.
        MosqueReportDelivery.recover(applicationContext, store)
        AlarmOutcomes.reconcile(applicationContext)
        store.sealAppCounts(System.currentTimeMillis())
        MosqueReportDelivery.scheduleNew(applicationContext, store)
        return Result.success()
    }
}

class MosqueReportWorker(c: Context, args: WorkerParameters) : Worker(c, args) {
    @Volatile private var walkCall: Call? = null

    override fun onStopped() {
        super.onStopped()
        walkCall?.cancel()
    }

    override fun doWork(): Result {
        val id = inputData.getString("id") ?: return Result.failure()
        val store = MosqueReportStore.get(applicationContext)
        val row =
            store.db.rawQuery("SELECT kind,created,body FROM outbox WHERE id=?", arrayOf(id)).use {
                if (it.moveToFirst())
                    Triple(it.getString(0), it.getLong(1), JSONObject(it.getString(2)))
                else null
            } ?: return Result.success()
        if (inputData.getString("kind") != row.first) return Result.success()
        val metric = MosqueReportStore.isAutomatic(row.first)
        val walk = row.first == "walk"
        val withdraw = row.first == "withdraw"
        val expired = System.currentTimeMillis() - row.second > MosqueReportStore.OUTBOX_RETENTION_MS
        if (
            expired ||
                metric && !store.automaticAllowed(row.third.optInt("schema", 1)) ||
                walk && MosqueWalkSharing.since(applicationContext) !in 1L..row.second
        ) {
            store.db.atomic {
                if (metric && expired) store.removeMetric(id, "expired")
                else store.db.execSQL("DELETE FROM outbox WHERE id=? AND kind=?", arrayOf(id, row.first))
                if (!metric) store.db.execSQL("UPDATE receipts SET status='expired' WHERE id=?", arrayOf(id))
            }
            if (metric && expired) MosqueReportDelivery.scheduleNew(applicationContext, store)
            return Result.success()
        }
        if (walk && !inputData.getBoolean(MosqueReportDelivery.UNMETERED_WALK, false)) {
            // An earlier app version enqueued this worker with CONNECTED and a different work name.
            MosqueReportDelivery.scheduleUnmeteredWalk(applicationContext, id)
            return Result.success()
        }
        val connectivity = if (walk) applicationContext.getSystemService(ConnectivityManager::class.java) else null
        val walkNetwork = if (walk) {
            val network = connectivity?.activeNetwork ?: return Result.retry()
            if (connectivity.getNetworkCapabilities(network)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) != true)
                return Result.retry()
            network
        } else null
        val data = row.third
        if (metric && !data.has("age")) {
            val age = (System.currentTimeMillis() - row.second).coerceAtLeast(0)
            data.put(
                "age",
                when {
                    age >= 300_000 -> "ge300"
                    age >= 60_000 -> "lt300"
                    else -> delayBand(age)
                },
            )
            if (row.first == MosqueReportStore.APP_METRICS) {
                // Retries of a sealed batch retain even its first-attempt delivery age.
                store.db.execSQL("UPDATE outbox SET body=? WHERE id=? AND kind=?", arrayOf(data.toString(), id, row.first))
            }
        }
        val secret =
            if (metric) null
            else
                store.keys("SELECT secret FROM receipts WHERE id=?", id).singleOrNull()
                    ?: return Result.failure()
        val (code, response) =
            try {
                if (isStopped) return Result.retry()
                if (withdraw)
                    MosqueReportDelivery.request("/v1/tickets/" + id, "DELETE", null, secret)
                else
                    MosqueReportDelivery.request(
                        if (metric) "/v1/metrics" else if (walk) "/v1/walks" else "/v1/tickets",
                        "POST",
                        data,
                        secret,
                        metricAllowed = if (metric) ({
                            store.automaticAllowed(data.optInt("schema", 1)) &&
                                store.keys("SELECT id FROM outbox WHERE id=? AND kind=?", id, row.first).isNotEmpty()
                        }) else null,
                        walkNetwork = walkNetwork,
                        onWalkCall = if (walk) ({ call ->
                            walkCall = call
                            if (isStopped || MosqueWalkSharing.since(applicationContext) !in 1L..row.second ||
                                connectivity?.getNetworkCapabilities(walkNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) != true)
                                call.cancel()
                        }) else null,
                    )
            } catch (_: java.io.IOException) {
                return Result.retry()
            }
        if (code == 408 || code == 429 || code >= 500) return Result.retry()
        if (
            code in 200..299 &&
                (metric && !response.optBoolean("accepted") || !metric && !response.has("status"))
        )
            return Result.retry()
        store.db.atomic {
            if (walk && code in 200..299 && response.optString("status") == "received")
                WalkEvidenceSelection.delivered(store.db, id)
            if (metric && code !in 200..299) store.removeMetric(id, "rejected")
            else store.db.execSQL("DELETE FROM outbox WHERE id=? AND kind=?", arrayOf(id, row.first))
            if (!metric)
                store.db.execSQL(
                    "UPDATE receipts SET status=? WHERE id=? AND status=?",
                    arrayOf(
                        if (code in 200..299) response.optString("status", "received")
                        else "rejected",
                        id,
                        if (withdraw) "withdrawing" else "queued",
                    ),
                )
        }
        if (metric && code !in 200..299) MosqueReportDelivery.scheduleNew(applicationContext, store)
        return if (code in 200..299) Result.success() else Result.failure()
    }
}
