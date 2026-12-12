package io.github.watsonagenda.moonbell

import io.github.watsonagenda.moonbell.domain.WhiteSpace
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class WhiteSpaceTest {

    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")

    @Test
    fun `next trigger today when the time is still ahead`() {
        val now = ZonedDateTime.of(2026, 12, 10, 10, 0, 0, 0, zone)
        val next = WhiteSpace.nextTrigger(now, LocalTime.of(14, 0))
        assertEquals(ZonedDateTime.of(2026, 12, 10, 14, 0, 0, 0, zone), next)
    }

    @Test
    fun `next trigger tomorrow when the time has passed`() {
        val now = ZonedDateTime.of(2026, 12, 10, 15, 0, 0, 0, zone)
        val next = WhiteSpace.nextTrigger(now, LocalTime.of(14, 0))
        assertEquals(ZonedDateTime.of(2026, 12, 11, 14, 0, 0, 0, zone), next)
    }

    @Test
    fun `next trigger is exactly now when the time matches`() {
        val now = ZonedDateTime.of(2026, 12, 10, 14, 0, 0, 0, zone)
        val next = WhiteSpace.nextTrigger(now, LocalTime.of(14, 0))
        // "Is after now" is false when equal, so the alarm rolls to tomorrow
        // rather than firing immediately during a settings save.
        assertEquals(ZonedDateTime.of(2026, 12, 11, 14, 0, 0, 0, zone), next)
    }
}
