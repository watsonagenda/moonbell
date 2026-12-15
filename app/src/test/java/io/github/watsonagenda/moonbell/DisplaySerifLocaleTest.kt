package io.github.watsonagenda.moonbell

import io.github.watsonagenda.moonbell.ui.theme.CjkSerifFamily
import io.github.watsonagenda.moonbell.ui.theme.SerifFamily
import io.github.watsonagenda.moonbell.ui.theme.displaySerifFamily
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * The display serif must follow the script: Chinese gets the bundled Noto Serif
 * SC subset, every other language keeps Instrument Serif. This holds the decision
 * so a refactor cannot quietly drop the Chinese face again.
 */
class DisplaySerifLocaleTest {

    @Test
    fun `chinese uses the bundled cjk serif`() {
        assertSame(CjkSerifFamily, displaySerifFamily("zh"))
    }

    @Test
    fun `other languages keep instrument serif`() {
        assertSame(SerifFamily, displaySerifFamily("en"))
        assertSame(SerifFamily, displaySerifFamily("ja"))
        assertSame(SerifFamily, displaySerifFamily(""))
    }
}
