package io.github.watsonagenda.moonbell.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.watsonagenda.moonbell.MoonbellApp
import io.github.watsonagenda.moonbell.data.AuditLog
import io.github.watsonagenda.moonbell.data.Diagnostics
import io.github.watsonagenda.moonbell.data.UsageMonitor
import io.github.watsonagenda.moonbell.domain.LateNightPullBack
import io.github.watsonagenda.moonbell.notify.MoonbellNotifications
import java.time.ZonedDateTime
import kotlinx.coroutines.launch

/**
 * The late-night quiet pull-back: at lights-out +90 and +180 minutes, if a
 * watched app is still in the foreground, post one quiet notification with
 * two exit actions. Fires AFTER the bedtime confirmation — that is the whole
 * point: "I'm in bed" is a checkpoint, not the end of the night.
 */
class LateNightPullBackReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != ACTION_CHECK_90 && action != ACTION_CHECK_180) return
        val app = context.applicationContext as? MoonbellApp ?: return
        // A delayed delivery (doze, reboot, force-stop recovery) must not nag
        // in the morning: keep the check only near when it was meant to run.
        val scheduledAt = intent.getLongExtra(EXTRA_SCHEDULED_AT_MS, 0L)
        if (scheduledAt <= 0L || System.currentTimeMillis() > scheduledAt + STALE_MINUTES * 60_000L) {
            return
        }
        val pending = goAsync()
        app.appScope.launch {
            try {
                val repo = app.container.settingsRepository
                val settings = runCatching { repo.settingsSnapshot() }.getOrNull() ?: return@launch
                val nightOf = intent.nightOf() ?: return@launch
                val is90 = action == ACTION_CHECK_90
                val alreadyFired = if (is90) {
                    settings.lateNight90DoneNight == nightOf.toEpochDay()
                } else {
                    settings.lateNight180DoneNight == nightOf.toEpochDay()
                }

                val foreground = UsageMonitor.foregroundPackage(context)
                // The check itself is part of the record even when it decides
                // not to nag: "the alarm arrived, no notification was needed"
                // is a different outcome from "the alarm never came".
                AuditLog.record(
                    context,
                    AuditLog.EVENT_LATE_NIGHT_CHECK,
                    if (is90) "90" else "180",
                    nightOf.toEpochDay(),
                )
                val decision = LateNightPullBack.Input(
                    lateNightEnabled = settings.lateNightPullBackEnabled,
                    usageEnabled = settings.usageNudgesEnabled,
                    usageAuthorized = UsageMonitor.hasUsageAccess(context),
                    hasWatchedApps = settings.watchedPackages.isNotEmpty(),
                    alreadyFiredTonight = alreadyFired,
                    foregroundPackage = foreground,
                    watchedPackages = settings.watchedPackages,
                    isInteractive = UsageMonitor.isScreenUnlocked(context),
                )
                val fire = LateNightPullBack.shouldFire(decision)
                Diagnostics.log(
                    context,
                    "LateNight",
                    "check90=$is90 night=$nightOf fire=$fire fg=$foreground",
                )
                if (!fire) return@launch

                // Only a posted notification burns the night's one checkpoint:
                // a failed post (permissions, channel) keeps the slot alive.
                val posted = MoonbellNotifications.showLateNightPullBack(context)
                if (posted) {
                    AuditLog.record(
                        context,
                        AuditLog.EVENT_LATE_NIGHT_FIRED,
                        if (is90) "90" else "180",
                        nightOf.toEpochDay(),
                    )
                    if (is90) {
                        repo.markLateNight90Done(nightOf)
                    } else {
                        repo.markLateNight180Done(nightOf)
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }

    private fun Intent.nightOf(): java.time.LocalDate? {
        if (!hasExtra(EXTRA_NIGHT_EPOCH_DAY)) return null
        return java.time.LocalDate.ofEpochDay(getLongExtra(EXTRA_NIGHT_EPOCH_DAY, 0L))
    }

    companion object {
        const val ACTION_CHECK_90 = "io.github.watsonagenda.moonbell.action.LATE_NIGHT_90"
        const val ACTION_CHECK_180 = "io.github.watsonagenda.moonbell.action.LATE_NIGHT_180"
        const val EXTRA_NIGHT_EPOCH_DAY = "night_epoch_day"
        const val EXTRA_SCHEDULED_AT_MS = "scheduled_at_ms"

        /** Late checks delivered more than this long after their slot are dropped. */
        const val STALE_MINUTES = 60L
    }
}
