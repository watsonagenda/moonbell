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

    private const val MINUTES_PER_DAY = 24 * 60

    /**
     * True when [usageStart] leaves at least one non-empty evening window with
     * [bedtime]. A start at or after bedtime+45 collapses every window:
     * [windowsAround] filters them all out, [nextCheck] returns null and the
     * whole evening chain (nudges and the warm-screen reminder riding it)
     * silently dies. A bedtime before noon, or one whose 45-minute tail
     * crosses midnight, puts the window end on the next calendar day — any
     * start precedes it, so both accept every start.
     */
    fun isValidStart(usageStart: LocalTime, bedtime: LocalTime): Boolean {
        if (bedtime.isBefore(LocalTime.NOON)) return true
        val endMinutes = bedtime.toSecondOfDay() / 60 + WINDOW_AFTER_BEDTIME_MINUTES.toInt()
        if (endMinutes >= MINUTES_PER_DAY) return true
        return usageStart.toSecondOfDay() / 60 < endMinutes
    }

    /**
     * The latest legal start for [bedtime]: one minute before the window end.
     * Only reachable with a non-crossing bedtime from [sanitizeStart] (an
     * invalid start implies the end is inside the same day); when the 45-minute
     * tail crosses midnight the latest legal evening start is 23:59 — clamping
     * to bedtime+45-1min as a time of day would hand back a small-hours start
     * that keeps the window open nearly 24 hours.
     */
    fun latestLegalStart(bedtime: LocalTime): LocalTime {
        val endMinutes = bedtime.toSecondOfDay() / 60 + WINDOW_AFTER_BEDTIME_MINUTES.toInt()
        if (endMinutes >= MINUTES_PER_DAY) return LocalTime.of(23, 59)
        return LocalTime.of((endMinutes - 1) / 60, (endMinutes - 1) % 60)
    }

    /** The given start when legal, otherwise the latest legal start. */
    fun sanitizeStart(usageStart: LocalTime, bedtime: LocalTime): LocalTime =
        if (isValidStart(usageStart, bedtime)) usageStart else latestLegalStart(bedtime)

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
