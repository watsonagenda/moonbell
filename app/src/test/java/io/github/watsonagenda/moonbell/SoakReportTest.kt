package io.github.watsonagenda.moonbell

import io.github.watsonagenda.moonbell.data.AuditEntry
import io.github.watsonagenda.moonbell.data.AuditLog
import io.github.watsonagenda.moonbell.data.MoonbellSettings
import io.github.watsonagenda.moonbell.data.SoakReport
import io.github.watsonagenda.moonbell.data.UsageEvent
import io.github.watsonagenda.moonbell.domain.NightLogEntry
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The soak report must keep a night that never rang visible — an empty row is
 * the evidence a missing reminder leaves behind.
 */
class SoakReportTest {

    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")
    private val bedtime: LocalTime = LocalTime.of(22, 0)

    private val settings = MoonbellSettings(bedtime = bedtime, wakeTime = LocalTime.of(6, 30))

    private fun nowAt(night: LocalDate, hour: Int, minute: Int): ZonedDateTime =
        ZonedDateTime.of(night, LocalTime.of(hour, minute), zone)

    private fun entry(
        event: String,
        detail: String,
        at: ZonedDateTime,
        nightEpochDay: Long? = null,
    ) = AuditEntry(
        timestampMs = at.toInstant().toEpochMilli(),
        event = event,
        detail = detail,
        nightEpochDay = nightEpochDay,
    )

    @Test
    fun keepsThirtyRowsAndKeepsMissedNightsAsBlankRows() {
        val tonight = LocalDate.of(2026, 12, 15)
        val now = nowAt(tonight, 8, 0)
        // Only one night of chain, two weeks ago: the other 29 rows must survive.
        val ranAt = nowAt(tonight.minusDays(14), 22, 0)
        val events = listOf(
            entry(
                AuditLog.EVENT_STEP_FIRED,
                "lights_out",
                ranAt,
                tonight.minusDays(14).toEpochDay(),
            ),
        )

        val nights = SoakReport.nights(events, settings, now)

        assertEquals(SoakReport.WINDOW_NIGHTS, nights.size)
        assertEquals(tonight.minusDays(30), nights.first().night)
        assertEquals(tonight.minusDays(1), nights.last().night)
        val ranNight = nights.first { it.night == LocalDate.of(2026, 12, 1) }
        assertEquals(ranAt, ranNight.lightsOutFiredAt)
        assertEquals(29, nights.count { it.lightsOutFiredAt == null })
    }

    @Test
    fun daytimeExportEndsWithLastNightAndExcludesTonight() {
        val tonight = LocalDate.of(2026, 12, 15)
        val now = nowAt(tonight, 10, 0)

        val nights = SoakReport.nights(emptyList(), settings, now)

        assertEquals(tonight.minusDays(1), nights.last().night)
        assertEquals(tonight.minusDays(30), nights.first().night)
        assertTrue(nights.none { it.night == tonight })
    }

    @Test
    fun windowSwitchesToTonightOnlyOnceLightsOutHasStarted() {
        val tonight = LocalDate.of(2026, 12, 15)
        val lastStartedNight = tonight.minusDays(1)

        listOf(
            nowAt(tonight, 0, 10),
            nowAt(tonight, 5, 59),
            nowAt(tonight, 6, 0),
        ).forEach { now ->
            assertEquals(lastStartedNight, SoakReport.window(now, bedtime).last())
        }
        assertEquals(tonight, SoakReport.window(nowAt(tonight, 22, 0), bedtime).last())
    }

    @Test
    fun inProgressNightStillExports() {
        val tonight = LocalDate.of(2026, 12, 15)
        // After lights-out but inside the night window: the night in progress counts.
        val now = nowAt(tonight, 23, 30)

        val nights = SoakReport.nights(emptyList(), settings, now)

        assertEquals(tonight, nights.last().night)
    }

    @Test
    fun nightLogWinsOverInferenceForPlannedAndConfirmed() {
        val tonight = LocalDate.of(2026, 12, 15)
        val night = LocalDate.of(2026, 12, 14)
        val planned = nowAt(night, 21, 30)
        val confirmed = nowAt(night, 21, 52)
        val withLog = settings.copy(
            nightLog = listOf(
                NightLogEntry(
                    nightEpochDay = night.toEpochDay(),
                    bedtimeEpochMs = planned.toInstant().toEpochMilli(),
                    ackedAtEpochMs = confirmed.toInstant().toEpochMilli(),
                    streak = 3,
                ),
            ),
        )

        val row = SoakReport.nights(emptyList(), withLog, nowAt(tonight, 8, 0))
            .first { it.night == night }

        assertEquals(planned, row.plannedLightsOutAt)
        assertEquals(confirmed, row.confirmedAt)
    }

