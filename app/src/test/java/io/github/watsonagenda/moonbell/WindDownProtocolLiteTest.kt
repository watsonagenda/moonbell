package io.github.watsonagenda.moonbell

import io.github.watsonagenda.moonbell.domain.EvidenceStrength
import io.github.watsonagenda.moonbell.domain.WindDownProtocol
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WindDownProtocolLiteTest {

    @Test
    fun `lite start keeps only four steps`() {
        assertEquals(
            setOf("caffeine_cutoff", "phone_away", "paper_book", "lights_out"),
            WindDownProtocol.liteKeys,
        )
    }

    @Test
    fun `lite default disables every other step including weak ones`() {
        val disabled = WindDownProtocol.defaultDisabledKeys()
        val weakKeys = WindDownProtocol.steps
            .filter { it.strength == EvidenceStrength.WEAK }
            .map { it.key }
            .toSet()

        assertEquals(WindDownProtocol.steps.size - WindDownProtocol.liteKeys.size, disabled.size)
        assertTrue(disabled.containsAll(weakKeys))
        assertTrue(disabled.none { it in WindDownProtocol.liteKeys })
    }
}
