package io.github.watsonagenda.moonbell.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import io.github.watsonagenda.moonbell.BedtimeActivity
import io.github.watsonagenda.moonbell.MoonbellApp
import io.github.watsonagenda.moonbell.data.Diagnostics
import io.github.watsonagenda.moonbell.domain.PullBackGate
import io.github.watsonagenda.moonbell.domain.SleepPlanEngine
import io.github.watsonagenda.moonbell.domain.UsageLedger
import io.github.watsonagenda.moonbell.domain.UsageSchedule
import java.time.LocalDate
import java.time.ZonedDateTime
import kotlinx.coroutines.launch

class NotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? MoonbellApp ?: return
        when (intent.action) {
            ACTION_ACK -> handleAck(context, app, intent)
            ACTION_PHONE_PUT_AWAY -> handlePhonePutAway(context, intent)
            ACTION_USAGE_REPLY -> handleUsageReply(context, app, intent)
            ACTION_BORROW -> handleBorrow(context, app, intent)
            ACTION_PULL_BACK_SNOOZE -> handlePullBackSnooze(context, app, intent)
            ACTION_PROMISE_PUT_DOWN -> handlePromisePutDown(context, app, intent)
            ACTION_WARM_SCREEN_SKIP -> handleWarmScreenSkip(context, app)
            ACTION_LATE_NIGHT_DISMISS -> handleLateNightDismiss(context)
        }
    }

    /** The notification itself is the only state: clear it, change nothing else. */
    private fun handlePhonePutAway(context: Context, intent: Intent) {
        if (!intent.hasExtra(EXTRA_NOTIFICATION_ID)) return
        NotificationManagerCompat.from(context).cancel(intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1))
    }

    private fun handleAck(context: Context, app: MoonbellApp, intent: Intent) {
        val pending = goAsync()
        app.appScope.launch {
            try {
                val night = if (intent.hasExtra(EXTRA_NIGHT_EPOCH_DAY)) {
                    LocalDate.ofEpochDay(intent.getLongExtra(EXTRA_NIGHT_EPOCH_DAY, 0L))
                } else {
                    val settings = app.container.settingsRepository.settingsSnapshot()
                    SleepPlanEngine.currentNight(ZonedDateTime.now(), settings.bedtime)
                }
                BedtimeActions.acknowledge(context, "notification", night)            } finally {
                pending.finish()
            }
        }
    }

    /** The late-night pull-back already marked the checkpoint; dismiss the shade note. */
    private fun handleLateNightDismiss(context: Context) {
        MoonbellNotifications.cancelLateNight(context)
    }

    private fun handleUsageReply(context: Context, app: MoonbellApp, intent: Intent) {
        val reply = intent.getStringExtra(EXTRA_USAGE_REPLY) ?: return
        val appLabel = intent.getStringExtra(EXTRA_APP_LABEL)
        val pending = goAsync()
        app.appScope.launch {
            try {
                val repository = app.container.settingsRepository
                val settings = repository.settingsSnapshot()
                repository.recordUsageReply(reply, appLabel)
                Diagnostics.log(context, "Action", "usage reply=$reply app=$appLabel")
                MoonbellNotifications.cancelUsage(context)
                if (reply == REPLY_STOP) {
                    // "Putting it down": no more usage nudges until the window
                    // ends. Only silence a window that is open right now — a
                    // stale morning tap must not suppress the upcoming evening.
                    val now = ZonedDateTime.now()
                    val window = UsageSchedule.windowsAround(
                        now,
                        settings.bedtime,
                        settings.usageStart,
                    ).firstOrNull { !now.isBefore(it.start) && now.isBefore(it.end) }
                    if (window != null) {
                        repository.snoozeUsageNudges(window.end.toInstant().toEpochMilli())
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }

    private fun handleBorrow(context: Context, app: MoonbellApp, intent: Intent) {
        val appLabel = intent.getStringExtra(EXTRA_APP_LABEL) ?: ""
        val pending = goAsync()
        app.appScope.launch {
            try {
                val repository = app.container.settingsRepository
                val settings = repository.settingsSnapshot()
                val now = ZonedDateTime.now()
                val nightOf = SleepPlanEngine.currentNight(now, settings.bedtime)
                val weekStart = UsageLedger.weekStart(now.toLocalDate())
                val result = repository.borrowMinutes(
                    minutes = UsageLedger.BORROW_STEP_MINUTES,
                    appLabel = appLabel,
                    nightOf = nightOf,
                    weekStart = weekStart,
                )
                MoonbellNotifications.cancelUsage(context)
                Diagnostics.log(
                    context,
                    "Action",
                    "borrow granted=${result.granted} usedTonight=${result.usedTonight} " +
                        "usedThisWeek=${result.usedThisWeek} app=$appLabel",
                )
                if (result.granted) {
                    MoonbellNotifications.showBorrowGranted(
                        context,
                        result.usedTonight,
                        result.usedThisWeek,
                    )
                }
            } finally {
                pending.finish()
            }
        }
    }

    private fun handlePullBackSnooze(context: Context, app: MoonbellApp, intent: Intent) {
        val packageName = intent.getStringExtra(EXTRA_PACKAGE).orEmpty()
        val pending = goAsync()
        app.appScope.launch {
            try {
                val repository = app.container.settingsRepository
                val until = System.currentTimeMillis() + PullBackGate.SNOOZE_MINUTES * 60_000L
                repository.beginPullBackSnooze(until, packageName)
                // v2.10: the 15 minutes are a promise — come back when they
                // run out, and move the regular chain past that moment.
                val settings = runCatching { repository.settingsSnapshot() }.getOrNull()
                if (settings != null) {
                    runCatching {
                        app.container.reminderScheduler.schedulePromiseFollowUp(settings, until)
                    }
                }
                MoonbellNotifications.cancelUsage(context)
                Diagnostics.log(
                    context,
                    "Action",
                    "pull-back snooze ${PullBackGate.SNOOZE_MINUTES}min",
                )
            } finally {
                pending.finish()
            }
        }
    }

    private fun handleWarmScreenSkip(context: Context, app: MoonbellApp) {
        val pending = goAsync()
        app.appScope.launch {
            try {
                val repository = app.container.settingsRepository
                val settings = runCatching { repository.settingsSnapshot() }.getOrNull()
                if (settings != null) {
                    // Only burn a night whose evening window is open right now:
                    // a stale morning tap on a night-old note (bedtime already
                    // past) must not silence the upcoming evening's reminder.
                    val now = ZonedDateTime.now()
                    val window = UsageSchedule.windowsAround(
                        now,
                        settings.bedtime,
                        settings.usageStart,
                    ).firstOrNull { !now.isBefore(it.start) && now.isBefore(it.end) }
                    if (window != null) {
                        val nightOf = SleepPlanEngine.currentNight(now, settings.bedtime)
                        runCatching { repository.markWarmScreenShown(nightOf) }
                    }
                }
                MoonbellNotifications.cancelWarmScreen(context)
                Diagnostics.log(context, "Action", "warm-screen skipped tonight")
            } finally {
                pending.finish()
            }
        }
    }

    private fun handlePromisePutDown(context: Context, app: MoonbellApp, intent: Intent) {
        val appLabel = intent.getStringExtra(EXTRA_APP_LABEL).orEmpty()
        val pending = goAsync()
        app.appScope.launch {
            try {
                val repository = app.container.settingsRepository
                val settings = runCatching { repository.settingsSnapshot() }.getOrNull()
                // A failed settings read means the choice cannot be applied;
                // keep the notification so the user can retry, and do not
                // record a promise as kept.
                if (settings == null) return@launch
                // Only silence a window that is open right now: a stale
                // promise tapped the next morning must not suppress the
                // upcoming evening.
                val now = ZonedDateTime.now()
                val window = UsageSchedule.windowsAround(
                    now,
                    settings.bedtime,
                    settings.usageStart,
                ).firstOrNull { !now.isBefore(it.start) && now.isBefore(it.end) }
                if (window != null) {
                    repository.snoozeUsageNudges(window.end.toInstant().toEpochMilli())
                    repository.recordUsageMarker("kept", appLabel)
                }
                MoonbellNotifications.cancelUsage(context)
                Diagnostics.log(context, "Action", "promise put down app=$appLabel")
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_ACK = "io.github.watsonagenda.moonbell.action.ACK_BEDTIME"
        const val ACTION_PHONE_PUT_AWAY = "io.github.watsonagenda.moonbell.action.PHONE_PUT_AWAY"
        const val ACTION_USAGE_REPLY = "io.github.watsonagenda.moonbell.action.USAGE_REPLY"
        const val ACTION_BORROW = "io.github.watsonagenda.moonbell.action.BORROW"
        const val ACTION_PULL_BACK_SNOOZE = "io.github.watsonagenda.moonbell.action.PULL_BACK_SNOOZE"
        const val ACTION_PROMISE_PUT_DOWN = "io.github.watsonagenda.moonbell.action.PROMISE_PUT_DOWN"
        const val ACTION_WARM_SCREEN_SKIP = "io.github.watsonagenda.moonbell.action.WARM_SCREEN_SKIP"
        const val ACTION_LATE_NIGHT_DISMISS = "io.github.watsonagenda.moonbell.action.LATE_NIGHT_DISMISS"
        const val EXTRA_PACKAGE = "package_name"
        const val EXTRA_NIGHT_EPOCH_DAY = "night_epoch_day"
        const val EXTRA_NOTIFICATION_ID = "notification_id"
        const val EXTRA_USAGE_REPLY = "usage_reply"
        const val EXTRA_APP_LABEL = "app_label"
        const val REPLY_STOP = "stop"
    }
}
