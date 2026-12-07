package com.tunisianprayertimes.mosque

import android.app.AutomaticZenRule
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Build
import android.service.notification.Condition
import com.tunisianprayertimes.AndroidAutoConnection
import com.tunisianprayertimes.PrefsManager
import com.tunisianprayertimes.R
import com.tunisianprayertimes.SilenceScheduler
import com.tunisianprayertimes.SilenceModeController
import com.tunisianprayertimes.SilenceDiagnostics
import com.tunisianprayertimes.mosque.presence.AutomaticSilenceMode
import com.tunisianprayertimes.wake.WakeAlarmScheduler
import java.util.UUID

enum class SilenceOwner(val title: Int) {
    PRAYER(R.string.mosque_rule_prayer), MOSQUE(R.string.mosque_rule_combined),
    MANUAL(R.string.mosque_rule_manual), WAKE(R.string.mosque_rule_wake),
}

/**
 * The opt-in adapter owns four explicit contributions, never the aggregate DND/ringer baseline.
 * All production presence and rule effects share this lock. No scheduler/controller mutator is called
 * while it is held: those callers may already hold their legacy scheduling lock.
 */
object SilenceCoordinator {
    internal val serial = Any()

    private fun prefs(context: Context) = context.getSharedPreferences("silence_ownership", Context.MODE_PRIVATE)
    private fun notifications(context: Context) = context.getSystemService(NotificationManager::class.java)
    private fun component(context: Context) = ComponentName(context, MosqueSettingsActivity::class.java)
    private fun key(owner: SilenceOwner, suffix: String) = "${owner.name}:$suffix"

