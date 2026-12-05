package io.github.watsonagenda.moonbell

import io.github.watsonagenda.moonbell.data.MoonbellSettings
import io.github.watsonagenda.moonbell.domain.ExperimentArchive
import io.github.watsonagenda.moonbell.domain.ExperimentComparison
import io.github.watsonagenda.moonbell.domain.InsightsEngine
import io.github.watsonagenda.moonbell.domain.RitualExperiment
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExperimentArchiveTest {

    private fun experiment() = RitualExperiment(
        stepKey = "phone_away",
        deltaMinutes = -30,
        startEpochDay = 10_000L,
        endEpochDay = 10_006L,
        previousOffsetMinutes = null,
        startedAtEpochMs = 1_000L,
    )

    private fun comparison(
        baseline: Double? = 40.0,
        during: Double? = 34.0,
    ) = ExperimentComparison(
        experiment = experiment(),
        baselineNights = 7,
        experimentNights = 5,
        baselineAverageDelay = baseline,
        experimentAverageDelay = during,
        active = false,
        finished = true,
        daysLeft = 0,
    )

    @Test
    fun factoryFreezesExperimentAndAverages() {
        val archive = ExperimentArchive.of(experiment(), comparison(), endedAtEpochMs = 2_000L)
        assertEquals("phone_away", archive.stepKey)
        assertEquals(-30, archive.deltaMinutes)
        assertEquals(10_000L, archive.startEpochDay)
        assertEquals(10_006L, archive.endEpochDay)
        assertEquals(7, archive.baselineNights)
        assertEquals(5, archive.experimentNights)
        assertEquals(40.0, archive.baselineAverageDelay!!, 0.001)
        assertEquals(34.0, archive.experimentAverageDelay!!, 0.001)
        assertEquals(2_000L, archive.endedAtEpochMs)
        assertEquals(-6.0, archive.differenceMinutes!!, 0.001)
        assertFalse(archive.applied)
    }

    @Test
    fun factoryCanMarkTheChangeAsKept() {
        val kept = ExperimentArchive.of(experiment(), comparison(), 2_000L, applied = true)
        assertTrue(kept.applied)
    }

    @Test
    fun differenceNeedsBothAverages() {
        val withoutBaseline = ExperimentArchive.of(experiment(), comparison(baseline = null), 0L)
        val withoutDuring = ExperimentArchive.of(experiment(), comparison(during = null), 0L)
        assertNull(withoutBaseline.differenceMinutes)
        assertNull(withoutDuring.differenceMinutes)
    }

    @Test
    fun reportCarriesHistory() {
        val archive = ExperimentArchive.of(experiment(), comparison(), 2_000L)
        val settings = MoonbellSettings(experimentHistory = listOf(archive))
        val report = InsightsEngine.report(
            settings,
            ZonedDateTime.parse("2026-12-05T21:00:00+08:00[Asia/Shanghai]"),
            7,
        )
        assertEquals(listOf(archive), report.experimentHistory)
    }
}
