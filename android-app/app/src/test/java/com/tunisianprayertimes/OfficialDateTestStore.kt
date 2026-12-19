package com.tunisianprayertimes

import org.json.JSONObject
import java.time.LocalDate

/** Installs an empty offline shared store and imports complete, revisioned fixtures like the bundled assets. */
internal class OfficialDateTestStore : AutoCloseable {
    // Android app tests are compiled in a separate module. Reflect only the shared store injection boundary.
    private val storeField = OfficialIslamicDates::class.java.getDeclaredField("store").apply { isAccessible = true }
    private val previous = requireNotNull(storeField.get(null))
    private var revision = 0L

    init {
        val constructor = previous.javaClass.declaredConstructors.single { it.parameterCount == 7 }
        val refreshPolicy = constructor.parameterTypes.last().getDeclaredConstructor().newInstance()
        storeField.set(null, constructor.newInstance(
            { _: Int -> null }, { _: Map<Int, String> -> }, { _: String, _: Int -> null },
            { _: Int -> null }, { 1447 }, { emptyMap<Int, ManualIslamicDates>() }, refreshPolicy,
        ))
    }

    fun publish(dates: RamadanOverrideChecker.RamadanOverride) {
        val year = JSONObject()
            .put("hijriYear", dates.hijriYear)
            .put("revision", ++revision)
            .put("ramadanStart", dates.ramadanStart?.toString() ?: JSONObject.NULL)
            .put("eidFitrDate", dates.eidFitrDate?.toString() ?: JSONObject.NULL)
            .put("eidAdhaDate", dates.eidAdhaDate?.toString() ?: JSONObject.NULL)
        OfficialIslamicDates.importJson(year.toString())
    }

    fun publish1447() = publish(RamadanOverrideChecker.RamadanOverride(
        1447, LocalDate.of(2026, 2, 19), LocalDate.of(2026, 3, 20), LocalDate.of(2026, 5, 27),
    ))

    override fun close() = storeField.set(null, previous)
}
