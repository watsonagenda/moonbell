package io.github.watsonagenda.moonbell

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontFamily
import io.github.watsonagenda.moonbell.ui.theme.CjkSerifFamily
import io.github.watsonagenda.moonbell.ui.theme.SansFamily
import io.github.watsonagenda.moonbell.ui.theme.SerifFamily
import io.github.watsonagenda.moonbell.ui.theme.moonbellTypographyFor
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * The real theme delegates to this mapping. Keep the test on its output rather
 * than on a helper that production could accidentally stop calling.
 */
class DisplaySerifLocaleTest {

    @Test
    fun `chinese display roles use the bundled cjk serif`() {
        val typography = moonbellTypographyFor("zh")

        assertDisplayRoles(typography, CjkSerifFamily)
        assertSame(SansFamily, typography.bodyLarge.fontFamily)
        assertSame(SansFamily, typography.titleLarge.fontFamily)
    }

    @Test
    fun `other languages keep the instrument serif`() {
        listOf("en", "ja", "").forEach { language ->
            assertDisplayRoles(moonbellTypographyFor(language), SerifFamily)
        }
    }

    private fun assertDisplayRoles(typography: Typography, expected: FontFamily) {
        assertSame(expected, typography.displayLarge.fontFamily)
        assertSame(expected, typography.displayMedium.fontFamily)
        assertSame(expected, typography.displaySmall.fontFamily)
        assertSame(expected, typography.headlineLarge.fontFamily)
        assertSame(expected, typography.headlineMedium.fontFamily)
    }
}
