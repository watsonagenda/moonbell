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
    val pullBackCount: Int = 0,
    val promiseCount: Int = 0,
    val keptCount: Int = 0,
)


/**
 * Pure helpers around the borrow ledger and the weekly recap. All times are
 * local; the ledger resets when the night or ISO week changes.
 */
object UsageLedger {
    const val BORROW_STEP_MINUTES = 5

    /** Reply markers that annotate the evening instead of being one-tap replies. */
    val MARKER_REPLIES: Set<String> = setOf("pullback", "promise", "kept")

    fun weekStart(date: LocalDate): LocalDate =
        date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun remainingTonight(
        settings: MoonbellSettings,
        nightOf: LocalDate,
    ): Int = (settings.nightlyBorrowMinutes.coerceAtLeast(0) - usedTonight(settings, nightOf))
        .coerceAtLeast(0)

    fun remainingThisWeek(
        settings: MoonbellSettings,
        weekStart: LocalDate,
    ): Int = (settings.weeklyBorrowMinutes.coerceAtLeast(0) - usedThisWeek(settings, weekStart))
        .coerceAtLeast(0)

    fun usedTonight(
        settings: MoonbellSettings,
        nightOf: LocalDate,
    ): Int = if (settings.ledgerNightEpochDay == nightOf.toEpochDay()) {
        settings.borrowedTonightMinutes.coerceIn(0, settings.nightlyBorrowMinutes.coerceAtLeast(0))
    } else {
        0
    }

    fun usedThisWeek(
        settings: MoonbellSettings,
        weekStart: LocalDate,
    ): Int = if (settings.ledgerWeekStartEpochDay == weekStart.toEpochDay()) {
        settings.borrowedThisWeekMinutes.coerceIn(0, settings.weeklyBorrowMinutes.coerceAtLeast(0))
    } else {
        0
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
        // Pull-back markers annotate the evening; they are not check-in replies,
        // so they must not inflate the reply total, the top app or the peak hour.
        val replyEvents = weekEvents.filter { it.reply !in MARKER_REPLIES }
        val borrowedMinutes = counts["borrow"]?.times(BORROW_STEP_MINUTES) ?: 0
        val topApp = replyEvents
            .filter { it.appLabel.isNotBlank() && it.reply != "borrow" }
            .groupingBy { it.appLabel }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key
        val busiestHour = replyEvents
            .groupBy { Instant.ofEpochMilli(it.epochMs).atZone(zone).hour }
            .maxByOrNull { it.value.size }
            ?.key
        return UsageRecap(
            totalReplies = replyEvents.size,
            borrowedMinutes = borrowedMinutes,
            replyCounts = counts,
            topApp = topApp,
            busiestHour = busiestHour,
            pullBackCount = counts["pullback"] ?: 0,
            promiseCount = counts["promise"] ?: 0,
            keptCount = counts["kept"] ?: 0,
        )
    }
}
