package io.github.watsonagenda.moonbell.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.watsonagenda.moonbell.MoonbellApp
import io.github.watsonagenda.moonbell.domain.SleepPlanEngine
import io.github.watsonagenda.moonbell.domain.UsageSchedule
import java.time.LocalDate
import java.time.ZonedDateTime
import kotlinx.coroutines.launch

class NotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? MoonbellApp ?: return
        when (intent.action) {
            ACTION_ACK -> handleAck(context, app, intent)
            ACTION_USAGE_REPLY -> handleUsageReply(context, app, intent)
        }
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
                app.container.settingsRepository.acknowledgeBedtime(night)
                MoonbellNotifications.cancelAll(context)
                app.container.reminderScheduler.cancelEscalations(night)
            } finally {
                pending.finish()
            }
        }
    }

    private fun handleUsageReply(context: Context, app: MoonbellApp, intent: Intent) {
        val reply = intent.getStringExtra(EXTRA_USAGE_REPLY) ?: return
        val pending = goAsync()
        app.appScope.launch {
            try {
                val repository = app.container.settingsRepository
                val settings = repository.settingsSnapshot()
                repository.recordUsageReply(reply)
                MoonbellNotifications.cancelUsage(context)
                if (reply == REPLY_STOP) {
                    // "Putting it down": no more usage nudges until the window ends.
                    val now = ZonedDateTime.now()
                    val nightOf = SleepPlanEngine.currentNight(now, settings.bedtime)
                    val windowEnd = SleepPlanEngine.bedtimeInstant(nightOf, settings.bedtime, now.zone)
                        .plusMinutes(UsageSchedule.WINDOW_AFTER_BEDTIME_MINUTES)
                    repository.snoozeUsageNudges(windowEnd.toInstant().toEpochMilli())
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_ACK = "io.github.watsonagenda.moonbell.action.ACK_BEDTIME"
        const val ACTION_USAGE_REPLY = "io.github.watsonagenda.moonbell.action.USAGE_REPLY"
        const val EXTRA_NIGHT_EPOCH_DAY = "night_epoch_day"
        const val EXTRA_USAGE_REPLY = "usage_reply"
        const val REPLY_STOP = "stop"
    }
}
