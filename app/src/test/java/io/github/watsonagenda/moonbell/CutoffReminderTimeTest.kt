package io.github.watsonagenda.moonbell

import io.github.watsonagenda.moonbell.domain.CUTOFF_REMINDER_LEAD_MINUTES
import io.github.watsonagenda.moonbell.domain.PlannedStep
import io.github.watsonagenda.moonbell.domain.RitualStepKind
import io.github.watsonagenda.moonbell.domain.RitualStepSpec
import io.github.watsonagenda.moonbell.domain.SleepPlanEngine
import io.github.watsonagenda.moonbell.domain.StepIcon
import io.github.watsonagenda.moonbell.domain.EvidenceStrength
import io.github.watsonagenda.moonbell.domain.WindDownProtocol
import io.github.watsonagenda.moonbell.domain.cutoffReminderStillDeliverable
import io.github.watsonagenda.moonbell.domain.reminderMomentFor
import io.github.watsonagenda.moonbell.notify.MoonbellNotifications
import java.nio.file.Path
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class CutoffReminderTimeTest {

    private val zone = ZoneId.of("Asia/Shanghai")
    private val night = LocalDate.of(2026, 12, 8)

    private fun plan(bedtime: LocalTime = LocalTime.of(21, 30)) = SleepPlanEngine.planFor(
        nightOf = night,
        bedtime = bedtime,
        zone = zone,
        specs = WindDownProtocol.steps,
        enabledKeys = WindDownProtocol.steps.map { it.key }.toSet(),
    )

    private fun spec(kind: RitualStepKind, offsetMinutes: Int) = RitualStepSpec(
        key = if (kind == RitualStepKind.CUTOFF) "cutoff" else "moment",
        offsetMinutes = offsetMinutes,
        titleRes = 0,
        bodyRes = 0,
        icon = StepIcon.MOON,
        strength = EvidenceStrength.MODERATE,
        kind = kind,
    )

    private fun step(kind: RitualStepKind, offsetMinutes: Int): PlannedStep {
        val plan = plan()
        return PlannedStep(spec(kind, offsetMinutes), plan.bedtime.plusMinutes(offsetMinutes.toLong()))
    }

    @Test
    fun `cutoff reminders fire thirty minutes before the deadline`() {
        val plan = plan()
        val caffeine = plan.steps.first { it.spec.key == "caffeine_cutoff" }
        val now = plan.bedtime.minusHours(9)

        val reminderAt = reminderMomentFor(caffeine, now)

        assertEquals(plan.bedtime.minusHours(8).minusMinutes(30), reminderAt)
        assertEquals(LocalTime.of(13, 0), reminderAt?.toLocalTime())
        assertEquals(LocalTime.of(13, 30), caffeine.at.toLocalTime())
        assertEquals(30L, CUTOFF_REMINDER_LEAD_MINUTES)
    }

    @Test
    fun `moment reminders still fire at their own time`() {
        val plan = plan()
        val dinner = plan.steps.first { it.spec.key == "dinner" }
        val now = plan.bedtime.minusHours(5)

        assertEquals(dinner.at, reminderMomentFor(dinner, now))
    }

    @Test
    fun `a passed reminder is never backfilled on reschedule`() {
        val plan = plan()
        val caffeine = plan.steps.first { it.spec.key == "caffeine_cutoff" }
        val afterReminder = caffeine.at.minusMinutes(29)
        val afterCutoff = caffeine.at.plusMinutes(1)
        val moment = step(RitualStepKind.MOMENT, -10)

        assertNull(reminderMomentFor(caffeine, caffeine.at.minusMinutes(CUTOFF_REMINDER_LEAD_MINUTES)))
        assertNull(reminderMomentFor(caffeine, afterReminder))
        assertNull(reminderMomentFor(caffeine, afterCutoff))
        assertEquals(moment.at, reminderMomentFor(moment, afterCutoff))
    }

    @Test
    fun `late cutoff delivery is accepted before the deadline and rejected from it`() {
        val plan = plan()
        val caffeine = plan.steps.first { it.spec.key == "caffeine_cutoff" }

        assertTrue(cutoffReminderStillDeliverable(caffeine, caffeine.at.minusSeconds(1)))
        assertFalse(cutoffReminderStillDeliverable(caffeine, caffeine.at))
        assertFalse(cutoffReminderStillDeliverable(caffeine, caffeine.at.plusMinutes(59)))
    }

    @Test
    fun `late moment delivery keeps the ordinary grace window`() {
        val moment = step(RitualStepKind.MOMENT, -60)

        assertTrue(cutoffReminderStillDeliverable(moment, moment.at.plusMinutes(59)))
        assertTrue(cutoffReminderStillDeliverable(moment, moment.at.plusHours(2)))
    }

    @Test
    fun `all three cutoff steps share the same reminder model`() {
        val plan = plan(bedtime = LocalTime.of(1, 30))
        val now = plan.bedtime.minusHours(10)
        val expected = mapOf(
            "caffeine_cutoff" to plan.bedtime.minusHours(8).minusMinutes(30),
            "alcohol_cutoff" to plan.bedtime.minusHours(4).minusMinutes(30),
            "exercise_cutoff" to plan.bedtime.minusMinutes(180),
        )

        expected.forEach { (key, reminderAt) ->
            val step = plan.steps.first { it.spec.key == key }
            assertEquals(reminderAt, reminderMomentFor(step, now))
        }
    }

    @Test
    fun `simultaneous reminders use distinct step notification ids`() {
        val dinner = WindDownProtocol.steps.first { it.key == "dinner" }
        val exercise = WindDownProtocol.steps.first { it.key == "exercise_cutoff" }

        assertNotEquals(
            MoonbellNotifications.stepNotificationId(dinner),
            MoonbellNotifications.stepNotificationId(exercise),
        )
        val ids = WindDownProtocol.steps.map { MoonbellNotifications.stepNotificationId(it) }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun `every reminder time is resolved at the notify boundary`() {
        val source = Path.of(
            "src/main/java/io/github/watsonagenda/moonbell/alarm/ReminderReceiver.kt",
        ).toFile().readText()

        assertTrue(source.contains("val reminderTime = MoonbellFormat.time(context, step.at.toLocalTime())"))
        assertTrue(source.contains("MoonbellNotifications.showStep(context, spec, reminderTime)"))
        assertFalse(source.contains("MoonbellNotifications.showStep(context, spec)"))
    }

    @Test
    fun `cutoff gate follows the user's shifted offset`() {
        val plan = SleepPlanEngine.planFor(
            nightOf = night,
            bedtime = LocalTime.of(21, 30),
            zone = zone,
            specs = WindDownProtocol.steps,
            enabledKeys = WindDownProtocol.steps.map { it.key }.toSet(),
            offsetOverrides = mapOf("caffeine_cutoff" to -300),
        )
        val caffeine = plan.steps.first { it.spec.key == "caffeine_cutoff" }
        val defaultDeadline = plan.bedtime.minusHours(8)

        assertTrue(cutoffReminderStillDeliverable(caffeine, defaultDeadline.plusMinutes(1)))
        assertFalse(cutoffReminderStillDeliverable(caffeine, caffeine.at))
    }
}
