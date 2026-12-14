package io.github.watsonagenda.moonbell

import io.github.watsonagenda.moonbell.ui.theme.SerifFamily
import io.github.watsonagenda.moonbell.ui.theme.displaySerifFor
import io.github.watsonagenda.moonbell.ui.theme.moonbellTypography
import androidx.compose.ui.text.font.FontFamily
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test

class DisplaySerifTest {

    @Test
    fun `chinese locales use the platform serif, not the latin one`() {
        // Instrument Serif has no CJK glyphs; without this the Chinese headline
        // falls through to the platform sans face while English stays serif.
        val zh = displaySerifFor("zh-Hans-CN")
        val en = displaySerifFor("en-US")
        assertNotSame(en, zh)
        assertEquals(FontFamily.Serif, zh)
        assertEquals(SerifFamily, en)
    }

    @Test
    fun `latin locales keep the bundled display serif`() {
        assertEquals(SerifFamily, displaySerifFor("en-US"))
        assertEquals(SerifFamily, displaySerifFor("fr-FR"))
        // Japanese still draws through the bundled face plus the platform fallback,
        // which is what the app has always done; no serif switch is claimed there.
        assertEquals(SerifFamily, displaySerifFor("ja-JP"))
    }

    @Test
    fun `a chinese locale does not silently reuse the latin typography`() {
        val zh = moonbellTypography("zh-Hans-CN")
        val en = moonbellTypography("en-US")

        assertNotSame(en.displayLarge.fontFamily, zh.displayLarge.fontFamily)
        assertNotSame(en.headlineLarge.fontFamily, zh.headlineLarge.fontFamily)
    }

    @Test
    fun `body text keeps the sans family on every locale`() {
        listOf("zh-Hans-CN", "en-US").forEach { tag ->
            val typography = moonbellTypography(tag)
            assertEquals(typography.bodyLarge.fontFamily, typography.bodyMedium.fontFamily)
            assertNotSame(typography.bodyLarge.fontFamily, typography.displayLarge.fontFamily)
        }
    }

    @Test
    fun `locale tag parsing is prefix based so regional variants all match`() {
        listOf("zh", "zh-CN", "zh-Hans", "zh-Hant-HK").forEach { tag ->
            assertEquals(FontFamily.Serif, displaySerifFor(tag))
        }
    }
}
