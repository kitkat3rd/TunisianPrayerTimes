package com.tunisianprayertimes.access

import kotlinx.coroutines.test.StandardTestDispatcher
import android.app.Application
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.test.core.app.ApplicationProvider
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class ForegroundAccessInspectionTest {
    @get:Rule val compose = createComposeRule(effectContext = StandardTestDispatcher())

    @Test fun openingAndReturningCheckOnceEvenWithoutAPrayerWindow() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        ShadowAlarmManager.setCanScheduleExactAlarms(false)

        val owner = object : LifecycleOwner {
            val registry = LifecycleRegistry.createUnsafe(this)
            override val lifecycle: Lifecycle get() = registry
        }
        owner.registry.currentState = Lifecycle.State.STARTED
        val completed = AtomicInteger()
        val tick = mutableIntStateOf(0)
        val access = mutableStateOf<AppAccessSnapshot?>(null)
        compose.setContent {
            LaunchedEffect(owner) {
                owner.lifecycle.inspectAccessWhenResumed {
                    access.value = readAppAccess(app)
                    completed.incrementAndGet()
                }
            }
            Text("${tick.intValue}: ${access.value?.platform?.exact}")
        }
        compose.waitForIdle()
        assertEquals(0, completed.get())
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        compose.waitUntil(10_000) { completed.get() == 1 }
        compose.onNodeWithText("0: false").assertExists()

        repeat(3) {
            compose.mainClock.advanceTimeBy(1_000)
            compose.runOnIdle { tick.intValue++ }
        }
        compose.waitForIdle()
        assertEquals(1, completed.get())
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.STARTED }
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        compose.mainClock.advanceTimeBy(5_000)
        compose.waitForIdle()
        assertEquals(1, completed.get())

        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        compose.waitUntil(10_000) { completed.get() == 2 }
        compose.onNodeWithText("3: true").assertExists()
    }
}
