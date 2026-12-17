package com.tunisianprayertimes.remembrance

import com.tunisianprayertimes.access.ReminderAccessChanges

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.util.Log
import android.util.TypedValue
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.tunisianprayertimes.FastingDays
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.PrayerTimesRepository
import com.tunisianprayertimes.R
import com.tunisianprayertimes.adhkar.DhikrReminderScheduler
import com.tunisianprayertimes.engine.TimeEvent
import com.tunisianprayertimes.place.PrayerPlace
import com.tunisianprayertimes.postReminderIfAllowed
import com.tunisianprayertimes.fasting.FastingReminder
import com.tunisianprayertimes.quran.QuranReading
import com.tunisianprayertimes.quran.hifz.hifzOutsidePrayers
import com.tunisianprayertimes.remembrance.AdviceSchedule.Timing
import com.tunisianprayertimes.setNotificationAppearance
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Random
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * The optional «انصحني» reminder is silent. It follows daylight unless the reader chooses clock times.
 * Its existing preference file, channel ID and alarm identities carry readers' choices across upgrades.
 */
object DeathReminder {
    const val CHANNEL_ID = "death_remembrance"
    private const val PREFS = "death_remembrance"
    private const val NOTIFICATION_ID = 740301
    private const val ACTION_REMIND = "com.tunisianprayertimes.remembrance.REMIND"
    private const val ACTION_PAUSE = "com.tunisianprayertimes.remembrance.PAUSE_MONTH"
    private const val REPAIR_WORK = "death_remembrance_repair"
    /** The default window: from an hour after sunrise to 45 minutes before Maghrib. */
    private const val AFTER_SUNRISE_MINUTES = 60L
    private const val BEFORE_MAGHRIB_MINUTES = 45L
    private const val NONE = Long.MIN_VALUE
    private const val CUSTOM_SCHEDULE = "custom_schedule"
    private const val CUSTOM_ACTIVE = "custom_active"
    private const val SLOTS_AFTER = "slots_after"
    private val BLOCKED_RETRY = Duration.ofMinutes(30)
    private const val LAST_INTERVAL_AT = "review_last_at" // Existing custom intervals keep their last delivery.
    private const val ADVICE_INDEX = "editorial_advice_index"

    enum class Frequency(internal val key: String, val label: String) {
        DAILY("daily", "كل يوم"),
        EVERY_OTHER_DAY("every_other_day", "كل يومين"),
        THREE_TIMES("three_times", "ثلاث مرات أسبوعيًا"),
        TWICE("twice", "مرتان أسبوعيًا"),
        WEEKLY("weekly", "مرة أسبوعيًا"),
        FORTNIGHTLY("fortnightly", "كل أسبوعين"),
        MONTHLY("monthly", "مرة شهريًا"),
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val background = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    /** One refresh at a time: a reminder that is due is posted once, whoever notices it first. */
    private val lock = Any()
    private val saltLock = Any()

    /** Refreshes off the caller's thread: it reads prayer days and the reading's hold. */
    fun refreshLater(context: Context) {
        val app = context.applicationContext
        background.launch {
            runCatching { refresh(app) }.onFailure { Log.w("DeathReminder", "Could not refresh", it) }
        }
    }

    fun isEnabled(context: Context): Boolean = prefs(context).getBoolean("enabled", true)

    fun setEnabled(context: Context, enabled: Boolean): Boolean {
        if (enabled && !PrefsManager.hasConfirmedPlace(context)) return false
        val wasActive = notificationsRequested(context)
        val edit = prefs(context).edit().putBoolean("enabled", enabled).remove("paused_until_day")
        if (enabled && !isEnabled(context)) {
            val now = Instant.now().toEpochMilli()
            edit.putLong(SLOTS_AFTER, now)
            if (schedule(context).usesRollingInterval) edit.putLong(LAST_INTERVAL_AT, now)
        }
        edit.apply()
        if (wasActive != enabled) ReminderAccessChanges.changed()
        if (!enabled) cancelNotification(context)
        refreshLater(context)
        return true
    }

    /** Retired presets fall back to twice a week. A saved custom schedule still takes precedence. */
    fun frequency(context: Context): Frequency {
        val key = prefs(context).getString("frequency", null)
        return Frequency.entries.firstOrNull { it.key == key } ?: Frequency.TWICE
    }

