package io.github.watsonagenda.moonbell.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import io.github.watsonagenda.moonbell.MainActivity
import io.github.watsonagenda.moonbell.data.SettingsRepository
import io.github.watsonagenda.moonbell.data.MoonbellSettings
import io.github.watsonagenda.moonbell.data.RuntimePrefs
import io.github.watsonagenda.moonbell.data.UsageMonitor
import io.github.watsonagenda.moonbell.data.Diagnostics
import io.github.watsonagenda.moonbell.domain.Escalation
import io.github.watsonagenda.moonbell.domain.DayEyeCareRule
import io.github.watsonagenda.moonbell.domain.LateNightPullBack
import io.github.watsonagenda.moonbell.domain.PlannedStep
import io.github.watsonagenda.moonbell.domain.SleepPlanEngine
import io.github.watsonagenda.moonbell.domain.UsageSchedule
import io.github.watsonagenda.moonbell.domain.WindDownProtocol
import io.github.watsonagenda.moonbell.domain.TONIGHT_RING_WINDOW_MINUTES
import io.github.watsonagenda.moonbell.domain.WhiteSpace
import io.github.watsonagenda.moonbell.domain.reminderMomentFor
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Keeps a rolling window of exact alarms armed for the nightly ritual. Nothing here
 * needs a foreground service: AlarmManager wakes the process, a receiver posts the
 * notification, and the chain reseeds itself on boot, timezone changes and app opens.
 */
