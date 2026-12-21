package io.github.watsonagenda.moonbell.ui.screens

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import io.github.watsonagenda.moonbell.R
import io.github.watsonagenda.moonbell.domain.SleepPlanEngine
import io.github.watsonagenda.moonbell.ui.MainUiState
import io.github.watsonagenda.moonbell.ui.MoonbellFormat
import io.github.watsonagenda.moonbell.ui.components.GradientButton
import io.github.watsonagenda.moonbell.ui.components.rememberLifecycleStarted
import io.github.watsonagenda.moonbell.ui.theme.MoonCream
import io.github.watsonagenda.moonbell.ui.theme.Success
import io.github.watsonagenda.moonbell.ui.theme.TextPrimary
import io.github.watsonagenda.moonbell.ui.theme.TextSecondary
import io.github.watsonagenda.moonbell.ui.theme.TextTertiary
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.delay

/**
 * Bedside mode: a deliberately quiet, near-black screen meant to sit on a
 * nightstand. It keeps the display awake (dimmed) until the night is confirmed,
 * shows the wall clock, the lights-out countdown and the next ritual step, and
 * is left through the small close button or the system back gesture.
 */
@Composable
fun AmbientScreen(
    ui: MainUiState,
    onAck: () -> Unit,
    onExit: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    var now by remember { mutableStateOf(ZonedDateTime.now()) }
    var battery by remember { mutableStateOf(readBattery(context)) }

    // Bedside mode refresh only while the app is at least STARTED; update first
    // so the clock is fresh the moment the screen comes back.
    val lifecycleStarted = rememberLifecycleStarted()
    LaunchedEffect(lifecycleStarted) {
        while (lifecycleStarted) {
            now = ZonedDateTime.now()
            battery = readBattery(context)
            delay(5_000)
        }
    }

    BackHandler { onExit() }

    // Stop holding the screen awake once the user confirms; from then on the
    // normal system timeout can put the phone to sleep.
    DisposableEffect(ui.acked) {
        view.keepScreenOn = !ui.acked
        onDispose { view.keepScreenOn = false }
    }

    // Dim the panel while bedside mode is open, then restore the user's level.
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        val previous = window?.attributes?.screenBrightness
        if (window != null) {
            window.attributes = window.attributes.apply { screenBrightness = AMBIENT_BRIGHTNESS }
        }
        onDispose {
            if (window != null) {
                window.attributes = window.attributes.apply {
                    screenBrightness = previous ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                }
            }
        }
    }

    // Bedside mode is a clock on a nightstand: hide the status and navigation
    // bars (swipe to reveal them temporarily) and put them back on exit.
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        if (controller != null) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    val minutesToBed = ChronoUnit.MINUTES.between(now, ui.bedtime)
    val nearOrPast = !now.isBefore(ui.bedtime.minusMinutes(15))
    val next = ui.plan.nextStep(now)
    val nextWake = SleepPlanEngine.nextWakeInstant(now, ui.settings.wakeTime)
    val minutesToWake = ChronoUnit.MINUTES.between(now, nextWake)
    // Only while the night is under way: before lights-out the bedtime countdown
    // is the number that matters on a nightstand.
    val showWake = ui.settings.morningAnchorEnabled && (ui.acked || minutesToBed < 0)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF070810), Color(0xFF030309), Color(0xFF010104)),
                ),
            ),
    ) {
        IconButton(
            onClick = onExit,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 10.dp, end = 12.dp),
        ) {
            Icon(
                Icons.Outlined.Close,
                contentDescription = stringResource(R.string.ambient_exit),
                tint = TextTertiary,
                modifier = Modifier.size(20.dp),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = stringResource(R.string.ambient_label).uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = TextTertiary,
                letterSpacing = 3.sp,
            )
            Spacer(Modifier.height(10.dp))
            val clockText = MoonbellFormat.time(context, now.toLocalTime())
            // An English 12-hour clock ("9:30 PM") is wider than "21:30"; keep it on one line.
            val compactClock = clockText.length > 5
            Text(
                text = clockText,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = if (compactClock) 84.sp else 112.sp,
                    lineHeight = if (compactClock) 88.sp else 116.sp,
                ),
                color = TextPrimary,
                maxLines = 1,
            )
            Text(
                text = MoonbellFormat.dateLabel(now),
                style = MaterialTheme.typography.bodySmall,
                color = TextTertiary,
            )
            if (battery.percent >= 0) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (battery.charging) {
                        stringResource(R.string.ambient_battery_charging, battery.percent)
                    } else {
                        stringResource(R.string.ambient_battery, battery.percent)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                )
            }
            Spacer(Modifier.height(26.dp))

            when {
                ui.acked -> {
                    Text(
                        text = when {
                            ui.cleanTonight -> stringResource(R.string.ambient_goodnight_clean)
                            ui.settings.cumulativeNights > 0 ->
                                stringResource(R.string.ambient_goodnight, ui.settings.cumulativeNights)
                            else -> stringResource(R.string.home_goodnight_title)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = Success,
                    )
                }
                minutesToBed >= 0 -> Text(
                    text = stringResource(
                        R.string.ambient_countdown,
                        MoonbellFormat.minutesText(context, minutesToBed),
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    color = MoonCream,
                )
                else -> Text(
                    text = stringResource(
                        R.string.ambient_past,
                        MoonbellFormat.minutesText(context, -minutesToBed),
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    color = MoonCream,
                )
            }

            Spacer(Modifier.height(12.dp))
            Text(
                text = if (next != null) {
                    stringResource(
                        R.string.ambient_next,
                        stringResource(next.spec.titleRes),
                        MoonbellFormat.time(context, next.at.toLocalTime()),
                    )
                } else {
                    stringResource(R.string.ambient_ready)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
            )
            if (showWake) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(
                        R.string.ambient_wake,
                        MoonbellFormat.time(context, nextWake.toLocalTime()),
                        MoonbellFormat.minutesText(context, minutesToWake),
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                )
            }
            if (!ui.acked && ui.settings.cumulativeNights > 0) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.home_streak, ui.settings.cumulativeNights),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                )
            }

            if (!ui.acked && nearOrPast) {
                Spacer(Modifier.height(34.dp))
                GradientButton(
                    text = stringResource(R.string.home_im_in_bed),
                    onClick = onAck,
                    modifier = Modifier.widthIn(max = 300.dp).fillMaxWidth(),
                    icon = Icons.Outlined.DarkMode,
                )
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 28.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(if (ui.acked) Success.copy(alpha = 0.6f) else MoonCream.copy(alpha = 0.5f)),
            )
        }
    }
}

private const val AMBIENT_BRIGHTNESS = 0.15f

private data class BatteryState(val percent: Int, val charging: Boolean)

/** Sticky battery broadcast; percent is -1 when the system has no answer. */
private fun readBattery(context: Context): BatteryState {
    val intent = runCatching {
        context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }.getOrNull()
    val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
    val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val percent = if (level >= 0 && scale > 0) (level * 100) / scale else -1
    val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
        status == BatteryManager.BATTERY_STATUS_FULL
    return BatteryState(percent, charging)
}
