package com.tunisianprayertimes

import com.tunisianprayertimes.platform.PrayerDataLoader
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.nio.ByteBuffer
import java.util.concurrent.TimeUnit
import java.time.LocalDate
import java.time.Instant
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField
import com.tunisianprayertimes.time.TunisTime

/** Downloads Tunisian announcements and determines when the apps need a fresh year record. */
object RamadanOverrideChecker {

    private const val BASE_URL = "https://kitkat3rd.github.io/TunisianPrayerTimes"
    private const val OFFICIAL_DATES_PATH = "data/official-islamic-dates/v2"
    private const val CONNECT_TIMEOUT = 10_000
    private const val READ_TIMEOUT = 15_000

    /** Override for testing — set non-null to simulate a different "today". */
    @JvmStatic
    internal var testDateOverride: LocalDate? = null

    /** Replace only transport in offline tests; exercise the real fetch and parsing path. */
    internal var openConnection: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection }

    /** A TV supplies its corrected clock before shared preferences and date records load. */
    @Volatile
    var instantProvider: () -> Instant? = { null }

    @Volatile
    var todayProvider: () -> LocalDate? = { null }

    internal fun nowInstant(): Instant = instantProvider() ?: Instant.now()

    internal fun today(): LocalDate =
        testDateOverride ?: todayProvider() ?: nowInstant().atZone(TunisTime.ZONE).toLocalDate()

    private fun hijrahToday(): HijrahDate = HijrahDate.from(today())

    data class RamadanOverride(
        val hijriYear: Int,
        val ramadanStart: LocalDate?,
        val eidFitrDate: LocalDate?,
        val eidAdhaDate: LocalDate?,
        val lastUpdated: String? = null,
        val ramadanStartUpdated: String? = lastUpdated,
        val eidFitrUpdated: String? = lastUpdated,
        val eidAdhaUpdated: String? = lastUpdated,
    )

    private fun currentHijriYear(): Int = hijrahToday().get(ChronoField.YEAR)

    internal fun calendar(): TunisianHijriCalendar = OfficialIslamicDates.calendar()

    data class FetchReport(
        val hijriYear: Int,
        val result: String,
        val hasRamadanStart: Boolean,
        val hasEidFitr: Boolean,
        val hasEidAdha: Boolean,
        val cacheUsed: Boolean,
    )

    @Volatile
    var analyticsReporter: ((FetchReport) -> Unit)? = null

    /** Includes confirmed events because the publisher can correct or withdraw them. */
    fun isInAnnouncementWindow(): Boolean {
        val calendar = OfficialIslamicDates.officialCalendar()
        val day = today()
        if (day < calendar.supportedFirst || day > calendar.supportedLast) return false
        return isInAnnouncementWindow(calendar, calendar.date(day).year, day)
    }

    internal fun isInAnnouncementWindow(calendar: TunisianHijriCalendar, year: Int, day: LocalDate): Boolean =
        day >= calendar.supportedFirst && day <= calendar.supportedLast &&
            calendar.date(day).year == year &&
            (day in calendar.announcementWindow(year, 9) ||
                day in calendar.announcementWindow(year, 10) ||
                day in calendar.announcementWindow(year, 12))

    /** Called off the UI thread. Returns after the verified year is saved or a due request fails. */
    fun refreshIfDue(): Boolean {
        val calendar = OfficialIslamicDates.officialCalendar()
        val day = today()
        if (day < calendar.supportedFirst || day > calendar.supportedLast) return true
        return OfficialIslamicDates.loadYear(calendar.date(day).year)
    }

    /** Read the signed year from local storage without contacting the publisher. */
    fun loadCachedOverrideIfNeeded() = OfficialIslamicDates.loadCachedDates()

    internal fun officialDatesUrlForTest(hijriYear: Int): String = officialDatesUrl(hijriYear)

    private fun officialDatesUrl(hijriYear: Int): String = "$BASE_URL/$OFFICIAL_DATES_PATH/$hijriYear.json"

    /** The v2 endpoint is the only network source for official dates on this app version. */
    internal fun fetchVerifiedYear(
        hijriYear: Int,
        publicKeyDer: ByteArray? = IslamicDateSigningKey.publicKeyDer,
    ): VerifiedYearRecord? {
        if (publicKeyDer == null) {
            reportFetch(hijriYear, "missing_verification_key", null, false)
            return null
        }
        val record = try {
            val conn = openConnection(URI.create(officialDatesUrl(hijriYear)).toURL())
            try {
                conn.connectTimeout = CONNECT_TIMEOUT
                conn.readTimeout = READ_TIMEOUT
                conn.requestMethod = "GET"
                conn.instanceFollowRedirects = false
                val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(30)
                if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                    reportFetch(hijriYear, "http_error", null, false)
                    return null
                }
                val envelope = readEnvelope(conn, deadline)
                SignedIslamicDateRecord.verify(envelope, hijriYear, publicKeyDer)
            } finally {
                conn.disconnect()
            }
        } catch (_: Exception) {
            reportFetch(hijriYear, "network_error", null, false)
            return null
        }
        if (record == null) reportFetch(hijriYear, "invalid_record", null, false)
        return record
    }

    private fun readEnvelope(conn: HttpURLConnection, deadline: Long): String {
        val limit = SignedIslamicDateRecord.MAX_ENVELOPE_BYTES
        if (conn.contentLengthLong > limit) throw IOException("Date file exceeds the size limit")
        val bytes = ByteArrayOutputStream()
        conn.inputStream.use { stream ->
            val buffer = ByteArray(1024)
            while (true) {
                if (System.nanoTime() >= deadline) throw IOException("Date download timed out")
                val count = stream.read(buffer)
                if (count < 0) break
                if (count == 0 || bytes.size() + count > limit) throw IOException("Invalid date file length")
                bytes.write(buffer, 0, count)
            }
        }
        return Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes.toByteArray())).toString()
    }

    /**
     * Returns the best-known Eid al-Fitr date:
    * 1. Explicit eidFitrDate from official-date JSON
     * 2. Estimated 1 Shawwal from the same corrected month boundaries as the calendar
     */
    fun getEidFitrDate(hijriYear: Int = currentHijriYear()): LocalDate =
        calendar().month(hijriYear, 10).start

    /**
     * Returns the best-known Eid al-Adha date (10 Dhul Hijja):
    * 1. Explicit eidAdhaDate from official-date JSON
     * 2. Day ten of the same estimated Dhul Hijja used for Arafah and the calendar
     */
    fun getEidAdhaDate(hijriYear: Int = currentHijriYear()): LocalDate =
        calendar().month(hijriYear, 12).start.plusDays(9)

    /**
     * Check if a given Gregorian date is Eid al-Fitr (override-aware).
     */
    fun isEidFitr(date: LocalDate = today()): Boolean {
        return date == getEidFitrDate(calendar().date(date).year)
    }

    /**
     * Check if a given Gregorian date is Eid al-Adha (override-aware, drift-adjusted).
     */
    fun isEidAdha(date: LocalDate = today()): Boolean {
        return date == getEidAdhaDate(calendar().date(date).year)
    }

    /**
     * Whether the Eid al-Fitr prayer row should be visible in the prayer table.
     * Appears 2 days before Eid, disappears after Dhuhr on Eid day.
     *
     * @param date the date being displayed
     * @param nowHour current hour (24h), only used when [date] is the Eid day
     * @param nowMinute current minute, only used when [date] is the Eid day
     * @param dhuhrHour Dhuhr hour for the Eid day
     * @param dhuhrMinute Dhuhr minute for the Eid day
     * @param isToday whether [date] is today (controls the after-Dhuhr cutoff)
     */
    fun shouldShowEidFitrPrayer(
        date: LocalDate,
        nowHour: Int,
        nowMinute: Int,
        dhuhrHour: Int,
        dhuhrMinute: Int,
        isToday: Boolean,
    ): Boolean {
        return shouldShowEidPrayer(getEidFitrDate(calendar().date(date).year), date, nowHour, nowMinute, dhuhrHour, dhuhrMinute, isToday)
    }

    /**
     * Whether the Eid al-Adha prayer row should be visible in the prayer table.
     * Same logic as [shouldShowEidFitrPrayer].
     */
    fun shouldShowEidAdhaPrayer(
        date: LocalDate,
        nowHour: Int,
        nowMinute: Int,
        dhuhrHour: Int,
        dhuhrMinute: Int,
        isToday: Boolean,
    ): Boolean {
        return shouldShowEidPrayer(getEidAdhaDate(calendar().date(date).year), date, nowHour, nowMinute, dhuhrHour, dhuhrMinute, isToday)
    }

    private fun shouldShowEidPrayer(
        eidDate: LocalDate,
        displayDate: LocalDate,
        nowHour: Int,
        nowMinute: Int,
        dhuhrHour: Int,
        dhuhrMinute: Int,
        isToday: Boolean,
    ): Boolean {
        val twoDaysBefore = eidDate.minusDays(2)
        // Outside the [eidDate-2, eidDate] window → hide
        if (displayDate.isBefore(twoDaysBefore) || displayDate.isAfter(eidDate)) return false
        // On the Eid day itself AND it's today → hide after Dhuhr
        if (displayDate == eidDate && isToday) {
            val nowMinutes = nowHour * 60 + nowMinute
            val dhuhrMinutes = dhuhrHour * 60 + dhuhrMinute
            if (nowMinutes >= dhuhrMinutes) return false
        }
        return true
    }

    /**
     * Returns the default Eid prayer time (shuruk) based on the Eid day's
     * prayer data, NOT the currently displayed day.
     *
     * @return Pair(hour, minute) or null if prayer data is unavailable for the Eid day
     */
    fun getDefaultEidPrayerTime(delegationId: Int, eidDate: LocalDate): Pair<Int, Int>? {
        return try {
            val times = PrayerDataLoader.loadDayPrayerTimes(
                delegationId,
                eidDate.year,
                eidDate.monthValue,
                eidDate.dayOfMonth
            ) ?: return null
            val totalMinutes = times.shurukHour * 60 + times.shurukMinute
            Pair(totalMinutes / 60, totalMinutes % 60)
        } catch (_: Exception) {
            null
        }
    }

    internal fun reportFetch(
        hijriYear: Int,
        result: String,
        override: RamadanOverride?,
        cacheUsed: Boolean,
    ) {
        val reporter = analyticsReporter ?: return
        val report = FetchReport(
            hijriYear = hijriYear,
            result = result,
            hasRamadanStart = override?.ramadanStart != null,
            hasEidFitr = override?.eidFitrDate != null,
            hasEidAdha = override?.eidAdhaDate != null,
            cacheUsed = cacheUsed,
        )
        try {
            reporter(report)
        } catch (_: Exception) {
            // Analytics availability must not change the result of an official-date refresh.
        }
    }
}