    @Test
    fun plannedLightsOutFallsBackToCurrentBedtimeWithoutFrozenRecord() {
        val tonight = LocalDate.of(2026, 12, 15)
        val night = LocalDate.of(2026, 12, 14)

        val row = SoakReport.nights(emptyList(), settings, nowAt(tonight, 8, 0))
            .first { it.night == night }

        assertEquals(ZonedDateTime.of(night, bedtime, zone), row.plannedLightsOutAt)
        assertNull(row.confirmedAt)
    }

    @Test
    fun countsOnlyBorrowRepliesWithinTheNight() {
        val tonight = LocalDate.of(2026, 12, 15)
        val night = LocalDate.of(2026, 12, 14)
        val planned = ZonedDateTime.of(night, bedtime, zone)
        val withEvents = settings.copy(
            usageEvents = listOf(
                // In-night borrow: 5 minutes.
                UsageEvent(planned.plusMinutes(30).toInstant().toEpochMilli(), "抖音", "borrow"),
                // A second in-night borrow: another 5.
                UsageEvent(planned.plusHours(1).toInstant().toEpochMilli(), "抖音", "borrow"),
                // Other replies are not borrows.
                UsageEvent(planned.plusMinutes(40).toInstant().toEpochMilli(), "抖音", "chatting"),
                // The previous night's borrow must not land on this one.
                UsageEvent(planned.minusDays(1).toInstant().toEpochMilli(), "抖音", "borrow"),
            ),
        )

        val row = SoakReport.nights(emptyList(), withEvents, nowAt(tonight, 8, 0))
            .first { it.night == night }

        assertEquals(10, row.borrowedMinutes)
    }

    @Test
    fun borrowAfterMidnightStaysOnTheSameNight() {
        val tonight = LocalDate.of(2026, 12, 15)
        val night = LocalDate.of(2026, 12, 14)
        val planned = ZonedDateTime.of(night, bedtime, zone)
        val withEvents = settings.copy(
            usageEvents = listOf(
                // 00:30 the next calendar day is still the night in progress.
                UsageEvent(
                    planned.plusHours(2).plusMinutes(30).toInstant().toEpochMilli(),
                    "抖音",
                    "borrow",
                ),
                // But the following evening's lights-out starts the next night.
                UsageEvent(
                    planned.plusDays(1).toInstant().toEpochMilli(),
                    "抖音",
                    "borrow",
                ),
            ),
        )

        val rows = SoakReport.nights(emptyList(), withEvents, nowAt(tonight.plusDays(1), 8, 0))

        assertEquals(5, rows.first { it.night == night }.borrowedMinutes)
        assertEquals(5, rows.first { it.night == night.plusDays(1) }.borrowedMinutes)
    }

    @Test
    fun separatesCheckArrivalFromNotificationSent() {
        val tonight = LocalDate.of(2026, 12, 15)
        val night = LocalDate.of(2026, 12, 14)
        val check90 = ZonedDateTime.of(night.plusDays(1), LocalTime.of(23, 30), zone)
        val check180 = ZonedDateTime.of(night.plusDays(2), LocalTime.of(2, 30), zone)
        val events = listOf(
            // +90: the alarm arrived, but no notification was needed or sent.
            entry(AuditLog.EVENT_LATE_NIGHT_CHECK, "90", check90, night.toEpochDay()),
            // +180: the alarm arrived and the notification was posted.
            entry(AuditLog.EVENT_LATE_NIGHT_CHECK, "180", check180, night.toEpochDay()),
            entry(AuditLog.EVENT_LATE_NIGHT_FIRED, "180", check180.plusSeconds(5), night.toEpochDay()),
        )

        val row = SoakReport.nights(events, settings, nowAt(tonight, 8, 0))
            .first { it.night == night }

        assertEquals(check90, row.check90At)
        assertNull(row.fired90At)
        assertEquals(check180, row.check180At)
        assertEquals(check180.plusSeconds(5), row.fired180At)
    }

