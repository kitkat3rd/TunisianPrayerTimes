package com.tunisianprayertimes.ui

import kotlinx.coroutines.test.StandardTestDispatcher
import android.app.Application
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.Looper
import android.os.SystemClock
import android.telephony.TelephonyManager
import android.view.Surface
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.tunisianprayertimes.MapOffset
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.QiblaMapPoint
import com.tunisianprayertimes.R
import com.tunisianprayertimes.ScreenAzimuth
import com.tunisianprayertimes.calculateQiblaBearing
import com.tunisianprayertimes.qiblaWallSegment
import com.tunisianprayertimes.place.PrayerPlace
import com.tunisianprayertimes.place.ZoneSource
import com.tunisianprayertimes.qiblaMapAngle
import com.tunisianprayertimes.ui.theme.TunisianPrayerTimesTheme
import java.time.Duration
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.SensorEventBuilder
import org.robolectric.shadows.ShadowSensor
import org.robolectric.shadows.ShadowSystemClock

/** Exercise the real map tools and Android sensor registration without downloading any tiles. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ar-rTN-w320dp-h670dp-xhdpi", application = Application::class)
class QiblaMapPanelTest {
    @get:Rule val compose = createComposeRule(effectContext = StandardTestDispatcher())
    private val app: Application get() = ApplicationProvider.getApplicationContext()
    private val sensors get() = shadowOf(app.getSystemService(SensorManager::class.java))
    private val game = ShadowSensor.newInstance(Sensor.TYPE_GAME_ROTATION_VECTOR)
    private val session = QiblaMapSession()
    private val paris = QiblaMapPoint(48.85579, 2.36452)
    private var renderers = 0
    private var requests = 0

    @Test
    fun mapOnlyLoadsOnDemandAndASecondAttemptReplacesTheFailedRenderer() {
        open(failFirst = true)
        text(R.string.qibla_view_compass).assertIsSelected()
        assertEquals(0, renderers)
        text(R.string.qibla_view_map).performClick().assertIsSelected()
        text(R.string.qibla_map_failed).assertIsDisplayed()
        text(R.string.qibla_map_align).assertDoesNotExist()
        text(R.string.qibla_map_retry).performClick()
        text(R.string.qibla_map_align).assertIsDisplayed()
        assertEquals(2, renderers)
        compose.onNodeWithText(app.getString(R.string.qibla_bearing, 119.0)).assertIsDisplayed()
        text(R.string.qibla_view_compass).performClick()
        text(R.string.qibla_map_align).assertDoesNotExist()
    }

    @Test
    fun nearbyMapMarksTheDestinationButDoesNotOfferAnUnreliableTurn() {
        open(point = QiblaMapPoint(21.423, 39.8262), nearKaaba = true)
        text(R.string.qibla_view_map).performClick()
        icon(R.string.qibla_kaaba_marker).assertIsDisplayed()
        text(R.string.qibla_map_align).assertDoesNotExist()
        text(R.string.qibla_map_edit_pin).assertIsEnabled()
        assertFalse(session.needsGyro)
    }

    @Test
    fun bothSensorsUseTheTopOfTheCurrentDisplay() {
        val matrix = FloatArray(9)
        val azimuth = ScreenAzimuth()
        // Keep the screen top at 37°. Display rotation is the compensation
        // applied to the graphics, opposite to the physical turn of the phone.
        for ((displayRotation, deviceYaw) in listOf(
            Surface.ROTATION_0 to 37.0, Surface.ROTATION_90 to -53.0,
            Surface.ROTATION_180 to -143.0, Surface.ROTATION_270 to 127.0,
        )) {
            val radians = Math.toRadians(deviceYaw) / 2
            val vector = floatArrayOf(0f, 0f, -sin(radians).toFloat(), cos(radians).toFloat())
            SensorManager.getRotationMatrixFromVector(matrix, vector)
            assertEquals(37.0, azimuth.degrees(matrix, displayRotation), .001)
        }
    }

    @Test
    fun noPositionDoesNotAssumeTheOriginAndCanBeSetWithoutLocationPermission() {
        open(point = null)
        text(R.string.qibla_view_map).performClick()
        text(R.string.qibla_map_align).assertDoesNotExist()
        assertNull(session.pin)
        assertEquals(0, requests)
        text(R.string.qibla_map_edit_pin).performClick()
        text(R.string.qibla_map_apply_pin).assertIsNotEnabled()
        compose.runOnIdle {
            session.previewPin = paris
            session.zoom = 14.0
        }
        text(R.string.qibla_map_zoom_to_pin).assertIsDisplayed()
        text(R.string.qibla_map_apply_pin).assertIsNotEnabled()
        icon(R.string.qibla_map_zoom_in).performClick()
        text(R.string.qibla_map_apply_pin).assertIsEnabled().performClick()
        assertEquals(paris, session.pin)
        text(R.string.qibla_map_align).assertIsDisplayed()
        icon(R.string.qibla_use_current_location).performClick()
        assertEquals(1, requests)
        assertEquals(paris, session.pin)
    }

    @Test
    fun changingWallsNeverReportsAnEmptyBuildingWhileTheMapRefreshes() {
        open()
        text(R.string.qibla_view_map).performClick()
        pickWall()
        compose.runOnIdle { renderer.wallResult = null }
        text(R.string.qibla_map_wall_change).performClick()
        text(R.string.qibla_map_wall_none).assertDoesNotExist()
        text(R.string.qibla_map_draw_wall).assertIsEnabled()
        compose.runOnIdle {
            renderer.wallResult = QiblaWallResult(paris.copy(latitude = paris.latitude + .001), emptyList())
        }
        text(R.string.qibla_map_wall_none).assertDoesNotExist()
        compose.runOnIdle { renderer.wallResult = QiblaWallResult(paris, emptyList()) }
        text(R.string.qibla_map_wall_none).assertIsDisplayed()
    }

    @Test
    fun missingFootprintOffersDrawingWithoutAccidentalLandmarkSelection() {
        open(offerWalls = false)
        text(R.string.qibla_view_map).performClick()
        text(R.string.qibla_map_choose_wall).performClick()
        text(R.string.qibla_map_wall_none).assertIsDisplayed()
        text(R.string.qibla_map_draw_wall).performClick()
        text(R.string.qibla_map_wall_start).assertIsDisplayed()
        fun tap(x: Double, y: Double) = compose.runOnIdle {
            session.wallTap(MapOffset(x, y), emptyList(), .15, paris.latitude)
        }
        tap(-8.0, -6.0)
        text(R.string.qibla_map_wall_end).assertIsDisplayed()
        text(R.string.qibla_map_wall_undo).performClick()
        assertNull(session.wallStart)
        tap(-8.0, -6.0)
        tap(10.0, -6.0)
        text(R.string.qibla_map_aim_wall).assertIsDisplayed()
        text(R.string.qibla_map_aim_landmark).assertDoesNotExist()
        text(R.string.qibla_map_wall_change).performClick()
        text(R.string.qibla_map_draw_wall).performClick()
        text(R.string.qibla_map_cancel_drawing).performClick()
        text(R.string.qibla_map_wall_none).assertIsDisplayed()
        assertFalse(session.needsGyro)
        assertNull(session.pendingLandmark)
    }

    @Test
    fun motionUnavailableStillAllowsExplicitWallAlignmentAtDoubleTextSize() {
        open(fontScale = 2f)
        text(R.string.qibla_view_map).performClick()
        pickWall()
        text(R.string.qibla_map_aim_wall).assertIsDisplayed()
        text(R.string.qibla_map_static).performScrollTo().assertIsEnabled().performClick()
        text(R.string.qibla_map_fixed).assertIsDisplayed()
        compose.onNodeWithText(app.getString(R.string.qibla_map_reference_right, 15)).assertIsDisplayed()
        assertFalse(session.tracking)
        assertNull(session.corrected)
        icon(R.string.qibla_map_north).performClick()
        assertFalse(session.staticDirection)
    }

    @Test
    fun changingAnAlreadyConfirmedWallStopsTrackingAndReturnsToTheSamePicker() {
        sensors.addSensor(game)
        open()
        text(R.string.qibla_view_map).performClick()
        pickWall()
        turn(180.0)
        text(R.string.qibla_map_lock).performClick()
        assertTrue(session.tracking)
        text(R.string.qibla_map_wall_change).performClick()
        text(R.string.qibla_map_wall_pick).assertIsDisplayed()
        assertNull(session.corrected)
        assertFalse(session.needsGyro)
        assertEquals(0.0, session.rotation, 0.001)
        text(R.string.qibla_map_cancel).performClick()
        text(R.string.qibla_map_choose_wall).assertIsDisplayed()
    }

    @Test
    fun relativeRotationTurnsAcrossNorthAndStopsOnMissingEvents() {
        sensors.addSensor(game)
        open()
        text(R.string.qibla_view_map).performClick()
        pickWall()
        text(R.string.qibla_map_lock).assertIsNotEnabled()
        turn(350.0)
        text(R.string.qibla_map_lock).assertIsEnabled().performClick()
        assertTrue(session.tracking)
        assertFalse(session.corrected!!.settledOnTarget)
        text(R.string.qibla_view_compass).performClick()
        turn(5.0, samples = 32)
        assertTrue(session.corrected!!.settledOnTarget)
        assertEquals(119.0, session.corrected!!.headingDegrees!!, .4)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600))
        compose.waitForIdle()
        assertFalse(session.tracking)
        assertTrue(session.expired)
        turn(5.0, samples = 16)
        assertNull(session.corrected)
    }

    private val feedback = mutableListOf<HapticFeedbackType>()

    private fun openCompass(): Double {
        sensors.addSensor(game)
        shadowOf(app.getSystemService(TelephonyManager::class.java)).setNetworkCountryIso("fr")
        val saved = PrayerPlace.Coordinates(
            latE5 = 4885579, lngE5 = 236452, zoneId = "Europe/Paris",
            zoneSource = ZoneSource.CATALOGUE, countryCode = "FR",
        )
        PrefsManager.setPlace(app, saved, "باريس", fromGps = false)
        val haptic = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                feedback.add(hapticFeedbackType)
            }
        }
        compose.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalHapticFeedback provides haptic,
            ) {
                TunisianPrayerTimesTheme(fontFamily = AppFontFamily) {
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                        QiblaCardContent(placeRevision = 0, askLocation = false, map = session)
                    }
                }
            }
        }
        return calculateQiblaBearing(paris.latitude, paris.longitude)
    }

    @Test
    fun mapGuidesTheRealCompassThroughAQuarterTurnWithoutMagnetismOrRepeatedFeedback() {
        val target = openCompass()
        text(R.string.qibla_compass_unavailable).assertExists()
        compose.runOnIdle { session.faceLandmark(qiblaMapAngle(target - 90, paris.latitude), 80.0) }
        turn(350.0)
        compose.runOnIdle {
            assertTrue(session.confirmDirection(paris.latitude, target, SystemClock.elapsedRealtime(), Surface.ROTATION_0))
        }
        text(R.string.qibla_map_tracking).assertIsDisplayed()
        compose.onNodeWithText(app.getString(R.string.qibla_turn_right, 90.0)).assertIsDisplayed()
        repeat(6) { turn(350.0 + (it + 1) * 15.0) }
        turn(80.0, samples = 32)
        text(R.string.qibla_hub_ahead).assertIsDisplayed()
        text(R.string.qibla_aligned).assertIsDisplayed()
        turn(81.0, samples = 16)
        assertEquals(listOf(HapticFeedbackType.Confirm), feedback)
        turn(100.0, samples = 6)
        text(R.string.qibla_aligned).assertDoesNotExist()
        turn(80.0, samples = 32)
        text(R.string.qibla_aligned).assertIsDisplayed()
        assertEquals(2, feedback.size)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600))
        text(R.string.qibla_map_expired).assertIsDisplayed()
        text(R.string.qibla_aligned).assertDoesNotExist()
        text(R.string.qibla_compass_unavailable).assertIsDisplayed()
    }

    @Test
    fun strongIndoorInterferenceCannotMoveTheManualReferenceAndReturnsOnlyAfterTrackingEnds() {
        val magnet = ShadowSensor.newInstance(Sensor.TYPE_MAGNETIC_FIELD)
        val fused = ShadowSensor.newInstance(Sensor.TYPE_ROTATION_VECTOR)
        sensors.addSensor(magnet)
        sensors.addSensor(fused)
        val target = openCompass()
        fun disturbed() = compose.runOnIdle {
            repeat(24) {
                ShadowSystemClock.advanceBy(Duration.ofMillis(60))
                send(magnet, floatArrayOf(0f, 160f, -20f))
                send(fused, floatArrayOf(0f, 0f, 0f, 1f, 0.02f))
                send(game, floatArrayOf(0f, 0f, 0f, 1f))
            }
        }
        disturbed()
        text(R.string.qibla_compass_interference).assertIsDisplayed()
        compose.runOnIdle { session.faceLandmark(qiblaMapAngle(target, paris.latitude), 80.0) }
        turn(0.0)
        compose.runOnIdle {
            assertTrue(session.confirmDirection(paris.latitude, target, SystemClock.elapsedRealtime(), Surface.ROTATION_0))
        }
        disturbed()
        text(R.string.qibla_aligned).assertIsDisplayed()
        text(R.string.qibla_compass_interference).assertDoesNotExist()
        assertEquals(target, session.corrected!!.headingDegrees!!, .001)
        assertEquals(listOf(HapticFeedbackType.Confirm), feedback)
        text(R.string.qibla_map_tracking).performClick()
        disturbed()
        text(R.string.qibla_aligned).assertDoesNotExist()
        text(R.string.qibla_compass_interference).assertIsDisplayed()
        assertNull(session.corrected)
    }

    @Test
    fun startupTimeoutNeverRevivesTrackingOnALateSensorEvent() {
        sensors.addSensor(game)
        open()
        text(R.string.qibla_view_map).performClick()
        pickWall()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1_600))
        turn(44.0)
        text(R.string.qibla_map_static).assertIsEnabled()
        assertFalse(session.tracking)
        text(R.string.qibla_map_wall_change).performClick()
        text(R.string.qibla_map_wall_pick).assertExists()
        text(R.string.qibla_map_cancel).performClick()
        assertEquals(0.0, session.rotation, 0.0)
    }

    private fun pickWall() {
        text(R.string.qibla_map_choose_wall).performScrollTo().performClick()
        text(R.string.qibla_map_wall_pick).assertIsDisplayed()
        text(R.string.qibla_map_lock).assertDoesNotExist()
        assertFalse(session.needsGyro)
        val actions = compose.onNodeWithTag("qibla_map_surface").fetchSemanticsNode().config[SemanticsActions.CustomActions]
        val wall = actions.single()
        assertEquals(app.getString(R.string.qibla_map_wall_bearing, 104), wall.label)
        compose.runOnIdle { assertTrue(wall.action()) }
        // The motion listener starts only after the chosen side is on screen.
        compose.waitForIdle()
        assertTrue(session.previewingWall)
    }

    private fun turn(degrees: Double, samples: Int = 1) {
        val angle = Math.toRadians(degrees) / 2
        val values = floatArrayOf(0f, 0f, -sin(angle).toFloat(), cos(angle).toFloat())
        compose.runOnIdle {
            repeat(samples) {
                ShadowSystemClock.advanceBy(Duration.ofMillis(60))
                send(game, values)
            }
        }
        compose.waitForIdle()
    }

    private fun send(sensor: Sensor, values: FloatArray) {
        sensors.sendSensorEventToListeners(
            SensorEventBuilder.newBuilder().setSensor(sensor).setValues(values)
                .setAccuracy(SensorManager.SENSOR_STATUS_ACCURACY_HIGH)
                .setTimestamp(SystemClock.elapsedRealtimeNanos()).build(),
            sensor,
        )
    }

    private lateinit var renderer: QiblaViewport

    private fun open(
        point: QiblaMapPoint? = paris,
        fontScale: Float = 1.15f,
        failFirst: Boolean = false,
        nearKaaba: Boolean = false,
        offerWalls: Boolean = true,
    ) {
        compose.setContent {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalDensity provides Density(LocalDensity.current.density, fontScale),
            ) {
                TunisianPrayerTimesTheme(fontFamily = AppFontFamily) {
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                        val origin = session.pin ?: point
                        val target = origin?.takeUnless { nearKaaba }?.let { 119.0 }
                        ObserveQiblaReference(session, target)
                        QiblaViewSelector(session.visible, session::showMap)
                        if (session.visible) QiblaMapPanel(
                            session = session, point = origin, initialZoom = 16.0, accuracyMeters = null,
                            bearing = target, heading = session.corrected?.headingDegrees,
                            approximate = false, onTarget = false, directionText = "",
                            onLocate = { requests++ }, nearKaaba = nearKaaba,
                        ) { viewport, _, _ ->
                            DisposableEffect(viewport) {
                                renderers++
                                viewport.load = if (failFirst && renderers == 1) QiblaMapLoad.Failed else QiblaMapLoad.Ready
                                viewport.metersPerPixel = .5
                                if (nearKaaba) viewport.kaabaOffset = Offset(0f, 128f)
                                viewport.zoomBy = { session.zoom = (session.zoom ?: 16.0) + it }
                                renderer = viewport
                                if (origin != null) {
                                    val walls = if (offerWalls) listOfNotNull(
                                        qiblaWallSegment(MapOffset(12.0, -20.0), MapOffset(2.0, 20.0)),
                                    ) else emptyList()
                                    viewport.wallResult = QiblaWallResult(origin, walls)
                                }
                                onDispose {}
                            }
                        }
                    }
                }
            }
        }
    }

    private fun text(id: Int) = compose.onNodeWithText(app.getString(id))
    private fun icon(id: Int) = compose.onNodeWithContentDescription(app.getString(id))
}
