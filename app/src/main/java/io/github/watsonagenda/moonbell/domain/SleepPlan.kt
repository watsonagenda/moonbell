package io.github.watsonagenda.moonbell.domain

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/**
 * How early an "I'm in bed" confirmation may arrive before lights-out. The
 * Quick Settings tile already opens the app within three hours; the shortcut,
 * widget and watch share this same window so none of them can mark tonight as
 * confirmed in the middle of the afternoon.
 */
const val ACK_EARLY_WINDOW_MINUTES: Long = 180

/**
 * How late an "I'm in bed" confirmation still counts. The reminder chain
 * stops 45 minutes after lights-out; past that the evening is over, so a tap
 * on yesterday's leftover notification is recorded, not treated as tonight
 * being confirmed on time.
 */
const val ACK_LATE_WINDOW_MINUTES: Long = 45

/** Which glyph the UI should show for a ritual step. */
enum class StepIcon { COFFEE, WINE, DINNER, DUMBBELL, LIGHT, LAPTOP, BATH, PHONE, BED, BRAIN, BOOK, MOON, SUN }

/** How solid the evidence behind a step is. Surfaced honestly in the UI. */
enum class EvidenceStrength { STRONG, MODERATE, WEAK, RITUAL }

/**
 * How a step's clock time reads. [MOMENT]: do the thing at that time.
 * [CUTOFF]: after that time the banned thing stays out until lights-out, so
 * the UI shows a window (cutoff → lights-out) instead of a single moment.
 */
enum class RitualStepKind { MOMENT, CUTOFF }

/** How many minutes before a cutoff its "still can choose" reminder fires. */
const val CUTOFF_REMINDER_LEAD_MINUTES: Long = 30L

/**
 * One step of the wind-down protocol. Offsets are minutes relative to lights-out
 * (negative = before bedtime, 0 = bedtime itself).
 */
data class RitualStepSpec(
    val key: String,
    val offsetMinutes: Int,
    val titleRes: Int,
    val bodyRes: Int,
    val icon: StepIcon,
    val strength: EvidenceStrength,
    val citationLabel: String? = null,
    val defaultEnabled: Boolean = true,
    val kind: RitualStepKind = RitualStepKind.MOMENT,
)

data class PlannedStep(val spec: RitualStepSpec, val at: ZonedDateTime)

/**
 * The one clock instant a reminder for [step] should fire. A [RitualStepKind.CUTOFF]
 * step warns while the choice still exists, [CUTOFF_REMINDER_LEAD_MINUTES] before its
 * deadline; a moment step fires at its own time. Returns null for reminders whose
 * moment has already passed, so a reschedule never backfills a missed alarm.
 */
fun reminderMomentFor(step: PlannedStep, now: ZonedDateTime): ZonedDateTime? {
    val reminderAt = when (step.spec.kind) {
        RitualStepKind.CUTOFF -> step.at.minusMinutes(CUTOFF_REMINDER_LEAD_MINUTES)
        RitualStepKind.MOMENT -> step.at
    }
    return if (reminderAt.isAfter(now)) reminderAt else null
}

/**
 * The receiver's gate for a cutoff reminder. The alarm may land up to one grace
 * window late, but never once the cutoff itself has arrived: by then the choice
 * is gone and a second nudge would only be an obituary.
 */
fun cutoffReminderStillDeliverable(step: PlannedStep, now: ZonedDateTime): Boolean =
    step.spec.kind != RitualStepKind.CUTOFF || now.isBefore(step.at)

enum class StepState { PAST, NEXT, UPCOMING, BEDTIME }

data class NightPlan(
    val nightOf: LocalDate,
    val bedtime: ZonedDateTime,
    val steps: List<PlannedStep>,
) {
    /** The first ritual step (excluding lights-out) that has not started yet. */
    fun nextStep(now: ZonedDateTime): PlannedStep? =
        steps.firstOrNull { it.spec.key != "lights_out" && it.at.isAfter(now) }

    fun stateOf(step: PlannedStep, now: ZonedDateTime): StepState = when {
        step.spec.key == "lights_out" -> StepState.BEDTIME
        step.at.isAfter(now) -> if (step == nextStep(now)) StepState.NEXT else StepState.UPCOMING
        else -> StepState.PAST
    }

    /**
     * A passed cutoff whose ban window (cutoff → lights-out) is still open.
     * After lights-out the window is over, even though [stateOf] keeps returning
     * PAST for the rest of the night in progress.
     */
    fun cutoffWindowOpen(step: PlannedStep, now: ZonedDateTime): Boolean =
        step.spec.kind == RitualStepKind.CUTOFF &&
            !step.at.isAfter(now) &&
            now.isBefore(bedtime)
}

