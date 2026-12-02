package com.tunisianprayertimes

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.RandomAccessFile
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class)
class SilenceDiagnosticsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test fun aDeliveredAlarmRecordsItsRequestedTimeAndWhyItWasIgnored() {
        val now = Instant.parse("2026-11-30T11:46:00Z")
        val scheduledAt = now.minusSeconds(15 * 60).toEpochMilli()
        val previousClock = SilenceScheduler.clock
        try {
            SilenceScheduler.clock = { now }
            PrefsManager.setEnabled(context, false)
            SilenceReceiver().onReceive(context, Intent(SilenceScheduler.ACTION_MOSQUE_OBSERVE)
                .putExtra(SilenceScheduler.EXTRA_TRIGGER_AT, scheduledAt)
                .putExtra(SilenceScheduler.EXTRA_PRAYER, Prayer.DHUHR.name))
        } finally {
            SilenceScheduler.clock = previousClock
        }

        val entries = SilenceDiagnostics.snapshot(context).single().toString(Charsets.UTF_8)
            .lineSequence().filter(String::isNotBlank).map(::JSONObject).toList()
        val received = entries.single { it.getString("event") == "alarm_received" }
        assertEquals(scheduledAt, received.getLong("trigger_at_ms"))
        assertEquals(900_000L, received.getLong("delay_ms"))
        assertEquals("DHUHR", received.getString("prayer"))
        val ignored = entries.single { it.getString("event") == "alarm_ignored" }
        assertEquals("mosque_mode_disabled", ignored.getString("reason"))
    }

    @Test fun currentLogRotatesAndExportKeepsNewestSegmentsInOrder() {
        val directory = File(context.noBackupFilesDir, SilenceDiagnostics.DIRECTORY).apply { mkdirs() }
        val current = File(directory, SilenceDiagnostics.CURRENT)
        val previous = File(directory, SilenceDiagnostics.PREVIOUS)
        previous.writeText("older history")
        current.writeText("last segment")
        RandomAccessFile(current, "rw").use { it.setLength(SilenceDiagnostics.MAX_FILE_BYTES) }

        SilenceDiagnostics.record(context, "new_event", "value" to Double.POSITIVE_INFINITY)

        val (archived, active) = SilenceDiagnostics.snapshot(context)
        assertEquals(SilenceDiagnostics.MAX_FILE_BYTES, previous.length())
        assertTrue(archived.toString(Charsets.UTF_8).startsWith("last segment"))
        val entry = JSONObject(active.toString(Charsets.UTF_8))
        assertEquals("new_event", entry.getString("event"))
        assertTrue(entry.isNull("value"))
    }

    @Test fun anOngoingObservationKeepsItsContextAfterTheOriginalSegmentIsDiscarded() {
        val evidence = JSONObject().put("boundaries", JSONObject().put("type", "FeatureCollection"))
        val observation = SilenceDiagnostics.MosqueObservation(evidence)
        observation.record(context, "mosque_observation_started")
        val current = File(File(context.noBackupFilesDir, SilenceDiagnostics.DIRECTORY), SilenceDiagnostics.CURRENT)
        RandomAccessFile(current, "rw").use { it.setLength(SilenceDiagnostics.MAX_FILE_BYTES) }
        SilenceDiagnostics.record(context, "alarm_received")
        RandomAccessFile(current, "rw").use { it.setLength(SilenceDiagnostics.MAX_FILE_BYTES) }
        observation.record(context, "mosque_fix", "latitude" to 36.8, "longitude" to 10.2)
        observation.record(context, "mosque_decision", "desired" to true)

        val active = SilenceDiagnostics.snapshot(context).last().toString(Charsets.UTF_8)
            .lineSequence().filter(String::isNotBlank).map(::JSONObject).toList()
        assertEquals(listOf("mosque_observation_context", "mosque_fix", "mosque_decision"), active.map { it.getString("event") })
        assertEquals(setOf(observation.id), active.map { it.getString("observation_id") }.toSet())
        assertEquals(evidence.toString(), active.first().getJSONObject("evidence").toString())
    }
}
