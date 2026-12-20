package io.github.watsonagenda.moonbell.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.watsonagenda.moonbell.MoonbellApp
import io.github.watsonagenda.moonbell.data.AppLanguage
import io.github.watsonagenda.moonbell.data.AuditLog
import io.github.watsonagenda.moonbell.data.MoonbellSettings
import io.github.watsonagenda.moonbell.data.UsageMonitor
import io.github.watsonagenda.moonbell.data.Diagnostics
import io.github.watsonagenda.moonbell.domain.Escalation
import io.github.watsonagenda.moonbell.domain.NightPlan
import io.github.watsonagenda.moonbell.domain.PlannedStep
import io.github.watsonagenda.moonbell.domain.SleepPlanEngine
import io.github.watsonagenda.moonbell.domain.shouldRemindStep
import io.github.watsonagenda.moonbell.domain.WindDownProtocol
import io.github.watsonagenda.moonbell.domain.cutoffReminderStillDeliverable
import io.github.watsonagenda.moonbell.notify.MoonbellNotifications
import io.github.watsonagenda.moonbell.ui.MoonbellFormat
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? MoonbellApp ?: return
        MoonbellNotifications.ensureChannels(context)
        val pending = goAsync()
        app.appScope.launch {
            try {
                val settings = app.container.settingsRepository.settingsSnapshot()
                val now = ZonedDateTime.now()
                when (intent.action) {
                    ACTION_STEP -> handleStep(context, app, settings, intent, now)
                    ACTION_ESCALATION -> handleEscalation(context, app, settings, intent, now)
                    ACTION_MORNING -> handleMorning(context, app, settings, intent, now)
                    ACTION_CAPSULE_START -> handleCapsuleStart(context, settings, intent, now)
                    ACTION_WHITE_SPACE -> handleWhiteSpace(context, settings, intent, now)
                    ACTION_FIFTEEN_MORE_CHECK ->
                        handleFifteenMoreCheck(context, app, settings, intent, now)
                    ACTION_TOMORROW_NOTE -> handleTomorrowNote(context, app, settings, intent, now)
                }
                // A step boundary is when the plan on the watch and the
                // widget visibly moves; refresh both exactly then.
                runCatching { app.refreshSurfaces(settings, force = true) }
            } finally {
                pending.finish()
            }
        }
    }

    private fun handleStep(
        context: Context,
        app: MoonbellApp,
        settings: MoonbellSettings,
        intent: Intent,
        now: ZonedDateTime,
    ) {
        val nightOf = intent.nightOf() ?: return
        if (settings.isAckedFor(nightOf)) return
        val spec = WindDownProtocol.spec(intent.getStringExtra(EXTRA_STEP_KEY) ?: return) ?: return
        if (spec.key in settings.disabledStepKeys) return
        if (!shouldRemindStep(settings, nightOf, spec.key)) return

        val bedtime = SleepPlanEngine.bedtimeInstant(nightOf, settings.bedtime, now.zone)
        // A reboot can deliver long-stale alarms; never nag about a moment that's gone.
        val triggerAt = intent.getLongExtra(EXTRA_TRIGGER_AT_MS, 0L)
        val stale = if (triggerAt > 0L) {
            now.toInstant().toEpochMilli() > triggerAt + STALE_MINUTES * 60_000L
        } else {
            now.isAfter(bedtime.plusMinutes(STALE_MINUTES))
        }
        // A cutoff reminder cannot be re-allowed by the late-delivery window: once
        // the deadline has arrived the choice it is about is already gone.
        val effectiveOffset = settings.stepOffsets[spec.key] ?: spec.offsetMinutes
        val step = PlannedStep(spec, bedtime.plusMinutes(effectiveOffset.toLong()))
        val cutoffPassed = !cutoffReminderStillDeliverable(step, now)
        Diagnostics.log(
            context,
            "Reminder",
            "step ${spec.key} night=$nightOf stale=$stale cutoffPassed=$cutoffPassed " +
                "acked=${settings.isAckedFor(nightOf)}",
        )
        if (stale || cutoffPassed) return

        val minutesToBedtime = ChronoUnit.MINUTES.between(now, bedtime).coerceAtLeast(0)

        if (spec.key == "lights_out") {
            MoonbellNotifications.cancelWindDownStatus(context)
            MoonbellNotifications.showBedtime(context, settings, nightOf)
            AuditLog.record(context, AuditLog.EVENT_STEP_FIRED, spec.key, nightOf.toEpochDay())
            val firstEscalation = now.plusMinutes(Escalation.offsetsMinutes.first().toLong())
            app.container.reminderScheduler.scheduleEscalation(
                nightOf,
                index = 0,
                triggerAtMillis = firstEscalation.toInstant().toEpochMilli(),
            )
        } else {
            val reminderTime = MoonbellFormat.time(context, step.at.toLocalTime())
            MoonbellNotifications.showStep(context, spec, reminderTime)
            AuditLog.record(context, AuditLog.EVENT_STEP_FIRED, spec.key, nightOf.toEpochDay())
            if (minutesToBedtime in 0..120) {
                val plan = SleepPlanEngine.planFor(
                    nightOf = nightOf,
                    bedtime = settings.bedtime,
                    zone = now.zone,
                    specs = WindDownProtocol.steps,
                    enabledKeys = WindDownProtocol.enabledKeys(settings.disabledStepKeys),
                    offsetOverrides = settings.stepOffsets,
                )
                val nextTitle = plan.nextStep(now)?.let {
                    AppLanguage.wrap(context).getString(it.spec.titleRes)
                }
                val (progress, points) = capsuleProgress(now, bedtime, plan)
                MoonbellNotifications.showWindDownStatus(
                    context,
                    bedtime.toInstant().toEpochMilli(),
                    nightOf,
                    minutesToBedtime,
                    nextTitle,
                    progress,
                    points,
                )
            }
        }
    }

    private fun handleEscalation(
        context: Context,
        app: MoonbellApp,
        settings: MoonbellSettings,
        intent: Intent,
        now: ZonedDateTime,
    ) {
        val nightOf = intent.nightOf() ?: return
        if (settings.isAckedFor(nightOf)) return
        val index = intent.getIntExtra(EXTRA_ESCALATION_INDEX, -1)
        if (index !in Escalation.offsetsMinutes.indices) return

        val bedtime = SleepPlanEngine.bedtimeInstant(nightOf, settings.bedtime, now.zone)
        if (now.isAfter(bedtime.plusMinutes(STALE_MINUTES))) return

        val foregroundLabel = foregroundWatchedAppLabel(context, settings)
        Diagnostics.log(
            context,
            "Reminder",
            "escalation index=$index night=$nightOf fg=$foregroundLabel",
        )
        MoonbellNotifications.showEscalation(context, settings, nightOf, index)

        val nextIndex = index + 1
        if (nextIndex < Escalation.offsetsMinutes.size) {
            val scheduled = bedtime.plusMinutes(Escalation.offsetsMinutes[nextIndex].toLong())
            val minimum = now.plusMinutes(2)
            val fireAt = if (scheduled.isAfter(minimum)) scheduled else minimum
            app.container.reminderScheduler.scheduleEscalation(
                nightOf,
                nextIndex,
                fireAt.toInstant().toEpochMilli(),
            )
        }
    }

    private fun handleCapsuleStart(
        context: Context,
        settings: MoonbellSettings,
        intent: Intent,
        now: ZonedDateTime,
    ) {
        val nightOf = intent.nightOf() ?: return
        if (settings.isAckedFor(nightOf)) return
        val bedtime = SleepPlanEngine.bedtimeInstant(nightOf, settings.bedtime, now.zone)
        if (now.isAfter(bedtime)) return
        val plan = SleepPlanEngine.planFor(
            nightOf = nightOf,
            bedtime = settings.bedtime,
            zone = now.zone,
            specs = WindDownProtocol.steps,
            enabledKeys = WindDownProtocol.enabledKeys(settings.disabledStepKeys),
            offsetOverrides = settings.stepOffsets,
        )
        val minutes = ChronoUnit.MINUTES.between(now, bedtime).coerceAtLeast(0)
        val nextTitle = plan.nextStep(now)?.let {
            AppLanguage.wrap(context).getString(it.spec.titleRes)
        }
        val (progress, points) = capsuleProgress(now, bedtime, plan)
        MoonbellNotifications.showWindDownStatus(
            context,
            bedtime.toInstant().toEpochMilli(),
            nightOf,
            minutes,
            nextTitle,
            progress,
            points,
        )
        Diagnostics.log(context, "Reminder", "capsule start night=$nightOf minutes=$minutes")
    }

    private fun handleFifteenMoreCheck(
        context: Context,
        app: MoonbellApp,
        settings: MoonbellSettings,
        intent: Intent,
        now: ZonedDateTime,
    ) {
        val nightOf = intent.nightOf() ?: return
        app.container.reminderScheduler.cancelFifteenMoreCheck(nightOf)
        if (settings.isAckedFor(nightOf)) return
        val scheduledAtMs = intent.getLongExtra(EXTRA_SCHEDULED_AT_MS, 0L)
        val stale = scheduledAtMs <= 0L ||
            now.toInstant().toEpochMilli() > scheduledAtMs + STALE_MINUTES * 60_000L
        if (stale) return
        val hasRemainingStep = SleepPlanEngine.planFor(
            nightOf = nightOf,
            bedtime = settings.bedtime,
            zone = now.zone,
            specs = WindDownProtocol.steps,
            enabledKeys = WindDownProtocol.enabledKeys(settings.disabledStepKeys),
            offsetOverrides = settings.stepOffsets,
        ).steps.any { step ->
            step.spec.key != "lights_out" && shouldRemindStep(settings, nightOf, step.spec.key)
        }
        if (!hasRemainingStep) return
        MoonbellNotifications.showFifteenMore(context)
        Diagnostics.log(context, "Reminder", "fifteen more night=$nightOf")
    }

    private fun handleTomorrowNote(
        context: Context,
        app: MoonbellApp,
        settings: MoonbellSettings,
        intent: Intent,
        now: ZonedDateTime,
    ) {
        val nightOf = intent.nightOf() ?: return
        app.container.reminderScheduler.cancelTomorrowNote(nightOf)
        val scheduledAtMs = intent.getLongExtra(EXTRA_SCHEDULED_AT_MS, 0L)
        val stale = scheduledAtMs <= 0L ||
            now.toInstant().toEpochMilli() > scheduledAtMs + STALE_MINUTES * 60_000L
        if (stale) return
        val note = settings.tomorrowNote
            ?.takeIf { settings.tomorrowNoteDeliveryNightEpochDay == nightOf.toEpochDay() }
            ?.takeIf { it.isNotBlank() }
            ?: return
        MoonbellNotifications.showTomorrowNote(context, note)
        Diagnostics.log(context, "Reminder", "tomorrow note night=$nightOf")
    }

    private suspend fun handleMorning(
        context: Context,
        app: MoonbellApp,
        settings: MoonbellSettings,
        intent: Intent,
        now: ZonedDateTime,
    ) {
        if (!settings.morningAnchorEnabled) return
        val nightOf = intent.nightOf() ?: return
        val wake = SleepPlanEngine.bedtimeInstant(nightOf, settings.wakeTime, now.zone)
        val triggerAt = intent.getLongExtra(EXTRA_TRIGGER_AT_MS, 0L)
        val stale = if (triggerAt > 0L) {
            now.toInstant().toEpochMilli() > triggerAt + 3 * 60 * 60_000L
        } else {
            now.isAfter(wake.plusHours(3))
        }
        Diagnostics.log(context, "Reminder", "morning anchor night=$nightOf stale=$stale")
        if (stale) return
        if (MoonbellNotifications.showMorningAnchor(context)) {
            app.container.settingsRepository.recordMorningAnchorNote(nightOf)
        }
    }

    /**
     * One quiet daily nudge: a pocket of genuinely uncommitted time exists.
     * Fires at the user-chosen time when the feature is on; the scheduler
     * already skipped today's occurrence when it is not.
     */
    private fun handleWhiteSpace(
        context: Context,
        settings: MoonbellSettings,
        intent: Intent,
        now: ZonedDateTime,
    ) {
        if (!settings.whiteSpaceEnabled) return
        // A reboot can deliver long-stale alarms from days ago; the intended
        // trigger rides in the intent, so a delivery past the grace window is
        // dropped here and the scheduler re-arms tomorrow.
        val triggerAt = intent.getLongExtra(EXTRA_TRIGGER_AT_MS, 0L)
        val stale = triggerAt <= 0L ||
            now.toInstant().toEpochMilli() > triggerAt + 60 * 60_000L
        Diagnostics.log(context, "WhiteSpace", "fired stale=$stale")
        if (stale) return
        MoonbellNotifications.showWhiteSpace(context)
    }

    private fun capsuleProgress(
        now: ZonedDateTime,
        bedtime: ZonedDateTime,
        plan: NightPlan,
    ): Pair<Int, List<Int>> {
        val start = bedtime.minusMinutes(120)
        val total = ChronoUnit.MINUTES.between(start, bedtime).coerceAtLeast(1)
        val elapsed = ChronoUnit.MINUTES.between(start, now).coerceIn(0, total)
        val percent = (elapsed * 100 / total).toInt()
        val points = plan.steps.map { step ->
            val minutes = ChronoUnit.MINUTES.between(start, step.at).coerceIn(0, total)
            (minutes * 100 / total).toInt()
        }
        return percent to points
    }

    private fun foregroundWatchedAppLabel(context: Context, settings: MoonbellSettings): String? {
        if (settings.watchedPackages.isEmpty() || !UsageMonitor.hasUsageAccess(context)) return null
        val foreground = UsageMonitor.foregroundPackage(context) ?: return null
        return if (foreground in settings.watchedPackages) {
            UsageMonitor.appLabel(context, foreground)
        } else {
            null
        }
    }

    private fun Intent.nightOf(): LocalDate? {
        if (!hasExtra(EXTRA_NIGHT_EPOCH_DAY)) return null
        return LocalDate.ofEpochDay(getLongExtra(EXTRA_NIGHT_EPOCH_DAY, 0L))
    }

    companion object {
        const val ACTION_STEP = "io.github.watsonagenda.moonbell.action.STEP"
        const val ACTION_ESCALATION = "io.github.watsonagenda.moonbell.action.ESCALATION"
        const val ACTION_MORNING = "io.github.watsonagenda.moonbell.action.MORNING"
        const val ACTION_CAPSULE_START = "io.github.watsonagenda.moonbell.action.CAPSULE_START"
        const val ACTION_WHITE_SPACE = "io.github.watsonagenda.moonbell.action.WHITE_SPACE"
        const val ACTION_FIFTEEN_MORE_CHECK = "io.github.watsonagenda.moonbell.action.FIFTEEN_MORE_CHECK"
        const val ACTION_TOMORROW_NOTE = "io.github.watsonagenda.moonbell.action.TOMORROW_NOTE"
        const val EXTRA_STEP_KEY = "step_key"
        const val EXTRA_NIGHT_EPOCH_DAY = "night_epoch_day"
        const val EXTRA_ESCALATION_INDEX = "escalation_index"
        const val EXTRA_TRIGGER_AT_MS = "trigger_at_ms"
        const val EXTRA_SCHEDULED_AT_MS = "scheduled_at_ms"

        private const val STALE_MINUTES = 60L
    }
}
