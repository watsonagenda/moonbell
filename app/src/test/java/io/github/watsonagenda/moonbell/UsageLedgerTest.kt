package io.github.watsonagenda.moonbell

import io.github.watsonagenda.moonbell.data.MoonbellSettings
import io.github.watsonagenda.moonbell.data.UsageEvent
import io.github.watsonagenda.moonbell.domain.UsageLedger
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageLedgerTest {

    private val zone = ZoneId.of("Asia/Shanghai")
    private val night = LocalDate.of(2026, 12, 3)
    private val weekStart = LocalDate.of(2026, 11, 30)

    private fun settings(
        ledgerNight: Long = night.toEpochDay(),
        borrowedTonight: Int = 0,
        ledgerWeek: Long = weekStart.toEpochDay(),
        borrowedWeek: Int = 0,
        nightly: Int = 15,
        weekly: Int = 60,
    ) = MoonbellSettings(
        bedtime = LocalTime.of(21, 30),
        nightlyBorrowMinutes = nightly,
        weeklyBorrowMinutes = weekly,
        ledgerNightEpochDay = ledgerNight,
        borrowedTonightMinutes = borrowedTonight,
        ledgerWeekStartEpochDay = ledgerWeek,
        borrowedThisWeekMinutes = borrowedWeek,
    )

    @Test
    fun `week starts on monday`() {
        assertEquals(weekStart, UsageLedger.weekStart(night))
    }

    @Test
    fun `remaining resets when the night or week changes`() {
        assertEquals(5, UsageLedger.remainingTonight(settings(borrowedTonight = 10), night))
        assertEquals(15, UsageLedger.remainingTonight(settings(ledgerNight = 0L, borrowedTonight = 10), night))
        assertEquals(
            45,
            UsageLedger.remainingThisWeek(settings(borrowedWeek = 15), weekStart),
        )
        assertEquals(
            60,
            UsageLedger.remainingThisWeek(settings(ledgerWeek = 0L, borrowedWeek = 15), weekStart),
        )
    }

    @Test
    fun `used minutes follow the current ledger and cap at the allowance`() {
        assertEquals(10, UsageLedger.usedTonight(settings(borrowedTonight = 10), night))
        assertEquals(0, UsageLedger.usedTonight(settings(ledgerNight = 0L, borrowedTonight = 10), night))
        assertEquals(15, UsageLedger.usedTonight(settings(borrowedTonight = 99), night))

        assertEquals(15, UsageLedger.usedThisWeek(settings(borrowedWeek = 15), weekStart))
        assertEquals(0, UsageLedger.usedThisWeek(settings(ledgerWeek = 0L, borrowedWeek = 15), weekStart))
        assertEquals(60, UsageLedger.usedThisWeek(settings(borrowedWeek = 99), weekStart))
    }

    @Test
    fun `borrow requires room in both budgets`() {
        assertTrue(UsageLedger.canBorrow(settings(borrowedTonight = 10, borrowedWeek = 55), night, weekStart))
        assertFalse(UsageLedger.canBorrow(settings(borrowedTonight = 12, borrowedWeek = 0), night, weekStart))
        assertFalse(UsageLedger.canBorrow(settings(borrowedTonight = 0, borrowedWeek = 58), night, weekStart))
    }

    @Test
    fun `recap counts replies, top app, peak hour and borrow minutes`() {
        val now = ZonedDateTime.of(2026, 12, 3, 22, 0, 0, 0, zone)
        fun at(day: Int, hour: Int) = ZonedDateTime.of(2026, 12, day, hour, 0, 0, 0, zone)
            .toInstant().toEpochMilli()
        val events = listOf(
            UsageEvent(at(2, 21), "Douyin", "video"),
            UsageEvent(at(2, 21), "Douyin", "borrow"),
            UsageEvent(at(3, 21), "Douyin", "video"),
            UsageEvent(at(3, 21), "WeChat", "chat"),
            UsageEvent(at(3, 20), "Douyin", "stop"),
            // Previous week — must be ignored.
            UsageEvent(
                ZonedDateTime.of(2026, 11, 25, 21, 0, 0, 0, zone).toInstant().toEpochMilli(),
                "Douyin",
                "video",
            ),
        )
        val recap = UsageLedger.recap(events, now, weekStart)
        assertEquals(5, recap.totalReplies)
        assertEquals(5, recap.borrowedMinutes)
        assertEquals("Douyin", recap.topApp)
        assertEquals(21, recap.busiestHour)
        assertEquals(2, recap.replyCounts["video"])
    }

    @Test
    fun `pull-back markers annotate the recap without inflating replies`() {
        val now = ZonedDateTime.of(2026, 12, 3, 22, 0, 0, 0, zone)
        fun at(day: Int, hour: Int) = ZonedDateTime.of(2026, 12, day, hour, 0, 0, 0, zone)
            .toInstant().toEpochMilli()
        val events = listOf(
            UsageEvent(at(3, 20), "Douyin", "pullback"),
            UsageEvent(at(3, 21), "Douyin", "video"),
            UsageEvent(at(3, 21), "Douyin", "promise"),
            UsageEvent(at(3, 21), "WeChat", "chat"),
            UsageEvent(at(3, 22), "Douyin", "kept"),
        )
        val recap = UsageLedger.recap(events, now, weekStart)
        assertEquals(2, recap.totalReplies)
        assertEquals(1, recap.pullBackCount)
        assertEquals(1, recap.promiseCount)
        assertEquals(1, recap.keptCount)
        assertEquals("Douyin", recap.topApp)
        assertEquals(21, recap.busiestHour)
        assertEquals(0, recap.borrowedMinutes)
    }
}
