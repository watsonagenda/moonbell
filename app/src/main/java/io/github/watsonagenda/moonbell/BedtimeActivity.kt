package io.github.watsonagenda.moonbell

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import io.github.watsonagenda.moonbell.domain.SleepPlanEngine
import io.github.watsonagenda.moonbell.notify.MoonbellNotifications
import io.github.watsonagenda.moonbell.ui.MoonbellFormat
import io.github.watsonagenda.moonbell.ui.components.AuroraBackground
import io.github.watsonagenda.moonbell.ui.components.CrescentMoon
import io.github.watsonagenda.moonbell.ui.theme.MoonCream
import io.github.watsonagenda.moonbell.ui.theme.TextPrimary
import io.github.watsonagenda.moonbell.ui.theme.TextSecondary
import io.github.watsonagenda.moonbell.ui.theme.TextTertiary
import io.github.watsonagenda.moonbell.ui.theme.MoonbellTheme
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import kotlinx.coroutines.launch

/**
 * The strict-mode landing screen: shown over the lock screen by the bedtime
 * notification. Going back to bed is a deliberate press-and-hold, never a tap.
 */
class BedtimeActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
                    BedtimeScreenContent(
                        bedtime = bedtime,
                        onConfirm = {
                            lifecycleScope.launch {
                                repo.acknowledgeBedtime(resolvedNight)
                                MoonbellNotifications.cancelAll(context)
                                app.container.reminderScheduler.cancelEscalations(resolvedNight)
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

    companion object {
        const val EXTRA_NIGHT_EPOCH_DAY = "night_epoch_day"
    }
}

@Composable
private fun BedtimeScreenContent(
    bedtime: LocalTime,
    onConfirm: () -> Unit,
) {
    val context = LocalContext.current
    var pressing by remember { mutableStateOf(false) }
    var fired by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val progress by animateFloatAsState(
        targetValue = if (pressing) 1f else 0f,
        animationSpec = tween(durationMillis = 1100, easing = LinearEasing),
        label = "hold-progress",
    )

    LaunchedEffect(progress) {
        if (progress >= 0.999f && !fired) {
            fired = true
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            onConfirm()
        }
    }

    AuroraBackground(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .size(244.dp)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                pressing = true
                                try {
                                    awaitRelease()
                                } finally {
                                    pressing = false
                                }
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.size(236.dp),
                    color = MoonCream,
                    strokeWidth = 2.dp,
                    trackColor = Color.White.copy(alpha = 0.07f),
                )
                CrescentMoon(size = 140.dp)
            }
            Spacer(Modifier.height(30.dp))
            Text(
                text = stringResource(R.string.bedtime_screen_title),
                style = MaterialTheme.typography.headlineLarge,
                color = TextPrimary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(
                    R.string.bedtime_screen_subtitle,
                    MoonbellFormat.time(context, bedtime),
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = stringResource(
                    if (pressing) R.string.bedtime_screen_done else R.string.bedtime_screen_hold,
                ),
                style = MaterialTheme.typography.titleMedium,
                color = if (pressing) MoonCream else TextSecondary,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.bedtime_screen_hold_hint),
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary,
            )
            Spacer(Modifier.height(44.dp))
        }
    }
}
