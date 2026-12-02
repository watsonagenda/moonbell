package io.github.watsonagenda.moonbell.domain

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

data class UsageWindow(val start: ZonedDateTime, val end: ZonedDateTime)

/**
 * The usage-nudge loop that runs alongside the fixed wind-down timeline:
 * while a watched app is in the foreground between [usageStart] and 45 minutes
 * after lights-out, Moonbell checks in every N minutes.
 */
object UsageSchedule {
    const val MIN_INTERVAL_MINUTES = 10
    const val MAX_INTERVAL_MINUTES = 60
    const val WINDOW_AFTER_BEDTIME_MINUTES = 45L

    fun usageStartInstant(nightOf: LocalDate, usageStart: LocalTime, zone: ZoneId): ZonedDateTime =
        ZonedDateTime.of(nightOf, usageStart, zone)

    fun windowsAround(
        now: ZonedDateTime,
        bedtime: LocalTime,
        usageStart: LocalTime,
    ): List<UsageWindow> =
        (-1L..1L).map { offset ->
            val nightOf = now.toLocalDate().plusDays(offset)
            val start = usageStartInstant(nightOf, usageStart, now.zone)
            val end = SleepPlanEngine.bedtimeInstant(nightOf, bedtime, now.zone)
                .plusMinutes(WINDOW_AFTER_BEDTIME_MINUTES)
            UsageWindow(start, end)
        }.filter { it.start.isBefore(it.end) }

    fun isInWindow(now: ZonedDateTime, bedtime: LocalTime, usageStart: LocalTime): Boolean =
        windowsAround(now, bedtime, usageStart).any { !now.isBefore(it.start) && now.isBefore(it.end) }

    /**
     * Next moment a usage check should fire: inside the window that means
     * now + interval (if it still fits), otherwise the next window's start.
     */
    fun nextCheck(
        now: ZonedDateTime,
        bedtime: LocalTime,
        usageStart: LocalTime,
        intervalMinutes: Int,
    ): ZonedDateTime? {
        val interval = intervalMinutes.coerceIn(MIN_INTERVAL_MINUTES, MAX_INTERVAL_MINUTES)
        val windows = windowsAround(now, bedtime, usageStart)
        val current = windows.firstOrNull { !now.isBefore(it.start) && now.isBefore(it.end) }
        if (current != null) {
            val candidate = now.plusMinutes(interval.toLong())
            if (candidate.isBefore(current.end)) return candidate
        }
        return windows.firstOrNull { it.start.isAfter(now) }?.start
    }
}