    /** A quick choice is reversible: keep the last custom plan, including all its clock times. */
    internal fun customSchedule(context: Context, includeInactive: Boolean = false): AdviceSchedule? {
        val prefs = prefs(context)
        if (!includeInactive && !prefs.getBoolean(CUSTOM_ACTIVE, false)) return null
        val encoded = prefs.getString(CUSTOM_SCHEDULE, null) ?: return null
        return runCatching { AdviceSchedule.decode(encoded) }.getOrNull()
    }

    internal fun schedule(context: Context): AdviceSchedule =
        customSchedule(context) ?: AdviceSchedule.preset(frequency(context), salt(context))

    fun setFrequency(context: Context, frequency: Frequency) =
        applySchedule(context, AdviceSchedule.preset(frequency, salt(context)), frequency)

    internal fun saveSchedule(context: Context, choice: AdviceSchedule) = applySchedule(context, choice, null)

    private fun applySchedule(context: Context, choice: AdviceSchedule, preset: Frequency?) {
        val previous = schedule(context)
        val edit = prefs(context).edit().putBoolean(CUSTOM_ACTIVE, preset == null)
        if (preset == null) edit.putString(CUSTOM_SCHEDULE, choice.encode())
        else edit.putString("frequency", preset.key)
        if (previous != choice) {
            val now = Instant.now().toEpochMilli()
            // A new plan starts now. Do not replay an earlier clock time or a missed part of the day.
            edit.putLong(SLOTS_AFTER, now)
            if (choice.usesRollingInterval) edit.putLong(LAST_INTERVAL_AT, now)
        }
        edit.apply()
        if (isEnabled(context)) refreshLater(context)
    }

    private fun salt(context: Context): Long = synchronized(saltLock) {
        val settings = prefs(context)
        if (settings.contains("salt")) return@synchronized settings.getLong("salt", 0L)
        // The reader's own draw of days and minutes, including when defaults are used.
        val salt = Random().nextLong()
        settings.edit().putLong("salt", salt).apply()
        salt
    }

    private fun zone(context: Context): ZoneId = FastingReminder.zone(context)

    fun today(context: Context, now: Instant = Instant.now()): LocalDate = now.atZone(zone(context)).toLocalDate()

    /** The first day the reminder comes again after a pause, as an epoch day. */
    private fun pausedUntilDay(context: Context): Long = prefs(context).getLong("paused_until_day", 0L)

    fun pausedUntil(context: Context, now: Instant = Instant.now()): LocalDate? =
        pausedUntilDay(context).takeIf { it > today(context, now).toEpochDay() }?.let(LocalDate::ofEpochDay)

    internal fun pause(context: Context, days: Int, now: Instant = Instant.now()) {
        require(days in 1..365)
        val wasActive = notificationsRequested(context, now)
        prefs(context).edit().putLong("paused_until_day", today(context, now).plusDays(days.toLong()).toEpochDay()).apply()
        if (wasActive) ReminderAccessChanges.changed()
        cancelNotification(context)
        refreshLater(context)
    }

    fun resume(context: Context) {
        val wasPaused = isEnabled(context) && pausedUntil(context) != null
        prefs(context).edit().remove("paused_until_day").putLong(SLOTS_AFTER, Instant.now().toEpochMilli()).apply()
        if (wasPaused) ReminderAccessChanges.changed()
        refreshLater(context)
    }

    internal fun notificationsRequested(context: Context, now: Instant = Instant.now()): Boolean =
        isEnabled(context) && pausedUntil(context, now) == null

    // ---- The days and the moment ----

    internal fun chosenDay(day: LocalDate, frequency: Frequency, salt: Long): Boolean =
        AdviceSchedule.preset(frequency, salt).includes(day, salt)

    /** Skip both Eids, including uncertain dates abroad or before the official announcement. */
    private fun eid(context: Context, day: LocalDate): Boolean =
        FastingDays.mayBeEid(day, abroad = PrayerTimesRepository.place(context) !is PrayerPlace.Inm)

    /** The cutoff belongs to this occurrence, so a delayed alarm cannot deliver two slots together. */
    data class Moment(
        val day: LocalDate,
        val at: Instant,
        val windowEnd: Instant,
        val kind: Kind = Kind.DAY,
    ) {
        enum class Kind { DAY, INTERVAL, SLOT }
    }

