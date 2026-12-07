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
import io.github.watsonagenda.moonbell.domain.PullBackGate
import io.github.watsonagenda.moonbell.data.AppLanguage
import io.github.watsonagenda.moonbell.ui.screens.PullBackScreen
import io.github.watsonagenda.moonbell.ui.theme.MoonbellTheme
import kotlinx.coroutines.launch

/**
 * The full "Time to wrap up" page, opened by tapping the v2.9 pull-back
 * heads-up (or its notification in the shade). Two clear exits — open
 * Moonbell, or snooze the nudges for 15 minutes — plus a one-tap jump to the
 * system display settings for eye comfort.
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
    }
}
