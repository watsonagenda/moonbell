package io.github.watsonagenda.moonbell.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import io.github.watsonagenda.moonbell.ui.theme.AuroraBlue
import io.github.watsonagenda.moonbell.ui.theme.AuroraTeal
import io.github.watsonagenda.moonbell.ui.theme.AuroraViolet
import io.github.watsonagenda.moonbell.ui.theme.NightBase
import io.github.watsonagenda.moonbell.ui.theme.NightDeep
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class Star(val x: Float, val y: Float, val radius: Float, val phase: Float, val speed: Float)

/**
 * Slow-drifting aurora over a night-sky base, with a quiet field of twinkling stars.
 * Everything is drawn procedurally: no bitmaps, no shaders, API 26 friendly.
 */
@Composable
fun AuroraBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val drift = rememberInfiniteTransition(label = "aurora-drift")
    val driftT by drift.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(90_000, easing = LinearEasing)),
        label = "drift",
    )
    val twinkle = rememberInfiniteTransition(label = "star-twinkle")
    val twinkleT by twinkle.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(9_000, easing = LinearEasing)),
        label = "twinkle",
    )
    val stars = remember {
        val random = Random(7)
        List(64) {
            Star(
                x = random.nextFloat(),
                y = random.nextFloat() * 0.8f,
                radius = 0.6f + random.nextFloat() * 1.3f,
                phase = random.nextFloat() * (2 * PI).toFloat(),
                speed = 0.6f + random.nextFloat() * 1.6f,
            )
        }
    }

    Box(modifier = modifier.background(NightBase)) {
        Canvas(Modifier.fillMaxSize()) {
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
                    x = size.width * (0.82f + 0.06f * sin(driftT)),
                    y = size.height * (0.16f + 0.05f * cos(driftT * 0.9f)),
                ),
                radius = size.minDimension * 0.75f,
                color = AuroraViolet,
            )
            drawAuroraBlob(
                center = Offset(
                    x = size.width * (0.12f + 0.05f * cos(driftT * 0.8f)),
                    y = size.height * (0.62f + 0.06f * sin(driftT * 1.1f)),
                ),
                radius = size.minDimension * 0.85f,
                color = AuroraTeal,
                alpha = 0.20f,
            )
            drawAuroraBlob(
                center = Offset(
                    x = size.width * (0.55f + 0.08f * sin(driftT * 0.7f + 1.3f)),
                    y = size.height * (0.98f),
                ),
                radius = size.minDimension * 0.9f,
                color = AuroraBlue,
                alpha = 0.16f,
            )
            // Star field
            for (star in stars) {
                val alpha = 0.10f + 0.30f * (0.5f + 0.5f * sin(twinkleT * star.speed + star.phase))
                drawCircle(
                    color = Color.White.copy(alpha = alpha),
                    radius = star.radius,
                    center = Offset(star.x * size.width, star.y * size.height),
                )
            }
            // Vignette to let glass edges glow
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
