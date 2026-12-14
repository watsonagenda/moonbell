package io.github.watsonagenda.moonbell.domain

import java.time.ZonedDateTime

/**
 * How the ritual list decides which steps stay open. The protocol is twelve
 * cards; on a phone screen that is a wall to scroll, so the page shows the
 * live step and the two behind it and folds the rest into one row. Steps that
 * have already passed fold too — they are history, and the screen is for what
 * is still coming.
 */
object RitualFold {

    /** Live step plus the steps that stay open behind it. */
    val VISIBLE_AFTER_NEXT: Int = 2

    /**
     * Which protocol steps stay open, and how many the fold row stands for.
     * The anchor is the first step that has not started yet
     * ([NightPlan.nextStep]), so the lead card tracks the night instead of a
     * fixed list position, and everything before it folds. After lights-out
     * nothing is ahead, so the anchor becomes the bedtime step and the steps
     * behind it: a night in progress still reads as a short list, not one
     * folded row.
     */
    fun visibleAndHidden(plan: NightPlan, now: ZonedDateTime): Pair<List<PlannedStep>, Int> {
        val steps = plan.steps
        val anchor = steps.indexOfFirst { step ->
            step.spec.key != "lights_out" && step.at.isAfter(now)
        }
        val start = if (anchor >= 0) {
            anchor
        } else {
            val bedtime = steps.indexOfLast { it.spec.key == "lights_out" }
            if (bedtime >= 0) (bedtime - VISIBLE_AFTER_NEXT).coerceAtLeast(0) else 0
        }
        val visibleEnd = (start + VISIBLE_AFTER_NEXT + 1).coerceAtMost(steps.size)
        val visible = steps.subList(start, visibleEnd).toList()
        // Count from what is actually shown: at the end of the protocol
        // visibleEnd is clamped, and the two numbers would drift apart.
        return visible to (steps.size - visible.size)
    }
}
