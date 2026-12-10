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
import com.tunisianprayertimes.setNotificationAppearance
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Random
import java.util.SplittableRandom
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * The optional «انصحني» reminder delivers the day's advice silently during daylight, outside prayer times.
 * Its existing preference file, channel ID and alarm identities carry readers' choices across upgrades.
 */
object DeathReminder {
    const val CHANNEL_ID = "death_remembrance"
    private const val PREFS = "death_remembrance"
    private const val NOTIFICATION_ID = 740301
    private const val ACTION_REMIND = "com.tunisianprayertimes.remembrance.REMIND"
    private const val ACTION_PAUSE = "com.tunisianprayertimes.remembrance.PAUSE_MONTH"
    private const val REPAIR_WORK = "death_remembrance_repair"
    /** The day's window: from an hour after sunrise to 45 minutes before Maghrib, never at night. */
    private const val AFTER_SUNRISE_MINUTES = 60L
    private const val BEFORE_MAGHRIB_MINUTES = 45L
    /** A pause of a month, for whoever grieves or is anxious. */
    private const val PAUSE_DAYS = 30L
    /** Look far enough to find a second monthly date if the first cannot be used. */
    private const val HORIZON_DAYS = 62
    private const val NONE = Long.MIN_VALUE
    private val REVIEW_INTERVAL = Duration.ofMinutes(30)
    private const val REVIEW_LAST_AT = "review_last_at"
    private const val REVIEW_INDEX = "review_index"
    private const val ADVICE_INDEX = "editorial_advice_index"

    enum class Frequency(internal val key: String, val label: String) {
        // Temporary option for reviewing the advice entries.
        EVERY_30_MINUTES("every_30_minutes", "كل 30 دقيقة"),
        DAILY("daily", "كل يوم"),
        EVERY_OTHER_DAY("every_other_day", "كل يومين"),
        THREE_TIMES("three_times", "ثلاث مرات في الأسبوع"),
        TWICE("twice", "مرتين في الأسبوع"),
        WEEKLY("weekly", "مرة في الأسبوع"),
        FORTNIGHTLY("fortnightly", "كل أسبوعين"),
        MONTHLY("monthly", "مرة في الشهر"),
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val background = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    /** One refresh at a time: a reminder that is due is posted once, whoever notices it first. */
    private val lock = Any()

    /** Refreshes off the caller's thread: it reads prayer days and the reading's hold. */
    fun refreshLater(context: Context) {
        val app = context.applicationContext
        background.launch {
            runCatching { refresh(app) }.onFailure { Log.w("DeathReminder", "Could not refresh", it) }
        }
    }

    fun isEnabled(context: Context): Boolean = prefs(context).getBoolean("enabled", false)

    fun setEnabled(context: Context, enabled: Boolean): Boolean {
        if (enabled && !PrefsManager.hasConfirmedPlace(context)) return false
        val wasActive = notificationsRequested(context)
        val edit = prefs(context).edit().putBoolean("enabled", enabled).remove("paused_until_day")
        if (enabled && !isEnabled(context) && frequency(context) == Frequency.EVERY_30_MINUTES) {
            edit.putLong(REVIEW_LAST_AT, Instant.now().toEpochMilli())
        }
        // The reader's own draw of days and minutes, so two phones do not ring together.
        if (enabled && !prefs(context).contains("salt")) edit.putLong("salt", Random().nextLong())
        edit.apply()
        if (wasActive != enabled) ReminderAccessChanges.changed()
        if (!enabled) cancelNotification(context)
        refreshLater(context)
        return true
    }

    fun frequency(context: Context): Frequency {
        val key = prefs(context).getString("frequency", null)
        return Frequency.entries.firstOrNull { it.key == key } ?: Frequency.TWICE
    }

    fun setFrequency(context: Context, frequency: Frequency) {
        val edit = prefs(context).edit().putString("frequency", frequency.key)
        if (frequency == Frequency.EVERY_30_MINUTES && frequency(context) != frequency) {
            edit.putLong(REVIEW_LAST_AT, Instant.now().toEpochMilli())
        }
        edit.apply()
        refreshLater(context)
    }

