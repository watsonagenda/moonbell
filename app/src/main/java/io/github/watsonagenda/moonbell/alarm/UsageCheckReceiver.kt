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
 * once that app has taken 45 minutes tonight, the high-priority pull-back.
 */
class UsageCheckReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_USAGE_CHECK) return
        val app = context.applicationContext as? MoonbellApp ?: return
        val pending = goAsync()
        app.appScope.launch {
            // Fall back to defaults if the store read fails: the next check
            // must still be scheduled even on a bad read, or the one-shot
            // alarm chain would stop for good.
            val settings = runCatching { app.container.settingsRepository.settingsSnapshot() }
                .getOrDefault(MoonbellSettings())
            try {
                val now = ZonedDateTime.now()
                val inWindow = UsageSchedule.isInWindow(now, settings.bedtime, settings.usageStart)
                var foreground: String? = null
                var nudged = false
                var pullBack = false
                if (shouldNudge(context, settings, now)) {
                    foreground = UsageMonitor.foregroundPackage(
                        context,
                        settings.usageIntervalMinutes.toLong() + 5,
                    )
                    if (foreground != null && foreground in settings.watchedPackages) {
                        val usageTodayMs = UsageMonitor.todayUsageByPackage(context)[foreground] ?: 0L
                        // Count from the start of the evening window, not from
                        // midnight: with a 00:30 bedtime the window starts the
                        // evening before, and a "today" total would reset at
                        // 00:00 and hide the 45 minutes already spent.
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
                        val usageMs = maxOf(usageTodayMs, windowUsageMs)
                        val minutes = (usageMs / 60_000L).toInt()
                        val usageText = AppLanguage.wrap(context)
                            .getString(R.string.usage_minutes_short, minutes)
                        val nightOf = SleepPlanEngine.currentNight(now, settings.bedtime)
                        val weekStart = UsageLedger.weekStart(now.toLocalDate())
                        val borrowAvailable = UsageLedger.canBorrow(settings, nightOf, weekStart)
                        pullBack = PullBackGate.due(
                            usageMs,
                            settings.pullBackShownNightEpochDay,
                            nightOf,
                            settings.usagePullBackEnabled,
                        )
                        val appLabel = UsageMonitor.appLabel(context, foreground)
                        val posted = if (pullBack) {
                            MoonbellNotifications.showPullBack(context, appLabel, usageText)
                        } else {
                            MoonbellNotifications.showUsageNudge(
                                context,
                                settings,
                                appLabel,
                                usageText,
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
                runCatching { app.container.reminderScheduler.scheduleNextUsageCheck(settings) }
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
