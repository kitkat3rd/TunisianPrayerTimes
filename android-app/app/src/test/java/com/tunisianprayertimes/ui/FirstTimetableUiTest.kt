package com.tunisianprayertimes.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.inspector.WindowInspector
import androidx.compose.foundation.background
import androidx.compose.ui.geometry.Rect
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.tunisianprayertimes.FirstRunPlaceChoice
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.Prayer
import com.tunisianprayertimes.PrayerSilenceConfig
import com.tunisianprayertimes.PrayerTimesRepository
import com.tunisianprayertimes.R
import com.tunisianprayertimes.RamadanNight
import com.tunisianprayertimes.RamadanOverrideChecker
import com.tunisianprayertimes.engine.EventStatus
import com.tunisianprayertimes.engine.EventTime
import com.tunisianprayertimes.engine.TimeEvent
import com.tunisianprayertimes.place.PrayerPlace
import com.tunisianprayertimes.platform.SharedAndroid
import com.tunisianprayertimes.ui.theme.TunisianPrayerTimesTheme
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ar-rTN-w320dp-h700dp-mdpi", application = Application::class)
class FirstTimetableUiTest {
    @get:Rule val compose = createComposeRule()
    private val context: Application get() = ApplicationProvider.getApplicationContext()

    private fun anchors(date: LocalDate): Map<Prayer, PrayerTimelineAnchor> {
        val zone = ZoneId.of("Africa/Tunis")
        val clockHours = mapOf(
            Prayer.FAJR to 5, Prayer.DHUHR to 12, Prayer.JOMOAA to 13, Prayer.ASR to 15,
            Prayer.MAGHRIB to 17, Prayer.ISHA to 19, Prayer.AID_FITR to 7, Prayer.AID_ADHA to 9,
        )
        return clockHours.mapValues { (prayer, hour) ->
            PrayerTimelineAnchor(prayer, date, date.atTime(hour, 0).atZone(zone).toInstant(), zone, inm = true)
        }
    }

    @Test fun fridayKeepsJumuaAtTheBottomAndPlacesSameDayEidByItsActualTime() {
        val friday = LocalDate.of(2026, 11, 27)
        val timetable = anchors(friday)
        val sunrise = friday.atTime(8, 0).atZone(ZoneId.of("Africa/Tunis")).toInstant()
        assertEquals(
            listOf(Prayer.FAJR, Prayer.AID_FITR, null, Prayer.ASR, Prayer.MAGHRIB, Prayer.ISHA, Prayer.JOMOAA),
            prayerTimetableOrder(friday, timetable, sunrise, showFitr = true, showAdha = false),
        )
        assertEquals(
            listOf(Prayer.FAJR, null, Prayer.AID_ADHA, Prayer.ASR, Prayer.MAGHRIB, Prayer.ISHA, Prayer.JOMOAA),
            prayerTimetableOrder(friday, timetable, sunrise, showFitr = false, showAdha = true),
        )
    }

    @Test fun ordinaryDayShowsItsFivePrayersAndSunriseWithJumuaAtTheBottom() {
        val thursday = LocalDate.of(2026, 11, 26)
        val sunrise = thursday.atTime(7, 30).atZone(ZoneId.of("Africa/Tunis")).toInstant()
        assertEquals(
            listOf(Prayer.FAJR, null, Prayer.DHUHR, Prayer.ASR, Prayer.MAGHRIB, Prayer.ISHA, Prayer.JOMOAA),
            prayerTimetableOrder(thursday, anchors(thursday), sunrise, showFitr = false, showAdha = false),
        )
    }

    @Test fun afterMidnightIshaHasTheNextBadgeOnlyOnItsOwnPrayerDay() {
        val zone = ZoneId.of("Europe/Paris")
        val prayerDay = LocalDate.of(2026, 6, 17)
        val civilDay = prayerDay.plusDays(1)
        val next = NextPrayerCountdownInfo(Prayer.ISHA, civilDay.atTime(0, 47).atZone(zone).toInstant(), prayerDay, zone)
        assertEquals(null, next.prayerOn(civilDay))
        assertEquals(Prayer.ISHA, next.prayerOn(prayerDay))
    }

