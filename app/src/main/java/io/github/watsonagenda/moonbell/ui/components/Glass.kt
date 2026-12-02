package io.github.watsonagenda.moonbell.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import io.github.watsonagenda.moonbell.ui.theme.GlassBorderBottom
import io.github.watsonagenda.moonbell.ui.theme.GlassBorderTop
import io.github.watsonagenda.moonbell.ui.theme.GlassFill

/**
 * The house style: a quiet translucent slab with a specular sheen and a gradient rim.
 * Deliberately dependency-free so it renders identically on every API level; the
 * backdrop-blur upgrade slots in behind this same signature.
 */
@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(28.dp),
    fill: Color = GlassFill,
    borderColors: List<Color> = listOf(GlassBorderTop, GlassBorderBottom),
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier
            .clip(shape)
            .background(fill)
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
