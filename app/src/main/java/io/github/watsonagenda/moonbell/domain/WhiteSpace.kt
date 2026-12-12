package io.github.watsonagenda.moonbell.domain

import java.time.LocalTime
import java.time.ZonedDateTime

/**
 * The daytime autonomy nudge: one quiet daily reminder that a pocket of
 * genuinely uncommitted time exists. Evidence: a 2024 randomized trial
 * (Sleep Health) found that restructuring daytime autonomy reduced bedtime
 * procrastination by 67% versus 12% for sleep-hygiene education alone —
 * the night is not where the deficit lives.
 */
object WhiteSpace {

    /** The next occurrence of the configured time, today when still ahead. */
    fun nextTrigger(now: ZonedDateTime, time: LocalTime): ZonedDateTime {
        val today = now.with(time)
        return if (today.isAfter(now)) today else today.plusDays(1)
    }
}
