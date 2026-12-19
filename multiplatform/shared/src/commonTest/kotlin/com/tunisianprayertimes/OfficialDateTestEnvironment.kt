package com.tunisianprayertimes

import java.time.LocalDate
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Isolates the app's singleton calendar and its persistent signed files for one test. */
internal class OfficialDateTestEnvironment(
    private val manual: () -> Map<Int, ManualIslamicDates> = { emptyMap() },
    private val verifyEnvelope: (String, Int) -> VerifiedYearRecord? = { _, _ -> null },
    private val fetchYear: (Int) -> VerifiedYearRecord? = { throw AssertionError("Unexpected network request") },
) {
    private val previousStore = OfficialIslamicDates.store
    private val previousDate = RamadanOverrideChecker.testDateOverride
    val savedYears = mutableMapOf<Int, String>()
    private var bundleRevision = 0L

    init {
        RamadanOverrideChecker.testDateOverride = LocalDate.of(2026, 3, 19)
        restart()
    }

    fun setBundle(dates: RamadanOverrideChecker.RamadanOverride) {
        val bundle = buildJsonObject {
            put("hijriYear", dates.hijriYear)
            put("revision", ++bundleRevision)
            put("ramadanStart", dates.ramadanStart?.let { JsonPrimitive(it.toString()) } ?: JsonNull)
            put("eidFitrDate", dates.eidFitrDate?.let { JsonPrimitive(it.toString()) } ?: JsonNull)
            put("eidAdhaDate", dates.eidAdhaDate?.let { JsonPrimitive(it.toString()) } ?: JsonNull)
        }
        OfficialIslamicDates.importJson(bundle.toString())
    }

    fun restart() {
        OfficialIslamicDates.store = OfficialIslamicDateStore(
            readSavedYear = savedYears::get,
            writeSavedYears = savedYears::putAll,
            verifyEnvelope = verifyEnvelope,
            fetchYear = fetchYear,
            currentHijriYear = { 1447 },
            manual = manual,
        )
    }

    fun close() {
        OfficialIslamicDates.store = previousStore
        RamadanOverrideChecker.testDateOverride = previousDate
    }
}
