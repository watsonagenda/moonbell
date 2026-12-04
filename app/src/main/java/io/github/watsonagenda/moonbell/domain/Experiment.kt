package io.github.watsonagenda.moonbell.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * One single-variable experiment: move one ritual step earlier for seven
 * nights, then compare confirmation delays with the seven nights before it.
 * The step's previous override is kept so ending the experiment can restore
 * exactly what the user had chosen.
 */
data class RitualExperiment(
    val stepKey: String,
    val deltaMinutes: Int,
    val startEpochDay: Long,
    val endEpochDay: Long,
    val previousOffsetMinutes: Int?,
    val startedAtEpochMs: Long,
) {
    val start: LocalDate get() = LocalDate.ofEpochDay(startEpochDay)
    val end: LocalDate get() = LocalDate.ofEpochDay(endEpochDay)

    fun isActive(today: LocalDate): Boolean =
        !today.isBefore(start) && !today.isAfter(end)

    fun isFinished(today: LocalDate): Boolean = today.isAfter(end)

    /** Inclusive days left, 0 once the experiment is over. */
    fun daysLeft(today: LocalDate): Long =
        ChronoUnit.DAYS.between(today, end).coerceAtLeast(0L)

    val baselineStart: LocalDate get() = start.minusDays(7)
    val baselineEnd: LocalDate get() = start.minusDays(1)
}
