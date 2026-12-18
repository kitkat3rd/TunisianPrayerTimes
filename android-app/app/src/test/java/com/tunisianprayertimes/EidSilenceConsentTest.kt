package com.tunisianprayertimes

import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.tunisianprayertimes.mosque.MosqueSilenceSettings
import com.tunisianprayertimes.mosque.presence.AutomaticSilenceMode
import com.tunisianprayertimes.place.PrayerPlace
import com.tunisianprayertimes.place.ZoneSource
import com.tunisianprayertimes.platform.SharedAndroid
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class)
class EidSilenceConsentTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val tunis = PrayerPlace.Inm(615)
    private val fitr = LocalDate.of(2026, 3, 20)
    private val alternative = fitr.plusDays(1)
    private val originalClock = SilenceScheduler.clock
    private val start = "com.tunisianprayertimes.ACTION_SILENCE"
    private val end = "com.tunisianprayertimes.ACTION_UNSILENCE"
    private lateinit var store: OfficialDateTestStore

    @Before fun setUp() {
        SharedAndroid.init(context)
        store = OfficialDateTestStore()
        PrefsManager.markFirstLaunchDone(context)
        PrefsManager.setDelegationId(context, 615)
        PrefsManager.setEnabled(context, true)
        PrefsManager.setPrayerSilenceEnabled(context, Prayer.AID_FITR, true)
        shadowOf(context.getSystemService(NotificationManager::class.java)).setNotificationPolicyAccessGranted(true)
        SilenceScheduler.clock = { fitr.atStartOfDay(tunis.zone).toInstant() }
        MosqueSilenceSettings.saveMode(context, AutomaticSilenceMode.TIME_ONLY)
        publishFitr(null)
    }

    @After fun cleanUp() {
        SilenceScheduler.clock = originalClock
        store.close()
    }

    private fun publishFitr(date: LocalDate?) {
        store.publish(RamadanOverrideChecker.RamadanOverride(1447, LocalDate.of(2026, 2, 19), date, null))
    }

    private fun actions(day: LocalDate): Set<String> =
        shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms.mapNotNull { alarm ->
            val intent = shadowOf(alarm.pendingIntent).savedIntent
            intent.action?.takeIf {
                intent.getStringExtra(SilenceScheduler.EXTRA_PRAYER) == Prayer.AID_FITR.name &&
                    SilenceScheduler.prayerDayOf(intent) == day
            }
        }.toSet()

    private fun refresh() = runBlocking { OfficialDateRefreshWorker.reconcileAlarms(context) }

    @Test fun sameDateAnnouncementCorrectionAndWithdrawalRearmActualAlarms() {
        MosqueSilenceSettings.saveMode(context, AutomaticSilenceMode.TIME_AND_MOSQUE, backgroundUseExplained = true)
        refresh()
        assertTrue(actions(fitr).isEmpty())
        assertTrue(actions(alternative).isEmpty())

        val expected = setOf(start, end, SilenceScheduler.ACTION_MOSQUE_OBSERVE)
        publishFitr(fitr)
        refresh()
        assertTrue("Confirmed day needs both silence alarms and mosque observation", actions(fitr).containsAll(expected))
        assertTrue(actions(alternative).isEmpty())

        publishFitr(alternative)
        refresh()
        assertTrue("Previous future alarms must be cancelled", actions(fitr).isEmpty())
        assertTrue(actions(alternative).containsAll(expected))
        SilenceScheduler.scheduleAll(context)
        assertTrue("A normal startup repair must keep the correction", actions(alternative).containsAll(expected))
        assertTrue(actions(fitr).isEmpty())

        publishFitr(null)
        refresh()
        assertTrue(actions(fitr).isEmpty())
        assertTrue(actions(alternative).isEmpty())
    }

    @Test fun offlineChoiceAppliesToOneDayKeepsUserTimeAndCanBeRevoked() = runBlocking {
        PrefsManager.setAidFitrTime(context, 7, 15)
        for (date in listOf(fitr, alternative)) {
            assertEquals(DateSource.ESTIMATE, EidSilenceWindows.dateSource(Prayer.AID_FITR, date))
            val day = PrayerTimesRepository.prayerDay(context, date, tunis)
            val planning = EidSilenceWindows.eidPrayers(context, tunis, date, day)
            assertEquals(listOf(Prayer.AID_FITR to date.atTime(7, 15).atZone(tunis.zone).toInstant()), planning)
            assertTrue(EidSilenceWindows.authorizedPrayers(context, tunis, date, day).isEmpty())
        }

        EidSilenceWindows.setChosen(context, Prayer.AID_FITR, fitr, true)
        assertTrue(actions(fitr).containsAll(setOf(start, end)))
        assertTrue(actions(alternative).isEmpty())

        EidSilenceWindows.setChosen(context, Prayer.AID_FITR, alternative, true)
        assertTrue(actions(fitr).isEmpty())
        assertFalse(EidSilenceWindows.isChosen(context, Prayer.AID_FITR, fitr))
        assertTrue(EidSilenceWindows.isChosen(context, Prayer.AID_FITR, alternative))
        assertFalse(EidSilenceWindows.isChosen(context, Prayer.AID_ADHA, alternative))
        assertTrue(actions(alternative).containsAll(setOf(start, end)))
        val chosenStart = SilenceScheduler.windowOf(context, Prayer.AID_FITR, alternative)?.adhan
        assertEquals(alternative.atTime(7, 15).atZone(tunis.zone).toInstant(), chosenStart)

        PrefsManager.setPrayerSilenceEnabled(context, Prayer.AID_FITR, false)
        SilenceScheduler.onOfficialDatesChanged(context)
        assertTrue(actions(alternative).isEmpty())
        PrefsManager.setPrayerSilenceEnabled(context, Prayer.AID_FITR, true)
        SilenceScheduler.onOfficialDatesChanged(context)
        assertTrue(actions(alternative).contains(start))

        EidSilenceWindows.setChosen(context, Prayer.AID_FITR, alternative, false)
        assertTrue(actions(alternative).isEmpty())
    }

    @Test fun onlyTheExplicitChoiceReturnsAfterAConflictingAnnouncementIsWithdrawn() = runBlocking {
        EidSilenceWindows.setChosen(context, Prayer.AID_FITR, alternative, true)
        publishFitr(fitr)
        refresh()
        assertEquals(DateSource.OFFICIAL, EidSilenceWindows.dateSource(Prayer.AID_FITR, fitr))
        assertNull(EidSilenceWindows.dateSource(Prayer.AID_FITR, alternative))
        assertTrue(actions(fitr).contains(start))
        assertTrue(actions(alternative).isEmpty())

        publishFitr(null)
        refresh()
        assertTrue(actions(fitr).isEmpty())
        assertTrue(actions(alternative).contains(start))
        val paris = PrayerPlace.Coordinates(4886000, 235000, null, "Europe/Paris", ZoneSource.CATALOGUE, "FR")
        val day = PrayerTimesRepository.prayerDay(context, alternative, paris)
        assertNotNull(day)
        assertTrue(EidSilenceWindows.authorizedPrayers(context, paris, alternative, day).isEmpty())
    }
}
