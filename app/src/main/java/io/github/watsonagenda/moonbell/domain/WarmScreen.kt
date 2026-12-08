package io.github.watsonagenda.moonbell.domain

import java.time.LocalDate

/**
 * v2.11 warm-screen reminder: once a night, quietly suggest the system eye
 * comfort / night mode when it is not on. Detection is best-effort — ROMs that
 * do not expose the night-display settings report [NightModeState.UNKNOWN] and
 * still get the gentle reminder. Pure JVM so the unit tests can pin the
 * once-per-night boundary.
 */
object WarmScreenGate {

    enum class NightModeState { ON, AUTO, OFF, UNKNOWN }

    fun due(
        enabled: Boolean,
        shownNightEpochDay: Long,
        night: LocalDate,
        state: NightModeState,
    ): Boolean = enabled &&
        shownNightEpochDay != night.toEpochDay() &&
        (state == NightModeState.OFF || state == NightModeState.UNKNOWN)
}
