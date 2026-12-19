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
        assertCaption(R.string.first_silence_mosque_preview)
        assertCaption(R.string.mosque_demo_prayer)
        assertIntroductionIsVisible(fontScale = 1f)
        compose.saveSettingsPreview("mosque-upgrade-intro/city-default")
    }

    @Test @Config(qualifiers = "ar-rTN-w320dp-h640dp-mdpi")
    fun introductionAndBothActionsFitWithDoubleSizeArabicText() {
        show(fontScale = 2f)
        assertCaption(R.string.first_silence_outside)
        assertIntroductionIsVisible(fontScale = 2f)
        compose.saveSettingsPreview("mosque-upgrade-intro/city-large-office")

        compose.mainClock.advanceTimeBy(7_900)
        assertCaption(R.string.first_silence_mosque_preview)
        assertCaption(R.string.mosque_demo_prayer)
        assertIntroductionIsVisible(fontScale = 2f)
        compose.saveSettingsPreview("mosque-upgrade-intro/city-large-prayer")

        compose.mainClock.advanceTimeBy(4_300)
        assertCaption(R.string.first_silence_restored)
        assertIntroductionIsVisible(fontScale = 2f)
        compose.saveSettingsPreview("mosque-upgrade-intro/city-large-exit")

        compose.mainClock.advanceTimeBy(OFFICE_DURATION_MS.toLong())
        assertCaption(R.string.first_silence_never_muted)
        assertIntroductionIsVisible(fontScale = 2f, description = R.string.first_silence_office_description)
        compose.saveSettingsPreview("mosque-upgrade-intro/city-large-resting")
    }

    @Test fun demonstrationShowsArrivalPrayerAndDepartureAndCanBeReplayed() {
        show(fontScale = 1f)
        assertCaption(R.string.first_silence_outside)
        compose.mainClock.advanceTimeBy(1_900)
        assertCaption(R.string.first_silence_outside)
        compose.mainClock.advanceTimeBy(4_600)
        assertCaption(R.string.mosque_demo_arrival)
        compose.mainClock.advanceTimeBy(1_200)
        assertCaption(R.string.first_silence_mosque_preview)
        assertCaption(R.string.mosque_demo_prayer)
        compose.mainClock.advanceTimeBy(2_900)
        assertCaption(R.string.mosque_demo_arrival)
        compose.mainClock.advanceTimeBy(1_500)
        assertCaption(R.string.first_silence_restored)
        compose.mainClock.advanceTimeBy(OFFICE_PRAYER_MS.toLong())
        assertCaption(R.string.first_silence_outside)
        assertCaption(R.string.first_silence_audible)
        assertIntroductionIsVisible(fontScale = 1f, description = R.string.first_silence_office_description)
        compose.saveSettingsPreview("mosque-upgrade-intro/city-desk")
        compose.onNodeWithText(context.getString(R.string.mosque_demo_replay))
            .assertIsDisplayed()
            .performSemanticsAction(SemanticsActions.OnClick) { assertTrue(it()) }
        val audible = compose.onNodeWithText(context.getString(R.string.first_silence_audible))
        compose.waitUntil(5_000) {
            compose.mainClock.advanceTimeByFrame()
            audible.isDisplayed()
        }
    }

    @Test fun disabledMotionShowsAStillAndAdvancesOnDemand() {
        animationScale.scaleFactor = 0f
        show(fontScale = 1f)
        compose.mainClock.autoAdvance = true
        assertCaption(R.string.first_silence_outside)
        assertIntroductionIsVisible(fontScale = 1f, replay = false)
        compose.onNodeWithText(context.getString(R.string.mosque_demo_replay)).assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.mosque_demo_next))
            .assertIsDisplayed().performClick()
        assertCaption(R.string.first_silence_mosque_preview)
        assertCaption(R.string.mosque_demo_prayer)
        compose.saveSettingsPreview("mosque-upgrade-intro/city-reduced-prayer")
        compose.onNodeWithTag("mosque_upgrade_replay").performClick()
        assertCaption(R.string.first_silence_restored)
        compose.onNodeWithTag("mosque_upgrade_replay").performClick()
        assertCaption(R.string.first_silence_outside)
        assertCaption(R.string.first_silence_audible)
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
        assertEquals(start.position, cityWalkerAt(previewBackAtWorkMs.toFloat(), mosque = false).position)
        val outside = cityWalkerAt(MOSQUE_PREVIEW_DURATION_MS.toFloat())
        assertTrue(outside.position.y > MosqueDoor.y)
        assertEquals(MosqueDoor.x, outside.position.x, 0f)
        assertEquals(0f, outside.left.lift, 0f)
        assertEquals(0f, outside.right.lift, 0f)
        assertEquals(0f, mosqueReveal(outside.distance), 0f)
        assertFalse(outside.phone.silenced)
    }

    @Test fun cameraFollowsTheStreetThenParksAtTheDoorway() {
        val width = 360f
        val office = cityCamera(0f, width)
        assertTrue(office.project(OfficeDoor).x in 32f..width / 2)
        val crossing = cityCamera(165f, width)
        assertTrue(crossing.project(Offset(186f, 223f)).x in 140f..220f)
        assertTrue(crossing.project(Offset(186f, 223f)).y in 70f..170f)
        val close = cityCamera(cityWalkLength, width)
        assertTrue(close.project(MosqueFootprint.topLeft).x > 3f)
        assertTrue(close.project(MosqueFootprint.topLeft).y > 22f)
        assertTrue(close.project(MosqueFootprint.bottomRight).x < width - 3f)
        assertTrue(close.project(MosqueDoor).y < 170f)
        var last: Offset? = null
        for (ms in 0..previewBackAtWorkMs step 10) {
            val frame = cityWalkerAt(ms.toFloat(), mosque = false)
            val view = cityCamera(frame.distance, width)
            if ((frame.position - MosqueDoor).getDistance() <= 9f) {
                assertEquals(close, view)
                assertEquals(1f, mosqueReveal(frame.distance), 0f)
            }
            val p = view.project(frame.position)
            assertTrue("walker at $ms: $p", p.x in 16f..width - 16f && p.y in 41f..188f)
            last?.let { assertTrue((p - it).getDistance() < 2f) }
            last = p
        }
    }

    @Test fun visitorFitsTheStreetAtEveryZoomAndStaysInsideTheMap() {
        // A standing visitor is roughly half a car length and fits under the arch.
        val visitorHeight = 36f * VISITOR_SCALE
        val carLength = 24f
        val doorwayHeight = 30f
        assertTrue(visitorHeight in carLength * 0.4f..carLength * 0.67f)
        assertTrue(visitorHeight < doorwayHeight)
        for (mosque in listOf(true, false)) {
            val duration = if (mosque) MOSQUE_PREVIEW_DURATION_MS else previewBackAtWorkMs
            for (ms in 0..duration step 16) {
                val frame = cityWalkerAt(ms.toFloat(), mosque)
                val stance = (frame.left.ground - frame.right.ground).getDistance()
                assertTrue("Overextended stride at ${ms}ms", stance <= visitorHeight * 0.67f)
                for (width in listOf(250f, 310f, 380f, 472f, 640f, 800f)) {
                    val camera = cityCamera(frame.distance, width)
                    val feet = camera.project(frame.position)
                    val scale = camera.zoom * VISITOR_SCALE
                    val corner = camera.project(Offset(400f, 344f))
                    assertTrue("Exposed edge at $ms", camera.origin.x <= 0f && camera.origin.y <= 0f)
                    assertTrue("Unfilled row at $ms", corner.x >= width - 0.01f && corner.y >= CITY_VIEW_HEIGHT)
                    assertTrue("Tiny visitor at $ms", visitorHeight * camera.zoom >= 16f)
                    assertTrue("Clipped head at $ms", feet.y - 40f * scale >= 0f)
                    assertTrue("Clipped marker at $ms", feet.y + 6f * scale <= CITY_VIEW_HEIGHT)
                    assertTrue("Clipped visitor at $ms", feet.x in (18f * scale)..(width - 18f * scale))
                }
            }
        }
    }

    @Test fun crossStreetTrafficYieldsOnBothPasses() {
        var crossedOutbound = false
        var crossedReturning = false
        for (ms in 0..previewBackAtWorkMs step 5) {
            val visitor = cityWalkerAt(ms.toFloat(), mosque = false)
            if (visitor.position.x !in 165f..208f) continue
            val y = crossStreetCarY(ms.toFloat())
            assertTrue("Car reaches the crosswalk at $ms", visitor.position.y - y > 45f)
            assertEquals(y, crossStreetCarY(ms + 5f), 0f)
            if (visitor.returning) crossedReturning = true else crossedOutbound = true
        }
        assertTrue(crossedOutbound && crossedReturning)
    }

    @Test fun phoneIsPocketedAndBothFeetSettleOnTheIndoorRug() {
        val start = cityWalkerAt(previewPrayerStartMs + 325f)
        assertEquals(PrayerRug, start.position)
        assertEquals(0f, start.phoneVisible, 0f)
        assertEquals(1f, start.raisedHands, 0f)
        val prayer = cityWalkerAt(previewHandsFoldedMs.toFloat())
        assertEquals(PrayerRug, prayer.position)
        assertEquals(0f, prayer.raisedHands, 0f)
        assertEquals(1f, prayer.prayer, 0f)
        assertEquals(0f, prayer.phoneVisible, 0f)
        assertEquals(1f, prayer.phone.focus, 0f)
        assertEquals(Offset(0f, -1f), prayer.direction)
        assertEquals(0f, prayer.left.lift, 0f)
        assertEquals(0f, prayer.right.lift, 0f)
        var previousBow = 0f
        var deepest = 0f
        for (ms in previewHandsFoldedMs..previewPrayerEndMs step 16) {
            val pose = cityWalkerAt(ms.toFloat())
            assertEquals(prayer.copy(bow = pose.bow), pose)
            assertTrue(kotlin.math.abs(pose.bow - previousBow) < 0.05f)
            previousBow = pose.bow
            deepest = maxOf(deepest, pose.bow)
        }
        assertEquals(1f, deepest, 0f)
        assertEquals(0f, previousBow, 0f)
        assertEquals(1f, cityWalkerAt(previewDepartureMs.toFloat()).phoneVisible, 0f)
    }

    @Test fun alternatingFeetHaveStableContactAlongBothLegsOfTheTrip() {
        fun planted(a: CityFoot, b: CityFoot) = a.ground == b.ground && a.lift == 0f && b.lift == 0f
        fun checkWalk(range: IntRange, mosque: Boolean, expectedSteps: Int) {
            var previous = cityWalkerAt(range.first.toFloat(), mosque)
            val steps = mutableListOf<Boolean>()
            for (ms in range step 5) {
                val current = cityWalkerAt(ms.toFloat(), mosque)
                assertTrue("lost contact at $ms", planted(previous.left, current.left) || planted(previous.right, current.right))
                assertTrue((previous.left.ground - current.left.ground).getDistance() < 1.3f)
                assertTrue((previous.right.ground - current.right.ground).getDistance() < 1.3f)
                if (current.left.lift > 0f && previous.left.lift == 0f) steps.add(true)
                if (current.right.lift > 0f && previous.right.lift == 0f) steps.add(false)
                previous = current
            }
            assertEquals(expectedSteps, steps.size)
            assertTrue(steps.zipWithNext().all { (a, b) -> a != b })
        }
        checkWalk(0..previewPrayerStartMs, mosque = true, expectedSteps = 44)
        checkWalk(previewPrayerEndMs..previewTurnEndMs, mosque = true, expectedSteps = 3)
        checkWalk(previewTurnEndMs..MOSQUE_PREVIEW_DURATION_MS, mosque = true, expectedSteps = 8)
        checkWalk(previewTurnEndMs..previewBackAtWorkMs, mosque = false, expectedSteps = 44)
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

    private fun assertIntroductionIsVisible(
        fontScale: Float,
        replay: Boolean = true,
        description: Int = R.string.mosque_demo_description,
    ) {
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
        compose.onNodeWithContentDescription(context.getString(description)).assertIsDisplayed()
        val scene = compose.onNodeWithTag("mosque_upgrade_scene").getBoundsInRoot()
        val phone = compose.onNodeWithTag("mosque_upgrade_phone").assertIsDisplayed().getBoundsInRoot()
        assertTrue(scene.bottom <= phone.top)
        compose.onNodeWithTag("mosque_upgrade_phone_time").assertIsDisplayed()
        if (replay) compose.onNodeWithTag("mosque_upgrade_replay").assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(context.getString(R.string.mosque_upgrade_intro_title))
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertEquals(fontScale, layouts.single().layoutInput.density.fontScale, 0f)
    }
}
