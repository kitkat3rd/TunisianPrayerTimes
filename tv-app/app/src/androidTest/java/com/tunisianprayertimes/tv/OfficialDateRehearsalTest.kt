package com.tunisianprayertimes.tv

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tunisianprayertimes.DateSource
import com.tunisianprayertimes.IslamicDays
import com.tunisianprayertimes.ManualIslamicDateOverrides
import com.tunisianprayertimes.ManualIslamicDates
import com.tunisianprayertimes.OfficialIslamicDates
import com.tunisianprayertimes.Prayer
import com.tunisianprayertimes.RamadanOverrideChecker
import com.tunisianprayertimes.mosque.MosqueSchedule
import com.tunisianprayertimes.mosque.MosqueSettingsFile.DateEvent
import com.tunisianprayertimes.mosque.PrayerFlow
import com.tunisianprayertimes.platform.PrayerDataLoader
import com.tunisianprayertimes.time.ClockGuard
import com.tunisianprayertimes.time.ClockSource
import com.tunisianprayertimes.time.TunisTime
import com.tunisianprayertimes.tv.data.PrefsManager
import com.tunisianprayertimes.tv.kiosk.BootId
import com.tunisianprayertimes.tv.ui.TvStrings
import com.tunisianprayertimes.tv.ui.display.EidPrayerNotice
import com.tunisianprayertimes.tv.ui.settings.EstimatedDates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.net.HttpURLConnection
import java.net.Proxy
import java.net.URL
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Run sequence, restart and withdrawn-restart in three instrumentation processes. The host serves
 * the signed 1448 rehearsal feed over adb reverse. Only the rehearsal package owns the saved dates.
 */
