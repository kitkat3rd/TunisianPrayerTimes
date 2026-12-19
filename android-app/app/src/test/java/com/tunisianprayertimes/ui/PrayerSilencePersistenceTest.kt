package com.tunisianprayertimes.ui

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.tunisianprayertimes.Prayer
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.SilenceMode
import com.tunisianprayertimes.silence.SilenceEnd
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26])
class PrayerSilencePersistenceTest {
    private val isha = Prayer.ISHA
    private val ramadan = LocalDate.of(2026, 3, 1)
    private val outsideRamadan = LocalDate.of(2026, 4, 1)
    private val tunis = ZoneId.of("Africa/Tunis")
    private val anchor = PrayerTimelineAnchor(
        isha, ramadan, ramadan.atTime(20, 0).atZone(tunis).toInstant(), tunis,
        inm = true, displayZone = tunis,
    )
    private lateinit var context: Context

    @Before
    fun resetPreferences() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("prayer_silence_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    }

    private fun config(day: LocalDate = ramadan) = PrefsManager.getEffectiveConfig(context, isha, prayerDay = day)

    @Test
    fun startOnlyEditAndUndoKeepTheSeasonalEndUnset() {
        val before = SavedPrayerSilence.capture(context, isha)
        val displayed = config()
        assertEquals(90, displayed.afterMinutes)
        persistPrayerSilenceConfig(context, isha, displayed.copy(delayMinutes = 7), anchor)
        assertEquals(7, config().delayMinutes)
        assertEquals(SilenceEnd.Unset, PrefsManager.getSilenceRule(context, isha).end)
        assertEquals(30, config(outsideRamadan).afterMinutes)

        before.restore(context, isha)
        assertEquals(before, SavedPrayerSilence.capture(context, isha))
        assertEquals(0, config().delayMinutes)
        assertEquals(90, config().afterMinutes)
        assertEquals(30, config(outsideRamadan).afterMinutes)
    }

    @Test
    fun draggingOnlyTheStartAlsoKeepsTheDefaultDuration() {
        val displayed = config()
        val window = resolvePrayerTimelineWindow(anchor, displayed)
        val changed = requireNotNull(prayerTimelineConfigForWindow(
            anchor, displayed, window.copy(startMinutes = window.startMinutes + 5), keepNightDuration = true,
        ))
        persistPrayerSilenceConfig(context, isha, changed, anchor)
        assertEquals(5, config().delayMinutes)
        assertEquals(SilenceEnd.Unset, PrefsManager.getSilenceRule(context, isha).end)
        assertEquals(90, config().afterMinutes)
        assertEquals(30, config(outsideRamadan).afterMinutes)
    }

    @Test
    fun undoRestoresTheUnsetEndEvenWhenTheEditCreatesAnExplicitOrdinaryDuration() {
        val before = SavedPrayerSilence.capture(context, isha)
        persistPrayerSilenceConfig(context, isha, config().copy(afterMinutes = 30), anchor)
        assertEquals(SilenceEnd.FromStart(30), PrefsManager.getSilenceRule(context, isha).end)
        assertEquals(30, config().afterMinutes)
        before.restore(context, isha)
        assertEquals(SilenceEnd.Unset, PrefsManager.getSilenceRule(context, isha).end)
        assertEquals(90, config().afterMinutes)
    }

    @Test
    fun usingTheDefaultEndKeepsTheStartAndEnableSwitchAndAllowsUndo() {
        val original = config().copy(delayMinutes = 7, mode = SilenceMode.FIXED_TIME, fixedHour = 20, fixedMinute = 55)
        persistPrayerSilenceConfig(context, isha, original, anchor)
        PrefsManager.setPrayerSilenceEnabled(context, isha, false)
        val fixed = SavedPrayerSilence.capture(context, isha)

        PrefsManager.useDefaultIshaEnd(context)
        assertEquals(SilenceEnd.Unset, PrefsManager.getSilenceRule(context, isha).end)
        assertEquals(7, config().delayMinutes)
        assertEquals(90, config().afterMinutes)
        assertEquals(30, config(outsideRamadan).afterMinutes)
        assertEquals(false, PrefsManager.isPrayerSilenceEnabled(context, isha))

        fixed.restore(context, isha)
        assertEquals(fixed, SavedPrayerSilence.capture(context, isha))
        assertEquals(SilenceEnd.Clock(LocalTime.of(20, 55), 55), PrefsManager.getSilenceRule(context, isha).end)
        assertEquals(7, config().delayMinutes)
        assertEquals(false, PrefsManager.isPrayerSilenceEnabled(context, isha))
    }

    @Test
    fun undoPreservesExplicitDurationAndTheSavedOffsetOfAFixedEnd() {
        PrefsManager.setAfterMinutes(context, isha, 40)
        val duration = SavedPrayerSilence.capture(context, isha)
        val fixed = config().copy(mode = SilenceMode.FIXED_TIME, fixedHour = 20, fixedMinute = 55)
        persistPrayerSilenceConfig(context, isha, fixed, anchor)
        assertEquals(SilenceEnd.Clock(LocalTime.of(20, 55), 55), PrefsManager.getSilenceRule(context, isha).end)
        val clock = SavedPrayerSilence.capture(context, isha)

        duration.restore(context, isha)
        assertEquals(SilenceEnd.FromStart(40), PrefsManager.getSilenceRule(context, isha).end)
        assertEquals(40, config().afterMinutes)
        clock.restore(context, isha)
        assertEquals(SilenceEnd.Clock(LocalTime.of(20, 55), 55), PrefsManager.getSilenceRule(context, isha).end)
    }
}