    private fun windowFor(context: Context, day: LocalDate, custom: AdviceSchedule.Window?): Moment? {
        val prayers = PrayerTimesRepository.prayerDay(context, day) ?: return null
        val start: Instant
        val end: Instant
        if (custom == null) {
            start = prayers[TimeEvent.SUNRISE]?.at?.plus(Duration.ofMinutes(AFTER_SUNRISE_MINUTES)) ?: return null
            end = prayers[TimeEvent.MAGHRIB]?.at?.minus(Duration.ofMinutes(BEFORE_MAGHRIB_MINUTES)) ?: return null
        } else {
            val zone = zone(context)
            start = day.atStartOfDay().plusMinutes(custom.start.toLong()).atZone(zone).toInstant()
            end = day.atStartOfDay().plusMinutes(custom.end.toLong()).atZone(zone).toInstant()
        }
        return if (end > start) Moment(day, start, end) else null
    }

    /** One stable draw per part of the window. Count one keeps the original daylight draw. */
    private fun spreadMoment(window: Moment, count: Int, salt: Long, now: Instant, after: Long): Moment? {
        val base = window.at.toEpochMilli()
        val duration = window.windowEnd.toEpochMilli() - base
        for (index in 0 until count) {
            val start = base + duration * index / count
            val end = base + duration * (index + 1) / count
            if (end <= now.toEpochMilli()) continue
            val draw = AdviceSchedule.minuteDraw(salt xor index.toLong(), window.day)
            for (attempt in 1..3) {
                val at = hifzOutsidePrayers(start + (draw.nextDouble() * (end - start)).toLong())
                if (at < end) {
                    if (at <= after) break
                    return Moment(window.day, Instant.ofEpochMilli(at), Instant.ofEpochMilli(end),
                        if (count == 1) Moment.Kind.DAY else Moment.Kind.SLOT)
                }
            }
        }
        return null
    }

    /** A clock slot expires at the next one, at the end of the chosen window, or after 90 minutes. */
    private fun clockMoment(
        day: LocalDate, zone: ZoneId, times: Iterable<Int>, endMinute: Int, now: Instant, after: Long,
    ): Moment? {
        val endOfWindow = day.atStartOfDay().plusMinutes(endMinute.toLong()).atZone(zone).toInstant()
        val slots = times.mapNotNull { minute ->
            val local = day.atStartOfDay().plusMinutes(minute.toLong())
            val clock = local.atZone(zone)
            // A missing DST minute must not turn into a second occurrence an hour later.
            clock.toInstant().takeIf { clock.toLocalDateTime() == local }
        }
        slots.forEachIndexed { index, at ->
            if (at.toEpochMilli() <= after) return@forEachIndexed
            val end = minOf(slots.getOrNull(index + 1) ?: endOfWindow, at.plus(Duration.ofMinutes(90)))
            if (end > maxOf(now, at)) return Moment(day, at, end, Moment.Kind.SLOT)
        }
        return null
    }

    /** The next eligible reminder whose window is still open. */
    fun next(context: Context, now: Instant = Instant.now()): Moment? {
        if (!isEnabled(context) || !PrefsManager.canUsePlaceForAutomation(context)) return null
        val salt = salt(context)
        val custom = customSchedule(context)
        val schedule = custom ?: AdviceSchedule.preset(frequency(context), salt)
        val first = LocalDate.ofEpochDay(maxOf(today(context, now).toEpochDay(), pausedUntilDay(context)))
        // Allow for a skipped monthly date or a long interval falling on Eid.
        val horizon = maxOf(63, 2 * ((schedule.days as? AdviceSchedule.Days.Every)?.period ?: 1) + 1)
        val prefs = prefs(context)
        val posted = prefs.getLong("posted_day", NONE)
        val after = if (custom == null) NONE else prefs.getLong(SLOTS_AFTER, NONE)
        val last = Instant.ofEpochMilli(prefs.getLong(LAST_INTERVAL_AT, 0L))
        val zone = zone(context)
        val clockTimes = schedule.clockTimes
        for (offset in 0 until horizon) {
            val day = first.plusDays(offset.toLong())
            if (!schedule.includes(day, salt) || eid(context, day)) continue
            if (clockTimes != null) {
                if (PrayerTimesRepository.prayerDay(context, day) == null) continue
                clockMoment(day, zone, clockTimes, schedule.window?.end ?: 1440, now, after)?.let { return it }
                continue
            }
            val window = windowFor(context, day, schedule.window) ?: continue
            val timing = schedule.timing
            if (timing is Timing.Interval) {
                val at = maxOf(window.at, last.plus(Duration.ofMinutes(timing.minutes.toLong())))
                if (window.windowEnd > maxOf(now, at)) return window.copy(at = at, kind = Moment.Kind.INTERVAL)
            } else if (timing is Timing.Spread) {
                if (timing.count == 1 && day.toEpochDay() == posted) continue
                spreadMoment(window, timing.count, salt, now, after)?.let { return it }
            }
        }
        return null
    }

