package io.github.watsonagenda.moonbell

import io.github.watsonagenda.moonbell.domain.ExperimentArchive
import io.github.watsonagenda.moonbell.domain.ExperimentComparison
import io.github.watsonagenda.moonbell.domain.ExperimentResultDirection
import io.github.watsonagenda.moonbell.domain.RitualExperiment
import io.github.watsonagenda.moonbell.domain.canKeepExperimentResult
import io.github.watsonagenda.moonbell.domain.resultDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExperimentDirectionTest {

    private fun experiment(
        deltaMinutes: Int,
        stepKey: String = "phone_away",
        endEpochDay: Long = 10_006L,
    ) = RitualExperiment(
        stepKey = stepKey,
        deltaMinutes = deltaMinutes,
        startEpochDay = 10_000L,
        endEpochDay = endEpochDay,
        previousOffsetMinutes = null,
        startedAtEpochMs = 1_000L,
    )

    private fun comparison(
        deltaMinutes: Int,
        differenceMinutes: Double?,
        stepKey: String = "phone_away",
        endEpochDay: Long = 10_006L,
    ) =
        ExperimentComparison(
            experiment = experiment(deltaMinutes, stepKey, endEpochDay),
            baselineNights = 7,
            experimentNights = 7,
            baselineAverageDelay = 40.0,
            experimentAverageDelay = differenceMinutes?.plus(40.0),
            active = false,
            finished = true,
            daysLeft = 0,
        )

    private fun archive(
        deltaMinutes: Int,
        differenceMinutes: Double?,
        stepKey: String = "phone_away",
        endEpochDay: Long = 10_006L,
    ) =
        ExperimentArchive.of(
            experiment(deltaMinutes, stepKey, endEpochDay),
            comparison(deltaMinutes, differenceMinutes, stepKey, endEpochDay),
            endedAtEpochMs = 2_000L,
        )

    @Test
    fun directionMatchesTheMovedStep() {
        assertEquals(
            ExperimentResultDirection.EXPECTED,
            comparison(-30, -12.0).resultDirection(),
        )
        assertEquals(
            ExperimentResultDirection.EXPECTED,
            comparison(30, 12.0).resultDirection(),
        )
        assertEquals(
            ExperimentResultDirection.OPPOSITE,
            comparison(-30, 12.0).resultDirection(),
        )
        assertEquals(
            ExperimentResultDirection.OPPOSITE,
            comparison(30, -12.0).resultDirection(),
        )
    }

    @Test
    fun smallChangesAndMissingDataHaveNoDirection() {
        assertEquals(ExperimentResultDirection.SAME, comparison(-30, -1.0).resultDirection())
        assertEquals(ExperimentResultDirection.SAME, comparison(30, 1.0).resultDirection())
        assertNull(comparison(-30, null).resultDirection())
    }

    @Test
    fun keepingRequiresTwoDirectionalRuns() {
        val current = comparison(-30, -12.0)
        assertTrue(canKeepExperimentResult(experiment(-30), current, listOf(archive(-30, -8.0))))
        assertFalse(canKeepExperimentResult(experiment(-30), current, emptyList()))
        assertFalse(canKeepExperimentResult(experiment(-30), current, listOf(archive(-30, 8.0))))
        assertFalse(canKeepExperimentResult(experiment(-30), current, listOf(archive(-30, 1.0))))
        assertFalse(canKeepExperimentResult(experiment(-30), current, listOf(archive(-45, -8.0))))
        // A different later experiment does not erase the two-run evidence
        // for this setup; the latest matching run is what matters.
        assertTrue(
            canKeepExperimentResult(
                experiment(-30),
                current,
                listOf(
                    archive(-30, -8.0),
                    archive(-30, -8.0, stepKey = "caffeine_cutoff", endEpochDay = 10_013L),
                ),
            ),
        )
        assertFalse(
            canKeepExperimentResult(
                experiment(-30),
                comparison(-30, -1.0),
                listOf(archive(-30, -8.0)),
            ),
        )
    }
}
