package com.tunisianprayertimes.tv

import android.app.Application
import com.tunisianprayertimes.RamadanOverrideChecker
import com.tunisianprayertimes.platform.SharedAndroid
import com.tunisianprayertimes.tv.data.PrefsClockStore
import com.tunisianprayertimes.tv.data.correctedInstant
import com.tunisianprayertimes.tv.kiosk.BootTiming
import com.tunisianprayertimes.tv.kiosk.KioskController
import com.tunisianprayertimes.tv.kiosk.KioskCrashHandler
import com.tunisianprayertimes.tv.kiosk.KioskStore
import java.time.Instant

/**
 * Installs the crash recovery first, so even a failing start is recorded and restarted, then starts
 * the shared module (preferences, official Ramadan/Eid dates, prayer-time and location loaders).
 */
class TvApplication : Application() {

    val kiosk: KioskStore by lazy { KioskStore(this) }
    val clockStore: PrefsClockStore by lazy { PrefsClockStore(this) }

    override fun onCreate() {
        super.onCreate()
        KioskCrashHandler.install(this, kiosk)
        BootTiming.mark(this, BootTiming.APP)
        RamadanOverrideChecker.instantProvider = { correctedInstant(clockStore, Instant.now()) }
        SharedAndroid.init(this)
        KioskController.armWatchdog(this)
    }
}