object SleepPlanEngine {
    /** How long after lights-out a night still counts as "the night in progress". */
    const val NIGHT_WINDOW_HOURS = 8L

    /**
     * The instant of lights-out for a given "night of" evening. A bedtime before noon
     * (e.g. 00:30) is treated as the small hours after that evening, so it lands on the
     * next calendar day.
     */
    fun bedtimeInstant(nightOf: LocalDate, bedtime: LocalTime, zone: ZoneId): ZonedDateTime {
        val date = if (bedtime.isBefore(LocalTime.NOON)) nightOf.plusDays(1) else nightOf
        return ZonedDateTime.of(date, bedtime, zone)
    }

    private fun nightOfFor(bedtimeInstant: ZonedDateTime): LocalDate =
        if (bedtimeInstant.toLocalTime().isBefore(LocalTime.NOON)) {
            bedtimeInstant.toLocalDate().minusDays(1)
        } else {
            bedtimeInstant.toLocalDate()
        }

    /**
     * The first night a 7-day experiment should count. While tonight's
     * lights-out is still ahead that is the night in progress; once
     * lights-out has passed it is the next night, so an experiment started
     * late never claims a night that was confirmed before it existed.
     */
    fun firstExperimentNight(now: ZonedDateTime, bedtime: LocalTime): LocalDate {
        val night = currentNight(now, bedtime)
        return if (now.isBefore(bedtimeInstant(night, bedtime, now.zone))) night else night.plusDays(1)
    }

    /**
     * Which night the app should show right now: the night still in progress (within
     * [NIGHT_WINDOW_HOURS] of lights-out), otherwise the upcoming night.
     */
    fun currentNight(now: ZonedDateTime, bedtime: LocalTime): LocalDate {
        val today = now.toLocalDate()
        val candidates = (-1L..1L).map { bedtimeInstant(today.plusDays(it), bedtime, now.zone) }
        val last = candidates.filter { !it.isAfter(now) }.maxOrNull()
            ?: return nightOfFor(candidates.first())
        if (ChronoUnit.MINUTES.between(last, now) < NIGHT_WINDOW_HOURS * 60) {
            return nightOfFor(last)
        }
        return nightOfFor(candidates.first { it.isAfter(now) })
    }

    /**
     * The next occurrence of the wake time after [now]: today's if still ahead,
     * else tomorrow's. Both offsets of an ambiguous fall-back local time are
     * considered, so the repeated hour resolves to the next real occurrence.
     */
    fun nextWakeInstant(now: ZonedDateTime, wake: LocalTime): ZonedDateTime {
        val zone = now.zone
        val candidates = mutableListOf<ZonedDateTime>()
        for (dayOffset in 0L..1L) {
            val local = now.toLocalDate().plusDays(dayOffset).atTime(wake)
            val offsets = zone.rules.getValidOffsets(local)
            if (offsets.isEmpty()) {
                // The local time does not exist (spring-forward gap): java.time
                // shifts it forward to the first valid instant.
                candidates.add(local.atZone(zone))
            } else {
                offsets.forEach { candidates.add(local.atOffset(it).atZoneSameInstant(zone)) }
            }
        }
        return candidates.filter { it.isAfter(now) }.minOrNull() ?: candidates.maxOrNull()!!
    }

    fun planFor(
        nightOf: LocalDate,
        bedtime: LocalTime,
        zone: ZoneId,
        specs: List<RitualStepSpec>,
        enabledKeys: Set<String>,
        offsetOverrides: Map<String, Int> = emptyMap(),
    ): NightPlan {
        val bed = bedtimeInstant(nightOf, bedtime, zone)
        val steps = specs
            .filter { it.key in enabledKeys }
            .map { spec -> spec to (offsetOverrides[spec.key] ?: spec.offsetMinutes) }
            .sortedBy { it.second }
            .map { (spec, offset) -> PlannedStep(spec, bed.plusMinutes(offset.toLong())) }
        return NightPlan(nightOf, bed, steps)
    }
}

/**
 * The stubborn part: once lights-out arrives, keep nudging until the user confirms
 * they are in bed — firm at +10, firmer at +20, then continuing at +30, +35, +40
 * and +45. Nothing is scheduled after +45, so the morning alarm and future bedtime
 * cues stay salient. Minutes are relative to lights-out.
 */
object Escalation {
    val offsetsMinutes: List<Int> = listOf(10, 20, 30, 35, 40, 45)

    /** 1 = firm, 2 = stricter, 3 = continuing at +30, +35, +40 and +45. */
    fun toneTier(index: Int): Int = when {
        index <= 0 -> 1
        index == 1 -> 2
        else -> 3
    }
}
