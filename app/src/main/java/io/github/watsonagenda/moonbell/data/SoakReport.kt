package io.github.watsonagenda.moonbell.data

import io.github.watsonagenda.moonbell.domain.InsightsEngine
import io.github.watsonagenda.moonbell.domain.SleepPlanEngine
import io.github.watsonagenda.moonbell.domain.UsageLedger
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/**
 * One row of the real-device soak report: one night of the reminder chain,
 * flattened for a spreadsheet. A night that never rang still gets a row with
 * empty cells — that is the whole point of the report, because a silently
 * missed night must not disappear from the record.
 */
data class SoakNight(
    val night: LocalDate,
    val plannedLightsOutAt: ZonedDateTime?,
    val lightsOutFiredAt: ZonedDateTime?,
    val confirmedAt: ZonedDateTime?,
    val borrowedMinutes: Int,
    val check90At: ZonedDateTime?,
    val fired90At: ZonedDateTime?,
    val check180At: ZonedDateTime?,
    val fired180At: ZonedDateTime?,
)

/**
 * The soak report the app hands to the user for the 30-night real-device run:
 * every night of the window, in order, with the chain events that actually
 * happened. Purely local data in, purely local text out — no network, no
 * identifiers, nothing to upload.
 */
object SoakReport {

    /** Nights of chain the report keeps. Long enough for a 30-night run plus slack. */
    const val WINDOW_NIGHTS = 30

    private val CSV_HEADER = listOf(
        "night",
        "planned_lights_out_at",
        "lights_out_fired_at",
        "confirmed_at",
        "borrowed_minutes",
        "late_night_90_checked_at",
        "late_night_90_fired_at",
        "late_night_180_checked_at",
        "late_night_180_fired_at",
    )

    /**
     * The nights the report covers. [now] bounds the window so a daytime export
     * ends with last night and never claims a night that has not started.
     */
    fun window(now: ZonedDateTime, bedtime: LocalTime): List<LocalDate> {
        val current = SleepPlanEngine.currentNight(now, bedtime)
        val currentLightsOut = SleepPlanEngine.bedtimeInstant(current, bedtime, now.zone)
        val lastNight = if (now.isBefore(currentLightsOut)) {
            current.minusDays(1)
        } else {
            current
        }
        return (WINDOW_NIGHTS - 1 downTo 0).map { lastNight.minusDays(it.toLong()) }
    }

    /**
     * Builds the per-night rows. Audit events written before this feature
     * existed carry no night key, so they are mapped back through the
     * night-window rule; the record is then unambiguous.
     */
    fun nights(
        auditEvents: List<AuditEntry>,
        settings: MoonbellSettings,
        now: ZonedDateTime,
    ): List<SoakNight> {
        val zone = now.zone
        val resolved = auditEvents.map { it to it.night(settings, zone) }
        val nightLog = settings.nightLog.associateBy { it.nightEpochDay }
        val borrowEvents = settings.usageEvents
            .filter { it.reply == InsightsEngine.BORROW_REPLY }
        return window(now, settings.bedtime).map { night ->
            val record = nightLog[night.toEpochDay()]
            val events = resolved.filter { it.second == night }
            val plannedFromLog = record?.bedtimeEpochMs
                ?.takeIf { it > 0L }
                ?.let { Instant.ofEpochMilli(it).atZone(zone) }
            val planned = plannedFromLog
                ?: SleepPlanEngine.bedtimeInstant(night, settings.bedtime, zone)
            // The next night's lights-out closes this night's borrow window,
            // which is what keeps a 00:30 borrow attached to the right row.
            val nextLightsOut = SleepPlanEngine.bedtimeInstant(
                night.plusDays(1),
                settings.bedtime,
                zone,
            )
            // The delivery that actually sounded, not the first attempt: an
            // in-window redelivery can leave two lights_out entries on one
            // night, and the report has to name the later one. Selecting by
            // timestamp rather than by list position keeps that true whatever
            // order the caller passes events in.
            val fired = events
                .filter {
                    it.first.event == AuditLog.EVENT_STEP_FIRED && it.first.detail == "lights_out"
                }
                .maxByOrNull { it.first.timestampMs }
                ?.first?.at(zone)
            SoakNight(
                night = night,
                plannedLightsOutAt = planned,
                lightsOutFiredAt = fired,
                confirmedAt = record?.ackedAtEpochMs
                    ?.takeIf { it > 0L }
                    ?.let { Instant.ofEpochMilli(it).atZone(zone) },
                // A borrow belongs to the night it was taken in, not to a clock
                // day: after midnight it is still the same night in progress.
                borrowedMinutes = borrowEvents
                    .filter { it.epochMs >= planned.toInstant().toEpochMilli() }
                    .filter { it.epochMs < nextLightsOut.toInstant().toEpochMilli() }
                    .size * UsageLedger.BORROW_STEP_MINUTES,
                check90At = events
                    .filter {
                        it.first.event == AuditLog.EVENT_LATE_NIGHT_CHECK && it.first.detail == "90"
                    }
                    .maxByOrNull { it.first.timestampMs }
                    ?.first?.at(zone),
                fired90At = events
                    .filter {
                        it.first.event == AuditLog.EVENT_LATE_NIGHT_FIRED && it.first.detail == "90"
                    }
                    .maxByOrNull { it.first.timestampMs }
                    ?.first?.at(zone),
                check180At = events
                    .filter {
                        it.first.event == AuditLog.EVENT_LATE_NIGHT_CHECK && it.first.detail == "180"
                    }
                    .maxByOrNull { it.first.timestampMs }
                    ?.first?.at(zone),
                fired180At = events
                    .filter {
                        it.first.event == AuditLog.EVENT_LATE_NIGHT_FIRED && it.first.detail == "180"
                    }
                    .maxByOrNull { it.first.timestampMs }
                    ?.first?.at(zone),
            )
        }
    }

    /** Spreadsheet-ready CSV with a fixed header, CRLF rows and ISO-8601 timestamps. */
    fun renderCsv(nights: List<SoakNight>): String {
        val builder = StringBuilder()
        builder.append(CSV_HEADER.joinToString(","))
        builder.append("\r\n")
        nights.forEach { night ->
            listOf(
                night.night.format(DATE),
                night.plannedLightsOutAt?.let { TIME.format(it) }.orEmpty(),
                night.lightsOutFiredAt?.let { TIME.format(it) }.orEmpty(),
                night.confirmedAt?.let { TIME.format(it) }.orEmpty(),
                night.borrowedMinutes.toString(),
                night.check90At?.let { TIME.format(it) }.orEmpty(),
                night.fired90At?.let { TIME.format(it) }.orEmpty(),
                night.check180At?.let { TIME.format(it) }.orEmpty(),
                night.fired180At?.let { TIME.format(it) }.orEmpty(),
            ).forEach { field ->
                builder.append(escapeCsvField(field))
                builder.append(',')
            }
            // The last field above already wrote its comma; drop it before the newline.
            builder.setLength(builder.length - 1)
            builder.append("\r\n")
        }
        return builder.toString()
    }

    private val DATE: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    /**
     * Minute precision: a plan of 21:30 has no meaningful seconds column, and
     * the reader of this CSV is a person looking at last night.
     */
    private val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mmXXX")

    internal fun escapeCsvField(value: String): String {
        val needsQuotes = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        if (!needsQuotes) return value
        return "\"" + value.replace("\"", "\"\"") + "\""
    }
}
