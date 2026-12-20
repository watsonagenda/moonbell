package io.github.watsonagenda.moonbell.domain

import java.time.ZonedDateTime

/**
 * 20-20-20 daytime eye care: after a long stretch of continuous screen use,
 * suggest looking at something about 6 m away for 20 seconds.
 *
 * The evidence is moderate, not perfect. A 2026 controlled study (PMID
 * 42929271) found that adhering to the rule during 40 minutes of continuous
 * digital work preserved accommodation and vergence measures compared with
 * non-adherence, and cross-sectional work (PMID 39559302) links prolonged
 * phone use to accommodation and convergence strain. The rule is explicitly
 * not a myopia treatment, so it behaves like a gentle habit, never a nag: a
 * cooldown and a daily cap keep it quiet, and the night belongs to the
 * wind-down chain.
 */
data class DayEyeCareInput(
    val enabled: Boolean,
    val usageAccessGranted: Boolean,
    val inDayWindow: Boolean,
    val continuousMinutes: Long,
    val minutesSinceLastReminder: Long?,
    val remindersToday: Int,
    val inEveningWindow: Boolean,
)

enum class DayEyeCareDecision { NUDGE, WAIT, SKIP }

object DayEyeCareRule {

    const val CONTINUOUS_USE_MINUTES = 40L
    const val COOLDOWN_MINUTES = 40L
    const val DAILY_CAP = 4
    const val CHECK_INTERVAL_MINUTES = 20L

    private const val DAY_START_HOUR = 8
    private const val DAY_END_HOUR = 22

    fun decide(input: DayEyeCareInput): DayEyeCareDecision = when {
        !input.enabled -> DayEyeCareDecision.SKIP
        !input.usageAccessGranted -> DayEyeCareDecision.SKIP
        !input.inDayWindow -> DayEyeCareDecision.SKIP
        input.inEveningWindow -> DayEyeCareDecision.SKIP
        input.remindersToday >= DAILY_CAP -> DayEyeCareDecision.SKIP
        (input.minutesSinceLastReminder ?: Long.MAX_VALUE) < COOLDOWN_MINUTES ->
            DayEyeCareDecision.WAIT
        input.continuousMinutes >= CONTINUOUS_USE_MINUTES -> DayEyeCareDecision.NUDGE
        else -> DayEyeCareDecision.WAIT
    }

    fun inDayWindow(now: ZonedDateTime): Boolean {
        val hour = now.hour
        return hour in DAY_START_HOUR until DAY_END_HOUR
    }

    /**
     * Where the current continuous-use session starts at [now], given what the
     * last check stored. A stored start survives only while the session is
     * provably continuous: it must lie inside today's day window, and the last
     * check must be recent. The overnight gap (no checks run 22:00-08:00) and
     * missed checks (doze, reboot) would otherwise read as hours of
     * "continuous" use that never happened.
     */
    fun sessionStart(
        now: ZonedDateTime,
        storedStartMs: Long,
        lastCheckMs: Long,
        foregroundApp: Boolean,
    ): Long {
        val nowMs = now.toInstant().toEpochMilli()
        val dayStartMs = now.toLocalDate()
            .atTime(DAY_START_HOUR, 0)
            .atZone(now.zone)
            .toInstant()
            .toEpochMilli()
        val continuous = storedStartMs != 0L &&
            storedStartMs >= dayStartMs &&
            lastCheckMs != 0L &&
            nowMs - lastCheckMs <= 2 * CHECK_INTERVAL_MINUTES * 60_000L
        return when {
            // No app in front ends the session outright.
            !foregroundApp -> 0L
            continuous -> storedStartMs
            else -> nowMs
        }
    }

    /**
     * Next moment a check should fire: 20 minutes ahead inside the day window,
     * otherwise the next day's start. Kept pure so the scheduler stays dumb.
     */
    fun nextCheck(now: ZonedDateTime): ZonedDateTime {
        val date = now.toLocalDate()
        val dayStart = date.atTime(DAY_START_HOUR, 0).atZone(now.zone)
        val dayEnd = date.atTime(DAY_END_HOUR, 0).atZone(now.zone)
        val candidate = now.plusMinutes(CHECK_INTERVAL_MINUTES)
        return when {
            candidate.isBefore(dayStart) -> dayStart
            candidate.isBefore(dayEnd) -> candidate
            else -> dayStart.plusDays(1)
        }
    }

    /**
     * Tomorrow's day start. Used once today's cap is spent: every remaining
     * check today would decide SKIP, so the chain can sleep until tomorrow
     * instead of waking every interval for nothing.
     */
    fun nextDayStart(now: ZonedDateTime): ZonedDateTime =
        now.toLocalDate().plusDays(1).atTime(DAY_START_HOUR, 0).atZone(now.zone)
}
