package io.github.watsonagenda.moonbell

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import io.github.watsonagenda.moonbell.data.AppLanguage
import io.github.watsonagenda.moonbell.domain.PullBackGate
import io.github.watsonagenda.moonbell.domain.UsageSchedule
import io.github.watsonagenda.moonbell.ui.screens.PullBackScreen
import io.github.watsonagenda.moonbell.ui.theme.MoonbellTheme
import java.time.ZonedDateTime
import kotlinx.coroutines.launch

/**
 * The "Time to wrap up" page, opened by tapping the pull-back heads-up (or its
 * notification in the shade). On the first pull-back it offers open Moonbell,
 * snooze the nudges for 15 minutes, and a jump to the system display settings
 * for eye comfort; the v2.10 promise follow-up reopens it without a second
 * snooze, offering open Moonbell or putting the phone down for the night.
 */
class PullBackActivity : ComponentActivity() {

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(AppLanguage.wrap(base))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        val container = (application as? MoonbellApp)?.container
        val repository = container?.settingsRepository
        val scheduler = container?.reminderScheduler
        val appLabel = intent.getStringExtra(EXTRA_APP_LABEL).orEmpty()
        val usageText = intent.getStringExtra(EXTRA_USAGE_TEXT).orEmpty()
        val packageName = intent.getStringExtra(EXTRA_PACKAGE).orEmpty()
        val promise = intent.getStringExtra(EXTRA_MODE) == MODE_PROMISE
        setContent {
            MoonbellTheme {
                PullBackScreen(
                    appLabel = appLabel,
                    usageText = usageText,
                    promise = promise,
                    onOpenMoonbell = {
                        startActivity(
                            Intent(this, MainActivity::class.java)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                        finish()
                    },
                    onSnooze = {
                        lifecycleScope.launch {
                            val until = System.currentTimeMillis() +
                                PullBackGate.SNOOZE_MINUTES * 60_000L
                            runCatching { repository?.beginPullBackSnooze(until, packageName) }
                            val settings = runCatching {
                                repository?.settingsSnapshot()
                            }.getOrNull()
                            if (settings != null) {
                                runCatching {
                                    scheduler?.schedulePromiseFollowUp(settings, until)
                                }
                            }
                            finish()
                        }
                    },
                    onPutDown = {
                        lifecycleScope.launch {
                            val settings = runCatching {
                                repository?.settingsSnapshot()
                            }.getOrNull()
                            if (settings != null) {
                                // Only silence a window that is open right now:
                                // a stale promise page tapped the next morning
                                // must not suppress the upcoming evening.
                                val now = ZonedDateTime.now()
                                val window = UsageSchedule.windowsAround(
                                    now,
                                    settings.bedtime,
                                    settings.usageStart,
                                ).firstOrNull {
                                    !now.isBefore(it.start) && now.isBefore(it.end)
                                }
                                if (window != null) {
                                    repository?.snoozeUsageNudges(
                                        window.end.toInstant().toEpochMilli(),
                                    )
                                    repository?.recordUsageMarker("kept", appLabel)
                                }
                            }
                            io.github.watsonagenda.moonbell.notify.MoonbellNotifications
                                .cancelUsage(this@PullBackActivity)
                            finish()
                        }
                    },
                    onDisplaySettings = {
                        // OEMs occasionally drop ACTION_DISPLAY_SETTINGS;
                        // fall back to the top-level settings and, if even that
                        // is missing, say so instead of tapping into nothing.
                        val opened = runCatching {
                            startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS))
                        }.isSuccess || runCatching {
                            startActivity(Intent(Settings.ACTION_SETTINGS))
                        }.isSuccess
                        if (!opened) {
                            Toast.makeText(
                                this,
                                R.string.pull_back_eye_failed,
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    },
                )
            }
        }
    }

    companion object {
        const val EXTRA_APP_LABEL = "pull_back_app_label"
        const val EXTRA_USAGE_TEXT = "pull_back_usage_text"
        const val EXTRA_PACKAGE = "pull_back_package"
        const val EXTRA_MODE = "pull_back_mode"
        const val MODE_PROMISE = "promise"
    }
}
