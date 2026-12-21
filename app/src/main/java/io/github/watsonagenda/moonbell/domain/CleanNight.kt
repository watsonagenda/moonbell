package io.github.watsonagenda.moonbell.domain

import io.github.watsonagenda.moonbell.data.MoonbellSettings
import java.time.LocalDate

/**
 * The one definition of a clean night (干净夜晚): the user confirmed bed and
 * used no escape hatch — nothing borrowed for this night and no active usage
 * snooze. The Tonight screen and the home widget both read this function so
 * the two surfaces can never disagree about the same night again. Pure JVM so
 * the unit tests can pin it.
 */
object CleanNight {

    /** Minutes actually borrowed for [nightOf]; 0 when the ledger is stale. */
    fun borrowedFor(settings: MoonbellSettings, nightOf: LocalDate): Int =
        if (settings.ledgerNightEpochDay == nightOf.toEpochDay()) {
            settings.borrowedTonightMinutes
        } else {
            0
        }

    /**
     * [acked] is the caller's `settings.isAckedFor(nightOf)`; [nowMs] is the
     * current instant in epoch millis. A snooze that expired exactly now no
     * longer breaks the night (`<=`).
     */
    fun isClean(
        settings: MoonbellSettings,
        nightOf: LocalDate,
        acked: Boolean,
        nowMs: Long,
    ): Boolean = acked &&
        borrowedFor(settings, nightOf) == 0 &&
        settings.usageSnoozeUntilEpochMs <= nowMs
}
