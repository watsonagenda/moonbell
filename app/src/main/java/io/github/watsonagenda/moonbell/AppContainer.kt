package io.github.watsonagenda.moonbell

import android.content.Context
import io.github.watsonagenda.moonbell.alarm.ReminderScheduler
import io.github.watsonagenda.moonbell.data.SettingsRepository

class AppContainer(context: Context) {
    val settingsRepository = SettingsRepository(context)
    val reminderScheduler = ReminderScheduler(context, settingsRepository)
}
