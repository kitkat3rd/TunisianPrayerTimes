package com.tunisianprayertimes.mosque

import android.app.Application
import com.tunisianprayertimes.mosque.presence.PresenceState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The saved hall is about 111 m square. Its east wall is at longitude 0.001, where 0.00001 degrees is 1.1 m. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class, shadows = [AvailablePlayServices::class],
    instrumentedPackages = ["com.google.android.gms.common"])
class MosqueWalkOutTest : MosqueGraceFixture() {
    /** From the middle of the hall to 2 m short of its east wall. */
    private fun walkToTheDoor(from: Long) {
        fixAtLongitude(from, 0.0005)
        fixAtLongitude(from + 20, 0.00080)
        fixAtLongitude(from + 22, 0.00090)
        fixAtLongitude(from + 24, 0.00098)
        assertTrue(requested())
    }

    @Test fun aWalkOutLiftsSilenceOnTheSecondReadingOutsideAndAReadingBackAtTheDoorRestoresIt() {
        begin(secondsBeforeEnd = 180)
        fix(-180)
        fix(-172)
        fix(-164)
        assertEquals(PresenceState.VISIT_CONFIRMED, requireNotNull(plan()).state)
        walkToTheDoor(-120)
        fixAtLongitude(-94, 0.00102)
        assertTrue("one reading 2 m outside", requested())
        fixAtLongitude(-92, 0.00107)
        assertFalse("walking on, 8 m outside", requested())
        val watching = requireNotNull(plan())
        assertEquals(PresenceState.ACQUIRING, watching.state)
        assertTrue("a short precise check follows a release", watching.highAccuracy)

        fixAtLongitude(-90, 0.00096)
        assertTrue("back indoors beside the last indoor reading", requested())
        assertEquals(PresenceState.VISIT_CONFIRMED, requireNotNull(plan()).state)
        endAlarm()
        assertTrue("the restored visit continues past the nominal end like any other", requested())
    }

    @Test fun afterTheNominalEndAReleaseIsFinalSoItWaitsForThreeReadingsBeyondTheWall() {
        begin()
        confirm()
        endAlarm()
        assertTrue(requested())
        walkToTheDoor(40)
        fixAtLongitude(66, 0.00102)
        fixAtLongitude(68, 0.00107)
        assertTrue("this would have lifted silence inside the nominal window", requested())
        fixAtLongitude(70, 0.00112)
        assertTrue(requested())
        fixAtLongitude(72, 0.00117)
        assertFalse(requested())
        assertNull("the monitor stops with the visit", plan())
    }

    @Test fun theMotionSensorBringsPreciseReadingsForwardForTheCurrentWindowOnly() {
        begin(secondsBeforeEnd = 180)
        // At rest 67 m from the wall: the first closer look ends after twenty seconds.
        for (second in -180L..-158L step 2L) fix(second, inside = false)
        val resting = requireNotNull(plan())
        assertFalse(resting.highAccuracy)
        assertTrue(resting.watchesMotion)

        MosqueSilenceMonitor.onMotion(context, "another window")
        assertFalse(requireNotNull(plan()).highAccuracy)
        MosqueSilenceMonitor.onMotion(context, token)
        val walking = requireNotNull(plan())
        assertTrue(walking.highAccuracy)
        assertFalse("no visit yet, and precise readings already show any movement", walking.watchesMotion)
        assertTrue(walking.generation > resting.generation)
        assertFalse("motion alone never silences", requested())
    }
}