class ReminderScheduler(
    context: Context,
    @Suppress("unused") private val settingsRepository: SettingsRepository,
) {
    private val appContext = context.applicationContext
    private val alarmManager = appContext.getSystemService(AlarmManager::class.java)

    suspend fun rescheduleAll(settings: MoonbellSettings) {
        val now = ZonedDateTime.now()
        cancelWindow(now)
        scheduleNextUsageCheck(settings, now)
        scheduleDayEyeCareCheck(settings, now)
        scheduleMorningAnchors(settings, now)
        scheduleCapsuleStarts(settings, now)
        scheduleWhiteSpace(settings, now)
        scheduleLateNightChecks(settings, now)
        scheduleBoundedExits(settings, now)
        val enabled = WindDownProtocol.enabledKeys(settings.disabledStepKeys)
        val firstNight = SleepPlanEngine.currentNight(now, settings.bedtime)
        for (nightOffset in 0 until NIGHTS_AHEAD) {
            val nightOf = firstNight.plusDays(nightOffset.toLong())
            val plan = SleepPlanEngine.planFor(
                nightOf = nightOf,
                bedtime = settings.bedtime,
                zone = now.zone,
                specs = WindDownProtocol.steps,
                enabledKeys = enabled,
                offsetOverrides = settings.stepOffsets,
            )
            plan.steps.forEachIndexed { index, step ->
                if (reminderMomentFor(step, now) != null) scheduleStep(nightOf, index, step, now)
            }
        }
        RuntimePrefs.setArmedThrough(appContext, firstNight.toEpochDay() + NIGHTS_AHEAD - 1)
        Diagnostics.log(
            appContext,
            "Alarms",
            "reseed bedtime=${settings.bedtime} enabledSteps=${enabled.size} " +
                "usageEnabled=${settings.usageNudgesEnabled}",
        )
    }

    /**
     * Extends the rolling window only when it has aged out (about once a day).
     * Alarms survive process death, so a process woken for a single receiver
     * must not rebuild the whole window on every check. One cheap probe guards
     * the marker: a force-stop or a vendor clean-up cancels our alarms while
     * the marker still looks fresh, and without the probe nothing would reseed.
     */
    suspend fun ensureWindow(settings: MoonbellSettings) {
        val now = ZonedDateTime.now()
        val today = now.toLocalDate().toEpochDay()
        if (!windowExpired(RuntimePrefs.armedThrough(appContext), today, NIGHTS_AHEAD) &&
            nextAlarmArmed(settings, now)
        ) {
            return
        }
        rescheduleAll(settings)
    }

    /** Probes the pending intent of the nearest configured alarm, nearest chain first. */
    private fun nextAlarmArmed(settings: MoonbellSettings, now: ZonedDateTime): Boolean {
        val usageActive = settings.usageNudgesEnabled &&
            settings.watchedPackages.isNotEmpty() &&
            UsageMonitor.hasUsageAccess(appContext)
        if (usageActive || settings.warmScreenReminderEnabled) {
            val pending = PendingIntent.getBroadcast(
                appContext,
                USAGE_CHECK_REQUEST_CODE,
                Intent(appContext, UsageCheckReceiver::class.java)
                    .setAction(UsageCheckReceiver.ACTION_USAGE_CHECK),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            )
            return pending != null
        }
        if (settings.dayEyeCareEnabled && UsageMonitor.hasUsageAccess(appContext)) {
            val pending = PendingIntent.getBroadcast(
                appContext,
                DAY_EYE_CARE_REQUEST_CODE,
                Intent(appContext, DayEyeCareReceiver::class.java)
                    .setAction(DayEyeCareReceiver.ACTION_DAY_EYE_CARE),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            )
            return pending != null
        }
        val firstNight = SleepPlanEngine.currentNight(now, settings.bedtime)
        if (settings.morningAnchorEnabled) {
            val pending = PendingIntent.getBroadcast(
                appContext,
                morningRequestCode(firstNight),
                Intent(appContext, ReminderReceiver::class.java)
                    .setAction(ReminderReceiver.ACTION_MORNING),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            )
            return pending != null
        }
        val enabled = WindDownProtocol.enabledKeys(settings.disabledStepKeys)
        val plan = SleepPlanEngine.planFor(
            nightOf = firstNight,
            bedtime = settings.bedtime,
            zone = now.zone,
            specs = WindDownProtocol.steps,
            enabledKeys = enabled,
            offsetOverrides = settings.stepOffsets,
        )
        for (index in plan.steps.indices) {
            val step = plan.steps[index]
            if (reminderMomentFor(step, now) == null) {
                continue
            }
            val pending = PendingIntent.getBroadcast(
                appContext,
                stepRequestCode(firstNight, index),
                Intent(appContext, ReminderReceiver::class.java)
                    .setAction(ReminderReceiver.ACTION_STEP),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            )
            return pending != null
        }
        // Every feature is off: nothing is armed by design, nothing to probe.
        return true
    }

    private fun scheduleStep(nightOf: LocalDate, stepIndex: Int, step: PlannedStep, now: ZonedDateTime) {
        val reminderAt = reminderMomentFor(step, now) ?: return
        val triggerAt = reminderAt.toInstant().toEpochMilli()
        val intent = Intent(appContext, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_STEP
            putExtra(ReminderReceiver.EXTRA_STEP_KEY, step.spec.key)
            putExtra(ReminderReceiver.EXTRA_NIGHT_EPOCH_DAY, nightOf.toEpochDay())
            putExtra(ReminderReceiver.EXTRA_TRIGGER_AT_MS, triggerAt)
        }
        val pi = PendingIntent.getBroadcast(
            appContext,
            stepRequestCode(nightOf, stepIndex),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (step.spec.offsetMinutes == 0) {
            setAlarmClock(triggerAt, pi)
        } else {
            setExact(triggerAt, pi)
        }
    }

    /** Cancels the pending reminder for one step, leaving later steps armed. */
    fun cancelStep(nightOf: LocalDate, stepKey: String, settings: MoonbellSettings) {
        val plan = SleepPlanEngine.planFor(
            nightOf = nightOf,
            bedtime = settings.bedtime,
            zone = ZoneId.systemDefault(),
            specs = WindDownProtocol.steps,
            enabledKeys = WindDownProtocol.enabledKeys(settings.disabledStepKeys),
            offsetOverrides = settings.stepOffsets,
        )
        val stepIndex = plan.steps.indexOfFirst { it.spec.key == stepKey }
        if (stepIndex < 0) return

        val intent = Intent(appContext, ReminderReceiver::class.java)
            .setAction(ReminderReceiver.ACTION_STEP)
            .putExtra(ReminderReceiver.EXTRA_STEP_KEY, stepKey)
            .putExtra(ReminderReceiver.EXTRA_NIGHT_EPOCH_DAY, nightOf.toEpochDay())
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            stepRequestCode(nightOf, stepIndex),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    /**
     * The behavioral loop: one alarm at a time, chained by [UsageCheckReceiver]
     * every N minutes inside the evening window. No foreground service needed.
     */
    fun scheduleNextUsageCheck(settings: MoonbellSettings, now: ZonedDateTime = ZonedDateTime.now()) {
        cancelUsageCheck()
        // Usage nudges need the master switch, a watch list and usage access;
        // the v2.11 warm-screen reminder has its own switch and needs none of
        // them, so the evening chain also arms for it alone.
        val usageActive = settings.usageNudgesEnabled &&
            settings.watchedPackages.isNotEmpty() &&
            UsageMonitor.hasUsageAccess(appContext)
        if (!usageActive && !settings.warmScreenReminderEnabled) return
        val next = UsageSchedule.nextCheck(
            now = now,
            bedtime = settings.bedtime,
            usageStart = settings.usageStart,
            intervalMinutes = settings.usageIntervalMinutes,
        ) ?: return
        val intent = Intent(appContext, UsageCheckReceiver::class.java)
            .setAction(UsageCheckReceiver.ACTION_USAGE_CHECK)
        val pending = PendingIntent.getBroadcast(
            appContext,
            USAGE_CHECK_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        setExact(next.toInstant().toEpochMilli(), pending)
        Diagnostics.log(appContext, "Usage", "next check at $next")
    }

    /**
     * The daytime 20-20-20 chain: one exact alarm every
     * [DayEyeCareRule.CHECK_INTERVAL_MINUTES] minutes inside the day window,
     * re-armed by [DayEyeCareReceiver] after every check. Off by default; the
     * receiver stays silent inside the evening usage window.
     */
    fun scheduleDayEyeCareCheck(
        settings: MoonbellSettings?,
        now: ZonedDateTime = ZonedDateTime.now(),
    ) {
        cancelDayEyeCareCheck()
        if (settings?.dayEyeCareEnabled != true) return
        if (!UsageMonitor.hasUsageAccess(appContext)) return
        // Once today's cap is spent, every remaining check would decide SKIP:
        // jump straight to tomorrow's start instead of waking all day.
        val cappedToday = settings.dayEyeCareReminderDayEpochDay == now.toLocalDate().toEpochDay() &&
            settings.dayEyeCareRemindersToday >= DayEyeCareRule.DAILY_CAP
        val next = if (cappedToday) DayEyeCareRule.nextDayStart(now) else DayEyeCareRule.nextCheck(now)
        val intent = Intent(appContext, DayEyeCareReceiver::class.java)
            .setAction(DayEyeCareReceiver.ACTION_DAY_EYE_CARE)
        val pending = PendingIntent.getBroadcast(
            appContext,
            DAY_EYE_CARE_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        setExact(next.toInstant().toEpochMilli(), pending)
        Diagnostics.log(appContext, "EyeCare", "next check at $next")
    }

    fun cancelDayEyeCareCheck() {
        val intent = Intent(appContext, DayEyeCareReceiver::class.java)
            .setAction(DayEyeCareReceiver.ACTION_DAY_EYE_CARE)
        alarmManager.cancel(
            PendingIntent.getBroadcast(
                appContext,
                DAY_EYE_CARE_REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            ),
        )
    }

    /**
     * v2.10 promise follow-up: arms the one-shot check that comes back when the
     * 15-minute snooze ends, and moves the regular chain past it so the two
     * cannot land back to back.
     */
    fun schedulePromiseFollowUp(settings: MoonbellSettings, snoozeUntilMs: Long) {
        val at = snoozeUntilMs + PROMISE_GRACE_MS
        val intent = Intent(appContext, UsageCheckReceiver::class.java)
            .setAction(UsageCheckReceiver.ACTION_PROMISE_CHECK)
        val pending = PendingIntent.getBroadcast(
            appContext,
            PROMISE_CHECK_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        setExact(at, pending)
        scheduleNextUsageCheck(
            settings,
            ZonedDateTime.ofInstant(Instant.ofEpochMilli(at), ZoneId.systemDefault()),
        )
        Diagnostics.log(appContext, "Usage", "promise check at $at")
    }

    /**
     * Arms one plain usage check after [delayMinutes], used only when the
     * settings store could not be read: [scheduleNextUsageCheck] needs settings
     * and would otherwise cancel the one-shot chain outright.
     */
    fun scheduleUsageCheckFallback(delayMinutes: Long = 30L) {
        val intent = Intent(appContext, UsageCheckReceiver::class.java)
            .setAction(UsageCheckReceiver.ACTION_USAGE_CHECK)
        val pending = PendingIntent.getBroadcast(
            appContext,
            USAGE_CHECK_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        setExact(System.currentTimeMillis() + delayMinutes * 60_000L, pending)
        Diagnostics.log(appContext, "Usage", "fallback check in $delayMinutes min")
    }

    private fun cancelUsageCheck() {
        val pending = PendingIntent.getBroadcast(
            appContext,
            USAGE_CHECK_REQUEST_CODE,
            Intent(appContext, UsageCheckReceiver::class.java)
                .setAction(UsageCheckReceiver.ACTION_USAGE_CHECK),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        alarmManager.cancel(pending)
        pending.cancel()
    }

    /**
     * A fixed morning wake time anchors the circadian clock. The anchor is a gentle
     * exact notification at wake time, not an alarm-clock alarm.
     */
    /** The capsule must appear even if the dim-lights step is disabled or moved. */
    private fun scheduleCapsuleStarts(settings: MoonbellSettings, now: ZonedDateTime) {
        val firstNight = SleepPlanEngine.currentNight(now, settings.bedtime)
        for (nightOffset in 0 until NIGHTS_AHEAD) {
            val nightOf = firstNight.plusDays(nightOffset.toLong())
            val bedtime = SleepPlanEngine.bedtimeInstant(nightOf, settings.bedtime, now.zone)
            val start = bedtime.minusMinutes(CAPSULE_LEAD_MINUTES)
            if (!start.isAfter(now)) continue
            val intent = Intent(appContext, ReminderReceiver::class.java).apply {
                action = ReminderReceiver.ACTION_CAPSULE_START
                putExtra(ReminderReceiver.EXTRA_NIGHT_EPOCH_DAY, nightOf.toEpochDay())
                putExtra(ReminderReceiver.EXTRA_TRIGGER_AT_MS, start.toInstant().toEpochMilli())
            }
            val pi = PendingIntent.getBroadcast(
                appContext,
                capsuleRequestCode(nightOf),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            setExact(start.toInstant().toEpochMilli(), pi)
        }
    }

    /**
     * Late-night quiet pull-back: two exact alarms per night, at lights-out
     * +90 and +180 minutes. The receiver checks whether a watched app is
     * still in front and whether the checkpoint has already fired tonight.
     */
    private fun scheduleLateNightChecks(settings: MoonbellSettings, now: ZonedDateTime) {
        if (!settings.lateNightPullBackEnabled || !settings.usageNudgesEnabled) return
        val firstNight = SleepPlanEngine.currentNight(now, settings.bedtime)
        for (nightOffset in 0 until NIGHTS_AHEAD) {
            val nightOf = firstNight.plusDays(nightOffset.toLong())
            val bedtime = SleepPlanEngine.bedtimeInstant(nightOf, settings.bedtime, now.zone)
            for (offset in listOf(LateNightPullBack.OFFSET_90_MINUTES, LateNightPullBack.OFFSET_180_MINUTES)) {
                val trigger = bedtime.plusMinutes(offset)
                if (!trigger.isAfter(now)) continue
                val is90 = offset == LateNightPullBack.OFFSET_90_MINUTES
                val intent = Intent(appContext, LateNightPullBackReceiver::class.java).apply {
                    action = if (is90) LateNightPullBackReceiver.ACTION_CHECK_90 else LateNightPullBackReceiver.ACTION_CHECK_180
                    putExtra(LateNightPullBackReceiver.EXTRA_NIGHT_EPOCH_DAY, nightOf.toEpochDay())
                    putExtra(
                        LateNightPullBackReceiver.EXTRA_SCHEDULED_AT_MS,
                        trigger.toInstant().toEpochMilli(),
                    )
                }
                val pi = PendingIntent.getBroadcast(
                    appContext,
                    lateNightRequestCode(nightOf, is90),
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                setExact(trigger.toInstant().toEpochMilli(), pi)
            }
        }
    }

    private fun scheduleMorningAnchors(settings: MoonbellSettings, now: ZonedDateTime) {
        if (!settings.morningAnchorEnabled) return
        val firstNight = SleepPlanEngine.currentNight(now, settings.bedtime)
        var scheduled = 0
        for (nightOffset in 0 until NIGHTS_AHEAD) {
            val nightOf = firstNight.plusDays(nightOffset.toLong())
            val wake = SleepPlanEngine.bedtimeInstant(nightOf, settings.wakeTime, now.zone)
            if (!wake.isAfter(now)) continue
            val intent = Intent(appContext, ReminderReceiver::class.java).apply {
                action = ReminderReceiver.ACTION_MORNING
                putExtra(ReminderReceiver.EXTRA_NIGHT_EPOCH_DAY, nightOf.toEpochDay())
                putExtra(ReminderReceiver.EXTRA_TRIGGER_AT_MS, wake.toInstant().toEpochMilli())
            }
            val pi = PendingIntent.getBroadcast(
                appContext,
                morningRequestCode(nightOf),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            setExact(wake.toInstant().toEpochMilli(), pi)
            scheduled++
        }
        Diagnostics.log(
            appContext,
            "Alarms",
            "morning anchors scheduled=$scheduled wake=${settings.wakeTime}",
        )
    }

    /**
     * One quiet daily nudge that a pocket of genuinely uncommitted time
     * exists. Scheduled for the next seven days at the user's chosen time;
     * the receiver drops stale deliveries after a reboot.
     */
    private fun scheduleWhiteSpace(settings: MoonbellSettings, now: ZonedDateTime) {
        if (!settings.whiteSpaceEnabled) return
        var scheduled = 0
        for (dayOffset in 0 until NIGHTS_AHEAD) {
            val trigger = WhiteSpace.nextTrigger(now.plusDays(dayOffset.toLong()), settings.whiteSpaceTime)
            if (!trigger.isAfter(now)) continue
            val intent = Intent(appContext, ReminderReceiver::class.java).apply {
                action = ReminderReceiver.ACTION_WHITE_SPACE
                putExtra(ReminderReceiver.EXTRA_TRIGGER_AT_MS, trigger.toInstant().toEpochMilli())
            }
            val pi = PendingIntent.getBroadcast(
                appContext,
                whiteSpaceRequestCode(trigger.toLocalDate()),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            setExact(trigger.toInstant().toEpochMilli(), pi)
            scheduled++
        }
        Diagnostics.log(
            appContext,
            "Alarms",
            "white space scheduled=$scheduled time=${settings.whiteSpaceTime}",
        )
    }

    fun scheduleEscalation(nightOf: LocalDate, index: Int, triggerAtMillis: Long) {
        val intent = Intent(appContext, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_ESCALATION
            putExtra(ReminderReceiver.EXTRA_NIGHT_EPOCH_DAY, nightOf.toEpochDay())
            putExtra(ReminderReceiver.EXTRA_ESCALATION_INDEX, index)
        }
        val pi = PendingIntent.getBroadcast(
            appContext,
            escalationRequestCode(nightOf, index),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        setAlarmClock(triggerAtMillis, pi)
    }

    /**
     * One bounded 15-minute follow-up and one delivery night for the saved
     * note. Bookmarks live outside the settings signature, so this is their
     * one recovery path after reboot, force-stop or a settings change.
     */
    private fun scheduleBoundedExits(settings: MoonbellSettings, now: ZonedDateTime) {
        val firstNight = SleepPlanEngine.currentNight(now, settings.bedtime)
        for (nightOffset in 0 until NIGHTS_AHEAD) {
            val nightOf = firstNight.plusDays(nightOffset.toLong())
            val lightsOut = SleepPlanEngine.bedtimeInstant(nightOf, settings.bedtime, now.zone)
            val fifteenAt = lightsOut
                .minusMinutes(TONIGHT_RING_WINDOW_MINUTES)
                .plusMinutes(15)
            val usedTonight = settings.borrowFifteenUsedNightEpochDay == nightOf.toEpochDay()
            val armedTrigger = settings.borrowFifteenTriggerAtEpochMs.takeIf { it > 0L }
                ?.let { Instant.ofEpochMilli(it).atZone(now.zone) }
            if (usedTonight && armedTrigger != null && armedTrigger.isAfter(now)) {
                scheduleFifteenMoreCheck(nightOf, armedTrigger)
            } else if (!fifteenAt.isAfter(now)) {
                cancelFifteenMoreCheck(nightOf)
            } else if (settings.borrowFifteenUsedNightEpochDay == nightOf.toEpochDay()) {
                scheduleFifteenMoreCheck(nightOf, fifteenAt)
            }
            if (settings.tomorrowNote.isNullOrBlank() ||
                settings.tomorrowNoteDeliveryNightEpochDay != nightOf.toEpochDay()
            ) {
                cancelTomorrowNote(nightOf)
            } else {
                scheduleTomorrowNote(
                    nightOf,
                    lightsOut.minusMinutes(TONIGHT_RING_WINDOW_MINUTES),
                )
            }
        }
    }

    fun cancelEscalations(nightOf: LocalDate) {
        for (index in Escalation.offsetsMinutes.indices) {
            val pi = PendingIntent.getBroadcast(
                appContext,
                escalationRequestCode(nightOf, index),
                Intent(appContext, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_ESCALATION),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            ) ?: continue
            alarmManager.cancel(pi)
            pi.cancel()
        }
    }

    fun scheduleFifteenMoreCheck(nightOf: LocalDate, triggerAt: ZonedDateTime) {
        val intent = Intent(appContext, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_FIFTEEN_MORE_CHECK
            putExtra(ReminderReceiver.EXTRA_NIGHT_EPOCH_DAY, nightOf.toEpochDay())
            putExtra(
                ReminderReceiver.EXTRA_SCHEDULED_AT_MS,
                triggerAt.toInstant().toEpochMilli(),
            )
        }
        val pending = PendingIntent.getBroadcast(
            appContext,
            fifteenMoreRequestCode(nightOf),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        setExact(triggerAt.toInstant().toEpochMilli(), pending)
    }

    fun cancelFifteenMoreCheck(nightOf: LocalDate) {
        val pending = PendingIntent.getBroadcast(
            appContext,
            fifteenMoreRequestCode(nightOf),
            Intent(appContext, ReminderReceiver::class.java)
                .setAction(ReminderReceiver.ACTION_FIFTEEN_MORE_CHECK),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        alarmManager.cancel(pending)
        pending.cancel()
    }

    fun scheduleTomorrowNote(nightOf: LocalDate, triggerAt: ZonedDateTime) {
        val intent = Intent(appContext, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_TOMORROW_NOTE
            putExtra(ReminderReceiver.EXTRA_NIGHT_EPOCH_DAY, nightOf.toEpochDay())
            putExtra(
                ReminderReceiver.EXTRA_SCHEDULED_AT_MS,
                triggerAt.toInstant().toEpochMilli(),
            )
        }
        val pending = PendingIntent.getBroadcast(
            appContext,
            tomorrowNoteRequestCode(nightOf),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        setExact(triggerAt.toInstant().toEpochMilli(), pending)
    }

    fun cancelTomorrowNote(nightOf: LocalDate) {
        val pending = PendingIntent.getBroadcast(
            appContext,
            tomorrowNoteRequestCode(nightOf),
            Intent(appContext, ReminderReceiver::class.java)
                .setAction(ReminderReceiver.ACTION_TOMORROW_NOTE),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        alarmManager.cancel(pending)
        pending.cancel()
    }

    fun rescheduleTomorrowNoteCheck(
        settings: MoonbellSettings,
        now: ZonedDateTime = ZonedDateTime.now(),
    ) {
        cancelTomorrowNote(LocalDate.ofEpochDay(settings.tomorrowNoteDeliveryNightEpochDay))
        if (settings.tomorrowNote.isNullOrBlank()) return
        val deliveryNight = LocalDate.ofEpochDay(settings.tomorrowNoteDeliveryNightEpochDay)
        val triggerAt = SleepPlanEngine
            .bedtimeInstant(deliveryNight, settings.bedtime, now.zone)
            .minusMinutes(TONIGHT_RING_WINDOW_MINUTES)
        if (!triggerAt.isAfter(now)) return
        scheduleTomorrowNote(deliveryNight, triggerAt)
    }

    private fun setAlarmClock(triggerAtMillis: Long, pi: PendingIntent) {
        try {
            alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent()), pi)
        } catch (_: SecurityException) {
            setExact(triggerAtMillis, pi)
        }
    }

    private fun setExact(triggerAtMillis: Long, pi: PendingIntent) {
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        if (canExact) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        }
    }

    private fun showIntent(): PendingIntent = PendingIntent.getActivity(
        appContext,
        1000,
        Intent(appContext, MainActivity::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** Cancels every alarm a previous schedule could have set anywhere near now. */
    private fun cancelWindow(now: ZonedDateTime) {
        val today = now.toLocalDate()
        for (dayOffset in -2L..(NIGHTS_AHEAD + 1).toLong()) {
            val nightOf = today.plusDays(dayOffset)
            for (stepIndex in 0 until MAX_STEPS) {
                val pi = PendingIntent.getBroadcast(
                    appContext,
                    stepRequestCode(nightOf, stepIndex),
                    Intent(appContext, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_STEP),
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
                ) ?: continue
                alarmManager.cancel(pi)
                pi.cancel()
            }
            cancelEscalations(nightOf)
            val whiteSpace = PendingIntent.getBroadcast(
                appContext,
                whiteSpaceRequestCode(nightOf),
                Intent(appContext, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_WHITE_SPACE),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            )
            if (whiteSpace != null) {
                alarmManager.cancel(whiteSpace)
                whiteSpace.cancel()
            }
            val morning = PendingIntent.getBroadcast(
                appContext,
                morningRequestCode(nightOf),
                Intent(appContext, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_MORNING),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            ) ?: continue
            alarmManager.cancel(morning)
            morning.cancel()
            val capsule = PendingIntent.getBroadcast(
                appContext,
                capsuleRequestCode(nightOf),
                Intent(appContext, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_CAPSULE_START),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            ) ?: continue
            alarmManager.cancel(capsule)
            capsule.cancel()
            cancelFifteenMoreCheck(nightOf)
            cancelTomorrowNote(nightOf)
        }
    }

    private fun capsuleRequestCode(nightOf: LocalDate): Int =
        3_100_000 + (nightOf.toEpochDay() % 10_000).toInt()

    private fun lateNightRequestCode(nightOf: LocalDate, is90: Boolean): Int =
        3_300_000 + (nightOf.toEpochDay() % 10_000).toInt() * 2 + (if (is90) 0 else 1)

    private fun whiteSpaceRequestCode(day: LocalDate): Int =
        3_400_000 + (day.toEpochDay() % 10_000).toInt()

    private fun morningRequestCode(nightOf: LocalDate): Int =
        3_000_000 + (nightOf.toEpochDay() % 10_000).toInt()

    private fun fifteenMoreRequestCode(nightOf: LocalDate): Int =
        3_600_000 + (nightOf.toEpochDay() % 10_000).toInt()

    private fun tomorrowNoteRequestCode(nightOf: LocalDate): Int =
        3_700_000 + (nightOf.toEpochDay() % 10_000).toInt()

    private fun stepRequestCode(nightOf: LocalDate, stepIndex: Int): Int =
        (nightOf.toEpochDay() % 10_000).toInt() * 100 + stepIndex

    private fun escalationRequestCode(nightOf: LocalDate, index: Int): Int =
        1_000_000 + (nightOf.toEpochDay() % 10_000).toInt() * 10 + index

    companion object {
        const val NIGHTS_AHEAD = 7
        const val MAX_STEPS = 24
        const val USAGE_CHECK_REQUEST_CODE = 2_000_001
        const val PROMISE_CHECK_REQUEST_CODE = 2_000_002
        const val DAY_EYE_CARE_REQUEST_CODE = 2_000_010
        const val PROMISE_GRACE_MS = 5_000L
        const val CAPSULE_LEAD_MINUTES = TONIGHT_RING_WINDOW_MINUTES
    }
}

/**
 * True when the armed window no longer covers [nightsAhead] nights counted
 * from today, i.e. the next process wake should reseed instead of top up.
 */
internal fun windowExpired(
    armedThroughEpochDay: Long,
    todayEpochDay: Long,
    nightsAhead: Int = 7,
): Boolean = armedThroughEpochDay < todayEpochDay + nightsAhead - 1
