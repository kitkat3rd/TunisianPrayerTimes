package com.tunisianprayertimes.ui

import kotlinx.coroutines.test.StandardTestDispatcher
import android.app.Application
import androidx.compose.material3.Card
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import com.tunisianprayertimes.Prayer
import com.tunisianprayertimes.ui.theme.TunisianPrayerTimesTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ar-rTN-w393dp-h895dp-440dpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PrayerDayCoastalLayoutTest {
    @get:Rule val compose = createComposeRule(effectContext = StandardTestDispatcher())

    @Test
    fun maghribIsOnTheNightSideOnTheShortRedmiWinterDay() {
        checkDial(
            timetable(
                fajr = "07:17", sunrise = "08:34", dhuhr = "12:46", asr = "14:37", maghrib = "16:54",
                isha = "18:11", secondThird = "21:41", finalThird = "02:29",
            ),
        )
    }

    @Test
    fun maghribIsOnTheNightSideOnALongSummerDay() {
        checkDial(
            timetable(
                fajr = "04:04", sunrise = "05:47", dhuhr = "13:54", asr = "18:10", maghrib = "21:58",
                isha = "23:41", secondThird = "00:00", finalThird = "02:02",
            ),
        )
    }

    private fun checkDial(data: NightTimesCardData) {
        for ((scale, dial) in measureDial(data, 1f, 1.5f, 2f)) {
            assertFalse("Maghrib is on the dial at $scale", dial.maghrib.inList)
            val box = dial.maghrib.rect
            val corners = listOf(box.topLeft, box.topRight, box.bottomLeft, box.bottomRight)
            assertTrue("Maghrib stays entirely on the night side at $scale: $box", corners.none(dial::onDaySky))
            if (scale < 2f) {
                val labels = listOf(dial.fajr, dial.maghrib) + dial.prayerLabels.map { it.second }
                assertEquals(5, labels.size)
                assertTrue("every prayer stays on the dial at $scale", labels.none { it.inList })
            }
            assertEquals("paired day and night labels at $scale", dial.dayWord != null, dial.nightWord != null)
            if (scale == 1f) assertTrue("day and night fit at the default size", dial.dayWord != null)

            val end = dial.sunsetBorderEnd
            val borderDistance = (end - Offset(dial.centerX, dial.centerY)).getDistance()
            val inset = minOf(end.x, end.y, dial.panelWidth - end.x, dial.panelHeight - end.y)
            assertEquals("sunset reaches the panel edge", 0f, inset, 0.01f)
            assertTrue("sunset extends beyond the ring", borderDistance > dial.radius)
            val expectedEnd = dial.point(dial.sunsetAngle, borderDistance)
            assertTrue("sunset meets the border at the Maghrib angle", (end - expectedEnd).getDistance() < 0.01f)
            for (distance in listOf(dial.radius - 5f, dial.radius + 5f, borderDistance - 12f)) {
                assertTrue("before sunset at $distance dp", dial.onDaySky(dial.point(dial.sunsetAngle - 1f, distance)))
                assertFalse("after sunset at $distance dp", dial.onDaySky(dial.point(dial.sunsetAngle + 1f, distance)))
            }
        }
    }

    // Measure with the card's Arabic font and density on a 1080 px Redmi, after the tab and card padding.
    private fun measureDial(data: NightTimesCardData, vararg scales: Float): Map<Float, DayDialLayout> {
        val layouts = mutableMapOf<Float, DayDialLayout>()
        compose.setContent {
            for (scale in scales) {
                CompositionLocalProvider(LocalDensity provides Density(2.75f, scale)) {
                    TunisianPrayerTimesTheme(fontFamily = AppFontFamily) {
                        Card {
                            val sizes = rememberDialTextSizes()
                            SideEffect { layouts[scale] = layoutDayDial(data, 344f, sizes) }
                        }
                    }
                }
            }
        }
        return compose.runOnIdle {
            assertEquals(scales.toSet(), layouts.keys)
            layouts.toMap()
        }
    }

    private fun timetable(
        fajr: String,
        sunrise: String,
        dhuhr: String,
        asr: String,
        maghrib: String,
        isha: String,
        secondThird: String,
        finalThird: String,
    ): NightTimesCardData {
        fun minute(time: String) = time.take(2).toInt() * 60 + time.takeLast(2).toInt()
        fun prayer(id: Prayer, title: String, time: String) = NightTimelinePrayer(id, title, time, minute(time))
        fun nightMinute(time: String) = minute(time) + if (time < maghrib) 1440 else 0
        fun third(start: String, end: String) = NightThirdSegment(start, end, nightMinute(start), nightMinute(end))
        return NightTimesCardData(
            sunriseTime = sunrise,
            sunriseMinuteOfDay = minute(sunrise),
            currentMinuteOfDay = minute("12:00"),
            showCurrentTime = true,
            thirds = listOf(third(maghrib, secondThird), third(secondThird, finalThird), third(finalThird, fajr)),
            timelinePrayers = listOf(
                prayer(Prayer.FAJR, "الفجر", fajr),
                prayer(Prayer.DHUHR, "الظهر", dhuhr),
                prayer(Prayer.ASR, "العصر", asr),
                prayer(Prayer.MAGHRIB, "المغرب", maghrib),
                prayer(Prayer.ISHA, "العشاء", isha),
            ),
            timelineAlarms = emptyList(),
            selectedDateLabel = "",
            sunAltitudeDeg = 15.0,
        )
    }
}
