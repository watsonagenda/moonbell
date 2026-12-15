package io.github.watsonagenda.moonbell.domain

import java.time.ZonedDateTime

/**
 * How the ritual list decides which steps stay open. The protocol is twelve
 * cards; on a phone screen that is a wall to scroll, so the page shows the
 * next step and the two behind it and folds the rest into one row. Steps that
 * have already passed fold too: they are history, and the screen is for what
 * is still coming.
 */
object RitualFold {

    /** Live step plus the steps that stay open behind it. */
    val VISIBLE_AFTER_NEXT: Int = 2

    /**
     * Which protocol steps stay open, and how many the fold row stands for.
     * The anchor is [NightPlan.nextStep], so the lead card tracks the night
     * instead of a fixed list position, and everything before it folds.
     * [nextStep] excludes lights-out, so after bedtime there is no anchor and
     * the fold row becomes the whole protocol.
     */
    fun visibleAndHidden(plan: NightPlan, now: ZonedDateTime): Pair<List<PlannedStep>, Int> {
        val steps = plan.steps
        // Delegate the "which step is next" question to the plan itself rather
        // than re-deriving it here, so this cannot drift from the state the rest
        // of the app reads.
        val anchor = plan.nextStep(now)
        val start = anchor?.let { steps.indexOf(it) } ?: return emptyList<PlannedStep>() to steps.size
        val visibleEnd = (start + VISIBLE_AFTER_NEXT + 1).coerceAtMost(steps.size)
        val visible = steps.subList(start, visibleEnd).toList()
        // Count from what is actually shown: at the end of the protocol
        // visibleEnd is clamped, and the two numbers would drift apart.
        return visible to (steps.size - visible.size)
    }
}
