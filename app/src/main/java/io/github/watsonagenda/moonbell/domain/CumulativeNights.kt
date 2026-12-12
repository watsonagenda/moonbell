package io.github.watsonagenda.moonbell.domain

/**
 * D050: the cumulative confirmed-nights counter. Only grows, never resets —
 * a missed night must never produce a "back to zero" number on a surface the
 * user looks at every night.
 */
object CumulativeNights {

    /**
     * The count after confirming a new night. [priorCount] is the stored value
     * before this confirmation; [priorLogSize] is the night-log entry count,
     * used once to seed the counter on the first confirmation after this code
     * ships (the log holds every prior confirmed night up to its cap).
     */
    fun afterConfirmation(priorCount: Int, priorLogSize: Int): Int =
        if (priorCount == 0) priorLogSize + 1 else priorCount + 1
}
