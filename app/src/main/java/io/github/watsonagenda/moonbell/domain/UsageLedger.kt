package io.github.watsonagenda.moonbell.domain

import io.github.watsonagenda.moonbell.data.MoonbellSettings
import io.github.watsonagenda.moonbell.data.UsageEvent
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

data class UsageRecap(
    val totalReplies: Int,
    val borrowedMinutes: Int,
    val replyCounts: Map<String, Int>,
    val topApp: String?,
    val busiestHour: Int?,
)

/**
 * Pure helpers around the borrow ledger and the weekly recap. All times are
 * local; the ledger resets when the night or ISO week changes.
 */
object UsageLedger {
    const val BORROW_STEP_MINUTES = 5

    fun weekStart(date: LocalDate): LocalDate =
        date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun remainingTonight(
        settings: MoonbellSettings,
        nightOf: LocalDate,
    ): Int {
        val used = if (settings.ledgerNightEpochDay == nightOf.toEpochDay()) {
            settings.borrowedTonightMinutes
        } else {
            0
        }
        return (settings.nightlyBorrowMinutes - used).coerceAtLeast(0)
    }

    fun remainingThisWeek(
        settings: MoonbellSettings,
        weekStart: LocalDate,
    ): Int {
        val used = if (settings.ledgerWeekStartEpochDay == weekStart.toEpochDay()) {
            settings.borrowedThisWeekMinutes
        } else {
            0
        }
        return (settings.weeklyBorrowMinutes - used).coerceAtLeast(0)
    }

    fun canBorrow(
        settings: MoonbellSettings,
        nightOf: LocalDate,
        weekStart: LocalDate,
        minutes: Int = BORROW_STEP_MINUTES,
    ): Boolean =
        remainingTonight(settings, nightOf) >= minutes &&
            remainingThisWeek(settings, weekStart) >= minutes

    fun recap(
        events: List<UsageEvent>,
        now: ZonedDateTime,
        weekStartDate: LocalDate,
    ): UsageRecap {
        val zone = now.zone
        val since = weekStartDate.atStartOfDay(zone).toInstant().toEpochMilli()
        val weekEvents = events.filter { it.epochMs >= since && it.epochMs <= now.toInstant().toEpochMilli() }
        val counts = weekEvents.groupingBy { it.reply }.eachCount()
        val borrowedMinutes = counts["borrow"]?.times(BORROW_STEP_MINUTES) ?: 0
        val topApp = weekEvents
            .filter { it.appLabel.isNotBlank() && it.reply != "borrow" }
            .groupingBy { it.appLabel }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key
        val busiestHour = weekEvents
            .groupBy { Instant.ofEpochMilli(it.epochMs).atZone(zone).hour }
            .maxByOrNull { it.value.size }
            ?.key
        return UsageRecap(
            totalReplies = weekEvents.size,
            borrowedMinutes = borrowedMinutes,
            replyCounts = counts,
            topApp = topApp,
            busiestHour = busiestHour,
        )
    }
}
