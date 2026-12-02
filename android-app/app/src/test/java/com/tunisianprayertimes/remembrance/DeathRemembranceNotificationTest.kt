package com.tunisianprayertimes.remembrance

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.tunisianprayertimes.OfficialDateTestStore
import com.tunisianprayertimes.RamadanOverrideChecker
import com.tunisianprayertimes.adhkar.DeathRemembranceTexts
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ar-rTN-w360dp-h640dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DeathRemembranceNotificationTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test
    fun scheduledNotificationsOpenTheirOwnHeadlineDeedAndSource() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        context.getSharedPreferences("death_remembrance", Context.MODE_PRIVATE).edit()
            .putBoolean("enabled", true).putString("frequency", "daily").commit()
        val manager = context.getSystemService(NotificationManager::class.java)
        val readings = DeathRemembranceTexts.ALL
        val firstDay = LocalDate.of(2026, 12, 1)
        for (id in listOf("C277", "C347", "T001", "T005", "T018", "C073", "C192", "C204")) {
            val item = readings.single { it.id == id }
            val daysAhead = (readings.indexOf(item) - firstDay.toEpochDay()).mod(readings.size.toLong())
            val day = firstDay.plusDays(daysAhead)
            val midnight = day.atStartOfDay(ZoneId.of("Africa/Tunis")).toInstant()
            val moment = requireNotNull(DeathReminder.next(context, midnight))
            assertEquals(day, moment.day)
            DeathReminder.refresh(context, moment.at)
            val notification = manager.activeNotifications.single { it.notification.channelId == DeathReminder.CHANNEL_ID }.notification
            assertEquals("انصحني", manager.getNotificationChannel(DeathReminder.CHANNEL_ID).name)
            assertEquals(item.title, notification.extras.getCharSequence(Notification.EXTRA_TITLE))
            assertEquals(item.deed.trimEnd('.'), notification.extras.getCharSequence(Notification.EXTRA_TEXT))
            assertEquals(item.deed.trimEnd('.'), notification.extras.getCharSequence(Notification.EXTRA_BIG_TEXT))
            val tap = shadowOf(notification.contentIntent).savedIntent
            assertEquals(DeathRemembranceActivity::class.java.name, tap.component?.className)
            assertReadingOnCard(tap, item)
        }
    }

    @Test
    fun anExistingMutedChannelGetsTheNewNameEvenWhenRemindersAreOff() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(DeathReminder.CHANNEL_ID, "ذكر الموت", NotificationManager.IMPORTANCE_NONE))
        DeathReminder.refresh(context)
        val channel = manager.getNotificationChannel(DeathReminder.CHANNEL_ID)
        assertEquals("انصحني", channel.name)
        assertEquals(NotificationManager.IMPORTANCE_NONE, channel.importance)
    }

    @Test
    fun aDateOnlyNotificationFromThe28DayRotationStillOpensItsOriginalReading() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val oldTap = Intent(context, DeathRemembranceActivity::class.java)
            .putExtra("com.tunisianprayertimes.remembrance.EPOCH_DAY", LocalDate.of(2026, 11, 25).toEpochDay())
        assertReadingOnCard(oldTap, DeathRemembranceTexts.ALL.single { it.id == "ibnmajah_4171" })
    }

    @Test
    fun aCorrectionThatMakesTodayEidRemovesTodaysVisibleReminder() = OfficialDateTestStore().use { store ->
        val context = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        context.getSharedPreferences("death_remembrance", Context.MODE_PRIVATE).edit()
            .putBoolean("enabled", true).putString("frequency", "daily").apply()
        fun setEid(date: LocalDate) {
            store.publish(RamadanOverrideChecker.RamadanOverride(1447, null, date, null))
        }
        val day = LocalDate.of(2026, 3, 21)
        setEid(day.minusDays(1))
        val moment = requireNotNull(DeathReminder.next(context, day.atStartOfDay(ZoneId.of("Africa/Tunis")).toInstant()))
        assertEquals(day, moment.day)
        DeathReminder.refresh(context, moment.at)
        val manager = context.getSystemService(NotificationManager::class.java)
        fun shown() = manager.activeNotifications.any { it.notification.channelId == DeathReminder.CHANNEL_ID }
        assertTrue(shown())
        setEid(day)
        DeathReminder.refresh(context, moment.at.plusSeconds(2))
        assertFalse(shown())
    }

    @Test
    fun trialReadingsRemainReadableAtLargeTextSize() {
        RuntimeEnvironment.setFontScale(2f)
        for (id in listOf("T001", "T005", "T018")) {
            val item = requireNotNull(DeathRemembranceTexts.forId(id))
            val intent = Intent(ApplicationProvider.getApplicationContext<Context>(), DeathRemembranceActivity::class.java)
                .putExtra(DeathRemembranceActivity.EXTRA_READING_ID, id)
            assertReadingOnCard(intent, item)
        }
    }

    private fun assertReadingOnCard(intent: Intent, item: DeathRemembranceTexts.Remembrance) {
        val activity = Robolectric.buildActivity(DeathRemembranceActivity::class.java, intent).setup()
        try {
            compose.onNodeWithText(item.title).assertIsDisplayed()
            compose.onNodeWithText(item.deed).performScrollTo().assertIsDisplayed()
            compose.onNodeWithText(item.reference).performScrollTo().assertIsDisplayed()
        } finally {
            activity.pause().stop().destroy()
        }
    }
}
