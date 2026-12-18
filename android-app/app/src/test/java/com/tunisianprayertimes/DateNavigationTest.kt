package com.tunisianprayertimes

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

/**
 * Which months the bundled CSV data covers, as the delegation list asks it (GouvernoratRepository).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26])
class DateNavigationTest {

    private lateinit var context: Context
    private val delegationId = 615 // Tunis

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun hasPrayerData_currentMonth_returnsTrue() {
        val now = Calendar.getInstance()
        assertTrue(
            PrayerTimesRepository.hasPrayerData(
                context, delegationId,
                now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1
            )
        )
    }

    @Test
    fun hasPrayerData_farFuture_returnsFalse() {
        assertFalse(
            PrayerTimesRepository.hasPrayerData(
                context, delegationId, PrayerTimesRepository.SUPPORTED_YEARS.last + 1, 1
            )
        )
    }

    @Test
    fun hasPrayerData_invalidDelegation_returnsFalse() {
        val now = Calendar.getInstance()
        assertFalse(
            PrayerTimesRepository.hasPrayerData(
                context, 999999,
                now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1
            )
        )
    }
}
