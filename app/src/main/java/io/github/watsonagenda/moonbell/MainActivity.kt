package io.github.watsonagenda.moonbell

import android.content.pm.ApplicationInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import io.github.watsonagenda.moonbell.ui.MoonbellRoot
import io.github.watsonagenda.moonbell.ui.theme.MoonbellTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )

        // Debug-only deep links so CI can screenshot each screen deterministically.
        // Release builds ignore these extras entirely.
        val debuggable = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        val initialTab = if (debuggable) {
            when (intent.getStringExtra("screen")) {
                "ritual" -> 1
                "settings" -> 2
                else -> 0
            }
        } else {
            0
        }
        if (debuggable && intent.getBooleanExtra("skip_onboarding", false)) {
            lifecycleScope.launch {
                (application as MoonbellApp).container.settingsRepository.setOnboardingDone(true)
            }
        }

        setContent {
            MoonbellTheme {
                MoonbellRoot(initialTab = initialTab)
            }
        }
    }
}
