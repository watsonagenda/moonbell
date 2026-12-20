package io.github.watsonagenda.moonbell.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.watsonagenda.moonbell.R
import io.github.watsonagenda.moonbell.ui.theme.MoonCream
import io.github.watsonagenda.moonbell.ui.theme.TextPrimary
import io.github.watsonagenda.moonbell.ui.theme.TextSecondary
import io.github.watsonagenda.moonbell.ui.theme.TextTertiary
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private const val REST_SECONDS = 20
private const val BREATH_SECONDS = 4

/**
 * A single task with one way out. The ring drains while time passes; breathing
 * is optional and replaces the countdown with four slow cycles, not another
 * nested flow.
 */
@Composable
fun DayCareRestScreen(onDone: () -> Unit) {
    var secondsLeft by remember { mutableIntStateOf(REST_SECONDS) }
    var breathing by remember { mutableStateOf(false) }
    var breathCount by remember { mutableIntStateOf(0) }
    var breathFraction by remember { mutableFloatStateOf(1f) }

    if (!breathing) {
        LaunchedEffect(Unit) {
            while (secondsLeft > 0) {
                delay(1_000)
                secondsLeft--
            }
        }
    } else {
        LaunchedEffect(Unit) {
            while (breathCount < BREATH_SECONDS) {
                breathFraction = 0f
                for (phase in 0 until 8) {
                    breathFraction = phase / 8f
                    delay(1_000)
                }
                breathCount++
            }
        }
    }
    val progress by animateFloatAsState(
        targetValue = if (breathing) {
            1f - breathFraction
        } else {
            secondsLeft / REST_SECONDS.toFloat()
        },
        animationSpec = tween(durationMillis = 1_000, easing = LinearEasing),
        label = "eye-rest-ring",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.day_rest_title),
            style = MaterialTheme.typography.headlineMedium,
            color = TextPrimary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.day_rest_instruction),
            style = MaterialTheme.typography.bodyLarge,
            color = TextSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(36.dp))
        Box(contentAlignment = Alignment.Center) {
            RestRing(progress)
            Text(
                text = if (breathing) {
                    stringResource(R.string.day_rest_breath_count, breathCount)
                } else {
                    secondsLeft.toString()
                },
                style = MaterialTheme.typography.displayMedium,
                color = MoonCream,
            )
        }
        Spacer(Modifier.height(36.dp))
        if (breathing && breathCount < BREATH_SECONDS) {
            Text(
                text = stringResource(R.string.day_rest_breath_now),
                style = MaterialTheme.typography.labelMedium,
                color = TextTertiary,
            )
        } else if (!breathing) {
            Text(
                text = stringResource(R.string.day_rest_optional),
                style = MaterialTheme.typography.labelMedium,
                color = TextTertiary,
            )
        }
        Spacer(Modifier.height(24.dp))
        val buttonAction: () -> Unit = if (breathing) {
            onDone
        } else {
            { breathing = true }
        }
        Button(onClick = buttonAction) {
            Text(
                text = stringResource(
                    if (breathing) R.string.day_rest_done else R.string.day_rest_breathe,
                ),
                fontSize = 16.sp,
            )
        }
    }
}

@Composable
private fun RestRing(progress: Float) {
    Canvas(Modifier.size(220.dp)) {
        val stroke = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
        drawCircle(
            color = Color.White.copy(alpha = 0.10f),
            style = stroke,
        )
        drawArc(
            color = MoonCream,
            startAngle = -90f,
            sweepAngle = 360f * progress.coerceIn(0f, 1f),
            useCenter = false,
            style = stroke,
            size = size,
            topLeft = Offset.Zero,
        )
    }
}