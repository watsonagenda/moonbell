package io.github.watsonagenda.moonbell.domain

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

enum class ReminderPermission {
    NOTIFICATIONS,
    EXACT_REMINDERS,
}

data class ReminderReadiness(
    val notificationsGranted: Boolean,
    val exactRemindersGranted: Boolean,
) {
    val missing: List<ReminderPermission>
        get() = buildList {
            if (!notificationsGranted) add(ReminderPermission.NOTIFICATIONS)
            if (!exactRemindersGranted) add(ReminderPermission.EXACT_REMINDERS)
        }

    val primaryMissing: ReminderPermission?
        get() = missing.firstOrNull()

    val isReady: Boolean
        get() = missing.isEmpty()
}

enum class UsageAccessToggleDecision {
    ENABLE,
    REQUEST_ACCESS,
    DISABLE,
}

fun decideUsageAccessToggle(
    wantsEnabled: Boolean,
    accessGranted: Boolean,
): UsageAccessToggleDecision = when {
    !wantsEnabled -> UsageAccessToggleDecision.DISABLE
    accessGranted -> UsageAccessToggleDecision.ENABLE
    else -> UsageAccessToggleDecision.REQUEST_ACCESS
}

fun effectiveUsageEnabled(storedEnabled: Boolean, accessGranted: Boolean): Boolean =
    storedEnabled && accessGranted

/**
 * A pending usage-access request may complete only on the immediate return
 * trip. A later, unrelated grant from a permission page must not silently turn
 * the requesting feature on.
 */
fun shouldResolvePendingUsageAccess(
    pendingTarget: String?,
    accessGranted: Boolean,
    returning: Boolean,
): Boolean = pendingTarget != null && accessGranted && returning

data class ExpectedReminderNight(
    val nightOf: LocalDate,
    val bedtime: ZonedDateTime,
)

fun firstExpectedReminderNight(
    onboardingCompletedAtMs: Long,
    zone: ZoneId,
    bedtime: LocalTime,
): ExpectedReminderNight? {
    if (onboardingCompletedAtMs <= 0L) return null
    val completedAt = Instant.ofEpochMilli(onboardingCompletedAtMs).atZone(zone)
    var nightOf = SleepPlanEngine.currentNight(completedAt, bedtime)
    var bedtimeAt = SleepPlanEngine.bedtimeInstant(nightOf, bedtime, zone)
    if (!bedtimeAt.isAfter(completedAt)) {
        nightOf = nightOf.plusDays(1)
        bedtimeAt = SleepPlanEngine.bedtimeInstant(nightOf, bedtime, zone)
    }
    return ExpectedReminderNight(nightOf, bedtimeAt)
}

const val REMINDER_DELIVERY_GRACE_MINUTES: Long = 60L

/**
 * The battery prompt is only for the night that just failed. Tomorrow morning
 * is too late to say "tonight" honestly, and an afternoon check must not
 * interrupt the next day.
 */
const val BATTERY_PROMPT_MAX_HOURS_AFTER_BEDTIME: Long = 6L

enum class DeferredPermissionPrompt {
    FULL_SCREEN,
    BATTERY_OPTIMIZATION,
}

data class DeferredPermissionPromptContext(
    val onboardingCompletedAtMs: Long,
    val now: ZonedDateTime,
    val bedtime: LocalTime,
    val apiLevel: Int,
    val strictMode: Boolean,
    val notificationsGranted: Boolean,
    val exactRemindersGranted: Boolean,
    val fullScreenGranted: Boolean,
    val batteryOptimizationIgnored: Boolean,
    val fullScreenPromptShown: Boolean,
    val batteryPromptShown: Boolean,
    val lightsOutDisabled: Boolean,
    val lightsOutFiredAtMs: List<Long>,
    val handledNightEpochDays: Set<Long>,
)

/**
 * Chooses at most one contextual permission prompt. Reliability comes first:
 * battery guidance is only eligible when the two required permissions are
 * already present and the first expected lights-out has no delivery or
 * acknowledgement record after the receiver's full late-delivery window.
 */
fun nextDeferredPermissionPrompt(
    context: DeferredPermissionPromptContext,
): DeferredPermissionPrompt? {
    val firstNight = firstExpectedReminderNight(
        onboardingCompletedAtMs = context.onboardingCompletedAtMs,
        zone = context.now.zone,
        bedtime = context.bedtime,
    ) ?: return null

    val batteryDue = context.notificationsGranted &&
        context.exactRemindersGranted &&
        !context.batteryOptimizationIgnored &&
        !context.batteryPromptShown &&
        !context.lightsOutDisabled &&
        context.now.isAfter(
            firstNight.bedtime.plusMinutes(REMINDER_DELIVERY_GRACE_MINUTES),
        ) &&
        context.now.isBefore(
            firstNight.bedtime.plusHours(BATTERY_PROMPT_MAX_HOURS_AFTER_BEDTIME),
        ) &&
        firstNight.nightOf.toEpochDay() !in context.handledNightEpochDays
    if (batteryDue) return DeferredPermissionPrompt.BATTERY_OPTIMIZATION

    val nowMs = context.now.toInstant().toEpochMilli()
    val fullScreenDue = context.apiLevel >= 34 &&
        context.strictMode &&
        context.notificationsGranted &&
        !context.fullScreenGranted &&
        !context.fullScreenPromptShown &&
        context.lightsOutFiredAtMs.any {
            it >= context.onboardingCompletedAtMs && it <= nowMs
        }
    return if (fullScreenDue) DeferredPermissionPrompt.FULL_SCREEN else null
}
