package io.github.watsonagenda.moonbell

import androidx.compose.ui.graphics.Color
import io.github.watsonagenda.moonbell.ui.theme.AuroraBlue
import io.github.watsonagenda.moonbell.ui.theme.AuroraTeal
import io.github.watsonagenda.moonbell.ui.theme.AuroraViolet
import io.github.watsonagenda.moonbell.ui.theme.NightBase
import io.github.watsonagenda.moonbell.ui.theme.NightDeep
import io.github.watsonagenda.moonbell.ui.theme.TextPrimary
import io.github.watsonagenda.moonbell.ui.theme.TextSecondary
import io.github.watsonagenda.moonbell.ui.theme.TextTertiary
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class ColorContrastTest {

    private fun luminance(color: Color): Float {
        fun channel(value: Float): Float =
            if (value <= 0.03928f) value / 12.92f
            else ((value + 0.055f) / 1.055f).pow(2.4f)

        return 0.2126f * channel(color.red) +
            0.7152f * channel(color.green) +
            0.0722f * channel(color.blue)
    }

    private fun contrast(foreground: Color, background: Color): Float {
        val lighter = maxOf(luminance(foreground), luminance(background))
        val darker = minOf(luminance(foreground), luminance(background))
        return (lighter + 0.05f) / (darker + 0.05f)
    }

    private fun composite(base: Color, overlay: Color, alpha: Float): Color = Color(
        red = base.red * (1 - alpha) + overlay.red * alpha,
        green = base.green * (1 - alpha) + overlay.green * alpha,
        blue = base.blue * (1 - alpha) + overlay.blue * alpha,
        alpha = 1f,
    )

    private fun hardestGlassBackground(): Color {
        val auroras = listOf(
            AuroraViolet to 0.30f,
            AuroraTeal to 0.20f,
            AuroraBlue to 0.16f,
        )
        return auroras
            .map { (overlay, alpha) ->
                composite(NightBase, overlay, alpha).let { composite(it, Color.White, 0.07f) }
            }
            .maxByOrNull { luminance(it) }!!
    }

    @Test
    fun `tertiary text meets AA on real backgrounds`() {
        val tertiary = TextTertiary
        assertTrue(contrast(tertiary, NightBase) >= 4.5f)
        assertTrue(contrast(tertiary, NightDeep) >= 4.5f)
        assertTrue(contrast(tertiary, hardestGlassBackground()) >= 4.5f)
    }

    @Test
    fun `secondary text meets AA on real backgrounds`() {
        val secondary = TextSecondary
        assertTrue(contrast(secondary, NightBase) >= 4.5f)
        assertTrue(contrast(secondary, NightDeep) >= 4.5f)
        assertTrue(contrast(secondary, hardestGlassBackground()) >= 4.5f)
    }

    @Test
    fun `text hierarchy keeps decreasing luminance`() {
        assertTrue(luminance(TextPrimary) > luminance(TextSecondary))
        assertTrue(luminance(TextSecondary) > luminance(TextTertiary))
    }
}
