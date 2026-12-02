package com.tunisianprayertimes

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.Process
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.Instant
import java.util.UUID

/** App-private silencing diagnostics, including the inputs used during mosque observation. */
internal object SilenceDiagnostics {
    internal const val MAX_FILE_BYTES = 2 * 1024 * 1024L
    internal const val DIRECTORY = "silence-diagnostics"
    internal const val CURRENT = "silence.jsonl"
    internal const val PREVIOUS = "silence.previous.jsonl"
    private const val TAG = "SilenceDiagnostics"
    @Volatile private var watchAudioUntil = -1L
    private var writeFailed = false
    private var segment = 0L

    internal class MosqueObservation(internal val evidence: JSONObject) {
        internal val id = UUID.randomUUID().toString()
        internal var writtenInSegment: Long? = null

        fun record(context: Context, event: String, vararg fields: Pair<String, Any?>) =
            write(context, event, fields, this)
    }

    fun record(context: Context, event: String, vararg fields: Pair<String, Any?>) =
        write(context, event, fields)

    @Synchronized
    private fun write(context: Context, event: String, fields: Array<out Pair<String, Any?>>,
        observation: MosqueObservation? = null) {
        try {
            val entry = entry(event, observation)
            fields.forEach { (key, value) -> entry.put(key, jsonValue(value)) }
            val bytes = line(entry)
            val directory = File(context.noBackupFilesDir, DIRECTORY)
            if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Could not create diagnostic directory")
            val current = File(directory, CURRENT)
            var evidence = observation?.takeUnless { current.isFile && it.writtenInSegment == segment }?.let(::evidenceLine)
            if (current.length() + bytes.size + (evidence?.size ?: 0) > MAX_FILE_BYTES && current.isFile) {
                Files.move(current.toPath(), File(directory, PREVIOUS).toPath(), StandardCopyOption.REPLACE_EXISTING)
                segment++
                // The previous segment can be discarded while this observation is still running.
                if (evidence == null) evidence = observation?.let(::evidenceLine)
            }
            // Write before returning from the event, including when it arrived in a cold broadcast receiver.
            FileOutputStream(current, true).use { output ->
                evidence?.let(output::write)
                output.write(bytes)
            }
            observation?.writtenInSegment = segment
            writeFailed = false
        } catch (error: Exception) {
            if (!writeFailed) Log.w(TAG, "Could not write silencing diagnostics", error)
            writeFailed = true
        }
    }

    private fun entry(event: String, observation: MosqueObservation?) = JSONObject()
        .put("time", Instant.now().toString())
        .put("elapsed_ms", SystemClock.elapsedRealtime())
        .put("pid", Process.myPid())
        .put("event", event)
        .apply { observation?.let { put("observation_id", it.id) } }

    private fun evidenceLine(observation: MosqueObservation) =
        line(entry("mosque_observation_context", observation).put("evidence", observation.evidence))

    private fun line(entry: JSONObject) = (entry.toString() + "\n").toByteArray(Charsets.UTF_8)

    private fun jsonValue(value: Any?): Any = when (value) {
        is Enum<*> -> value.name
        is Double -> value.takeIf(Double::isFinite) ?: JSONObject.NULL
        null -> JSONObject.NULL
        else -> value
    }

    @Synchronized
    fun snapshot(context: Context): List<ByteArray> {
        val directory = File(context.noBackupFilesDir, DIRECTORY)
        return listOf(PREVIOUS, CURRENT).mapNotNull { name ->
            File(directory, name).takeIf(File::isFile)?.readBytes()
        }
    }

    fun observeAudio(context: Context) {
        val filter = IntentFilter(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED).apply {
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
        }
        runCatching {
            ContextCompat.registerReceiver(context, object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    if (SystemClock.elapsedRealtime() <= watchAudioUntil) {
                        audioState(context, intent.action?.substringAfterLast('.') ?: "broadcast")
                    }
                }
            }, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        }.onFailure { record(context, "audio_observer_failed", "error" to it.javaClass.simpleName) }
    }

    /** Android can apply a rule asynchronously, after the Binder call returned. */
    fun expectAudioChange() {
        watchAudioUntil = SystemClock.elapsedRealtime() + 10_000L
    }

    fun audioState(context: Context, source: String) {
        runCatching {
            val notifications = context.getSystemService(NotificationManager::class.java)
            val audio = context.getSystemService(AudioManager::class.java)
            record(context, "audio_state", "source" to source, "ringer_mode" to audio.ringerMode,
                "interruption_filter" to notifications.currentInterruptionFilter)
        }.onFailure { record(context, "audio_state_failed", "source" to source, "error" to it.javaClass.simpleName) }
    }
}
