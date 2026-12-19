package com.tunisianprayertimes.tv.kiosk

import android.content.Context
import android.content.Intent
import android.os.SystemClock
import com.tunisianprayertimes.tv.remote.CompanionProtocol

/** Evidence for the companion's restart test. A manual launch in the same boot cannot pass. */
internal class AutomaticDisplay(context: Context) {
    val bootId = BootId.current(context)
    private val saved = context.getSharedPreferences("auto-display-test", Context.MODE_PRIVATE)
    private var automatic = false
    @Volatile var verified = bootId != null && saved.getString("verified", null) == bootId
        private set

    fun resumed(intent: Intent, isDefaultHome: Boolean) {
        val boot = bootId ?: return
        if (saved.getString("seen", null) == boot) return
        val home = isDefaultHome && intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)
        automatic = SystemClock.elapsedRealtime() <= BootTiming.WINDOW_MILLIS &&
            (intent.getStringExtra(EXTRA) == proof || home)
        saved.edit().putString("seen", boot).apply()
    }

    fun displayed() {
        if (!automatic || verified || bootId == null) return
        saved.edit().putString("verified", bootId).apply()
        verified = true
    }

    companion object {
        private const val EXTRA = "com.tunisianprayertimes.tv.extra.AUTOMATIC_DISPLAY"
        private val proof by lazy { CompanionProtocol.newSecret() }
        fun mark(intent: Intent) = intent.putExtra(EXTRA, proof)
    }
}
