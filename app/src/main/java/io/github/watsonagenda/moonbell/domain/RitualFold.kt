package io.github.watsonagenda.moonbell.domain

import java.time.ZonedDateTime

/**
 * How the ritual list decides which steps stay open. The protocol is twelve
 * cards; on a phone screen that is a wall to scroll, so the page shows the
 * live step and the two behind it and folds the rest into one row. Steps that
 * have already passed still count toward the hidden total: the fold is about
 * screen space, not about relevance.
 */
object RitualFold {

    /** Live step plus the steps that stay open behind it. */
    val VISIBLE_AFTER_NEXT: Int = 2

    /**
     * Which protocol steps stay open, and how many the fold row stands for.
     * The anchor is the first step that has not started yet
     * ([NightPlan.nextStep]), so the lead card tracks the night instead of a
     * fixed list position. After lights-out [nextStep] is null, every step is
     * folded, and the fold row is the whole protocol.
     */
    fun visibleAndHidden(plan: NightPlan, now: ZonedDateTime): Pair<List<PlannedStep>, Int> {
        val steps = plan.steps
        val anchor = steps.indexOfFirst { step ->
            step.spec.key != "lights_out" && step.at.isAfter(now)
        }
        if (anchor < 0) {
            return emptyList<PlannedStep>() to steps.size
        }
        val visibleEnd = (anchor + VISIBLE_AFTER_NEXT + 1).coerceAtMost(steps.size)
        val visible = steps.subList(0, visibleEnd).toList()
        return visible to (steps.size - visibleEnd)
    }
}
