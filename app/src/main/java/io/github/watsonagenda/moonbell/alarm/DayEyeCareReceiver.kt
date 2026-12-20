package io.github.watsonagenda.moonbell.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.watsonagenda.moonbell.MoonbellApp
import io.github.watsonagenda.moonbell.R
import io.github.watsonagenda.moonbell.data.AppLanguage
import io.github.watsonagenda.moonbell.data.Diagnostics
import io.github.watsonagenda.moonbell.data.UsageMonitor
import io.github.watsonagenda.moonbell.domain.DayEyeCareDecision
import io.github.watsonagenda.moonbell.domain.DayEyeCareInput
import io.github.watsonagenda.moonbell.domain.DayEyeCareRule
import io.github.watsonagenda.moonbell.domain.UsageSchedule
import io.github.watsonagenda.moonbell.notify.MoonbellNotifications
import io.github.watsonagenda.moonbell.ui.MoonbellFormat
import java.time.ZonedDateTime
import kotlinx.coroutines.launch

/**
 * The daytime companion of the evening usage chain: every
 * [DayEyeCareRule.CHECK_INTERVAL_MINUTES] minutes inside the day window it
 * looks at how long the current app has been in front and, past the
 * continuous-use threshold, posts one quiet 20-20-20 reminder. Self-
 * rescheduling; silent inside the evening window, which belongs to the
 * wind-down chain, and silent when the feature is off.
 */
class DayEyeCareReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_DAY_EYE_CARE) return
        val app = context.applicationContext as? MoonbellApp ?: return
        val pending = goAsync()
        app.appScope.launch {
            try {
                val repo = app.container.settingsRepository
                val settings = runCatching { repo.settingsSnapshot() }.getOrNull() ?: return@launch
                val now = ZonedDateTime.now()
                val nowMs = now.toInstant().toEpochMilli()

                if (settings.dayEyeCareEnabled && !UsageMonitor.hasUsageAccess(context)) {
                    // A revoked grant must never leave the switch looking armed:
                    // turn the feature off, stop the chain and clear the note.
                    repo.setDayEyeCareEnabled(false)
                    app.container.reminderScheduler.cancelDayEyeCareCheck()
                    MoonbellNotifications.cancelEyeCare(context)
                    Diagnostics.log(context, "EyeCare", "disabled: usage access revoked")
                    return@launch
                }
                val foreground = UsageMonitor.foregroundPackage(context)
                    ?.takeIf { !isLauncher(context, it) }

                // A session is continuous foreground app use; no foreground
                // app (launcher, screen off) resets it, and so do the
                // overnight gap and missed checks (see sessionStart).
                val storedStartMs = settings.dayEyeCareSessionStartEpochMs
                val sessionStartMs = DayEyeCareRule.sessionStart(
                    now,
                    storedStartMs,
                    settings.dayEyeCareLastCheckEpochMs,
                    foreground != null,
                )
                when {
                    sessionStartMs == 0L && storedStartMs != 0L -> repo.clearDayEyeCareSession()
                    sessionStartMs != 0L && sessionStartMs != storedStartMs ->
                        repo.markDayEyeCareSessionStart(sessionStartMs)
                }
                repo.markDayEyeCareLastCheck(nowMs)
                val continuousMinutes = if (sessionStartMs == 0L) {
                    0L
                } else {
                    (nowMs - sessionStartMs) / 60_000L
                }

                val day = now.toLocalDate().toEpochDay()
                val remindersToday =
                    if (settings.dayEyeCareReminderDayEpochDay == day) {
                        settings.dayEyeCareRemindersToday
                    } else {
                        0
                    }
                val minutesSinceLastReminder = settings.dayEyeCareLastReminderEpochMs
                    .takeIf { it != 0L }
                    ?.let { (nowMs - it) / 60_000L }

                val decision = DayEyeCareRule.decide(
                    DayEyeCareInput(
                        enabled = settings.dayEyeCareEnabled,
                        usageAccessGranted = UsageMonitor.hasUsageAccess(context),
                        inDayWindow = DayEyeCareRule.inDayWindow(now),
                        continuousMinutes = continuousMinutes,
                        minutesSinceLastReminder = minutesSinceLastReminder,
                        remindersToday = remindersToday,
                        inEveningWindow = UsageSchedule.isInWindow(
                            now,
                            settings.bedtime,
                            settings.usageStart,
                        ),
                    ),
                )
                if (decision == DayEyeCareDecision.NUDGE) {
                    val strings = AppLanguage.wrap(context)
                    val posted = MoonbellNotifications.showEyeCare(
                        context,
                        strings.getString(
                            R.string.eye_care_text,
                            MoonbellFormat.minutesText(strings, continuousMinutes),
                        ),
                    )
                    // Burn the cap slot only when the note actually reached
                    // the shade, like the once-per-night notifications do.
                    if (posted) {
                        repo.markDayEyeCareReminder(nowMs, day, remindersToday + 1)
                        Diagnostics.log(context, "EyeCare", "nudge after ${continuousMinutes}m")
                    }
                }
            } finally {
                runCatching {
                    val latest = app.container.settingsRepository.settingsSnapshot()
                    app.container.reminderScheduler.scheduleDayEyeCareCheck(latest)
                    // Throttled refresh keeps the widget/watch countdown from
                    // running a full day behind when nothing else wakes us.
                    app.refreshSurfaces(latest, force = false)
                }
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_DAY_EYE_CARE = "io.github.watsonagenda.moonbell.action.DAY_EYE_CARE"

        /**
         * The PackageManager query behind this is the slowest part of a check;
         * the home set changes only across installs, and a launcher swap
         * starts a fresh process anyway.
         */
        @Volatile
        private var launcherPackages: Set<String>? = null

        /**
         * The home screen shows up as the foreground package after Home is
         * pressed; a phone sitting on its launcher is not an app in use.
         */
        private fun isLauncher(context: Context, packageName: String): Boolean {
            launcherPackages?.let { return packageName in it }
            val queried = runCatching {
                context.packageManager
                    .queryIntentActivities(
                        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
                        0,
                    )
                    .mapNotNull { it.activityInfo?.packageName }
                    .toSet()
            }.getOrNull()
            // Cache only a non-empty answer: a failed or visibility-filtered
            // query must retry on the next check instead of pinning "nothing
            // is a launcher" for the rest of the process.
            if (queried != null && queried.isNotEmpty()) {
                launcherPackages = queried
            }
            return queried?.contains(packageName) ?: false
        }
    }
}
