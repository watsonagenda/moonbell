package io.github.watsonagenda.moonbell

import io.github.watsonagenda.moonbell.domain.NightPlan
import io.github.watsonagenda.moonbell.domain.SleepPlanEngine
import io.github.watsonagenda.moonbell.domain.TONIGHT_RING_WINDOW_MINUTES
import io.github.watsonagenda.moonbell.domain.WindDownProtocol
import io.github.watsonagenda.moonbell.domain.activeCutoffs
import io.github.watsonagenda.moonbell.domain.nextRingStep
import io.github.watsonagenda.moonbell.domain.nextTonightStep
import io.github.watsonagenda.moonbell.domain.ringMarkerAngles
import io.github.watsonagenda.moonbell.domain.tonightRingMarkers
import io.github.watsonagenda.moonbell.domain.tonightRingMinute
import io.github.watsonagenda.moonbell.domain.tonightRingProgress
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TonightRingTest {

    private val zone = ZoneId.of("America/New_York")
    private val night = LocalDate.of(2026, 12, 19)
    private val bedtime = LocalTime.of(21, 30)
    private val allKeys = WindDownProtocol.steps.map { it.key }.toSet()

    private fun planFor(
        bedtime: LocalTime = this.bedtime,
        enabledKeys: Set<String> = WindDownProtocol.liteKeys,
        offsetOverrides: Map<String, Int> = emptyMap(),
    ): NightPlan = SleepPlanEngine.planFor(
        nightOf = night,
        bedtime = bedtime,
        zone = zone,
        specs = WindDownProtocol.steps,
        enabledKeys = enabledKeys,
        offsetOverrides = offsetOverrides,
    )

    @Test
    fun `ring is empty before the ninety minute window`() {
        val plan = planFor()
        val before = plan.bedtime.minusMinutes(TONIGHT_RING_WINDOW_MINUTES + 1)

        assertEquals(0f, tonightRingProgress(plan, before), 0.001f)
    }

    @Test
    fun `ring starts at the ninety minute window`() {
        val plan = planFor()
        val start = plan.bedtime.minusMinutes(TONIGHT_RING_WINDOW_MINUTES)

        assertEquals(0f, tonightRingProgress(plan, start), 0.001f)
    }

    @Test
    fun `ring is half full forty five minutes before lights out`() {
        val plan = planFor()
        val halfway = plan.bedtime.minusMinutes(45)

        assertEquals(0.5f, tonightRingProgress(plan, halfway), 0.001f)
    }

    @Test
    fun `ring is full at lights out and stays full afterwards`() {
        val plan = planFor()

        assertEquals(1f, tonightRingProgress(plan, plan.bedtime), 0.001f)
        assertEquals(1f, tonightRingProgress(plan, plan.bedtime.plusMinutes(20)), 0.001f)
    }

    @Test
    fun `ring follows a bedtime that crosses midnight`() {
        val plan = planFor(bedtime = LocalTime.of(0, 30))
        val start = plan.bedtime.minusMinutes(TONIGHT_RING_WINDOW_MINUTES)
        val halfway = plan.bedtime.minusMinutes(45)

        assertEquals(night, start.toLocalDate())
        assertEquals(LocalTime.of(23, 0), start.toLocalTime())
        assertEquals(0f, tonightRingProgress(plan, start), 0.001f)
        assertEquals(0.5f, tonightRingProgress(plan, halfway), 0.001f)
        assertEquals(1f, tonightRingProgress(plan, plan.bedtime), 0.001f)
    }

    @Test
    fun `ring markers include both boundaries and exclude earlier steps`() {
        val plan = planFor(enabledKeys = allKeys)
        val markers = tonightRingMarkers(plan)

        assertEquals(
            listOf(
                "work_shutdown",
                "warm_shower",
                "phone_away",
                "bedroom_mode",
                "brain_dump",
                "paper_book",
                "lights_out",
            ),
            markers.map { it.spec.key },
        )
        assertTrue(markers.none { it.spec.key in setOf("caffeine_cutoff", "alcohol_cutoff", "exercise_cutoff") })
    }

    @Test
    fun `ring markers only include enabled steps inside the window`() {
        val enabled = setOf("exercise_cutoff", "phone_away", "paper_book", "lights_out")
        val plan = planFor(enabledKeys = enabled)

        assertEquals(
            listOf("phone_away", "paper_book", "lights_out"),
            tonightRingMarkers(plan).map { it.spec.key },
        )
    }

    @Test
    fun `ring keeps a passed cutoff marker when it is placed inside the window`() {
        val enabled = setOf("exercise_cutoff", "lights_out")
        val plan = planFor(
            enabledKeys = enabled,
            offsetOverrides = mapOf("exercise_cutoff" to -90),
        )
        val cutoff = plan.steps.first { it.spec.key == "exercise_cutoff" }
        val afterCutoff = cutoff.at.plusMinutes(1)

        assertEquals(
            listOf("exercise_cutoff", "lights_out"),
            tonightRingMarkers(plan).map { it.spec.key },
        )
        assertEquals(
            listOf("exercise_cutoff"),
            activeCutoffs(plan, afterCutoff).map { it.spec.key },
        )
    }

    @Test
    fun `active cutoffs are only the passed ones still before lights out`() {
        val plan = planFor(enabledKeys = allKeys)
        val afterCaffeine = plan.steps.first { it.spec.key == "caffeine_cutoff" }.at.plusMinutes(1)
        val afterAlcohol = plan.steps.first { it.spec.key == "alcohol_cutoff" }.at.plusMinutes(1)

        assertEquals(
            listOf("caffeine_cutoff"),
            activeCutoffs(plan, afterCaffeine).map { it.spec.key },
        )
        assertEquals(
            listOf("caffeine_cutoff", "alcohol_cutoff"),
            activeCutoffs(plan, afterAlcohol).map { it.spec.key },
        )
        assertTrue(activeCutoffs(plan, plan.bedtime).isEmpty())
    }

    @Test
    fun `next ring step skips earlier cutoffs outside the window`() {
        val plan = planFor(enabledKeys = allKeys)
        val afternoon = plan.bedtime.minusHours(4)

        assertEquals("work_shutdown", nextRingStep(plan, afternoon)?.spec?.key)
    }

    @Test
    fun `ring markers respect done steps without dropping them`() {
        val plan = planFor()
        val afterWorkShutdown = plan.bedtime
            .minusMinutes(TONIGHT_RING_WINDOW_MINUTES)
            .plusMinutes(20)

        assertTrue(
            ringMarkerAngles(plan, afterWorkShutdown, setOf("phone_away"))
                .first { it.step.spec.key == "phone_away" }
                .isNext.not(),
        )
        assertTrue(
            ringMarkerAngles(plan, afterWorkShutdown, setOf("phone_away"))
                .first { it.step.spec.key == "paper_book" }
                .isNext,
        )
        assertTrue(
            ringMarkerAngles(plan, afterWorkShutdown, setOf("phone_away"))
                .any { it.step.spec.key == "phone_away" },
        )
    }

    @Test
    fun `next up matches the full plan outside the ring window`() {
        val plan = planFor(enabledKeys = allKeys)
        val noon = plan.bedtime.minusHours(9)
        val paperBook = plan.steps.first { it.spec.key == "paper_book" }

        assertEquals("caffeine_cutoff", nextTonightStep(plan, noon)?.spec?.key)
        assertEquals("lights_out", nextTonightStep(plan, paperBook.at)?.spec?.key)
        assertNull(nextTonightStep(plan, plan.bedtime))
    }

    @Test
    fun `next ring step falls back to lights out after the last ordinary step starts`() {
        val plan = planFor()
        val paperBook = plan.steps.first { it.spec.key == "paper_book" }
        val atPaperBook = nextRingStep(plan, paperBook.at)
        val markers = ringMarkerAngles(plan, paperBook.at)

        assertEquals("lights_out", atPaperBook?.spec?.key)
        assertTrue(markers.first { it.step.spec.key == "lights_out" }.isNext)
        assertFalse(markers.first { it.step.spec.key == "paper_book" }.isNext)
        assertNull(nextRingStep(plan, plan.bedtime))
    }

    @Test
    fun `ring marker angles map the inclusive window to 360 degrees`() {
        val plan = planFor(enabledKeys = allKeys)
        val start = plan.bedtime.minusMinutes(TONIGHT_RING_WINDOW_MINUTES)
        val markers = ringMarkerAngles(plan, start)

        assertEquals(0f, markers.first { it.step.spec.key == "work_shutdown" }.angle, 0.001f)
        assertEquals(360f, markers.first { it.step.spec.key == "lights_out" }.angle, 0.001f)
        assertEquals(180f, markers.first { it.step.spec.key == "bedroom_mode" }.angle, 0.001f)
    }

    @Test
    fun `ring minute bucket changes once at the next minute boundary`() {
        val plan = planFor()
        val withinMinuteA = plan.bedtime.minusMinutes(45).plusSeconds(5)
        val withinMinuteB = plan.bedtime.minusMinutes(45).plusSeconds(59)
        val nextMinute = withinMinuteB.plusSeconds(1)

        assertEquals(tonightRingMinute(withinMinuteA), tonightRingMinute(withinMinuteB))
        assertEquals(0.5f, tonightRingProgress(plan, tonightRingMinute(withinMinuteA)), 0.001f)
        assertNotEquals(tonightRingMinute(plan.bedtime.minusMinutes(45)), tonightRingMinute(nextMinute))
    }

}
