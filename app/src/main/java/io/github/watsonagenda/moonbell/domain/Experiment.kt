package io.github.watsonagenda.moonbell.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * One single-variable experiment: move one ritual step earlier or later for
 * seven nights, then compare confirmation delays with the seven nights before
 * it. The sign of [deltaMinutes] is the direction — negative means earlier,
 * positive later. The step's previous override is kept so ending the
 * experiment can restore exactly what the user had chosen.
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

/**
 * A finished experiment, kept so the insights page can show what the user has
 * already tried. The averages are frozen at the moment the experiment ended;
 * later nights never rewrite the record.
 */
data class ExperimentArchive(
    val stepKey: String,
    val deltaMinutes: Int,
    val startEpochDay: Long,
    val endEpochDay: Long,
    val baselineNights: Int,
    val experimentNights: Int,
    val baselineAverageDelay: Double?,
    val experimentAverageDelay: Double?,
    val endedAtEpochMs: Long,
    /** True when the tested offset was kept permanently instead of restored. */
    val applied: Boolean = false,
) {
    val start: LocalDate get() = LocalDate.ofEpochDay(startEpochDay)
    val end: LocalDate get() = LocalDate.ofEpochDay(endEpochDay)

    /** Positive = confirmed later than the baseline, negative = earlier. */
    val differenceMinutes: Double?
        get() {
            val base = baselineAverageDelay ?: return null
            val during = experimentAverageDelay ?: return null
            return during - base
        }

    companion object {
        fun of(
            experiment: RitualExperiment,
            comparison: ExperimentComparison,
            endedAtEpochMs: Long,
            applied: Boolean = false,
        ): ExperimentArchive = ExperimentArchive(
            stepKey = experiment.stepKey,
            deltaMinutes = experiment.deltaMinutes,
            startEpochDay = experiment.startEpochDay,
            endEpochDay = experiment.endEpochDay,
            baselineNights = comparison.baselineNights,
            experimentNights = comparison.experimentNights,
            baselineAverageDelay = comparison.baselineAverageDelay,
            experimentAverageDelay = comparison.experimentAverageDelay,
            endedAtEpochMs = endedAtEpochMs,
            applied = applied,
        )
    }
}
