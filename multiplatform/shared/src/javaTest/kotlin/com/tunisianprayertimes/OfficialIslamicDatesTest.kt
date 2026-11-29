package com.tunisianprayertimes

import java.io.IOException
import java.time.LocalDate
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Uses the real verifier and calendar, with a separate durable store and signing key for every fixture. */
class OfficialIslamicDatesTest {
    private val ramadan = LocalDate.parse("2026-02-19")
    private val eid = LocalDate.parse("2026-03-20")

    private class Fixture {
        val signer = TestDateSigner()
        val saved = mutableMapOf<Int, String>()
        val reads = mutableListOf<Int>()
        val writes = mutableListOf<Set<Int>>()
        val requests = AtomicInteger()
        var failRead = false
        var failWrite = false
        var fetch: (Int) -> VerifiedYearRecord? = { null }

        fun verified(year: Int = 1447, revision: Long, ramadan: String? = null, fitr: String? = null,
                     adha: String? = null): VerifiedYearRecord {
            val envelope = signer.envelope(year, revision, ramadan, fitr, adha)
            return checkNotNull(SignedIslamicDateRecord.verify(envelope, year, signer.publicKeyDer))
        }

        fun newStore(manual: () -> Map<Int, ManualIslamicDates> = { emptyMap() }) = OfficialIslamicDateStore(
            readSavedYear = { year ->
                reads += year
                if (failRead) throw IOException("Storage unavailable")
                saved[year]
            },
            writeSavedYears = { envelopes ->
                if (failWrite) throw IOException("Storage full")
                writes += envelopes.keys.toSet()
                saved.putAll(envelopes)
            },
            verifyEnvelope = { raw, year -> SignedIslamicDateRecord.verify(raw, year, signer.publicKeyDer) },
            fetchYear = { year -> requests.incrementAndGet(); fetch(year) },
            currentHijriYear = { 1448 },
            manual = manual,
        )
    }

    @Test
    fun higherRevisionReplacesTheWholeYearAndPersistsSignedWithdrawals() {
        val f = Fixture()
        val store = f.newStore()
        assertTrue(store.record(f.verified(revision = 1, ramadan = ramadan.toString(), fitr = eid.toString())))
        val correction = f.verified(revision = 2, ramadan = ramadan.toString(), fitr = "2026-03-21")
        assertTrue(store.record(correction))
        assertEquals(LocalDate.of(2026, 3, 21), store.cachedForYear(1447)?.eidFitrDate)
        val withdrawal = f.verified(revision = 3, ramadan = ramadan.toString())
        assertTrue(store.record(withdrawal))
        assertEquals(withdrawal.envelope, f.saved[1447])
        assertNotNull(store.cachedForYear(1447)).also {
            assertEquals(ramadan, it.ramadanStart)
            assertNull(it.eidFitrDate)
        }
        val restarted = f.newStore()
        restarted.loadCachedYear(1447)
        assertEquals(3L, restarted.verifiedRevision(1447))
        assertTrue(restarted.calendar().month(1447, 10).isEstimated)
        assertFalse(restarted.record(correction))
        assertEquals(withdrawal.envelope, f.saved[1447])
        assertEquals(0, f.requests.get())
    }

    @Test
    fun sameRevisionAcceptsOnlyAnIdenticalPayloadAndSkipsUnnecessaryWrites() {
        val f = Fixture()
        val store = f.newStore()
        val record = f.verified(revision = 7, fitr = "2026-03-20")
        assertTrue(store.record(record))
        val calendar = store.calendar()
        // ECDSA can produce distinct signatures for an identical payload.
        val repeat = f.verified(revision = 7, fitr = "2026-03-20")
        assertTrue(store.record(repeat))
        assertFalse(store.record(f.verified(revision = 7, fitr = "2026-03-21")))
        assertFalse(store.record(f.verified(revision = 6)))
        assertSame(calendar, store.calendar())
        assertEquals(listOf(setOf(1447)), f.writes)
        assertEquals(record.envelope, f.saved[1447])
    }

    @Test
    fun signedWithdrawalBeatsABundledDateEvenWhenTheAppImportsTheBundleAfterRestart() {
        val f = Fixture()
        val store = f.newStore()
        val bundle = """{"hijriYear":1447,"ramadanStart":"2026-02-19","eidFitrDate":"2026-03-20","eidAdhaDate":null}"""
        store.importJson(bundle)
        assertEquals(eid, store.cachedForYear(1447)?.eidFitrDate)
        assertTrue(store.record(f.verified(revision = 2, ramadan = ramadan.toString())))
        val restarted = f.newStore()
        restarted.importJson(bundle)
        assertNull(restarted.cachedForYear(1447)?.eidFitrDate)
        assertEquals(ramadan, restarted.cachedForYear(1447)?.ramadanStart)
    }

