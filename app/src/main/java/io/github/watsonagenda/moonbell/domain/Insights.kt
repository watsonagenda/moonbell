package io.github.watsonagenda.moonbell.domain

import io.github.watsonagenda.moonbell.data.MoonbellSettings
import io.github.watsonagenda.moonbell.data.AuditEntry
import io.github.watsonagenda.moonbell.data.AuditLog
import io.github.watsonagenda.moonbell.data.UsageEvent
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.abs

/** Persisted per-night confirmation, kept local for the weekly/monthly report. */
data class NightLogEntry(
    val nightEpochDay: Long,
    /** Planned lights-out for this night, frozen so later schedule edits do not rewrite history. */
    val bedtimeEpochMs: Long = 0L,
    val ackedAtEpochMs: Long,
    val streak: Int,
)

/** One confirmed night, reduced to the numbers the report needs. */
data class NightInsight(
    val night: LocalDate,
    val ackedAt: ZonedDateTime,
    /** Positive = confirmed after lights-out, negative = before it. */
    val delayMinutes: Long,
    val borrowedMinutes: Int,
    val nudgeCount: Int,
    val topApp: String?,
)

data class BorrowComparison(
    val borrowedNights: Int,
    val plainNights: Int,
    val borrowedAverageDelay: Double,
    val plainAverageDelay: Double,
) {
    val differenceMinutes: Double get() = borrowedAverageDelay - plainAverageDelay
}

data class WeekdayComparison(
    val weekdayNights: Int,
    val weekendNights: Int,
    val weekdayAverageDelay: Double,
    val weekendAverageDelay: Double,
) {
    /** Positive = weekends confirmed later than weekdays (the social-jetlag direction). */
    val differenceMinutes: Double get() = weekendAverageDelay - weekdayAverageDelay
}

/**
 * Night-to-night stability of the confirmation offset: the mean absolute
 * change between adjacent calendar nights. Lower is steadier.
 */
data class RegularitySummary(
    val pairedNights: Int,
    val averageChangeMinutes: Double,
)

data class ExperimentComparison(
    val experiment: RitualExperiment,
    val baselineNights: Int,
    val experimentNights: Int,
    val baselineAverageDelay: Double?,
    val experimentAverageDelay: Double?,
    val active: Boolean,
    val finished: Boolean,
    val daysLeft: Long,
) {
    val differenceMinutes: Double?
        get() {
            val base = baselineAverageDelay ?: return null
            val during = experimentAverageDelay ?: return null
            return during - base
        }
}

enum class ExperimentResultDirection { SAME, EXPECTED, OPPOSITE }

fun ExperimentComparison.resultDirection(): ExperimentResultDirection? =
    resultDirection(experiment.deltaMinutes, differenceMinutes)

fun ExperimentArchive.resultDirection(): ExperimentResultDirection? =
    resultDirection(deltaMinutes, differenceMinutes)

private fun resultDirection(
    deltaMinutes: Int,
    differenceMinutes: Double?,
): ExperimentResultDirection? {
    val difference = differenceMinutes ?: return null
    return when {
        abs(difference) < 2 -> ExperimentResultDirection.SAME
        (deltaMinutes < 0) == (difference < 0) -> ExperimentResultDirection.EXPECTED
        else -> ExperimentResultDirection.OPPOSITE
    }
}

/** Two same-direction runs of the same setup guard against one noisy week. */
fun canKeepExperimentResult(
    experiment: RitualExperiment,
    comparison: ExperimentComparison,
    history: List<ExperimentArchive>,
): Boolean {
    if (!comparison.finished) return false
    val direction = resultDirection(
        experiment.deltaMinutes,
        comparison.differenceMinutes,
    ) ?: return false
    if (direction == ExperimentResultDirection.SAME) return false
    val previous = history
        .filter {
            it.stepKey == experiment.stepKey &&
                it.deltaMinutes == experiment.deltaMinutes
        }
        .maxByOrNull { it.endEpochDay } ?: return false
    return previous.resultDirection() == direction
}

data class InsightsReport(
    val start: LocalDate,
    val end: LocalDate,
    val periodDays: Int,
    val nights: List<NightInsight>,
    val confirmedNights: Int,
    val averageDelayMinutes: Double?,
    /** Average delay of the equally long period before this one, when it has nights. */
    val previousAverageDelayMinutes: Double? = null,
    val borrowedMinutes: Int,
    val nudgeCount: Int,
    val topApp: String?,
    val borrowComparison: BorrowComparison?,
    val weekdayComparison: WeekdayComparison? = null,
    val regularity: RegularitySummary? = null,
    val experiment: ExperimentComparison?,
    val experimentHistory: List<ExperimentArchive> = emptyList(),
    val latestNight: NightInsight?,
    /** Count of wake-anchor notes actually posted for nights in this period. */
    val morningAnchorNoteCount: Int = 0,
    val morningAnchorEnabled: Boolean = false,
    /** Count of quiet late-night reminders that actually posted in this period. */
    val lateNightReminderCount: Int = 0,
)