@RunWith(AndroidJUnit4::class)
class OfficialDateRehearsalTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val prefs by lazy { PrefsManager(context) }
    private val checkpoint by lazy { context.getSharedPreferences("date-rehearsal", 0) }
    private val year = 1448
    private val first = LocalDate.of(2027, 3, 9)
    private val corrected = first.plusDays(1)
    private var route = ""
    private var attempts = 0
    private var simulatedClock = Instant.parse("2027-03-08T06:00:00Z")

    @Test
    fun signedDatesReachThePrayerNoticeAndSurviveRestart() {
        val args = InstrumentationRegistry.getArguments()
        val stage = args.getString("stage").orEmpty()
        assumeTrue("Start the three-stage date rehearsal explicitly", stage.isNotEmpty())
        check(context.packageName.endsWith(".rehearsal")) { "Use the isolated rehearsal package." }
        val port = requireNotNull(args.getString("port")).toInt()
        require(port in 1..65535)
        // This seam belongs to the shared library's offline tests. Keep the replacement in the
        // instrumentation APK, so installed TV builds have no runtime endpoint or key override.
        val connection = RamadanOverrideChecker::class.java.getDeclaredField("openConnection").apply { isAccessible = true }
        val originalConnection = connection.get(RamadanOverrideChecker)
        val originalClock = RamadanOverrideChecker.instantProvider
        val open: (URL) -> HttpURLConnection = { url ->
            assertEquals("https", url.protocol)
            assertEquals("kitkat3rd.github.io", url.host)
            assertEquals("/TunisianPrayerTimes/data/official-islamic-dates/v2/$year.json", url.path)
            check(route.isNotEmpty()) { "Reading the saved dates unexpectedly requested a download." }
            attempts++
            // A refused loopback connection exercises real network failure without disconnecting the TV.
            val targetPort = if (route == "offline") 1 else port
            URL("http", "127.0.0.1", targetPort, "/$route/data/official-islamic-dates/v2/$year.json")
                .openConnection(Proxy.NO_PROXY) as HttpURLConnection
        }
        connection.set(RamadanOverrideChecker, open)
        RamadanOverrideChecker.instantProvider = { simulatedClock }
        try {
            when (stage) {
                "sequence" -> sequence()
                "restart" -> afterRestart()
                "withdrawn-restart" -> afterWithdrawal()
                "wall-empty", "wall-confirmed", "wall-corrected", "wall-withdrawn" ->
                    checkWall(stage.removePrefix("wall-"), args.getString("wallTime"))
                else -> error("Unknown stage $stage")
            }
        } finally {
            connection.set(RamadanOverrideChecker, originalConnection)
            RamadanOverrideChecker.instantProvider = originalClock
        }
    }

    private fun sequence() {
        OfficialIslamicDates.loadCachedYear(year)
        assertNull("Start with clean rehearsal app data", OfficialIslamicDates.verifiedRevision(year))
        assertTrue(ManualIslamicDateOverrides.forYear(year).isEmpty)
        fetch("empty", 0, true)
        state(1, null)
        assertTrue(noticePending())
        prefs.dismissDateReminder(year, DateEvent.EID_FITR, first)
        assertFalse(noticePending())
        state(1, null)

        fetch("confirmed", 2, true)
        state(2, first)
        fetch("corrected", 4, true)
        state(3, corrected)
        for ((index, scenario) in listOf("stale", "invalid", "offline").withIndex()) {
            fetch(scenario, 6L + index * 2, false)
            state(3, corrected)
        }
        ManualIslamicDateOverrides.set(year, ManualIslamicDates(eidFitr = first))
        state(3, corrected, manual = first)
        assertTrue(EstimatedDates.pending(first.minusDays(1), prefs).any {
            it.event == DateEvent.EID_FITR && it.value.conflictsWithAnnouncement
        })
        saveCheckpoint("manual")
    }

    private fun afterRestart() {
        requireFreshProcess("manual")
        OfficialIslamicDates.loadCachedYear(year)
        state(3, corrected, manual = first)
        assertTrue(prefs.dismissedDateReminder(year, DateEvent.EID_FITR, first))
        assertEquals(0, attempts)
        ManualIslamicDateOverrides.clear(year)
        state(3, corrected)
        fetch("withdrawn", 14, true)
        state(4, null)
        saveCheckpoint("withdrawn")
    }

    private fun afterWithdrawal() {
        requireFreshProcess("withdrawn")
        OfficialIslamicDates.loadCachedYear(year)
        state(4, null)
        assertEquals(0, attempts)
        fetch("stale", 16, false)
        state(4, null)
    }

    /** Capture the real wall after each successive revision, starting with a clean rehearsal package. */
    private fun checkWall(scenario: String, time: String?) {
        val devicePolicy = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        assertFalse(devicePolicy.isDeviceOwnerApp(context.packageName))
        val revision = listOf("empty", "confirmed", "corrected", "withdrawn").indexOf(scenario) + 1L
        check(revision in 1L..4L)
        val publishedDate = when (scenario) {
            "confirmed" -> first
            "corrected" -> corrected
            else -> null
        }
        val prayerDay = if (revision <= 2) first else corrected
        val day = prayerDay.minusDays(1)
        // At this time the wall timetable is visible between Maghrib and Isha.
        val evening = times(day)
        val displayTime = time?.let(LocalTime::parse)
            ?: LocalTime.of(evening.isha.hour, evening.isha.minute).minusMinutes(7)
        val wall = day.atTime(displayTime)
        fetch(scenario, 2 * (revision - 1), true)
        state(revision, publishedDate)
        prefs.apply {
            gouvernoratId = 11
            delegationId = 615
            delegationName = "مدينة تونس"
            mosqueName = "مسجد التجربة"
            weatherEnabled = false
            announcementsEnabled = false
            nightScreenEnabled = false
            isSetupDone = true
        }
        val app = context.applicationContext as TvApplication
        val guard = ClockGuard(app.clockStore, Instant::now, SystemClock::elapsedRealtime, ZoneId::systemDefault,
            bootId = { BootId.current(context) })
        val target = wall.atZone(TunisTime.ZONE).toInstant()
        val clockStarted = SystemClock.elapsedRealtime()
        fun restoreWallClock() = instrumentation.runOnMainSync {
            // Fire OS can finish its startup time check after the activity has appeared.
            // Reapply the simulated time only in this package; the device clock keeps running.
            if (app.clockStore.confirmedBy != ClockSource.ADMIN.name ||
                guard.read().now.toLocalDate() != day) {
                val advanced = target.plusMillis(SystemClock.elapsedRealtime() - clockStarted)
                assertTrue(guard.acceptInstant(advanced, ClockSource.ADMIN))
            }
        }
        instrumentation.runOnMainSync { assertTrue(guard.acceptInstant(target, ClockSource.ADMIN)) }
        val expectedHeader = TvStrings.hijriDate(IslamicDays.of(day).hijri)
        val sunrise = times(prayerDay)
        val eidPrayer = prayerDay.atTime(sunrise.shurukHour, sunrise.shurukMinute).plusMinutes(30)
        val expectedNote = TvStrings.eidPrayerNote(Prayer.AID_FITR, eidPrayer, wall)
        val activity = instrumentation.startActivitySync(Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        })
        try {
            var labels = emptyList<String>()
            val deadline = SystemClock.elapsedRealtime() + 30_000
            while (SystemClock.elapsedRealtime() < deadline) {
                restoreWallClock()
                labels = visibleLabels(instrumentation.uiAutomation.rootInActiveWindow)
                if (labels.show(expectedHeader) && labels.show(prefs.mosqueName) &&
                    (publishedDate == null || labels.show(expectedNote))) break
                SystemClock.sleep(350)
            }
            val file = File(context.cacheDir, "wall-$scenario.png")
            val screenshot = requireNotNull(instrumentation.uiAutomation.takeScreenshot())
            file.outputStream().use { assertTrue(screenshot.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            screenshot.recycle()
            report("wall=$wall labels=" + labels.joinToString(" | ") + " screenshot=cache/" + file.name)
            assertTrue("Waiting for $expectedHeader and the rehearsal mosque on the wall", labels.show(expectedHeader) && labels.show(prefs.mosqueName))
            assertEquals("Visible Arabic notice: $expectedNote", publishedDate != null, labels.show(expectedNote))
        } finally {
            instrumentation.runOnMainSync { activity.finishAndRemoveTask() }
        }
    }

    private fun List<String>.show(text: String) = any { text in it }

    private fun visibleLabels(node: AccessibilityNodeInfo?): List<String> {
        if (node == null) return emptyList()
        return buildList {
            if (node.isVisibleToUser) {
                node.text?.toString()?.let(::add)
                node.contentDescription?.toString()?.let(::add)
            }
            for (index in 0 until node.childCount) addAll(visibleLabels(node.getChild(index)))
        }
    }

    private fun fetch(scenario: String, hours: Long, accepted: Boolean) {
        route = scenario
        simulatedClock = Instant.parse("2027-03-08T06:00:00Z").plus(hours, ChronoUnit.HOURS)
        val previous = attempts
        val start = SystemClock.elapsedRealtime()
        val success = OfficialIslamicDates.loadYear(year)
        report("$scenario accepted=$success receipt=${Instant.now()} elapsedMs=${SystemClock.elapsedRealtime() - start}")
        assertEquals(scenario, previous + 1, attempts)
        assertEquals(scenario, accepted, success)
        route = ""
    }

    private fun noticePending() =
        EstimatedDates.pending(first.minusDays(1), prefs).any { it.event == DateEvent.EID_FITR }

    private fun state(revision: Long, official: LocalDate?, manual: LocalDate? = null) {
        val expected = manual ?: official
        val value = IslamicDays.yearDates(year).eidFitr
        assertEquals(revision, OfficialIslamicDates.verifiedRevision(year))
        assertEquals(official, OfficialIslamicDates.cachedForYear(year)?.eidFitrDate)
        assertEquals(expected ?: first, value.date)
        assertEquals(when {
            manual != null -> DateSource.MANUAL
            official != null -> DateSource.OFFICIAL
            else -> DateSource.ESTIMATE
        }, value.source)
        val displays = listOf(first, corrected).map { day ->
            val eve = day.minusDays(1)
            val now = eve.atTime(20, 30)
            val events = listOf(eve, day).flatMap {
                PrayerFlow.eventsFor(it, times(it), MosqueSchedule.DEFAULT, IslamicDays.of(it),
                    nextDay = IslamicDays.of(it.plusDays(1)))
            }
            val evening = times(eve).maghrib
            val notice = EidPrayerNotice.at(now, events, eve.atTime(evening.hour, evening.minute))
            val label = notice?.let { TvStrings.eidPrayerNote(it.prayer, it.iqamahAt, now) }
            assertEquals("Prayer shown on $eve", expected?.takeIf { it == day }, notice?.iqamahAt?.toLocalDate())
            if (notice != null) assertEquals(Prayer.AID_FITR, notice.prayer)
            "$eve=${label ?: "—"}"
        }
        report("r$revision official=$official manual=$manual source=${value.source} ${displays.joinToString()}")
    }

    private fun times(day: LocalDate) = requireNotNull(
        PrayerDataLoader.loadDayPrayerTimes(615, day.year, day.monthValue, day.dayOfMonth),
    ) { "Missing Tunis prayer times for $day" }

    private fun requireFreshProcess(label: String) {
        assertEquals(label, checkpoint.getString("stage", null))
        assertNotEquals("Launch this stage in a new process", checkpoint.getInt("pid", -1), android.os.Process.myPid())
    }

    private fun saveCheckpoint(label: String) {
        assertTrue(checkpoint.edit().putString("stage", label).putInt("pid", android.os.Process.myPid()).commit())
    }

    private fun report(line: String) {
        instrumentation.sendStatus(2, Bundle().apply { putString("stream", "\n$line\n") })
    }
}
