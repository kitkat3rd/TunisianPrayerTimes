package com.tunisianprayertimes

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.telephony.TelephonyManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26])
class PhoneCallVibrationTest {

    private lateinit var context: Context
    private val phoneReceiver = PhoneStateReceiver()
    private val silenceReceiver = SilenceReceiver()

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()

        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        Shadows.shadowOf(notificationManager).setNotificationPolicyAccessGranted(true)

        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audioManager.ringerMode = AudioManager.RINGER_MODE_NORMAL

        // READ_PHONE_STATE is a dangerous permission and must be explicitly granted
        // in Robolectric even when declared in the manifest.
        Shadows.shadowOf(RuntimeEnvironment.getApplication() as Application)
            .grantPermissions(Manifest.permission.READ_PHONE_STATE)

        context.getSharedPreferences("prayer_silence_prefs", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    // ── helpers ──────────────────────────────────────────────────────────────

    private fun ringingIntent() =
        Intent(TelephonyManager.ACTION_PHONE_STATE_CHANGED).apply {
            putExtra(TelephonyManager.EXTRA_STATE, TelephonyManager.EXTRA_STATE_RINGING)
        }

    private fun idleIntent() =
        Intent(TelephonyManager.ACTION_PHONE_STATE_CHANGED).apply {
            putExtra(TelephonyManager.EXTRA_STATE, TelephonyManager.EXTRA_STATE_IDLE)
        }

    private fun silenceIntent(prayer: String = "ISHA") =
        Intent("com.tunisianprayertimes.ACTION_SILENCE").apply {
            putExtra("extra_prayer", prayer)
        }

    private fun unsilenceIntent(prayer: String = "ISHA") =
        Intent("com.tunisianprayertimes.ACTION_UNSILENCE").apply {
            putExtra("extra_prayer", prayer)
        }

    // ── 1. PhoneStateReceiver: flag is set only when the right conditions hold ──

    @Test
    fun ringing_duringAutoSilence_setsCallFlag() {
        silenceReceiver.onReceive(context, silenceIntent())
        assertTrue(PrefsManager.isAutoSilenceActive(context))

        phoneReceiver.onReceive(context, ringingIntent())

        assertTrue(
            "RINGING during auto-silence must set the call flag",
            PrefsManager.consumeCallReceivedDuringSilence(context)
        )
    }

    @Test
    fun ringing_duringManualSilence_setsCallFlag() {
        SilenceModeController.setManualSilent(context)
        assertTrue(PrefsManager.isManualSilenceActive(context))

        phoneReceiver.onReceive(context, ringingIntent())

        assertTrue(
            "RINGING during manual silence must set the call flag",
            PrefsManager.consumeCallReceivedDuringSilence(context)
        )
    }

    @Test
    fun ringing_whenNoSilenceActive_doesNotSetCallFlag() {
        assertFalse(PrefsManager.isAutoSilenceActive(context))
        assertFalse(PrefsManager.isManualSilenceActive(context))

        phoneReceiver.onReceive(context, ringingIntent())

        assertFalse(
            "RINGING outside any silence window must not set the call flag",
            PrefsManager.consumeCallReceivedDuringSilence(context)
        )
    }

    @Test
    fun nonRingingStateChange_duringAutoSilence_doesNotSetCallFlag() {
        silenceReceiver.onReceive(context, silenceIntent())
        assertTrue(PrefsManager.isAutoSilenceActive(context))

        // IDLE and OFFHOOK transitions must be ignored – only RINGING matters
        phoneReceiver.onReceive(context, idleIntent())

        assertFalse(
            "Non-RINGING phone state change must not set the call flag",
            PrefsManager.consumeCallReceivedDuringSilence(context)
        )
    }

    @Test
    fun automaticSilencePostsOneVibratingNotificationEvenWithOldPreferenceOff() {
        PrefsManager.setDelegationId(context, 99999)
        context.getSharedPreferences("prayer_silence_prefs", Context.MODE_PRIVATE)
            .edit().putBoolean("call_end_vibration_enabled", false).commit()
        val manager = context.getSystemService(NotificationManager::class.java)
        silenceReceiver.onReceive(context, silenceIntent())
        phoneReceiver.onReceive(context, ringingIntent())
        phoneReceiver.onReceive(context, ringingIntent())
        assertTrue(manager.activeNotifications.none { it.tag == SilencedCallNotification.CHANNEL_ID })

        silenceReceiver.onReceive(context, unsilenceIntent())
        val posted = manager.activeNotifications.single { it.tag == SilencedCallNotification.CHANNEL_ID }
        val channel = manager.getNotificationChannel(posted.notification.channelId)
        assertTrue(channel.shouldVibrate())
        assertNull(channel.sound)
        assertEquals(context.getString(R.string.silenced_call_alert_message),
            posted.notification.extras.getCharSequence(android.app.Notification.EXTRA_TITLE))
        manager.cancel(posted.tag, posted.id)
        silenceReceiver.onReceive(context, unsilenceIntent())
        assertTrue(manager.activeNotifications.none { it.tag == SilencedCallNotification.CHANNEL_ID })
    }

    @Test
    fun manualTimerPostsCallNotificationWhenItExpires() {
        PrefsManager.setEnabled(context, false)
        SilenceModeController.setManualSilent(context)
        phoneReceiver.onReceive(context, ringingIntent())
        ManualSilenceScheduler.scheduleAt(context, System.currentTimeMillis() - 1)

        silenceReceiver.onReceive(context, Intent(ManualSilenceScheduler.ACTION_MANUAL_UNSILENCE))

        assertTrue(context.getSystemService(NotificationManager::class.java).activeNotifications
            .any { it.tag == SilencedCallNotification.CHANNEL_ID })
        assertFalse(PrefsManager.consumeCallReceivedDuringSilence(context))
    }

    @Test
    fun switchingFromAutomaticToManualSilenceKeepsThePendingAlert() {
        silenceReceiver.onReceive(context, silenceIntent())
        phoneReceiver.onReceive(context, ringingIntent())
        SilenceModeController.setManualSilent(context)
        val manager = context.getSystemService(NotificationManager::class.java)
        assertTrue(manager.activeNotifications.none { it.tag == SilencedCallNotification.CHANNEL_ID })

        SilenceModeController.setManualNormal(context)

        assertTrue(manager.activeNotifications.any { it.tag == SilencedCallNotification.CHANNEL_ID })
    }

    @Test
    fun endingSilenceWithoutACallPostsNoCallNotification() {
        SilenceModeController.setManualSilent(context)
        SilenceModeController.setManualNormal(context)
        assertTrue(context.getSystemService(NotificationManager::class.java).activeNotifications
            .none { it.tag == SilencedCallNotification.CHANNEL_ID })
    }

    /**
     * A stale call flag left over from a previous (possibly missed) silence
     * window must be wiped when a fresh auto-silence session begins.
     * Otherwise the unsilence at the end of the new session would fire an
     * incorrect vibration for the old call.
     */
    @Test
    fun enableAutoSilence_clearsStaleFlagFromPreviousSession() {
        PrefsManager.markCallReceivedDuringSilence(context) // leftover from previous window

        // New auto-silence session starts (phone was in normal mode, no active window)
        silenceReceiver.onReceive(context, silenceIntent())

        assertFalse(
            "enableAutoSilence must clear a stale call flag from the previous session",
            PrefsManager.consumeCallReceivedDuringSilence(context)
        )
    }

    /**
     * Same guarantee for manual silence: starting a fresh timed manual silence
     * must wipe any leftover call flag so the end-of-silence vibration is only
     * triggered by calls that arrived in *this* window.
     */
    @Test
    fun setManualSilent_clearsStaleFlagFromPreviousSession() {
        PrefsManager.markCallReceivedDuringSilence(context)

        SilenceModeController.setManualSilent(context)

        assertFalse(
            "setManualSilent must clear a stale call flag from the previous session",
            PrefsManager.consumeCallReceivedDuringSilence(context)
        )
    }

    @Test
    fun scheduleAll_outsideWindow_afterMissedCall_consumesFlag() {
        // Auto silence is active, a call arrived during this window.
        silenceReceiver.onReceive(context, silenceIntent())
        assertTrue(PrefsManager.isAutoSilenceActive(context))
        PrefsManager.markCallReceivedDuringSilence(context)

        // Force scheduleAll outside any window using a non-existent delegation,
        // which triggers scheduler-driven restore instead of alarm receiver path.
        PrefsManager.setDelegationId(context, 99999)
        PrefsManager.setEnabled(context, true)
        SilenceScheduler.scheduleAll(context)

        assertFalse(
            "Scheduler-driven restore must consume missed-call flag",
            PrefsManager.consumeCallReceivedDuringSilence(context)
        )
    }
}