    /** Explicit setup only. Background callbacks never create, enable or replace a rule. */
    fun enrollOrRepair(context: Context): Boolean = synchronized(serial) {
        if (Build.VERSION.SDK_INT < 29) return@synchronized false
        val nm = notifications(context)
        if (!nm.isNotificationPolicyAccessGranted) return@synchronized false
        if (MosqueSilenceSettings.usesOwnedRules(context) && SilenceOwner.entries.any { requested(context, it) }) return@synchronized false
        if (!MosqueSilenceSettings.usesOwnedRules(context)) {
            // No implicit/global baseline is replayed into the new owner system. Finish an old test
            // contribution in Settings first, while the existing path can still restore its own state.
            if (PrefsManager.isAutoSilenceActive(context) || PrefsManager.isManualSilenceActive(context) ||
                WakeAlarmScheduler.isSilenceUntilAlarmActive(context) ||
                nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL) return@synchronized false
        }
        try {
            val state = prefs(context)
            for (owner in SilenceOwner.entries) {
                var uri = state.getString(key(owner, "uri"), null)?.let(Uri::parse)
                if (uri == null) {
                    uri = Uri.parse("condition://${context.packageName}/silence/${owner.name}/${UUID.randomUUID()}")
                    check(state.edit().putString(key(owner, "uri"), uri.toString()).commit())
                }
                val known = state.getString(key(owner, "id"), null)
                val current = known?.let { nm.getAutomaticZenRule(it) }
                var id = known
                if (current == null || current.conditionId != uri || current.configurationActivity != component(context)) {
                    // Recover an interrupted add from the pre-journaled exact URI; never enumerate/remove
                    // someone else's rule or adopt a package rule based on its display name.
                    id = nm.automaticZenRules.entries.firstOrNull {
                        it.value.conditionId == uri && it.value.configurationActivity == component(context)
                    }?.key
                    if (id == null) {
                        val rule = if (Build.VERSION.SDK_INT >= 35) {
                            AutomaticZenRule.Builder(context.getString(owner.title), uri)
                                .setConfigurationActivity(component(context))
                                .setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_NONE)
                                .setManualInvocationAllowed(false).setEnabled(true).build()
                        } else AutomaticZenRule(context.getString(owner.title), null, component(context), uri,
                            null, NotificationManager.INTERRUPTION_FILTER_NONE, true)
                        id = nm.addAutomaticZenRule(rule)
                    }
                    check(state.edit().putString(key(owner, "id"), id).commit())
                }
                // Repair is an explicit user action, but does not turn a disabled system rule on.
                val actual = nm.getAutomaticZenRule(requireNotNull(id)) ?: error("RULE_MISSING")
                check(actual.isEnabled && actual.interruptionFilter == NotificationManager.INTERRUPTION_FILTER_NONE)
                state.edit().putBoolean(key(owner, "desired"), false).putBoolean(key(owner, "blocked"), false).commit()
                nm.setAutomaticZenRuleState(id, Condition(uri, context.getString(owner.title), Condition.STATE_FALSE))
            }
            check(MosqueSilenceSettings.enroll(context))
            true
        } catch (_: Exception) { false }
    }

    fun ruleReady(context: Context, owner: SilenceOwner): Boolean = synchronized(serial) {
        if (Build.VERSION.SDK_INT < 29 || !notifications(context).isNotificationPolicyAccessGranted) return@synchronized false
        runCatching {
            val state = prefs(context)
            val id = state.getString(key(owner, "id"), null) ?: return@runCatching false
            val rule = notifications(context).getAutomaticZenRule(id) ?: return@runCatching false
            rule.isEnabled && rule.conditionId?.toString() == state.getString(key(owner, "uri"), null) &&
                rule.configurationActivity == component(context) && rule.interruptionFilter == NotificationManager.INTERRUPTION_FILTER_NONE
        }.getOrDefault(false)
    }

    /** Only link to the exact rule we installed. A disabled rule is the user's Android setting. */
    internal fun disabledOwnedRuleId(context: Context, owner: SilenceOwner): String? = synchronized(serial) {
        if (Build.VERSION.SDK_INT < 29 || !notifications(context).isNotificationPolicyAccessGranted) return@synchronized null
        val settings = prefs(context)
        val id = settings.getString(key(owner, "id"), null) ?: return@synchronized null
        val rule = runCatching { notifications(context).getAutomaticZenRule(id) }.getOrNull() ?: return@synchronized null
        id.takeIf { !rule.isEnabled && rule.configurationActivity == component(context) &&
            rule.conditionId?.toString() == settings.getString(key(owner, "uri"), null) }
    }

    fun requested(context: Context, owner: SilenceOwner): Boolean = synchronized(serial) {
        prefs(context).getBoolean(key(owner, "desired"), false) &&
            !prefs(context).getBoolean(key(owner, "blocked"), false) && ruleReady(context, owner)
    }

    /** Prepare the single Android write needed if revocation is about to kill this process. */
    internal fun prepareMosqueWithdrawal(context: Context): (() -> Unit)? {
        val state = prefs(context)
        val id = state.getString(key(SilenceOwner.MOSQUE, "id"), null) ?: return null
        val uri = state.getString(key(SilenceOwner.MOSQUE, "uri"), null) ?: return null
        val inactive = Condition(Uri.parse(uri), context.getString(SilenceOwner.MOSQUE.title), Condition.STATE_FALSE)
        val manager = notifications(context)
        return { manager.setAutomaticZenRuleState(id, inactive) }
    }

    internal fun mosqueRuleStillActive(context: Context): Boolean {
        if (!requested(context, SilenceOwner.MOSQUE)) return false
        if (Build.VERSION.SDK_INT < 35) return true
        val id = prefs(context).getString(key(SilenceOwner.MOSQUE, "id"), null) ?: return false
        return runCatching { notifications(context).getAutomaticZenRuleState(id) == Condition.STATE_TRUE }
            .getOrDefault(false)
    }

    internal fun canRequest(context: Context, owner: SilenceOwner): Boolean = synchronized(serial) {
        !prefs(context).getBoolean(key(owner, "blocked"), false) && ruleReady(context, owner)
    }
    fun autoActive(context: Context) = synchronized(serial) {
        requested(context, SilenceOwner.PRAYER) || requested(context, SilenceOwner.MOSQUE)
    }
    fun anyActive(context: Context) = synchronized(serial) { SilenceOwner.entries.any { requested(context, it) } }
    fun releasePending(context: Context) = synchronized(serial) {
        SilenceOwner.entries.any { prefs(context).getBoolean(key(it, "release_pending"), false) }
    }

    /** Journal first. FALSE is retryable after a failed Binder call. Unchanged TRUE never resets snooze. */
    internal fun set(context: Context, owner: SilenceOwner, desired: Boolean, pauseReason: AutomaticSilencePause? = null): Boolean = synchronized(serial) {
        fun diagnostic(event: String, vararg fields: Pair<String, Any?>) =
            SilenceDiagnostics.record(context, event, "owner" to owner, "desired" to desired, *fields)
        if (owner == SilenceOwner.MOSQUE && !desired) MosqueVisitCheckpoint.clear(context)
        if (Build.VERSION.SDK_INT < 29 || !MosqueSilenceSettings.usesOwnedRules(context)) {
            if (desired) diagnostic("dnd_rule_rejected", "reason" to "owned_rules_unavailable")
            return@synchronized false
        }
        // Keep observation and expiry running, but do not silence an escalating awake check.
        if (desired && (owner == SilenceOwner.PRAYER || owner == SilenceOwner.MOSQUE) &&
            SilenceModeController.isAutoSilencePausedForAwakeCheck) {
            if (owner == SilenceOwner.MOSQUE) MosqueMetrics.flag(context, "pause_awake_check")
            diagnostic("dnd_rule_paused", "reason" to AutomaticSilencePause.AWAKE_CHECK)
            observeSilenceSound(context) { rulePaused(context, owner, AutomaticSilencePause.AWAKE_CHECK) }
            return@synchronized true
        }
        val state = prefs(context)
        val old = state.getBoolean(key(owner, "desired"), false)
        // Keep the presence observation alive so it can revalidate after projection ends.
        if (desired && !old && (owner == SilenceOwner.PRAYER || owner == SilenceOwner.MOSQUE) &&
            AndroidAutoConnection.isProjected(context)) {
            if (owner == SilenceOwner.MOSQUE) MosqueMetrics.flag(context, "pause_android_auto")
            diagnostic("dnd_rule_paused", "reason" to AutomaticSilencePause.ANDROID_AUTO)
            observeSilenceSound(context) { rulePaused(context, owner, AutomaticSilencePause.ANDROID_AUTO) }
            return@synchronized true
        }
        observeSilenceSound(context) { if (pauseReason == null) clearRulePause(owner) }
        if (desired && (state.getBoolean(key(owner, "blocked"), false) || !ruleReady(context, owner))) {
            diagnostic("dnd_rule_rejected", "reason" to "blocked_or_not_ready")
            return@synchronized false
        }
        if (desired && old) {
            if (owner == SilenceOwner.MOSQUE && !MosqueSilenceMonitor.canActivateLocked(context, alreadyRequested = true)) {
                diagnostic("dnd_rule_rejected", "reason" to "presence_recheck_failed")
                set(context, owner, false)
                return@synchronized false
            }
            return@synchronized true
        }
        // A failed release remains pending, independently of the logical request.
        val pending = state.getBoolean(key(owner, "release_pending"), false)
        if (!desired && !old && !pending) return@synchronized true
        diagnostic("dnd_rule_requested", "was_requested" to old, "cleanup_pending" to pending, "pause_reason" to pauseReason)
        check(state.edit().putBoolean(key(owner, "desired"), desired)
            .putBoolean(key(owner, "release_pending"), !desired).commit())
        try {
            val id = state.getString(key(owner, "id"), null)
            if (id == null) {
                diagnostic("dnd_rule_unavailable", "reason" to "missing_ownership")
                return@synchronized !desired
            }
            val rule = notifications(context).getAutomaticZenRule(id)
            if (rule == null) {
                diagnostic("dnd_rule_unavailable", "reason" to "missing_android_rule")
                state.edit().putBoolean(key(owner, "release_pending"), false).commit()
                return@synchronized !desired
            }
            val uri = state.getString(key(owner, "uri"), null)?.let(Uri::parse)
            if (rule.conditionId != uri || rule.configurationActivity != component(context)) {
                diagnostic("dnd_rule_rejected", "reason" to "ownership_mismatch")
                return@synchronized false
            }
            // The journal already says TRUE here. A first platform request still requires a scheduled window.
            if (desired && owner == SilenceOwner.MOSQUE && !MosqueSilenceMonitor.canActivateLocked(context, alreadyRequested = false)) {
                diagnostic("dnd_rule_rejected", "reason" to "no_current_eligible_visit")
                state.edit().putBoolean(key(owner, "desired"), false).commit()
                return@synchronized false
            }
            SilenceDiagnostics.expectAudioChange()
            notifications(context).setAutomaticZenRuleState(id, Condition(requireNotNull(uri), context.getString(owner.title),
                if (desired) Condition.STATE_TRUE else Condition.STATE_FALSE))
            diagnostic("dnd_rule_write_returned")
            SilenceDiagnostics.audioState(context, "dnd_rule_write_returned")
            observeSilenceSound(context) {
                if (!desired && old && pauseReason != null) rulePaused(context, owner, pauseReason)
                ruleWritten(context, owner, desired)
            }
            state.edit().putBoolean(key(owner, "release_pending"), false).commit()
            if (owner == SilenceOwner.MOSQUE) MosqueMetrics.rule(context, desired, true, System.currentTimeMillis(), cleanup = pending)
            // A stopped silence-until-alarm must not come back merely because another pending alarm
            // resumes it. Other owners end their own episode naturally at FALSE.
            if (!desired && owner != SilenceOwner.WAKE) state.edit().putBoolean(key(owner, "blocked"), false).commit()
            true
        } catch (failure: Exception) {
            diagnostic("dnd_rule_write_failed", "error" to failure.javaClass.simpleName)
            // The Binder result may be unknown. Withdraw logical authority and retain cleanup
            // rather than reporting a confirmed app contribution that was never established.
            state.edit().putBoolean(key(owner, "desired"), false)
                .putBoolean(key(owner, "release_pending"), true).putBoolean(key(owner, "blocked"), true).commit()
            if (owner == SilenceOwner.MOSQUE) MosqueMetrics.rule(context, desired, false, System.currentTimeMillis())
            observeSilenceSound(context) { ruleWriteFailed(context, owner, desired, failure) }
            false
        }
    }

    fun enableTime(context: Context): Boolean = synchronized(serial) {
        if (MosqueSilenceSettings.mode(context) != AutomaticSilenceMode.TIME_ONLY || !PrefsManager.isEnabled(context)) return@synchronized false
        // Legacy TIME_ONLY never marks automatic ownership while manual silence owns the phone.
        // That distinction matters at manual expiry outside a window: it must not invent a bridge.
        if (requested(context, SilenceOwner.MANUAL)) return@synchronized true
        set(context, SilenceOwner.PRAYER, true)
    }
    fun releaseAuto(context: Context): Boolean = synchronized(serial) {
        val active = autoActive(context)
        MosqueSilenceMonitor.stopLocked(context, needsRearm = true)
        val prayer = set(context, SilenceOwner.PRAYER, false)
        val mosque = set(context, SilenceOwner.MOSQUE, false)
        active && prayer && mosque
    }
    internal fun releaseAutoRules(context: Context, pauseReason: AutomaticSilencePause): Boolean = synchronized(serial) {
        // Leave the bounded visit alive for revalidation when the interruption ends.
        val active = autoActive(context)
        val prayer = set(context, SilenceOwner.PRAYER, false, pauseReason)
        val mosque = set(context, SilenceOwner.MOSQUE, false, pauseReason)
        active && prayer && mosque
    }
    fun setManual(context: Context, enabled: Boolean): Boolean = synchronized(serial) {
        // Combined mode can retain live bounded presence under manual ownership. TIME_ONLY preserves
        // the old automatic-flag hand-off, including its manual-expiry/bridge behavior.
        val changed = set(context, SilenceOwner.MANUAL, enabled)
        if (changed && enabled && MosqueSilenceSettings.mode(context) == AutomaticSilenceMode.TIME_ONLY)
            set(context, SilenceOwner.PRAYER, false)
        changed
    }
    fun setWake(context: Context, enabled: Boolean) = synchronized(serial) { set(context, SilenceOwner.WAKE, enabled) }
    fun stopAutomaticForUser(context: Context): Boolean = synchronized(serial) {
        val prayer = SilenceScheduler.currentSilenceWindowPrayer(context)
        // Ending manual silence during early observation must not block the upcoming prayer.
        if (prayer == null && MosqueSilenceSettings.combined(context) && !autoActive(context)) {
            return@synchronized false
        }
        SilenceScheduler.dismissCurrentWindows(context, prayer)
        releaseAuto(context)
    }
    fun switchMode(context: Context, mode: AutomaticSilenceMode): Boolean = synchronized(serial) {
        if (mode == AutomaticSilenceMode.TIME_AND_MOSQUE && !MosqueSilenceSettings.usesOwnedRules(context)) return@synchronized false
        val changed = MosqueSilenceSettings.mode(context) != mode
        if (!changed && PrefsManager.isAutomaticSilenceRequested(context)) return@synchronized true
        if (changed) releaseAuto(context)
        // Selecting mosque detection again authorizes a fresh visit. Prayer skips and Android rule
        // overrides have their own records. Clear the observation barrier before publishing the new mode.
        if (mode == AutomaticSilenceMode.TIME_AND_MOSQUE && !AdaptiveMosqueMonitor.rearm(context)) return@synchronized false
        !changed || MosqueSilenceSettings.saveMode(context, mode, backgroundUseExplained = mode == AutomaticSilenceMode.TIME_AND_MOSQUE)
    }

    /** System-protected broadcast; IDs must be one of the exact pre-journaled app-owned rules. */
    fun onRuleStatus(context: Context, id: String, status: Int) = synchronized(serial) {
        val state = prefs(context)
        val owner = SilenceOwner.entries.firstOrNull { state.getString(key(it, "id"), null) == id } ?: return@synchronized
        val requested = state.getBoolean(key(owner, "desired"), false)
        SilenceDiagnostics.record(context, "dnd_rule_status", "owner" to owner, "status" to status, "requested" to requested)
        SilenceDiagnostics.audioState(context, "dnd_rule_status")
        if (owner == SilenceOwner.MOSQUE && status in 1..5) MosqueMetrics.flag(context, "android_status_$status")
        observeSilenceSound(context) { ruleStatus(context, owner, status) }
        // API 30 status values: enabled=1, disabled=2, removed=3; API 35 adds activated=4,
        // deactivated=5. Never turn a callback into an artificial FALSE/TRUE reset.
        if (status == 2 || status == 3 || status == 5 && requested) {
            state.edit().putBoolean(key(owner, "blocked"), true).commit()
            if (owner == SilenceOwner.MOSQUE) {
                if (requested && MosqueSilenceSettings.combined(context)) {
                    val ids = AdaptiveMosqueMonitor.periods(context).targets.map(MosquePrayerActions::key)
                    MosqueSilenceMonitor.recordDismissals(context, ids)
                }
                MosqueSilenceMonitor.stopLocked(context, needsRearm = true)
            }
        }
    }

    fun recover(context: Context) = synchronized(serial) {
        if (!MosqueSilenceSettings.usesOwnedRules(context)) return@synchronized
        for (owner in SilenceOwner.entries) if (prefs(context).getBoolean(key(owner, "release_pending"), false)) set(context, owner, false)
        // A surviving mosque rule can stay on briefly while an allowed trigger rechecks the visit.
        MosqueSilenceMonitor.recoverLocked(context)
    }
}
