package io.github.watsonagenda.moonbell

import android.app.AlarmManager
import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import androidx.core.content.ContextCompat
import io.github.watsonagenda.moonbell.data.AppLanguage
import io.github.watsonagenda.moonbell.notify.MoonbellNotifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MoonbellApp : Application() {

    lateinit var container: AppContainer
        private set

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(AppLanguage.wrap(base))
    }

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        MoonbellNotifications.ensureChannels(this)

        // The user can grant or revoke "exact alarms" while the app is alive (or
        // on a fresh process started for this broadcast); reseed when that changes.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.registerReceiver(
                this,
                object : BroadcastReceiver() {
                    override fun onReceive(context: Context?, intent: Intent?) {
                        appScope.launch {
                            container.reminderScheduler.rescheduleAll(
                                container.settingsRepository.settingsSnapshot(),
                            )
                        }
                    }
                },
                IntentFilter(AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }

        appScope.launch {
            container.settingsRepository.settings.collect { settings ->
                container.reminderScheduler.rescheduleAll(settings)
            }
        }
    }
}
