package io.github.watsonagenda.moonbell.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.watsonagenda.moonbell.MoonbellApp
import io.github.watsonagenda.moonbell.R
import io.github.watsonagenda.moonbell.data.AppLanguage
import io.github.watsonagenda.moonbell.data.Diagnostics
import io.github.watsonagenda.moonbell.data.MoonbellSettings
import io.github.watsonagenda.moonbell.data.UsageMonitor
import io.github.watsonagenda.moonbell.domain.PullBackGate
import io.github.watsonagenda.moonbell.domain.SleepPlanEngine
import io.github.watsonagenda.moonbell.domain.UsageLedger
import io.github.watsonagenda.moonbell.domain.UsageSchedule
import io.github.watsonagenda.moonbell.notify.MoonbellNotifications
import java.time.ZonedDateTime
import kotlinx.coroutines.launch

/**
 * Fires every N minutes inside the evening usage window. If a watched app is
 * in front, posts the "wrap it up" check-in with one-tap state replies — or,
 * once that app has taken 45 minutes in this evening's window, the
 * high-priority pull-back.
 */
class UsageCheckReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_USAGE_CHECK) return
        val app = context.applicationContext as? MoonbellApp ?: return
        val pending = goAsync()
        app.appScope.launch {
            val settings = runCatching {
                app.container.settingsRepository.settingsSnapshot()
            }.getOrNull()
            try {
                if (settings == null) {
                    // Without settings scheduleNextUsageCheck() would cancel
                    // the chain outright, so arm a plain retry instead of
                    // losing the rest of tonight's checks.
                    Diagnostics.log(context, "Usage", "settings read failed; retry in 30 min")
                    runCatching { app.container.reminderScheduler.scheduleUsageCheckFallback() }
                    return@launch
                }
                val now = ZonedDateTime.now()
                val inWindow = UsageSchedule.isInWindow(now, settings.bedtime, settings.usageStart)
                var foreground: String? = null
                var nudged = false
                var pullBack = false
                if (shouldNudge(context, settings, now)) {
                    foreground = UsageMonitor.foregroundPackage(context)
                    if (foreground != null && foreground in settings.watchedPackages) {
                        // The pull-back gate counts this evening's window, not
                        // the calendar day: with a 00:30 bedtime the window
                        // starts the evening before, and a since-midnight
                        // total would also let afternoon usage trigger it.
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
                            val tonightText = strings.getString(
                                R.string.usage_minutes_short,
                                (windowUsageMs / 60_000L).toInt(),
                            )
                            MoonbellNotifications.showPullBack(context, appLabel, tonightText)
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
                        // actually reached the shade; a blocked post must not
                        // cost tonight's chance.
                        if (pullBack && posted) {
                            runCatching {
                                app.container.settingsRepository.markPullBackShown(nightOf)
                            }
                        }
                        nudged = true
                    }
                }
                Diagnostics.log(
                    context,
                    "Usage",
                    "check inWindow=$inWindow fg=$foreground nudged=$nudged pullBack=$pullBack " +
                        "snoozeUntil=${settings.usageSnoozeUntilEpochMs}",
                )
            } finally {
                if (settings != null) {
                    runCatching { app.container.reminderScheduler.scheduleNextUsageCheck(settings) }
                }
                pending.finish()
            }
        }
    }

    private fun shouldNudge(
        context: Context,
        settings: MoonbellSettings,
        now: ZonedDateTime,
    ): Boolean {
        if (!settings.usageNudgesEnabled || settings.watchedPackages.isEmpty()) return false
        if (System.currentTimeMillis() < settings.usageSnoozeUntilEpochMs) return false
        if (!UsageMonitor.hasUsageAccess(context)) return false
        if (!UsageMonitor.isScreenUnlocked(context)) return false
        return UsageSchedule.isInWindow(now, settings.bedtime, settings.usageStart)
    }

    companion object {
        const val ACTION_USAGE_CHECK = "io.github.watsonagenda.moonbell.action.USAGE_CHECK"
    }
}
