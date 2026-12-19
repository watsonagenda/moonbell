package io.github.watsonagenda.moonbell

import io.github.watsonagenda.moonbell.domain.WindDownProtocol
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingLadderTest {
    @Test
    fun `default protocol includes the T-90 work shutdown step`() {
        assertTrue("work_shutdown" in WindDownProtocol.liteKeys)
    }

    @Test
    fun `ladder promise uses the actual wind-down start`() {
        assertEquals("20:00", WindDownProtocol.ladderCopy(LocalTime.of(21, 30)))
    }

    @Test
    fun `ladder promise rolls back across midnight`() {
        assertEquals(
            "23:00",
            WindDownProtocol.ladderCopy(LocalTime.of(0, 30)),
        )
    }
}
