package com.tunisianprayertimes

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Bundle
import android.util.Log
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.VisibleForTesting
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import com.tunisianprayertimes.mosque.MosqueSettingsActivity
import com.tunisianprayertimes.mosque.presence.AutomaticSilenceMode
import com.tunisianprayertimes.ui.AndroidAppTheme
import com.tunisianprayertimes.ui.AppBackground
import com.tunisianprayertimes.ui.MainScreen
import com.tunisianprayertimes.ui.MosqueUpgradeIntroduction
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.tunisianprayertimes.wake.WakeAlarmQueueHolder
import com.tunisianprayertimes.wake.WakeAlertActivity
import java.util.Locale

object MainTabNavigation {
    const val EXTRA_DESTINATION = "com.tunisianprayertimes.extra.MAIN_DESTINATION"
    const val DESTINATION_PRAYERS = "prayers"
    const val DESTINATION_ALARMS = "alarms"
    /** The old name of the «عباداتي» tab, which still opens it. */
    const val DESTINATION_QIBLA = "qibla"
    const val DESTINATION_WORSHIP = "worship"
    const val DESTINATION_ADHKAR = "adhkar"
    const val DESTINATION_QURAN = "quran"
    const val EXTRA_DHIKR_REMINDER_ID = "com.tunisianprayertimes.extra.DHIKR_REMINDER_ID"
    /** What the Quran tab opens: «المراجعة» or its day's review. */
    const val EXTRA_QURAN_ACTION = "com.tunisianprayertimes.extra.QURAN_ACTION"
    const val QURAN_ACTION_HIFZ = "hifz"
    const val QURAN_ACTION_HIFZ_REVIEW = "hifz_review"
    const val QURAN_ACTION_HIFZ_RECORD = "hifz_record"
    /** What the prayers tab opens: the city picker, from the travel notification (6.8). */
    const val EXTRA_PRAYERS_ACTION = "com.tunisianprayertimes.extra.PRAYERS_ACTION"
    const val PRAYERS_ACTION_CHOOSE_PLACE = "choose_place"
    /** What the «عباداتي» tab opens: the fasting card's sheet, or the suhoor alarm's questions. */
    const val EXTRA_WORSHIP_ACTION = "com.tunisianprayertimes.extra.WORSHIP_ACTION"
    const val WORSHIP_ACTION_FASTING = "fasting"
    const val WORSHIP_ACTION_SUHOOR = "suhoor"
    const val WORSHIP_ACTION_REMEMBRANCE = "remembrance"
}

/**
 * Tab requests from launch and notification intents, numbered so each is handled once.
 *
 * The numbering outlives the activity. After a re-creation (process death, "Don't keep
 * activities") the Adhkar tab restores the last request it handled, so a count restarted
 * at zero would make the next reminder tap look already handled and open only the tab.
 */
internal class MainTabRequests {
    data class Request(
        val destination: String?,
        val sequence: Int,
        val dhikrReminderId: String? = null,
        val dhikrOccurrenceId: String? = null,
        val quranAction: String? = null,
        val prayersAction: String? = null,
        val worshipAction: String? = null,
    )

    private var sequence = 0
    var current by mutableStateOf(Request(destination = null, sequence = 0))
        private set

    fun onCreate(intent: Intent?, savedInstanceState: Bundle?) {
        if (savedInstanceState == null) {
            accept(intent)
            return
        }
        // A re-created activity keeps its original launch intent; replaying it would force
        // that tab again or reopen an old reminder. New taps arrive through onNewIntent.
        // Restore the last request under its own number but without its tab: the Adhkar
        // tab skips it if handled and retries it if the re-creation interrupted it.
        sequence = savedInstanceState.getInt(STATE_SEQUENCE)
        current = Request(
            destination = null,
            sequence = sequence,
            dhikrReminderId = savedInstanceState.getString(STATE_DHIKR_REMINDER_ID),
            dhikrOccurrenceId = savedInstanceState.getString(STATE_DHIKR_OCCURRENCE_ID),
            // The Quran tab skips a hifz request it already handled and retries one a re-creation interrupted.
            quranAction = savedInstanceState.getString(STATE_QURAN_ACTION),
        )
    }