    @Test fun heroFollowsTheTimetablesSunriseAndEditedEidTimesThenAdvances() {
        SharedAndroid.init(context)
        val tunis = PrayerPlace.Inm(615)
        val fitr = RamadanOverrideChecker.getEidFitrDate(1447)
        val adha = RamadanOverrideChecker.getEidAdhaDate(1447)
        PrefsManager.setAidAdhaTime(context, 8, 15)
        for ((prayer, date) in listOf(Prayer.AID_FITR to fitr, Prayer.AID_ADHA to adha)) {
            val eid = requireNotNull(eidTimelineAnchor(context, prayer, date, tunis))
            val before = eid.adhan.minusSeconds(1)
            val next = requireNotNull(PrayerTimesRepository.nextTimetablePrayer(context, before, tunis))
            assertEquals(prayer, next.prayer)
            assertEquals(date, next.prayerDay)
            assertEquals(eid.adhan, next.at)
            val nextDaily = PrayerTimesRepository.upcomingPrayers(context, before, tunis).first()
            assertEquals(nextDaily, PrayerTimesRepository.nextTimetablePrayer(context, eid.adhan, tunis))
        }
    }

    @Test fun hiddenEidRowAfterDhuhrIsNotPromotedToTheHeroByALateCustomTime() {
        SharedAndroid.init(context)
        val tunis = PrayerPlace.Inm(615)
        val date = RamadanOverrideChecker.getEidAdhaDate(1447)
        PrefsManager.setAidAdhaTime(context, 14, 0)
        val afterDhuhr = date.atTime(13, 30).atZone(tunis.zone).toInstant()
        val daily = PrayerTimesRepository.upcomingPrayers(context, afterDhuhr, tunis).first()
        assertEquals(daily, PrayerTimesRepository.nextTimetablePrayer(context, afterDhuhr, tunis))
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun ramadanIshaStatusFitsTheArabicRowAndFollowsTheScheduledWindow() {
        val date = LocalDate.of(2026, 3, 18)
        val anchor = anchors(date).getValue(Prayer.ISHA).copy(displayZone = ZoneId.of("Africa/Tunis"), estimated = true)
        val night = mutableStateOf(RamadanNight.ESTIMATED)
        val ready = mutableStateOf(true)
        val enabled = mutableStateOf(true)
        val scale = mutableStateOf(1f)
        compose.setContent {
            TunisianPrayerTimesTheme {
                CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Rtl,
                    LocalDensity provides Density(LocalDensity.current.density, fontScale = scale.value),
                ) {
                    Box(Modifier.width(320.dp)) {
                        val config = PrayerSilenceConfig(afterMinutes = if (night.value == RamadanNight.ORDINARY) 30 else 90)
                        CompactPrayerTimeRow(Prayer.ISHA, "العشاء", anchor, false, {},
                            silenceSummary = timetableSilenceSummary(anchor, config, enabled.value, ready.value, false, night.value))
                    }
                }
            }
        }
        val range = context.getString(R.string.timetable_silence_window, prayerClockText(19 * 60), prayerClockText(20 * 60 + 30))
        val ramadanWindow = context.getString(R.string.timetable_ramadan, range)
        for (size in listOf(1f, 2f)) {
            compose.runOnIdle { scale.value = size }
            compose.onNodeWithTag("marker_estimated_ISHA", useUnmergedTree = true).assertDoesNotExist()
            val summary = compose.onNodeWithText(ramadanWindow, useUnmergedTree = true).assertIsDisplayed()
            val layout = mutableListOf<TextLayoutResult>()
            summary.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layout) }
            val measured = layout.single()
            assertFalse(measured.hasVisualOverflow)
            assertTrue(summary.fetchSemanticsNode().boundsInRoot.height >= measured.size.height - 1f)
            val image = compose.runOnIdle {
                val view = WindowInspector.getGlobalWindowViews().last { it.isAttachedToWindow && it.width > 0 && it.height > 0 }
                Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
            }
            val output = File("build/outputs/ramadan-date-preview/isha-${size.toInt()}x.png")
            output.parentFile?.mkdirs()
            output.outputStream().use { assertTrue(image.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        }
        compose.runOnIdle { night.value = RamadanNight.CONFIRMED }
        compose.onNodeWithText(ramadanWindow, useUnmergedTree = true).assertIsDisplayed()
        compose.runOnIdle { ready.value = false }
        compose.onAllNodes(hasText("رمضان", substring = true)).assertCountEquals(0)
        compose.runOnIdle { ready.value = true; enabled.value = false }
        compose.onAllNodes(hasText("رمضان", substring = true)).assertCountEquals(0)
        compose.runOnIdle { enabled.value = true; night.value = RamadanNight.ORDINARY }
        compose.onAllNodes(hasText("رمضان", substring = true)).assertCountEquals(0)
    }

