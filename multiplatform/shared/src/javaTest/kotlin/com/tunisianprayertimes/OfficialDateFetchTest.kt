package com.tunisianprayertimes

import java.io.ByteArrayInputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.time.LocalDate
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Exercises the real v2 request and signature parser using an offline HTTP transport. */
class OfficialDateFetchTest {
    private val signer = TestDateSigner()
    private val previousTransport = RamadanOverrideChecker.openConnection
    private val requests = mutableListOf<FakeConnection>()
    private var response: (URL) -> FakeConnection = { error("Unexpected request: $it") }

    @BeforeTest fun setup() {
        RamadanOverrideChecker.openConnection = { url -> response(url).also { requests += it } }
    }

    @AfterTest fun cleanup() {
        RamadanOverrideChecker.openConnection = previousTransport
    }

    private fun fetch(year: Int = 1447) = RamadanOverrideChecker.fetchVerifiedYear(year, signer.publicKeyDer)

    @Test
    fun onlyTheVersionedEndpointIsRequestedAndItsSignedRecordDrivesTheCalendar() {
        val envelope = signer.envelope(ramadan = "2026-02-19", fitr = "2026-03-20", adha = "2026-05-27")
        response = { FakeConnection(it, payload = envelope) }
        val environment = OfficialDateTestEnvironment(
            verifyEnvelope = { raw, year -> SignedIslamicDateRecord.verify(raw, year, signer.publicKeyDer) },
            fetchYear = ::fetch,
        )
        try {
            OfficialIslamicDates.loadYear(1447)
            val connection = requests.single()
            assertEquals("https://kitkat3rd.github.io/TunisianPrayerTimes/data/official-islamic-dates/v2/1447.json",
                connection.url.toExternalForm())
            assertEquals("GET", connection.requestMethod)
            assertTrue(connection.connectTimeout > 0 && connection.readTimeout > 0)
            assertTrue(connection.disconnected)
            assertEquals(envelope, environment.savedYears[1447])
            assertEquals(LocalDate.of(2026, 3, 20), RamadanOverrideChecker.getEidFitrDate())
            assertEquals(HijriCalendarDate(1447, 12, 10, false),
                OfficialIslamicDates.calendar().date(LocalDate.of(2026, 5, 27)))
            environment.restart()
            OfficialIslamicDates.loadCachedDates()
            assertFalse(OfficialIslamicDates.calendar().month(1447, 12).isEstimated)
            assertEquals(1, requests.size)
            response = { FakeConnection(it, timeout = true) }
            assertFalse(OfficialIslamicDates.loadYear(1447))
            assertEquals(2, requests.size)
            assertTrue(requests.last().disconnected)
            assertEquals(envelope, environment.savedYears[1447])
            assertFalse(OfficialIslamicDates.calendar().month(1447, 12).isEstimated)
        } finally {
            environment.close()
        }
    }

    @Test
    fun theRequestedYearIsCheckedAgainstTheSignedPayload() {
        val year = 1448
        response = { FakeConnection(it, payload = signer.envelope(year = year, ramadan = "2027-02-08")) }
        assertEquals(year, assertNotNull(fetch(year)).year)
        assertTrue(requests.single().url.path.endsWith("/v2/1448.json"))
        assertNull(fetch(1447))
    }

    @Test
    fun aBuildWithoutAConfiguredSigningKeyDoesNotFetchAnUnsignedDate() {
        assertNull(RamadanOverrideChecker.fetchVerifiedYear(1447, publicKeyDer = null))
        assertTrue(requests.isEmpty())
    }

    @Test
    fun aMissingOrInvalidSignedFileCannotTriggerAnUnsignedFallback() {
        response = { FakeConnection(it, status = 404) }
        assertNull(fetch())
        response = { FakeConnection(it, payload = """{"hijriYear":1447,"eidFitrDate":"2026-03-20"}""") }
        assertNull(fetch())
        response = { FakeConnection(it, payload = TestDateSigner().envelope(fitr = "2026-03-20")) }
        assertNull(fetch())
        assertEquals(3, requests.size)
        assertTrue(requests.all { it.url.path.endsWith("/v2/1447.json") && it.disconnected })
    }

    @Test
    fun oversizeAndTimedOutBodiesReleaseConnectionsAndASubsequentAttemptCanSucceed() {
        response = { FakeConnection(it, timeout = true) }
        assertNull(fetch())
        // JSON whitespace before a valid envelope must still count toward the download bound.
        response = { FakeConnection(it, payload = " ".repeat(1024 * 1024) + signer.envelope()) }
        assertNull(fetch())
        response = { FakeConnection(it, payload = signer.envelope(fitr = "2026-03-20")) }
        assertNotNull(fetch())
        assertEquals(3, requests.size)
        assertTrue(requests.all { it.disconnected })
    }

    private class FakeConnection(
        url: URL,
        private val status: Int = 200,
        private val payload: String = "",
        private val timeout: Boolean = false,
    ) : HttpURLConnection(url) {
        var disconnected = false
        override fun connect() = Unit
        override fun usingProxy() = false
        override fun disconnect() { disconnected = true }
        override fun getResponseCode() = status
        override fun getInputStream(): InputStream {
            if (timeout) throw SocketTimeoutException("Test timeout")
            return ByteArrayInputStream(payload.toByteArray(Charsets.UTF_8))
        }
    }
}
