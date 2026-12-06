package io.github.watsonagenda.moonbell

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import io.github.watsonagenda.moonbell.domain.PullBackGate
import io.github.watsonagenda.moonbell.data.AppLanguage
import io.github.watsonagenda.moonbell.ui.screens.PullBackScreen
import io.github.watsonagenda.moonbell.ui.theme.MoonbellTheme
import kotlinx.coroutines.launch

/**
 * Full-screen evening pull-back, shown through the nudge notification's
 * full-screen intent once a watched app has taken 45+ minutes tonight. Two
 * clear exits — open Moonbell, or snooze the nudges for 15 minutes — plus a
 * one-tap jump to the system display settings for eye comfort.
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
        val repository = (application as? MoonbellApp)?.container?.settingsRepository
        val appLabel = intent.getStringExtra(EXTRA_APP_LABEL).orEmpty()
        val usageText = intent.getStringExtra(EXTRA_USAGE_TEXT).orEmpty()
        setContent {
            MoonbellTheme {
                PullBackScreen(
                    appLabel = appLabel,
                    usageText = usageText,
                    onOpenMoonbell = {
                        startActivity(
                            Intent(this, MainActivity::class.java)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                        finish()
                    },
                    onSnooze = {
                        lifecycleScope.launch {
                            repository?.snoozeUsageNudges(
                                System.currentTimeMillis() + PullBackGate.SNOOZE_MINUTES * 60_000L,
                            )
                            finish()
                        }
                    },
                    onDisplaySettings = {
                        runCatching {
                            startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS))
                        }
                    },
                )
            }
        }
    }

    companion object {
        const val EXTRA_APP_LABEL = "pull_back_app_label"
        const val EXTRA_USAGE_TEXT = "pull_back_usage_text"
    }
}