    @Test fun savedWindowAcrossTheRepeatedHourShowsBothOffsets() {
        val zone = ZoneId.of("America/New_York")
        val anchor = PrayerTimelineAnchor(
            Prayer.FAJR, LocalDate.of(2026, 11, 1), Instant.parse("2026-11-01T05:50:00Z"), zone,
            inm = false, displayZone = zone,
        )
        compose.setContent {
            androidx.compose.material3.Text(
                timetableSilenceSummary(anchor, PrayerSilenceConfig(delayMinutes = 0, endOffsetMinutes = 20),
                    enabled = true, ready = false, mosqueMode = true),
            )
        }
        val expectedStart = context.getString(R.string.timetable_clock_offset, prayerClockText(110), "-04:00")
        val expectedEnd = context.getString(R.string.timetable_clock_offset, prayerClockText(70), "-05:00")
        compose.onNodeWithText(expectedStart, substring = true).assertIsDisplayed()
            .assert(hasText(expectedEnd, substring = true))
    }

    @Test fun previewableEidAppearsAfterTheDailyPrayersAndBeforeJumua() {
        val date = LocalDate.of(2026, 11, 26)
        val futureEid = anchors(date.plusDays(1)).getValue(Prayer.AID_FITR)
        val timetable = anchors(date) + (Prayer.AID_FITR to futureEid)
        assertEquals(
            listOf(Prayer.FAJR, null, Prayer.DHUHR, Prayer.ASR, Prayer.MAGHRIB, Prayer.ISHA, Prayer.AID_FITR, Prayer.JOMOAA),
            prayerTimetableOrder(date, timetable, sunrise = null, showFitr = true, showAdha = false),
        )
    }

