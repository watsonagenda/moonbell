package io.github.watsonagenda.moonbell.domain

import java.time.LocalDate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PullBackGateTest {

    private val night = LocalDate.of(2026, 12, 7)
    private val thresholdMs = PullBackGate.THRESHOLD_MINUTES * 60_000L

    @Test
    fun `due only after forty five minutes and once per night`() {
        assertFalse(PullBackGate.due(thresholdMs - 1, 0L, night, enabled = true))
        assertTrue(PullBackGate.due(thresholdMs, 0L, night, enabled = true))
        assertFalse(PullBackGate.due(thresholdMs, night.toEpochDay(), night, enabled = true))
        assertFalse(PullBackGate.due(thresholdMs, 0L, night, enabled = false))
    }

    @Test
    fun `a new night re-arms the pull-back`() {
        val lastNight = night.minusDays(1).toEpochDay()
        assertTrue(PullBackGate.due(thresholdMs, lastNight, night, enabled = true))
    }
}
