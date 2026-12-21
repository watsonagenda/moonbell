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
import android.os.SystemClock
import androidx.core.content.ContextCompat
import io.github.watsonagenda.moonbell.data.AppLanguage
import io.github.watsonagenda.moonbell.data.Diagnostics
import io.github.watsonagenda.moonbell.data.MoonbellSettings
import io.github.watsonagenda.moonbell.data.RuntimePrefs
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
                applySettingsSideEffects(settings)
            }
        }
    }

    /**
     * Alarms live in AlarmManager and survive process death, so a process woken
     * just to run one receiver must not re-arm the whole rolling window, ping
     * the watch and redraw the widget again: those follow real settings
     * changes. An unchanged emission only tops up a window that has aged out.
     */
    private suspend fun applySettingsSideEffects(settings: MoonbellSettings) {
        // Sets and maps stringify in iteration order; sort them so two
        // processes agree on identical settings. Anything written by the
        // nightly flow itself (bookkeeping, ledgers, ack pointers, logs)
        // must not read as a change: a full reschedule cancels the armed
        // escalation chain mid-night and never re-arms it.
        val signature = settings.copy(
            disabledStepKeys = settings.disabledStepKeys.toSortedSet(),
            watchedPackages = settings.watchedPackages.toSortedSet(),
            stepOffsets = settings.stepOffsets.toSortedMap(),
            dayEyeCareSessionStartEpochMs = 0L,
            dayEyeCareLastCheckEpochMs = 0L,
            dayEyeCareLastReminderEpochMs = 0L,
            dayEyeCareReminderDayEpochDay = 0L,
            dayEyeCareRemindersToday = 0,
            // Same for the late-night checkpoints: these move every night and
            // must not read as "settings changed" (they would force a full
            // reschedule on every late-night write).
            // Wake-anchor notes are another nightly bookmark: recording one
            // must not make the alarm window look like a settings change.
            morningAnchorNoteDays = emptySet(),
            lateNight90DoneNight = 0L,
            lateNight180DoneNight = 0L,
            // Everything else the evening and late-night flows write.
            ackedNightEpochDay = null,
            lastAckNightEpochDay = null,
            streak = 0,
            cumulativeNights = 0,
            usageSnoozeUntilEpochMs = 0L,
            pullBackShownNightEpochDay = 0L,
            pullBackSnoozePackage = "",
            warmScreenShownNightEpochDay = 0L,
            lastUsageReply = null,
            lastUsageReplyAtEpochMs = 0L,
            ledgerNightEpochDay = 0L,
            borrowedTonightMinutes = 0,
            ledgerWeekStartEpochDay = 0L,
            borrowedThisWeekMinutes = 0,
            usageEvents = emptyList(),
            nightLog = emptyList(),
        ).toString()
        if (RuntimePrefs.settingsSignature(this) != signature) {
            container.reminderScheduler.rescheduleAll(settings)
            refreshSurfaces(settings, force = true)
            // Commit the signature last: a process killed mid-way must redo
            // the work on the next wake instead of leaving stale alarms
            // behind a "nothing changed" verdict.
            RuntimePrefs.setSettingsSignature(this, signature)
        } else {
            container.reminderScheduler.ensureWindow(settings)
        }
    }

    /**
     * The watch tile/complication and the Glance widget render the plan (next
     * step, countdown). Step boundaries are when that plan visibly moves, so
     * receivers firing on them refresh with [force]; the frequent daytime
     * checks are capped to once per fifteen minutes instead of pinging the
     * watch on every nudge.
     */
    suspend fun refreshSurfaces(settings: MoonbellSettings, force: Boolean) {
        val now = SystemClock.elapsedRealtime()
        val last = RuntimePrefs.lastSurfacePush(this)
        if (!force && last != 0L && now >= last && now - last < SURFACE_PUSH_INTERVAL_MS) {
            return
        }
        RuntimePrefs.setLastSurfacePush(this, now)
        WearSync.pushState(this, settings)
        runCatching {
            val manager = GlanceAppWidgetManager(this)
            manager.getGlanceIds(MoonbellWidget::class.java).forEach { glanceId ->
                MoonbellWidget().update(this, glanceId)
            }
        }
    }

    private companion object {
        const val SURFACE_PUSH_INTERVAL_MS = 15 * 60_000L
    }
}
