package io.github.watsonagenda.moonbell.ui.screens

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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.watsonagenda.moonbell.R
import io.github.watsonagenda.moonbell.MoonbellApp
import io.github.watsonagenda.moonbell.ui.MoonbellFormat
import io.github.watsonagenda.moonbell.ui.components.AuroraBackground
import io.github.watsonagenda.moonbell.ui.components.CrescentMoon
import io.github.watsonagenda.moonbell.ui.theme.MoonCream
import io.github.watsonagenda.moonbell.ui.theme.TextPrimary
import io.github.watsonagenda.moonbell.ui.theme.TextSecondary
import io.github.watsonagenda.moonbell.ui.theme.TextTertiary
import java.time.LocalTime

/**
 * The strict-mode landing screen: shown over the lock screen by the bedtime
 * notification. Going back to bed is a deliberate press-and-hold, never a tap.
 * Also reachable as a debug-only preview route for CI screenshots.
 */
@Composable
fun BedtimePreviewScreen() {
    val context = LocalContext.current
    val repository = (context.applicationContext as MoonbellApp).container.settingsRepository
    val settings by repository.settings.collectAsState(initial = null)
    BedtimeScreen(
        bedtime = settings?.bedtime ?: LocalTime.of(21, 30),
        onConfirm = {},
    )
}

@Composable
fun BedtimeScreen(
    bedtime: LocalTime,
    onConfirm: () -> Unit,
) {
    val context = LocalContext.current
    val holdLabel = stringResource(R.string.bedtime_screen_hold)
    val doneLabel = stringResource(R.string.bedtime_screen_done)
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
            Spacer(Modifier.height(28.dp))
            Column(
                modifier = Modifier
                    .semantics(mergeDescendants = true) {
                        role = Role.Button
                        // Speak the live state instead of pinning one label:
                        // during the hold the control is no longer "hold to
                        // confirm", and leaving the old text would tell a
                        // screen-reader user the press did nothing.
                        stateDescription = if (pressing) {
                            doneLabel
                        } else {
                            holdLabel
                        }
                        onClick(label = holdLabel) {
                            onConfirm()
                            true
                        }
                    }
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
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier.size(244.dp),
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
                Spacer(Modifier.height(12.dp))
                Text(
                    text = if (pressing) doneLabel else holdLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (pressing) MoonCream else TextSecondary,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.bedtime_screen_hold_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                )
            }
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.height(24.dp))
        }
    }
}