    fun onNewIntent(intent: Intent) = accept(intent)

    fun onSaveInstanceState(outState: Bundle) {
        outState.putInt(STATE_SEQUENCE, sequence)
        outState.putString(STATE_DHIKR_REMINDER_ID, current.dhikrReminderId)
        outState.putString(STATE_DHIKR_OCCURRENCE_ID, current.dhikrOccurrenceId)
        outState.putString(STATE_QURAN_ACTION, current.quranAction)
    }

    private fun accept(intent: Intent?) {
        // Reopening from Recents relaunches with the task's original intent, not a new tap.
        if (intent == null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        val destination = intent.getStringExtra(MainTabNavigation.EXTRA_DESTINATION) ?: return
        sequence += 1
        current = Request(
            destination = destination,
            sequence = sequence,
            dhikrReminderId = intent.getStringExtra(MainTabNavigation.EXTRA_DHIKR_REMINDER_ID),
            dhikrOccurrenceId = intent.getStringExtra(com.tunisianprayertimes.adhkar.DhikrReminderScheduler.EXTRA_OCCURRENCE_ID),
            quranAction = intent.getStringExtra(MainTabNavigation.EXTRA_QURAN_ACTION),
            prayersAction = intent.getStringExtra(MainTabNavigation.EXTRA_PRAYERS_ACTION),
            worshipAction = intent.getStringExtra(MainTabNavigation.EXTRA_WORSHIP_ACTION),
        )
    }

    private companion object {
        const val STATE_SEQUENCE = "com.tunisianprayertimes.state.TAB_REQUEST_SEQUENCE"
        const val STATE_DHIKR_REMINDER_ID = "com.tunisianprayertimes.state.TAB_REQUEST_DHIKR_REMINDER_ID"
        const val STATE_DHIKR_OCCURRENCE_ID = "com.tunisianprayertimes.state.TAB_REQUEST_DHIKR_OCCURRENCE_ID"
        const val STATE_QURAN_ACTION = "com.tunisianprayertimes.state.TAB_REQUEST_QURAN_ACTION"
    }
}

/**
 * The launcher icon, tapped while the app's task began with another intent (a notification tap, a shell start).
 * Android does not bring that task back as it was: it puts a fresh activity, open on the prayers tab, over the one
 * the user left. That fresh one closes at once, and the task shows as it was left.
 */
internal fun isLauncherTapOverLeftTask(intent: Intent?, isTaskRoot: Boolean, savedInstanceState: Bundle?): Boolean =
    savedInstanceState == null && !isTaskRoot && isPlainLauncherIntent(intent)

private fun isPlainLauncherIntent(intent: Intent?): Boolean =
    intent?.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_LAUNCHER) &&
        // The launcher shortcuts carry a destination: theirs is a request to follow.
        !intent.hasExtra(MainTabNavigation.EXTRA_DESTINATION)

class MainActivity : AppCompatActivity() {
    private var showMosqueUpgradeIntro by mutableStateOf(false)
    private var dateNetworkRegistered = false
    private val dateNetwork = object : ConnectivityManager.NetworkCallback() {
        private var validated: Network? = null

        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
            if (capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) {
                if (validated != network) OfficialDateRefreshWorker.request(this@MainActivity)
                validated = network
            } else if (validated == network) validated = null
        }

