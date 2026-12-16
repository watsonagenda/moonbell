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
        val plan = plan()
        val anchor = plan.steps.first { it.spec.key == "dim_lights" }
        val (visible, hidden) = RitualFold.visibleAndHidden(plan, anchor.at.minusMinutes(1))

        assertEquals(
            listOf("dim_lights", "work_shutdown", "warm_shower"),
            visible.map { it.key },
        )
        assertEquals(allKeys().size - (RitualFold.VISIBLE_AFTER_NEXT + 1), hidden)
        assertEquals(allKeys().size, visible.size + hidden)
    }

    @Test
    fun `disabled steps in the visible window stay listed and counted`() {
        val enabled = allKeys() - "dinner" - "exercise_cutoff"
        val plan = plan(enabled)
        val anchor = plan.steps.first { it.spec.key == "alcohol_cutoff" }
        val (visible, hidden) = RitualFold.visibleAndHidden(plan, anchor.at.minusMinutes(1))

        assertEquals(
            listOf("alcohol_cutoff", "dinner", "exercise_cutoff"),
            visible.map { it.key },
        )
        assertEquals(allKeys().size, visible.size + hidden)
        assertEquals(allKeys().size - (RitualFold.VISIBLE_AFTER_NEXT + 1), hidden)
    }

    @Test
    fun `steps that already started fold instead of holding the top`() {
        val plan = plan()
        val anchor = plan.steps.first { it.spec.key == "brain_dump" }
        val (visible, hidden) = RitualFold.visibleAndHidden(plan, anchor.at.minusMinutes(1))

        assertEquals(
            listOf("brain_dump", "paper_book", "lights_out"),
            visible.map { it.key },
        )
        assertTrue(visible.none { it.key == "caffeine_cutoff" })
        assertEquals(allKeys().size - 3, hidden)
    }

    @Test
    fun `near the end the visible window clamps but still covers the full protocol`() {
        val plan = plan()
        val anchor = plan.steps.first { it.spec.key == "paper_book" }
        val (visible, hidden) = RitualFold.visibleAndHidden(plan, anchor.at.minusMinutes(1))

        assertEquals(listOf("paper_book", "lights_out"), visible.map { it.key })
        assertEquals(allKeys().size - 2, hidden)
        assertEquals(allKeys().size, visible.size + hidden)
    }

    @Test
    fun `after lights out the fold is the whole protocol`() {
        val plan = plan()
        val (visible, hidden) = RitualFold.visibleAndHidden(plan, plan.bedtime.plusMinutes(5))

        assertTrue(visible.isEmpty())
        assertEquals(allKeys().size, hidden)
    }

    @Test
    fun `a plan with only lights out left folds the full list`() {
        val plan = plan(setOf("lights_out"))
        val now = plan.steps.single().at.minusMinutes(30)
        val (visible, hidden) = RitualFold.visibleAndHidden(plan, now)

        assertTrue(visible.isEmpty())
        assertEquals(allKeys().size, hidden)
    }

    @Test
    fun `planned and folded steps always add up to the full protocol`() {
        val enabled = allKeys() - "warm_shower"
        val plan = plan(enabled)
        listOf(
            "caffeine_cutoff",
            "alcohol_cutoff",
            "dim_lights",
            "brain_dump",
            "paper_book",
        ).forEach { anchorKey ->
            val anchor = plan.steps.first { it.spec.key == anchorKey }
            val (visible, hidden) =
                RitualFold.visibleAndHidden(plan, anchor.at.minusMinutes(1))

            assertEquals(anchorKey, visible.first().key)
            assertEquals(allKeys().size, visible.size + hidden)
            assertTrue(visible.size <= RitualFold.VISIBLE_AFTER_NEXT + 1)
            assertTrue(hidden >= 0)
        }
    }
}
