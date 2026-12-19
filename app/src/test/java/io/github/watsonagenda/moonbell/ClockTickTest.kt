package io.github.watsonagenda.moonbell

import io.github.watsonagenda.moonbell.ui.millisUntilNextClockTick
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class ClockTickTest {

    private val minuteStart = ZonedDateTime.of(
        2026,
        12,
        19,
        21,
        30,
        0,
        0,
        ZoneId.of("America/New_York"),
    )

    @Test
    fun `clock ticks land on whole twenty second boundaries`() {
        assertEquals(20_000L, millisUntilNextClockTick(minuteStart, 20_000L))
        assertEquals(
            250L,
            millisUntilNextClockTick(
                minuteStart.plusSeconds(59).plusNanos(750_000_000),
                20_000L,
            ),
        )
        assertEquals(
            1L,
            millisUntilNextClockTick(
                minuteStart.plusSeconds(59).plusNanos(999_000_000),
                20_000L,
            ),
        )
    }

    @Test
    fun `minute boundary is also a twenty second clock tick`() {
        val beforeMinute = minuteStart.plusSeconds(39).plusNanos(999_000_000)

        assertEquals(1L, millisUntilNextClockTick(beforeMinute, 20_000L))
        assertEquals(
            20_000L,
            millisUntilNextClockTick(beforeMinute.plusNanos(1_000_000), 20_000L),
        )
    }
}
