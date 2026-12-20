package io.github.watsonagenda.moonbell.domain

import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class DayEyeCareRuleTest {

    private fun input(
        enabled: Boolean = true,
        usageAccessGranted: Boolean = true,
        inDayWindow: Boolean = true,
        continuousMinutes: Long = 40L,
        minutesSinceLastReminder: Long? = null,
        remindersToday: Int = 0,
        inEveningWindow: Boolean = false,
    ) = DayEyeCareInput(
        enabled = enabled,
        usageAccessGranted = usageAccessGranted,
        inDayWindow = inDayWindow,
        continuousMinutes = continuousMinutes,
        minutesSinceLastReminder = minutesSinceLastReminder,
        remindersToday = remindersToday,
        inEveningWindow = inEveningWindow,
    )

    @Test
    fun `nudge only after forty minutes of continuous use`() {
        assertEquals(DayEyeCareDecision.WAIT, DayEyeCareRule.decide(input(continuousMinutes = 39L)))
        assertEquals(DayEyeCareDecision.NUDGE, DayEyeCareRule.decide(input(continuousMinutes = 40L)))
    }

    @Test
    fun `cooldown and daily cap keep the reminder quiet`() {
        assertEquals(
            DayEyeCareDecision.WAIT,
            DayEyeCareRule.decide(input(minutesSinceLastReminder = 19L)),
        )
        assertEquals(
            DayEyeCareDecision.WAIT,
            DayEyeCareRule.decide(input(minutesSinceLastReminder = 20L)),
        )
        assertEquals(
            DayEyeCareDecision.NUDGE,
            DayEyeCareRule.decide(input(minutesSinceLastReminder = 39L)),
        )
        assertEquals(
            DayEyeCareDecision.NUDGE,
            DayEyeCareRule.decide(input(minutesSinceLastReminder = 40L)),
        )
        assertEquals(
            DayEyeCareDecision.SKIP,
            DayEyeCareRule.decide(input(remindersToday = DayEyeCareRule.DAILY_CAP)),
        )
    }

    @Test
    fun `disabled feature and the evening window both stay silent`() {
        assertEquals(
            DayEyeCareDecision.SKIP,
            DayEyeCareRule.decide(input(enabled = false)),
        )
        assertEquals(
            DayEyeCareDecision.SKIP,
            DayEyeCareRule.decide(input(usageAccessGranted = false)),
        )
        assertEquals(
            DayEyeCareDecision.SKIP,
            DayEyeCareRule.decide(input(inDayWindow = false)),
        )
        assertEquals(
            DayEyeCareDecision.SKIP,
            DayEyeCareRule.decide(input(inEveningWindow = true)),
        )
    }

    @Test
    fun `checks fire every twenty minutes during the day and pause overnight`() {
        val zone = java.time.ZoneId.of("Asia/Shanghai")
        assertEquals(
            ZonedDateTime.of(2026, 12, 8, 10, 20, 0, 0, zone),
            DayEyeCareRule.nextCheck(ZonedDateTime.of(2026, 12, 8, 10, 0, 0, 0, zone)),
        )
        assertEquals(
            ZonedDateTime.of(2026, 12, 9, 8, 0, 0, 0, zone),
            DayEyeCareRule.nextCheck(ZonedDateTime.of(2026, 12, 8, 21, 50, 0, 0, zone)),
        )
        assertEquals(
            ZonedDateTime.of(2026, 12, 8, 8, 0, 0, 0, zone),
            DayEyeCareRule.nextCheck(ZonedDateTime.of(2026, 12, 8, 7, 30, 0, 0, zone)),
        )
    }

    @Test
    fun `a spent daily cap jumps straight to tomorrow's start`() {
        val zone = java.time.ZoneId.of("Asia/Shanghai")
        assertEquals(
            ZonedDateTime.of(2026, 12, 9, 8, 0, 0, 0, zone),
            DayEyeCareRule.nextDayStart(ZonedDateTime.of(2026, 12, 8, 13, 0, 0, 0, zone)),
        )
        assertEquals(
            ZonedDateTime.of(2026, 12, 10, 8, 0, 0, 0, zone),
            DayEyeCareRule.nextDayStart(ZonedDateTime.of(2026, 12, 9, 23, 0, 0, 0, zone)),
        )
    }

    @Test
    fun `an overnight session never counts as continuous morning use`() {
        val zone = java.time.ZoneId.of("Asia/Shanghai")
        val morning = ZonedDateTime.of(2026, 12, 9, 8, 0, 0, 0, zone)
        val lastEveningCheck = ZonedDateTime.of(2026, 12, 8, 21, 40, 0, 0, zone)
        val startedYesterday = ZonedDateTime.of(2026, 12, 8, 20, 10, 0, 0, zone)
        val start = DayEyeCareRule.sessionStart(
            morning,
            startedYesterday.toInstant().toEpochMilli(),
            lastEveningCheck.toInstant().toEpochMilli(),
            foregroundApp = true,
        )
        // A fresh session starts now, not at last evening's session start.
        assertEquals(morning.toInstant().toEpochMilli(), start)
    }

    @Test
    fun `a continuous session survives a normal check gap`() {
        val zone = java.time.ZoneId.of("Asia/Shanghai")
        val now = ZonedDateTime.of(2026, 12, 8, 10, 0, 0, 0, zone)
        val start = ZonedDateTime.of(2026, 12, 8, 9, 20, 0, 0, zone)
        val lastCheck = ZonedDateTime.of(2026, 12, 8, 9, 40, 0, 0, zone)
        assertEquals(
            start.toInstant().toEpochMilli(),
            DayEyeCareRule.sessionStart(
                now,
                start.toInstant().toEpochMilli(),
                lastCheck.toInstant().toEpochMilli(),
                foregroundApp = true,
            ),
        )
        // No foreground app starts nothing.
        assertEquals(
            0L,
            DayEyeCareRule.sessionStart(
                now,
                start.toInstant().toEpochMilli(),
                lastCheck.toInstant().toEpochMilli(),
                foregroundApp = false,
            ),
        )
    }
}