    @Test
    fun updatedBundleRejectsAnOlderSignedCopyAndAnEqualRevisionWithDifferentDates() {
        val f = Fixture()
        val store = f.newStore()
        store.importJson("""{"hijriYear":1447,"revision":4,"ramadanStart":null,"eidFitrDate":"2026-03-20","eidAdhaDate":null}""")
        assertFalse(store.record(f.verified(revision = 3, fitr = "2026-03-21")))
        assertFalse(store.record(f.verified(revision = 4, fitr = "2026-03-21")))
        assertTrue(store.record(f.verified(revision = 4, fitr = "2026-03-20")))
        assertEquals(eid, store.cachedForYear(1447)?.eidFitrDate)
    }

    @Test
    fun savedBytesAreVerifiedOnReloadAndNeverParsedAsAnUnsignedAnnouncement() {
        val f = Fixture()
        for (bad in listOf(
            "malformed", """{"hijriYear":1447,"eidFitrDate":"2026-03-21","lastUpdated":"2999-12-31T12:00:00Z"}""",
            TestDateSigner().envelope(fitr = "2026-03-21"),
            f.signer.envelope(year = 1448, ramadan = "2027-02-08"),
        )) {
            f.saved[1447] = bad
            val store = f.newStore()
            store.loadCachedYear(1447)
            assertNull(store.cachedForYear(1447))
            store.importJson("""{"hijriYear":1447,"eidFitrDate":"2026-03-20"}""")
            assertEquals(eid, store.cachedForYear(1447)?.eidFitrDate)
            assertEquals(0, f.requests.get())
        }
    }

    @Test
    fun writeFailureLeavesTheLastDurableRevisionVisibleAndCanBeRetried() {
        val f = Fixture()
        val store = f.newStore()
        assertTrue(store.record(f.verified(revision = 1, fitr = "2026-03-20")))
        f.failWrite = true
        val next = f.verified(revision = 2, fitr = "2026-03-21")
        assertFalse(store.record(next))
        assertEquals(eid, store.cachedForYear(1447)?.eidFitrDate)
        assertEquals(1L, store.verifiedRevision(1447))
        f.failWrite = false
        assertTrue(store.record(next))
        assertEquals(2L, store.verifiedRevision(1447))
    }

    @Test
    fun transientReadFailureCannotOverwriteAStoredHigherRevision() {
        val f = Fixture()
        val newest = f.verified(revision = 2, fitr = "2026-03-21")
        f.saved[1447] = newest.envelope
        f.failRead = true
        val store = f.newStore()
        val older = f.verified(revision = 1, fitr = "2026-03-20")
        assertFalse(store.record(older))
        f.failRead = false
        assertFalse(store.record(older))
        assertEquals(2L, store.verifiedRevision(1447))
        assertEquals(emptyList(), f.writes)
        assertEquals(newest.envelope, f.saved[1447])
    }

    @Test
    fun aBundleWaitsForPersistentStorageSoItCannotUndoAPreviousWithdrawal() {
        val f = Fixture()
        val withdrawal = f.verified(revision = 3, ramadan = ramadan.toString())
        f.saved[1447] = withdrawal.envelope
        f.failRead = true
        val store = f.newStore()
        store.importJson("""{"hijriYear":1447,"revision":1,"ramadanStart":"2026-02-19","eidFitrDate":"2026-03-20","eidAdhaDate":null}""")
        assertTrue(store.calendar().month(1447, 10).isEstimated)
        f.failRead = false
        store.loadCachedYear(1447)
        assertEquals(3L, store.verifiedRevision(1447))
        assertEquals(ramadan, store.cachedForYear(1447)?.ramadanStart)
        assertNull(store.cachedForYear(1447)?.eidFitrDate)
        assertTrue(store.calendar().month(1447, 10).isEstimated)
        assertEquals(withdrawal.envelope, f.saved[1447])
        assertEquals(0, f.requests.get())
    }

