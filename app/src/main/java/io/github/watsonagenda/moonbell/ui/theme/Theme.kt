package io.github.watsonagenda.moonbell.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val MoonbellColorScheme = darkColorScheme(
    primary = AuroraViolet,
    onPrimary = TextOnAccent,
    primaryContainer = NightIndigo,
    onPrimaryContainer = TextPrimary,
    secondary = AuroraTeal,
    onSecondary = TextOnAccent,
    tertiary = AuroraRose,
    background = NightBase,
    onBackground = TextPrimary,
    surface = NightDeep,
    onSurface = TextPrimary,
    surfaceVariant = NightIndigo,
    onSurfaceVariant = TextSecondary,
    outline = Color(0x33FFFFFF),
    outlineVariant = Color(0x1AFFFFFF),
    error = Danger,
)

val MoonbellShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

@Composable
fun MoonbellTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MoonbellColorScheme,
        typography = moonbellTypography(),
        shapes = MoonbellShapes,
        content = content,
    )
}
