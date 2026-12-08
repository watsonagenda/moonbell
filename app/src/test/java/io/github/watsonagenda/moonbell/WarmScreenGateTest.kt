package io.github.watsonagenda.moonbell.domain

import java.time.LocalDate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WarmScreenGateTest {

    private val night = LocalDate.of(2026, 12, 8)

    @Test
    fun `due only when night mode is off or unreadable`() {
        for (state in listOf(WarmScreenGate.NightModeState.OFF, WarmScreenGate.NightModeState.UNKNOWN)) {
            assertTrue(WarmScreenGate.due(true, 0L, night, state))
        }
        assertFalse(WarmScreenGate.due(true, 0L, night, WarmScreenGate.NightModeState.ON))
        assertFalse(WarmScreenGate.due(true, 0L, night, WarmScreenGate.NightModeState.AUTO))
    }

    @Test
    fun `once per night and off by default`() {
        val off = WarmScreenGate.NightModeState.OFF
        assertFalse(WarmScreenGate.due(true, night.toEpochDay(), night, off))
        assertFalse(WarmScreenGate.due(false, 0L, night, off))
    }

    @Test
    fun `a new night re-arms the reminder`() {
        val lastNight = night.minusDays(1).toEpochDay()
        assertTrue(WarmScreenGate.due(true, lastNight, night, WarmScreenGate.NightModeState.OFF))
    }
}
