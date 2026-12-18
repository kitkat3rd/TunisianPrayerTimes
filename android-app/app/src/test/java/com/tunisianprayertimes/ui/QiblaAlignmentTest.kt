package com.tunisianprayertimes.ui

import kotlinx.coroutines.test.StandardTestDispatcher
import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.Looper
import android.os.SystemClock
import android.telephony.TelephonyManager
import android.view.inspector.WindowInspector
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.R
import com.tunisianprayertimes.WorldMagneticModel
import com.tunisianprayertimes.calculateQiblaBearing
import com.tunisianprayertimes.place.PrayerPlace
import com.tunisianprayertimes.place.ZoneSource
import com.tunisianprayertimes.ui.theme.TunisianPrayerTimesTheme
import java.io.File
import java.time.Duration
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.SensorEventBuilder
import org.robolectric.shadows.ShadowSensor
import org.robolectric.shadows.ShadowSystemClock

/** Drive the real sensor listener, filtering and Arabic card together at phone width. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ar-rTN-w360dp-h800dp-xhdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class QiblaAlignmentTest {
    @get:Rule val compose = createComposeRule(effectContext = StandardTestDispatcher())
    private val app: Application get() = ApplicationProvider.getApplicationContext()
    private val sensors get() = shadowOf(app.getSystemService(SensorManager::class.java))
    private val magnetic = ShadowSensor.newInstance(Sensor.TYPE_MAGNETIC_FIELD)
    private val rotation = ShadowSensor.newInstance(Sensor.TYPE_ROTATION_VECTOR)
    private val field = WorldMagneticModel.fieldAt(48.8566, 2.3522, 0.0, System.currentTimeMillis())
    private val target = calculateQiblaBearing(48.8566, 2.3522) - field.declinationDegrees

    @Test
    fun highCalibrationAndMatchingAnglesDoNotHideAWeakHorizontalField() {
        openCard(1.15f)
        // Reproduce the indoor reading at 0°: the total field passes the strength
        // check, but its horizontal component is well below the local model.
        hold(horizontal = 12.2, down = 38.5, offset = 0.0)
        text(R.string.qibla_hub_ahead).assertIsDisplayed()
        text(R.string.qibla_aligned_approximate).assertIsDisplayed()
        text(R.string.qibla_compass_calibrate).assertDoesNotExist()
        text(R.string.qibla_aligned).assertDoesNotExist()
        hold(offset = 0.0)
        text(R.string.qibla_aligned).assertIsDisplayed()
    }

    @Test
    fun centredWithNoHeadingEstimateNeedsPairedMagneticReadingsForTheCheckmark() {
        openCard(1f)
        hold(offset = 0.0, samples = 1)
        // The rotation vector keeps flowing but the field sample is from an older pose.
        hold(offset = 0.0, samples = 13, sendMagnetic = false)
        text(R.string.qibla_aligned_approximate).assertIsDisplayed()
        text(R.string.qibla_aligned).assertDoesNotExist()
        text(R.string.qibla_hub_ahead).assertIsDisplayed()
        hold(offset = 0.0)
        text(R.string.qibla_aligned).assertIsDisplayed()
        preview("centred")

        compose.runOnIdle {
            ShadowSystemClock.advanceBy(Duration.ofMillis(66))
            send(rotation, floatArrayOf(0.707107f, 0f, 0f, 0.707107f, -1f))
        }
        text(R.string.qibla_hold_phone_flat).assertIsDisplayed()
        text(R.string.qibla_aligned).assertDoesNotExist()
        hold(offset = 0.0, samples = 2)
        text(R.string.qibla_compass_settling).assertIsDisplayed()
    }

    @Test
    fun disturbedFieldStillAcknowledgesTheIndicatedDirectionThenRecovers() {
        openCard(1.15f)
        // Flat OnePlus: high calibration, no numerical heading estimate, about 20 µT.
        hold(horizontal = 18.9, down = 6.5)
        text(R.string.qibla_hub_ahead).assertIsDisplayed()
        text(R.string.qibla_hub_turn_left).assertDoesNotExist()
        text(R.string.qibla_aligned_unverified).assertIsDisplayed()
        text(R.string.qibla_compass_interference).assertIsDisplayed()
        text(R.string.qibla_location_permission_required).assertExists()
        text(R.string.qibla_aligned).assertDoesNotExist()
        preview("interference")

        hold(samples = 3)
        text(R.string.qibla_compass_interference).assertDoesNotExist()
        text(R.string.qibla_compass_settling).assertIsDisplayed()
        hold()
        text(R.string.qibla_aligned).assertIsDisplayed()
        preview("aligned")
        hold(offset = -15.0)
        text(R.string.qibla_hub_turn_right).assertIsDisplayed()
        text(R.string.qibla_aligned).assertDoesNotExist()
    }

    @Test
    fun largeArabicTextAndCalibrationWarningStayTogether() {
        openCard(2f)
        hold(accuracy = SensorManager.SENSOR_STATUS_UNRELIABLE)
        text(R.string.qibla_compass_calibrate).assertIsDisplayed()
        text(R.string.qibla_aligned_unverified).assertIsDisplayed()
        text(R.string.qibla_aligned).assertDoesNotExist()
        preview("calibration-large")
        hold(estimate = Math.toRadians(12.0).toFloat())
        text(R.string.qibla_compass_calibrate).assertDoesNotExist()
        text(R.string.qibla_aligned_approximate).assertIsDisplayed()
        text(R.string.qibla_hub_ahead).assertIsDisplayed()
        text(R.string.qibla_aligned).assertDoesNotExist()
        preview("approximate-large")
        hold()
        text(R.string.qibla_aligned).assertIsDisplayed()
        preview("aligned-large")
        // Expiry is a View.postDelayed callback on Android's clock.
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1_100))
        text(R.string.qibla_compass_waiting).assertIsDisplayed()
        text(R.string.qibla_aligned).assertDoesNotExist()
    }

    private fun openCard(fontScale: Float) {
        sensors.addSensor(magnetic)
        sensors.addSensor(rotation)
        shadowOf(app.getSystemService(TelephonyManager::class.java)).setNetworkCountryIso("fr")
        val paris = PrayerPlace.Coordinates(
            latE5 = 4885660, lngE5 = 235220, zoneId = "Europe/Paris",
            zoneSource = ZoneSource.CATALOGUE, countryCode = "FR",
        )
        PrefsManager.setPlace(app, paris, "باريس", fromGps = false)
        compose.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(LocalDensity.current.density, fontScale),
                LocalLayoutDirection provides LayoutDirection.Rtl,
            ) {
                TunisianPrayerTimesTheme(fontFamily = AppFontFamily) {
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                        QiblaCard(placeRevision = 0)
                    }
                }
            }
        }
        text(R.string.qibla_compass_waiting).assertIsDisplayed()
    }

    private fun hold(
        horizontal: Double = field.horizontalIntensityNanoTesla / 1_000,
        down: Double = field.totalIntensityNanoTesla / 1_000 * sin(Math.toRadians(field.inclinationDegrees)),
        accuracy: Int = SensorManager.SENSOR_STATUS_ACCURACY_HIGH,
        estimate: Float = -1f,
        offset: Double = 2.0,
        samples: Int = 20,
        sendMagnetic: Boolean = true,
    ) {
        val angle = Math.toRadians(target + offset)
        val vector = floatArrayOf(0f, 0f, -sin(angle / 2).toFloat(), cos(angle / 2).toFloat(), estimate)
        val magnet = floatArrayOf((-sin(angle) * horizontal).toFloat(), (cos(angle) * horizontal).toFloat(), -down.toFloat())
        compose.runOnIdle {
            repeat(samples) {
                ShadowSystemClock.advanceBy(Duration.ofMillis(66))
                if (sendMagnetic) send(magnetic, magnet, accuracy)
                send(rotation, vector)
            }
        }
    }

    private fun send(sensor: Sensor, values: FloatArray, accuracy: Int = SensorManager.SENSOR_STATUS_ACCURACY_HIGH) {
        sensors.sendSensorEventToListeners(
            SensorEventBuilder.newBuilder().setSensor(sensor).setValues(values)
                .setAccuracy(accuracy).setTimestamp(SystemClock.elapsedRealtimeNanos()).build(),
            sensor,
        )
    }

    private fun text(id: Int) = compose.onNodeWithText(app.getString(id))

    private fun preview(name: String) {
        val bitmap = compose.runOnIdle {
            val view = WindowInspector.getGlobalWindowViews().last { it.isAttachedToWindow && it.width > 0 }
            Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
        }
        val output = File("build/outputs/qibla-preview/$name.png")
        requireNotNull(output.parentFile).mkdirs()
        output.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }
}
