package io.github.watsonagenda.moonbell.wear

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class WearMainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MoonbellWearTheme {
                WearHome()
            }
        }
    }
}

@Composable
private fun MoonbellWearTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFF8B7CF6),
            onPrimary = Color(0xFF0B0A18),
            background = Color(0xFF05060E),
            onBackground = Color(0xFFF5F3FF),
            surface = Color(0xFF111326),
            onSurface = Color(0xFFF5F3FF),
        ),
        content = content,
    )
}

@Composable
private fun WearHome() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf(WearStateStore.load(context)) }
    var status by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(300)
        withContext(Dispatchers.IO) { WearMessenger.requestState(context) }
        var ticks = 0
        while (true) {
            delay(5_000)
            state = WearStateStore.load(context)
            ticks += 1
            // If the phone was asleep or the app had just started, ask again.
            if (ticks % 12 == 0) {
                withContext(Dispatchers.IO) { WearMessenger.requestState(context) }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0B0E1E), Color(0xFF05060E), Color(0xFF04040B)),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = context.getString(R.string.app_name),
                fontSize = 11.sp,
                letterSpacing = 2.sp,
                color = Color(0xFFA9A5CC),
            )
            Spacer(Modifier.height(6.dp))

            if (state.hasData) {
                Text(
                    text = state.bedtime.ifBlank { "--:--" },
                    fontSize = 38.sp,
                    fontWeight = FontWeight.Light,
                    color = Color(0xFFF5F3FF),
                )
                Text(
                    text = countdownText(state, context),
                    fontSize = 12.sp,
                    color = Color(0xFFF7E8C2),
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = context.getString(R.string.wear_home_next),
                    fontSize = 9.sp,
                    letterSpacing = 1.sp,
                    color = Color(0xFF6E6A93),
                )
                Text(
                    text = state.nextTitle.ifBlank { context.getString(R.string.wear_home_get_into_bed) },
                    fontSize = 14.sp,
                    color = Color(0xFFF5F3FF),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                )
                if (state.nextTime.isNotBlank()) {
                    Text(
                        text = state.nextTime,
                        fontSize = 11.sp,
                        color = Color(0xFF6E6A93),
                    )
                }
            } else {
                Text(
                    text = context.getString(R.string.wear_home_syncing),
                    fontSize = 22.sp,
                    color = Color(0xFFF5F3FF),
                )
                Text(
                    text = context.getString(R.string.wear_home_open_phone),
                    fontSize = 12.sp,
                    color = Color(0xFFA9A5CC),
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(Modifier.height(12.dp))

            if (state.acked) {
                Text(
                    text = if (state.cumulativeNights > 0) context.getString(R.string.tile_acked_streak, state.cumulativeNights) else context.getString(R.string.tile_acked),
                    fontSize = 12.sp,
                    color = Color(0xFF69E6B1),
                    textAlign = TextAlign.Center,
                )
            } else {
                val minutesToBed = if (state.bedtimeEpochMs > 0L) {
                    (state.bedtimeEpochMs - System.currentTimeMillis()) / 60_000L
                } else {
                    0L
                }
                val canConfirm = state.bedtimeEpochMs <= 0L || minutesToBed <= 180L
                if (canConfirm) {
                    Button(
                        onClick = {
                            if (sending) return@Button
                            sending = true
                            status = context.getString(R.string.wear_home_sending)
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    WearMessenger.confirmInBed(context) { sent ->
                                        sending = false
                                        status = if (sent > 0) context.getString(R.string.wear_home_confirm_sent) else context.getString(R.string.wear_home_not_connected)
                                    }
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth(0.8f)
                            .height(44.dp),
                        enabled = !sending,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF8B7CF6),
                            contentColor = Color(0xFF0B0A18),
                        ),
                    ) {
                        Text(
                            text = if (sending) context.getString(R.string.wear_home_sending) else context.getString(R.string.wear_home_confirm_bed),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                } else {
                    Text(
                        text = context.getString(R.string.wear_home_too_early),
                        fontSize = 12.sp,
                        color = Color(0xFFA9A5CC),
                        textAlign = TextAlign.Center,
                    )
                }
            }

            if (status.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = status,
                    fontSize = 9.sp,
                    color = Color(0xFF6E6A93),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

private fun countdownText(state: WearState, context: Context): String {
    if (state.acked) return context.getString(R.string.wear_home_acked)
    if (state.bedtimeEpochMs <= 0L) return ""
    val minutes = ((state.bedtimeEpochMs - System.currentTimeMillis()) / 60_000L).toInt()
    return when {
        minutes > 60 -> context.getString(R.string.wear_home_countdown_hm, minutes / 60, minutes % 60)
        minutes > 0 -> context.getString(R.string.wear_home_countdown_m, minutes)
        else -> context.getString(R.string.wear_home_past_m, -minutes)
    }
}
