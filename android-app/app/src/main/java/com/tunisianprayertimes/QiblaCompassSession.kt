package com.tunisianprayertimes

import android.hardware.Sensor
import android.hardware.SensorManager
import android.view.Surface
import kotlin.math.abs
import kotlin.math.sqrt

// Allow two nominal UI-rate sensor intervals, without comparing different poses during a turn.
private const val MAX_PAIR_SKEW_MS = 150L

internal data class CompassState(
    val hasCompass: Boolean,
    val headingDegrees: Double? = null,
    val isTooTilted: Boolean = false,
    val trust: CompassTrust = CompassTrust.Good,
    val settledOnTarget: Boolean = false,
    val isApproximate: Boolean = false,
)

/** All samples, filters and confidence history belong to a single foreground registration. */
internal class QiblaCompassSession {
    // In order of preference. The streams share a clock but can have different delivery latencies.
    private enum class Source { Rotation, Geomagnetic, Manual }

    private val gravity = FloatArray(3)
    private val magnetic = FloatArray(3)
    private val matrix = FloatArray(9)
    private val azimuth = ScreenAzimuth()
    private var gravityMs: Long? = null
    private var magneticMs: Long? = null
    private var magneticAccuracy: Int? = null
    private var source: Source? = null
    private var rotation = Surface.ROTATION_0
    private var tooTilted = false
    private var trust = CompassTrustState()
    private var filter: CompassHeadingFilter? = null
    var lastHeadingMs: Long? = null
        private set