    // ---- The notification ----

    private fun updateChannel(context: Context, remindersEnabled: Boolean) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing == null && !remindersEnabled) return
        val name = context.getString(R.string.advise_me)
        val description = "نصيحة من القرآن أو السنّة"
        if (existing != null && existing.name == name && existing.description == description) return
        val channel = existing ?: NotificationChannel(CHANNEL_ID, name, NotificationManager.IMPORTANCE_LOW)
        channel.name = name
        channel.description = description
        manager.createNotificationChannel(channel)
    }

    private fun cancelNotification(context: Context) {
        context.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
    }

    /** A tap opens the card by ID, even if the rotation advances before it is opened. */
    private fun post(context: Context, moment: Moment, now: Instant): Boolean {
        if (!PrefsManager.canUsePlaceForAutomation(context)) return false
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        val item = AdviceCatalogue.get(context).forDelivery(prefs(context).getLong(ADVICE_INDEX, 0L))
        val open = PendingIntent.getActivity(
            context, NOTIFICATION_ID,
            Intent(context, DeathRemembranceActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .setData(Uri.Builder().scheme("remembrance").authority("reading").appendPath(item.id).build())
                .putExtra(DeathRemembranceActivity.EXTRA_READING_ID, item.id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val endOfDay = moment.day.plusDays(1).atStartOfDay(zone(context)).toInstant()
        val hadith = AdviceEvidenceIndex.notificationHadith(context, item)
        val quran = if (hadith == null) AdviceEvidenceIndex.notificationQuran(context, item) else null
        val (collapsedVerse, expandedVerse) = quran?.forNotification(context.resources) ?: (null to null)
        val body = collapsedVerse ?: hadith?.excerpt
            ?: AdviceEvidenceIndex.notificationSaying(context, item) ?: item.source.adviceCitation()
        // The system owns the layout. Use a conservative budget so larger text gets the key passage first.
        val fontScale = context.resources.configuration.fontScale.coerceAtLeast(1f)
        val expandedBody = expandedVerse ?: hadith?.report?.takeIf { report ->
            report.count { it.category != CharCategory.NON_SPACING_MARK } <= 160 / fontScale
        } ?: body
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setNotificationAppearance(context, R.drawable.ic_adhkar_leaf)
            .setContentTitle(item.title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(expandedBody))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setTimeoutAfter(Duration.between(now, endOfDay).toMillis().coerceAtLeast(60_000L))
            .setOnlyAlertOnce(true)
            .setSilent(true)
        // The user can switch off or pause while the reading is being prepared.
        return notificationsRequested(context, now) && manager.postReminderIfAllowed(context, NOTIFICATION_ID, builder.build())
    }

    private fun AdviceNotificationQuran.forNotification(resources: Resources): Pair<String, String> {
        val metrics = resources.displayMetrics
        val paint = TextPaint().apply {
            textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 14f, metrics)
        }
        val screenWidth = resources.configuration.screenWidthDp
        // System notification templates vary by device. Reserve room for their margins, icon, header and action.
        val collapsedWidth = (screenWidth - 112) * metrics.density
        val expandedWidth = ((screenWidth - 72) * metrics.density).toInt().coerceAtLeast(1)
        val layout = StaticLayout.Builder.obtain(verses, 0, verses.length, paint, expandedWidth)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .build()
        val collapsed = if (Layout.getDesiredWidth(verses, paint) <= collapsedWidth) verses else excerpt
        val expanded = if (layout.height <= 104 * metrics.density) verses else excerpt
        return collapsed to expanded
    }

    private fun broadcast(context: Context, action: String, code: Int): PendingIntent = PendingIntent.getBroadcast(
        context, code, Intent(context, DeathReminderReceiver::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    // ---- Scheduling ----

    private fun alarmIntent(context: Context, backup: Boolean): PendingIntent = PendingIntent.getBroadcast(
        context, if (backup) 21 else 20,
        Intent(context, DeathReminderReceiver::class.java).setAction(ACTION_REMIND)
            .setData(Uri.parse(if (backup) "remembrance://day/backup" else "remembrance://day")),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /**
     * Posts the reminder once its moment has come, unless a prayer is going on or the Qur'an is being read (then
     * it waits for their end, within the day's window), and arms one alarm for what comes next.
     */
    fun refresh(context: Context, now: Instant = Instant.now()) {
        synchronized(lock) { refreshLocked(context.applicationContext, now) }
    }

    private fun refreshLocked(app: Context, now: Instant) {
        val alarms = app.getSystemService(AlarmManager::class.java) ?: return
        val exact = alarmIntent(app, backup = false)
        val backup = alarmIntent(app, backup = true)
        alarms.cancel(exact)
        alarms.cancel(backup)
        val canRemind = isEnabled(app) && PrefsManager.canUsePlaceForAutomation(app)
        updateChannel(app, canRemind)
        runCatching {
            val work = WorkManager.getInstance(app)
            if (canRemind) {
                work.enqueueUniquePeriodicWork(REPAIR_WORK, ExistingPeriodicWorkPolicy.KEEP,
                    PeriodicWorkRequestBuilder<DeathReminderRepairWorker>(12, TimeUnit.HOURS).build())
            } else {
                work.cancelUniqueWork(REPAIR_WORK)
            }
        }.onFailure { Log.w("DeathReminder", "Could not update the repair work", it) }
        if (!canRemind) {
            cancelNotification(app)
            return
        }
        val today = today(app, now)
        if (pausedUntil(app, now) != null || eid(app, today)) {
            cancelNotification(app)
        }
        var next = next(app, now) ?: return
        if (next.at <= now) {
            val nowMs = now.toEpochMilli()
            // Held by a prayer or by the Qur'an being read: the reminder waits, still within the day's window.
            val free = hifzOutsidePrayers(maxOf(nowMs, QuranReading.holdsUntil(app, nowMs) ?: nowMs))
            next = when {
                FastingReminder.placeElsewhere(app, now) -> finish(app, next, next.windowEnd) ?: return
                free <= nowMs -> {
                    if (post(app, next, now)) {
                        finish(app, next, now, delivered = true) ?: return
                    } else {
                        // Keep the reminder eligible if access changes, but avoid rearming an elapsed alarm.
                        val retry = now.plus(BLOCKED_RETRY)
                        if (next.kind == Moment.Kind.INTERVAL && retry < next.windowEnd) next.copy(at = retry)
                        else next(app, next.windowEnd) ?: return
                    }
                }
                else -> {
                    val freeAt = Instant.ofEpochMilli(free)
                    if (freeAt < next.windowEnd) next.copy(at = freeAt)
                    else finish(app, next, next.windowEnd) ?: return
                }
            }
        }
        val at = next.at.toEpochMilli()
        if (DhikrReminderScheduler.exactAlarmsEnabled(app)) {
            runCatching { alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, exact) }
        }
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, backup)
    }

    private fun finish(context: Context, moment: Moment, at: Instant, delivered: Boolean = false): Moment? {
        val prefs = prefs(context)
        val edit = prefs.edit()
        when (moment.kind) {
            Moment.Kind.DAY -> edit.putLong("posted_day", moment.day.toEpochDay())
            Moment.Kind.SLOT -> edit.putLong(SLOTS_AFTER, moment.windowEnd.toEpochMilli() - 1)
            Moment.Kind.INTERVAL -> edit.putLong(LAST_INTERVAL_AT, at.toEpochMilli())
        }
        if (delivered) edit.putLong(ADVICE_INDEX, prefs.getLong(ADVICE_INDEX, 0L) + 1)
        edit.apply()
        return next(context, at)
    }

    internal fun onAction(context: Context, action: String?) {
        when (action) {
            ACTION_REMIND -> refresh(context)
            ACTION_PAUSE -> pause(context, 30)
        }
    }
}

class DeathReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val result = goAsync()
        val app = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                DeathReminder.onAction(app, intent.action)
            } catch (error: Exception) {
                Log.w("DeathReminder", "Could not handle ${intent.action}", error)
            } finally {
                result.finish()
            }
        }
    }
}

/** Twice a day: a reminder an OEM held back still comes within its window, and the next one is armed again. */
class DeathReminderRepairWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        DeathReminder.refresh(applicationContext)
        Result.success()
    } catch (_: Exception) {
        Result.retry()
    }
}
