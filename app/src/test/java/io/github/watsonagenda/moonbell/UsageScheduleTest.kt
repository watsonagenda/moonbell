package io.github.watsonagenda.moonbell.domain

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
        assertEquals(LocalDate.of(2026, 12, 2), window.end.toLocalDate())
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
        // Clamped to 60 minutes: 19:05 + 60 = 20:05, still inside the window.
        assertEquals(ZonedDateTime.of(2026, 12, 2, 20, 5, 0, 0, zone), from120)
    }

    @Test
    fun `window membership is exact at the edges`() {
        assertTrue(UsageSchedule.isInWindow(now(12, 2, 19, 0), bedtime, start))
        assertTrue(UsageSchedule.isInWindow(now(12, 2, 22, 14), bedtime, start))
        assertFalse(UsageSchedule.isInWindow(now(12, 2, 22, 15), bedtime, start))
        assertFalse(UsageSchedule.isInWindow(now(12, 2, 18, 59), bedtime, start))
    }

    @Test
    fun `a start at or past the window end leaves no windows and no next check`() {
        val lateStart = LocalTime.of(22, 30)
        assertTrue(UsageSchedule.windowsAround(now(12, 2, 12, 0), bedtime, lateStart).isEmpty())
        assertNull(UsageSchedule.nextCheck(now(12, 2, 12, 0), bedtime, lateStart, 20))
    }

    @Test
    fun `a start at or past the window end is rejected and clamped to the last legal minute`() {
        val lateStart = LocalTime.of(22, 30)
        assertFalse(UsageSchedule.isValidStart(lateStart, bedtime))
        assertTrue(UsageSchedule.isValidStart(LocalTime.of(20, 0), bedtime))
        // bedtime+45 = 22:15, so the latest legal start is 22:14.
        assertEquals(LocalTime.of(22, 14), UsageSchedule.latestLegalStart(bedtime))
        assertEquals(LocalTime.of(22, 14), UsageSchedule.sanitizeStart(lateStart, bedtime))
        // A legal start passes through unchanged.
        assertEquals(LocalTime.of(20, 0), UsageSchedule.sanitizeStart(LocalTime.of(20, 0), bedtime))
    }

    @Test
    fun `a bedtime before noon puts the window end on the next day so any start is legal`() {
        val earlyBedtime = LocalTime.of(0, 30)
        assertTrue(UsageSchedule.isValidStart(LocalTime.of(23, 59), earlyBedtime))
        assertTrue(UsageSchedule.isValidStart(LocalTime.of(5, 0), earlyBedtime))
    }

    @Test
    fun `a bedtime whose 45 minute tail crosses midnight accepts any start`() {
        // 23:30 + 45 minutes spills past midnight; the end is next calendar day.
        val lateBedtime = LocalTime.of(23, 30)
        assertTrue(UsageSchedule.isValidStart(LocalTime.of(23, 59), lateBedtime))
        // Not reachable via sanitizeStart (no invalid start exists), but the
        // clamp must still stay a sane evening time, not a small-hours one.
        assertEquals(LocalTime.of(23, 59), UsageSchedule.latestLegalStart(lateBedtime))
    }
}