    /** Returns null for a supporting sensor event that does not supply a new heading. */
    fun update(
        sensorType: Int,
        values: FloatArray,
        accuracy: Int,
        sampleMs: Long,
        displayRotation: Int,
        magneticTargetDegrees: Double,
        expectedField: GeomagneticFieldValues?,
    ): CompassState? {
        if (values.size < 3 || (0..2).any { !values[it].isFinite() }) return null
        val candidate = when (sensorType) {
            Sensor.TYPE_ROTATION_VECTOR -> Source.Rotation
            Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR -> Source.Geomagnetic
            Sensor.TYPE_ACCELEROMETER -> {
                if (gravityMs?.let { sampleMs <= it } == true) return null
                values.copyInto(gravity, endIndex = 3)
                gravityMs = sampleMs
                Source.Manual
            }
            Sensor.TYPE_MAGNETIC_FIELD -> {
                if (magneticMs?.let { sampleMs <= it } == true) return null
                values.copyInto(magnetic, endIndex = 3)
                magneticMs = sampleMs
                magneticAccuracy = accuracy
                Source.Manual
            }
            else -> return null
        }

        // Prefer the gyroscope-assisted rotation vector only while it is actually updating.
        // Never advance the heading filter again just because another sensor fired.
        val previousMs = lastHeadingMs
        val fresh = previousMs != null && sampleMs - previousMs < COMPASS_READING_TIMEOUT_MS
        val active = source
        if (fresh && active != null) {
            if (candidate > active || (candidate == active && sampleMs <= previousMs)) return null
            // A fused event can arrive just behind a newer raw magnetometer event.
            if (previousMs - sampleMs > MAX_PAIR_SKEW_MS) return null
        }
        val headingAccuracy = if (candidate == Source.Manual) {
            val gravityTime = gravityMs ?: return null
            val magneticTime = magneticMs ?: return null
            if (abs(gravityTime - magneticTime) > MAX_PAIR_SKEW_MS) return null
            if (!SensorManager.getRotationMatrix(matrix, null, gravity, magnetic)) return null
            null
        } else {
            if (values.size >= 4 && (!values[3].isFinite() || (0..3).all { values[it] == 0f })) return null
            SensorManager.getRotationMatrixFromVector(matrix, values)
            headingAccuracyDegreesFromRotationVector(values)
        }
        val rawHeading = azimuth.degrees(matrix, displayRotation)
        if (!rawHeading.isFinite() || !matrix[8].isFinite()) return null

        if (!fresh || candidate != active) {
            filter = null
            trust = CompassTrustState()
            tooTilted = false
        }
        if (rotation != displayRotation) filter = null
        lastHeadingMs = sampleMs
        source = candidate
        rotation = displayRotation
        tooTilted = isPhoneTooTilted(screenTiltDegrees(matrix), tooTilted)

        val fieldAge = magneticMs?.let { abs(sampleMs - it) }
        val hasField = fieldAge != null && fieldAge < COMPASS_READING_TIMEOUT_MS
        // Even a small time offset between sensors can look like a field error in a
        // fast turn. Check strength alone until the heading catches up with the phone.
        val turning = filter?.let { abs(shortestSignedAngleDegrees(it.degrees, rawHeading)) > QIBLA_ALIGNMENT_DEGREES } == true
        val vectorDeviation = if (!tooTilted && !turning && fieldAge != null &&
            fieldAge <= MAX_PAIR_SKEW_MS && expectedField != null
        ) {
            fieldVectorDeviationRatio(matrix, magnetic, expectedField)
        } else null
        val wasTrusted = trust.trust == CompassTrust.Good
        trust = trust.next(
            CompassTrustSample(
                magnetometerAccuracy = magneticAccuracy.takeIf { hasField },
                headingAccuracyDegrees = headingAccuracy,
                fieldStrengthMicroTesla = if (hasField) {
                    sqrt(magnetic[0] * magnetic[0] + magnetic[1] * magnetic[1] + magnetic[2] * magnetic[2])
                } else null,
                expectedFieldStrengthMicroTesla = expectedField?.totalIntensityNanoTesla?.div(1_000.0)?.toFloat(),
            ),
            sampleMs,
        )

        if (tooTilted) {
            filter = null
            return CompassState(hasCompass = true, isTooTilted = true, trust = trust.trust)
        }
        // Keep a fresh, finite heading visible with a warning. On recovery, start
        // the settling window again without blending in low-confidence headings.
        if (!wasTrusted && trust.trust == CompassTrust.Good) filter = null
        val heading = filter ?: CompassHeadingFilter().also { filter = it }
        heading.update(rawHeading, sampleMs, magneticTargetDegrees)
        // Some phones report -1 instead of a heading error. Require a paired
        // field check for the checkmark, without changing the turn instruction
        // each time the filter skips the vector comparison during movement.
        val uncertainHeading = if (headingAccuracy != null) {
            headingAccuracy > QIBLA_ALIGNMENT_DEGREES
        } else {
            !hasField || (heading.settledOnTarget && vectorDeviation == null)
        }
        return CompassState(
            hasCompass = true,
            headingDegrees = heading.degrees,
            trust = trust.trust,
            settledOnTarget = heading.settledOnTarget,
            isApproximate = uncertainHeading || trust.trust != CompassTrust.Good ||
                trust.fieldDeviationSinceMs != null ||
                (vectorDeviation != null && vectorDeviation > FIELD_DEVIATION_CLEAR_RATIO),
        )
    }
}

/** Both the magnetic and the relative rotation vector must use the visible top of the screen. */
internal class ScreenAzimuth {
    private val adjusted = FloatArray(9)
    private val orientation = FloatArray(3)

    fun degrees(matrix: FloatArray, displayRotation: Int): Double {
        when (displayRotation) {
            Surface.ROTATION_90 ->
                SensorManager.remapCoordinateSystem(matrix, SensorManager.AXIS_Y, SensorManager.AXIS_MINUS_X, adjusted)
            Surface.ROTATION_180 ->
                SensorManager.remapCoordinateSystem(matrix, SensorManager.AXIS_MINUS_X, SensorManager.AXIS_MINUS_Y, adjusted)
            Surface.ROTATION_270 ->
                SensorManager.remapCoordinateSystem(matrix, SensorManager.AXIS_MINUS_Y, SensorManager.AXIS_X, adjusted)
            else -> return headingOf(matrix)
        }
        return headingOf(adjusted)
    }

    private fun headingOf(rotationMatrix: FloatArray): Double {
        SensorManager.getOrientation(rotationMatrix, orientation)
        return normalizeDegrees(Math.toDegrees(orientation[0].toDouble()))
    }
}
