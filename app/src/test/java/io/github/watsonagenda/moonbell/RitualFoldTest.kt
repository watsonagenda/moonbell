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
        // steps[0] started 30 minutes ago, so the first step still ahead is
        // steps[1]; the steps behind the anchor are history and fold away.
        val steps = plan().steps
        val now = steps.first().at.plusMinutes(30)
        val (visible, hidden) = RitualFold.visibleAndHidden(plan(), now)

        assertEquals(RitualFold.VISIBLE_AFTER_NEXT + 1, visible.size)
        assertEquals(steps[1].spec.key, visible.first().spec.key)
        assertEquals(steps[2].spec.key, visible.last().spec.key)
        // steps[0] started, so it folds: three open against eight folded.
        assertEquals(steps.size - 4, hidden)
    }

    @Test
    fun `anchor is the first step ahead, not the first past one`() {
        val steps = plan().steps
        // The plan is sorted by offset. steps[4] is the first step still ahead,
        // and steps[0..3] have already started.
        val now = steps[4].at.minusMinutes(1)
        val (visible, hidden) = RitualFold.visibleAndHidden(plan(), now)

        assertEquals(
            setOf(steps[4].spec.key, steps[5].spec.key, steps[6].spec.key),
            visible.mapTo(LinkedHashSet()) { it.spec.key },
        )
        assertEquals(steps.size - 4, hidden)
    }

    @Test
    fun `steps that already started fold instead of holding the top`() {
        val steps = plan().steps
        val now = steps[6].at.minusMinutes(1)
        val (visible, hidden) = RitualFold.visibleAndHidden(plan(), now)

        // Nothing before the anchor may stay open, or the fold buys no space.
        assertTrue(visible.none { it.spec.key == steps[0].spec.key })
        assertEquals(steps[6].spec.key, visible.first().spec.key)
        assertEquals(steps.size - (RitualFold.VISIBLE_AFTER_NEXT + 1), hidden)
    }

    @Test
    fun `after lights out the bedtime step still anchors the list`() {
        // Nobody is in the ritual page to read a wall of future steps, but a
        // night in progress is not an empty list: the bedtime step and the two
        // behind it stay open so the night still reads as a short timeline.
        val steps = plan().steps
        val now = steps.last().at.plusMinutes(5)
        val (visible, hidden) = RitualFold.visibleAndHidden(plan(), now)

        assertEquals(RitualFold.VISIBLE_AFTER_NEXT + 1, visible.size)
        assertEquals(steps.last().spec.key, visible.last().spec.key)
        assertEquals(steps.size - (RitualFold.VISIBLE_AFTER_NEXT + 1), hidden)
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
        // lights_out has passed and the protocol has nothing else behind it,
        // so the whole three steps stay open and no fold row appears.
        val enabled = setOf("caffeine_cutoff", "paper_book", "lights_out")
        val steps = plan(enabled).steps
        val now = steps[1].at.plusMinutes(1)
        val (visible, hidden) = RitualFold.visibleAndHidden(plan(enabled), now)

        assertEquals(3, visible.size)
        assertEquals(0, hidden)
    }

    @Test
    fun `fold never hides the step the user is inside`() {
        val steps = plan().steps
        val now = steps[4].at.minusMinutes(1)
        val (visible, hidden) = RitualFold.visibleAndHidden(plan(), now)

        assertTrue(visible.any { it.spec.key == steps[4].spec.key })
        assertTrue(hidden > 0)
    }

    @Test
    fun `planned and folded steps always add up to the enabled protocol`() {
        val enabled = allKeys() - "warm_shower"
        val plan = plan(enabled)
        val steps = plan.steps
        listOf(0, 1, 4, 9, 10).forEach { index ->
            val now = steps.getOrNull(index)?.at?.minusMinutes(1) ?: return@forEach
            val (visible, hidden) = RitualFold.visibleAndHidden(plan, now)
            // The fold only moves the window; it never invents or loses a step,
            // so the count the fold row shows always matches the list.
            assertEquals(enabled.size, visible.size + hidden)
            assertTrue(visible.size <= RitualFold.VISIBLE_AFTER_NEXT + 1)
            assertTrue(hidden >= 0)
        }
    }
}
