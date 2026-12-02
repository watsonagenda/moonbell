package io.github.watsonagenda.moonbell

import android.app.Application
import io.github.watsonagenda.moonbell.notify.MoonbellNotifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MoonbellApp : Application() {

    lateinit var container: AppContainer
        private set

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        MoonbellNotifications.ensureChannels(this)
        appScope.launch {
            container.settingsRepository.settings.collect { settings ->
                container.reminderScheduler.rescheduleAll(settings)
            }
        }
    }
}
