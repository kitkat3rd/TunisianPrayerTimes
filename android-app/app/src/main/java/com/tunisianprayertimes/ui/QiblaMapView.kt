package com.tunisianprayertimes.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PointF
import android.graphics.RectF
import android.view.MotionEvent
import android.view.ViewConfiguration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.tunisianprayertimes.KAABA_LATITUDE
import com.tunisianprayertimes.KAABA_LONGITUDE
import com.tunisianprayertimes.MapOffset
import com.tunisianprayertimes.MapViewLifecycle
import com.tunisianprayertimes.OPEN_FREE_MAP_STYLE
import com.tunisianprayertimes.QiblaBuilding
import com.tunisianprayertimes.QiblaFacade
import com.tunisianprayertimes.QiblaMapPoint
import com.tunisianprayertimes.exteriorQiblaWalls
import com.tunisianprayertimes.mapTouchAngle
import com.tunisianprayertimes.openFreeMapOptions
import com.tunisianprayertimes.shortestSignedAngleDegrees
import kotlinx.coroutines.delay
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.PropertyFactory.fillColor
import org.maplibre.android.style.layers.PropertyFactory.fillOutlineColor
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.geojson.MultiPolygon
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.log2
import kotlin.math.sin

internal enum class QiblaMapLoad { Loading, Ready, Failed }

internal data class QiblaWallResult(val origin: QiblaMapPoint, val walls: List<QiblaFacade>)

/** Screen coordinates from the native map. The overlay never controls the basemap with magnetic readings. */
internal class QiblaViewport {
    var load by mutableStateOf(QiblaMapLoad.Loading)
    // A null result is still loading. Only a completed query can report an empty building.
    var wallResult by mutableStateOf<QiblaWallResult?>(null)
    fun wallsAt(origin: QiblaMapPoint?) = wallResult?.takeIf { it.origin == origin }?.walls
    var wallDrag by mutableStateOf<Pair<MapOffset, MapOffset>?>(null)
    var kaabaOffset by mutableStateOf<Offset?>(null)
    var landmarkOffset by mutableStateOf<Offset?>(null)
    var turningByHand by mutableStateOf(false)
    var metersPerPixel by mutableDoubleStateOf(0.0)
    var zoomBy: (Double) -> Unit = {}
}

@Composable
internal fun QiblaBaseMap(
    session: QiblaMapSession,
    origin: QiblaMapPoint?,
    initialZoom: Double,
    allowAlignment: Boolean,
    accuracyMeters: Float?,
    rotation: Double,
    viewport: QiblaViewport,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val view = remember(context, owner, viewport) {
        try {
            QiblaNativeMap(context, session, viewport, origin, initialZoom)
        } catch (_: LinkageError) {
            null // MapLibre's native renderer is unavailable on this device.
        } catch (_: RuntimeException) {
            null
        }
    }
    LaunchedEffect(viewport, view, viewport.load) {
        if (viewport.load != QiblaMapLoad.Loading) return@LaunchedEffect
        if (view != null) {
            // Cached streets still work with no network. Only wait for a
            // slower download if the renderer actually has a connection.
            delay(3_000)
            if (MapLibre.isConnected() != false) delay(12_000)
        }
        if (viewport.load == QiblaMapLoad.Loading) viewport.load = QiblaMapLoad.Failed
    }
    if (view == null) return
    MapViewLifecycle(view)
    DisposableEffect(view) {
        viewport.zoomBy = view::zoomBy
        onDispose { viewport.zoomBy = {} }
    }
    AndroidView(factory = { view }, modifier = modifier) {
        it.allowAlignment = allowAlignment
        it.accuracyMeters = accuracyMeters
        it.sync(origin, initialZoom, session.tool, rotation)
    }
}

private fun QiblaMapPoint.latLng() = LatLng(latitude, longitude)

