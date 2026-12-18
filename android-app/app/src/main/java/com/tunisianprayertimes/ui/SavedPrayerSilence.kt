package com.tunisianprayertimes.ui

import android.content.Context
import com.tunisianprayertimes.Prayer
import com.tunisianprayertimes.PrayerSilenceConfig
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.PrefsManager.EndpointSave
import com.tunisianprayertimes.silence.SilenceEnd
import com.tunisianprayertimes.silence.SilenceRule
import com.tunisianprayertimes.silence.SilenceStart

/** An editor undo restores the stored rule, including endpoints that follow the day's default. */
@ConsistentCopyVisibility
internal data class SavedPrayerSilence private constructor(
    private val config: PrayerSilenceConfig,
    private val rule: SilenceRule,
) {
    fun restore(context: Context, prayer: Prayer) {
        PrefsManager.setConfig(
            context, prayer, config,
            start = if (rule.start == SilenceStart.Unset) EndpointSave.CLEAR else EndpointSave.WRITE,
            end = if (rule.end == SilenceEnd.Unset) EndpointSave.CLEAR else EndpointSave.WRITE,
            savedEndOffsetMinutes = (rule.end as? SilenceEnd.Clock)?.savedAdhanOffsetMinutes,
        )
    }

    companion object {
        fun capture(context: Context, prayer: Prayer) = SavedPrayerSilence(
            PrefsManager.getConfig(context, prayer),
            PrefsManager.getSilenceRule(context, prayer),
        )
    }
}
