package io.github.watsonagenda.moonbell

import io.github.watsonagenda.moonbell.data.MoonbellSettings
import io.github.watsonagenda.moonbell.domain.NightLogEntry
import io.github.watsonagenda.moonbell.domain.RitualExperiment
import io.github.watsonagenda.moonbell.ui.buildMainUiState
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MainStateTest {

    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")
    private val bedtime = LocalTime.of(21, 30)

    private fun state(
        now: ZonedDateTime,
        settings: MoonbellSettings = MoonbellSettings(bedtime = bedtime),
    ) = buildMainUiState(
        settings = settings,
        now = now,
    )

    private fun confirmedNight(night: LocalDate) = NightLogEntry(
        nightEpochDay = night.toEpochDay(),
        ackedAtEpochMs = 1_000L,
        streak = 1,
    )

    @Test
    fun `morning insights follow the previous confirmed night`() {
        val now = ZonedDateTime.of(2026, 12, 12, 8, 0, 0, 0, zone)
        val yesterday = now.toLocalDate().minusDays(1)
        assertTrue(
            state(
                now,
                MoonbellSettings(
                    bedtime = bedtime,
                    nightLog = listOf(confirmedNight(yesterday)),
                ),
            ).morningInsightsAvailable,
        )
        assertTrue(
            state(
                ZonedDateTime.of(2026, 12, 12, 11, 0, 0, 0, zone),
                MoonbellSettings(
                    bedtime = bedtime,
                    nightLog = listOf(confirmedNight(yesterday)),
                ),
            ).morningInsightsAvailable,
        )
        assertFalse(
            state(
                now,
                MoonbellSettings(bedtime = bedtime),
            ).morningInsightsAvailable,
        )
        assertFalse(
            state(
                now,
                MoonbellSettings(
                    bedtime = bedtime,
                    nightLog = listOf(confirmedNight(now.toLocalDate().minusDays(2))),
                ),
            ).morningInsightsAvailable,
        )
    }

    @Test
    fun `morning insights hide while an experiment is active`() {
        val now = ZonedDateTime.of(2026, 12, 12, 8, 0, 0, 0, zone)
        val yesterday = now.toLocalDate().minusDays(1)
        val experiment = RitualExperiment(
            stepKey = "phone_away",
            deltaMinutes = -30,
            startEpochDay = yesterday.toEpochDay(),
            endEpochDay = yesterday.plusDays(6).toEpochDay(),
            previousOffsetMinutes = null,
            startedAtEpochMs = 1_000L,
        )
        val settings = MoonbellSettings(
            bedtime = bedtime,
            nightLog = listOf(confirmedNight(yesterday)),
            experiment = experiment,
        )
        val ui = state(now, settings)
        assertTrue(ui.experimentLineVisible)
        assertFalse(ui.morningInsightsAvailable)
    }

    @Test
    fun `morning insights show while an experiment has not started`() {
        val now = ZonedDateTime.of(2026, 12, 12, 8, 0, 0, 0, zone)
        val yesterday = now.toLocalDate().minusDays(1)
        val experiment = RitualExperiment(
            stepKey = "phone_away",
            deltaMinutes = -30,
            startEpochDay = now.toLocalDate().plusDays(1).toEpochDay(),
            endEpochDay = now.toLocalDate().plusDays(7).toEpochDay(),
            previousOffsetMinutes = null,
            startedAtEpochMs = 1_000L,
        )
        val settings = MoonbellSettings(
            bedtime = bedtime,
            nightLog = listOf(confirmedNight(yesterday)),
            experiment = experiment,
        )
        val ui = state(now, settings)
        assertFalse(ui.experimentLineVisible)
        assertTrue(ui.morningInsightsAvailable)
    }

    @Test
    fun `experiment line stays visible after the run finishes`() {
        val now = ZonedDateTime.of(2026, 12, 12, 8, 0, 0, 0, zone)
        val experiment = RitualExperiment(
            stepKey = "phone_away",
            deltaMinutes = -30,
            startEpochDay = now.toLocalDate().minusDays(7).toEpochDay(),
            endEpochDay = now.toLocalDate().minusDays(1).toEpochDay(),
            previousOffsetMinutes = null,
            startedAtEpochMs = 1_000L,
        )
        val settings = MoonbellSettings(
            bedtime = bedtime,
            nightLog = listOf(confirmedNight(now.toLocalDate().minusDays(1))),
            experiment = experiment,
        )
        val ui = state(now, settings)
        assertTrue(ui.experimentLineVisible)
        assertFalse(ui.morningInsightsAvailable)
    }

    @Test
    fun `morning insights stay outside the morning window`() {
        val yesterday = LocalDate.of(2026, 12, 11)
        listOf(
            ZonedDateTime.of(2026, 12, 12, 4, 59, 0, 0, zone),
            ZonedDateTime.of(2026, 12, 12, 12, 0, 0, 0, zone),
        ).forEach { now ->
            assertFalse(
                state(
                    now,
                    MoonbellSettings(
                        bedtime = bedtime,
                        nightLog = listOf(confirmedNight(yesterday)),
                    ),
                ).morningInsightsAvailable,
            )
        }
    }

    @Test
    fun `morning insights need a real confirmation`() {
        val now = ZonedDateTime.of(2026, 12, 12, 8, 0, 0, 0, zone)
        val unconfirmed = NightLogEntry(
            nightEpochDay = now.toLocalDate().minusDays(1).toEpochDay(),
            ackedAtEpochMs = 0L,
            streak = 1,
        )
        val settings = MoonbellSettings(
            bedtime = bedtime,
            nightLog = listOf(unconfirmed),
        )
        assertFalse(state(now, settings).morningInsightsAvailable)
    }
}
