package com.tunisianprayertimes.ui

import android.app.Application
import android.content.Context
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.core.app.ApplicationProvider
import com.tunisianprayertimes.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ar-rTN-w360dp-h800dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MosqueUpgradeIntroductionTest {
    private val animationScale = object : MotionDurationScale {
        override var scaleFactor = 1f
    }
    @get:Rule val compose = createComposeRule(effectContext = animationScale)
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test fun introductionFitsTheArabicPhoneScreen() {
        show(fontScale = 1f)
        compose.mainClock.advanceTimeBy(7_900)
        assertCaption(R.string.mosque_demo_prayer)
        assertIntroductionIsVisible(fontScale = 1f)
        compose.saveSettingsPreview("mosque-upgrade-intro/city-default")
    }

    @Test @Config(qualifiers = "ar-rTN-w320dp-h640dp-mdpi")
    fun introductionAndBothActionsFitWithDoubleSizeArabicText() {
        show(fontScale = 2f)
        assertCaption(R.string.first_silence_office)
        assertIntroductionIsVisible(fontScale = 2f)
        compose.saveSettingsPreview("mosque-upgrade-intro/city-large-office")

        compose.mainClock.advanceTimeBy(7_900)
        assertCaption(R.string.mosque_demo_prayer)
        assertIntroductionIsVisible(fontScale = 2f)
        compose.saveSettingsPreview("mosque-upgrade-intro/city-large-prayer")

        compose.mainClock.advanceTimeBy(MOSQUE_DEMO_DURATION_MS.toLong())
        assertCaption(R.string.first_silence_restored)
        assertIntroductionIsVisible(fontScale = 2f)
        compose.saveSettingsPreview("mosque-upgrade-intro/city-large-resting")
    }

    @Test fun demonstrationShowsArrivalPrayerAndDepartureAndCanBeReplayed() {
        show(fontScale = 1f)
        assertCaption(R.string.first_silence_office)
        compose.mainClock.advanceTimeBy(1_900)
        assertCaption(R.string.first_silence_approach)
        compose.mainClock.advanceTimeBy(4_600)
        assertCaption(R.string.mosque_demo_arrival)
        compose.mainClock.advanceTimeBy(1_200)
        assertCaption(R.string.mosque_demo_prayer)
        compose.mainClock.advanceTimeBy(1_900)
        assertCaption(R.string.mosque_demo_arrival)
        compose.mainClock.advanceTimeBy(1_500)
        assertCaption(R.string.first_silence_restored)
        compose.onNodeWithText(context.getString(R.string.mosque_demo_replay))
            .assertIsDisplayed()
            .performSemanticsAction(SemanticsActions.OnClick) { assertTrue(it()) }
        val office = compose.onNodeWithText(context.getString(R.string.first_silence_office))
        compose.waitUntil(5_000) {
            compose.mainClock.advanceTimeByFrame()
            office.isDisplayed()
        }
    }

    @Test fun disabledMotionShowsAStillAndAdvancesOnDemand() {
        animationScale.scaleFactor = 0f
        show(fontScale = 1f)
        compose.mainClock.autoAdvance = true
        assertCaption(R.string.first_silence_office)
        assertIntroductionIsVisible(fontScale = 1f, replay = false)
        compose.onNodeWithText(context.getString(R.string.mosque_demo_replay)).assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.mosque_demo_next))
            .assertIsDisplayed().performClick()
        assertCaption(R.string.mosque_demo_prayer)
        compose.saveSettingsPreview("mosque-upgrade-intro/city-reduced-prayer")
    }

    @Test fun soundChangesOnlyAsTheWalkerCrossesTheSouthEntrance() {
        var changes = 0
        var muted = false
        for (ms in 0..MOSQUE_PREVIEW_DURATION_MS) {
            val frame = cityWalkerAt(ms.toFloat())
            val inside = frame.position.x in MosqueFootprint.left..MosqueFootprint.right &&
                frame.position.y in MosqueFootprint.top..MosqueFootprint.bottom
            assertEquals("boundary at $ms", inside, frame.phone.silenced)
            if (muted != frame.phone.silenced) {
                muted = frame.phone.silenced
                assertEquals(if (muted) previewArrivalMs else previewDepartureMs, ms)
                assertEquals(MosqueDoor.x, frame.position.x, 0.001f)
                assertEquals(MosqueDoor.y, frame.position.y, 0.08f)
                assertEquals(if (muted) -1f else 1f, frame.direction.y, 0.01f)
                assertEquals(0f, frame.phone.cue, 0f)
                assertEquals(1f, frame.phoneVisible, 0f)
                changes++
            }
        }
        assertEquals(2, changes)
        assertFalse(muted)
    }

    @Test fun heLeavesTheOfficeWalksPastTheHousesAndUsesTheCrosswalk() {
        val start = cityWalkerAt(0f)
        assertEquals(OfficeDoor.x, start.position.x, 0f)
        assertTrue(start.position.y < OfficeDoor.y)
        assertEquals(0f, start.officeOpen, 0f)
        assertEquals(1f, cityWalkerAt(900f).officeOpen, 0f)
        var crossed = false
        var turnedNorth = false
        for (ms in previewLeaveWorkMs..previewArrivalMs step 10) {
            val p = cityWalkerAt(ms.toFloat()).position
            if (p.x in 103f..161f) assertTrue(p.y > 203f)
            if (p.x in 171f..202f) {
                assertTrue(p.y in 213f..233f)
                crossed = true
            }
            if (p.x in 210f..224f && p.y in 189f..203f) turnedNorth = true
        }
        assertTrue(crossed && turnedNorth)
        assertEquals(start.position, cityWalkerAt(previewBackAtWorkMs.toFloat()).position)
    }

    @Test fun cameraShowsTheWholeTownAndParksAtTheDoorway() {
        val overview = cityCamera(165f)
        assertTrue(overview.project(OfficeDoor).x > 3f)
        assertTrue(overview.project(MosqueFootprint.topRight).x < 222f)
        val close = cityCamera(cityWalkLength)
        assertTrue(close.zoom > 1.6f * overview.zoom)
        assertTrue(close.project(MosqueFootprint.topLeft).y > 22f)
        assertTrue(close.project(MosqueFootprint.bottomRight).x < 219f)
        assertTrue(close.project(MosqueDoor).y < 170f)
        var last: Offset? = null
        for (ms in 0..MOSQUE_PREVIEW_DURATION_MS step 10) {
            val frame = cityWalkerAt(ms.toFloat())
            val view = cityCamera(frame.distance)
            if ((frame.position - MosqueDoor).getDistance() <= 9f) {
                assertEquals(close, view)
                assertEquals(1f, mosqueReveal(frame.distance), 0f)
            }
            val p = view.project(frame.position)
            assertTrue("walker at $ms: $p", p.x in 16f..208f && p.y in 44f..191f)
            last?.let { assertTrue((p - it).getDistance() < 2f) }
            last = p
        }
    }

    @Test fun phoneIsPocketedAndBothFeetSettleOnTheIndoorRug() {
        val start = cityWalkerAt(previewPrayerStartMs - 325f)
        assertEquals(PrayerRug, start.position)
        assertEquals(0f, start.phoneVisible, 0f)
        assertEquals(1f, start.raisedHands, 0f)
        val prayer = cityWalkerAt(previewPrayerStartMs.toFloat())
        assertEquals(PrayerRug, prayer.position)
        assertEquals(0f, prayer.raisedHands, 0f)
        assertEquals(1f, prayer.prayer, 0f)
        assertEquals(0f, prayer.phoneVisible, 0f)
        assertEquals(1f, prayer.phone.focus, 0f)
        assertEquals(Offset(0f, -1f), prayer.direction)
        assertEquals(0f, prayer.left.lift, 0f)
        assertEquals(0f, prayer.right.lift, 0f)
        for (ms in previewPrayerStartMs..(previewPrayerEndMs - 300) step 16) {
            assertEquals(prayer, cityWalkerAt(ms.toFloat()))
        }
        assertEquals(1f, cityWalkerAt(previewDepartureMs.toFloat()).phoneVisible, 0f)
    }

    @Test fun alternatingFeetHaveStableContactAlongBothLegsOfTheTrip() {
        fun planted(a: CityFoot, b: CityFoot) = a.ground == b.ground && a.lift == 0f && b.lift == 0f
        for (range in listOf(0..previewPrayerStartMs, previewPrayerEndMs..previewBackAtWorkMs)) {
            var previous = cityWalkerAt(range.first.toFloat())
            val steps = mutableListOf<Boolean>()
            for (ms in range step 5) {
                val current = cityWalkerAt(ms.toFloat())
                if (current.returning == previous.returning) {
                    assertTrue("lost contact at $ms", planted(previous.left, current.left) || planted(previous.right, current.right))
                }
                if (current.left.lift > 0f && previous.left.lift == 0f) steps.add(true)
                if (current.right.lift > 0f && previous.right.lift == 0f) steps.add(false)
                previous = current
            }
            assertEquals(24, steps.size)
            assertTrue(steps.zipWithNext().all { (a, b) -> a != b })
        }
    }

    private fun show(fontScale: Float) {
        RuntimeEnvironment.setFontScale(fontScale)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            AndroidAppTheme { MosqueUpgradeIntroduction(onSetup = {}, onContinue = {}) }
        }
        compose.mainClock.advanceTimeBy(300)
    }

    private fun assertCaption(id: Int) = compose.onNodeWithText(context.getString(id)).assertIsDisplayed()

    private fun assertIntroductionIsVisible(fontScale: Float, replay: Boolean = true) {
        listOf(
            R.string.mosque_upgrade_intro_title,
            R.string.mosque_upgrade_intro_setup,
            R.string.mosque_upgrade_intro_continue,
        ).forEach {
            val text = context.getString(it)
            val node = compose.onNodeWithText(text).assertIsDisplayed()
            val unclipped = node.getUnclippedBoundsInRoot()
            val visible = node.getBoundsInRoot()
            assertEquals(text, (unclipped.bottom - unclipped.top).value, (visible.bottom - visible.top).value, 0.5f)
        }
        compose.onNodeWithContentDescription(context.getString(R.string.mosque_demo_description)).assertIsDisplayed()
        if (replay) compose.onNodeWithTag("mosque_upgrade_replay").assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(context.getString(R.string.mosque_upgrade_intro_title))
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertEquals(fontScale, layouts.single().layoutInput.density.fontScale, 0f)
    }
}