    private fun salt(context: Context): Long = prefs(context).getLong("salt", 0L)

    private fun zone(context: Context): ZoneId = FastingReminder.zone(context)

    fun today(context: Context, now: Instant = Instant.now()): LocalDate = now.atZone(zone(context)).toLocalDate()

    /** The first day the reminder comes again after a pause, as an epoch day. */
    private fun pausedUntilDay(context: Context): Long = prefs(context).getLong("paused_until_day", 0L)

    fun pausedUntil(context: Context, now: Instant = Instant.now()): LocalDate? =
        pausedUntilDay(context).takeIf { it > today(context, now).toEpochDay() }?.let(LocalDate::ofEpochDay)

    fun pauseMonth(context: Context, now: Instant = Instant.now()) {
        val wasActive = notificationsRequested(context, now)
        prefs(context).edit().putLong("paused_until_day", today(context, now).plusDays(PAUSE_DAYS).toEpochDay()).apply()
        if (wasActive) ReminderAccessChanges.changed()
        cancelNotification(context)
        refresh(context, now)
    }

    fun resume(context: Context) {
        val wasPaused = isEnabled(context) && pausedUntil(context) != null
        prefs(context).edit().remove("paused_until_day").apply()
        if (wasPaused) ReminderAccessChanges.changed()
        refreshLater(context)
    }

    internal fun notificationsRequested(context: Context, now: Instant = Instant.now()): Boolean =
        isEnabled(context) && pausedUntil(context, now) == null

    // ---- The days and the moment ----

    /** Weekly choices draw new days each Monday. Longer and alternate-day intervals keep a fixed phase. */
    internal fun chosenDay(day: LocalDate, frequency: Frequency, salt: Long): Boolean {
        when (frequency) {
            Frequency.EVERY_30_MINUTES, Frequency.DAILY -> return true
            Frequency.EVERY_OTHER_DAY -> return intervalDay(day, 2, salt)
            Frequency.FORTNIGHTLY -> return intervalDay(day, 14, salt)
            Frequency.MONTHLY -> return day.dayOfMonth == draw(salt, 0L, CADENCE_STREAM).nextInt(1, 29)
            Frequency.THREE_TIMES, Frequency.TWICE, Frequency.WEEKLY -> Unit
        }
        // Weeks from Monday: 1970-01-01, epoch day 0, was a Thursday.
        val week = Math.floorDiv(day.toEpochDay() + 3, 7L)
        val weekday = Math.floorMod(day.toEpochDay() + 3, 7L).toInt()
        val draw = draw(salt, week, WEEK_STREAM)
        val first = draw.nextInt(7)
        if (weekday == first) return true
        if (frequency == Frequency.WEEKLY) return false
        if (frequency == Frequency.THREE_TIMES) return weekday == (first + 2) % 7 || weekday == (first + 4) % 7
        val second = (first + 2 + draw.nextInt(4)) % 7
        return weekday == second
    }

    private fun intervalDay(day: LocalDate, intervalDays: Int, salt: Long): Boolean =
        Math.floorMod(day.toEpochDay(), intervalDays.toLong()) ==
            draw(salt, intervalDays.toLong(), CADENCE_STREAM).nextInt(intervalDays).toLong()

    /** A reminder's scheduled time and the end of its daylight window. */
    data class Moment(val day: LocalDate, val at: Instant, val windowEnd: Instant, val reviewIndex: Long? = null)

    private fun daylightWindow(context: Context, day: LocalDate): Moment? {
        val prayers = PrayerTimesRepository.prayerDay(context, day) ?: return null
        val sunrise = prayers[TimeEvent.SUNRISE]?.at ?: return null
        val maghrib = prayers[TimeEvent.MAGHRIB]?.at ?: return null
        val start = sunrise.plus(Duration.ofMinutes(AFTER_SUNRISE_MINUTES))
        val end = maghrib.minus(Duration.ofMinutes(BEFORE_MAGHRIB_MINUTES))
        if (end <= start) return null
        return Moment(day, start, end)
    }

