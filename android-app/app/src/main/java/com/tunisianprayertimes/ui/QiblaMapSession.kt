package com.tunisianprayertimes.ui

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import android.view.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.tunisianprayertimes.CompassState
import com.tunisianprayertimes.MapOffset
import com.tunisianprayertimes.QIBLA_ALIGNMENT_DEGREES
import com.tunisianprayertimes.QIBLA_GYRO_GAP_MS
import com.tunisianprayertimes.QiblaFacade
import com.tunisianprayertimes.QiblaHeadingReference
import com.tunisianprayertimes.QiblaMapPoint
import com.tunisianprayertimes.ScreenAzimuth
import com.tunisianprayertimes.locationBearingUncertaintyDegrees
import com.tunisianprayertimes.normalizeDegrees
import com.tunisianprayertimes.pickQiblaWall
import com.tunisianprayertimes.qiblaMapAngle
import com.tunisianprayertimes.qiblaWallSegment
import com.tunisianprayertimes.screenTiltDegrees
import com.tunisianprayertimes.trueMapAngle
import net.sf.geographiclib.Geodesic

internal enum class QiblaMapTool { View, Position, Walls, Align }
internal enum class QiblaGyroStatus { Starting, Ready, Tilted, Unavailable }
internal enum class QiblaSight { Landmark, Wall, Manual }
internal enum class QiblaWallHint { Miss, TooShort, ThroughPin }

/** Only lives while this Qibla card is open. No room coordinates or corrections in preferences. */
@Stable
internal class QiblaMapSession {
    var visible by mutableStateOf(false)
        private set
    var tool by mutableStateOf(QiblaMapTool.View)
        private set
    var pin by mutableStateOf<QiblaMapPoint?>(null)
        private set
    var locating by mutableStateOf(false)
        private set
    var previewPin by mutableStateOf<QiblaMapPoint?>(null)
    var pendingLandmark by mutableStateOf<QiblaMapPoint?>(null)
        private set
    var zoom by mutableStateOf<Double?>(null)
    private var savedZoom: Double? = null
    private var beforeWallZoom: Double? = null
    private var resumeWalls = false
    private var savedRotation by mutableDoubleStateOf(0.0)
    var rotation by mutableDoubleStateOf(0.0)
        private set
    var sight by mutableStateOf<QiblaSight?>(null)
        private set
    var selectedWall by mutableStateOf<QiblaFacade?>(null)
        private set
    val previewingWall get() = tool == QiblaMapTool.Align && sight == QiblaSight.Wall
    var drawingWall by mutableStateOf(false)
        private set
    var wallStart by mutableStateOf<MapOffset?>(null)
        private set
    var wallHint by mutableStateOf<QiblaWallHint?>(null)
        private set
    var landmarkDistance by mutableStateOf<Double?>(null)
        private set
    var corrected by mutableStateOf<CompassState?>(null)
        private set
    var expired by mutableStateOf(false)
        private set
    var staticDirection by mutableStateOf(false)
        private set
    var gyroStatus by mutableStateOf(QiblaGyroStatus.Starting)
        private set
    private val reference = QiblaHeadingReference()
    val tracking get() = corrected != null
    val needsGyro get() = tool == QiblaMapTool.Align || tracking
    val canChoosePin get() = tool == QiblaMapTool.Position && (zoom ?: 0.0) >= 15.0 && previewPin?.canDisplay == true
    val canConfirm get() = tool == QiblaMapTool.Align && sight != null &&
        (gyroStatus == QiblaGyroStatus.Ready || gyroStatus == QiblaGyroStatus.Unavailable)

    fun showMap(show: Boolean) {
        if (visible == show) return
        cancelEdit()
        visible = show
    }

    fun editPosition() {
        if (previewingWall) chooseWall()
        val fromWalls = tool == QiblaMapTool.Walls
        if (!fromWalls) cancelEdit() else clearWallDraft()
        resumeWalls = fromWalls
        locating = false
        pendingLandmark = null
        savedZoom = zoom
        previewPin = null
        tool = QiblaMapTool.Position
    }

    fun applyPin() {
        if (!canChoosePin) return
        val chosen = previewPin ?: return
        val landmark = pendingLandmark
        val returnToWalls = resumeWalls
        resumeWalls = false
        locating = false
        pin = chosen
        previewPin = null
        pendingLandmark = null
        tool = QiblaMapTool.View
        resetNorth()
        if (returnToWalls) chooseWall()
        if (landmark != null) selectLandmark(chosen, landmark, null)
    }

    fun requestLocation() {
        if (tool == QiblaMapTool.Walls) clearWallDraft() else cancelEdit()
        locating = true
    }

