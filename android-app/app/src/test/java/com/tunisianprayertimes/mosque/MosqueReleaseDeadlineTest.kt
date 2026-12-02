package com.tunisianprayertimes.mosque

import android.app.AlarmManager
import android.app.Application
import android.app.PendingIntent
import android.content.Context
import android.os.SystemClock
import com.tunisianprayertimes.SilenceDiagnostics
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowAlarmManager

@Implements(AlarmManager::class)
class MosqueDeadlineAlarmShadow : ShadowAlarmManager() {
    var beforeSet: ((Long) -> Unit)? = null
    var beforeCancel: (() -> Unit)? = null

    @Implementation
    override fun setExactAndAllowWhileIdle(type: Int, elapsed: Long, operation: PendingIntent) {
        if (shadowOf(operation).savedIntent.action == MosqueControlReceiver.DEADLINE) beforeSet?.invoke(elapsed)
        super.setExactAndAllowWhileIdle(type, elapsed, operation)
    }

    @Implementation
    override fun cancel(operation: PendingIntent) {
        if (shadowOf(operation).savedIntent.action == MosqueControlReceiver.DEADLINE) beforeCancel?.invoke()
        super.cancel(operation)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class,
    shadows = [AvailablePlayServices::class, MosqueDeadlineAlarmShadow::class],
    instrumentedPackages = ["com.google.android.gms.common"])
class MosqueReleaseDeadlineTest : MosqueGraceFixture() {
    private val alarms get() = Shadow.extract<MosqueDeadlineAlarmShadow>(context.getSystemService(AlarmManager::class.java))

    @Test fun refusedExpiryAlarmCannotLeaveATemporaryMosqueRuleActive() {
        begin(secondsBeforeEnd = 180)
        val requestedAtAlarmWrite = mutableMapOf<Long, Boolean>()
        alarms.beforeSet = { deadline ->
            requestedAtAlarmWrite[deadline] = requested()
            throw SecurityException("exact alarm access revoked during registration")
        }
        fix(-180, inside = false)
        fix(-145)
        assertEquals(false, requestedAtAlarmWrite[SystemClock.elapsedRealtime() + 45_000])
        assertFalse(requestedAtAlarmWrite.containsValue(true))
        assertFalse(requested())
    }

    @Test fun anEarlierPendingWakeIsKeptAndADeliveredWakeCanBeRearmed() {
        val first = SystemClock.elapsedRealtime() + 30_000
        val later = first + 20_000
        // An old process or boot may have left the previous version's journal behind.
        context.getSharedPreferences("mosque_presence", Context.MODE_PRIVATE).edit()
            .putLong("deadline_elapsed", first).commit()
        fun pending() = alarms.scheduledAlarms.single {
            shadowOf(it.operation).savedIntent.action == MosqueControlReceiver.DEADLINE
        }.triggerAtTime
        assertTrue(MosqueSilenceMonitor.armDeadline(context, first))
        assertEquals(first, pending())
        assertTrue(MosqueSilenceMonitor.armDeadline(context, later))
        assertEquals(first, pending())
        MosqueSilenceMonitor.deadlineDelivered(context)
        assertTrue(MosqueSilenceMonitor.armDeadline(context, later))
        assertEquals(later, pending())
    }

    @Test fun stoppingAVisitReleasesTheRuleBeforeCancellingItsWakeup() {
        begin()
        confirm()
        val requestedAtCancellation = mutableListOf<Boolean>()
        alarms.beforeCancel = { requestedAtCancellation.add(requested()) }
        MosqueSilenceMonitor.stopLocked(context, needsRearm = false)
        assertEquals(listOf(false), requestedAtCancellation)
        alarms.beforeCancel = null

        val entries = SilenceDiagnostics.snapshot(context).asSequence().flatMap { it.toString(Charsets.UTF_8).lineSequence() }
            .filter(String::isNotBlank).map(::JSONObject).toList()
        val observation = entries.single { it.getString("event") == "mosque_observation_context" }
        val evidence = observation.getJSONObject("evidence")
        val area = evidence.getJSONObject("boundaries").getJSONArray("features").getJSONObject(0)
        assertEquals("hall", area.getString("id"))
        val ring = area.getJSONObject("geometry").getJSONArray("coordinates").getJSONArray(0).getJSONArray(0)
        assertEquals(5, ring.length())
        assertEquals(0.001, ring.getJSONArray(2).getDouble(0), 0.0)
        assertEquals(1, evidence.getJSONArray("wake_circles").length())
        val fixes = entries.filter { it.getString("event") == "mosque_fix" }
        assertEquals(3, fixes.size)
        for (entry in fixes) {
            assertEquals(observation.getString("observation_id"), entry.getString("observation_id"))
            assertEquals(0.0005, entry.getDouble("latitude"), 0.0)
            assertEquals(0.0005, entry.getDouble("longitude"), 0.0)
            assertEquals(4.0, entry.getDouble("accuracy_m"), 0.0)
        }
        val writes = entries.filter { it.getString("event") == "dnd_rule_write_returned" && it.getString("owner") == "MOSQUE" }
        assertEquals(listOf(true, false), writes.map { it.getBoolean("desired") })
    }
}
