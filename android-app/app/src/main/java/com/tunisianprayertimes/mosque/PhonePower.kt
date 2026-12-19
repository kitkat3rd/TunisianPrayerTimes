package com.tunisianprayertimes.mosque

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.PowerManager
import android.view.Display

/**
 * The phone's power state, as Android reports it. A battery saver can stop the location while the screen is off,
 * and the detector then hears nothing. The reports carry this state so that such a silence can be explained.
 * Nothing here identifies the phone or its owner, and the detector never reads it.
 */
internal data class PhonePower(
    val saver: Boolean,
    /**
     * Android's rule for location while the battery saver is on: 0 no change, 1 GPS off while the screen is off,
     * 2 all location off while the screen is off, 3 foreground apps only, 4 fewer answers while the screen is off.
     * Android gives 0 whenever the saver is off.
     */
    val locationMode: Int,
    val screenOn: Boolean,
    val idle: Boolean,
    /** The app is exempt from Android's battery optimisation. */
    val exempt: Boolean,
    /**
     * The state of the phone's own display: "on", "off" or "doze", an always-on or ambient display. Null when
     * Android does not know it. [screenOn] is a different thing: whether Android counts the phone as awake.
     */
    val display: String? = null,
) {
    companion object {
        fun read(c: Context): PhonePower? = runCatching {
            val power = c.getSystemService(PowerManager::class.java)
            PhonePower(
                saver = power.isPowerSaveMode,
                locationMode = if (Build.VERSION.SDK_INT >= 28) power.locationPowerSaveMode.coerceIn(0, 4) else 0,
                screenOn = power.isInteractive,
                idle = power.isDeviceIdleMode,
                exempt = power.isIgnoringBatteryOptimizations(c.packageName),
                display = runCatching { displayState(c) }.getOrNull(),
            )
        }.getOrNull()

        private fun displayState(c: Context): String? =
            when (c.getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY)?.state) {
                Display.STATE_ON, Display.STATE_VR, Display.STATE_ON_SUSPEND -> "on"
                Display.STATE_OFF -> "off"
                Display.STATE_DOZE, Display.STATE_DOZE_SUSPEND -> "doze"
                else -> null
            }
    }
}
