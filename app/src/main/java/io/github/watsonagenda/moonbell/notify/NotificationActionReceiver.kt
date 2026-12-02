package io.github.watsonagenda.moonbell.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.watsonagenda.moonbell.MoonbellApp
import java.time.LocalDate
import java.time.ZonedDateTime
import io.github.watsonagenda.moonbell.domain.SleepPlanEngine
import kotlinx.coroutines.launch

class NotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_ACK) return
        val app = context.applicationContext as? MoonbellApp ?: return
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

    companion object {
        const val ACTION_ACK = "io.github.watsonagenda.moonbell.action.ACK_BEDTIME"
        const val EXTRA_NIGHT_EPOCH_DAY = "night_epoch_day"
    }
}
