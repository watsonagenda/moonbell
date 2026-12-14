package io.github.watsonagenda.moonbell

import io.github.watsonagenda.moonbell.domain.RitualFold
import io.github.watsonagenda.moonbell.domain.SleepPlanEngine
import io.github.watsonagenda.moonbell.domain.WindDownProtocol
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RitualFoldTest {

    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")
    private val bedtime = LocalTime.of(21, 30)
    private val night: LocalDate = LocalDate.of(2026, 12, 15)

    private fun plan(
        enabledKeys: Set<String> = allKeys(),
    ) = SleepPlanEngine.planFor(
        nightOf = night,
        bedtime = bedtime,
        zone = zone,
        specs = WindDownProtocol.steps,
        enabledKeys = enabledKeys,
    )

    private fun allKeys(): Set<String> = WindDownProtocol.steps.map { it.key }.toSet()

    @Test
    fun `full protocol folds to the next step plus two`() {
        val steps = plan().steps
        val now = steps.first().at.plusMinutes(30)
        val (visible, hidden) = RitualFold.visibleAndHidden(plan(), now)

        assertEquals(RitualFold.VISIBLE_AFTER_NEXT + 1, visible.size)
        assertEquals(steps[1].spec.key, visible.first().spec.key)
        assertEquals(steps.size - visible.size, hidden)
    }

    @Test
    fun `anchor is the first step ahead, not the first past one`() {
        val steps = plan().steps
        val now = steps[3].at.plusMinutes(1)
        val (visible, hidden) = RitualFold.visibleAndHidden(plan(), now)

        assertEquals(
            setOf(steps[3].spec.key, steps[4].spec.key, steps[5].spec.key),
            visible.mapTo(LinkedHashSet()) { it.spec.key },
        )
        assertEquals(steps.size - 3, hidden)
    }

    @Test
    fun `after lights out the fold is the whole protocol`() {
        val steps = plan().steps
        val now = steps.last().at.plusMinutes(5)
        val (visible, hidden) = RitualFold.visibleAndHidden(plan(), now)

        assertTrue(visible.isEmpty())
        assertEquals(steps.size, hidden)
    }

    @Test
    fun `disabled steps stay out of the plan but never shrink the count`() {
        val enabled = allKeys() - "dinner" - "exercise_cutoff"
        val steps = plan(enabled).steps
        val now = steps.first().at.plusMinutes(30)
        val (visible, hidden) = RitualFold.visibleAndHidden(plan(enabled), now)

        assertTrue(visible.all { it.spec.key in enabled })
        // Visible plus folded is exactly the enabled protocol, so the fold row
        // can never claim a number the list cannot show.
        assertEquals(steps.size, visible.size + hidden)
        assertTrue(hidden <= steps.size)
    }

    @Test
    fun `short protocol at its end keeps the fold honest`() {
        val enabled = setOf("caffeine_cutoff", "paper_book", "lights_out")
        val steps = plan(enabled).steps
        val now = steps[1].at.plusMinutes(1)
        val (visible, hidden) = RitualFold.visibleAndHidden(plan(enabled), now)

        assertEquals(2, visible.size)
        assertEquals(0, hidden)
    }

    @Test
    fun `fold never hides the step the user is inside`() {
        val steps = plan().steps
        val now = steps[4].at.plusMinutes(1)
        val (visible, hidden) = RitualFold.visibleAndHidden(plan(), now)

        assertTrue(visible.any { it.spec.key == steps[4].spec.key })
        assertTrue(hidden > 0)
    }

    @Test
    fun `planned and folded steps always add up to the enabled protocol`() {
        val enabled = allKeys() - "warm_shower"
        val plan = plan(enabled)
        listOf(0, 1, 4, 9, 11).forEach { index ->
            val now = plan.steps.getOrNull(index)?.at?.plusMinutes(1) ?: return@forEach
            val (visible, hidden) = RitualFold.visibleAndHidden(plan, now)
            assertEquals(enabled.size, visible.size + hidden)
        }
    }
}
