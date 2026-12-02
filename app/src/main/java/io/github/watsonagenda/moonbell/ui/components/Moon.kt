package io.github.watsonagenda.moonbell.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.watsonagenda.moonbell.ui.theme.MoonCream
import io.github.watsonagenda.moonbell.ui.theme.MoonWarm
import kotlin.math.PI
import kotlin.math.sin

/**
 * A slowly breathing crescent moon with a soft halo. Drawn as a path difference so it
 * stays crisp at any size.
 */
@Composable
fun CrescentMoon(
    modifier: Modifier = Modifier,
    size: Dp = 112.dp,
) {
    val breath = rememberInfiniteTransition(label = "moon-breath")
    val scale by breath.animateFloat(
        initialValue = 0.985f,
        targetValue = 1.02f,
        animationSpec = infiniteRepeatable(
            tween(6500, easing = FastOutSlowInEasing),
            RepeatMode.Reverse,
        ),
        label = "scale",
    )
    val halo by breath.animateFloat(
        initialValue = 0.28f,
        targetValue = 0.42f,
        animationSpec = infiniteRepeatable(
            tween(6500, easing = FastOutSlowInEasing),
            RepeatMode.Reverse,
        ),
        label = "halo",
    )

    Canvas(
        modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
    ) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val r = this.size.minDimension / 2f

        // Halo
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    MoonCream.copy(alpha = halo),
                    MoonCream.copy(alpha = halo * 0.25f),
                    Color.Transparent,
                ),
                center = center,
                radius = r,
            ),
            radius = r,
            center = center,
        )

        // Crescent = big disc minus an offset disc
        val moonPath = Path().apply {
            addOval(Rect(center = center, radius = r * 0.56f))
        }
        val bite = Path().apply {
            addOval(
                Rect(
                    center = Offset(center.x + r * 0.30f, center.y - r * 0.16f),
                    radius = r * 0.50f,
                ),
            )
        }
        val crescent = Path().apply {
            op(moonPath, bite, PathOperation.Difference)
        }
        drawPath(
            path = crescent,
            brush = Brush.linearGradient(
                colors = listOf(MoonCream, MoonWarm),
                start = Offset(center.x - r * 0.6f, center.y - r * 0.6f),
                end = Offset(center.x + r * 0.5f, center.y + r * 0.6f),
            ),
        )

        // A faint inner glow along the crescent's belly
        drawPath(
            path = crescent,
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.10f), Color.Transparent),
                center = Offset(center.x - r * 0.15f, center.y - r * 0.1f),
                radius = r * 0.55f,
            ),
        )
    }
}

/** Decorative orbit ring that suggests the nightly cycle. */
@Composable
fun MoonOrbit(
    modifier: Modifier = Modifier,
    size: Dp = 260.dp,
    rotation: Float = -18f,
) {
    val transition = rememberInfiniteTransition(label = "orbit")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(30_000), RepeatMode.Restart),
        label = "phase",
    )
    Canvas(modifier.size(size)) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val radius = this.size.minDimension / 2f * 0.92f
        drawCircle(
            color = Color.White.copy(alpha = 0.10f),
            radius = radius,
            center = center,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx()),
        )
        val angle = rotation * (PI.toFloat() / 180f) + phase
        val dot = Offset(
            center.x + radius * kotlin.math.cos(angle),
            center.y + radius * sin(angle),
        )
        drawCircle(
            color = MoonCream.copy(alpha = 0.65f),
            radius = 2.5.dp.toPx(),
            center = dot,
        )
    }
}
