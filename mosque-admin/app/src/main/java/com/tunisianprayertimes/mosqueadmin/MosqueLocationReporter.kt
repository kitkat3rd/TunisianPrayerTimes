package com.tunisianprayertimes.mosqueadmin

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.security.MessageDigest
import java.util.Base64
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import org.json.JSONArray
import org.json.JSONObject

/** Delivers the saved name and setup location using the same ticket ID on retries. */
internal class MosqueLocationReporter(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val name = inputData.getString("public_name") ?: return Result.failure()
        val point = MapPoint(inputData.getDouble("longitude", Double.NaN), inputData.getDouble("latitude", Double.NaN))
        if (!point.valid) return Result.failure()
        val secret = inputData.getString("receipt") ?: return Result.failure()
        if (inputData.getString("origin") != BuildConfig.MOSQUE_REPORT_ORIGIN) return Result.failure()
        val geometry = JSONObject().put("type", "Point")
            .put("coordinates", JSONArray().put(point.longitude).put(point.latitude))
        val fields = JSONObject().put("public_name", name).put("geometry", geometry)
        val payload = JSONObject().put("id", id.toString()).put("kind", "mosque_location").put("fields", fields)
        val status = try {
            runInterruptible(Dispatchers.IO) { post(payload.toString().encodeToByteArray(), secret) }
        } catch (_: IOException) {
            return Result.retry()
        }
        return when (status) {
            HttpURLConnection.HTTP_CREATED -> Result.success()
            HttpURLConnection.HTTP_CLIENT_TIMEOUT, 429, in 500..599 -> Result.retry()
            else -> Result.failure()
        }
    }

    private fun post(payload: ByteArray, secret: String): Int {
        val uri = URI.create(BuildConfig.MOSQUE_REPORT_ORIGIN + "/v1/tickets")
        val connection = (uri.toURL().openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            instanceFollowRedirects = false
            connectTimeout = 8_000
            readTimeout = 8_000
            doOutput = true
            setFixedLengthStreamingMode(payload.size)
            setRequestProperty("Authorization", "Bearer $secret")
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("User-Agent", "Mosque Screen")
        }
        try {
            connection.outputStream.use { it.write(payload) }
            return connection.responseCode
        } finally {
            connection.disconnect()
        }
    }

}

internal fun enqueueMosqueLocationReport(context: Context, report: MosqueLocationReport) {
    val origin = BuildConfig.MOSQUE_REPORT_ORIGIN
    val identity = "${report.point.longitude}\u0000${report.point.latitude}\u0000${report.name}\u0000$origin".encodeToByteArray()
    val digest = MessageDigest.getInstance("SHA-256").digest(identity)
    val key = Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
    val request = OneTimeWorkRequestBuilder<MosqueLocationReporter>()
        .setInputData(workDataOf(
            "public_name" to report.name,
            "longitude" to report.point.longitude,
            "latitude" to report.point.latitude,
            "receipt" to "${UUID.randomUUID()}${UUID.randomUUID()}",
            "origin" to origin,
        ))
        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
        .build()
    WorkManager.getInstance(context).enqueueUniqueWork("mosque-location-$key", ExistingWorkPolicy.KEEP, request)
}
