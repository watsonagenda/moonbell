package io.github.watsonagenda.moonbell

import io.github.watsonagenda.moonbell.domain.CumulativeNights
import org.junit.Assert.assertEquals
import org.junit.Test

class CumulativeNightsTest {

    @Test
    fun `first ever confirmation counts one`() {
        assertEquals(1, CumulativeNights.afterConfirmation(priorCount = 0, priorLogSize = 0))
    }

    @Test
    fun `migration seeds from the log plus tonight`() {
        assertEquals(11, CumulativeNights.afterConfirmation(priorCount = 0, priorLogSize = 10))
    }

    @Test
    fun `subsequent confirmations only grow`() {
        assertEquals(12, CumulativeNights.afterConfirmation(priorCount = 11, priorLogSize = 10))
    }

    @Test
    fun `a gap never resets the cumulative — log trimming is irrelevant`() {
        assertEquals(13, CumulativeNights.afterConfirmation(priorCount = 12, priorLogSize = 3))
    }
}
