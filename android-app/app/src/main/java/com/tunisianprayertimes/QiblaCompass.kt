package com.tunisianprayertimes

import android.hardware.SensorManager
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/** How far qibla guidance can rely on the compass heading. */
enum class CompassTrust {
    Good,
    NeedsCalibration,
    Interference,
}

// Heading accuracy estimated by the rotation vector sensor (event.values[4]).
internal const val HEADING_ACCURACY_WARNING_DEGREES = 30f
internal const val HEADING_ACCURACY_CLEAR_DEGREES = 20f

// Relative error of the measured field strength against the World Magnetic Model.
internal const val FIELD_DEVIATION_WARNING_RATIO = 0.25f
internal const val FIELD_DEVIATION_CLEAR_RATIO = 0.15f
internal const val FIELD_DISTURBANCE_CONFIRM_MS = 1_000L

// Screen tilt from horizontal beyond which the heading stops being usable.
internal const val TILT_WARNING_DEGREES = 60f
internal const val TILT_CLEAR_DEGREES = 50f

internal const val QIBLA_ALIGNMENT_DEGREES = 3.0
internal const val COMPASS_READING_TIMEOUT_MS = 1_000L
private const val ALIGNMENT_HOLD_MS = 800L

data class CompassTrustSample(
    /** Latest SensorManager.SENSOR_STATUS_* of the magnetometer, or null before one is reported. */
    val magnetometerAccuracy: Int?,
    /** Heading accuracy estimated by the rotation vector sensor, or null when it reports none. */
    val headingAccuracyDegrees: Float?,
    /** Magnitude of the measured magnetic field. */
    val fieldStrengthMicroTesla: Float?,
    /** Field magnitude the World Magnetic Model expects at the current location. */
    val expectedFieldStrengthMicroTesla: Float?,
)

/** Hysteresis state behind [CompassTrust]; feed every sensor update through [next]. */
data class CompassTrustState(
    val trust: CompassTrust = CompassTrust.Good,
    val headingAccuracyPoor: Boolean = false,
    val fieldDisturbed: Boolean = false,
    val fieldDeviationSinceMs: Long? = null,
) {
    fun next(sample: CompassTrustSample, nowMs: Long): CompassTrustState {
        val headingAccuracyLimit = if (headingAccuracyPoor) {
            HEADING_ACCURACY_CLEAR_DEGREES
        } else {
            HEADING_ACCURACY_WARNING_DEGREES
        }
        val nextHeadingAccuracyPoor = sample.headingAccuracyDegrees
            ?.let { accuracyDegrees -> accuracyDegrees > headingAccuracyLimit }
            ?: false

        // A fused heading and a magnetometer sample may disagree even at normal
        // field strength. That alone cannot establish magnetic interference.
        val deviation = fieldStrengthDeviationRatio(
            measuredMicroTesla = sample.fieldStrengthMicroTesla,
            expectedMicroTesla = sample.expectedFieldStrengthMicroTesla,
        )
        val nextFieldDisturbed: Boolean
        val nextFieldDeviationSinceMs: Long?
        when {
            deviation == null -> {
                nextFieldDisturbed = false
                nextFieldDeviationSinceMs = null
            }

            fieldDisturbed -> {
                nextFieldDisturbed = deviation > FIELD_DEVIATION_CLEAR_RATIO
                nextFieldDeviationSinceMs = if (nextFieldDisturbed) fieldDeviationSinceMs else null
            }

            deviation > FIELD_DEVIATION_WARNING_RATIO -> {
                // A passing spike (a car, a speaker) should not raise the warning.
                val deviationSinceMs = fieldDeviationSinceMs ?: nowMs
                nextFieldDisturbed = nowMs - deviationSinceMs >= FIELD_DISTURBANCE_CONFIRM_MS
                nextFieldDeviationSinceMs = deviationSinceMs
            }

            else -> {
                nextFieldDisturbed = false
                nextFieldDeviationSinceMs = null
            }
        }

        val nextTrust = when {
            nextFieldDisturbed -> CompassTrust.Interference
            isMagnetometerUncalibrated(sample.magnetometerAccuracy) || nextHeadingAccuracyPoor ->
                CompassTrust.NeedsCalibration
            else -> CompassTrust.Good
        }
        return CompassTrustState(
            trust = nextTrust,
            headingAccuracyPoor = nextHeadingAccuracyPoor,
            fieldDisturbed = nextFieldDisturbed,
            fieldDeviationSinceMs = nextFieldDeviationSinceMs,
        )
    }
}

/** MEDIUM is a normal resting state for many magnetometers. */
internal fun isMagnetometerUncalibrated(accuracy: Int?): Boolean {
    return accuracy == SensorManager.SENSOR_STATUS_UNRELIABLE ||
        accuracy == SensorManager.SENSOR_STATUS_NO_CONTACT ||
        accuracy == SensorManager.SENSOR_STATUS_ACCURACY_LOW
}

internal fun fieldStrengthDeviationRatio(measuredMicroTesla: Float?, expectedMicroTesla: Float?): Float? {
    if (measuredMicroTesla == null || expectedMicroTesla == null) return null
    if (!measuredMicroTesla.isFinite() || !expectedMicroTesla.isFinite() || expectedMicroTesla <= 0f) return null
    return abs(measuredMicroTesla / expectedMicroTesla - 1f)
}