        override fun onLost(network: Network) {
            if (validated == network) validated = null
        }
    }

    @VisibleForTesting
    internal val tabRequests = MainTabRequests()
    internal var firstRunTimetable by mutableStateOf<FirstRunTimetableSession?>(null)
        private set
    /** Abroad, a cold process's first prayer days being computed since onCreate. */
    private var firstPrayerDays: kotlinx.coroutines.Job? = null

    override fun attachBaseContext(newBase: Context) {
        val locale = Locale.forLanguageTag("ar-TN-u-nu-latn")
        Locale.setDefault(locale)
        val config = newBase.resources.configuration.apply { setLocale(locale) }
        super.attachBaseContext(newBase.createConfigurationContext(config))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (isLauncherTapOverLeftTask(intent, isTaskRoot, savedInstanceState)) {
            finish()
            return
        }
        tabRequests.onCreate(intent, savedInstanceState)
        // Opened on the Quran tab (its shortcut, a hifz reminder): the vector book's shared drawings are read from now,
        // beside the screen's first frame, not from the tab's first composition.
        if (tabRequests.current.destination == MainTabNavigation.DESTINATION_QURAN) {
            com.tunisianprayertimes.ui.QuranOpenTrace.request("launch")
            // The front page, its verses' places and its rows read ahead, from now (QuranOpening, 13 Dec 2026).
            com.tunisianprayertimes.ui.QuranOpening.prefetch(this)
        } else if (savedInstanceState?.getBoolean(STATE_QURAN_TAB_SHOWN) == true) {
            // Re-created with the Quran tab in front (the process ended in the background while reading): the saved tab
            // comes back with the screen, so the activity reads its page ahead itself (13 Dec 2026).
            com.tunisianprayertimes.ui.QuranOpenTrace.request("re-created")
            com.tunisianprayertimes.ui.QuranOpening.prefetch(this)
        }
        // Abroad, a cold process's first prayer days, computed from here on another thread (13 Dec 2026): mostly a few
        // milliseconds, done before the first frame, which then shows the screen itself rather than a frame of
        // «preparing» first (150 ms of a cold start on a Redmi 12). When they take longer, the screen waits as before.
        if (!PrayerTimesRepository.isWarm(this)) firstPrayerDays = lifecycleScope.launch(Dispatchers.Default) {
            runCatching { PrayerTimesRepository.warm(applicationContext) }
        }
        showMosqueUpgradeIntro = savedInstanceState?.takeIf { it.containsKey(STATE_MOSQUE_UPGRADE_INTRO) }
            ?.getBoolean(STATE_MOSQUE_UPGRADE_INTRO)
            ?: claimMosqueUpgradeIntro(intent)
        LauncherShortcuts.refresh(this)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        firstRunTimetable = FirstRunTimetableSession.open(
            this,
            taskId = taskId,
            freshOrdinaryLaunch = isPlainLauncherIntent(intent) &&
                PrefsManager.isFirstLaunch(this) && PrefsManager.isFreshOnboarding(this),
            savedInstanceState = savedInstanceState,
        )

        setContent {
            // The opening's trace: when the screen's first composition starts (remembered once).
            remember { com.tunisianprayertimes.ui.QuranOpenTrace.mark("first composition") }
            val tabRequest = tabRequests.current
            AndroidAppTheme {
                // Abroad, a cold process's first days run the validity guard's year scan (6.5, about a second): it runs
                // off the main thread while the screen waits, instead of freezing the first frame. Once only: a later
                // change of place computes the new place's days before storing it.
                var timesReady by remember { mutableStateOf(PrayerTimesRepository.isWarm(this)) }
                if (!timesReady) {
                    LaunchedEffect(Unit) {
                        com.tunisianprayertimes.ui.QuranOpenTrace.mark("prayer days: computing the first")
                        withContext(Dispatchers.Default) {
                            // First the computation started in onCreate; then warm() finds its days, or computes them
                            // again if it failed.
                            firstPrayerDays?.join()
                            runCatching { PrayerTimesRepository.warm(applicationContext) }
                                .onFailure { Log.w("MainActivity", "Could not compute the first prayer days", it) }
                        }
                        com.tunisianprayertimes.ui.QuranOpenTrace.mark("prayer days: ready")
                        timesReady = true
                    }
                    Box(Modifier.fillMaxSize().background(AppBackground), contentAlignment = Alignment.Center) {
                        val city = PrefsManager.getPlaceNameSnapshot(this@MainActivity)
                        Text(if (city.isNullOrBlank()) stringResource(R.string.first_run_preparing)
                            else stringResource(R.string.first_run_preparing_city, city))
                    }
                } else {
                    MainScreen(
                        activity = this,
                        requestedDestination = tabRequest.destination,
                        requestedDestinationSequence = tabRequest.sequence,
                        requestedDhikrReminderId = tabRequest.dhikrReminderId,
                        requestedDhikrOccurrenceId = tabRequest.dhikrOccurrenceId,
                        requestedQuranAction = tabRequest.quranAction,
                        requestedPrayersAction = tabRequest.prayersAction,
                        requestedWorshipAction = tabRequest.worshipAction,
                    )
                }
                if (showMosqueUpgradeIntro) {
                    MosqueUpgradeIntroduction(
                        onSetup = {
                            showMosqueUpgradeIntro = false
                            startActivity(MosqueSettingsActivity.enableIntent(this, AutomaticSilenceMode.TIME_AND_MOSQUE))
                        },
                        onContinue = { showMosqueUpgradeIntro = false },
                    )
                }
            }
        }
        com.tunisianprayertimes.ui.QuranOpenTrace.mark("activity created")
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasExtra(MainTabNavigation.EXTRA_DESTINATION)) {
            firstRunTimetable?.detach()
            firstRunTimetable = null
            showMosqueUpgradeIntro = false
        } else if (!showMosqueUpgradeIntro) {
            showMosqueUpgradeIntro = claimMosqueUpgradeIntro(intent)
        }
        setIntent(intent)
        tabRequests.onNewIntent(intent)
        if (tabRequests.current.destination == MainTabNavigation.DESTINATION_QURAN) {
            com.tunisianprayertimes.ui.QuranOpenTrace.request("new intent")
            com.tunisianprayertimes.ui.QuranOpening.prefetch(this)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        tabRequests.onSaveInstanceState(outState)
        firstRunTimetable?.save(outState)
        outState.putBoolean(STATE_MOSQUE_UPGRADE_INTRO, showMosqueUpgradeIntro)
        outState.putBoolean(STATE_QURAN_TAB_SHOWN, com.tunisianprayertimes.ui.QuranOpening.tabShown)
    }

    private fun claimMosqueUpgradeIntro(intent: Intent?): Boolean =
        isPlainLauncherIntent(intent) && PrefsManager.claimMosqueUpgradeIntroduction(this)

    override fun onDestroy() {
        firstRunTimetable?.detach()
        super.onDestroy()
    }

    override fun onStart() {
        super.onStart()
        val connectivity = getSystemService(ConnectivityManager::class.java) ?: return
        dateNetworkRegistered = runCatching { connectivity.registerDefaultNetworkCallback(dateNetwork) }
            .onFailure { Log.w("OfficialDateRefresh", "Could not observe network changes", it) }
            .isSuccess
    }

    override fun onStop() {
        if (dateNetworkRegistered) {
            runCatching { getSystemService(ConnectivityManager::class.java)?.unregisterNetworkCallback(dateNetwork) }
            dateNetworkRegistered = false
        }
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        OfficialDateRefreshWorker.request(this)
        LauncherShortcuts.refresh(this)
        if (WakeAlarmQueueHolder.queue.current != null) {
            startActivity(
                Intent(this, WakeAlertActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            )
        }
    }

    private companion object {
        const val STATE_MOSQUE_UPGRADE_INTRO = "com.tunisianprayertimes.state.MOSQUE_UPGRADE_INTRO"
        /** The Quran tab was in front when the activity's state was saved: a re-creation reads its page ahead at once. */
        const val STATE_QURAN_TAB_SHOWN = "com.tunisianprayertimes.state.QURAN_TAB_SHOWN"
    }
}