    @Test
    fun aDeferredBundleBecomesAvailableAfterStorageConfirmsThereIsNoSavedRevision() {
        val f = Fixture()
        f.failRead = true
        val store = f.newStore()
        store.importJson("""{"hijriYear":1447,"revision":1,"ramadanStart":"2026-02-19","eidFitrDate":"2026-03-20","eidAdhaDate":null}""")
        assertTrue(store.calendar().month(1447, 10).isEstimated)
        f.failRead = false
        store.loadCachedYear(1447)
        assertEquals(eid, store.cachedForYear(1447)?.eidFitrDate)
        assertFalse(store.calendar().month(1447, 10).isEstimated)
        assertTrue(f.saved.isEmpty())
        assertEquals(0, f.requests.get())
    }

    @Test
    fun aNewYearsDateCannotConflictWithThePreviousYearsSavedMonthStart() {
        val f = Fixture()
        // 15 May 2026 to 11 February 2027 is 272 days. Nine months allow at most 270.
        f.saved[1447] = f.verified(revision = 1, adha = "2026-05-24").envelope
        val store = f.newStore()
        assertFalse(store.record(f.verified(year = 1448, revision = 1, ramadan = "2027-02-11")))
        assertNull(store.verifiedRevision(1448))
        assertNull(f.saved[1448])
        assertTrue(store.record(f.verified(year = 1448, revision = 1, ramadan = "2027-02-08")))
    }

    @Test
    fun upgradedBundlesMoveTwoMonthStartsTogetherWhenNeitherCanMoveAlone() {
        // Each old pair and new pair spans 266 days. The mixed spans (260 or 272) are impossible.
        val f = Fixture()
        f.saved[1447] = f.verified(revision = 1, adha = "2026-05-30").envelope
        f.saved[1448] = f.verified(year = 1448, revision = 1, ramadan = "2027-02-11").envelope
        val store = f.newStore()
        val assets = listOf(
            """{"hijriYear":1447,"revision":2,"ramadanStart":null,"eidFitrDate":null,"eidAdhaDate":"2026-05-24"}""",
            """{"hijriYear":1448,"revision":2,"ramadanStart":"2027-02-05","eidFitrDate":null,"eidAdhaDate":null}""",
        )
        store.initializeFromBundle(assets)
        assertEquals(LocalDate.of(2026, 5, 24), store.cachedForYear(1447)?.eidAdhaDate)
        assertEquals(LocalDate.of(2027, 2, 5), store.cachedForYear(1448)?.ramadanStart)
        // Bundles are read from the signed app package again on the next launch.
        val nextStart = f.newStore()
        nextStart.initializeFromBundle(assets.reversed())
        assertEquals(store.cachedForYear(1447), nextStart.cachedForYear(1447))
        assertEquals(store.cachedForYear(1448), nextStart.cachedForYear(1448))
        assertTrue(f.writes.isEmpty())
        assertEquals(0, f.requests.get())
    }

    @Test
    fun twoInterdependentRemoteCorrectionsPersistAsOneChangeAndSurviveRestart() {
        val f = Fixture()
        f.saved[1447] = f.verified(revision = 1, adha = "2026-05-30").envelope
        f.saved[1448] = f.verified(year = 1448, revision = 1, ramadan = "2027-02-11").envelope
        val previousYear = f.verified(revision = 2, adha = "2026-05-24")
        val newYear = f.verified(year = 1448, revision = 2, ramadan = "2027-02-05")
        val requests = mutableListOf<Int>()
        f.fetch = { year ->
            requests += year
            when (year) {
                1448 -> newYear
                1447 -> previousYear
                else -> error("Unexpected year $year")
            }
        }
        val store = f.newStore()
        assertTrue(store.loadYear(1448))
        assertEquals(listOf(1448, 1447), requests)
        assertEquals(listOf(setOf(1447, 1448)), f.writes)
        assertEquals(previousYear.envelope, f.saved[1447])
        assertEquals(newYear.envelope, f.saved[1448])
        val restart = f.newStore()
        restart.loadCachedDates()
        assertEquals(previousYear.dates, restart.cachedForYear(1447))
        assertEquals(newYear.dates, restart.cachedForYear(1448))
        assertEquals(2L, restart.verifiedRevision(1448))
        assertEquals(2L, restart.verifiedRevision(1447))
    }

