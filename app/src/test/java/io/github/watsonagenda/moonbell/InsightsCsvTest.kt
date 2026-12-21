package io.github.watsonagenda.moonbell

import io.github.watsonagenda.moonbell.data.InsightsCsv
import io.github.watsonagenda.moonbell.domain.InsightsReport
import io.github.watsonagenda.moonbell.domain.NightInsight
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InsightsCsvTest {

    @Test
    fun rendersHeaderAndEscapesCommasAndQuotes() {
        val zone = ZoneId.of("Asia/Shanghai")
        val night = LocalDate.of(2026, 12, 3)
        val at = ZonedDateTime.of(night, LocalTime.of(22, 10), zone)
        val report = InsightsReport(
            start = night.minusDays(6),
            end = night,
            periodDays = 7,
            nights = listOf(
                NightInsight(
                    night = night,
                    ackedAt = at,
                    delayMinutes = 40,
                    borrowedMinutes = 5,
                    nudgeCount = 2,
                    topApp = "抖音, \"视频\"",
                ),
            ),
            confirmedNights = 1,
            averageDelayMinutes = 40.0,
            borrowedMinutes = 5,
            nudgeCount = 2,
            topApp = "抖音",
            borrowComparison = null,
            experiment = null,
            latestNight = null,
        )

        val csv = InsightsCsv.render(report)

        assertTrue(csv.startsWith("﻿night,confirmed_at"))
        assertTrue(csv.contains("2026-12-03"))
        assertTrue(csv.contains("\"抖音, \"\"视频\"\"\""))
        assertEquals(2, csv.lines().count { it.isNotBlank() })
    }

    @Test
    fun neutralizesFormulaLeadingCells() {
        val zone = ZoneId.of("Asia/Shanghai")
        val night = LocalDate.of(2026, 12, 3)
        val at = ZonedDateTime.of(night, LocalTime.of(22, 10), zone)

        fun reportWithTopApp(app: String) = InsightsReport(
            start = night.minusDays(6),
            end = night,
            periodDays = 7,
            nights = listOf(
                NightInsight(
                    night = night,
                    ackedAt = at,
                    delayMinutes = 40,
                    borrowedMinutes = 5,
                    nudgeCount = 2,
                    topApp = app,
                ),
            ),
            confirmedNights = 1,
            averageDelayMinutes = 40.0,
            borrowedMinutes = 5,
            nudgeCount = 2,
            topApp = app,
            borrowComparison = null,
            experiment = null,
            latestNight = null,
        )

        // Excel/WPS would execute a raw cell as a formula; the tick turns it into text.
        val evil = "=HYPERLINK(\"http://evil.example\",\"抖音\")"
        assertTrue(InsightsCsv.render(reportWithTopApp(evil)).contains("'=HYPERLINK"))
        for (lead in listOf('=', '+', '-', '@', '\t', '\r')) {
            val csv = InsightsCsv.render(reportWithTopApp(lead + "抖音"))
            assertTrue("$lead", csv.contains("'$lead"))
        }
    }
}
