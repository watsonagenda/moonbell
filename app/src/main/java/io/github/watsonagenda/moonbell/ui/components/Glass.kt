package io.github.watsonagenda.moonbell.ui.components

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.hazeGlass
import io.github.watsonagenda.moonbell.ui.theme.GlassBorderBottom
import io.github.watsonagenda.moonbell.ui.theme.GlassBorderTop
import io.github.watsonagenda.moonbell.ui.theme.GlassFill

/**
 * The house style: a quiet translucent slab with a specular sheen and a gradient rim.
 *
 * When a [hazeState] is passed (and the device runs Android 12+), the panel switches to
 * Haze's real refraction glass over the aurora. Everything else keeps the cheap,
 * dependency-free fallback so long lists stay smooth and old devices still look designed.
 */
@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(28.dp),
    fill: Color = GlassFill,
    borderColors: List<Color> = listOf(GlassBorderTop, GlassBorderBottom),
    hazeState: HazeState? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val surface = if (hazeState != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        // A dark "smoked night glass" rather than Haze's daylight default: the aurora
        // stays visible through the blur, but the slab stays in the night palette.
        val style = remember(shape) {
            GlassStyle.clear.then {
                tint(Color.White.copy(alpha = 0.035f))
                backgroundColor(Color(0xFF0A0C18).copy(alpha = 0.82f))
                shape(shape)
                alpha(0.92f)
                whitePoint(0.32f)
                ambientResponse(0.10f)
                specularIntensity(0.30f)
                contrast(0.05f)
            }
        }
        Modifier.hazeGlass(
            input = HazeInput.Sources(hazeState),
            style = style,
        )
    } else {
        Modifier.background(fill)
    }
    Box(
        modifier
            .clip(shape)
            .then(surface)
            .border(BorderStroke(1.dp, Brush.linearGradient(borderColors)), shape),
    ) {
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.White.copy(alpha = 0.055f),
                        0.32f to Color.Transparent,
                    ),
                ),
        )
        content()
    }
}
