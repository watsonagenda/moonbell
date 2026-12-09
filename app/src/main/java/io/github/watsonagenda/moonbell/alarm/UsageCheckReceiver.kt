package io.github.watsonagenda.moonbell.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.watsonagenda.moonbell.MoonbellApp
import io.github.watsonagenda.moonbell.R
import io.github.watsonagenda.moonbell.data.AppLanguage
import io.github.watsonagenda.moonbell.data.Diagnostics
import io.github.watsonagenda.moonbell.data.MoonbellSettings
import io.github.watsonagenda.moonbell.data.ScreenComfort
import io.github.watsonagenda.moonbell.data.UsageMonitor
import io.github.watsonagenda.moonbell.domain.PullBackGate
import io.github.watsonagenda.moonbell.domain.SleepPlanEngine
import io.github.watsonagenda.moonbell.domain.UsageLedger
import io.github.watsonagenda.moonbell.domain.UsageSchedule
import io.github.watsonagenda.moonbell.domain.WarmScreenGate
import io.github.watsonagenda.moonbell.notify.MoonbellNotifications
import io.github.watsonagenda.moonbell.ui.MoonbellFormat
import java.time.ZonedDateTime
import kotlinx.coroutines.launch

/**
 * Fires every N minutes inside the evening usage window. If a watched app is
 * in front, posts the "wrap it up" check-in with one-tap state replies — or,
 * once that app has taken 45 minutes in this evening's window, the
 * high-priority pull-back. The v2.10 [ACTION_PROMISE_CHECK] is the one-shot
 * follow-up that comes back when a 15-minute snooze runs out.
 */
class UsageCheckReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_USAGE_CHECK -> handleCheck(context, promise = false)
            ACTION_PROMISE_CHECK -> handleCheck(context, promise = true)
            else -> return
        }
    }

    private fun handleCheck(context: Context, promise: Boolean) {
        val app = context.applicationContext as? MoonbellApp ?: return
        val pending = goAsync()
        app.appScope.launch {
            val settings = runCatching {
                app.container.settingsRepository.settingsSnapshot()
            }.getOrNull()
            try {
                if (settings == null) {
                    if (!promise) {
                        // Without settings scheduleNextUsageCheck() would
                        // cancel the chain outright, so arm a plain retry
                        // instead of losing the rest of tonight's checks.
                        Diagnostics.log(
                            context,
                            "Usage",
                            "settings read failed; retry in 30 min",
                        )
                        runCatching {
                            app.container.reminderScheduler.scheduleUsageCheckFallback()
                        }
                    }
                    return@launch
                }
                val now = ZonedDateTime.now()
                if (promise) {
                    handlePromise(context, app, settings, now)
                } else {
                    handleRegularCheck(context, app, settings, now)
                }
            } finally {
                // The promise path already re-anchored the regular chain when
                // the snooze was pressed; only the regular check reschedules.
                if (settings != null && !promise) {
                    runCatching {
                        app.container.reminderScheduler.scheduleNextUsageCheck(settings)
                    }
                }
                if (settings != null) {
                    // Throttled: the plan itself has not moved, but the
                    // countdown on the watch and widget should not run hours
                    // behind on days the app is never opened.
                    runCatching { app.refreshSurfaces(settings, force = false) }
                }
                pending.finish()
            }
        }
    }

    private suspend fun handleRegularCheck(
        context: Context,
        app: MoonbellApp,
        settings: MoonbellSettings,
        now: ZonedDateTime,
    ) {
        val inWindow = UsageSchedule.isInWindow(now, settings.bedtime, settings.usageStart)
        var foreground: String? = null
        var nudged = false
        var pullBack = false
        var warm = false
        if (canCheck(context, settings, now)) {
            foreground = UsageMonitor.foregroundPackage(context)
            val usageActive = settings.usageNudgesEnabled &&
                settings.watchedPackages.isNotEmpty() &&
                UsageMonitor.hasUsageAccess(context)
            if (usageActive && foreground != null && foreground in settings.watchedPackages) {
                // The pull-back gate counts this evening's window, not the
                // calendar day: with a 00:30 bedtime the window starts the
                // evening before, and a since-midnight total would also let
                // afternoon usage trigger it.
                val window = UsageSchedule.windowsAround(
                    now,
                    settings.bedtime,
                    settings.usageStart,
                ).firstOrNull { !now.isBefore(it.start) && now.isBefore(it.end) }
                val windowUsageMs = window?.let {
                    UsageMonitor.usageBetween(
                        context,
                        it.start.toInstant().toEpochMilli(),
                    )[foreground]
                } ?: 0L
                val todayUsageMs =
                    UsageMonitor.todayUsageByPackage(context)[foreground] ?: 0L
                val strings = AppLanguage.wrap(context)
                val nightOf = SleepPlanEngine.currentNight(now, settings.bedtime)
                val weekStart = UsageLedger.weekStart(now.toLocalDate())
                val borrowAvailable = UsageLedger.canBorrow(settings, nightOf, weekStart)
                pullBack = PullBackGate.due(
                    windowUsageMs,
                    settings.pullBackShownNightEpochDay,
                    nightOf,
                    settings.usagePullBackEnabled,
                )
                val appLabel = UsageMonitor.appLabel(context, foreground)
                val posted = if (pullBack) {
                    val tonightText = MoonbellFormat.minutesText(
                        strings,
                        windowUsageMs / 60_000L,
                    )
                    MoonbellNotifications.showPullBack(context, appLabel, tonightText, foreground)
                } else {
                    val todayText = strings.getString(
                        R.string.usage_minutes_short,
                        (todayUsageMs / 60_000L).toInt(),
                    )
                    MoonbellNotifications.showUsageNudge(
                        context,
                        settings,
                        appLabel,
                        todayText,
                        borrowAvailable,
                    )
                }
                // Only burn the "once per night" slot if the pull-back
                // actually reached the shade; a blocked post must not cost
                // tonight's chance.
                if (pullBack && posted) {
                    runCatching {
                        app.container.settingsRepository.markPullBackShown(nightOf)
                    }
                    runCatching {
                        app.container.settingsRepository.recordUsageMarker(
                            "pullback",
                            appLabel,
                        )
                    }
                }
                nudged = true
            }
            warm = maybeWarmScreen(context, app, settings, now, foreground)
        }
        Diagnostics.log(
            context,
            "Usage",
            "check inWindow=$inWindow fg=$foreground nudged=$nudged pullBack=$pullBack " +
                "warm=$warm snoozeUntil=${settings.usageSnoozeUntilEpochMs}",
        )
    }

    /**
     * v2.11: once a night inside the evening window, quietly suggest turning on
     * the system night display when it is off (or unreadable on this ROM) —
     * independent of the watch list and of usage access.
     */
    private suspend fun maybeWarmScreen(
        context: Context,
        app: MoonbellApp,
        settings: MoonbellSettings,
        now: ZonedDateTime,
        foreground: String?,
    ): Boolean {
        if (!settings.warmScreenReminderEnabled) return false
        // The reminder targets the phone in hand; while Moonbell itself is in
        // front the user is already inside the app that has the setting. The
        // lifecycle flag covers devices without usage access, where the
        // foreground package cannot be read.
        if (foreground == context.packageName || app.isInForeground) return false
        val nightOf = SleepPlanEngine.currentNight(now, settings.bedtime)
        val state = ScreenComfort.state(context)
        val due = WarmScreenGate.due(
            settings.warmScreenReminderEnabled,
            settings.warmScreenShownNightEpochDay,
            nightOf,
            state,
        )
        if (!due) return false
        // The once-per-night slot burns only when the post reached the shade.
        val posted = MoonbellNotifications.showWarmScreen(context)
        if (posted) {
            runCatching {
                app.container.settingsRepository.markWarmScreenShown(nightOf)
            }
        }
        Diagnostics.log(context, "Usage", "warm-screen state=$state posted=$posted")
        return posted
    }

    private suspend fun handlePromise(
        context: Context,
        app: MoonbellApp,
        settings: MoonbellSettings,
        now: ZonedDateTime,
    ) {
        if (!settings.usagePullBackEnabled) return
        if (!shouldNudge(context, settings, now)) return
        val foreground = UsageMonitor.foregroundPackage(context) ?: return
        if (foreground !in settings.watchedPackages) return
        // The promise belongs to the app the user asked 15 more minutes for;
        // if they moved to a different app, the promise is fulfilled.
        val expected = settings.pullBackSnoozePackage
        if (expected.isBlank() || foreground != expected) return
        val window = UsageSchedule.windowsAround(now, settings.bedtime, settings.usageStart)
            .firstOrNull { !now.isBefore(it.start) && now.isBefore(it.end) } ?: return
        val usageMs = UsageMonitor.usageBetween(
            context,
            window.start.toInstant().toEpochMilli(),
        )[foreground] ?: 0L
        val appLabel = UsageMonitor.appLabel(context, foreground)
        val usageText = MoonbellFormat.minutesText(
            AppLanguage.wrap(context),
            usageMs / 60_000L,
        )
        val posted = MoonbellNotifications.showPromisePullBack(context, appLabel, usageText)
        if (posted) {
            runCatching {
                app.container.settingsRepository.recordUsageMarker("promise", appLabel)
            }
        }
        Diagnostics.log(
            context,
            "Usage",
            "promise fg=$foreground posted=$posted usageMs=$usageMs",
        )
    }

    /** Gates shared by every evening check: not snoozed, unlocked, in window. */
    private fun canCheck(
        context: Context,
        settings: MoonbellSettings,
        now: ZonedDateTime,
    ): Boolean {
        if (System.currentTimeMillis() < settings.usageSnoozeUntilEpochMs) return false
        if (!UsageMonitor.isScreenUnlocked(context)) return false
        return UsageSchedule.isInWindow(now, settings.bedtime, settings.usageStart)
    }

    /** The usage-nudge gate: [canCheck] plus the master switch, watch list and usage access. */
    private fun shouldNudge(
        context: Context,
        settings: MoonbellSettings,
        now: ZonedDateTime,
    ): Boolean = settings.usageNudgesEnabled &&
        canCheck(context, settings, now) &&
        settings.watchedPackages.isNotEmpty() &&
        UsageMonitor.hasUsageAccess(context)

    companion object {
        const val ACTION_USAGE_CHECK = "io.github.watsonagenda.moonbell.action.USAGE_CHECK"
        const val ACTION_PROMISE_CHECK = "io.github.watsonagenda.moonbell.action.USAGE_PROMISE_CHECK"
    }
}
