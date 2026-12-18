package com.tunisianprayertimes

import com.tunisianprayertimes.RamadanOverrideChecker.RamadanOverride
import java.time.LocalDate
import java.time.chrono.HijrahDate
import java.util.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SignedIslamicDateRecordTest {
    private val signer = TestDateSigner()
    private val payload =
        """{"hijriYear":1447,"revision":2,"ramadanStart":"2026-02-19","eidFitrDate":"2026-03-20","eidAdhaDate":"2026-05-27"}"""

    private fun verify(envelope: String) = SignedIslamicDateRecord.verify(envelope, 1447, signer.publicKeyDer)

    @Test
    fun signatureCoversTheExactPayloadAndTheExpectedYear() {
        val envelope = signer.sign(payload)
        val record = assertNotNull(verify(envelope))
        assertEquals(2L, record.revision)
        assertEquals(1447, record.year)
        assertEquals(LocalDate.of(2026, 5, 27), record.dates.eidAdhaDate)
        assertEquals(payload, Base64.getDecoder().decode(record.payload).decodeToString())
        assertEquals(envelope, record.envelope)

        val different = Base64.getEncoder().encodeToString(payload.replace("2026-05-27", "2026-05-28").toByteArray())
        assertNull(verify(envelope.replace(record.payload, different)))
        assertNull(SignedIslamicDateRecord.verify(envelope, 1448, signer.publicKeyDer))
        assertNull(SignedIslamicDateRecord.verify(envelope, 1447, TestDateSigner().publicKeyDer))
    }

    @Test
    fun onlyCompleteStrictlyTypedRecordsCanWithdrawDates() {
        val withdrawn = assertNotNull(verify(signer.envelope(revision = 3)))
        assertNull(withdrawn.dates.eidAdhaDate)
        val invalid = listOf(
            payload.replace(",\"eidAdhaDate\":\"2026-05-27\"", ""),
            payload.replace("\"revision\":2", "\"revision\":0"),
            payload.replace("\"revision\":2", "\"revision\":2.0"),
            payload.replace("\"revision\":2", "\"revision\":\"2\""),
            payload.replace("\"revision\":2", "\"revision\":2,\"revision\":3"),
            payload.replace("\"revision\":2", "\"revision\":2,\"\\u0072evision\":3"),
            payload.replace("\"revision\":2", "\"revision\":2,\"comment\":null"),
            payload.replace("\"2026-02-19\"", "false"),
            payload.replace("2026-02-19", "2026-02-30"),
            payload + "{}",
        )
        for (malformed in invalid) assertNull(verify(signer.sign(malformed)), malformed)
        assertNull(verify(signer.signBytes(byteArrayOf(0xc3.toByte(), 0x28))))
    }

    @Test
    fun theEnvelopeIsStrictAndBoundedBeforePersistingIt() {
        val envelope = signer.sign(payload)
        val invalid = listOf(
            envelope.replaceFirst("{", "{\"payload\":\"AA==\","),
            envelope.replace("\"signature\":\"", "\"signature\":\"#"),
            envelope.replaceFirst("{", "{\"key\":\"other\","),
            envelope.replaceFirst("{", "{,"),
            envelope + "\n{}",
            " ".repeat(SignedIslamicDateRecord.MAX_ENVELOPE_BYTES) + envelope,
        )
        for (malformed in invalid) assertNull(verify(malformed))
    }

    @Test
    fun onlyPlausibleDatesAndConsistentMonthLengthsCanBePublished() {
        assertNull(verify(signer.sign(payload.replace("2026-03-20", "2026-03-19")))) // 28 days
        assertNull(verify(signer.sign(payload.replace("2026-03-20", "2026-03-22")))) // 31 days
        assertNotNull(verify(signer.envelope(ramadan = "2026-02-19", fitr = "2026-03-21"))) // 30 days
        assertNotNull(verify(signer.envelope(ramadan = "2026-02-21"))) // baseline + 3
        assertNull(verify(signer.envelope(ramadan = "2026-02-22"))) // baseline + 4
        assertNull(verify(signer.sign(payload.replace("1447", "2999"))))
    }

    @Test
    fun spacingAcrossYearsCountsDhulHijjaFromItsFirstDay() {
        val start = LocalDate.from(HijrahDate.of(1447, 12, 1))
        val adha = RamadanOverride(1447, null, null, start.plusDays(9))
        // Nine lunar months separate 1 Dhul Hijja and the following 1 Ramadan.
        val latest = RamadanOverride(1448, start.plusDays(9 * 30L), null, null)
        assertTrue(SignedIslamicDateRecord.compatible(listOf(latest, adha)))
        assertFalse(SignedIslamicDateRecord.compatible(listOf(adha, latest.copy(ramadanStart = latest.ramadanStart!!.plusDays(1)))))
    }

    @Test
    fun revisionUsesTheSamePositive32BitRangeAsThePublisher() {
        val highest = Int.MAX_VALUE.toLong()
        assertEquals(highest, assertNotNull(verify(signer.envelope(revision = highest))).revision)
        assertNull(verify(signer.envelope(revision = highest + 1)))
        val overflow = payload.replace("\"revision\":2", "\"revision\":2147483648")
        assertNull(SignedIslamicDateRecord.parseBundled(overflow))
    }

    @Test
    fun packageAssetsSupportVersionedAndOlderDateFiles() {
        val old = """{"hijriYear":1447,"ramadanStart":"2026-02-19","lastUpdated":"2026-02-17T19:00:00Z","ramadanStartUpdated":null}"""
        val (revision, dates) = assertNotNull(SignedIslamicDateRecord.parseBundled(old))
        assertEquals(0L, revision)
        assertEquals("2026-02-17T19:00:00Z", dates.lastUpdated)
        assertNull(dates.ramadanStartUpdated)
        assertNull(dates.eidFitrDate)
        assertEquals(2L, assertNotNull(SignedIslamicDateRecord.parseBundled(payload)).first)
        assertNull(SignedIslamicDateRecord.parseBundled(old.replace("1447", "\"1447\"")))
        assertNull(SignedIslamicDateRecord.parseBundled(old.replace("2026-02-19", "oops")))
        assertNull(SignedIslamicDateRecord.parseBundled(payload.replace("\"revision\":2", "\"revision\":null")))
    }
}
