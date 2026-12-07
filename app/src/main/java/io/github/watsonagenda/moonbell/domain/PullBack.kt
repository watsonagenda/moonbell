package io.github.watsonagenda.moonbell.domain

import java.time.LocalDate

/**
 * When the evening escalates from the ordinary check-in to the high-priority
 * pull-back: a watched app has already taken at least [THRESHOLD_MINUTES] of
 * usage in this evening's window, the option is on, and the pull-back has not
 * run yet tonight. Pure JVM so the unit tests can pin the boundary.
 */
object PullBackGate {
    const val THRESHOLD_MINUTES = 45L
    const val SNOOZE_MINUTES = 15L

    fun due(
        usageMs: Long,
        shownNightEpochDay: Long,
        night: LocalDate,
        enabled: Boolean,
    ): Boolean = enabled &&
        shownNightEpochDay != night.toEpochDay() &&
        usageMs >= THRESHOLD_MINUTES * 60_000L
}
