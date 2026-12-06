package io.github.watsonagenda.moonbell.domain

import java.time.LocalDate

/**
 * When the evening escalates from a notification to the full-screen pull-back
 * page: a watched app has already taken at least [THRESHOLD_MINUTES] of usage
 * today, the option is on, and the page has not run yet tonight. Pure JVM so
 * the unit tests can pin the boundary.
 */
object PullBackGate {
    const val THRESHOLD_MINUTES = 45L
    const val SNOOZE_MINUTES = 15L

    fun due(
        usageTodayMs: Long,
        shownNightEpochDay: Long,
        night: LocalDate,
        enabled: Boolean,
    ): Boolean = enabled &&
        shownNightEpochDay != night.toEpochDay() &&
        usageTodayMs >= THRESHOLD_MINUTES * 60_000L
}
