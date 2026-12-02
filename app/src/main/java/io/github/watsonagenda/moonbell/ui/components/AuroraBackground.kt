package io.github.watsonagenda.moonbell.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import io.github.watsonagenda.moonbell.ui.theme.AuroraBlue
import io.github.watsonagenda.moonbell.ui.theme.AuroraTeal
import io.github.watsonagenda.moonbell.ui.theme.AuroraViolet
import io.github.watsonagenda.moonbell.ui.theme.NightBase
import io.github.watsonagenda.moonbell.ui.theme.NightDeep
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay

private data class Star(val x: Float, val y: Float, val radius: Float, val phase: Float, val speed: Float)

private const val TWO_PI = (2 * PI).toFloat()

/**
 * Slow-drifting aurora over a night-sky base, with a quiet field of stars.
 *
 * Deliberately stepped at ~1 Hz instead of 60 fps: it stays calm, barely touches the
 * battery, and lets Haze cache the blurred backdrop behind the glass surfaces.
 * When [hazeState] is supplied the aurora canvas registers itself as a Haze source.
 */
@Composable
fun AuroraBackground(
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    var phase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(900)
            phase = (phase + 0.014f) % TWO_PI
        }
    }
    val stars = remember {
        val random = Random(7)
        List(64) {
            Star(
                x = random.nextFloat(),
                y = random.nextFloat() * 0.8f,
                radius = 0.6f + random.nextFloat() * 1.3f,
                phase = random.nextFloat() * TWO_PI,
                speed = 0.6f + random.nextFloat() * 1.6f,
            )
        }
    }

    Box(modifier = modifier.background(NightBase)) {
        Canvas(
            Modifier
                .fillMaxSize()
                .then(if (hazeState != null) Modifier.hazeSource(hazeState) else Modifier),
        ) {
            val drift = phase
            val twinkle = phase * 5f
            drawRect(
                brush = Brush.verticalGradient(
                    0f to NightDeep,
                    0.45f to NightBase,
                    1f to Color(0xFF04040B),
                ),
                size = size,
            )
            drawAuroraBlob(
                center = Offset(
                    x = size.width * (0.82f + 0.06f * sin(drift)),
                    y = size.height * (0.16f + 0.05f * cos(drift * 0.9f)),
                ),
                radius = size.minDimension * 0.75f,
                color = AuroraViolet,
            )
            drawAuroraBlob(
                center = Offset(
                    x = size.width * (0.12f + 0.05f * cos(drift * 0.8f)),
                    y = size.height * (0.62f + 0.06f * sin(drift * 1.1f)),
                ),
                radius = size.minDimension * 0.85f,
                color = AuroraTeal,
                alpha = 0.20f,
            )
            drawAuroraBlob(
                center = Offset(
                    x = size.width * (0.55f + 0.08f * sin(drift * 0.7f + 1.3f)),
                    y = size.height * 0.98f,
                ),
                radius = size.minDimension * 0.9f,
                color = AuroraBlue,
                alpha = 0.16f,
            )
            for (star in stars) {
                val alpha = 0.10f + 0.30f * (0.5f + 0.5f * sin(twinkle * star.speed + star.phase))
                drawCircle(
                    color = Color.White.copy(alpha = alpha),
                    radius = star.radius,
                    center = Offset(star.x * size.width, star.y * size.height),
                )
            }
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, Color(0x66030309)),
                    center = Offset(size.width / 2f, size.height * 0.42f),
                    radius = size.maxDimension * 0.75f,
                ),
                size = Size(size.width, size.height),
            )
        }
        content()
    }
}

private fun DrawScope.drawAuroraBlob(
    center: Offset,
    radius: Float,
    color: Color,
    alpha: Float = 0.30f,
) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                color.copy(alpha = alpha),
                color.copy(alpha = alpha * 0.35f),
                Color.Transparent,
            ),
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
    )
}