/**
 * Pure local analytics: no network, no identifiers, only the settings file the
 * app already owns. Every public input is explicit so the JVM tests can run
 * without Android.
 */
object InsightsEngine {

    const val BORROW_REPLY = "borrow"

    fun report(
        settings: MoonbellSettings,
        now: ZonedDateTime,
        periodDays: Int,
        auditEvents: List<AuditEntry> = emptyList(),
    ): InsightsReport {
        val days = periodDays.coerceIn(1, 90)
        val end = now.toLocalDate()
        val start = end.minusDays(days - 1L)
        val eventMap = usageByNight(settings, now.zone)
        val nights = confirmedNights(settings, eventMap, now.zone, start, end)
        val previousNights = confirmedNights(
            settings,
            eventMap,
            now.zone,
            start.minusDays(days.toLong()),
            start.minusDays(1),
        )

        val periodEvents = eventMap
            .filterKeys { !it.isBefore(start) && !it.isAfter(end) }
            .values
            .flatten()
        val borrowEvents = periodEvents.count { it.reply == BORROW_REPLY }
        val nudgeEvents = periodEvents.filter {
            it.reply != BORROW_REPLY && it.reply !in UsageLedger.MARKER_REPLIES
        }

        return InsightsReport(
            start = start,
            end = end,
            periodDays = days,
            nights = nights,
            confirmedNights = nights.size,
            averageDelayMinutes = nights
                .map { it.delayMinutes.toDouble() }
                .takeIf { it.isNotEmpty() }
                ?.average(),
            previousAverageDelayMinutes = previousNights
                .map { it.delayMinutes.toDouble() }
                .takeIf { it.isNotEmpty() }
                ?.average(),
            borrowedMinutes = borrowEvents * UsageLedger.BORROW_STEP_MINUTES,
            nudgeCount = nudgeEvents.size,
            topApp = topApp(nudgeEvents),
            borrowComparison = borrowComparison(nights),
            weekdayComparison = weekdayComparison(nights),
            regularity = regularity(nights),
            experiment = experimentComparison(settings, now),
            experimentHistory = settings.experimentHistory,
            latestNight = nights.maxByOrNull { it.night },
            morningAnchorNoteCount = morningAnchorNoteCount(settings, start, end),
            morningAnchorEnabled = settings.morningAnchorEnabled,
            lateNightReminderCount = lateNightReminderCount(
                events = auditEvents,
                settings = settings,
                zone = now.zone,
                start = start,
                end = end,
            ),
        )
    }

    fun experimentComparison(
        settings: MoonbellSettings,
        now: ZonedDateTime,
    ): ExperimentComparison? {
        val experiment = settings.experiment ?: return null
        val eventMap = usageByNight(settings, now.zone)
        val allNights = confirmedNights(
            settings,
            eventMap,
            now.zone,
            experiment.baselineStart,
            experiment.end,
        )
        val baseline = allNights.filter {
            !it.night.isBefore(experiment.baselineStart) && !it.night.isAfter(experiment.baselineEnd)
        }
        val during = allNights.filter {
            !it.night.isBefore(experiment.start) && !it.night.isAfter(experiment.end)
        }
        // Judge the run against the bed-night the rest of the app is showing,
        // which stays on the previous night until the 8-hour window ends.
        val night = SleepPlanEngine.currentNight(now, settings.bedtime)
        return ExperimentComparison(
            experiment = experiment,
            baselineNights = baseline.size,
            experimentNights = during.size,
            baselineAverageDelay = baseline.map { it.delayMinutes.toDouble() }
                .takeIf { it.isNotEmpty() }
                ?.average(),
            experimentAverageDelay = during.map { it.delayMinutes.toDouble() }
                .takeIf { it.isNotEmpty() }
                ?.average(),
            active = experiment.isActive(night),
            finished = experiment.isFinished(night),
            daysLeft = experiment.daysLeft(night),
        )
    }

    private fun confirmedNights(
        settings: MoonbellSettings,
        eventMap: Map<LocalDate, List<UsageEvent>>,
        zone: ZoneId,
        start: LocalDate,
        end: LocalDate,
    ): List<NightInsight> {
        return settings.nightLog
            .asSequence()
            .filter { it.ackedAtEpochMs > 0 }
            .map { it to LocalDate.ofEpochDay(it.nightEpochDay) }
            .filter { (_, night) -> !night.isBefore(start) && !night.isAfter(end) }
            .distinctBy { it.second }
            .sortedBy { it.second }
            .map { (record, night) -> insight(settings, record, night, eventMap, zone) }
            .toList()
    }

