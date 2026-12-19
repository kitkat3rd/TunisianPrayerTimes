package com.tunisianprayertimes.mosque

import android.content.Context
import android.os.Build
import com.tunisianprayertimes.mosque.presence.AutomaticSilenceMode
import com.tunisianprayertimes.toEnumOrNull

object MosqueSilenceSettings {
    private fun prefs(context: Context) = context.getSharedPreferences("mosque_silence_settings", Context.MODE_PRIVATE)

    fun mode(context: Context): AutomaticSilenceMode? {
        val value = prefs(context).getString("mode", null) ?: return AutomaticSilenceMode.TIME_ONLY
        return value.toEnumOrNull<AutomaticSilenceMode>()
    }

    fun combined(context: Context) = mode(context) == AutomaticSilenceMode.TIME_AND_MOSQUE
    fun usesOwnedRules(context: Context) = Build.VERSION.SDK_INT >= 29 && prefs(context).getBoolean("owned_rules", false)
    fun backgroundDisclosureAccepted(context: Context) = prefs(context).getBoolean("background_disclosure", false)
    fun acceptBackgroundDisclosure(context: Context) = prefs(context).edit().putBoolean("background_disclosure", true).apply()

    internal fun enroll(context: Context) = prefs(context).edit().putBoolean("owned_rules", true).commit()
    internal fun saveMode(context: Context, mode: AutomaticSilenceMode, backgroundUseExplained: Boolean = false): Boolean {
        val editor = prefs(context).edit().putString("mode", mode.name)
        if (backgroundUseExplained) editor.putBoolean("background_disclosure", true)
        return editor.commit().also { saved -> if (saved) MosqueMetrics.adoption(context, mode == AutomaticSilenceMode.TIME_AND_MOSQUE) }
    }
}
