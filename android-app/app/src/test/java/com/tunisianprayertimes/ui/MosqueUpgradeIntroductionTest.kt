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
        compose.mainClock.advanceTimeBy(6_900)
        assertCaption(R.string.mosque_demo_prayer)
        assertIntroductionIsVisible(fontScale = 1f)
        compose.saveSettingsPreview("mosque-upgrade-intro/courtyard-default")
    }

    @Test @Config(qualifiers = "ar-rTN-w320dp-h640dp-mdpi")
    fun introductionAndBothActionsFitWithDoubleSizeArabicText() {
        show(fontScale = 2f)
        assertCaption(R.string.first_silence_office)
        assertIntroductionIsVisible(fontScale = 2f)
        compose.saveSettingsPreview("mosque-upgrade-intro/courtyard-large-approach")

        compose.mainClock.advanceTimeBy(6_900)
        assertCaption(R.string.mosque_demo_prayer)
        assertIntroductionIsVisible(fontScale = 2f)
        compose.saveSettingsPreview("mosque-upgrade-intro/courtyard-large-prayer")

        compose.mainClock.advanceTimeBy(MOSQUE_DEMO_DURATION_MS.toLong())
        assertCaption(R.string.first_silence_restored)
        assertIntroductionIsVisible(fontScale = 2f)
        compose.saveSettingsPreview("mosque-upgrade-intro/courtyard-large-resting")
    }

    @Test fun demonstrationShowsArrivalPrayerAndDepartureAndCanBeReplayed() {
        show(fontScale = 1f)
        assertCaption(R.string.first_silence_office)
        compose.mainClock.advanceTimeBy(3_200)
        assertCaption(R.string.first_silence_approach)
        compose.mainClock.advanceTimeBy(2_000)
        assertCaption(R.string.mosque_demo_arrival)
        compose.mainClock.advanceTimeBy(1_700)
        assertCaption(R.string.mosque_demo_prayer)
        compose.mainClock.advanceTimeBy(2_000)
        assertCaption(R.string.mosque_demo_arrival)
        compose.mainClock.advanceTimeBy(2_500)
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
        compose.saveSettingsPreview("mosque-upgrade-intro/courtyard-reduced-prayer")
    }

    @Test fun phoneSilencesInsideTheBoundaryAndRestoresSoundAfterThePersonLeaves() {
        val approach = mosqueDemoFrame(2_600f)
        val justInside = mosqueDemoFrame(2_900f)
        val arrival = mosqueDemoFrame(3_345f)
        val settling = mosqueDemoFrame(4_430f)
        val prayer = mosqueDemoFrame(5_500f)
        val turning = mosqueDemoFrame(7_750f)
        val departure = mosqueDemoFrame(8_500f)
        val justOutside = mosqueDemoFrame(9_525f)
        val restored = mosqueDemoFrame(10_235f)

        assertTrue(approach.position.y > MOSQUE_DEMO_FRONT_EDGE)
        assertFalse(approach.phase.silenced)
        assertEquals(0f, approach.facingMosque, 0f)
        assertEquals(1f, approach.soundCue, 0f)
        assertTrue(justInside.position.y < MOSQUE_DEMO_FRONT_EDGE)
        assertFalse(justInside.phase.silenced)
        assertTrue(arrival.position.y < MOSQUE_DEMO_FRONT_EDGE)
        assertTrue(arrival.farFoot.ground.y < MOSQUE_DEMO_FRONT_EDGE)
        assertTrue(arrival.nearFoot.ground.y < MOSQUE_DEMO_FRONT_EDGE)
        assertEquals(0f, arrival.farFoot.lift, 0f)
        assertEquals(0f, arrival.nearFoot.lift, 0f)
        assertTrue(arrival.phase.silenced)
        assertTrue(arrival.soundCue in 0f..<1f)
        assertEquals(prayer.position, settling.position)
        assertTrue(settling.facingMosque in 0f..<1f)
        assertTrue(settling.foldedHands > 0f && settling.foldedHands < 1f)
        assertEquals(0f, settling.handsetOpacity, 0f)
        assertEquals(prayer, mosqueDemoFrame(6_900f))
        assertEquals(1f, prayer.facingMosque, 0f)
        assertEquals(0f, prayer.facing, 0f)
        assertEquals(1f, prayer.foldedHands, 0f)
        assertEquals(0f, prayer.walkStrength, 0f)
        assertEquals(0f, prayer.farFoot.lift, 0f)
        assertEquals(0f, prayer.nearFoot.lift, 0f)
        assertEquals(0f, prayer.handsetOpacity, 0f)
        assertEquals(1f, prayer.boundaryFocus, 0f)
        assertEquals(prayer.position, turning.position)
        assertEquals(prayer.farFoot.ground, turning.farFoot.ground)
        assertEquals(prayer.nearFoot.ground, turning.nearFoot.ground)
        assertEquals(0f, turning.farFoot.lift, 0f)
        assertEquals(0f, turning.nearFoot.lift, 0f)
        assertTrue(turning.facing > -1f && turning.facing < prayer.facing)
        assertTrue(turning.facingMosque in 0f..<1f)
        assertTrue(departure.position.y > prayer.position.y)
        assertTrue(departure.phase.silenced)
        assertEquals(-1f, departure.facing, 0.001f)
        assertEquals(0f, departure.facingMosque, 0f)
        assertTrue(justOutside.position.y > MOSQUE_DEMO_FRONT_EDGE)
        assertTrue(justOutside.phase.silenced)
        assertTrue(restored.farFoot.ground.y > MOSQUE_DEMO_FRONT_EDGE)
        assertTrue(restored.nearFoot.ground.y > MOSQUE_DEMO_FRONT_EDGE)
        assertEquals(0f, restored.farFoot.lift, 0f)
        assertEquals(0f, restored.nearFoot.lift, 0f)
        assertFalse(restored.phase.silenced)
        assertTrue(restored.soundCue in 0f..<1f)
        assertEquals(0f, mosqueDemoFrame(MOSQUE_DEMO_DURATION_MS.toFloat()).boundaryFocus, 0f)
    }

    @Test fun visitorSlowsAndTurnsBeforeHoldingStillThenLooksAndStepsAway() {
        fun distanceOverLast300ms(time: Float) =
            (mosqueDemoFrame(time).position - mosqueDemoFrame(time - 300f).position).getDistance()

        assertTrue(distanceOverLast300ms(3_550f) > distanceOverLast300ms(3_960f))
        assertTrue(distanceOverLast300ms(3_960f) > distanceOverLast300ms(4_370f))
        val pocketing = mosqueDemoFrame(3_990f)
        assertTrue(pocketing.headFacing < pocketing.facing)
        assertTrue(pocketing.farFoot.facing < pocketing.nearFoot.facing)
        assertTrue(pocketing.handAtPocket > 0.5f && pocketing.handsetOpacity in 0.01f..0.99f)
        assertEquals(0f, pocketing.foldedHands, 0f)

        val still = mosqueDemoFrame(4_900f)
        assertEquals(MosqueDemoPhase.Prayer, still.phase)
        assertEquals(0f, still.weightShift, 0f)
        assertEquals(0f, still.headFacing, 0f)
        assertEquals(0f, still.farFoot.facing, 0f)
        assertEquals(0f, still.nearFoot.facing, 0f)
        for (time in 4_900 until 7_300 step 16) assertEquals(still, mosqueDemoFrame(time.toFloat()))

        val turning = mosqueDemoFrame(7_850f)
        assertTrue(turning.headFacing < turning.facing)
        assertTrue(turning.weightShift > 0f)
        assertEquals(0f, turning.foldedHands, 0f)
        assertEquals(0f, turning.handsetOpacity, 0f)
        val pushOff = mosqueDemoFrame(8_010f)
        assertEquals(still.nearFoot.ground, pushOff.nearFoot.ground)
        assertEquals(still.farFoot.ground, pushOff.farFoot.ground)
        assertTrue(pushOff.nearFoot.facing < -0.5f)
        assertTrue(pushOff.farFoot.facing < -0.8f)
        val firstStep = mosqueDemoFrame(8_240f)
        assertTrue(firstStep.farFoot.lift > 0f)
        assertTrue(firstStep.farFoot.facing < firstStep.nearFoot.facing)
        assertEquals(still.nearFoot.ground, firstStep.nearFoot.ground)
        assertEquals(0f, firstStep.handsetOpacity, 0f)
        val landing = mosqueDemoFrame(8_390f)
        val firstStride = landing.farFoot.ground - still.farFoot.ground
        assertTrue(firstStride.x < 0f && firstStride.y > 0f && firstStride.getDistance() < 12f)
        assertEquals(0f, landing.farFoot.lift, 0f)
        assertTrue(landing.farFoot.pitch < 0f)
        assertEquals(still.nearFoot.ground, landing.nearFoot.ground)
        assertEquals(1f, mosqueDemoFrame(8_900f).handsetOpacity, 0f)
    }

    @Test fun oneFootStaysPlantedWhileTheOtherSwingsInEachDirection() {
        for (start in listOf(650f, 7_950f)) {
            val nearSwingStart = mosqueDemoFrame(start + 770f)
            val nearSwingEnd = mosqueDemoFrame(start + 920f)
            assertNotEquals(nearSwingStart.position, nearSwingEnd.position)
            assertEquals(nearSwingStart.farFoot, nearSwingEnd.farFoot)
            assertEquals(0f, nearSwingStart.farFoot.lift, 0f)
            assertTrue(nearSwingStart.nearFoot.lift > 0f)
            assertNotEquals(nearSwingStart.nearFoot.ground, nearSwingEnd.nearFoot.ground)

            val farSwingStart = mosqueDemoFrame(start + 1_190f)
            val farSwingEnd = mosqueDemoFrame(start + 1_300f)
            assertNotEquals(farSwingStart.position, farSwingEnd.position)
            assertEquals(farSwingStart.nearFoot, farSwingEnd.nearFoot)
            assertEquals(0f, farSwingStart.nearFoot.lift, 0f)
            assertTrue(farSwingStart.farFoot.lift > 0f)
            assertNotEquals(farSwingStart.farFoot.ground, farSwingEnd.farFoot.ground)
        }
    }

    @Test fun eachWalkUsesEvenFootfallsAndRollsFromToeOffToHeelStrike() {
        fun planted(from: MosqueDemoFoot, to: MosqueDemoFoot) =
            from.lift == 0f && to.lift == 0f && from.ground == to.ground

        for (walk in listOf(650..4_370, 7_950..11_450)) {
            val frames = (walk step 10).map { mosqueDemoFrame(it.toFloat()) }
            val swings = mutableListOf<Boolean>()
            val landingSpans = mutableListOf<Float>()
            var swingStart = Offset.Zero
            for ((before, after) in frames.zipWithNext()) {
                assertTrue(planted(before.farFoot, after.farFoot) || planted(before.nearFoot, after.nearFoot))
                for (near in listOf(false, true)) {
                    val from = if (near) before.nearFoot else before.farFoot
                    val to = if (near) after.nearFoot else after.farFoot
                    if (from.lift == 0f && to.lift > 0f) {
                        assertTrue(from.pitch > 0f)
                        swingStart = from.ground
                        swings.add(near)
                    }
                    if (from.lift > 0f && to.lift == 0f) {
                        assertTrue(to.pitch < 0f)
                        val supportingFoot = if (near) after.farFoot else after.nearFoot
                        landingSpans.add((to.ground - supportingFoot.ground).getDistance())
                        assertTrue((to.ground - swingStart).getDistance() < 30f)
                    }
                }
            }
            assertEquals(listOf(false, true, false, true, false, true, false, true), swings)
            assertEquals(swings.size, landingSpans.size)
            val movingSteps = landingSpans.drop(1).dropLast(2)
            assertTrue(movingSteps.all { it in 13.5f..15f })
            assertTrue(movingSteps.max() - movingSteps.min() < 0.4f)
            assertTrue(landingSpans.all { it < 16.25f })
            assertEquals(0f, frames.last().farFoot.pitch, 0f)
            assertEquals(0f, frames.last().nearFoot.pitch, 0f)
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
