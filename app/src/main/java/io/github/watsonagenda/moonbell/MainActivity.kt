package io.github.watsonagenda.moonbell

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.watsonagenda.moonbell.data.AppLanguage
import io.github.watsonagenda.moonbell.ui.MoonbellRoot
import io.github.watsonagenda.moonbell.ui.screens.BedtimePreviewScreen
import io.github.watsonagenda.moonbell.ui.screens.DayCareRestScreen
import io.github.watsonagenda.moonbell.ui.screens.PullBackScreen
import io.github.watsonagenda.moonbell.ui.theme.MoonbellTheme

class MainActivity : ComponentActivity() {

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(AppLanguage.wrap(base))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )

        // Debug-only deep links so CI can screenshot each screen deterministically.
        // Release builds ignore these extras entirely.
        val debuggable = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        if (debuggable) {
            val forcedLanguage = intent.getStringExtra("language")
            if (forcedLanguage != null && forcedLanguage != AppLanguage.stored(this)) {
                AppLanguage.set(this, forcedLanguage)
                recreate()
                return
            }
        }
        val debugScreen = if (debuggable) intent.getStringExtra("screen") else null
        val initialTab = when (debugScreen) {
            "day" -> 1
            "settings" -> 2
            else -> 0
        }
        val forceHome = debuggable &&
            (debugScreen != null || intent.getBooleanExtra("skip_onboarding", false))
        val seedInsights = debuggable && intent.getBooleanExtra("seed_insights", false)
        val seedExperiment = debuggable && intent.getBooleanExtra("seed_experiment", false)
        val seedActiveExperiment = debuggable && intent.getBooleanExtra("seed_active_experiment", false)
        val seedLaterExperiment = debuggable && intent.getBooleanExtra("seed_later_experiment", false)
        val heroHaze = debuggable && intent.getStringExtra("hero") == "haze"
        // Deterministic screenshot states that would otherwise need scroll-and-tap.
        val openAdvanced = debuggable && intent.getBooleanExtra("open_advanced", false)
        val showBackupRestore = debuggable && intent.getBooleanExtra("show_backup_restore", false)
        val openTools = debuggable && intent.getBooleanExtra("open_tools", false)
        val forceUsageGranted = debuggable && intent.getBooleanExtra("force_usage_granted", false)
        val seedAudit = debuggable && intent.getBooleanExtra("seed_audit", false)

        setContent {
            MoonbellTheme {
                if (debugScreen == "pullback") {
                    PullBackScreen(
                        usageText = intent.getStringExtra("pullback_usage").orEmpty(),
                        promise = intent.getStringExtra("pullback_mode") ==
                            PullBackActivity.MODE_PROMISE,
                        onOpenMoonbell = {},
                        onSnooze = {},
                        onDisplaySettings = {},
                    )
                } else if (debugScreen == "bedtime") {
                    BedtimePreviewScreen()
                } else if (debugScreen == "day_rest") {
                    DayCareRestScreen(onDone = { finish() })
                } else {
                    MoonbellRoot(
                        initialTab = initialTab,
                        forceHome = forceHome,
                        heroHaze = heroHaze,
                        initialUsage = debugScreen == "usage",
                        initialReliability = debugScreen == "reliability",
                        initialInsights = debugScreen == "insights",
                        initialAmbient = debugScreen == "ambient",
                        seedInsights = seedInsights,
                        seedExperiment = seedExperiment,
                        seedActiveExperiment = seedActiveExperiment,
                        seedLaterExperiment = seedLaterExperiment,
                        openTools = openTools,
                        forceUsageGranted = forceUsageGranted,
                        openAdvanced = openAdvanced,
                        showBackupRestore = showBackupRestore,
                        seedAudit = seedAudit,
                    )
                }
            }
        }
    }
}