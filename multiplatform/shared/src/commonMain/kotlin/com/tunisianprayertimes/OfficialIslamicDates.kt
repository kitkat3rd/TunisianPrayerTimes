package com.tunisianprayertimes

import com.tunisianprayertimes.RamadanOverrideChecker.RamadanOverride
import com.tunisianprayertimes.platform.Preferences
import java.time.chrono.HijrahChronology
import java.time.temporal.ChronoField
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The phone and TV use the same approved dates. Reading the calendar never starts a download. */
object OfficialIslamicDates {
    internal var store = OfficialIslamicDateStore(
        readSavedYear = Preferences::getVerifiedIslamicDates,
        writeSavedYears = Preferences::setVerifiedIslamicDates,
        verifyEnvelope = { envelope, year ->
            IslamicDateSigningKey.publicKeyDer?.let { SignedIslamicDateRecord.verify(envelope, year, it) }
        },
        fetchYear = { RamadanOverrideChecker.fetchVerifiedYear(it) },
        currentHijriYear = {
            val day = RamadanOverrideChecker.today()
            val calendar = officialCalendar()
            if (day in calendar.supportedFirst..calendar.supportedLast) calendar.date(day).year else 0
        },
        manual = { ManualIslamicDateOverrides.all() },
        refreshPolicy = OfficialDateRefreshPolicy.persistent(),
    )

    val updates: StateFlow<Map<Int, RamadanOverride>> get() = store.updates
    fun cachedForYear(hijriYear: Int): RamadanOverride? = store.cachedForYear(hijriYear)
    fun verifiedRevision(hijriYear: Int): Long? = store.verifiedRevision(hijriYear)
    /** This input must come from the signed app package. Network data always goes through loadYear. */
    fun importJson(json: String) = store.importJson(json)
    internal fun initializeFromBundle(json: List<String>) = store.initializeFromBundle(json)
    fun loadCachedDates() = store.loadCachedDates()
    fun loadCachedYear(hijriYear: Int) = store.loadCachedYear(hijriYear)
    fun loadYear(hijriYear: Int): Boolean = store.loadYear(hijriYear)
    internal fun calendar(): TunisianHijriCalendar = store.calendar()
    internal fun calendarWith(hijriYear: Int, dates: ManualIslamicDates): TunisianHijriCalendar =
        store.calendarWith(hijriYear, dates)
    internal fun officialCalendar(): TunisianHijriCalendar = store.officialCalendar()
}

