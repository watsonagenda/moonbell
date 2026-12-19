package io.github.watsonagenda.moonbell

import io.github.watsonagenda.moonbell.domain.WindDownProtocol
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WindDownProtocolLiteTest {

    @Test
    fun `lite start uses the four-step intervention ladder plus caffeine cutoff`() {
        assertEquals(
            setOf("caffeine_cutoff", "work_shutdown", "phone_away", "paper_book", "lights_out"),
            WindDownProtocol.liteKeys,
        )
    }

    @Test
    fun `lite default disables every other step not in the new ladder`() {
        val disabled = WindDownProtocol.defaultDisabledKeys()
        assertEquals(WindDownProtocol.steps.size - WindDownProtocol.liteKeys.size, disabled.size)
        assertTrue(disabled.containsAll(setOf("dinner", "exercise_cutoff", "dim_lights", "warm_shower", "bedroom_mode", "brain_dump")))
        assertTrue(disabled.none { it in WindDownProtocol.liteKeys })
    }
}
