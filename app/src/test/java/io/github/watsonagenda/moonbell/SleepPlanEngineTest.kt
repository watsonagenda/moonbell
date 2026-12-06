package io.github.watsonagenda.moonbell.domain

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SleepPlanEngineTest {

    private val zone = ZoneId.of("Asia/Shanghai")

    private fun now(m: Int, d: Int, h: Int, min: Int): ZonedDateTime =
        ZonedDateTime.of(2026, m, d, h, min, 0, 0, zone)

    private fun spec(key: String, offset: Int, enabled: Boolean = true): RitualStepSpec =
        RitualStepSpec(
            key = key,
            offsetMinutes = offset,
            titleRes = 0,
            bodyRes = 0,
            icon = StepIcon.MOON,
            strength = EvidenceStrength.MODERATE,
            defaultEnabled = enabled,
        )

    @Test
    fun `bedtime after midnight lands on the next calendar day`() {
        val inst = SleepPlanEngine.bedtimeInstant(LocalDate.of(2026, 12, 2), LocalTime.of(0, 30), zone)
        assertEquals(LocalDate.of(2026, 12, 3), inst.toLocalDate())
        assertEquals(LocalTime.of(0, 30), inst.toLocalTime())
    }

    @Test
    fun `bedtime before noon still belongs to the previous evening`() {
        // 00:10 on Dec 3 is just before the 00:30 bedtime of the Dec 2 night.
        assertEquals(
            LocalDate.of(2026, 12, 2),
            SleepPlanEngine.currentNight(now(12, 3, 0, 10), LocalTime.of(0, 30)),
        )
        // 01:00 on Dec 3 is the night of Dec 2 in progress.
        assertEquals(
            LocalDate.of(2026, 12, 2),
            SleepPlanEngine.currentNight(now(12, 3, 1, 0), LocalTime.of(0, 30)),
        )
    }

    @Test
    fun `currentNight during a normal evening stays today`() {
        val bedtime = LocalTime.of(21, 0)
        assertEquals(LocalDate.of(2026, 12, 2), SleepPlanEngine.currentNight(now(12, 2, 10, 0), bedtime))
        assertEquals(LocalDate.of(2026, 12, 2), SleepPlanEngine.currentNight(now(12, 2, 22, 0), bedtime))
        // 03:00 the morning after still counts as the previous night.
        assertEquals(LocalDate.of(2026, 12, 2), SleepPlanEngine.currentNight(now(12, 3, 3, 0), bedtime))
        // 10:00 the next day points at the upcoming night.
        assertEquals(LocalDate.of(2026, 12, 3), SleepPlanEngine.currentNight(now(12, 3, 10, 0), bedtime))
    }

    @Test
    fun `experiment starts with the next night once lights-out has passed`() {
        val bedtime = LocalTime.of(21, 0)
        // 20:00: tonight's lights-out is still ahead.
        assertEquals(
            LocalDate.of(2026, 12, 2),
            SleepPlanEngine.firstExperimentNight(now(12, 2, 20, 0), bedtime),
        )
        // 23:00: tonight's lights-out has passed, so the run begins tomorrow.
        assertEquals(
            LocalDate.of(2026, 12, 3),
            SleepPlanEngine.firstExperimentNight(now(12, 2, 23, 0), bedtime),
        )
        // 00:30: the night in progress may already be confirmed; start with today's night.
        assertEquals(
            LocalDate.of(2026, 12, 3),
            SleepPlanEngine.firstExperimentNight(now(12, 3, 0, 30), bedtime),
        )
        // 09:00 the next day: the upcoming night is today's.
        assertEquals(
            LocalDate.of(2026, 12, 3),
            SleepPlanEngine.firstExperimentNight(now(12, 3, 9, 0), bedtime),
        )
    }

    @Test
    fun `plan keeps only enabled steps, sorted by offset`() {
        val specs = listOf(spec("late", -30), spec("early", -120), spec("bed", 0), spec("disabled", -60, enabled = false))
        val plan = SleepPlanEngine.planFor(
            nightOf = LocalDate.of(2026, 12, 2),
            bedtime = LocalTime.of(21, 0),
            zone = zone,
            specs = specs,
            enabledKeys = setOf("late", "early", "bed"),
        )
        assertEquals(listOf("early", "late", "bed"), plan.steps.map { it.spec.key })
        assertEquals(LocalTime.of(19, 0), plan.steps[0].at.toLocalTime())
        assertEquals(LocalTime.of(20, 30), plan.steps[1].at.toLocalTime())
        assertEquals(LocalTime.of(21, 0), plan.steps[2].at.toLocalTime())
    }

    @Test
    fun `stateOf marks the next upcoming step and the bedtime`() {
        val specs = listOf(spec("dim", -120), spec("bath", -60), spec("lights_out", 0))
        val plan = SleepPlanEngine.planFor(
            nightOf = LocalDate.of(2026, 12, 2),
            bedtime = LocalTime.of(21, 0),
            zone = zone,
            specs = specs,
            enabledKeys = setOf("dim", "bath", "lights_out"),
        )
        val at = now(12, 2, 19, 30)
        assertEquals(StepState.PAST, plan.stateOf(plan.steps[0], at))
        assertEquals(StepState.NEXT, plan.stateOf(plan.steps[1], at))
        assertEquals(StepState.BEDTIME, plan.stateOf(plan.steps[2], at))
        assertNull(plan.nextStep(now(12, 2, 21, 5)))
    }

    @Test
    fun `offset overrides re-time steps and keep the order`() {
        val specs = listOf(spec("early", -120), spec("late", -30), spec("bed", 0))
        val plan = SleepPlanEngine.planFor(
            nightOf = LocalDate.of(2026, 12, 2),
            bedtime = LocalTime.of(21, 0),
            zone = zone,
            specs = specs,
            enabledKeys = setOf("early", "late", "bed"),
            offsetOverrides = mapOf("early" to -60, "late" to -90),
        )
        assertEquals(listOf("late", "early", "bed"), plan.steps.map { it.spec.key })
        assertEquals(LocalTime.of(19, 30), plan.steps[0].at.toLocalTime())
        assertEquals(LocalTime.of(20, 0), plan.steps[1].at.toLocalTime())
    }

    @Test
    fun `nextWake picks today or tomorrow around the wake time`() {
        val wake = LocalTime.of(6, 30)
        assertEquals(
            ZonedDateTime.of(2026, 12, 3, 6, 30, 0, 0, zone),
            SleepPlanEngine.nextWakeInstant(now(12, 3, 5, 0), wake),
        )
        assertEquals(
            ZonedDateTime.of(2026, 12, 4, 6, 30, 0, 0, zone),
            SleepPlanEngine.nextWakeInstant(now(12, 3, 22, 0), wake),
        )
        // Exactly at the wake time the next occurrence is tomorrow's.
        assertEquals(
            ZonedDateTime.of(2026, 12, 4, 6, 30, 0, 0, zone),
            SleepPlanEngine.nextWakeInstant(now(12, 3, 6, 30), wake),
        )
    }

    @Test
    fun `nextWake crosses a spring-forward night keeping the local wake time`() {
        val newYork = ZoneId.of("America/New_York")
        val before = ZonedDateTime.of(2026, 3, 7, 23, 0, 0, 0, newYork)
        val next = SleepPlanEngine.nextWakeInstant(before, LocalTime.of(6, 30))
        assertEquals(LocalDate.of(2026, 3, 8), next.toLocalDate())
        assertEquals(LocalTime.of(6, 30), next.toLocalTime())
    }

    @Test
    fun `nextWake uses the later occurrence inside a fall-back overlap`() {
        val newYork = ZoneId.of("America/New_York")
        // 2026-11-01 is the US fall-back day; 01:30 happens twice. At 01:10 EST
        // (the second pass) the next wake is 20 minutes away, not tomorrow's.
        val now = ZonedDateTime.of(2026, 11, 1, 1, 10, 0, 0, newYork).withLaterOffsetAtOverlap()
        val expected = ZonedDateTime.of(2026, 11, 1, 1, 30, 0, 0, newYork).withLaterOffsetAtOverlap()
        assertEquals(expected, SleepPlanEngine.nextWakeInstant(now, LocalTime.of(1, 30)))
    }

    @Test
    fun `escalation offsets are increasing and stop at 45 minutes`() {
        val offsets = Escalation.offsetsMinutes
        assertEquals(offsets.sorted(), offsets)
        assertEquals(listOf(10, 20, 30, 35, 40, 45), offsets)
        assertEquals(1, Escalation.toneTier(0))
        assertEquals(2, Escalation.toneTier(1))
        assertEquals(3, Escalation.toneTier(5))
    }
}