    @Test fun eitherPossibleEidCanBePlannedOnItsOwnDateUntilDhuhr() {
        val first = LocalDate.of(2027, 3, 10)
        val second = first.plusDays(1)
        val days = first..second
        assertEquals(null, eidTimetableDate(days, first.minusDays(3), pastDhuhr = false))
        assertEquals(first, eidTimetableDate(days, first.minusDays(2), pastDhuhr = false))
        assertEquals(first, eidTimetableDate(days, first, pastDhuhr = false))
        assertEquals(second, eidTimetableDate(days, first, pastDhuhr = true))
        assertEquals(second, eidTimetableDate(days, second, pastDhuhr = false))
        assertEquals(null, eidTimetableDate(days, second, pastDhuhr = true))
        assertEquals(null, eidTimetableDate(first..first, second, pastDhuhr = false))
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun estimatedEidTimeAndItsDatedChoiceFitAtPhoneWidth() = checkEstimatedEid(1f)

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun estimatedEidTimeAndItsDatedChoiceFitAtDoubleTextSize() = checkEstimatedEid(2f)

    private fun checkEstimatedEid(scale: Float) {
        // Set the device scale before creating the composition. The sheet has its own Android window.
        RuntimeEnvironment.setFontScale(scale)
        val day = LocalDate.of(2027, 3, 11)
        val anchor = anchors(day).getValue(Prayer.AID_FITR).copy(displayZone = ZoneId.of("Africa/Tunis"))
        val name = prayerName(context, anchor.prayer)
        val switchText = context.getString(R.string.timetable_eid_silence_on_date, name)
        val datedLabel = context.getString(R.string.timetable_eid_estimated, gregorianDateLabel(day))
        val open = mutableStateOf(false)
        val chosen = mutableStateOf(false)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, scale),
                LocalLayoutDirection provides LayoutDirection.Rtl) {
                TunisianPrayerTimesTheme(fontFamily = AppFontFamily) {
                    Column(Modifier.background(PrayerSilencePalette.Surface)) {
                        CompactPrayerTimeRow(anchor.prayer, name, anchor, false, { open.value = true }, otherDate = day)
                        if (open.value) TimetablePrayerEditorSheet(onDismiss = { open.value = false }, otherDate = null) {
                            EidDateSilenceSwitch(name, day, chosen.value) { chosen.value = it }
                        }
                    }
                }
            }
        }
        val row = compose.onNodeWithTag("today_time_AID_FITR").assertIsDisplayed()
            .assert(hasText(name) and hasText("11 مارس") and hasText("07:00", substring = true))
        saveEidPreview("timetable-${(scale * 100).toInt()}", row.fetchSemanticsNode().boundsInWindow)
        row.performClick()
        val control = compose.onNodeWithTag("eid_date_silence").assertIsDisplayed()
            .assert(hasText(switchText) and hasText(datedLabel)).assertIsOff()
        control.performClick().assertIsOn()
        saveEidPreview("arabic-${(scale * 100).toInt()}")
        for (text in listOf(switchText, datedLabel)) {
            val layouts = mutableListOf<TextLayoutResult>()
            compose.onNodeWithText(text, useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            val layout = layouts.single()
            assertEquals("Editor font scale", scale, layout.layoutInput.density.fontScale, 0.01f)
            assertFalse("$text clipped vertically at $scale", layout.didOverflowHeight)
            for (line in 0 until layout.lineCount) {
                assertFalse("$text ellipsized at $scale", layout.isLineEllipsized(line))
                // RTL semantics may measure the paragraph wider than the text node. The ink still has to fit.
                val lineWidth = layout.getLineRight(line) - layout.getLineLeft(line)
                assertTrue("$text line width $lineWidth exceeds ${layout.size.width}", lineWidth <= layout.size.width + 1f)
            }
            assertEquals(text.length, layout.getLineEnd(layout.lineCount - 1))
        }
        control.performClick().assertIsOff()
    }

    private fun saveEidPreview(name: String, bounds: Rect? = null) {
        val output = File("build/outputs/eid-date-preview/$name.png")
        requireNotNull(output.parentFile).mkdirs()
        compose.runOnIdle {
            val view = WindowInspector.getGlobalWindowViews().last { it.isAttachedToWindow && it.width > 0 && it.height > 0 }
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            val preview = if (bounds == null) bitmap else Bitmap.createBitmap(bitmap, bounds.left.toInt(), bounds.top.toInt(),
                bounds.width.toInt(), bounds.height.toInt())
            output.outputStream().use { assertTrue(preview.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            if (preview !== bitmap) preview.recycle()
            bitmap.recycle()
        }
    }

    @Test fun actionablePrayerRowAnnouncesTimeNextAndSilenceWithOneEditorAction() {
        val anchor = PrayerTimelineAnchor.demo(Prayer.JOMOAA, 12, 13)
        val summary = "إسكات من 12:15 إلى 12:30"
        var opened = 0
        compose.setContent {
            TunisianPrayerTimesTheme {
                CompactPrayerTimeRow(
                    Prayer.JOMOAA, "الجمعة", anchor, true,
                    onOpenEditor = { opened++ }, silenceSummary = summary,
                )
            }
        }
        compose.onAllNodes(hasClickAction()).assertCountEquals(1)
        compose.onNodeWithTag("today_time_JOMOAA").assertHasClickAction()
            .assert(hasText("الجمعة") and hasText("12:13", substring = true))
            .assert(hasText(context.getString(R.string.prayer_timeline_up_next)) and hasText(summary))
            .performClick()
        assertEquals(1, opened)
    }

    @Test fun compactFridayClockOpensItsEditor() {
        val anchor = PrayerTimelineAnchor.demo(Prayer.JOMOAA, 12, 13)
        var edits = 0
        compose.setContent {
            TunisianPrayerTimesTheme {
                CompactPrayerTimeRow(Prayer.JOMOAA, "الجمعة", anchor, true, { edits++ })
            }
        }
        compose.onNodeWithText("12:13", substring = true).assertIsDisplayed().performClick()
        compose.onNodeWithText(context.getString(R.string.prayer_timeline_up_next)).assertIsDisplayed()
        assertEquals(1, edits)
    }

    @Test fun sunriseShowsPhoneClockAndExplainsItsDayOffset() {
        val sunrise = EventTime(TimeEvent.SUNRISE, Instant.parse("2026-02-11T00:10:00Z"), EventStatus.ESTIMATED)
        compose.setContent {
            TunisianPrayerTimesTheme {
                CompactSunriseRow(sunrise, LocalDate.parse("2026-02-11"), ZoneId.of("America/New_York"))
            }
        }
        compose.onNodeWithTag("today_time_SUNRISE")
            .assert(hasText(context.getString(R.string.adhkar_shuruk)) and hasText("19:10", substring = true))
        compose.onNodeWithTag("marker_day_SUNRISE", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithTag("marker_estimated_SUNRISE", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test fun dismissingSetupKeepsTheCompactTimetableCohort() {
        PrefsManager.initializeFirstRun(context)
        PrefsManager.completeFirstRun(context, FirstRunPlaceChoice.Browse(PrayerPlace.Inm(615), null))
        PrefsManager.setPlaceProvisional(context, false)
        compose.setContent { TunisianPrayerTimesTheme { FirstRunFeatureSuggestion() } }
        compose.onNodeWithText(context.getString(R.string.today_dismiss_setup)).performClick()
        compose.onNodeWithTag("first_timetable_setup").assertDoesNotExist()
        assertFalse(PrefsManager.isFirstRunSetupSuggested(context))
        assertTrue(PrefsManager.usesPlaceOnboarding(context))
    }
}
