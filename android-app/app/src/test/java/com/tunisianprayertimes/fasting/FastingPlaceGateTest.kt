package com.tunisianprayertimes.fasting

import com.tunisianprayertimes.pendingIntent
import android.app.AlarmManager
import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.tunisianprayertimes.FastingDays
import com.tunisianprayertimes.FastingOccasion
import com.tunisianprayertimes.FastingVerdict
import com.tunisianprayertimes.FirstRunPlaceChoice
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.RamadanOverrideChecker
import com.tunisianprayertimes.TunisianHijriCalendar
import com.tunisianprayertimes.place.PrayerPlace
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class)
class FastingPlaceGateTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val now = Instant.parse("2026-11-24T09:00:00Z")

    @Before fun browseSuggestedTunis() {
        PrefsManager.initializeFirstRun(context)
        PrefsManager.completeFirstRun(context, FirstRunPlaceChoice.Browse(PrayerPlace.Inm(615), null))
    }

    @Test fun enablingAndSuhoorNotificationActionsRequireAConfirmedPlace() {
        context.getSharedPreferences("fasting_reminder", Context.MODE_PRIVATE).edit().putBoolean("enabled", false).commit()
        assertFalse(FastingReminder.setEnabled(context, true))
        assertFalse(FastingReminder.isEnabled(context))
        val eve = FastingReminder.Eve(
            fastDay = LocalDate.parse("2026-11-25"), remindAt = now,
            fajr = now.plusSeconds(12 * 3600L), verdict = FastingVerdict(null), paused = false,
        )
        assertFalse(FastingReminder.setSuhoor(context, eve, now))
        assertFalse(context.getSharedPreferences("fasting_reminder", Context.MODE_PRIVATE).contains("suhoor_fast_day"))
    }

    @Test fun restoredReminderIsHeldUntilTheSuggestionIsConfirmed() {
        context.getSharedPreferences("fasting_reminder", Context.MODE_PRIVATE).edit().putBoolean("enabled", true).apply()
        val alarms = shadowOf(context.getSystemService(AlarmManager::class.java))
        fun hasReminder() = alarms.scheduledAlarms.any { shadowOf(it.pendingIntent).savedIntent.data?.scheme == "fasting" }

        FastingReminder.refresh(context, now)
        assertTrue(FastingReminder.isEnabled(context))
        assertFalse(hasReminder())
        PrefsManager.setPlaceProvisional(context, false)
        FastingReminder.refresh(context, now)
        assertTrue(hasReminder())
    }

    @Test fun onlyHijriBasedFastNamesCarryAnEstimateInTheCardTitle() {
        val estimate = TunisianHijriCalendar()
        val eid = estimate.month(1448, 10).start
        val day = eid.plusDays(2)
        val confirmed = TunisianHijriCalendar(mapOf(1448 to RamadanOverrideChecker.RamadanOverride(1448, null, eid, null)))
        fun title(calendar: TunisianHijriCalendar, abroad: Boolean, occasion: FastingOccasion?): String {
            val verdict = FastingDays.verdict(day, abroad, calendar)
            assertTrue(verdict.allowed)
            val eve = FastingReminder.Eve(day, null, null, verdict, paused = false, occasion = occasion, hijriDay = 3)
            return FastingReminder.title(context, eve, now)
        }
        assertTrue(title(estimate, false, FastingOccasion.SHAWWAL).contains("تقديري"))
        assertFalse(title(confirmed, false, FastingOccasion.SHAWWAL).contains("تقديري"))
        assertTrue(title(confirmed, true, FastingOccasion.SHAWWAL).contains("تقديري"))
        assertFalse(title(estimate, false, null).contains("تقديري"))
    }
}
