package com.tunisianprayertimes.platform

import android.content.Context
import com.tunisianprayertimes.OfficialIslamicDates

/**
 * Starts the shared module on Android. The phone and TV apps both call it first in
 * Application.onCreate, so they read the same offline data in the same order.
 */
object SharedAndroid {

    /** Asset folder bundled from data/official-islamic-dates by the tunisianprayertimes.bundled-data plugin. */
    private const val OFFICIAL_DATES = "official-islamic-dates"

    fun init(context: Context) {
        val app = context.applicationContext
        Preferences.init(app)
        // The same announcements are available to calendars, boot receivers and schedules
        // even on a first launch without a connection.
        val packaged = app.assets.list(OFFICIAL_DATES).orEmpty().filter { it.endsWith(".json") }.mapNotNull { name ->
            runCatching {
                app.assets.open("$OFFICIAL_DATES/$name").bufferedReader(Charsets.UTF_8).use { it.readText() }
            }.getOrNull()
        }
        OfficialIslamicDates.initializeFromBundle(packaged)
        PrayerDataLoader.init(app)
        GouvernoratLoader.init(app)
    }
}
