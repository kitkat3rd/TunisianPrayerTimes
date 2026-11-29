package com.tunisianprayertimes.mosque

import android.app.Application
import com.tunisianprayertimes.OfficialDateTestStore
import com.tunisianprayertimes.Prayer
import com.tunisianprayertimes.RamadanOverrideChecker
import com.tunisianprayertimes.SilenceScheduler
import java.time.LocalDate
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class, shadows = [AvailablePlayServices::class],
    instrumentedPackages = ["com.google.android.gms.common"])
class MosqueEidCorrectionTest : MosqueGraceFixture() {
    private lateinit var dates: OfficialDateTestStore

    @Before fun beginEidObservation() {
        dates = OfficialDateTestStore()
        dates.publish1447()
        window = requireNotNull(SilenceScheduler.windowOf(context, Prayer.AID_FITR, LocalDate.of(2026, 3, 20)))
        wall = window.end.minusSeconds(20)
        SilenceScheduler.clock = { wall }
        token = requireNotNull(AdaptiveMosqueMonitor.reconcile(context, canStart = true)).token
    }

    @After fun restoreDates() = dates.close()

    private fun withdrawEid() {
        dates.publish(RamadanOverrideChecker.RamadanOverride(1447, LocalDate.of(2026, 2, 19), null, null))
        SilenceScheduler.onOfficialDatesChanged(context)
    }

    @Test fun withdrawalKeepsAnAlreadySilencedVisitThroughItsOriginalCutoff() {
        confirm()
        withdrawEid()
        assertTrue(requested())
        assertEquals(window, SilenceScheduler.windowOf(context, Prayer.AID_FITR, window.prayerDay))
        endAlarm()
        assertTrue(requested())
        assertNotNull(AdaptiveMosqueMonitor.periods(context).continuationEnd)
    }

    @Test fun observingWithoutAnActiveSilenceCannotKeepAWithdrawnEid() {
        assertFalse(requested())
        withdrawEid()
        assertNull(SilenceScheduler.windowOf(context, Prayer.AID_FITR, window.prayerDay))
        assertFalse(requested())
    }
}
