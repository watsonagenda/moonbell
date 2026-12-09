package io.github.watsonagenda.moonbell.tile

import org.junit.Assert.assertEquals
import org.junit.Test

class TileActionsTest {

    @Test
    fun `tap starts the rain only inside the wind-down window`() {
        assertEquals(
            TileAction.START_RAIN,
            TileActions.decide(windDownAvailable = true, rainPlaying = false),
        )
        assertEquals(
            TileAction.OPEN_APP,
            TileActions.decide(windDownAvailable = false, rainPlaying = false),
        )
    }

    @Test
    fun `tapping a running rain always stops it, even outside the window`() {
        assertEquals(
            TileAction.STOP_RAIN,
            TileActions.decide(windDownAvailable = true, rainPlaying = true),
        )
        assertEquals(
            TileAction.STOP_RAIN,
            TileActions.decide(windDownAvailable = false, rainPlaying = true),
        )
    }
}
