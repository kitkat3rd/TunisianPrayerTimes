package com.tunisianprayertimes.mosque

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33, 35], application = Application::class)
class SilenceRuleRecoveryTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val notifications get() = context.getSystemService(NotificationManager::class.java)
    private val ownership get() = context.getSharedPreferences("silence_ownership", Context.MODE_PRIVATE)

    @Before
    fun enroll() {
        shadowOf(notifications).setNotificationPolicyAccessGranted(true)
        notifications.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
        assertTrue(SilenceCoordinator.enrollOrRepair(context))
    }

    @Test
    fun setupRecoversAllFourRulesAfterStorageResetAndFailedRetry() {
        val originalIds = notifications.automaticZenRules.keys.toSet()
        assertEquals(4, originalIds.size)
        val manualId = requireNotNull(ownership.getString("MANUAL:id", null))
        val manual = requireNotNull(notifications.getAutomaticZenRule(manualId))
        manual.name = "Renamed silence mode"
        assertTrue(notifications.updateAutomaticZenRule(manualId, manual))

        clearLocalSetup()
        val failedRetryUri = "condition://${context.packageName}/silence/PRAYER/8c83c808-6584-4e50-b900-cfa045160534"
        assertTrue(ownership.edit().putString("PRAYER:uri", failedRetryUri).commit())

        assertTrue(SilenceCoordinator.enrollOrRepair(context))
        assertEquals(originalIds, notifications.automaticZenRules.keys)
        assertEquals(manualId, ownership.getString("MANUAL:id", null))
        assertEquals("Renamed silence mode", notifications.getAutomaticZenRule(manualId)?.name)
        assertTrue(MosqueSilenceSettings.usesOwnedRules(context))
        assertTrue(SilenceOwner.entries.all { SilenceCoordinator.ruleReady(context, it) })
        assertEquals(NotificationManager.INTERRUPTION_FILTER_ALL, notifications.currentInterruptionFilter)
    }

    @Test
    fun setupPreservesAnExistingDisabledRuleAfterStorageReset() {
        val originalIds = notifications.automaticZenRules.keys.toSet()
        val prayerId = requireNotNull(ownership.getString("PRAYER:id", null))
        val prayer = requireNotNull(notifications.getAutomaticZenRule(prayerId))
        prayer.isEnabled = false
        assertTrue(notifications.updateAutomaticZenRule(prayerId, prayer))
        clearLocalSetup()

        assertFalse(SilenceCoordinator.enrollOrRepair(context))
        assertEquals(originalIds, notifications.automaticZenRules.keys)
        assertEquals(prayerId, SilenceCoordinator.disabledOwnedRuleId(context, SilenceOwner.PRAYER))
    }

    private fun clearLocalSetup() {
        assertTrue(ownership.edit().clear().commit())
        val settings = context.getSharedPreferences("mosque_silence_settings", Context.MODE_PRIVATE)
        assertTrue(settings.edit().clear().commit())
    }
}