    fun finishLocation(found: Boolean) {
        if (!locating) return
        locating = false
        if (found) {
            val returnToWalls = tool == QiblaMapTool.Walls
            clearPin()
            if (returnToWalls) chooseWall()
        }
    }

    fun clearPin() {
        cancelEdit()
        locating = false
        pin = null
        zoom = null
        resetNorth()
    }

    fun startAlignment() {
        if (tool == QiblaMapTool.Align) return
        cancelEdit()
        locating = false
        clearTracking()
        savedRotation = rotation
        clearSight()
        tool = QiblaMapTool.Align
    }

    private fun clearSight() {
        sight = null
        selectedWall = null
        landmarkDistance = null
    }

    fun rotateTo(angle: Double) {
        if (!angle.isFinite() || tool != QiblaMapTool.Align) return
        rotation = normalizeDegrees(angle)
        sight = QiblaSight.Manual
        selectedWall = null
        landmarkDistance = null
    }

    fun faceLandmark(angle: Double, distance: Double) {
        if (!angle.isFinite() || !distance.isFinite() || distance <= 0.0) return
        startAlignment()
        rotateTo(angle)
        sight = QiblaSight.Landmark
        landmarkDistance = distance
    }

    fun selectLandmark(origin: QiblaMapPoint, landmark: QiblaMapPoint, accuracyMeters: Float?) {
        if (!origin.canDisplay || !landmark.canDisplay) return
        val line = Geodesic.WGS84.Inverse(
            origin.latitude, origin.longitude, landmark.latitude, landmark.longitude,
        )
        // A city centre can be good enough for the bearing to Mecca, yet a few
        // metres of indoor location error can put a nearby landmark on the wrong side.
        val uncertainty = locationBearingUncertaintyDegrees(line.s12, accuracyMeters)
        if (pin == null && (uncertainty == null || uncertainty > QIBLA_ALIGNMENT_DEGREES)) {
            editPosition()
            pendingLandmark = landmark
        } else if (line.s12 > 1.0) {
            faceLandmark(qiblaMapAngle(line.azi1, origin.latitude), line.s12)
        } else {
            startAlignment()
        }
    }

    fun chooseWall() {
        if (previewingWall || tool == QiblaMapTool.Walls || (tracking && sight == QiblaSight.Wall)) {
            rotation = savedRotation
        } else {
            cancelEdit()
            locating = false
            savedRotation = rotation
            beforeWallZoom = zoom
        }
        clearTracking()
        clearSight()
        clearWallDraft()
        tool = QiblaMapTool.Walls
    }

    fun drawWall() {
        if (tool != QiblaMapTool.Walls) return
        clearWallDraft()
        drawingWall = true
    }

    fun clearWallDraft() {
        drawingWall = false
        wallStart = null
        wallHint = null
    }

    fun wallTap(position: MapOffset, walls: List<QiblaFacade>, metersPerDp: Double, latitude: Double) {
        if (tool != QiblaMapTool.Walls || !position.x.isFinite() || !position.y.isFinite()) return
        wallHint = null
        if (!drawingWall) {
            if (walls.isEmpty()) return
            val wall = pickQiblaWall(walls, position, metersPerDp)
            if (wall == null) wallHint = QiblaWallHint.Miss else faceWall(wall, latitude)
            return
        }
        val start = wallStart
        if (start == null) {
            wallStart = position
            return
        }
        if (start.distanceTo(position) < maxOf(1.0, 40 * metersPerDp)) {
            wallHint = QiblaWallHint.TooShort
            return
        }
        val wall = qiblaWallSegment(start, position)
        if (wall == null || wall.distance < 5 * metersPerDp) wallHint = QiblaWallHint.ThroughPin
        else faceWall(wall, latitude)
    }

    fun faceWall(facade: QiblaFacade, latitude: Double) {
        if (tool != QiblaMapTool.Walls) return
        locating = false
        clearWallDraft()
        tool = QiblaMapTool.Align
        rotateTo(qiblaMapAngle(facade.trueFacing(latitude), latitude))
        sight = QiblaSight.Wall
        selectedWall = facade
    }

    fun stepBack() {
        when {
            previewingWall -> chooseWall()
            tool == QiblaMapTool.Position && resumeWalls -> {
                previewPin = null
                zoom = savedZoom
                resumeWalls = false
                tool = QiblaMapTool.Walls
            }
            tool == QiblaMapTool.Walls && wallStart != null -> {
                wallStart = null
                wallHint = null
            }
            tool == QiblaMapTool.Walls && drawingWall -> clearWallDraft()
            else -> cancelEdit()
        }
    }

    fun resetNorth() {
        clearTracking()
        staticDirection = false
        clearSight()
        rotation = 0.0
        savedRotation = 0.0
    }

