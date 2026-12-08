package io.github.watsonagenda.moonbell

import io.github.watsonagenda.moonbell.domain.RitualStepKind
import io.github.watsonagenda.moonbell.domain.SleepPlanEngine
import io.github.watsonagenda.moonbell.domain.WindDownProtocol
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class RitualStepKindTest {

    private val cutoffKeys = setOf("caffeine_cutoff", "alcohol_cutoff", "exercise_cutoff")
    private val zone = ZoneId.of("Asia/Shanghai")
    private val night = LocalDate.of(2026, 12, 8)

    private fun plan(bedtime: LocalTime = LocalTime.of(21, 30)) = SleepPlanEngine.planFor(
        nightOf = night,
        bedtime = bedtime,
        zone = zone,
        specs = WindDownProtocol.steps,
        enabledKeys = WindDownProtocol.steps.map { it.key }.toSet(),
    )

    @Test
    fun `the three pre-evening bans are cutoff steps`() {
        val cutoffs = WindDownProtocol.steps
            .filter { it.kind == RitualStepKind.CUTOFF }
            .map { it.key }
            .toSet()
        assertEquals(cutoffKeys, cutoffs)
    }

    @Test
    fun `every action step stays a moment`() {
        WindDownProtocol.steps
            .filterNot { it.key in cutoffKeys }
            .forEach { step ->
                assertEquals(
                    "step ${step.key} should be a moment",
                    RitualStepKind.MOMENT,
                    step.kind,
                )
            }
    }

    @Test
    fun `cutoff window opens at the cutoff and closes at lights-out`() {
        val nightPlan = plan() // caffeine cutoff at 13:30, lights-out 21:30
        val caffeine = nightPlan.steps.first { it.spec.key == "caffeine_cutoff" }

        assertFalse(nightPlan.cutoffWindowOpen(caffeine, caffeine.at.minusMinutes(1)))
        assertTrue(nightPlan.cutoffWindowOpen(caffeine, caffeine.at))
        assertTrue(nightPlan.cutoffWindowOpen(caffeine, nightPlan.bedtime.minusMinutes(1)))
        assertFalse(nightPlan.cutoffWindowOpen(caffeine, nightPlan.bedtime))
        assertFalse(nightPlan.cutoffWindowOpen(caffeine, nightPlan.bedtime.plusMinutes(60)))
    }

    @Test
    fun `moment steps never report an open cutoff window`() {
        val nightPlan = plan()
        val dinner = nightPlan.steps.first { it.spec.key == "dinner" }
        assertFalse(nightPlan.cutoffWindowOpen(dinner, dinner.at.plusMinutes(1)))
    }
}
