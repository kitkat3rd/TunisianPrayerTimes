package com.tunisianprayertimes.mosque

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.job.JobScheduler
import android.content.Intent
import android.location.Location
import android.location.LocationManager
import android.os.SystemClock
import android.provider.Settings
import com.google.android.gms.location.Geofence
import com.tunisianprayertimes.Prayer
import com.tunisianprayertimes.SilenceDiagnostics
import com.tunisianprayertimes.mosque.presence.AutomaticSilenceMode
import com.tunisianprayertimes.mosque.presence.PresenceState
import org.junit.Assert.*
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class, shadows = [AvailablePlayServices::class],
    instrumentedPackages = ["com.google.android.gms.common"])
class MosqueObservationInterruptionTest : MosqueGraceFixture() {
    @Test @Config(sdk = [33])
    fun aVisitCanBeConfirmedWhenObservationNotificationsAreBlocked() {
        val app = shadowOf(RuntimeEnvironment.getApplication())
        app.grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(
            MosqueObservationService.CHANNEL, "Mosque location", NotificationManager.IMPORTANCE_NONE,
        ))
        begin()
        confirm()
        assertTrue(requested())

        app.denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        assertNotNull(AdaptiveMosqueMonitor.reconcile(context))
        assertTrue(requested())
    }

    @Test @Config(sdk = [31])
    fun anEarlyPermissionCheckKeepsTheRuleAndArmsTheActualCutoff() {
        begin(secondsBeforeEnd = 180)
        fix(-175)
        val scheduler = context.getSystemService(JobScheduler::class.java)
        val early = requireNotNull(scheduler.getPendingJob(MosqueLocationSwitchJob.CUTOFF_ID))
        assertTrue(early.minLatencyMillis < early.maxExecutionDelayMillis)
        assertEquals(115_000L, early.maxExecutionDelayMillis)
        assertEquals(window.end.toEpochMilli(), early.transientExtras.getLong("rule_cutoff"))
        at(-55)
        assertTrue(MosqueLocationSwitchJob.cutoff(context, Intent().putExtras(early.transientExtras)))
        assertTrue(requested())
        val final = requireNotNull(scheduler.getPendingJob(MosqueLocationSwitchJob.CUTOFF_ID))
        assertEquals(55_000L, final.minLatencyMillis)
        assertEquals(final.minLatencyMillis, final.maxExecutionDelayMillis)
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        at(0)
        MosqueLocationSwitchJob.cutoff(context, Intent().putExtras(final.transientExtras))
        assertFalse(requested())
    }

    @Test @Config(sdk = [31])
    fun theIndependentCutoffJobWithdrawsAnOwnedRuleAfterExactAlarmAccessIsLost() {
        begin()
        confirm()
        val scheduler = context.getSystemService(JobScheduler::class.java)
        val job = requireNotNull(scheduler.getPendingJob(MosqueLocationSwitchJob.CUTOFF_ID))
        val window = Intent().putExtras(job.transientExtras)
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        MosqueLocationSwitchJob.cutoff(context, window)
        assertFalse(requested())
        assertNull(scheduler.getPendingJob(MosqueLocationSwitchJob.CUTOFF_ID))
        assertFalse(MosqueLocationSwitchJob.cutoff(context, window))
    }

    @Test fun locationSwitchJobRecoversAColdParkAndCannotRearmAfterDismissal() {
        begin(secondsBeforeEnd = 600)
        AdaptiveMosqueMonitor.setWakeCoverage(token, requireNotNull(plan()).endElapsed)
        fixAtLongitude(-598, .05)
        assertNull(plan())
        val scheduler = context.getSystemService(JobScheduler::class.java)
        val job = requireNotNull(scheduler.getPendingJob(MosqueLocationSwitchJob.ID))
        @Suppress("DEPRECATION")
        val switch = Settings.Secure.getUriFor(Settings.Secure.LOCATION_MODE)
        assertEquals(switch, job.triggerContentUris!!.single().uri)
        assertFalse(job.isPersisted)
        val scope = Intent().putExtras(job.transientExtras)
        coldStart()
        shadowOf(context.getSystemService(LocationManager::class.java)).setLocationEnabled(false)
        at(-550)
        assertTrue(MosqueLocationSwitchJob.changed(context, scope))
        assertTrue(AdaptiveMosqueMonitor.fallbackRequested(context))
        assertTrue(requested())

        MosqueSilenceMonitor.skip(context, scope.getStringArrayListExtra("scope")!!.toSet())
        assertFalse(requested())
        assertNull(scheduler.getPendingJob(MosqueLocationSwitchJob.ID))
        assertFalse(MosqueLocationSwitchJob.changed(context, scope))
        assertFalse(requested())
    }

    @Test fun soundRevalidationBeforeLocationLossStillRetiresTheOldGeofences() {
        begin()
        confirm()
        context.getSharedPreferences("mosque_presence", 0).edit().putString("geofence_token", token).commit()
        shadowOf(context.getSystemService(LocationManager::class.java)).setLocationEnabled(false)
        assertTrue(SilenceCoordinator.set(context, SilenceOwner.MOSQUE, true))
        assertNull(AdaptiveMosqueMonitor.reconcile(context))
        assertFalse(MosqueObservationService.validGeofenceToken(context, token))
        assertTrue(AdaptiveMosqueMonitor.fallbackRequested(context))
    }

    @Test fun soundRevalidationBeforeTheLocationBroadcastStillRearmsTheRestoredProvider() {
        begin(secondsBeforeEnd = 100)
        val locations = shadowOf(context.getSystemService(LocationManager::class.java))
        locations.setLocationEnabled(false)
        assertNull(AdaptiveMosqueMonitor.reconcile(context))
        assertTrue(AdaptiveMosqueMonitor.fallbackRequested(context))

        locations.setLocationEnabled(true)
        // A DND callback can revalidate the existing rule before MODE_CHANGED is delivered.
        assertTrue(SilenceCoordinator.set(context, SilenceOwner.MOSQUE, true))
        val restored = requireNotNull(AdaptiveMosqueMonitor.reconcile(context))
        assertNotEquals(token, restored.token)
        val alarm = shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms.single {
            shadowOf(it.operation).savedIntent.action == MosqueControlReceiver.RECHECK
        }
        assertTrue(alarm.triggerAtTime in SystemClock.elapsedRealtime()..SystemClock.elapsedRealtime() + 1_000L)
        assertTrue(requested())
    }

    private fun coldStart() = synchronized(SilenceCoordinator.serial) {
        // A killed process loses these fields without receiving a service stop callback.
        AdaptiveMosqueMonitor::class.java.getDeclaredField("current").apply {
            isAccessible = true
            set(null, null)
        }
        MosqueSilenceMonitor::class.java.getDeclaredField("recoveryDone").apply {
            isAccessible = true
            setBoolean(null, false)
        }
        MosqueSilenceMonitor::class.java.getDeclaredField("armedDeadline").apply {
            isAccessible = true
            set(null, null)
        }
        SilenceCoordinator.recover(context)
    }

    private fun accept() = AdaptiveMosqueMonitor.accepted(context, token, requireNotNull(plan()).generation)
    private fun pending() = MosqueObservationInterruptions.pending(context)

    private fun releases() = SilenceDiagnostics.snapshot(context)
        .flatMap { it.toString(Charsets.UTF_8).lineSequence().filter(String::isNotBlank).toList() }
        .map(::JSONObject).count { it.optString("event") == "dnd_rule_write_returned" &&
            it.optString("owner") == "MOSQUE" && !it.optBoolean("desired") }

    @Test fun restoringGpsWhileTheFallbackProcessIsDeadKeepsSilenceUntilFreshEvidence() {
        begin(secondsBeforeEnd = 180)
        val locations = shadowOf(context.getSystemService(LocationManager::class.java))
        locations.setLocationEnabled(false)
        MosqueSilenceMonitor.reconcile(context)
        assertTrue(requested())
        val before = releases()
        locations.setLocationEnabled(true)
        coldStart()
        assertTrue(AdaptiveMosqueMonitor.fallbackRequested(context))
        assertEquals(before, releases())
        token = requireNotNull(AdaptiveMosqueMonitor.reconcile(context, canStart = true)).token
        for (second in -170L..-146L step 4) fix(second, inside = false)
        assertFalse(requested())
    }

    @Test fun restoringGpsAfterTheNominalCutoffCannotReviveAColdFallback() {
        begin(secondsBeforeEnd = 180)
        val locations = shadowOf(context.getSystemService(LocationManager::class.java))
        locations.setLocationEnabled(false)
        MosqueSilenceMonitor.reconcile(context)
        assertTrue(requested())
        at(1)
        locations.setLocationEnabled(true)
        coldStart()
        assertFalse(requested())
        assertFalse(AdaptiveMosqueMonitor.fallbackRequested(context))
    }

    @Test fun gpsLostDuringTheRestartCheckHandsTheOwnedRuleToFallbackWithoutAnAudibleGap() {
        restartDuringConfirmedVisit()
        wakeAfterRestart()
        val before = releases()
        at(-30)
        shadowOf(context.getSystemService(LocationManager::class.java)).setLocationEnabled(false)
        MosqueSilenceMonitor.reconcile(context)
        assertTrue(AdaptiveMosqueMonitor.fallbackRequested(context))
        assertEquals("the already active rule was withdrawn during the handoff", before, releases())
    }

    @Test fun theParkedSettingsAlarmSurvivesProcessLossWithoutStartingGpsOnAHealthyPhone() {
        Settings.Global.putInt(context.contentResolver, Settings.Global.BOOT_COUNT, 7)
        begin(secondsBeforeEnd = 600)
        context.getSharedPreferences("mosque_presence", Application.MODE_PRIVATE).edit()
            .putString("geofence_token", token).commit()
        AdaptiveMosqueMonitor.setWakeCoverage(token, requireNotNull(plan()).endElapsed)
        fixAtLongitude(-598, .05)
        assertNull(plan())
        val alarm = MosqueSilenceMonitor.stampObservation(context, Intent(MosqueControlReceiver.RECHECK))
            .putExtra("parked_registration", token)
        coldStart()
        at(-478)
        MosqueControlReceiver().onReceive(context, alarm)
        assertFalse(requested())
        assertNull(AdaptiveMosqueMonitor.reconcile(context))
        shadowOf(context.getSystemService(LocationManager::class.java)).setLocationEnabled(false)
        at(-358)
        MosqueControlReceiver().onReceive(context, alarm)
        assertTrue(AdaptiveMosqueMonitor.fallbackRequested(context))
    }

    @Test fun theOrdinaryAndroidBuildRejectsANativeMockEvenAtTheCentreOfTheHall() {
        begin()
        val fake = Location("fused").apply {
            latitude = 0.0005
            longitude = 0.0005
            accuracy = 2f
            elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
        }
        androidx.core.location.LocationCompat.setMock(fake, true)
        assertTrue(fake.toMosqueFix().isMock)
        MosqueSilenceMonitor.onLocation(context, token, fake, requireNotNull(plan()).generation)
        assertFalse(requested())
    }

    @Test fun restartingWhileGpsIsOffKeepsTheScheduledRuleUntilItsOwnCutoff() {
        Settings.Global.putInt(context.contentResolver, Settings.Global.BOOT_COUNT, 7)
        begin(secondsBeforeEnd = 120)
        shadowOf(context.getSystemService(LocationManager::class.java)).setLocationEnabled(false)
        AdaptiveMosqueMonitor.reconcile(context)
        assertTrue(AdaptiveMosqueMonitor.fallbackRequested(context))
        val before = releases()
        coldStart()
        assertTrue(AdaptiveMosqueMonitor.fallbackRequested(context))
        assertEquals(before, releases())
        at(1)
        MosqueSilenceMonitor.reconcile(context)
        assertFalse(requested())
    }


    @Test fun aLostForegroundServicePreservesOnlyConfirmedSilenceAndRechecksWithinTheCutoff() {
        Settings.Global.putInt(context.contentResolver, Settings.Global.BOOT_COUNT, 7)
        begin(secondsBeforeEnd = 120)
        fix(-120)
        fix(-112)
        fix(-104)
        val recheck = MosqueSilenceMonitor.stampObservation(context, Intent(MosqueControlReceiver.RECHECK))
        AdaptiveMosqueMonitor.serviceGone(context, token)
        assertTrue(requested())
        assertTrue(MosqueSilenceMonitor.stillObserving(context, recheck))
        assertNull(pending())
        at(-101)
        MosqueControlReceiver().onReceive(context, recheck)
        token = requireNotNull(AdaptiveMosqueMonitor.reconcile(context)).token
        restartFix(-99, 0.0016, 5f)
        assertFalse(requested())
        assertNull(pending())
        at(1)
        assertFalse(MosqueSilenceMonitor.stillObserving(context, recheck))
    }

    @Test fun aStaleRecoveryAlarmCannotResumeADismissedPrayerOrAPreviousBoot() {
        Settings.Global.putInt(context.contentResolver, Settings.Global.BOOT_COUNT, 7)
        begin()
        val alarm = MosqueSilenceMonitor.stampObservation(context, Intent(MosqueControlReceiver.RECHECK))
        assertTrue(MosqueSilenceMonitor.stillObserving(context, alarm))
        Settings.Global.putInt(context.contentResolver, Settings.Global.BOOT_COUNT, 8)
        assertFalse(MosqueSilenceMonitor.stillObserving(context, alarm))
        Settings.Global.putInt(context.contentResolver, Settings.Global.BOOT_COUNT, 7)
        MosqueSilenceMonitor.skip(context, setOf(MosquePrayerActions.key(window)))
        MosqueControlReceiver().onReceive(context, alarm)
        assertFalse(MosqueSilenceMonitor.stillObserving(context, alarm))
        assertFalse(requested())
        assertNull(plan())
    }

    private fun restartDuringConfirmedVisit(restartAt: Long = -75, lastSupportAt: Long = -284) {
        Settings.Global.putInt(context.contentResolver, Settings.Global.BOOT_COUNT, 7)
        begin(secondsBeforeEnd = 16 - lastSupportAt)
        fix(lastSupportAt - 16)
        fix(lastSupportAt - 8)
        fix(lastSupportAt)
        assertEquals(PresenceState.VISIT_CONFIRMED, plan()?.state)
        at(restartAt)
        coldStart()
        assertTrue(requested())
    }

    private fun wakeAfterRestart(): MosqueObservationPlan =
        requireNotNull(AdaptiveMosqueMonitor.reconcile(context, canStart = true,
            transition = Geofence.GEOFENCE_TRANSITION_DWELL)).also { token = it.token }

    private fun restartFix(offset: Long, longitude: Double, radius: Float) {
        at(offset)
        val plan = requireNotNull(plan())
        val fresh = Location(LocationManager.GPS_PROVIDER).apply {
            latitude = 0.0005
            this.longitude = longitude
            accuracy = radius
            elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
            time = wall.toEpochMilli()
        }
        MosqueSilenceMonitor.onLocation(context, token, fresh, plan.generation)
    }

    private fun lateRestart(supportDeadline: Long = -216, secondsBeforeSupportDeadline: Long = 13) {
        restartDuringConfirmedVisit(restartAt = supportDeadline - secondsBeforeSupportDeadline,
            lastSupportAt = supportDeadline - 300)
        assertTrue(wakeAfterRestart().highAccuracy)
        accept()
    }

    private fun indoorEstimates(supportDeadline: Long = -216) {
        restartFix(supportDeadline - 6, 0.000185, 35.3f)
        restartFix(supportDeadline - 2, 0.000184, 24.9f)
    }

    private fun recoveryAlarmAt(offset: Long) {
        at(offset)
        MosqueControlReceiver().onReceive(context, Intent(MosqueControlReceiver.DEADLINE))
    }

    @Test fun restartKeepsTheRuleOnThroughUncertainFixesAndContinuesOnFreshIndoorEvidence() {
        restartDuringConfirmedVisit()
        assertNull(pending())
        assertNull(AdaptiveMosqueMonitor.reconcile(context))
        assertTrue(requested())
        assertTrue(wakeAfterRestart().highAccuracy)

        restartFix(-71, 0.00014, 20f)
        restartFix(-64, 0.00017, 34f)
        assertTrue(requested())
        assertEquals(PresenceState.ACQUIRING, plan()?.state)
        restartFix(-57, 0.00016, 15.7f)
        assertTrue(requested())
        assertEquals(PresenceState.VISIT_CONFIRMED, plan()?.state)

        at(-30)
        MosqueControlReceiver().onReceive(context, Intent(MosqueControlReceiver.DEADLINE))
        assertTrue(requested())
        assertNull(pending())
    }

    @Test fun aLateRestartKeepsSilenceWhenFreshIndoorEstimatesPrecedeTheSupportDeadline() {
        // Recreate the Fajr sequence with a synthetic boundary, roughly 20 m of clearance,
        // and the stronger location arriving just after the five-minute deadline.
        lateRestart()
        val before = releases()

        indoorEstimates()
        assertEquals(PresenceState.ACQUIRING, plan()?.state)

        recoveryAlarmAt(-216)
        assertTrue("The rule was released while fresh locations still supported the recheck", requested())
        restartFix(-215, -0.00001, 25f) // An uncertain center just outside the wall.
        assertTrue(requested())

        restartFix(-213, 0.000183, 12.5f)
        assertEquals(PresenceState.VISIT_CONFIRMED, plan()?.state)
        assertTrue(requested())
        assertEquals(before, releases())
        assertNull(pending())
    }

    @Test fun centersNearTheWallDoNotExtendTheSupportDeadline() {
        lateRestart()
        restartFix(-222, 0.00002, 35.3f)
        restartFix(-218, 0.00002, 24.9f)

        recoveryAlarmAt(-216)
        assertFalse(requested())
        assertFalse(AdaptiveMosqueMonitor.fallbackRequested(context))
    }

    @Test fun theExtendedDeadlineSurvivesAnotherKillAndExpiresWithoutConfirmation() {
        lateRestart(secondsBeforeSupportDeadline = 20)
        indoorEstimates()
        recoveryAlarmAt(-216)
        assertTrue(requested())

        at(-205)
        coldStart()
        assertTrue(requested())
        wakeAfterRestart()
        accept()

        recoveryAlarmAt(-192)
        assertTrue(requested())
        recoveryAlarmAt(-191) // 45 seconds after the first restart.
        assertFalse(requested())
        assertFalse(AdaptiveMosqueMonitor.fallbackRequested(context))
    }

    @Test fun theExtensionEndsThirtySecondsAfterTheSupportDeadline() {
        lateRestart()
        indoorEstimates()

        recoveryAlarmAt(-187)
        assertTrue(requested())
        recoveryAlarmAt(-186) // 30 seconds after the original support deadline.
        assertFalse(requested())
        assertFalse(AdaptiveMosqueMonitor.fallbackRequested(context))
    }

    @Test fun clearDepartureDuringTheExtendedRecheckReleasesTheRuleImmediately() {
        lateRestart()
        indoorEstimates()
        recoveryAlarmAt(-216)
        assertTrue(requested())

        restartFix(-215, 0.0016, 5f)
        assertFalse(requested())
        assertNull(pending())
    }

    @Test fun dismissalClearsAnExtendedRecheckAcrossRestart() {
        lateRestart()
        indoorEstimates()
        recoveryAlarmAt(-216)
        assertTrue(requested())

        MosqueSilenceMonitor.skip(context, setOf(MosquePrayerActions.key(window)))
        assertFalse(requested())
        coldStart()
        assertFalse(requested())
        assertNull(pending())
    }

    @Test fun thePrayerCutoffBoundsTheExtendedRecheck() {
        lateRestart(supportDeadline = -16)
        indoorEstimates(supportDeadline = -16)
        recoveryAlarmAt(-16)
        assertTrue(requested())

        endAlarm()
        assertFalse(requested())
        assertNull(pending())
    }

    @Test fun restartReleasesOnFreshClearlyOutsideEvidence() {
        restartDuringConfirmedVisit()
        wakeAfterRestart()
        restartFix(-74, 0.0016, 5f)
        assertFalse(requested())
        assertNull(pending())
    }

    @Test fun anUnansweredRestartCheckHandsOffToScheduledSilenceWithoutReleasingTheRule() {
        restartDuringConfirmedVisit(restartAt = -240)
        wakeAfterRestart()
        accept()
        val before = releases()

        at(-195)
        MosqueControlReceiver().onReceive(context, Intent(MosqueControlReceiver.DEADLINE))
        assertTrue("Automatic silence was released while still waiting for the same location request", requested())
        assertTrue(AdaptiveMosqueMonitor.fallbackRequested(context))
        assertNull(MosqueVisitCheckpoint.load(context))

        at(-150)
        MosqueControlReceiver().onReceive(context, Intent(MosqueControlReceiver.DEADLINE))
        assertTrue(AdaptiveMosqueMonitor.fallbackRequested(context))

        at(-140)
        coldStart()
        assertTrue(AdaptiveMosqueMonitor.fallbackRequested(context))
        assertEquals(before, releases())
        assertNull(pending())

        endAlarm()
        assertFalse(requested())
        assertNull(pending())
    }

    @Test fun anInconclusiveReadingIsRememberedAcrossRestartAndDoesNotTriggerEarlyFallback() {
        restartDuringConfirmedVisit(restartAt = -240)
        wakeAfterRestart()
        accept()
        restartFix(-232, 0.00017, 34f)
        assertEquals(PresenceState.ACQUIRING, plan()?.state)
        assertTrue(requested())

        at(-225)
        coldStart()
        wakeAfterRestart()
        accept()
        at(-195)
        MosqueControlReceiver().onReceive(context, Intent(MosqueControlReceiver.DEADLINE))
        assertFalse(requested())
        assertFalse(AdaptiveMosqueMonitor.fallbackRequested(context))
        assertEquals(window.prayer, pending()?.prayer)
    }

    @Test fun theDeadlineReleasesWithoutAnyFixAndASecondRestartCannotExtendIt() {
        restartDuringConfirmedVisit()
        at(-50)
        coldStart()
        assertTrue(requested())
        assertNull(pending())
        at(-31)
        assertNull(AdaptiveMosqueMonitor.reconcile(context))
        assertTrue(requested())

        at(-30)
        MosqueControlReceiver().onReceive(context, Intent(MosqueControlReceiver.DEADLINE))
        assertFalse(requested())
        assertNull(MosqueVisitCheckpoint.load(context))
        val notice = requireNotNull(pending())
        assertEquals(Prayer.ISHA, notice.prayer)
        assertEquals(window.prayerDay, notice.prayerDay)
        coldStart()
        assertEquals(notice, pending())
        MosqueObservationInterruptions.acknowledge(context, "older-notice")
        assertEquals(notice, pending())
        MosqueObservationInterruptions.acknowledge(context, notice.id)
        assertNull(pending())
    }

    @Test fun aSecondProcessLossThatOutlastsTheRecheckCanReportEarlyWithdrawalOnLaunch() {
        restartDuringConfirmedVisit()
        at(-29)
        coldStart()
        assertFalse(requested())
        assertEquals(window.prayerDay, pending()?.prayerDay)
    }

    @Test fun aRestartedProviderThatCannotStartCanReportEarlyWithdrawal() {
        restartDuringConfirmedVisit()
        wakeAfterRestart()
        assertNull(pending())
        MosqueSilenceMonitor.environmentChanged(context, failed = true)
        assertFalse(requested())
        assertEquals(window.prayer, pending()?.prayer)
    }

    @Test fun packageReplacementByItselfDoesNotReportAnInterruption() {
        Settings.Global.putInt(context.contentResolver, Settings.Global.BOOT_COUNT, 7)
        begin(secondsBeforeEnd = 180)
        fix(-180)
        fix(-172)
        fix(-164)
        val state = context.getSharedPreferences("mosque_presence", 0)
        val active = JSONObject(state.getString("active_location_observation", null)!!)
        val updatedAt = wall.toEpochMilli()
        state.edit().putString("active_location_observation", active.put("recordedAt", updatedAt - 1).toString()).commit()
        @Suppress("DEPRECATION")
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        info.lastUpdateTime = updatedAt
        shadowOf(context.packageManager).installPackage(info)
        coldStart()
        assertTrue(requested())
        at(-119)
        MosqueControlReceiver().onReceive(context, Intent(MosqueControlReceiver.DEADLINE))
        assertFalse(requested())
        assertNull(pending())
    }

    @Test fun theExistingPrayerCutoffEndsAnUnverifiedRestart() {
        Settings.Global.putInt(context.contentResolver, Settings.Global.BOOT_COUNT, 7)
        begin()
        confirm()
        coldStart()
        assertTrue(requested())
        assertEquals(SystemClock.elapsedRealtime() + 4_000, wakeAfterRestart().deadlineElapsed)
        endAlarm()
        assertFalse(requested())
        assertNull(pending())
    }

    @Test fun aRestartCannotKeepTemporaryArrivalSilence() {
        Settings.Global.putInt(context.contentResolver, Settings.Global.BOOT_COUNT, 7)
        begin()
        fix(-20)
        assertTrue(requested())
        coldStart()
        assertFalse(requested())
    }

    @Test fun aRestartCanRevalidateAnAlreadyActivePostPrayerContinuation() {
        Settings.Global.putInt(context.contentResolver, Settings.Global.BOOT_COUNT, 7)
        begin()
        confirm()
        endAlarm(3)
        coldStart()
        assertTrue(requested())
        assertTrue(wakeAfterRestart().highAccuracy)
        restartFix(5, 0.0005, 5f)
        assertTrue(requested())
        assertEquals(PresenceState.VISIT_CONFIRMED, plan()?.state)
        assertNotNull(AdaptiveMosqueMonitor.periods(context).continuationEnd)
    }

    @Test fun anActualRebootDoesNotCarryARecentConfirmedRule() {
        Settings.Global.putInt(context.contentResolver, Settings.Global.BOOT_COUNT, 7)
        begin()
        confirm()
        Settings.Global.putInt(context.contentResolver, Settings.Global.BOOT_COUNT, 8)
        coldStart()
        assertFalse(requested())
    }

    @Test fun aScheduledWindowAndStaleRequestCallbacksDoNotCreateAnInterruption() {
        begin()
        val generation = requireNotNull(plan()).generation
        AdaptiveMosqueMonitor.accepted(context, "other", generation)
        AdaptiveMosqueMonitor.accepted(context, token, generation + 1)
        coldStart()
        assertNull(pending())
        assertFalse(requested())
    }

    @Test fun restartingBeforeAnyConfirmedVisitDoesNotClaimSilenceFailed() {
        begin()
        accept()
        coldStart()
        assertFalse(requested())
        assertNull(pending())
    }

    @Test fun anExpiredContinuationDoesNotCreateANoticeAfterReboot() {
        begin()
        confirm()
        endAlarm(3)
        assertNotNull(AdaptiveMosqueMonitor.periods(context).continuationEnd)
        at(1_000)
        val boot = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0)
        Settings.Global.putInt(context.contentResolver, Settings.Global.BOOT_COUNT, boot + 1)
        coldStart()
        assertNull(pending())
        assertFalse(requested())
        assertNull(AdaptiveMosqueMonitor.periods(context).continuationEnd)
    }

    @Test fun aParkedMonitorAndAnIntentionalModeChangeLeaveNoIncident() {
        begin()
        accept()
        AdaptiveMosqueMonitor.setWakeCoverage(token, requireNotNull(plan()).endElapsed)
        val far = Location(LocationManager.GPS_PROVIDER).apply {
            latitude = 0.02
            longitude = 0.01
            accuracy = 5f
            elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
        }
        MosqueSilenceMonitor.onLocation(context, token, far, requireNotNull(plan()).generation)
        assertNull(plan())
        coldStart()
        assertNull(pending())

        begin()
        accept()
        assertTrue(MosqueSilenceSettings.saveMode(context, AutomaticSilenceMode.TIME_ONLY))
        MosqueSilenceMonitor.environmentChanged(context)
        coldStart()
        assertNull(pending())
    }

    @Test fun losingTheRegisteredWakeCirclesKeepsAnOngoingVisitAndItsFusedProvider() {
        begin()
        confirm()
        val before = requireNotNull(plan())
        context.getSharedPreferences("mosque_presence", Application.MODE_PRIVATE).edit()
            .putString("geofence_token", token).commit()
        AdaptiveMosqueMonitor.setWakeCoverage(token, before.endElapsed)

        MosqueObservationService.wakeCirclesLost(context, token)

        val after = requireNotNull(plan())
        assertEquals(before.token, after.token)
        assertEquals(before.generation, after.generation)
        assertEquals(before.state, after.state)
        assertTrue(requested())
        assertNull(pending())
    }

    @Test fun losingAProviderBeforeArrivalDoesNotReportSilenceFailed() {
        begin()
        AdaptiveMosqueMonitor.serviceGone(context, token)
        assertNull(pending())
        begin()
        accept()
        AdaptiveMosqueMonitor.serviceGone(context, token)
        assertNull(pending())
        coldStart()
        assertNull(pending())
    }

    @Test fun aNativeFixBeforeRequestAcceptanceStillIdentifiesARealObservation() {
        begin()
        val near = Location(LocationManager.GPS_PROVIDER).apply {
            latitude = 0.0005
            longitude = 0.0011
            accuracy = 5f
            elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
        }
        MosqueSilenceMonitor.onLocation(context, token, near, requireNotNull(plan()).generation)
        assertTrue(context.getSharedPreferences("mosque_presence", 0).contains("active_location_observation"))
        coldStart()
        assertNull(pending())
    }

    @Test fun aCleanPrayerWindowEndDoesNotWarnOnTheNextLaunch() {
        begin()
        accept()
        at(1)
        assertNull(plan())
        coldStart()
        assertNull(pending())
    }

    @Test fun aPreviouslyConfirmedDepartureIsNotReportedAsAnInterruptedVisit() {
        begin(secondsBeforeEnd = 100)
        for (at in listOf(-95L, -87L, -79L)) fix(at)
        assertTrue(requested())
        fix(-50, inside = false)
        fix(-39, inside = false)
        fix(-28, inside = false)
        assertFalse(requested())
        assertNotNull(plan()) // Still checking nearby locations in this prayer window.
        coldStart()
        assertNull(pending())
    }
}