    fun cancelEdit() {
        when (tool) {
            QiblaMapTool.Align, QiblaMapTool.Walls -> {
                if (previewingWall || tool == QiblaMapTool.Walls) zoom = beforeWallZoom
                rotation = savedRotation
                clearWallDraft()
                clearSight()
                clearTracking()
            }
            QiblaMapTool.Position -> {
                previewPin = null
                pendingLandmark = null
                zoom = if (resumeWalls) beforeWallZoom else savedZoom
                resumeWalls = false
            }
            QiblaMapTool.View -> Unit
        }
        tool = QiblaMapTool.View
    }

    fun confirmDirection(latitude: Double, target: Double, nowMs: Long, displayRotation: Int): Boolean {
        if (!canConfirm || !latitude.isFinite() || !target.isFinite()) return false
        if (gyroStatus != QiblaGyroStatus.Unavailable) {
            // The map's top now points along the user's sight line, in true north.
            val trueHeading = trueMapAngle(rotation, latitude)
            if (!reference.anchor(trueHeading, target, nowMs, displayRotation)) return false
            corrected = reference.heading
        }
        staticDirection = corrected == null
        tool = QiblaMapTool.View
        return true
    }

    fun clearTracking(notify: Boolean = false) {
        expired = notify && tracking
        if (expired) staticDirection = true
        corrected = null
        reference.reset()
        gyroStatus = QiblaGyroStatus.Starting
    }

    fun gyroUnavailable() {
        clearTracking(notify = true)
        gyroStatus = QiblaGyroStatus.Unavailable
    }

    fun gyroUpdate(yaw: Double, tilt: Float, time: Long, displayRotation: Int, target: Double) {
        if (!needsGyro) return
        reference.sample(yaw, tilt, time, displayRotation, target)
        if (tracking && !reference.active) {
            clearTracking(notify = true)
            return
        }
        gyroStatus = when {
            reference.tilted -> QiblaGyroStatus.Tilted
            reference.canAnchor(time, displayRotation) -> QiblaGyroStatus.Ready
            else -> QiblaGyroStatus.Starting
        }
        corrected = reference.heading
    }

    fun expiresAtMs() = reference.expiresAtMs()
}

/** Game rotation vectors have no north reference. Register only for a deliberate alignment. */
@Composable
internal fun ObserveQiblaReference(session: QiblaMapSession, bearing: Double?) {
    val context = LocalContext.current
    val view = LocalView.current
    val target by rememberUpdatedState(bearing)
    val manager = remember(context) { context.getSystemService(Context.SENSOR_SERVICE) as SensorManager }
    val enabled = session.needsGyro && bearing != null
    LifecycleResumeEffect(session, view, enabled) {
        val sensor = if (enabled) manager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR) else null
        val start = SystemClock.elapsedRealtime()
        val listener = object : SensorEventListener, Runnable {
            val matrix = FloatArray(9)
            val azimuth = ScreenAzimuth()
            var disposed = false

            override fun onSensorChanged(event: SensorEvent) {
                val qibla = target ?: return
                if (disposed || event.sensor.type != Sensor.TYPE_GAME_ROTATION_VECTOR) return
                val now = SystemClock.elapsedRealtime()
                val time = (event.timestamp / 1_000_000L).coerceAtMost(now)
                if (time < start || now - time >= QIBLA_GYRO_GAP_MS) return
                val v = event.values
                if (v.size < 3 || (0..2).any { !v[it].isFinite() } ||
                    (v.size >= 4 && (!v[3].isFinite() || (0..3).all { v[it] == 0f }))
                ) return
                SensorManager.getRotationMatrixFromVector(matrix, v)
                val display = view.display?.rotation ?: Surface.ROTATION_0
                session.gyroUpdate(azimuth.degrees(matrix, display), screenTiltDegrees(matrix), time, display, qibla)
            }

            override fun run() {
                if (disposed) return
                val now = SystemClock.elapsedRealtime()
                val expiry = session.expiresAtMs() ?: (start + 1_500L)
                if (now < expiry) {
                    view.postDelayed(this, expiry - now)
                } else {
                    // A late sample must not revive an unwatched registration.
                    disposed = true
                    manager.unregisterListener(this)
                    session.gyroUnavailable()
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (enabled) {
            if (sensor != null && manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)) {
                view.postDelayed(listener, QIBLA_GYRO_GAP_MS)
            } else session.gyroUnavailable()
        }
        onPauseOrDispose {
            listener.disposed = true
            if (enabled) {
                view.removeCallbacks(listener)
                manager.unregisterListener(listener)
                if (session.needsGyro) session.clearTracking(notify = true)
            }
        }
    }
}