    @Test
    fun aConflictingCurrentYearIsRetriedAfterThePublisherCorrectsThePreviousYear() {
        val f = Fixture()
        f.saved[1447] = f.verified(revision = 1, adha = "2026-05-30").envelope
        val newYear = f.verified(year = 1448, revision = 1, ramadan = "2027-02-05")
        val correctedPreviousYear = f.verified(revision = 2, adha = "2026-05-26")
        val requests = mutableListOf<Int>()
        f.fetch = { year ->
            requests += year
            when (year) {
                1448 -> newYear
                1447 -> correctedPreviousYear
                else -> error("Unexpected year $year")
            }
        }
        val store = f.newStore()
        assertTrue(store.loadYear(1448))
        assertEquals(listOf(1448, 1447), requests)
        assertEquals(correctedPreviousYear.envelope, f.saved[1447])
        assertEquals(newYear.envelope, f.saved[1448])
        val restart = f.newStore()
        restart.loadCachedDates()
        assertEquals(LocalDate.of(2026, 5, 26), restart.cachedForYear(1447)?.eidAdhaDate)
        assertEquals(LocalDate.of(2027, 2, 5), restart.cachedForYear(1448)?.ramadanStart)
        assertEquals(listOf(1448, 1447), requests)
    }

    @Test
    fun anUnresolvedCrossYearConflictKeepsTheLastVerifiedDatesAndBacksOff() {
        val f = Fixture()
        val previousYear = f.verified(revision = 1, adha = "2026-05-30")
        f.saved[1447] = previousYear.envelope
        val newYear = f.verified(year = 1448, revision = 1, ramadan = "2027-02-05")
        val requests = mutableListOf<Int>()
        f.fetch = { year ->
            requests += year
            if (year == 1448) newYear else previousYear
        }
        val store = f.newStore()
        assertFalse(store.loadYear(1448))
        assertFalse(store.loadYear(1448))
        assertEquals(listOf(1448, 1447), requests)
        assertEquals(previousYear.envelope, f.saved[1447])
        assertNull(store.cachedForYear(1448))
        assertNull(f.saved[1448])
    }

    @Test
    fun confirmingTheEstimatedDateChangesItsStatusAndAManualChoiceSurvivesWithdrawal() {
        val f = Fixture()
        val store = f.newStore { mapOf(1447 to ManualIslamicDates(eidFitr = eid.plusDays(1))) }
        val original = store.officialCalendar().month(1447, 10)
        assertTrue(original.isEstimated)
        assertEquals(eid, original.start)
        assertTrue(store.record(f.verified(revision = 1, fitr = eid.toString())))
        assertFalse(store.officialCalendar().month(1447, 10).isEstimated)
        assertEquals(eid.plusDays(1), store.calendar().month(1447, 10).start)
        assertTrue(store.record(f.verified(revision = 2)))
        assertTrue(store.officialCalendar().month(1447, 10).isEstimated)
        assertFalse(store.calendar().month(1447, 10).isEstimated)
    }

    @Test
    fun formattingAndRepeatedCacheLoadsReadTheYearOnceWithoutNetwork() {
        val f = Fixture()
        f.saved[1447] = f.verified(revision = 1, ramadan = ramadan.toString()).envelope
        val store = f.newStore()
        repeat(3) {
            store.loadCachedYear(1447)
            assertEquals(ramadan, store.calendar().month(1447, 9).start)
        }
        assertEquals(1, f.reads.count { it == 1447 })
        assertEquals(0, f.requests.get())
    }

    @Test
    fun unsupportedYearsDoNotReadStorageOrFetch() {
        val f = Fixture()
        val store = f.newStore()
        for (year in listOf(Int.MIN_VALUE, 1299, 1601, Int.MAX_VALUE)) {
            store.loadCachedYear(year)
            store.loadYear(year)
        }
        assertTrue(store.updates.value.isEmpty())
        assertTrue(f.reads.isEmpty())
        assertEquals(0, f.requests.get())
    }

    @Test
    fun concurrentLoadsDeduplicateTheSameYearAndLetOtherYearsComplete() {
        val f = Fixture()
        val store = f.newStore()
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        f.fetch = { year ->
            if (year == 1447) {
                started.countDown()
                check(release.await(5, TimeUnit.SECONDS))
            }
            f.verified(year = year, revision = 1)
        }
        val worker = thread(isDaemon = true) { store.loadYear(1447) }
        try {
            assertTrue(started.await(5, TimeUnit.SECONDS))
            store.loadYear(1447)
            store.loadYear(1448)
            assertEquals(2, f.requests.get())
            assertEquals(1L, store.verifiedRevision(1448))
        } finally {
            release.countDown()
            worker.join(5000)
        }
        assertFalse(worker.isAlive)
        assertEquals(1L, store.verifiedRevision(1447))
    }
}
