package io.github.watsonagenda.moonbell.domain

import java.time.ZonedDateTime

/**
 * How the ritual list decides which steps stay open. The protocol is twelve
 * cards; on a phone screen that is a wall to scroll, so the page shows the
 * next step and the two steps that follow it in time, then folds the rest into
 * one row. Ritual settings use the default full protocol, including switched
 * off steps, so those cards stay reachable. Tonight can pass the enabled keys
 * as [visibleAndHidden]'s `availableKeys`, and both the visible slice and the
 * hidden count then describe only the cards that page lists.
 */
object RitualFold {

    /** Live step plus the steps that stay open after it. */
    val VISIBLE_AFTER_NEXT: Int = 2

    /**
     * Which protocol steps stay open, and how many the fold row stands for.
     * The anchor is [NightPlan.nextStep], so the lead card tracks the active
     * plan's time order. Before bedtime, `lights_out` remains the fallback
     * anchor when no timed step is left. At or after lights-out every card is
     * folded. The visible slice follows the full protocol's effective time
     * order so disabled steps inside the window stay reachable.
     */
    fun visibleAndHidden(
        plan: NightPlan,
        now: ZonedDateTime,
        offsetOverrides: Map<String, Int> = emptyMap(),
        availableKeys: Set<String> = WindDownProtocol.steps.mapTo(mutableSetOf()) { it.key },
    ): Pair<List<RitualStepSpec>, Int> {
        val steps = WindDownProtocol.steps
            .filter { it.key in availableKeys }
            .sortedBy { offsetOverrides[it.key] ?: it.offsetMinutes }
        if (!now.isBefore(plan.bedtime)) {
            return emptyList<RitualStepSpec>() to steps.size
        }

        val nextKey = plan.nextStep(now)?.spec?.key
        val start = steps.indexOfFirst { it.key == nextKey }
            .takeIf { it >= 0 }
            ?: steps.indexOfFirst { it.key == LIGHTS_OUT_KEY }
        if (start < 0) {
            return emptyList<RitualStepSpec>() to steps.size
        }

        val visibleEnd = (start + VISIBLE_AFTER_NEXT + 1).coerceAtMost(steps.size)
        val visible = steps.subList(start, visibleEnd).toList()
        return visible to (steps.size - visible.size)
    }

    private const val LIGHTS_OUT_KEY = "lights_out"
}
