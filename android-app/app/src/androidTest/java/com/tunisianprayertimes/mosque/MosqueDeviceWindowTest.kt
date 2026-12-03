package com.tunisianprayertimes.mosque

import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tunisianprayertimes.BuildConfig
import com.tunisianprayertimes.Prayer
import com.tunisianprayertimes.PrayerSilenceConfig
import com.tunisianprayertimes.PrayerTimesRepository
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.SilenceScheduler
import com.tunisianprayertimes.mosque.presence.AutomaticSilenceMode
import java.time.Duration
import java.time.Instant
import java.time.temporal.ChronoUnit
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Sets a real prayer alarm, then exits. The host drives the phone with no instrumentation attached. */
@RunWith(AndroidJUnit4::class)
class MosqueDeviceWindowTest {
    @Test fun armWindow() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assumeTrue(context.packageName == "com.tunisianprayertimes.mosqueqa")
        val args = InstrumentationRegistry.getArguments()
        val startsIn = args.getString("startsIn", "-2").toLong()
        val duration = args.getString("minutes", "30").toInt()
        val ids = args.getString("areas", "TN01775,TN00074,TN05353").split(",")
        require(startsIn in -10..10 && duration in 1..60)
        PrefsManager.setEnabled(context, false)
        MosqueSilenceMonitor.environmentChanged(context)
        val notifications = context.getSystemService(NotificationManager::class.java)
        val settleUntil = SystemClock.elapsedRealtime() + 5_000
        while (notifications.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL &&
            SystemClock.elapsedRealtime() < settleUntil) SystemClock.sleep(100)
        assertEquals("start each independent case with external DND off",
            NotificationManager.INTERRUPTION_FILTER_ALL, notifications.currentInterruptionFilter)
        val initialRinger = when (args.getString("ringer", "VIBRATE")) {
            "VIBRATE" -> AudioManager.RINGER_MODE_VIBRATE
            "NORMAL" -> AudioManager.RINGER_MODE_NORMAL
            else -> error("Unsupported test ringer mode")
        }
        context.getSystemService(AudioManager::class.java).ringerMode = initialRinger
        MosqueMetrics.setEnabled(context, false)
        com.tunisianprayertimes.mosque.trace.SilenceWalkSensors.setRecordsRoute(context, false)
        PrefsManager.markFirstLaunchDone(context)
        PrefsManager.setDelegationId(context, 391)
        assertTrue("DND enrollment", SilenceCoordinator.enrollOrRepair(context))
        assertTrue(MosqueSilenceSettings.saveMode(context, AutomaticSilenceMode.TIME_AND_MOSQUE, true))
        val catalog = MosqueRepository.load(context)
        val selected = ids.map { id -> catalog.mosques.single { it.id == id } }
        for (area in PrivateSilenceAreaStore.read(context).areas) PrivateSilenceAreaStore.delete(context, area.geometry.id)
        for (mosque in selected) {
            val id = "catalogue:" + mosque.id
            val parts = mosque.approvedPolygons()
            val areas = if (args.getString("split") == mosque.id) parts.mapIndexed { i, part ->
                "hall-$i" to listOf(part)
            } else listOf(id to parts)
            for ((areaId, polygons) in areas) {
                PrivateSilenceAreaStore.save(context, AreaDraft(areaId, mosque.name ?: areaId, "",
                    catalogueBase = BuildConfig.MOSQUE_CATALOG_VERSION), polygons)
                if (args.getString("strict") == "true") PrivateSilenceAreaStore.setStricter(context, areaId, true)
            }
        }
        val now = Instant.now()
        val start = now.truncatedTo(ChronoUnit.MINUTES).plusSeconds(startsIn * 60)
        val day = start.atZone(PrayerTimesRepository.place(context).zone).toLocalDate()
        val daily = listOf(Prayer.FAJR, Prayer.DHUHR, Prayer.ASR, Prayer.MAGHRIB, Prayer.ISHA)
        daily.forEach { PrefsManager.setPrayerSilenceEnabled(context, it, true) }
        val origin = (-1L..1L).flatMap { offset ->
            daily.mapNotNull { SilenceScheduler.windowOf(context, it, day.plusDays(offset)) }
        }.minBy { Duration.between(it.adhan, start).abs() }
        Prayer.entries.forEach { PrefsManager.setPrayerSilenceEnabled(context, it, it == origin.prayer) }
        val offset = Duration.between(origin.adhan, start).toMinutes().toInt()
        PrefsManager.setConfig(context, origin.prayer, PrayerSilenceConfig(delayMinutes = offset, afterMinutes = duration))
        val window = requireNotNull(SilenceScheduler.windowOf(context, origin.prayer, origin.prayerDay))
        assertTrue("real schedule start ${window.start}, expected $start", Duration.between(start, window.start).abs().seconds < 60)
        assertEquals(duration.toLong(), Duration.between(window.start, window.end).toMinutes())
        // Independent synthetic windows can reuse today's actual prayer and its early
        // observation start. Disabling the previous case deliberately paused that window.
        // Remove just that operator pause while the fixture is still disabled.
        synchronized(SilenceCoordinator.serial) {
            check(context.getSharedPreferences("mosque_presence", Context.MODE_PRIVATE).edit()
                .remove("adaptive_blocked_start").remove("blocked_silence_start").commit())
        }
        PrefsManager.setEnabled(context, true)
        SilenceScheduler.scheduleAll(context)
        // Android terminates the instrumented process on completion. Wait for the
        // preference writes that a normal Activity lifecycle would flush on stop.
        check(context.getSharedPreferences("prayer_silence_prefs", 0).edit().commit())
        assertTrue(PrefsManager.isEnabled(context))
        val receipt = "${window.prayer} ${window.start.toEpochMilli()} ${window.end.toEpochMilli()}"
        java.io.File(context.filesDir, "mosque-qa-window.txt").writeText(receipt)
    }
}
