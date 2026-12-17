package com.tunisianprayertimes.ui

import com.tunisianprayertimes.MapOffset
import com.tunisianprayertimes.QiblaMapPoint
import com.tunisianprayertimes.qiblaWallSegment
import com.tunisianprayertimes.trueMapAngle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QiblaMapSessionTest {
    private val session = QiblaMapSession().apply { showMap(true) }
    private val room = QiblaMapPoint(48.85579, 2.36452)

    @Test
    fun pickAnotherWallWithoutLosingTheOriginalMapOrClaimingAlignment() {
        val north = qiblaWallSegment(MapOffset(-8.0, -5.0), MapOffset(8.0, -5.0))!!
        val east = qiblaWallSegment(MapOffset(8.0, -5.0), MapOffset(8.0, 10.0))!!
        val walls = listOf(north, east)
        session.zoom = 14.0
        session.chooseWall()
        session.zoom = 18.0
        assertFalse(session.needsGyro)
        session.wallTap(MapOffset(0.0, 0.0), walls, .15, room.latitude)
        assertEquals(QiblaWallHint.Miss, session.wallHint)
        assertFalse(session.canConfirm)
        session.wallTap(MapOffset(8.2, 1.0), walls, .15, room.latitude)
        assertEquals(east, session.selectedWall)
        assertEquals(90.0, session.rotation, .001)
        assertFalse(session.tracking)
        assertTrue(session.needsGyro)
        session.stepBack()
        assertEquals(QiblaMapTool.Walls, session.tool)
        assertEquals(0.0, session.rotation, .001)
        assertNull(session.selectedWall)
        session.wallTap(MapOffset(-3.0, -5.0), walls, .15, room.latitude)
        assertEquals(north, session.selectedWall)
        assertFalse(session.tracking)
        session.stepBack()
        session.stepBack()
        assertEquals(QiblaMapTool.View, session.tool)
        assertEquals(14.0, session.zoom!!, .001)
    }

    @Test
    fun manualWallCanBeDrawnEitherWayAndRejectsAmbiguousEndpoints() {
        val west = MapOffset(-7.0, 5.0)
        val east = MapOffset(7.0, 5.0)
        for ((a, b) in listOf(west to east, east to west)) {
            session.chooseWall()
            session.drawWall()
            fun tap(p: MapOffset) = session.wallTap(p, emptyList(), .15, room.latitude)
            tap(a)
            tap(a)
            assertEquals(QiblaWallHint.TooShort, session.wallHint)
            assertFalse(session.needsGyro)
            tap(MapOffset(b.x, -5.0))
            assertEquals(QiblaWallHint.ThroughPin, session.wallHint)
            assertFalse(session.canConfirm)
            tap(b)
            assertTrue(session.previewingWall)
            assertEquals(180.0, session.rotation, .001)
            assertFalse(session.tracking)
            session.cancelEdit()
        }
    }

    @Test
    fun updatingThePinDuringThePreviewReturnsToThePickerBeforeUsingTheNewBuilding() {
        session.chooseWall()
        val wall = qiblaWallSegment(MapOffset(8.0, -4.0), MapOffset(8.0, 4.0))!!
        session.faceWall(wall, room.latitude)
        assertTrue(session.previewingWall)
        session.editPosition()
        session.zoom = 18.0
        session.previewPin = room
        session.applyPin()
        assertEquals(QiblaMapTool.Walls, session.tool)
        assertEquals(room, session.pin)
        assertNull(session.selectedWall)
        assertFalse(session.needsGyro)
        assertFalse(session.canConfirm)
        session.wallTap(MapOffset(1.0, 2.0), emptyList(), .15, room.latitude)
        assertNull(session.wallHint)
    }

    @Test
    fun theLocateButtonStaysInTheWallPickerEvenIfTheIndoorFixFails() {
        session.editPosition()
        session.zoom = 18.0
        session.previewPin = room
        session.applyPin()
        session.chooseWall()
        session.requestLocation()
        session.finishLocation(found = false)
        assertEquals(QiblaMapTool.Walls, session.tool)
        assertEquals(room, session.pin)
        session.requestLocation()
        session.finishLocation(found = true)
        assertEquals(QiblaMapTool.Walls, session.tool)
        assertNull(session.pin)
        assertNull(session.selectedWall)
    }

    @Test
    fun changingAnInaccuratePinReturnsToChoosingWallsWithoutAStaleLine() {
        session.zoom = 17.0
        session.chooseWall()
        session.drawWall()
        session.wallTap(MapOffset(3.0, 5.0), emptyList(), .15, room.latitude)
        session.editPosition()
        session.previewPin = room
        session.applyPin()
        assertEquals(room, session.pin)
        assertEquals(QiblaMapTool.Walls, session.tool)
        assertNull(session.wallStart)
        assertFalse(session.drawingWall)
        assertFalse(session.tracking)
    }

    @Test
    fun cannotLockDefaultNorthWithoutSelectingAReferenceEvenWithFreshMotionData() {
        session.startAlignment()
        session.gyroUpdate(90.0, 0f, 20, 0, 119.0)
        assertFalse(session.canConfirm)
        assertFalse(session.confirmDirection(room.latitude, 119.0, 30, 0))
        session.faceLandmark(Double.NaN, 1.0)
        session.faceLandmark(0.0, 0.0)
        assertFalse(session.canConfirm)
        session.faceLandmark(360.0, 90.0)
        assertEquals(QiblaSight.Landmark, session.sight)
        assertEquals(90.0, session.landmarkDistance!!, 0.0)
        assertTrue(session.canConfirm)
        assertTrue(session.confirmDirection(room.latitude, 119.0, 45, 0))
        assertEquals(0.0, session.corrected!!.headingDegrees!!, 0.0)
    }

    @Test
    fun nearbyLandmarkWaitsForPositionAndRecomputesTheFacingSideAfterMovingThePin() {
        val east = QiblaMapPoint(room.latitude, room.longitude + .0002)
        session.zoom = 17.0
        session.selectLandmark(room, east, 25f)
        assertEquals(QiblaMapTool.Position, session.tool)
        assertEquals(east, session.pendingLandmark)
        assertFalse(session.needsGyro)
        session.previewPin = QiblaMapPoint(room.latitude, room.longitude + .0004)
        session.applyPin()
        assertEquals(QiblaMapTool.Align, session.tool)
        assertEquals(270.0, session.rotation, .01)
        assertNull(session.pendingLandmark)
        assertTrue(session.needsGyro)
        assertFalse(session.tracking)
    }

    @Test
    fun distantLandmarkWithGoodFixCanBeUsedImmediatelyButACityCenterRequiresConfirmation() {
        val landmark = QiblaMapPoint(room.latitude, room.longitude + .002)
        session.selectLandmark(room, landmark, 5f)
        assertEquals(QiblaMapTool.Align, session.tool)
        assertEquals(90.0, session.rotation, .01)
        session.cancelEdit()
        session.selectLandmark(room, landmark, null)
        assertEquals(QiblaMapTool.Position, session.tool)
        session.cancelEdit()
        assertNull(session.pendingLandmark)
        assertNull(session.pin)
    }

    @Test
    fun zoomedOutAndOffMapPointsCannotBecomeAPrayerPosition() {
        session.editPosition()
        session.previewPin = room
        session.zoom = 14.999
        session.applyPin()
        assertNull(session.pin)
        session.zoom = 16.0
        session.previewPin = QiblaMapPoint(87.0, 1.0)
        session.applyPin()
        assertNull(session.pin)
        session.previewPin = room
        assertTrue(session.canChoosePin)
        session.showMap(false)
        session.applyPin()
        assertNull(session.pin)
        assertNull(session.previewPin)
        assertNull(session.zoom)
    }

    @Test
    fun placingAPinIsAnExplicitChoiceAndCancelKeepsThePreviousPoint() {
        session.zoom = 17.0
        session.editPosition()
        session.previewPin = room
        assertNull(session.pin)
        session.applyPin()
        assertEquals(room, session.pin)
        session.editPosition()
        session.zoom = 20.0
        session.previewPin = QiblaMapPoint(48.0, 3.0)
        session.cancelEdit()
        assertEquals(17.0, session.zoom!!, 0.0)
        assertEquals(room, session.pin)
        assertNull(session.previewPin)
        session.showMap(false)
        assertEquals(room, session.pin)
        session.requestLocation()
        session.finishLocation(found = false)
        assertEquals(room, session.pin)
        session.requestLocation()
        session.editPosition()
        session.finishLocation(found = true)
        assertEquals(QiblaMapTool.Position, session.tool)
        assertEquals(room, session.pin)
        session.requestLocation()
        session.finishLocation(found = true)
        assertNull(session.pin)
    }

    @Test
    fun rotatingMapAloneCannotCalibrateAndCancellingUndoesIt() {
        session.startAlignment()
        session.rotateTo(-20.0)
        assertEquals(340.0, session.rotation, 0.0)
        assertFalse(session.confirmDirection(room.latitude, 119.0, 0, 0))
        assertFalse(session.tracking)
        session.cancelEdit()
        assertEquals(0.0, session.rotation, 0.0)
        assertEquals(QiblaMapTool.View, session.tool)
    }

    @Test
    fun withoutAGyroscopeTheMapRemainsAStaticReferenceOnly() {
        session.startAlignment()
        session.rotateTo(104.0)
        session.gyroUnavailable()
        assertTrue(session.confirmDirection(room.latitude, 119.0, 10, 0))
        assertFalse(session.tracking)
        assertTrue(session.staticDirection)
        assertFalse(session.expired)
        session.resetNorth()
        assertFalse(session.staticDirection)
    }

    @Test
    fun correctionIsSharedAcrossTabsAndDropsWhenDeviceOrientationChanges() {
        session.startAlignment()
        session.rotateTo(104.0)
        session.gyroUpdate(45.0, 65f, 0, 0, 119.0)
        assertFalse(session.confirmDirection(room.latitude, 119.0, 20, 0))
        session.gyroUpdate(355.0, 3f, 40, 0, 119.0)
        assertTrue(session.confirmDirection(room.latitude, 119.0, 50, 0))
        assertEquals(trueMapAngle(104.0, room.latitude), session.corrected!!.headingDegrees!!, 1e-8)
        session.showMap(false)
        assertTrue(session.needsGyro)
        for (t in 100L..2_500L step 50L) session.gyroUpdate(10.0, 3f, t, 0, 119.0)
        assertTrue(session.corrected!!.settledOnTarget)
        session.showMap(true)
        assertTrue(session.tracking)
        session.gyroUpdate(10.0, 3f, 2_550, 1, 119.0)
        assertFalse(session.tracking)
        assertTrue(session.expired)
        assertNull(session.corrected)
        session.startAlignment()
        assertFalse(session.expired)
    }

    @Test
    fun changingThePrayerPointInvalidatesManualTracking() {
        session.startAlignment()
        session.rotateTo(104.0)
        session.gyroUpdate(12.0, 0f, 100, 0, 119.0)
        session.confirmDirection(room.latitude, 119.0, 101, 0)
        session.editPosition()
        session.zoom = 16.0
        session.previewPin = room
        session.applyPin()
        assertFalse(session.needsGyro)
        assertNull(session.corrected)
        assertEquals(0.0, session.rotation, 0.0)
    }
}