internal class OfficialIslamicDateStore(
    private val readSavedYear: (Int) -> String?,
    private val writeSavedYears: (Map<Int, String>) -> Unit,
    private val verifyEnvelope: (String, Int) -> VerifiedYearRecord?,
    private val fetchYear: (Int) -> VerifiedYearRecord?,
    private val currentHijriYear: () -> Int,
    private val manual: () -> Map<Int, ManualIslamicDates> = { emptyMap() },
    private val refreshPolicy: OfficialDateRefreshPolicy = OfficialDateRefreshPolicy(),
) {
    private data class Year(val revision: Long, val dates: RamadanOverride, val signedPayload: String?)

    private val lock = Any()
    private val years = mutableMapOf<Int, Year>()
    private val pendingBundles = mutableMapOf<Int, Year>()
    private val records = MutableStateFlow<Map<Int, RamadanOverride>>(emptyMap())
    val updates: StateFlow<Map<Int, RamadanOverride>> = records.asStateFlow()
    private val loadedYears = mutableSetOf<Int>()
    private val inFlight = mutableSetOf<Int>()
    private var calendarRecords: Map<Int, RamadanOverride>? = null
    private var calendarManual: Map<Int, ManualIslamicDates>? = null
    private var resolvedCalendar: TunisianHijriCalendar? = null
    private var officialRecords: Map<Int, RamadanOverride>? = null
    private var resolvedOfficialCalendar: TunisianHijriCalendar? = null

    fun cachedForYear(hijriYear: Int): RamadanOverride? = records.value[hijriYear]

    fun verifiedRevision(hijriYear: Int): Long? = synchronized(lock) {
        years[hijriYear]?.takeIf { it.signedPayload != null }?.revision
    }

    /** Packaged years are trusted offline. A newer downloaded withdrawal also wins over a populated bundle. */
    fun importJson(json: String) {
        val record = SignedIslamicDateRecord.parseBundled(json) ?: return
        synchronized(lock) {
            queueBundle(record)
            restore(record.second.hijriYear)
        }
    }

    /** Publish the initial snapshot only after comparing all packaged years with their cached revisions. */
    fun initializeFromBundle(json: List<String>) {
        val packaged = json.mapNotNull(SignedIslamicDateRecord::parseBundled)
        synchronized(lock) {
            packaged.forEach(::queueBundle)
            restore(currentHijriYear())
        }
    }

    private fun queueBundle(record: Pair<Long, RamadanOverride>) {
        val (revision, dates) = record
        if ((pendingBundles[dates.hijriYear]?.revision ?: -1L) < revision) {
            pendingBundles[dates.hijriYear] = Year(revision, dates, null)
        }
    }

    fun loadCachedDates() = loadCachedYear(currentHijriYear())

    fun loadCachedYear(hijriYear: Int) {
        if (!isSupportedYear(hijriYear)) return
        synchronized(lock) { restore(hijriYear) }
    }

    /** A temporarily unreadable cache could contain a later withdrawal. Keep its bundle pending. */
    private fun restore(year: Int): Boolean {
        var readable = loadSavedNeighbors(year)
        val ready = mutableMapOf<Int, Year>()
        val pending = pendingBundles.iterator()
        while (pending.hasNext()) {
            val (bundleYear, bundle) = pending.next()
            val available = if (bundleYear == year) readable else loadSavedNeighbors(bundleYear)
            if (!available) {
                if (bundleYear in year - 1..year + 1) readable = false
                continue
            }
            if (bundle.revision > (years[bundleYear]?.revision ?: -1L)) ready[bundleYear] = bundle
            pending.remove()
        }
        installCompatible(ready)
        publish()
        return readable
    }

    /** A read error must never allow a lower revision to overwrite an unread, higher revision. */
    private fun loadSavedNeighbors(year: Int): Boolean {
        val unread = (year - 1..year + 1).filter { isSupportedYear(it) && it !in loadedYears }
        if (unread.isEmpty()) return true
        val restored = mutableMapOf<Int, Year>()
        for (neighbor in unread) {
            val saved = try {
                readSavedYear(neighbor)
            } catch (_: Exception) {
                return false
            }
            val checked = saved?.let { verifyEnvelope(it, neighbor) }
            if (checked != null && versionAllows(checked)) restored[neighbor] = signedYear(checked)
        }
        installCompatible(restored)
        loadedYears.addAll(unread)
        return true
    }

    /** Two corrected adjacent years can fit together even when neither fits the other's old date. */
    private fun installCompatible(updates: Map<Int, Year>) {
        if (updates.isEmpty()) return
        if (fits(updates)) {
            years.putAll(updates)
        } else {
            // Preserve unrelated, valid local records if one asset or saved year is inconsistent.
            for ((year, value) in updates) {
                if (fits(mapOf(year to value))) years[year] = value
            }
        }
    }

    private fun fits(updates: Map<Int, Year>): Boolean =
        SignedIslamicDateRecord.compatible((years + updates).values.map { it.dates })

    private fun signedYear(record: VerifiedYearRecord) = Year(record.revision, record.dates, record.payload)

    /** Perform a due refresh synchronously so background workers can schedule from its accepted result. */
    fun loadYear(hijriYear: Int): Boolean {
        if (!isSupportedYear(hijriYear)) return false
        loadCachedYear(hijriYear)
        if (hijriYear > currentHijriYear()) return true
        val inWindow = RamadanOverrideChecker.isInAnnouncementWindow(officialCalendar(), hijriYear, RamadanOverrideChecker.today())
        synchronized(lock) {
            val status = refreshPolicy.status(hijriYear, inWindow)
            if (status == OfficialDateRefreshPolicy.Status.FRESH && years[hijriYear]?.signedPayload != null) return true
            if (status == OfficialDateRefreshPolicy.Status.BACKOFF || !inFlight.add(hijriYear)) return false
        }
        var success = false
        try {
            val incoming = fetchYear(hijriYear)
            if (incoming != null && incoming.year == hijriYear) {
                success = record(incoming) || refreshConflictingNeighbors(incoming)
                val accepted = cachedForYear(hijriYear)
                RamadanOverrideChecker.reportFetch(
                    hijriYear, if (success) "success" else "rejected_record", accepted, !success && accepted != null,
                )
            }
            return success
        } catch (_: Exception) {
            return false
        } finally {
            synchronized(lock) {
                inFlight.remove(hijriYear)
                refreshPolicy.finished(hijriYear, success)
            }
        }
    }

    /**
     * Only a spacing conflict with a known adjacent year warrants another download. Recheck each
     * such neighbor once and validate the complete set before changing any stored dates.
     */
    private fun refreshConflictingNeighbors(incoming: VerifiedYearRecord): Boolean {
        val neighbors = synchronized(lock) {
            if (!loadSavedNeighbors(incoming.year) || !versionAllows(incoming)) return false
            val conflicts = listOf(incoming.year - 1, incoming.year + 1).filter { year ->
                val neighbor = years[year]
                neighbor != null && !SignedIslamicDateRecord.compatible(listOf(neighbor.dates, incoming.dates))
            }
            if (conflicts.isEmpty() || conflicts.any { it in inFlight ||
                    refreshPolicy.status(it, false) == OfficialDateRefreshPolicy.Status.BACKOFF }) return false
            inFlight.addAll(conflicts)
            conflicts
        }
        var accepted = false
        try {
            val batch = mutableListOf(incoming)
            for (year in neighbors) {
                val fresh = fetchYear(year)?.takeIf { it.year == year } ?: return false
                batch += fresh
            }
            accepted = recordAll(batch)
            return accepted
        } finally {
            synchronized(lock) {
                for (year in neighbors) {
                    inFlight.remove(year)
                    refreshPolicy.finished(year, accepted)
                }
            }
        }
    }

    fun record(incoming: VerifiedYearRecord): Boolean = recordAll(listOf(incoming))

    /** A correction and any required adjacent-year corrections commit in one durable transaction. */
    private fun recordAll(incoming: List<VerifiedYearRecord>): Boolean = synchronized(lock) {
        for (record in incoming) {
            if (!isSupportedYear(record.year) || !restore(record.year) || !versionAllows(record)) return false
        }
        val changes = incoming.filter { years[it.year]?.signedPayload != it.payload }
        if (changes.isEmpty()) return true
        val updates = changes.associate { it.year to signedYear(it) }
        if (!fits(updates)) return false
        try {
            writeSavedYears(changes.associate { it.year to it.envelope })
        } catch (_: Exception) {
            return false
        }
        years.putAll(updates)
        publish()
        true
    }

    private fun versionAllows(incoming: VerifiedYearRecord): Boolean {
        val old = years[incoming.year] ?: return true
        if (incoming.revision != old.revision) return incoming.revision > old.revision
        if (old.signedPayload != null) return incoming.payload == old.signedPayload
        // Older app bundles carry timestamps that are not part of signed date identity.
        return old.dates.ramadanStart == incoming.dates.ramadanStart &&
            old.dates.eidFitrDate == incoming.dates.eidFitrDate &&
            old.dates.eidAdhaDate == incoming.dates.eidAdhaDate
    }

    private fun publish() {
        records.value = years.mapValues { it.value.dates }
    }

    fun calendar(): TunisianHijriCalendar = synchronized(lock) {
        val snapshot = records.value
        val manualSnapshot = runCatching { manual() }.getOrDefault(emptyMap())
        if (calendarRecords != snapshot || calendarManual != manualSnapshot || resolvedCalendar == null) {
            resolvedCalendar = TunisianHijriCalendar(snapshot, manualSnapshot)
            calendarRecords = snapshot
            calendarManual = manualSnapshot
        }
        resolvedCalendar!!
    }

    fun calendarWith(hijriYear: Int, dates: ManualIslamicDates): TunisianHijriCalendar {
        val manualSnapshot = runCatching { manual() }.getOrDefault(emptyMap())
        return TunisianHijriCalendar(records.value, manualSnapshot + (hijriYear to dates))
    }

    fun officialCalendar(): TunisianHijriCalendar = synchronized(lock) {
        val snapshot = records.value
        if (officialRecords != snapshot || resolvedOfficialCalendar == null) {
            resolvedOfficialCalendar = TunisianHijriCalendar(snapshot)
            officialRecords = snapshot
        }
        resolvedOfficialCalendar!!
    }

    private fun isSupportedYear(year: Int): Boolean =
        HijrahChronology.INSTANCE.range(ChronoField.YEAR).isValidValue(year.toLong())
}
