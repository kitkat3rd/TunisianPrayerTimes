package com.tunisianprayertimes.ui

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.tunisianprayertimes.ALL_WAKE_SCHEDULE_DAYS
import com.tunisianprayertimes.WakeScheduleDay
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26])
class WakeScheduleDayTextTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun allDaysSummaryUsesEveryDayText() {
        assertEquals(
            context.getString(com.tunisianprayertimes.R.string.wake_schedule_days_every_day),
            formatWakeScheduleDaysSummary(context, ALL_WAKE_SCHEDULE_DAYS),
        )
    }

    @Test
    fun selectedDaysSummaryUsesFullDayNames() {
        assertEquals(
            "الاثنين، الخميس",
            formatWakeScheduleDaysSummary(
                context = context,
                days = setOf(WakeScheduleDay.THURSDAY, WakeScheduleDay.MONDAY),
            ),
        )
    }
}
