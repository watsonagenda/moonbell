package io.github.watsonagenda.moonbell

import io.github.watsonagenda.moonbell.data.MoonbellSettings
import io.github.watsonagenda.moonbell.data.AuditEntry
import io.github.watsonagenda.moonbell.data.AuditLog
import io.github.watsonagenda.moonbell.data.UsageEvent
import io.github.watsonagenda.moonbell.domain.InsightsEngine
import io.github.watsonagenda.moonbell.domain.NightLogEntry
import io.github.watsonagenda.moonbell.domain.RitualExperiment
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class InsightsEngineTest {

    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")
    private val bedtime = LocalTime.of(21, 30)

    private fun at(night: LocalDate, time: LocalTime): Long =
        ZonedDateTime.of(night, time, zone).toInstant().toEpochMilli()

    private fun nightLog(vararg pairs: Pair<LocalDate, LocalTime>): List<NightLogEntry> =
        pairs.mapIndexed { index, (night, ackTime) ->
            NightLogEntry(nightEpochDay = night.toEpochDay(), ackedAtEpochMs = at(night, ackTime), streak = index + 1)
        }

    @Test
    fun reportComputesDelaysBorrowsAndNudges() {
        val end = LocalDate.of(2026, 12, 7)
        val nights = nightLog(
            end.minusDays(2) to LocalTime.of(21, 50), // +20
            end.minusDays(1) to LocalTime.of(22, 20), // +50
            end to LocalTime.of(21, 0), // -30
        )
        val events = listOf(
            UsageEvent(at(end.minusDays(1), LocalTime.of(21, 45)), "抖音", "video"),
            UsageEvent(at(end.minusDays(1), LocalTime.of(22, 5)), "抖音", "borrow"),
            UsageEvent(at(end, LocalTime.of(20, 55)), "微信", "chat"),
        )
        val settings = MoonbellSettings(
            bedtime = bedtime,
            nightLog = nights,
            usageEvents = events,
        )

        val report = InsightsEngine.report(
            settings = settings,
            now = ZonedDateTime.of(end, LocalTime.of(9, 0), zone),
            periodDays = 7,
        )

        assertEquals(3, report.confirmedNights)
        assertEquals(13.333, report.averageDelayMinutes!!, 0.01)
        assertEquals(5, report.borrowedMinutes)
        assertEquals(2, report.nudgeCount)
        assertEquals("抖音", report.topApp)
        assertEquals(1, report.borrowComparison!!.borrowedNights)
        assertEquals(2, report.borrowComparison!!.plainNights)
        assertEquals(50.0, report.borrowComparison!!.borrowedAverageDelay, 0.01)
        assertEquals(-5.0, report.borrowComparison!!.plainAverageDelay, 0.01)
        assertEquals(2, report.regularity!!.pairedNights)
        assertEquals(55.0, report.regularity!!.averageChangeMinutes, 0.01)
        assertNull(report.experiment)
    }

    @Test
    fun reportClampsPeriodAndReturnsEmptyState() {
        val now = ZonedDateTime.of(LocalDate.of(2026, 12, 7), LocalTime.NOON, zone)
        val report = InsightsEngine.report(MoonbellSettings(bedtime = bedtime), now, 0)

        assertEquals(1, report.periodDays)
        assertEquals(0, report.confirmedNights)
        assertNull(report.averageDelayMinutes)
        assertNull(report.previousAverageDelayMinutes)
        assertNull(report.borrowComparison)
        assertNull(report.regularity)
        assertNull(report.latestNight)
    }

    @Test
    fun experimentComparesSevenNightsBeforeAndDuring() {
        val start = LocalDate.of(2026, 12, 1)
        val baseline = (0L until 7L).map { offset ->
            val night = start.minusDays(7).plusDays(offset)
            NightLogEntry(nightEpochDay = night.toEpochDay(), ackedAtEpochMs = at(night, LocalTime.of(22, 30)), streak = offset.toInt() + 1)
        }
        val during = (0L until 7L).map { offset ->
            val night = start.plusDays(offset)
            NightLogEntry(nightEpochDay = night.toEpochDay(), ackedAtEpochMs = at(night, LocalTime.of(22, 0)), streak = offset.toInt() + 8)
        }
        val experiment = RitualExperiment(
            stepKey = "caffeine_cutoff",
            deltaMinutes = -30,
            startEpochDay = start.toEpochDay(),
            endEpochDay = start.plusDays(6).toEpochDay(),
            previousOffsetMinutes = null,
            startedAtEpochMs = at(start, LocalTime.of(9, 0)),
        )
        val settings = MoonbellSettings(
            bedtime = bedtime,
            nightLog = baseline + during,
            experiment = experiment,
        )

        val comparison = InsightsEngine.experimentComparison(
            settings,
            ZonedDateTime.of(start.plusDays(7), LocalTime.of(9, 0), zone),
        )

        assertNotNull(comparison)
        assertEquals(7, comparison!!.baselineNights)
        assertEquals(7, comparison.experimentNights)
        assertEquals(60.0, comparison.baselineAverageDelay!!, 0.01)
        assertEquals(30.0, comparison.experimentAverageDelay!!, 0.01)
        assertEquals(-30.0, comparison.differenceMinutes!!, 0.01)
        assertEquals(true, comparison.finished)
        assertEquals(0L, comparison.daysLeft)
    }

    @Test
    fun experimentUsesOnlyNightsWithAckTimestamps() {
        val start = LocalDate.of(2026, 12, 1)
        val experiment = RitualExperiment(
            stepKey = "phone_away",
            deltaMinutes = -30,
            startEpochDay = start.toEpochDay(),
            endEpochDay = start.plusDays(6).toEpochDay(),
            previousOffsetMinutes = -45,
            startedAtEpochMs = 0L,
        )
        val settings = MoonbellSettings(
            bedtime = bedtime,
            nightLog = listOf(
                NightLogEntry(nightEpochDay = start.minusDays(8).toEpochDay(), ackedAtEpochMs = at(start, LocalTime.of(9, 0)), streak = 1),
                NightLogEntry(nightEpochDay = start.toEpochDay(), ackedAtEpochMs = 0L, streak = 2),
            ),
            experiment = experiment,
        )

        val comparison = InsightsEngine.experimentComparison(
            settings,
            ZonedDateTime.of(start.plusDays(2), LocalTime.of(9, 0), zone),
        )

        assertNotNull(comparison)
        assertEquals(0, comparison!!.baselineNights)
        assertEquals(0, comparison.experimentNights)
        assertNull(comparison.baselineAverageDelay)
        assertNull(comparison.experimentAverageDelay)
        assertEquals(true, comparison.active)
        assertEquals(4L, comparison.daysLeft)
    }

    @Test
    fun weekdayComparisonSplitsTheWeekAndSkipsIncompleteGroups() {
        val monday = LocalDate.of(2026, 11, 30)
        val settings = MoonbellSettings(
            bedtime = bedtime,
            nightLog = nightLog(
                monday to LocalTime.of(22, 10), // weekday +40
                monday.plusDays(1) to LocalTime.of(21, 50), // weekday +20
                monday.plusDays(5) to LocalTime.of(21, 40), // Saturday +10
                monday.plusDays(6) to LocalTime.of(21, 45), // Sunday +15
            ),
        )
        val report = InsightsEngine.report(
            settings,
            ZonedDateTime.of(monday.plusDays(6), LocalTime.NOON, zone),
            7,
        )

        val comparison = report.weekdayComparison!!
        assertEquals(2, comparison.weekdayNights)
        assertEquals(2, comparison.weekendNights)
        assertEquals(30.0, comparison.weekdayAverageDelay, 0.01)
        assertEquals(12.5, comparison.weekendAverageDelay, 0.01)
        assertEquals(-17.5, comparison.differenceMinutes, 0.01)

        val weekdaysOnly = MoonbellSettings(
            bedtime = bedtime,
            nightLog = nightLog(monday to LocalTime.of(22, 10)),
        )
        val partial = InsightsEngine.report(
            weekdaysOnly,
            ZonedDateTime.of(monday.plusDays(1), LocalTime.NOON, zone),
            7,
        )
        assertNull(partial.weekdayComparison)
    }

    @Test
    fun trendComparesCurrentPeriodWithThePreviousOne() {
        val end = LocalDate.of(2026, 12, 10)
        val settings = MoonbellSettings(
            bedtime = bedtime,
            nightLog = nightLog(
                end.minusDays(9) to LocalTime.of(22, 10), // Dec 1, previous period, +40
                end.minusDays(5) to LocalTime.of(21, 50), // Dec 5, current, +20
                end.minusDays(4) to LocalTime.of(21, 50), // Dec 6, current, +20
            ),
        )
        val report = InsightsEngine.report(
            settings,
            ZonedDateTime.of(end, LocalTime.of(9, 0), zone),
            7,
        )

        assertEquals(20.0, report.averageDelayMinutes!!, 0.01)
        assertEquals(40.0, report.previousAverageDelayMinutes!!, 0.01)
    }

    @Test
    fun regularityOnlyPairsAdjacentNightsAndSkipsGaps() {
        val thursday = LocalDate.of(2026, 12, 10)
        val settings = MoonbellSettings(
            bedtime = bedtime,
            nightLog = nightLog(
                thursday.minusDays(6) to LocalTime.of(22, 0), // Dec 4, +30
                thursday.minusDays(5) to LocalTime.of(21, 50), // Dec 5, +20 -> change 10
                thursday.minusDays(3) to LocalTime.of(22, 30), // Dec 7, +60 (gap from Dec 5)
                thursday.minusDays(2) to LocalTime.of(22, 25), // Dec 8, +55 -> change 5
            ),
        )
        val report = InsightsEngine.report(
            settings,
            ZonedDateTime.of(thursday, LocalTime.of(9, 0), zone),
            7,
        )

        val summary = report.regularity!!
        assertEquals(2, summary.pairedNights)
        assertEquals(7.5, summary.averageChangeMinutes, 0.001)

        val single = InsightsEngine.report(
            MoonbellSettings(
                bedtime = bedtime,
                nightLog = nightLog(thursday to LocalTime.of(21, 40)),
            ),
            ZonedDateTime.of(thursday, LocalTime.of(9, 0), zone),
            7,
        )
        assertNull(single.regularity)
    }

    @Test
    fun reportCountsWakeNotesOnlyInsideThePeriod() {
        val start = LocalDate.of(2026, 12, 1)
        val settings = MoonbellSettings(
            bedtime = bedtime,
            morningAnchorEnabled = true,
            morningAnchorNoteDays = setOf(
                start.toEpochDay(),
                start.plusDays(2).toEpochDay(),
                start.minusDays(1).toEpochDay(),
            ),
        )

        val report = InsightsEngine.report(
            settings,
            ZonedDateTime.of(start.plusDays(6), LocalTime.NOON, zone),
            7,
        )

        assertEquals(2, report.morningAnchorNoteCount)
        assertEquals(true, report.morningAnchorEnabled)
    }

    @Test
    fun reportCountsLateNightRemindersOnlyInsideThePeriod() {
        val start = LocalDate.of(2026, 12, 1)
        val settings = MoonbellSettings(
            bedtime = bedtime,
            lateNightPullBackEnabled = true,
            usageNudgesEnabled = true,
            watchedPackages = setOf("com.reader.app"),
        )
        val auditEvents = listOf(
            AuditEntry(
                timestampMs = at(start.minusDays(1), LocalTime.of(23, 10)),
                event = AuditLog.EVENT_LATE_NIGHT_FIRED,
                detail = "90",
                nightEpochDay = start.minusDays(1).toEpochDay(),
            ),
            AuditEntry(
                timestampMs = at(start.plusDays(2), LocalTime.of(23, 20)),
                event = AuditLog.EVENT_LATE_NIGHT_FIRED,
                detail = "90",
                nightEpochDay = start.plusDays(2).toEpochDay(),
            ),
            AuditEntry(
                timestampMs = at(start.plusDays(2), LocalTime.of(23, 30)),
                event = AuditLog.EVENT_LATE_NIGHT_FIRED,
                detail = "180",
                nightEpochDay = start.plusDays(2).toEpochDay(),
            ),
            AuditEntry(
                timestampMs = at(start.plusDays(2), LocalTime.of(23, 40)),
                event = AuditLog.EVENT_LATE_NIGHT_CHECK,
                detail = "90",
                nightEpochDay = start.plusDays(2).toEpochDay(),
            ),
            AuditEntry(
                timestampMs = at(start.plusDays(8), LocalTime.of(23, 50)),
                event = AuditLog.EVENT_LATE_NIGHT_FIRED,
                detail = "90",
                nightEpochDay = start.plusDays(8).toEpochDay(),
            ),
        )

        val report = InsightsEngine.report(
            settings = settings,
            now = ZonedDateTime.of(start.plusDays(6), LocalTime.NOON, zone),
            periodDays = 7,
            auditEvents = auditEvents,
        )

        assertEquals(2, report.lateNightReminderCount)
    }
}
