package com.tunisianprayertimes.tv.kiosk

/** One reading of the device clocks: wall time, time since boot, and time since boot while awake. */
data class ClockSample(val wallMillis: Long, val elapsedMillis: Long, val uptimeMillis: Long)

/** The box slept (Energy saver, standby) between two readings, for [sleptMillis]. */
data class SleepGap(val fromWall: Long, val toWall: Long, val sleptMillis: Long) {
    /** The SLEEP_GAP event's detail: the raw times, so the pages can write them in Tunisia's time and in Arabic. */
    val detail: String get() = "$fromWall $toWall $sleptMillis"

    companion object {
        fun parse(detail: String): SleepGap? {
            val parts = detail.split(' ').map { it.toLongOrNull() ?: return null }
            return if (parts.size == 3) SleepGap(parts[0], parts[1], parts[2]) else null
        }
    }
}

/**
 * Finds the times the box slept although the app keeps the screen on: Google TV's Energy saver and
 * the TV's standby cannot be overridden by an app, so they are detected after the fact and shown
 * to the admin. Asleep, elapsedRealtime keeps counting and uptime does not.
 */
object SleepGapDetector {

    const val MIN_SLEEP_MILLIS = 60_000L

    fun compare(previous: ClockSample, current: ClockSample): SleepGap? {
        if (current.elapsedMillis < previous.elapsedMillis) return null // a reboot; logged at boot
        val slept = (current.elapsedMillis - current.uptimeMillis) - (previous.elapsedMillis - previous.uptimeMillis)
        return if (slept > MIN_SLEEP_MILLIS) SleepGap(previous.wallMillis, current.wallMillis, slept) else null
    }
}

/** How a power setting looks for a screen that must stay on all day. */
enum class PowerLevel { OK, WARNING, UNKNOWN }

data class PowerStatus(
    /** Android TV 11+ "Energy saver": turns the box off after this long without a remote key press. */
    val attentiveTimeout: PowerLevel,
    val attentiveTimeoutMillis: Long?,
    /** Developer option "Stay awake" while plugged in. */
    val stayAwake: PowerLevel,
)

/** Reads the power settings; each read may be refused on some boxes (null or an exception). */
interface PowerSettingsReader {
    fun attentiveTimeoutMillis(): Long?
    fun stayOnWhilePluggedIn(): Int?
}

object PowerSettingsProbe {

    /** [energySaver]: the box may have Energy saver (Android 11+), so a timer that cannot be read is a warning. */
    fun probe(reader: PowerSettingsReader, energySaver: Boolean = false): PowerStatus {
        val attentive = runCatching { reader.attentiveTimeoutMillis() }.getOrNull()
        val stayOn = runCatching { reader.stayOnWhilePluggedIn() }.getOrNull()
        return PowerStatus(
            attentiveTimeout = when {
                attentive == null -> if (energySaver) PowerLevel.WARNING else PowerLevel.UNKNOWN
                attentive <= 0 -> PowerLevel.OK // never
                else -> PowerLevel.WARNING
            },
            attentiveTimeoutMillis = attentive,
            stayAwake = when {
                stayOn == null -> PowerLevel.UNKNOWN
                stayOn != 0 -> PowerLevel.OK
                else -> PowerLevel.WARNING
            },
        )
    }
}

/**
 * A slow drift of the whole screen against burn-in on panels showing the same layout all day: round
 * a small circle of [RADIUS_DP], one turn every [TURN_MINUTES] minutes. It is too slow to be seen:
 * the picture moves one pixel at a time, a pixel every 38 seconds at most on a 1080p screen. It never
 * jumps: a jump of the whole picture, every few minutes, reads as a fault of the layout.
 */
object PixelShift {

    const val TURN_MINUTES = 48L
    const val RADIUS_DP = 6f

    /** The offset in dp at [epochSeconds], on the circle. */
    fun offsetAt(epochSeconds: Long): Pair<Float, Float> {
        val turn = TURN_MINUTES * 60
        val angle = 2 * Math.PI * Math.floorMod(epochSeconds, turn) / turn
        return (RADIUS_DP * Math.cos(angle)).toFloat() to (RADIUS_DP * Math.sin(angle)).toFloat()
    }

    /**
     * [offsetAt] in whole pixels on a screen of [pxPerDp]: a part of a pixel would blur every letter.
     * From one second to the next it changes by one pixel at most, each way.
     */
    fun pixelsAt(epochSeconds: Long, pxPerDp: Float): Pair<Int, Int> {
        val (x, y) = offsetAt(epochSeconds)
        return Math.round(x * pxPerDp) to Math.round(y * pxPerDp)
    }
}
