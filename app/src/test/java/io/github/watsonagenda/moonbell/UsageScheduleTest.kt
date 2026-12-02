package io.github.watsonagenda.moonbell.domain

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageScheduleTest {

    private val zone = ZoneId.of("Asia/Shanghai")
    private val bedtime = LocalTime.of(21, 30)
    private val start = LocalTime.of(19, 0)

    private fun now(m: Int, d: Int, h: Int, min: Int): ZonedDateTime =
        ZonedDateTime.of(2026, m, d, h, min, 0, 0, zone)

    @Test
    fun `window runs from usage start to 45 minutes past lights-out`() {
        val window = UsageSchedule.windowsAround(now(12, 2, 12, 0), bedtime, start)
            .first { it.start.toLocalDate() == LocalDate.of(2026, 12, 2) }
        assertEquals(LocalTime.of(19, 0), window.start.toLocalTime())
        assertEquals(LocalDate.of(2026, 12, 3), window.end.toLocalDate())
        assertEquals(LocalTime.of(22, 15), window.end.toLocalTime())
    }

    @Test
    fun `next check before the window starts at the window start`() {
        val next = UsageSchedule.nextCheck(now(12, 2, 10, 0), bedtime, start, 20)
        assertNotNull(next)
        assertEquals(ZonedDateTime.of(2026, 12, 2, 19, 0, 0, 0, zone), next)
    }

    @Test
    fun `inside the window the next check is one interval away`() {
        val next = UsageSchedule.nextCheck(now(12, 2, 19, 5), bedtime, start, 20)
        assertEquals(ZonedDateTime.of(2026, 12, 2, 19, 25, 0, 0, zone), next)
    }

    @Test
    fun `after the window the next check is tomorrow evening`() {
        val next = UsageSchedule.nextCheck(now(12, 2, 23, 0), bedtime, start, 20)
        assertEquals(ZonedDateTime.of(2026, 12, 3, 19, 0, 0, 0, zone), next)
    }

    @Test
    fun `bedtime after midnight keeps the window across midnight`() {
        val lateBedtime = LocalTime.of(0, 30)
        val window = UsageSchedule.windowsAround(now(12, 3, 0, 10), lateBedtime, start)
            .first { it.start.toLocalDate() == LocalDate.of(2026, 12, 2) }
        assertEquals(ZonedDateTime.of(2026, 12, 3, 0, 30, 0, 0, zone), window.end.minusMinutes(45))
        val next = UsageSchedule.nextCheck(now(12, 3, 0, 10), lateBedtime, start, 20)
        assertEquals(ZonedDateTime.of(2026, 12, 3, 0, 30, 0, 0, zone), next)
    }

    @Test
    fun `intervals are clamped to 10 through 60 minutes`() {
        val from05 = UsageSchedule.nextCheck(now(12, 2, 19, 5), bedtime, start, 5)
        assertEquals(ZonedDateTime.of(2026, 12, 2, 19, 15, 0, 0, zone), from05)
        val from120 = UsageSchedule.nextCheck(now(12, 2, 19, 5), bedtime, start, 120)
        // 60 minutes would pass the window end (22:15), so it moves to tomorrow.
        assertEquals(ZonedDateTime.of(2026, 12, 3, 19, 0, 0, 0, zone), from120)
    }

    @Test
    fun `window membership is exact at the edges`() {
        assertTrue(UsageSchedule.isInWindow(now(12, 2, 19, 0), bedtime, start))
        assertTrue(UsageSchedule.isInWindow(now(12, 2, 22, 14), bedtime, start))
        assertFalse(UsageSchedule.isInWindow(now(12, 2, 22, 15), bedtime, start))
        assertFalse(UsageSchedule.isInWindow(now(12, 2, 18, 59), bedtime, start))
    }
}