    private fun insight(
        settings: MoonbellSettings,
        record: NightLogEntry,
        night: LocalDate,
        eventMap: Map<LocalDate, List<UsageEvent>>,
        zone: ZoneId,
    ): NightInsight {
        val bedtime = if (record.bedtimeEpochMs > 0L) {
            Instant.ofEpochMilli(record.bedtimeEpochMs).atZone(zone)
        } else {
            SleepPlanEngine.bedtimeInstant(night, settings.bedtime, zone)
        }
        val ackedAt = Instant.ofEpochMilli(record.ackedAtEpochMs).atZone(zone)
        val events = eventMap[night].orEmpty()
        return NightInsight(
            night = night,
            ackedAt = ackedAt,
            delayMinutes = Duration.between(bedtime, ackedAt).toMinutes(),
            borrowedMinutes = events.count { it.reply == BORROW_REPLY } *
                UsageLedger.BORROW_STEP_MINUTES,
            nudgeCount = events.count {
                it.reply != BORROW_REPLY && it.reply !in UsageLedger.MARKER_REPLIES
            },
            topApp = topApp(
                events.filter {
                    it.reply != BORROW_REPLY && it.reply !in UsageLedger.MARKER_REPLIES
                },
            ),
        )
    }

    private fun usageByNight(
        settings: MoonbellSettings,
        zone: ZoneId,
    ): Map<LocalDate, List<UsageEvent>> {
        return settings.usageEvents
            .filter { it.epochMs > 0 }
            .groupBy { event ->
                val at = Instant.ofEpochMilli(event.epochMs).atZone(zone)
                SleepPlanEngine.currentNight(at, settings.bedtime)
            }
    }

    private fun morningAnchorNoteCount(
        settings: MoonbellSettings,
        start: LocalDate,
        end: LocalDate,
    ): Int = settings.morningAnchorNoteDays.count { day ->
        val night = LocalDate.ofEpochDay(day)
        !night.isBefore(start) && !night.isAfter(end)
    }

    private fun lateNightReminderCount(
        events: List<AuditEntry>,
        settings: MoonbellSettings,
        zone: ZoneId,
        start: LocalDate,
        end: LocalDate,
    ): Int {
        if (!settings.lateNightPullBackEnabled || !settings.usageNudgesEnabled) {
            return 0
        }
        return events.count { event ->
            event.event == AuditLog.EVENT_LATE_NIGHT_FIRED &&
                event.night(settings, zone).let { night -> !night.isBefore(start) && !night.isAfter(end) }
        }
    }

    private fun topApp(events: List<UsageEvent>): String? = events
        .filter { it.appLabel.isNotBlank() }
        .groupingBy { it.appLabel }
        .eachCount()
        .maxByOrNull { it.value }
        ?.key

    private fun borrowComparison(nights: List<NightInsight>): BorrowComparison? {
        val borrowed = nights.filter { it.borrowedMinutes > 0 }
        val plain = nights.filter { it.borrowedMinutes == 0 }
        if (borrowed.isEmpty() || plain.isEmpty()) return null
        return BorrowComparison(
            borrowedNights = borrowed.size,
            plainNights = plain.size,
            borrowedAverageDelay = borrowed.map { it.delayMinutes.toDouble() }.average(),
            plainAverageDelay = plain.map { it.delayMinutes.toDouble() }.average(),
        )
    }

    /**
     * Weekday vs weekend confirmation delay. A large gap is the local "social
     * jetlag" signal: weekends drift later, then Monday morning hurts.
     */
    fun weekdayComparison(nights: List<NightInsight>): WeekdayComparison? {
        val weekday = nights.filter { it.night.dayOfWeek.value <= 5 }
        val weekend = nights.filter { it.night.dayOfWeek.value >= 6 }
        if (weekday.isEmpty() || weekend.isEmpty()) return null
        return WeekdayComparison(
            weekdayNights = weekday.size,
            weekendNights = weekend.size,
            weekdayAverageDelay = weekday.map { it.delayMinutes.toDouble() }.average(),
            weekendAverageDelay = weekend.map { it.delayMinutes.toDouble() }.average(),
        )
    }

    /**
     * Night-to-night stability of the confirmation offset. Only adjacent
     * calendar nights count as a pair; gaps are skipped rather than imputed,
     * so a week away from home does not read as irregularity.
     */
    fun regularity(nights: List<NightInsight>): RegularitySummary? {
        val sorted = nights.sortedBy { it.night }
        val changes = sorted.zipWithNext()
            .filter { (a, b) -> a.night.plusDays(1) == b.night }
            .map { (a, b) -> abs(b.delayMinutes - a.delayMinutes).toDouble() }
        if (changes.isEmpty()) return null
        return RegularitySummary(
            pairedNights = changes.size,
            averageChangeMinutes = changes.average(),
        )
    }
}
