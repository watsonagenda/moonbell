package io.github.watsonagenda.moonbell

import io.github.watsonagenda.moonbell.data.MoonbellSettings
import io.github.watsonagenda.moonbell.domain.SleepPlanEngine
import io.github.watsonagenda.moonbell.domain.nextRingStepForTest
import io.github.watsonagenda.moonbell.domain.shouldAllowFifteenMore
import io.github.watsonagenda.moonbell.domain.shouldRemindStep
import io.github.watsonagenda.moonbell.domain.WindDownProtocol
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StillWindingTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val night = LocalDate.of(2026, 12, 19)
    private val tomorrow = night.plusDays(1)
    private val base = MoonbellSettings()

    private fun withDone(vararg keys: String): MoonbellSettings = base.copy(
        doneStepKeysTonight = keys.toSet(),
        stepDoneNightEpochDay = night.toEpochDay(),
    )

    @Test
    fun `done steps do not remind while lights out still reminds`() {
        val settings = withDone("work_shutdown", "phone_away")

        val results = listOf(
            "caffeine_cutoff",
            "paper_book",
            "work_shutdown",
            "phone_away",
            "lights_out",
        ).map { shouldRemindStep(settings, night, it) }

        assertTrue(results == listOf(true, true, false, false, true))
    }

    @Test
    fun `stale bookmarks are filtered to their own night`() {
        val settings = withDone("phone_away")

        assertFalse(shouldRemindStep(settings, tomorrow, "phone_away"))
    }

    @Test
    fun `stale bookmark keys cannot leak into the next night`() {
        val stale = withDone("phone_away").copy(
            stepDoneNightEpochDay = night.minusDays(1).toEpochDay(),
        )

        assertTrue(shouldRemindStep(stale, night, "phone_away"))
    }

    @Test
    fun `lights out is immune to stale or current done bookmarks`() {
        val current = withDone("lights_out")
        val stale = base.copy(
            doneStepKeysTonight = setOf("lights_out"),
            stepDoneNightEpochDay = night.minusDays(1).toEpochDay(),
        )

        assertTrue(shouldRemindStep(current, night, "lights_out"))
        assertTrue(shouldRemindStep(stale, night, "lights_out"))
    }

    @Test
    fun `fifteen more minutes is allowed once per night`() {
        assertTrue(shouldAllowFifteenMore(base, night))

        val used = base.copy(borrowFifteenUsedNightEpochDay = night.toEpochDay())

        assertFalse(shouldAllowFifteenMore(used, night))
        assertTrue(shouldAllowFifteenMore(used, tomorrow))
    }

    @Test
    fun `next ring step skips done steps and falls back to lights out`() {
        val plan = SleepPlanEngine.planFor(
            nightOf = night,
            bedtime = LocalTime.of(21, 30),
            zone = zone,
            specs = WindDownProtocol.steps,
            enabledKeys = WindDownProtocol.liteKeys,
        )
        val workShutdown = plan.steps.first { it.spec.key == "work_shutdown" }

        val next = plan.nextRingStepForTest(
            plan,
            workShutdown.at,
            setOf("work_shutdown"),
        )?.spec?.key

        assertEquals("phone_away", next)
    }

    @Test
    fun `next ring step falls back to lights out when ordinary steps are done`() {
        val plan = SleepPlanEngine.planFor(
            nightOf = night,
            bedtime = LocalTime.of(21, 30),
            zone = zone,
            specs = WindDownProtocol.steps,
            enabledKeys = WindDownProtocol.liteKeys,
        )
        val paperBook = plan.steps.first { it.spec.key == "paper_book" }

        val next = plan.nextRingStepForTest(
            plan,
            paperBook.at,
            setOf("work_shutdown", "phone_away", "paper_book"),
        )?.spec?.key

        assertEquals("lights_out", next)
    }
}
