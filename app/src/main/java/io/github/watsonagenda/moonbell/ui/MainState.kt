package io.github.watsonagenda.moonbell.ui

import android.content.Context
import io.github.watsonagenda.moonbell.data.MoonbellSettings
import io.github.watsonagenda.moonbell.domain.CleanNight
import io.github.watsonagenda.moonbell.domain.NightPlan
import io.github.watsonagenda.moonbell.domain.PlannedStep
import io.github.watsonagenda.moonbell.domain.SleepPlanEngine
import io.github.watsonagenda.moonbell.domain.WindDownProtocol
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

data class MainUiState(
    val settings: MoonbellSettings,
    val now: ZonedDateTime,
    val nightOf: LocalDate,
    val plan: NightPlan,
    val bedtime: ZonedDateTime,
    val wake: ZonedDateTime,
    val acked: Boolean,
    val nextStep: PlannedStep?,
    val minutesToBedtime: Long,
    val sleepWindowMinutes: Long,
) {
    val greetingRes: Int
        get() = when (now.hour) {
            in 5..10 -> io.github.watsonagenda.moonbell.R.string.greeting_morning
            in 11..16 -> io.github.watsonagenda.moonbell.R.string.greeting_afternoon
            in 17..22 -> io.github.watsonagenda.moonbell.R.string.greeting_evening
            else -> io.github.watsonagenda.moonbell.R.string.greeting_late
        }

    val pastBedtime: Boolean get() = now.isAfter(bedtime)
    val nearBedtime: Boolean get() = now.isAfter(bedtime.minusMinutes(15))
    /** Minutes actually borrowed for the displayed night; 0 when the ledger is stale. */
    val borrowedTonight: Int
        get() = CleanNight.borrowedFor(settings, nightOf)
    /** Confirmed bed with no escape hatch used — the quiet "you did this yourself" night. */
    val cleanTonight: Boolean
        get() = CleanNight.isClean(
            settings = settings,
            nightOf = nightOf,
            acked = acked,
            nowMs = now.toInstant().toEpochMilli(),
        )
    /** Whether Tonight has an experiment line, so the morning entry can avoid duplicating it. */
    val experimentLineVisible: Boolean
        get() {
            val experiment = settings.experiment ?: return false
            val spec = WindDownProtocol.steps.firstOrNull { it.key == experiment.stepKey }
                ?: return false
            val finished = nightOf.isAfter(experiment.end)
            return finished || experiment.isActive(nightOf)
        }
    /** A quiet morning-after path to insights; no numbers on the first screen. */
    val morningInsightsAvailable: Boolean
        get() = now.hour in 5..11 &&
            !experimentLineVisible &&
            settings.nightLog.any {
                it.nightEpochDay == now.toLocalDate().minusDays(1).toEpochDay() &&
                    it.ackedAtEpochMs > 0
            }
}

fun buildMainUiState(settings: MoonbellSettings, now: ZonedDateTime): MainUiState {
    val zone = now.zone
    val nightOf = SleepPlanEngine.currentNight(now, settings.bedtime)
    val plan = SleepPlanEngine.planFor(
        nightOf = nightOf,
        bedtime = settings.bedtime,
        zone = zone,
        specs = WindDownProtocol.steps,
        enabledKeys = WindDownProtocol.enabledKeys(settings.disabledStepKeys),
        offsetOverrides = settings.stepOffsets,
    )
    val bedtime = plan.bedtime
    var wake = SleepPlanEngine.bedtimeInstant(nightOf, settings.wakeTime, zone)
    if (!wake.isAfter(bedtime)) wake = wake.plusDays(1)
    val windowMinutes = java.time.Duration.between(bedtime, wake).toMinutes()
    return MainUiState(
        settings = settings,
        now = now,
        nightOf = nightOf,
        plan = plan,
        bedtime = bedtime,
        wake = wake,
        acked = settings.isAckedFor(nightOf),
        nextStep = plan.nextStep(now),
        minutesToBedtime = java.time.temporal.ChronoUnit.MINUTES.between(now, bedtime).coerceAtLeast(0),
        sleepWindowMinutes = windowMinutes,
    )
}

object MoonbellFormat {

    fun time(context: Context, time: LocalTime): String {
        val date = LocalDate.now().atTime(time).atZone(ZoneId.systemDefault()).toInstant()
        return android.text.format.DateFormat.getTimeFormat(context).format(Date.from(date))
    }

    fun minutesText(context: Context, minutes: Long): String {
        val h = minutes / 60
        val m = minutes % 60
        return if (h > 0) {
            context.getString(io.github.watsonagenda.moonbell.R.string.home_duration_hm, h.toInt(), m.toInt())
        } else {
            context.getString(io.github.watsonagenda.moonbell.R.string.home_duration_m, m.toInt())
        }
    }

    fun dateLabel(now: ZonedDateTime): String =
        DateTimeFormatter.ofPattern("EEEE · MMM d", Locale.getDefault()).format(now)
}
