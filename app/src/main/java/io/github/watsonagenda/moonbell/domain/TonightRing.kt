package io.github.watsonagenda.moonbell.domain

import java.time.Duration
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/**
 * The tonight ring covers only the last [TONIGHT_RING_WINDOW_MINUTES] minutes
 * before lights-out. Earlier cutoffs (caffeine, alcohol) do not belong inside
 * the arc; the hero reports any cutoff still in effect on a separate line.
 */
const val TONIGHT_RING_WINDOW_MINUTES: Long = 90

data class RingMarker(val step: PlannedStep, val angle: Float, val isNext: Boolean)

/**
 * How far tonight has travelled from wind-down start to lights-out, as a
 * fraction in `0f..1f`. Clock time fills the arc and keeps it full once
 * lights-out has arrived.
 */
fun tonightRingProgress(plan: NightPlan, now: ZonedDateTime): Float {
    val start = plan.bedtime.minusMinutes(TONIGHT_RING_WINDOW_MINUTES)
    if (!now.isAfter(start)) return 0f
    if (!now.isBefore(plan.bedtime)) return 1f

    val span = Duration.between(start, plan.bedtime).toMillis()
    if (span <= 0L) return 0f
    val travelled = Duration.between(start, now).toMillis()
    return (travelled.toFloat() / span.toFloat()).coerceIn(0f, 1f)
}

/**
 * Ring inputs are bucketed to whole minutes. The root clock ticks on aligned
 * twenty-second boundaries, so the Canvas is stable at :20 and :40 and
 * changes at most once when the next minute starts.
 */
fun tonightRingMinute(now: ZonedDateTime): ZonedDateTime =
    now.truncatedTo(ChronoUnit.MINUTES)

/**
 * Enabled steps that land inside the inclusive ring window, in time order.
 */
fun tonightRingMarkers(plan: NightPlan): List<PlannedStep> {
    val start = plan.bedtime.minusMinutes(TONIGHT_RING_WINDOW_MINUTES)
    return plan.steps.filter { step ->
        !step.at.isBefore(start) && !step.at.isAfter(plan.bedtime)
    }
}

/**
 * The next enabled ring step still ahead of [now], falling back to lights-out
 * once the last ordinary step has started. It returns null at or after
 * lights-out, or when no enabled step remains inside the window.
 */
fun nextRingStep(
    plan: NightPlan,
    now: ZonedDateTime,
    doneKeys: Set<String> = emptySet(),
): PlannedStep? {
    if (!now.isBefore(plan.bedtime)) return null
    val start = plan.bedtime.minusMinutes(TONIGHT_RING_WINDOW_MINUTES)
    val undone = plan.steps.firstOrNull { step ->
        step.spec.key !in doneKeys &&
            step.spec.key != "lights_out" &&
            step.at.isAfter(now) &&
            !step.at.isBefore(start) &&
            !step.at.isAfter(plan.bedtime)
    }
    return undone ?: plan.steps.lastOrNull { it.spec.key == "lights_out" }
}

internal fun NightPlan.nextRingStepForTest(
    plan: NightPlan,
    now: ZonedDateTime,
    doneKeys: Set<String>,
): PlannedStep? = nextRingStep(plan, now, doneKeys)

/** Enabled cutoffs whose neutral "passed · in effect" window is still open. */
fun activeCutoffs(plan: NightPlan, now: ZonedDateTime): List<PlannedStep> =
    plan.steps.filter { plan.cutoffWindowOpen(it, now) }

/**
 * Clock positions for the ring marks. 0 degrees is 12 o'clock and the arc runs
 * clockwise from there, so each enabled step sits where the user will meet it.
 */
fun ringMarkerAngles(plan: NightPlan, now: ZonedDateTime): List<RingMarker> {
    val steps = tonightRingMarkers(plan)
    if (steps.isEmpty()) return emptyList()
    val nextKey = nextRingStep(plan, now, emptySet())?.spec?.key
    val start = plan.bedtime.minusMinutes(TONIGHT_RING_WINDOW_MINUTES)
    val span = Duration.between(start, plan.bedtime).toMillis()
    if (span <= 0L) return emptyList()
    return steps.map { step ->
        val offset = Duration.between(start, step.at).toMillis()
        RingMarker(
            step = step,
            angle = (360.0 * offset / span).toFloat(),
            isNext = step.spec.key == nextKey,
        )
    }
}