/**
 * Android's unremapped rotation matrix takes device axes to magnetic east, north and up.
 * The expected field in that frame is (0, horizontal, -down). Comparing all three axes
 * catches a wrong dip or a fused heading at odds with the magnetometer even when the
 * strength looks normal. Use this only to qualify alignment, never to stop the dial
 * or diagnose interference. A bias shared by both sensors can still go undetected.
 */
internal fun fieldVectorDeviationRatio(
    rotationMatrix: FloatArray,
    magneticMicroTesla: FloatArray,
    expected: GeomagneticFieldValues,
): Float? {
    val total = expected.totalIntensityNanoTesla / 1_000.0
    if (!total.isFinite() || total <= 0.0) return null
    fun project(row: Int): Double =
        (rotationMatrix[row] * magneticMicroTesla[0] +
            rotationMatrix[row + 1] * magneticMicroTesla[1] +
            rotationMatrix[row + 2] * magneticMicroTesla[2]).toDouble()

    val horizontal = expected.horizontalIntensityNanoTesla / 1_000.0
    val east = project(0)
    val north = project(3) - horizontal
    val up = project(6) + total * sin(Math.toRadians(expected.inclinationDegrees))
    val horizontalErrorSquared = east * east + north * north
    val totalError = sqrt(horizontalErrorSquared + up * up) / total
    // Only the horizontal component sets north. A strong vertical field can otherwise
    // hide even a 30° disagreement between the compass and the magnetic reading.
    val horizontalError = if (horizontal > 0) sqrt(horizontalErrorSquared) / horizontal else 0.0
    return maxOf(totalError, horizontalError).toFloat().takeIf { it.isFinite() }
}

internal fun withinQiblaTolerance(turnDegrees: Double): Boolean =
    abs(turnDegrees) <= QIBLA_ALIGNMENT_DEGREES

/** One continuous stream in one screen orientation. Only new headings advance the hold. */
internal class CompassHeadingFilter {
    var degrees: Double = 0.0
        private set
    var settledOnTarget: Boolean = false
        private set
    private var lastSampleMs: Long? = null
    private var previousLargeDelta = false
    private var onTargetSinceMs: Long? = null
    private var previousRawOutside = false
    private var lastTarget: Double? = null

    fun update(rawDegrees: Double, sampleMs: Long, targetDegrees: Double) {
        val previousMs = lastSampleMs
        if (!rawDegrees.isFinite() || (previousMs != null && sampleMs <= previousMs)) return
        lastSampleMs = sampleMs
        val restart = previousMs == null || sampleMs - previousMs >= COMPASS_READING_TIMEOUT_MS
        if (restart) {
            degrees = rawDegrees
            previousLargeDelta = false
        } else {
            // Follow deliberate turns faster than small corrections, at any sensor rate.
            val delta = shortestSignedAngleDegrees(degrees, rawDegrees)
            val largeDelta = abs(delta) > QIBLA_ALIGNMENT_DEGREES
            val timeConstantMs = if (largeDelta && previousLargeDelta) 100.0 else 330.0
            previousLargeDelta = largeDelta
            val weight = 1.0 - exp(-(sampleMs - previousMs) / timeConstantMs)
            degrees = normalizeDegrees(degrees + weight * delta)
        }

        // Moving from 2° left to 2° right stays on target. Conversely, time spent still
        // just outside the target must never count towards confirming a new direction.
        if (restart || lastTarget != targetDegrees) {
            onTargetSinceMs = null
            settledOnTarget = false
        }
        lastTarget = targetDegrees
        val rawTurn = shortestSignedAngleDegrees(rawDegrees, targetDegrees)
        val rawOutside = !withinQiblaTolerance(rawTurn)
        val dialOnTarget = withinQiblaTolerance(shortestSignedAngleDegrees(degrees, targetDegrees))
        // Tolerate a single small outlier while the dial is still inside the band.
        // A real turn can leave the band before smoothing catches up.
        if (!dialOnTarget || (rawOutside && previousRawOutside) || abs(rawTurn) > 2 * QIBLA_ALIGNMENT_DEGREES) {
            onTargetSinceMs = null
            settledOnTarget = false
        } else if (!rawOutside) {
            val since = onTargetSinceMs ?: sampleMs
            onTargetSinceMs = since
            settledOnTarget = sampleMs - since >= ALIGNMENT_HOLD_MS
        }
        previousRawOutside = rawOutside
    }
}

/** The rotation vector's values[4] is its estimated heading accuracy in radians, or -1 when unknown. */
fun headingAccuracyDegreesFromRotationVector(values: FloatArray): Float? {
    val accuracyRadians = values.getOrNull(4) ?: return null
    if (!accuracyRadians.isFinite() || accuracyRadians <= 0f) return null
    return Math.toDegrees(accuracyRadians.toDouble()).toFloat()
}

/** Angle between the screen and the horizontal: 0° lying flat face up, 90° upright. */
fun screenTiltDegrees(rotationMatrix: FloatArray): Float {
    // rotationMatrix[8] is the vertical component of the axis pointing out of the screen.
    val verticalComponent = rotationMatrix[8].coerceIn(-1f, 1f)
    return Math.toDegrees(acos(verticalComponent.toDouble())).toFloat()
}

/** Tilt check with hysteresis, so the warning does not flicker around the threshold. */
fun isPhoneTooTilted(tiltDegrees: Float, wasTooTilted: Boolean): Boolean {
    return tiltDegrees > if (wasTooTilted) TILT_CLEAR_DEGREES else TILT_WARNING_DEGREES
}
