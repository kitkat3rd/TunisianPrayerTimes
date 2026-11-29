package com.tunisianprayertimes

import android.content.Context
import com.tunisianprayertimes.mosque.MosquePeriods
import com.tunisianprayertimes.place.PrayerPlace
import com.tunisianprayertimes.silence.SilenceWindow
import java.time.LocalDate

/**
 * Keep the calendar decision used when a prayer's silence window started. Reading a revised
 * year must not shorten a running prayer, extend it, or revive an Isha window that already
 * ended. User settings and mosque presence still determine whether the phone is silent.
 * The four slots match the scheduler's four-day scan and survive process restarts.
 */
internal object ActivePrayerDates {
    private const val PREFIX = "started_prayer_date_"
    private const val SLOTS = 4L
    private val prayers = listOf(Prayer.ISHA, Prayer.AID_FITR, Prayer.AID_ADHA)

    // This preferences file excludes operational silence state from Android backup.
    private fun prefs(context: Context) =
        context.getSharedPreferences("prayer_silence_prefs", Context.MODE_PRIVATE)

    private fun key(prayer: Prayer, date: LocalDate) =
        "${PREFIX}${prayer.name}_${Math.floorMod(date.toEpochDay(), SLOTS)}"

    private fun value(context: Context, place: PrayerPlace.Inm, date: LocalDate, prayer: Prayer): String? {
        val entry = prefs(context).getString(key(prayer, date), null)?.split('|', limit = 5) ?: return null
        if (entry.size != 5 || entry[0] != date.toString() || entry[1] != place.delegationId.toString()) return null
        val start = entry[2].toLongOrNull() ?: return null
        val now = SilenceScheduler.now().toEpochMilli()
        if (now < start) return null
        if (prayer != Prayer.ISHA) {
            val end = entry[3].toLongOrNull() ?: return null
            if (now >= end + MosquePeriods.CONTINUATION_MILLIS) return null
        }
        return entry[4]
    }

    /** Only the default Isha end follows the Ramadan setting. Explicit end choices take precedence. */
    fun ramadanNight(context: Context, place: PrayerPlace, date: LocalDate, inferred: RamadanNight): RamadanNight {
        if (place !is PrayerPlace.Inm) return inferred
        val saved = value(context, place, date, Prayer.ISHA) ?: return inferred
        return RamadanNight.entries.firstOrNull { it.name == saved } ?: inferred
    }

    fun startedEid(context: Context, place: PrayerPlace, date: LocalDate, prayer: Prayer): Boolean =
        place is PrayerPlace.Inm && prayer in EidSilenceWindows.prayers &&
            value(context, place, date, prayer) != null && PrefsManager.isAutoSilenceActive(context)

    fun remember(context: Context, place: PrayerPlace, window: SilenceWindow) {
        if (place !is PrayerPlace.Inm || window.prayer !in prayers) return
        val settings = prefs(context)
        val key = key(window.prayer, window.prayerDay)
        val occurrence = "${window.prayerDay}|${place.delegationId}|"
        // Repeated location fixes should not query Android's DND rule for an already recorded prayer.
        if (settings.getString(key, null)?.startsWith(occurrence) == true) return
        // A mosque watch can run without having acquired silence. It cannot keep a withdrawn Eid eligible.
        if (window.prayer != Prayer.ISHA && !PrefsManager.isAutoSilenceActive(context)) return
        synchronized(this) {
            if (settings.getString(key, null)?.startsWith(occurrence) == true) return
            val entry = "${occurrence}${window.start.toEpochMilli()}|${window.end.toEpochMilli()}|${window.ramadanNight.name}"
            settings.edit().putString(key, entry).apply()
        }
    }

    @Synchronized
    fun clear(context: Context, prayer: Prayer, date: LocalDate) {
        val settings = prefs(context)
        val key = key(prayer, date)
        if (settings.getString(key, null)?.startsWith("$date|") == true) settings.edit().remove(key).apply()
    }

    @Synchronized
    fun clear(context: Context, prayer: Prayer) {
        if (prayer !in prayers) return
        val edit = prefs(context).edit()
        for (slot in 0 until SLOTS) edit.remove("${PREFIX}${prayer.name}_$slot")
        edit.apply()
    }

    @Synchronized
    fun clearAll(context: Context) {
        val settings = prefs(context)
        val edit = settings.edit()
        for (prayer in prayers) for (slot in 0 until SLOTS) edit.remove("${PREFIX}${prayer.name}_$slot")
        edit.apply()
    }
}