    /** A minute of [day]'s daylight window drawn from [salt] and moved out of any prayer. */
    private fun momentFor(context: Context, day: LocalDate, salt: Long): Moment? {
        val window = daylightWindow(context, day) ?: return null
        val start = window.at.toEpochMilli()
        val end = window.windowEnd.toEpochMilli()
        val draw = draw(salt, day.toEpochDay(), MINUTE_STREAM)
        repeat(3) {
            val at = hifzOutsidePrayers(start + (draw.nextDouble() * (end - start)).toLong())
            if (at < end) return window.copy(at = Instant.ofEpochMilli(at))
        }
        return null
    }

    private const val WEEK_STREAM = 0x5745454BL
    private const val MINUTE_STREAM = 0x4D494E55L
    private const val CADENCE_STREAM = 0x43414445L

    /**
     * The reader's draw for [index]: the same on every refresh, and unrelated from one index to the
     * next. Seeds side by side make java.util.Random's first numbers nearly equal; SplittableRandom mixes each output.
     */
    private fun draw(salt: Long, index: Long, stream: Long) =
        SplittableRandom(salt xor (index * -7046029254386353131L) xor (stream * 0x2545F4914F6CDD1DL))

    /** The two Eids are days of joy: no scheduled advice on them, nor on a day that may be one abroad or unannounced. */
    private fun eid(context: Context, day: LocalDate): Boolean =
        FastingDays.mayBeEid(day, abroad = PrayerTimesRepository.place(context) !is PrayerPlace.Inm)

    /** The next eligible reminder whose window is still open. */
    fun next(context: Context, now: Instant = Instant.now()): Moment? {
        if (!isEnabled(context) || !PrefsManager.canUsePlaceForAutomation(context)) return null
        val frequency = frequency(context)
        val salt = salt(context)
        val firstEligibleDay = maxOf(today(context, now).toEpochDay(), pausedUntilDay(context))
        val days = generateSequence(LocalDate.ofEpochDay(firstEligibleDay)) { it.plusDays(1) }.take(HORIZON_DAYS)
        val prefs = prefs(context)
        if (frequency == Frequency.EVERY_30_MINUTES) {
            val due = Instant.ofEpochMilli(prefs.getLong(REVIEW_LAST_AT, 0L)).plus(REVIEW_INTERVAL)
            return days.filterNot { eid(context, it) }
                .mapNotNull { daylightWindow(context, it) }
                .map { window ->
                    window.copy(at = maxOf(window.at, due), reviewIndex = prefs.getLong(REVIEW_INDEX, window.day.toEpochDay()))
                }
                .firstOrNull { it.windowEnd > maxOf(now, it.at) }
        }
        val posted = prefs.getLong("posted_day", NONE)
        return days
            .filter { it.toEpochDay() != posted }
            .filter { chosenDay(it, frequency, salt) && !eid(context, it) }
            .mapNotNull { momentFor(context, it, salt) }
            .firstOrNull { it.windowEnd > now }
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
            .addAction(0, "أوقف التذكير شهرًا", broadcast(context, ACTION_PAUSE, 1))
        return manager.postReminderIfAllowed(context, NOTIFICATION_ID, builder.build())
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
        val lastReview = Instant.ofEpochMilli(prefs(app).getLong(REVIEW_LAST_AT, 0L))
        if ((prefs(app).getLong("posted_day", NONE) == today.toEpochDay() || today(app, lastReview) == today) && eid(app, today)) {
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
                        val retry = now.plus(REVIEW_INTERVAL)
                        if (next.reviewIndex != null && retry < next.windowEnd) next.copy(at = retry)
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
        val reviewIndex = moment.reviewIndex
        if (reviewIndex == null) {
            edit.putLong("posted_day", moment.day.toEpochDay())
        } else {
            edit.putLong(REVIEW_LAST_AT, at.toEpochMilli())
            if (delivered) edit.putLong(REVIEW_INDEX, reviewIndex + 1)
        }
        if (delivered) edit.putLong(ADVICE_INDEX, prefs.getLong(ADVICE_INDEX, 0L) + 1)
        edit.apply()
        return next(context, at)
    }

    internal fun onAction(context: Context, action: String?) {
        when (action) {
            ACTION_REMIND -> refresh(context)
            ACTION_PAUSE -> pauseMonth(context)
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
