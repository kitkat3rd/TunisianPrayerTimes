package com.tunisianprayertimes.remembrance

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ar-rTN-w360dp-h640dp-mdpi", application = Application::class)
class AdviceRotationAuditTest {
    @Test
    fun allAdviceNotificationsPostAndOpenTheirOwnEvidence() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val manager = context.getSystemService(NotificationManager::class.java)
        val prefs = context.getSharedPreferences("death_remembrance", Context.MODE_PRIVATE)
        prefs.edit().putBoolean("enabled", true).putString("frequency", "daily").apply()
        val dayStart = Instant.parse("2026-12-01T00:00:00Z")
        val at = requireNotNull(DeathReminder.next(context, dayStart)).at
        val catalogue = AdviceCatalogue.get(context)
        val kinds = context.assets.open("advice_evidence.tsv").bufferedReader(Charsets.UTF_8).useLines { rows ->
            rows.filterNot { it.isBlank() || it.startsWith('#') }.map { it.split('\t') }.groupBy { it[0] }
        }
        try {
            for (scale in listOf(1f, 2f)) {
                RuntimeEnvironment.setFontScale(scale)
                val totals = mutableMapOf<String, Int>()
                catalogue.rotation.forEachIndexed { index, card ->
                    manager.cancelAll()
                    prefs.edit().remove("posted_day").putLong("editorial_advice_index", index.toLong()).apply()
                    DeathReminder.refresh(context, at)
                    val notice = manager.activeNotifications.single { it.notification.channelId == DeathReminder.CHANNEL_ID }.notification
                    assertEquals(card.id, card.title, notice.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString())
                    val compact = requireNotNull(notice.extras.getCharSequence(Notification.EXTRA_TEXT)).toString()
                    val expanded = requireNotNull(notice.extras.getCharSequence(Notification.EXTRA_BIG_TEXT)).toString()
                    val hadithRow = kinds.getValue(card.id).firstOrNull { it[1] == "hadith" }
                    val evidence = AdviceEvidenceIndex.forCard(context, card)
                    assertTrue("Missing evidence ${card.id}", evidence.isNotEmpty())
                    val category = if (hadithRow == null) {
                        val citation = card.source.adviceCitation()
                        assertEquals(card.id, citation, compact)
                        assertEquals(card.id, citation, expanded)
                        if (evidence.all { it.quran }) "Quran" else "Attributed saying"
                    } else {
                        val full = hadithRow[2]
                        assertTrue("Invalid quote ${card.id}", compact.isNotBlank() && full.contains(compact))
                        assertEquals(card.id, compact.count { it == '«' }, compact.count { it == '»' })
                        hadithRow.getOrNull(4)?.let { assertEquals(card.id, it, compact) }
                        assertTrue("Invalid expanded hadith ${card.id}", expanded == full || expanded == compact)
                        assertTrue("Missing full hadith ${card.id}", evidence.any { !it.quran && it.text == full })
                        if (expanded == full) "Full hadith" else "Hadith excerpt"
                    }
                    totals[category] = totals.getOrDefault(category, 0) + 1
                    val intent = shadowOf(notice.contentIntent).savedIntent
                    assertEquals(card.id, card.id, intent.getStringExtra(DeathRemembranceActivity.EXTRA_READING_ID))
                    assertEquals(card.id, card.id, intent.data?.lastPathSegment)
                    assertEquals(card.id, card, catalogue.forNotification(card.id))
                    assertEquals(card.id, 1, notice.actions.size)
                }
                println("AUDITED ${catalogue.rotation.size} at ${scale}x: $totals")
            }
        } finally {
            RuntimeEnvironment.setFontScale(1f)
        }
    }
}
