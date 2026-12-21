package io.github.watsonagenda.moonbell.domain

/**
 * The window around a night's lights-out in which an "I'm in bed" tap counts.
 * Earlier taps would let a stray shortcut confirm the evening before it
 * starts; later taps belong to a stale notification from the night before,
 * not to an on-time confirmation.
 */
object AckWindow {
    fun accepts(ackedAtMs: Long, bedtimeMs: Long): Boolean =
        ackedAtMs >= bedtimeMs - ACK_EARLY_WINDOW_MINUTES * 60_000L &&
            ackedAtMs <= bedtimeMs + ACK_LATE_WINDOW_MINUTES * 60_000L
}
