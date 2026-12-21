package io.github.watsonagenda.moonbell.domain

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The window around a night's lights-out in which an "I'm in bed" tap counts.
 * Earlier taps would let a stray shortcut confirm the evening before it
 * starts; later taps belong to a stale notification from the night before,
 * not to an on-time confirmation.
 */
class AckWindowTest {

    private val zone = ZoneId.of("Asia/Shanghai")
    private val nightOf = LocalDate.of(2026, 12, 21)
    private val bedtime = LocalTime.of(22, 30)

    private fun at(minutesFromBedtime: Long): Long =
        SleepPlanEngine.bedtimeInstant(nightOf, bedtime, zone)
            .plusMinutes(minutesFromBedtime)
            .toInstant()
            .toEpochMilli()

    @Test
    fun `accepts the window edges and inside`() {
        assertTrue(AckWindow.accepts(at(-180), at(0))) // three hours early, inclusive
        assertTrue(AckWindow.accepts(at(-15), at(0)))  // the in-app button's own window
        assertTrue(AckWindow.accepts(at(0), at(0)))    // lights-out itself
        assertTrue(AckWindow.accepts(at(45), at(0)))   // the chain stop, inclusive
    }

    @Test
    fun `rejects too early and too late`() {
        assertFalse(AckWindow.accepts(at(-181), at(0)))
        assertFalse(AckWindow.accepts(at(46), at(0)))
        assertFalse(AckWindow.accepts(at(8 * 60), at(0))) // next morning's leftover notification
    }

    @Test
    fun `late bound equals the usage chain stop`() {
        assertEquals(UsageSchedule.WINDOW_AFTER_BEDTIME_MINUTES, ACK_LATE_WINDOW_MINUTES)
    }
}
