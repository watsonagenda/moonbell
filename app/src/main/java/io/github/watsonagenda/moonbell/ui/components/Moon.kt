package io.github.watsonagenda.moonbell.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import kotlinx.coroutines.delay

/**
 * A slowly breathing crescent moon with a soft halo. Drawn as a path difference so it
 * stays crisp at any size.
 */
@Composable
fun CrescentMoon(
    modifier: Modifier = Modifier,
    size: Dp = 112.dp,
) {
    // The breath runs only while the app is at least STARTED; otherwise it keeps
    // the draw phase ticking at 60fps with the screen on but idle all night.
    val visible = rememberLifecycleStarted()
    val breath = remember { Animatable(0.985f) }
    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        // Same 6500ms FastOutSlowIn reverse cadence as the infinite transition it
        // replaces; the loop just stops instead of running while not visible.
        breath.animateTo(1.02f, tween(6500, easing = FastOutSlowInEasing))
        while (true) {
            breath.animateTo(0.985f, tween(6500, easing = FastOutSlowInEasing))
            breath.animateTo(1.02f, tween(6500, easing = FastOutSlowInEasing))
        }
    }

    Canvas(
        modifier
            .size(size)
            .graphicsLayer {
                val scale = breath.value
                scaleX = scale
                scaleY = scale
            },
    ) {
        // halo is affine in the breath value, matching the previously synced pair.
        val halo = 0.28f + (breath.value - 0.985f) / 0.035f * 0.14f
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
    // Same 30s lap along the old tween's FastOutSlowIn curve, but sampled from
    // the clock once per second (AuroraBackground's cadence) and only while the
    // app is at least STARTED, so the draw phase ticks 60 times a minute instead
    // of at 60fps all night.
    val visible = rememberLifecycleStarted()
    var phase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(visible) {
        while (visible) {
            val fraction = System.nanoTime() % 30_000_000_000L / 30_000_000_000f
            phase = FastOutSlowInEasing.transform(fraction) * (2 * PI).toFloat()
            delay(1_000)
        }
    }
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
