package io.github.watsonagenda.moonbell

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import io.github.watsonagenda.moonbell.data.AppLanguage
import io.github.watsonagenda.moonbell.domain.SleepPlanEngine
import io.github.watsonagenda.moonbell.notify.MoonbellNotifications
import io.github.watsonagenda.moonbell.ui.components.AuroraBackground
import io.github.watsonagenda.moonbell.ui.screens.BedtimeScreen
import io.github.watsonagenda.moonbell.ui.theme.MoonbellTheme
import java.time.LocalDate
import java.time.ZonedDateTime
import kotlinx.coroutines.launch

class BedtimeActivity : ComponentActivity() {

    private val closeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            finish()
        }
    }

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(AppLanguage.wrap(base))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ContextCompat.registerReceiver(
            this,
            closeReceiver,
            IntentFilter(ACTION_CLOSE_BEDTIME),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )

        val nightFromIntent = if (intent.hasExtra(EXTRA_NIGHT_EPOCH_DAY)) {
            LocalDate.ofEpochDay(intent.getLongExtra(EXTRA_NIGHT_EPOCH_DAY, 0L))
        } else {
            null
        }

        setContent {
            MoonbellTheme {
                val context = LocalContext.current
                val app = application as MoonbellApp
                val repo = app.container.settingsRepository
                val settings by repo.settings.collectAsState(initial = null)
                var night by remember { mutableStateOf(nightFromIntent) }
                LaunchedEffect(Unit) {
                    if (night == null) {
                        val snapshot = repo.settingsSnapshot()
                        night = SleepPlanEngine.currentNight(ZonedDateTime.now(), snapshot.bedtime)
                    }
                }

                val bedtime = settings?.bedtime
                val resolvedNight = night
                if (bedtime != null && resolvedNight != null) {
                    BedtimeScreen(
                        bedtime = bedtime,
                        onConfirm = {
                            lifecycleScope.launch {
                                repo.acknowledgeBedtime(resolvedNight)
                                MoonbellNotifications.cancelAll(context)
                                app.container.reminderScheduler.cancelEscalations(resolvedNight)
                                io.github.watsonagenda.moonbell.audio.WindDownAudioService.stop(context)
                                finish()
                            }
                        },
                    )
                } else {
                    AuroraBackground(Modifier.fillMaxSize()) {}
                }
            }
        }
    }

    override fun onDestroy() {
        unregisterReceiver(closeReceiver)
        super.onDestroy()
    }

    companion object {
        const val EXTRA_NIGHT_EPOCH_DAY = "night_epoch_day"
        const val ACTION_CLOSE_BEDTIME = "io.github.watsonagenda.moonbell.action.CLOSE_BEDTIME"
    }
}
