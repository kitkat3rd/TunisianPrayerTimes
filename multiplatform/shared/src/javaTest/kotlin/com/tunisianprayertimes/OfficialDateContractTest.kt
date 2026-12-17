package com.tunisianprayertimes

import java.time.LocalDate
import java.util.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Reads the very same signed files as the publisher's offline contract test. */
class OfficialDateContractTest {
    private fun fixture(name: String): String =
        checkNotNull(javaClass.getResourceAsStream("/islamic-calendar/$name")).bufferedReader(Charsets.UTF_8).use { it.readText() }

    private val testKey = Base64.getDecoder().decode(fixture("test-verification-key.pem")
        .lineSequence().filterNot { it.startsWith("-----") }.joinToString(""))

    private fun verify(envelope: String, year: Int) = SignedIslamicDateRecord.verify(envelope, year, testKey)

    @Test
    fun publishedAnnouncementCorrectionAndWithdrawalReachCalendarConsumersAcrossRestarts() {
        val environment = OfficialDateTestEnvironment(verifyEnvelope = ::verify)
        try {
            val announced = assertNotNull(verify(fixture("signed-1447.json"), 1447))
            val corrected = assertNotNull(verify(fixture("signed-1447-correction.json"), 1447))
            val withdrawn = assertNotNull(verify(fixture("signed-1447-withdrawal.json"), 1447))
            val earlyEid = LocalDate.of(2026, 5, 27)
            val lateEid = earlyEid.plusDays(1)
            assertTrue(OfficialIslamicDates.calendar().month(1447, 12).isEstimated)
            assertEquals(earlyEid, RamadanOverrideChecker.getEidAdhaDate(1447))
            assertTrue(OfficialIslamicDates.store.record(announced))
            // The same Gregorian day has gained confirmation.
            assertEquals(HijriCalendarDate(1447, 12, 10, false), OfficialIslamicDates.calendar().date(earlyEid))
            assertTrue(OfficialIslamicDates.store.record(corrected))
            assertEquals(lateEid, RamadanOverrideChecker.getEidAdhaDate(1447))
            assertTrue(IslamicDays.of(earlyEid).isArafah)
            assertTrue(IslamicDays.of(lateEid).isEidAdha)
            environment.restart()
            OfficialIslamicDates.loadCachedDates()
            assertEquals(lateEid, RamadanOverrideChecker.getEidAdhaDate(1447))
            assertTrue(OfficialIslamicDates.store.record(withdrawn))
            environment.restart()
            OfficialIslamicDates.loadCachedDates()
            assertFalse(OfficialIslamicDates.store.record(announced))
            val record = assertNotNull(OfficialIslamicDates.cachedForYear(1447))
            assertNull(record.eidAdhaDate)
            assertTrue(OfficialIslamicDates.calendar().month(1447, 12).isEstimated)
            assertEquals(LocalDate.of(2026, 2, 19), record.ramadanStart)
            assertEquals(LocalDate.of(2026, 3, 20), record.eidFitrDate)
            assertEquals(HijriCalendarDate(1447, 9, 29, false), OfficialIslamicDates.calendar().date(record.eidFitrDate!!.minusDays(1)))
            assertTrue(RamadanOverrideChecker.isEidFitr(record.eidFitrDate!!))
        } finally {
            environment.close()
        }
    }
}