// Instantiated only by AndroidView with a live session. It is never inflated from XML.
@SuppressLint("ViewConstructor")
private class QiblaNativeMap(
    context: Context,
    private val session: QiblaMapSession,
    private val viewport: QiblaViewport,
    initialPoint: QiblaMapPoint?,
    initialZoom: Double,
) : MapView(
    context,
    openFreeMapOptions(context, initialPoint?.latLng() ?: LatLng(0.0, 0.0), session.zoom ?: initialZoom)
        .tiltGesturesEnabled(false).rotateGesturesEnabled(false).compassEnabled(false)
        .quickZoomGesturesEnabled(false).maxZoomPreference(21.0),
) {
    private var map: MapLibreMap? = null
    private var styled = false
    private var closed = false
    private var point = initialPoint
    private var defaultZoom = initialZoom
    private var mode: QiblaMapTool? = null
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var previousAngle: Double? = null
    private var ignoreGesture = false
    private var dragging = false
    private var placingPinOnDown = false
    var allowAlignment = false
    var accuracyMeters: Float? = null
    private var wallsZoom: Double? = null
    private var focusingBuilding = false

    init {
        onCreate(null)
        addOnDidFailLoadingMapListener {
            if (!closed) viewport.load = QiblaMapLoad.Failed
        }
        addOnDidFinishRenderingFrameListener { full: Boolean, _: Double, _: Double ->
            if (!closed && full && styled) {
                if (viewport.load == QiblaMapLoad.Loading) {
                    viewport.load = QiblaMapLoad.Ready
                    readCamera()
                }
                findWalls()
            }
        }
        addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            setPivot()
            if (styled) readCamera()
        }
        getMapAsync { ready ->
            if (closed) return@getMapAsync
            map = ready
            ready.uiSettings.isRotateVelocityAnimationEnabled = false
            ready.uiSettings.isScaleVelocityAnimationEnabled = false
            ready.addOnCameraMoveListener { readCamera() }
            ready.addOnCameraIdleListener { readCamera() }
            ready.addOnMapClickListener { tapped ->
                if (!closed && placingPinOnDown && mode == QiblaMapTool.Position) {
                    ready.moveCamera(CameraUpdateFactory.newLatLng(tapped))
                    true
                } else false
            }
            sync(point, defaultZoom, session.tool, session.rotation)
            ready.setStyle(Style.Builder().fromUri(OPEN_FREE_MAP_STYLE)) { style ->
                if (closed) return@setStyle
                style.getLayerAs<FillLayer>("building")?.setProperties(
                    fillColor("#DFD6CA"), fillOutlineColor("#B7AB9D"),
                )
                style.getLayerAs<FillLayer>("water")?.setProperties(fillColor("#A4D7EA"))
                // The park layer also contains protected urban districts, including
                // the Medina of Tunis. Only colour explicit grass and woodland green.
                style.getLayerAs<FillLayer>("landcover_wood")?.setProperties(fillColor("#BADAB6"))
                // In the default style the path and the protected district behind it
                // are both light grey, making pedestrian streets nearly disappear.
                style.getLayerAs<LineLayer>("highway_path")?.setProperties(lineColor("#BBB9AC"))
                if (style.getSource("openmaptiles") != null && style.getLayer("water") != null) {
                    val lawns = FillLayer("qibla-lawns", "openmaptiles").withSourceLayer("landcover")
                        .withFilter(Expression.eq(Expression.get("class"), Expression.literal("grass")))
                        .withProperties(fillColor("#C4E1BE"))
                    style.addLayerBelow(lawns, "water")
                }
                styled = true
            }
        }
    }

    override fun onDestroy() {
        closed = true
        map = null
        super.onDestroy()
    }

    fun sync(origin: QiblaMapPoint?, initialZoom: Double, tool: QiblaMapTool, rotation: Double) {
        val moved = point != origin
        point = origin
        defaultZoom = initialZoom
        val ready = map ?: return
        val editing = tool == QiblaMapTool.Position
        val modeChanged = mode != tool
        val previous = mode
        mode = tool
        if (focusingBuilding && (modeChanged || moved)) ready.cancelTransitions()
        if (modeChanged || moved) {
            ready.uiSettings.isScrollGesturesEnabled = editing
            ready.uiSettings.isDoubleTapGesturesEnabled = editing
            ready.setMinZoomPreference(if (editing || origin == null) 1.0 else 12.0)
            setPivot()
        }
        // While the pin is being placed, a late GPS fix must not take the map from the user.
        val enteringWalls = modeChanged && tool == QiblaMapTool.Walls
        val focus = !editing && (previous == null || previous == QiblaMapTool.Position || moved ||
            session.zoom == null || enteringWalls || (previous == QiblaMapTool.Walls && modeChanged))
        val current = ready.cameraPosition
        if (focus || abs(shortestSignedAngleDegrees(current.bearing, rotation)) > 0.001) {
            val camera = CameraPosition.Builder(current).bearing(rotation).tilt(0.0)
            if (focus) {
                val resetZoom = moved && session.pin == null
                var zoom = if (resetZoom) defaultZoom else session.zoom ?: defaultZoom
                // A city or neighbourhood view makes adjacent walls too small to choose.
                if (tool == QiblaMapTool.Walls && previous != QiblaMapTool.Align) zoom = maxOf(zoom, 18.0)
                if (tool == QiblaMapTool.Align) {
                    // A wall drawn at the corner of the map (or a landmark
                    // after moving the pin) should still be visible at the top.
                    val distance = session.selectedWall?.distanceTo(MapOffset(0.0, 0.0))
                        ?: session.landmarkDistance ?: 0.0
                    val room = (height / 2f - 18f * resources.displayMetrics.density) * viewport.metersPerPixel
                    if (room > 0 && distance > room) zoom += log2(room / distance)
                }
                camera.target(origin?.latLng() ?: LatLng(0.0, 0.0)).zoom(zoom)
            }
            val destination = camera.build()
            val update = CameraUpdateFactory.newCameraPosition(destination)
            if (enteringWalls && previous == QiblaMapTool.View && destination.zoom > current.zoom + .5) {
                // Show the trip from the street to the building so its surroundings
                // remain recognizable. Do not query outlines in intermediate zooms.
                focusingBuilding = true
                ready.easeCamera(update, 420, object : MapLibreMap.CancelableCallback {
                    override fun onCancel() = done()
                    override fun onFinish() = done()
                    private fun done() {
                        focusingBuilding = false
                        if (!closed && mode == QiblaMapTool.Walls) {
                            readCamera()
                            ready.triggerRepaint()
                        }
                    }
                })
            } else {
                ready.moveCamera(update)
            }
        }
        if (modeChanged || moved) {
            wallsZoom = null
            // Edges are relative to the pin, so the very same edges remain valid
            // throughout a return from the phone preview, even while rotating.
            if (moved || viewport.wallResult?.walls?.isEmpty() == true) viewport.wallResult = null
            if (moved) ignoreGesture = true
            viewport.wallDrag = null
            readCamera()
            // Confirming the same pin need not move the camera. Request a full
            // frame even then, rather than querying features of the previous view.
            if (tool == QiblaMapTool.Walls && !focusingBuilding) ready.triggerRepaint()
        }
    }

    private fun setPivot() {
        if (width <= 0 || height <= 0) return
        // Zoom and rotate about the prayer point, even when the fingers are off-centre.
        map?.uiSettings?.focalPoint = if (mode == QiblaMapTool.Position) null else PointF(width / 2f, height / 2f)
    }

    fun zoomBy(delta: Double) {
        map?.moveCamera(CameraUpdateFactory.zoomBy(delta))
    }

    private fun readCamera() {
        val ready = map ?: return
        val camera = ready.cameraPosition
        val center = camera.target ?: return
        if (mode == QiblaMapTool.Position) {
            session.previewPin = QiblaMapPoint(center.latitude, center.longitude)
        }
        if (camera.zoom.isFinite()) session.zoom = camera.zoom
        if (width > 0 && height > 0) {
            // Screen coordinates include Android's display density. Measure the same
            // physical pixels that Compose uses, even on high-density phones.
            val probe = ready.projection.fromScreenLocation(PointF(width / 2f + 50f, height / 2f))
            viewport.metersPerPixel = center.distanceTo(probe) / 50.0
            viewport.landmarkOffset = session.pendingLandmark?.let {
                val target = ready.projection.toScreenLocation(it.latLng())
                Offset(target.x - width / 2f, target.y - height / 2f)
            }
            viewport.kaabaOffset = if (abs(center.latitude - KAABA_LATITUDE) < .01 &&
                abs(center.longitude - KAABA_LONGITUDE) < .01
            ) {
                val target = ready.projection.toScreenLocation(LatLng(KAABA_LATITUDE, KAABA_LONGITUDE))
                Offset(target.x - width / 2f, target.y - height / 2f)
            } else null
        }
    }

    // Both touch and geometry must use the same pin-relative, north-up coordinates.
    private fun mapOffset(x: Float, y: Float, bearing: Double): MapOffset {
        val angle = Math.toRadians(bearing)
        val east = x - width / 2f
        val south = y - height / 2f
        return MapOffset(
            (east * cos(angle) - south * sin(angle)) * viewport.metersPerPixel,
            (east * sin(angle) + south * cos(angle)) * viewport.metersPerPixel,
        )
    }

    // Only highlight edges of an outline covering the pin.
    private fun findWalls() {
        val ready = map ?: return
        val origin = point ?: return
        if (mode != QiblaMapTool.Walls || focusingBuilding) return
        if (!styled || width == 0 || height == 0 || viewport.metersPerPixel <= 0.0) return
        val camera = ready.cameraPosition
        if (wallsZoom == camera.zoom) return
        wallsZoom = camera.zoom
        if (camera.zoom < 15) {
            viewport.wallResult = QiblaWallResult(origin, emptyList())
            return
        }
        val center = PointF(width / 2f, height / 2f)
        fun offsets(points: List<Point>) = points.map { point ->
            val px = ready.projection.toScreenLocation(LatLng(point.latitude(), point.longitude()))
            mapOffset(px.x, px.y, camera.bearing)
        }
        val radius = (38 / viewport.metersPerPixel).toFloat().coerceAtMost(minOf(center.x, center.y))
        val area = RectF(center.x - radius, center.y - radius, center.x + radius, center.y + radius)
        val buildings = ready.queryRenderedFeatures(area, "building").flatMap { feature ->
            when (val geometry = feature.geometry()) {
                is Polygon -> listOf(geometry.coordinates())
                is MultiPolygon -> geometry.coordinates()
                else -> emptyList()
            }
        }.map { QiblaBuilding(it.map(::offsets)) }
        val walls = exteriorQiblaWalls(buildings).filter {
            it.distance < radius * viewport.metersPerPixel - 1.25
        }
        viewport.wallResult = QiblaWallResult(origin, walls)
    }

    private fun handleWallTouch(event: MotionEvent) {
        val origin = point ?: return
        val bearing = map?.cameraPosition?.bearing ?: return
        if (focusingBuilding || abs(shortestSignedAngleDegrees(bearing, session.rotation)) > .1) {
            // Ignore the whole gesture if it began while the building was moving.
            ignoreGesture = true
            viewport.wallDrag = null
            return
        }
        val metersPerDp = viewport.metersPerPixel * resources.displayMetrics.density
        if (metersPerDp <= 0.0) return
        fun tap(p: MapOffset) = session.wallTap(p, viewport.wallsAt(origin).orEmpty(), metersPerDp, origin.latitude)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                dragging = false
                ignoreGesture = false
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                ignoreGesture = true
                viewport.wallDrag = null
            }
            MotionEvent.ACTION_MOVE -> if (!ignoreGesture) {
                if (hypot(event.x - downX, event.y - downY) > slop) dragging = true
                if (dragging && session.drawingWall) {
                    val start = session.wallStart ?: mapOffset(downX, downY, bearing)
                    viewport.wallDrag = start to mapOffset(event.x, event.y, bearing)
                }
            }
            MotionEvent.ACTION_UP -> {
                if (!ignoreGesture && (!dragging || session.drawingWall)) {
                    if (dragging && session.wallStart == null) tap(mapOffset(downX, downY, bearing))
                    tap(mapOffset(event.x, event.y, bearing))
                }
                viewport.wallDrag = null
            }
            MotionEvent.ACTION_CANCEL -> viewport.wallDrag = null
        }
    }

    private fun touchAngle(event: MotionEvent): Double? = mapTouchAngle(
        (event.x - width / 2f).toDouble(), (event.y - height / 2f).toDouble(),
        24.0 * resources.displayMetrics.density,
    )

    // A single finger on the dial turns the map. A tap brings a specific landmark
    // to the top. Neither action alone is a claim about the direction of the phone.
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            placingPinOnDown = mode == QiblaMapTool.Position
            parent?.requestDisallowInterceptTouchEvent(true)
        }
        if (mode == QiblaMapTool.Walls && allowAlignment) {
            handleWallTouch(event)
        } else if (mode != QiblaMapTool.Position && !session.previewingWall &&
            point != null && allowAlignment && !session.tracking &&
            viewport.load == QiblaMapLoad.Ready
        ) {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.x
                    downY = event.y
                    previousAngle = touchAngle(event)
                    dragging = false
                    ignoreGesture = false
                }
                MotionEvent.ACTION_POINTER_DOWN -> ignoreGesture = true
                MotionEvent.ACTION_MOVE -> if (!ignoreGesture) {
                    if (hypot(event.x - downX, event.y - downY) > slop) dragging = true
                    if (dragging) {
                        val angle = touchAngle(event)
                        val old = previousAngle
                        if (old != null && angle != null && abs(shortestSignedAngleDegrees(old, angle)) > .001) {
                            viewport.turningByHand = true
                            session.startAlignment()
                            session.rotateTo(session.rotation - shortestSignedAngleDegrees(old, angle))
                        }
                        previousAngle = angle
                    }
                }
                MotionEvent.ACTION_UP -> if (!dragging && !ignoreGesture) {
                    val origin = point
                    val tapped = map?.projection?.fromScreenLocation(PointF(event.x, event.y))
                    if (origin != null && tapped != null && touchAngle(event) != null) {
                        val landmark = QiblaMapPoint(tapped.latitude, tapped.longitude)
                        val radius = hypot(event.x - width / 2f, event.y - height / 2f)
                        session.selectLandmark(origin, landmark, accuracyMeters)
                        // When rotating a corner to the top, keep the selected point in view.
                        val limit = height / 2f - 18f * resources.displayMetrics.density
                        if (session.pendingLandmark == null && limit > 0 && radius > limit) {
                            zoomBy(log2(limit / radius.toDouble()))
                        }
                    }
                }
            }
        }
        val handled = super.dispatchTouchEvent(event)
        if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
            viewport.turningByHand = false
            parent?.requestDisallowInterceptTouchEvent(false)
        }
        return handled
    }
}
