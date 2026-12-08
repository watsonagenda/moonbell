package io.github.watsonagenda.moonbell

import android.app.Activity
import android.app.AlarmManager
import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import androidx.core.content.ContextCompat
import io.github.watsonagenda.moonbell.data.AppLanguage
import io.github.watsonagenda.moonbell.data.Diagnostics
import io.github.watsonagenda.moonbell.notify.MoonbellNotifications
import io.github.watsonagenda.moonbell.wear.WearSync
import androidx.glance.appwidget.GlanceAppWidgetManager
import io.github.watsonagenda.moonbell.widget.MoonbellWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MoonbellApp : Application() {

    lateinit var container: AppContainer
        private set

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    private var foregroundCount = 0

    /** True while one of our activities is visible; needs no usage-access permission. */
    val isInForeground: Boolean
        get() = foregroundCount > 0

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(AppLanguage.wrap(base))
    }

    override fun onCreate() {
        super.onCreate()
        registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityStarted(activity: Activity) {
                foregroundCount++
            }

            override fun onActivityStopped(activity: Activity) {
                foregroundCount = (foregroundCount - 1).coerceAtLeast(0)
            }

            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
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
            val version = runCatching {
                packageManager.getPackageInfo(packageName, 0).versionName
            }.getOrNull()
            Diagnostics.log(this@MoonbellApp, "App", "start v$version sdk=${Build.VERSION.SDK_INT}")
            val settings = container.settingsRepository.settingsSnapshot()
            Diagnostics.log(
                this@MoonbellApp,
                "App",
                "bedtime=${settings.bedtime} wake=${settings.wakeTime} strict=${settings.strictMode} " +
                    "usageEnabled=${settings.usageNudgesEnabled} interval=${settings.usageIntervalMinutes} " +
                    "watched=${settings.watchedPackages.size} nightlyBudget=${settings.nightlyBorrowMinutes}",
            )
            Diagnostics.logCapabilities(this@MoonbellApp)
            container.settingsRepository.settings.collect { settings ->
                container.reminderScheduler.rescheduleAll(settings)
                WearSync.pushState(this@MoonbellApp, settings)
                runCatching {
                    val manager = GlanceAppWidgetManager(this@MoonbellApp)
                    manager.getGlanceIds(MoonbellWidget::class.java).forEach { glanceId ->
                        MoonbellWidget().update(this@MoonbellApp, glanceId)
                    }
                }
            }
        }
    }
}
