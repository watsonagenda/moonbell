package io.github.watsonagenda.moonbell.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalConfiguration
import java.util.Locale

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
    // Display and headline styles get their serif per locale: Instrument Serif has
    // no CJK glyphs, so a Chinese UI would otherwise render serif English
    // headlines next to sans Chinese ones.
    val locales = LocalConfiguration.current.locales
    val localeTag = (locales.takeIf { it.size() > 0 }?.get(0) ?: Locale.getDefault()).toLanguageTag()
    val typography = remember(localeTag) { moonbellTypography(localeTag) }
    MaterialTheme(
        colorScheme = MoonbellColorScheme,
        typography = typography,
        shapes = MoonbellShapes,
        content = content,
    )
}