    @Test
    fun legacyEventsWithoutNightKeyMapThroughTheNightWindow() {
        val tonight = LocalDate.of(2026, 12, 15)
        val night = LocalDate.of(2026, 12, 14)
        val beforeMidnight = ZonedDateTime.of(night, LocalTime.of(23, 50), zone)
        val afterMidnight = ZonedDateTime.of(night.plusDays(1), LocalTime.of(0, 10), zone)

        val events = listOf(
            entry(AuditLog.EVENT_STEP_FIRED, "lights_out", beforeMidnight, null),
            entry(AuditLog.EVENT_LATE_NIGHT_CHECK, "90", afterMidnight, null),
        )

        val rows = SoakReport.nights(events, settings, nowAt(tonight, 8, 0))
            .filter { it.night == night }

        assertEquals(1, rows.size)
        assertEquals(beforeMidnight, rows.single().lightsOutFiredAt)
        assertEquals(afterMidnight, rows.single().check90At)
    }

    @Test
    fun csvHeaderIsFixedAndEmptyCellsStayEmpty() {
        val tonight = LocalDate.of(2026, 12, 15)
        val csv = SoakReport.renderCsv(SoakReport.nights(emptyList(), settings, nowAt(tonight, 8, 0)))

        val lines = csv.split("\r\n")
        assertEquals(
            "night,planned_lights_out_at,lights_out_fired_at,confirmed_at,borrowed_minutes," +
                "late_night_90_checked_at,late_night_90_fired_at,late_night_180_checked_at,late_night_180_fired_at",
            lines.first(),
        )
        assertEquals(SoakReport.WINDOW_NIGHTS + 1, lines.filter { it.isNotEmpty() }.size)
        val blankRow = lines[1].split(',')
        assertEquals(9, blankRow.size)
        // No "null" text may leak into the cells.
        assertTrue(lines[1].contains("null").not())
        // A night with no record still shows its planned lights-out, inferred
        // from the bedtime in effect; only the chain events stay empty.
        assertEquals("2026-11-15T22:00+08:00", blankRow[1])
        assertTrue(blankRow[2].isEmpty())
        assertTrue(blankRow[3].isEmpty())
        assertTrue(blankRow[5].isEmpty())
        assertTrue(blankRow[6].isEmpty())
    }

    @Test
    fun csvFormatsTimestampsAndKeepsOneRowPerNight() {
        val tonight = LocalDate.of(2026, 12, 15)
        val night = LocalDate.of(2026, 12, 14)
        val ranAt = ZonedDateTime.of(night, bedtime, zone)
        val events = listOf(
            entry(AuditLog.EVENT_STEP_FIRED, "lights_out", ranAt, night.toEpochDay()),
        )

        val csv = SoakReport.renderCsv(SoakReport.nights(events, settings, nowAt(tonight, 8, 0)))

        val row = csv.split("\r\n").first { it.startsWith("2026-12-14") }
        val cells = row.split(',')
        assertEquals(9, cells.size)
        assertEquals("2026-12-14T22:00+08:00", cells[1])
        assertEquals("2026-12-14T22:00+08:00", cells[2])
        assertEquals("0", cells[4])
    }

    @Test
    fun csvEscapesCommasQuotesAndNewlines() {
        assertEquals("plain", SoakReport.escapeCsvField("plain"))
        assertEquals("\"a,b\"", SoakReport.escapeCsvField("a,b"))
        assertEquals("\"a\"\"b\"", SoakReport.escapeCsvField("a\"b"))
        assertEquals("\"a\nb\"", SoakReport.escapeCsvField("a\nb"))
        assertEquals("\"a\rb\"", SoakReport.escapeCsvField("a\rb"))
    }

    @Test
    fun aRedeliveredAlarmReportsTheTimeThatActuallySounded() {
        val tonight = LocalDate.of(2026, 12, 15)
        val night = LocalDate.of(2026, 12, 14)
        val firstAttempt = ZonedDateTime.of(night, LocalTime.of(22, 0), zone)
        // Doze can redeliver inside the 60-minute window, so one night can
        // legitimately hold two lights_out entries. The report must name the
        // delivery that actually sounded, not the first attempt, whatever
        // order the caller passes the events in.
        val redelivered = firstAttempt.plusMinutes(25)
        val ordered = listOf(
            entry(AuditLog.EVENT_STEP_FIRED, "lights_out", firstAttempt, night.toEpochDay()),
            entry(AuditLog.EVENT_STEP_FIRED, "lights_out", redelivered, night.toEpochDay()),
        )

        listOf(ordered, ordered.reversed()).forEach { events ->
            val row = SoakReport.nights(events, settings, nowAt(tonight, 8, 0))
                .first { it.night == night }

            assertEquals(redelivered, row.lightsOutFiredAt)
        }
    }
}
