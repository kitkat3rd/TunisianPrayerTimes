package com.tunisianprayertimes

import android.content.Context
import com.tunisianprayertimes.mosque.MosqueSilenceSettings
import com.tunisianprayertimes.silence.SilenceWindow
import java.time.Instant

/** The actual schedule around a user edit, which can affect days other than the one shown in the editor. */
internal class SilenceWindowEdit private constructor(
    private val previous: List<SilenceWindow>,
    private val saved: List<SilenceWindow>,
) {
    fun activeWindow(context: Context, at: Instant): SilenceWindow? = saved.firstOrNull { window ->
        at in window && previous.none {
            it.prayerDay == window.prayerDay && it.start == window.start && it.end == window.end
        } && !SilenceScheduler.isDismissed(context, window.prayer, window.prayerDay)
    }

    companion object {
        fun record(context: Context, prayer: Prayer, save: () -> Unit): SilenceWindowEdit? {
            if (!PrefsManager.isEnabled(context) || !MosqueSilenceSettings.combined(context)) {
                save()
                return null
            }
            val now = SilenceScheduler.now()
            fun windows() = SilenceScheduler.planner(context).windows(now).filter { it.prayer == prayer }

            val previous = windows()
            save()
            val saved = windows()
            return if (previous != saved) SilenceWindowEdit(previous, saved) else null
        }
    }
}
