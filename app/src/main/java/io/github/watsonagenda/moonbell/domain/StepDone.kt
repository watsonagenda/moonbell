package io.github.watsonagenda.moonbell.domain

import io.github.watsonagenda.moonbell.data.MoonbellSettings
import java.time.LocalDate

/**
 * Tonight-only bookmarks for completed steps and one bounded "still winding"
 * exit. Night guards keep late receivers from acting on yesterday's state.
 */
fun shouldRemindStep(settings: MoonbellSettings, nightOf: LocalDate, stepKey: String): Boolean {
    if (stepKey == "lights_out") return true
    val done = settings.doneStepKeysTonight
        .takeIf { settings.stepDoneNightEpochDay == nightOf.toEpochDay() }
        ?: emptySet()
    return stepKey !in done
}

fun shouldAllowFifteenMore(settings: MoonbellSettings, nightOf: LocalDate): Boolean =
    settings.borrowFifteenUsedNightEpochDay != nightOf.toEpochDay()
