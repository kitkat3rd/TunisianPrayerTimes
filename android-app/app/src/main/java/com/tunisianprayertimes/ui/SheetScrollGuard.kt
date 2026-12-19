package com.tunisianprayertimes.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity

/** Observes what the content consumed before allowing a fresh downward flick to close the sheet. */
internal class SheetScrollGuard(
    private val dismissVelocityPx: Float,
    private val dismiss: suspend () -> Unit,
) : NestedScrollConnection {
    private enum class Gesture { Started, PullingAtTop, Scrolled }

    private var gesture: Gesture? = null

    fun startGesture() {
        gesture = Gesture.Started
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput) return Offset.Zero
        if (gesture != null) {
            if (consumed.y != 0f) {
                gesture = Gesture.Scrolled
            } else if (available.y > 0f && gesture == Gesture.Started) {
                gesture = Gesture.PullingAtTop
            }
        }
        return Offset(x = 0f, y = available.y)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        val dismissOnRelease = gesture == Gesture.PullingAtTop && available.y >= dismissVelocityPx
        gesture = null
        if (!dismissOnRelease) return Velocity.Zero

        dismiss()
        return Velocity(x = 0f, y = available.y)
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity =
        Velocity(x = 0f, y = available.y)
}
