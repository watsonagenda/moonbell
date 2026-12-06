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
import io.github.watsonagenda.moonbell.domain.UsageSchedule
import io.github.watsonagenda.moonbell.notify.MoonbellNotifications
import java.time.ZonedDateTime
import kotlinx.coroutines.launch

/**
 * Fires every N minutes inside the evening usage window. If a watched app is
 * in front, posts the "wrap it up" check-in with one-tap state replies.
 */
class UsageCheckReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_USAGE_CHECK) return
        val app = context.applicationContext as? MoonbellApp ?: return
        val pending = goAsync()
        app.appScope.launch {
            try {
                val settings = app.container.settingsRepository.settingsSnapshot()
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
                        val usageMs = UsageMonitor.todayUsageByPackage(context)[foreground] ?: 0L
                        val minutes = (usageMs / 60_000L).toInt()
                        val usageText = AppLanguage.wrap(context)
                            .getString(R.string.usage_minutes_short, minutes)
                        val nightOf = io.github.watsonagenda.moonbell.domain.SleepPlanEngine
                            .currentNight(now, settings.bedtime)
                        val weekStart = io.github.watsonagenda.moonbell.domain.UsageLedger
                            .weekStart(now.toLocalDate())
                        val borrowAvailable = io.github.watsonagenda.moonbell.domain.UsageLedger
                            .canBorrow(settings, nightOf, weekStart)
                        pullBack = io.github.watsonagenda.moonbell.domain.PullBackGate.due(
                            usageMs,
                            settings.pullBackShownNightEpochDay,
                            nightOf,
                            settings.usagePullBackEnabled,
                        )
                        MoonbellNotifications.showUsageNudge(
                            context,
                            settings,
                            UsageMonitor.appLabel(context, foreground),
                            usageText,
                            borrowAvailable,
                            pullBack = pullBack,
                        )
                        if (pullBack) {
                            app.container.settingsRepository.markPullBackShown(nightOf)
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
                app.container.reminderScheduler.scheduleNextUsageCheck(settings)
            } finally {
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
