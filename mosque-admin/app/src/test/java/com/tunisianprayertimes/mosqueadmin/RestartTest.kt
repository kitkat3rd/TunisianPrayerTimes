package com.tunisianprayertimes.mosqueadmin

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RestartTest {
    @Test fun restartNeedsANewBootAndAnAutomaticDisplay() {
        val screen = ScreenStatus("المرسى", configured = true, canStart = true, boot = "second", automaticStartup = true)
        assertTrue(screen.passedRestart("first"))
        assertFalse(screen.passedRestart("second"))
        assertFalse(screen.passedRestart(null))
        assertFalse(screen.copy(automaticStartup = false).passedRestart("first"))
        assertFalse(screen.copy(boot = null).passedRestart("first"))
        assertFalse(screen.copy(canStart = false).passedRestart("first"))
        assertFalse(screen.copy(configured = false).passedRestart("first"))
    }
}
