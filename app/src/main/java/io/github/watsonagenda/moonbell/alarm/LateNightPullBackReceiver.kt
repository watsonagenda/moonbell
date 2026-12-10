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

                if (is90) {
                    repo.markLateNight90Done(nightOf)
                } else {
                    repo.markLateNight180Done(nightOf)
                }
                AuditLog.record(context, AuditLog.EVENT_STEP_FIRED, "late_night_${if (is90) "90" else "180"}")
                MoonbellNotifications.showLateNightPullBack(context)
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
    }
}
