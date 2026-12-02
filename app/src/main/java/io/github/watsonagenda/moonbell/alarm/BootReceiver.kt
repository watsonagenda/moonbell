package io.github.watsonagenda.moonbell.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.watsonagenda.moonbell.MoonbellApp
import kotlinx.coroutines.launch

/** Boot, app update and manual time changes all invalidate alarms: reseed the window. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? MoonbellApp ?: return
        val pending = goAsync()
        app.appScope.launch {
            try {
                app.container.reminderScheduler.rescheduleAll(
                    app.container.settingsRepository.settingsSnapshot(),
                )
            } finally {
                pending.finish()
            }
        }
    }
}

class TimeChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? MoonbellApp ?: return
        val pending = goAsync()
        app.appScope.launch {
            try {
                app.container.reminderScheduler.rescheduleAll(
                    app.container.settingsRepository.settingsSnapshot(),
                )
            } finally {
                pending.finish()
            }
        }
    }
}
