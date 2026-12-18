package com.tunisianprayertimes

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PrefsManagerTest {

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        // Clear prefs before each test
        context.getSharedPreferences("prayer_silence_prefs", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @Test
    fun getConfig_returnsModifiedValues() {
        PrefsManager.setSilenceMode(context, Prayer.ASR, SilenceMode.FIXED_TIME)
        PrefsManager.setAfterMinutes(context, Prayer.ASR, 45)
        PrefsManager.setFixedTime(context, Prayer.ASR, 16, 15)

        val config = PrefsManager.getConfig(context, Prayer.ASR)
        assertEquals(SilenceMode.FIXED_TIME, config.mode)
        assertEquals(45, config.afterMinutes)
        assertEquals(16, config.fixedHour)
        assertEquals(15, config.fixedMinute)
    }

    @Test
    fun invalidSilenceMode_fallsToDuration() {
        // Write an invalid mode string directly
        context.getSharedPreferences("prayer_silence_prefs", Context.MODE_PRIVATE)
            .edit().putString("mode_FAJR", "INVALID_MODE").commit()
        assertEquals(SilenceMode.DURATION, PrefsManager.getSilenceMode(context, Prayer.FAJR))
    }

    @Test
    fun invalidDelayMode_fallsToMinutes() {
        context.getSharedPreferences("prayer_silence_prefs", Context.MODE_PRIVATE)
            .edit().putString("delay_mode_FAJR", "GARBAGE_VALUE").commit()
        assertEquals(DelayMode.MINUTES, PrefsManager.getDelayMode(context, Prayer.FAJR))
    }

    @Test
    fun getConfig_includesAllDelayFields() {
        PrefsManager.setDelayMode(context, Prayer.MAGHRIB, DelayMode.FIXED_TIME)
        PrefsManager.setDelayFixedTime(context, Prayer.MAGHRIB, 18, 45)
        PrefsManager.setDelayMinutes(context, Prayer.MAGHRIB, 7)

        val config = PrefsManager.getConfig(context, Prayer.MAGHRIB)
        assertEquals(DelayMode.FIXED_TIME, config.delayMode)
        assertEquals(18, config.delayFixedHour)
        assertEquals(45, config.delayFixedMinute)
        assertEquals(7, config.delayMinutes)
    }

    @Test
    fun getConfig_allFivePrayers_returnIndependentConfigs() {
        // Set each prayer to a distinct config
        PrefsManager.setAfterMinutes(context, Prayer.FAJR, 10)
        PrefsManager.setAfterMinutes(context, Prayer.DHUHR, 20)
        PrefsManager.setAfterMinutes(context, Prayer.ASR, 30)
        PrefsManager.setAfterMinutes(context, Prayer.MAGHRIB, 40)
        PrefsManager.setAfterMinutes(context, Prayer.ISHA, 50)

        assertEquals(10, PrefsManager.getConfig(context, Prayer.FAJR).afterMinutes)
        assertEquals(20, PrefsManager.getConfig(context, Prayer.DHUHR).afterMinutes)
        assertEquals(30, PrefsManager.getConfig(context, Prayer.ASR).afterMinutes)
        assertEquals(40, PrefsManager.getConfig(context, Prayer.MAGHRIB).afterMinutes)
        assertEquals(50, PrefsManager.getConfig(context, Prayer.ISHA).afterMinutes)
    }

    @Test
    fun migratedUneditedIshaUsesTheNightDefaultWithoutWritingItIntoSettings() {
        val settings = context.getSharedPreferences("prayer_silence_prefs", Context.MODE_PRIVATE)
        settings.edit().putInt("after_ISHA", 90)
            .putInt("ramadan_isha_override_hijri_year", 1447)
            .putInt("ramadan_isha_saved_after_minutes", Int.MIN_VALUE)
            .putInt("ramadan_isha_saved_end_offset", Int.MIN_VALUE)
            .commit()
        PrefsManager.migrateRamadanIshaSettings(context)
        val ramadan = LocalDate.of(2026, 3, 1)
        assertEquals(90, PrefsManager.getEffectiveConfig(context, Prayer.ISHA, prayerDay = ramadan).afterMinutes)
        assertEquals(30, PrefsManager.getEffectiveConfig(context, Prayer.ISHA, prayerDay = ramadan.plusMonths(1)).afterMinutes)
        assertFalse(settings.contains("after_ISHA"))
        assertFalse(settings.contains("ramadan_isha_override_hijri_year"))
        assertFalse(settings.contains("ramadan_isha_saved_after_minutes"))
        assertFalse(settings.contains("ramadan_isha_saved_end_offset"))

        // Moving only the start in the editor cannot make the seasonal 90 minutes permanent.
        val shown = PrefsManager.getEffectiveConfig(context, Prayer.ISHA, prayerDay = ramadan)
        PrefsManager.setConfig(context, Prayer.ISHA, shown.copy(delayMinutes = 7), end = PrefsManager.EndpointSave.KEEP)
        assertEquals(7, PrefsManager.getDelayMinutes(context, Prayer.ISHA))
        assertFalse(settings.contains("after_ISHA"))

        PrefsManager.setAfterMinutes(context, Prayer.ISHA, 20)
        PrefsManager.migrateRamadanIshaSettings(context)
        assertEquals(20, PrefsManager.getEffectiveConfig(context, Prayer.ISHA, prayerDay = ramadan).afterMinutes)
    }

    @Test
    fun migrationPreservesAnEndEditedAfterTheBackupOrWithoutABackup() {
        val settings = context.getSharedPreferences("prayer_silence_prefs", Context.MODE_PRIVATE)
        settings.edit().putInt("ramadan_isha_override_hijri_year", 1447)
            .putInt("ramadan_isha_saved_after_minutes", 50)
            .putInt("after_ISHA", 25)
            .commit()
        PrefsManager.migrateRamadanIshaSettings(context)
        assertEquals(25, PrefsManager.getAfterMinutes(context, Prayer.ISHA))
        assertFalse(settings.contains("ramadan_isha_saved_after_minutes"))

        // Older versions discarded the backup after some edits. An explicit 90 cannot be distinguished.
        settings.edit().putInt("ramadan_isha_override_hijri_year", 1447).putInt("after_ISHA", 90).commit()
        PrefsManager.migrateRamadanIshaSettings(context)
        assertEquals(90, PrefsManager.getConfig(context, Prayer.ISHA).afterMinutes)
    }

    @Test
    fun settingsSurviveDelegationChange() {
        // Set delay and duration settings
        PrefsManager.setDelayMinutes(context, Prayer.FAJR, 10)
        PrefsManager.setDelayMode(context, Prayer.FAJR, DelayMode.FIXED_TIME)
        PrefsManager.setDelayFixedTime(context, Prayer.FAJR, 5, 15)
        PrefsManager.setAfterMinutes(context, Prayer.FAJR, 45)
        PrefsManager.setSilenceMode(context, Prayer.FAJR, SilenceMode.FIXED_TIME)
        PrefsManager.setFixedTime(context, Prayer.FAJR, 6, 30)

        // Change delegation
        PrefsManager.setDelegationId(context, 400)

        // All settings should survive
        assertEquals(10, PrefsManager.getDelayMinutes(context, Prayer.FAJR))
        assertEquals(DelayMode.FIXED_TIME, PrefsManager.getDelayMode(context, Prayer.FAJR))
        assertEquals(5, PrefsManager.getDelayFixedHour(context, Prayer.FAJR))
        assertEquals(15, PrefsManager.getDelayFixedMinute(context, Prayer.FAJR))
        assertEquals(45, PrefsManager.getAfterMinutes(context, Prayer.FAJR))
        assertEquals(SilenceMode.FIXED_TIME, PrefsManager.getSilenceMode(context, Prayer.FAJR))
        assertEquals(6, PrefsManager.getFixedTimeHour(context, Prayer.FAJR))
        assertEquals(30, PrefsManager.getFixedTimeMinute(context, Prayer.FAJR))
    }

    @Test
    fun qiblaMethod_unknownStoredValue_fallsBackToGreatCircle() {
        context.getSharedPreferences("prayer_silence_prefs", Context.MODE_PRIVATE)
            .edit().putString("qibla_method", "Loxodrome").commit()
        assertEquals(QiblaMethod.GreatCircle, PrefsManager.getQiblaMethod(context))
    }

    @Test
    fun jomoaaConfig_isIndependentFromDhuhr() {
        PrefsManager.setAfterMinutes(context, Prayer.JOMOAA, 90)
        PrefsManager.setAfterMinutes(context, Prayer.DHUHR, 45)
        assertEquals(90, PrefsManager.getAfterMinutes(context, Prayer.JOMOAA))
        assertEquals(45, PrefsManager.getAfterMinutes(context, Prayer.DHUHR))
    }
}
