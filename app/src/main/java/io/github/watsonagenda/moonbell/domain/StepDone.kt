package io.github.watsonagenda.moonbell.domain

import io.github.watsonagenda.moonbell.data.MoonbellSettings
import java.time.LocalDate
import java.time.ZonedDateTime

/**
 * Tonight-only bookmarks for completed steps and one bounded "still winding"
 * exit. Night guards keep late receivers and the next evening's UI from
 * acting on yesterday's state.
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

/**
 * Only steps still ahead of [now] can be an honest "still winding" exit;
 * passed steps and lights-out do not ask for more time.
 */
fun futureUndoneCount(
    plan: NightPlan,
    now: ZonedDateTime,
    doneStepKeys: Set<String>,
): Int = plan.steps.count { step ->
    step.spec.key != "lights_out" &&
        step.at.isAfter(now) &&
        step.spec.key !in doneStepKeys
}

/**
 * The wind-down exits live only inside the intervention ladder. Outside the
 * window, a tap could spend tonight's bounded exit or suppress bedtime cues.
 */
fun isStillWindingWindow(
    nightOf: LocalDate,
    bedtime: java.time.LocalTime,
    now: java.time.ZonedDateTime,
): Boolean {
    val lightsOut = SleepPlanEngine.bedtimeInstant(nightOf, bedtime, now.zone)
    return !now.isBefore(lightsOut.minusMinutes(WindDownProtocol.LADDER_START_MINUTES)) &&
        now.isBefore(lightsOut)
}
