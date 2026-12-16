package io.github.watsonagenda.moonbell.domain

import java.time.ZonedDateTime

/**
 * How the ritual list decides which steps stay open. The protocol is twelve
 * cards; on a phone screen that is a wall to scroll, so the page shows the
 * next step and the two protocol steps after it, then folds the rest into one
 * row. The fold works over the full protocol, including disabled steps, so the
 * collapsed and expanded lists always describe the same set of cards.
 */
object RitualFold {

    /** Live step plus the protocol steps that stay open after it. */
    val VISIBLE_AFTER_NEXT: Int = 2

    /**
     * Which protocol steps stay open, and how many the fold row stands for.
     * The anchor is [NightPlan.nextStep], so the lead card tracks the night
     * instead of a fixed list position. The visible window follows the full
     * protocol order so disabled steps inside it stay reachable. [nextStep]
     * excludes lights-out, so after bedtime there is no anchor and the fold row
     * becomes the whole protocol.
     */
    fun visibleAndHidden(
        plan: NightPlan,
        now: ZonedDateTime,
    ): Pair<List<RitualStepSpec>, Int> {
        val steps = WindDownProtocol.steps
        val anchor = plan.nextStep(now)?.spec
            ?: return emptyList<RitualStepSpec>() to steps.size
        val start = steps.indexOfFirst { it.key == anchor.key }
        if (start < 0) return emptyList<RitualStepSpec>() to steps.size
        val visibleEnd = (start + VISIBLE_AFTER_NEXT + 1).coerceAtMost(steps.size)
        val visible = steps.subList(start, visibleEnd).toList()
        return visible to (steps.size - visible.size)
    }
}
