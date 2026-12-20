package io.github.watsonagenda.moonbell

import io.github.watsonagenda.moonbell.data.MoonbellSettings
import io.github.watsonagenda.moonbell.domain.SleepPlanEngine
import io.github.watsonagenda.moonbell.domain.TONIGHT_RING_WINDOW_MINUTES
import io.github.watsonagenda.moonbell.domain.WindDownProtocol
import io.github.watsonagenda.moonbell.domain.futureUndoneCount
import io.github.watsonagenda.moonbell.domain.isStillWindingWindow
import io.github.watsonagenda.moonbell.domain.nextRingStep
import io.github.watsonagenda.moonbell.domain.shouldAllowFifteenMore
import io.github.watsonagenda.moonbell.domain.shouldRemindStep
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StepDoneTest {

    private val zone = ZoneId.of("America/New_York")
    private val night = LocalDate.of(2026, 12, 19)
    private val bedtime = LocalTime.of(21, 30)

    private fun settings(
        doneKeys: Set<String> = emptySet(),
        doneNight: Long = night.toEpochDay(),
        borrowUsedNight: Long = 0L,
    ) = MoonbellSettings(
        doneStepKeysTonight = doneKeys,
        stepDoneNightEpochDay = doneNight,
        borrowFifteenUsedNightEpochDay = borrowUsedNight,
    )

    private fun planFor(bedtime: LocalTime = this.bedtime) = SleepPlanEngine.planFor(
        nightOf = night,
        bedtime = bedtime,
        zone = zone,
        specs = WindDownProtocol.steps,
        enabledKeys = WindDownProtocol.liteKeys,
    )

    @Test
    fun `done steps do not remind while lights out still reminds`() {
        val state = settings(doneKeys = setOf("phone_away"))

        assertFalse(shouldRemindStep(state, night, "phone_away"))
        assertTrue(shouldRemindStep(state, night, "lights_out"))
    }

    @Test
    fun `stale bookmarks are filtered to their own night`() {
        val lastNight = night.minusDays(1)
        val state = settings(doneKeys = setOf("phone_away"), doneNight = lastNight.toEpochDay())

        assertFalse(shouldRemindStep(state, lastNight, "phone_away"))
        assertTrue(shouldRemindStep(state, night, "phone_away"))
    }

    @Test
    fun `lights out is immune to stale or current done bookmarks`() {
        val stale = settings(
            doneKeys = setOf("lights_out"),
            doneNight = night.minusDays(1).toEpochDay(),
        )
        val current = settings(doneKeys = setOf("lights_out"))

        assertTrue(shouldRemindStep(stale, night, "lights_out"))
        assertTrue(shouldRemindStep(current, night, "lights_out"))
    }

    @Test
    fun `fifteen more minutes is allowed once per night`() {
        assertTrue(shouldAllowFifteenMore(settings(), night))
        assertFalse(
            shouldAllowFifteenMore(
                settings(borrowUsedNight = night.toEpochDay()),
                night,
            ),
        )
        assertTrue(
            shouldAllowFifteenMore(
                settings(borrowUsedNight = night.minusDays(1).toEpochDay()),
                night,
            ),
        )
    }

    @Test
    fun `next ring step skips done steps and falls back to lights out`() {
        val plan = planFor()
        val phoneAway = plan.steps.first { it.spec.key == "phone_away" }
        val paperBook = plan.steps.first { it.spec.key == "paper_book" }
        val afterWorkShutdown = plan.bedtime
            .minusMinutes(TONIGHT_RING_WINDOW_MINUTES)
            .plusMinutes(20)

        assertEquals("phone_away", nextRingStep(plan, afterWorkShutdown)?.spec?.key)
        assertEquals(
            "paper_book",
            nextRingStep(plan, afterWorkShutdown, setOf("phone_away"))?.spec?.key,
        )
        assertEquals(
            "lights_out",
            nextRingStep(plan, afterWorkShutdown, setOf("phone_away", "paper_book"))?.spec?.key,
        )
        assertEquals(
            "lights_out",
            nextRingStep(
                plan,
                afterWorkShutdown,
                setOf("phone_away", "paper_book", "lights_out"),
            )?.spec?.key,
        )
        assertEquals("lights_out", nextRingStep(plan, paperBook.at)?.spec?.key)
        assertNull(nextRingStep(plan, plan.bedtime))
    }

    @Test
    fun `winding window covers the ninety minutes before lights out`() {
        val lightsOut = SleepPlanEngine.bedtimeInstant(night, bedtime, zone)

        assertFalse(isStillWindingWindow(night, bedtime, lightsOut.minusMinutes(91)))
        assertTrue(isStillWindingWindow(night, bedtime, lightsOut.minusMinutes(90)))
        assertFalse(isStillWindingWindow(night, bedtime, lightsOut))
        assertFalse(isStillWindingWindow(night, bedtime, lightsOut.plusMinutes(1)))
    }

    @Test
    fun `winding window around a bedtime before noon stays on the same evening`() {
        val smallHoursBedtime = LocalTime.of(0, 30)
        val eveningAtWindowStart = night.atTime(23, 0).atZone(zone)

        assertFalse(isStillWindingWindow(night, smallHoursBedtime, eveningAtWindowStart.minusMinutes(1)))
        assertTrue(isStillWindingWindow(night, smallHoursBedtime, eveningAtWindowStart))
    }

    @Test
    fun `future undone count ignores passed done and lights out steps`() {
        val plan = SleepPlanEngine.planFor(
            nightOf = night,
            bedtime = bedtime,
            zone = zone,
            specs = WindDownProtocol.steps,
            enabledKeys = WindDownProtocol.enabledKeys(emptySet()),
        )
        val afterWorkShutdown = plan.bedtime
            .minusMinutes(TONIGHT_RING_WINDOW_MINUTES)
            .plusMinutes(20)

        assertEquals(5, futureUndoneCount(plan, afterWorkShutdown, emptySet()))
        assertEquals(4, futureUndoneCount(plan, afterWorkShutdown, setOf("warm_shower")))
        assertEquals(
            0,
            futureUndoneCount(plan, plan.steps.last { it.spec.key != "lights_out" }.at, emptySet()),
        )
    }
}
