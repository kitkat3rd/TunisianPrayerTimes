package com.tunisianprayertimes

import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.tunisianprayertimes.platform.SharedAndroid
import com.tunisianprayertimes.silence.SilenceWindow
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class)
class ActivePrayerDatesTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val originalClock = SilenceScheduler.clock
    private val lastFast = LocalDate.of(2026, 3, 19)
    private val eid = lastFast.plusDays(1)
    private var now = Instant.parse("2026-03-19T11:00:00Z")
    private lateinit var dates: OfficialDateTestStore

    @Before fun setup() {
        SharedAndroid.init(context)
        dates = OfficialDateTestStore()
        PrefsManager.setEnabled(context, true)
        PrefsManager.setDelegationId(context, 615)
        shadowOf(context.getSystemService(NotificationManager::class.java)).setNotificationPolicyAccessGranted(true)
        SilenceScheduler.clock = { now }
    }

    @After fun restore() {
        SilenceScheduler.clock = originalClock
        dates.close()
    }

    private fun only(prayer: Prayer) {
        Prayer.entries.forEach { PrefsManager.setPrayerSilenceEnabled(context, it, it == prayer) }
    }

    private fun publish(fitr: LocalDate?) {
        dates.publish(RamadanOverrideChecker.RamadanOverride(1447, LocalDate.of(2026, 2, 19), fitr, null))
    }

    private fun alarm(action: String, w: SilenceWindow) {
        SilenceReceiver().onReceive(context, Intent("com.tunisianprayertimes.ACTION_$action")
            .putExtra(SilenceScheduler.EXTRA_PRAYER, w.prayer.name)
            .putExtra(SilenceScheduler.EXTRA_PRAYER_DAY, w.prayerDay.toEpochDay()))
    }

    private fun endAlarmIsArmed(w: SilenceWindow): Boolean =
        shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms.any {
            val intent = shadowOf(it.pendingIntent).savedIntent
            it.triggerAtMs == w.end.toEpochMilli() &&
                intent.action == "com.tunisianprayertimes.ACTION_UNSILENCE" &&
                SilenceScheduler.prayerDayOf(intent) == w.prayerDay &&
                intent.getStringExtra(SilenceScheduler.EXTRA_PRAYER) == w.prayer.name
        }

    @Test fun eidAnnouncementDuringIshaKeepsTheStartedNinetyMinuteWindow() {
        only(Prayer.ISHA)
        publish(null)
        val started = requireNotNull(SilenceScheduler.windowOf(context, Prayer.ISHA, lastFast))
        assertEquals(Duration.ofMinutes(90), Duration.between(started.start, started.end))
        now = started.start.plusSeconds(1)
        alarm("SILENCE", started)
        now = started.start.plusSeconds(50 * 60)
        publish(eid)
        SilenceScheduler.onOfficialDatesChanged(context)

        assertEquals(started.end, SilenceScheduler.windowOf(context, Prayer.ISHA, lastFast)?.end)
        assertTrue(PrefsManager.isAutoSilenceActive(context))
        assertTrue(endAlarmIsArmed(started))
        now = started.end
        alarm("UNSILENCE", started)
        assertFalse(PrefsManager.isAutoSilenceActive(context))
    }

    @Test fun lateWithdrawalDoesNotRestartAnOrdinaryIshaThatAlreadyFinished() {
        only(Prayer.ISHA)
        publish(eid)
        val started = requireNotNull(SilenceScheduler.windowOf(context, Prayer.ISHA, lastFast))
        assertTrue(Duration.between(started.start, started.end) < Duration.ofMinutes(90))
        now = started.start.plusSeconds(1)
        SilenceScheduler.onOfficialDatesChanged(context)
        now = started.end
        alarm("UNSILENCE", started)
        now = now.plusSeconds(60)
        publish(null)
        SilenceScheduler.onOfficialDatesChanged(context)
        assertFalse(PrefsManager.isAutoSilenceActive(context))
        assertEquals(started.end, SilenceScheduler.windowOf(context, Prayer.ISHA, lastFast)?.end)
    }

    @Test fun withdrawnEidKeepsItsActiveSilenceAndEndsAtTheArmedTime() {
        only(Prayer.AID_FITR)
        publish(eid)
        val started = requireNotNull(SilenceScheduler.windowOf(context, Prayer.AID_FITR, eid))
        now = started.start.plusSeconds(1)
        alarm("SILENCE", started)
        assertTrue(PrefsManager.isAutoSilenceActive(context))
        publish(null)
        SilenceScheduler.onOfficialDatesChanged(context)
        assertEquals(started, SilenceScheduler.windowOf(context, Prayer.AID_FITR, eid))
        assertTrue(endAlarmIsArmed(started))
        now = started.end
        alarm("UNSILENCE", started)
        assertFalse(PrefsManager.isAutoSilenceActive(context))
        assertNull(SilenceScheduler.windowOf(context, Prayer.AID_FITR, eid))
    }
}
