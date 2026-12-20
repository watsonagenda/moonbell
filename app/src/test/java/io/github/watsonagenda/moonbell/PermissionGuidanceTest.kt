package io.github.watsonagenda.moonbell

import io.github.watsonagenda.moonbell.domain.DeferredPermissionPrompt
import io.github.watsonagenda.moonbell.domain.DeferredPermissionPromptContext
import io.github.watsonagenda.moonbell.domain.ReminderPermission
import io.github.watsonagenda.moonbell.domain.ReminderReadiness
import io.github.watsonagenda.moonbell.domain.UsageAccessToggleDecision
import io.github.watsonagenda.moonbell.domain.decideUsageAccessToggle
import io.github.watsonagenda.moonbell.domain.effectiveUsageEnabled
import io.github.watsonagenda.moonbell.domain.firstExpectedReminderNight
import io.github.watsonagenda.moonbell.domain.nextDeferredPermissionPrompt
import io.github.watsonagenda.moonbell.domain.shouldResolvePendingUsageAccess
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionGuidanceTest {

    private val zone = ZoneId.of("Asia/Shanghai")

    @Test
    fun `readiness reports every missing required permission`() {
        val ready = ReminderReadiness(true, true)
        val noNotifications = ReminderReadiness(false, true)
        val noExact = ReminderReadiness(true, false)
        val neither = ReminderReadiness(false, false)

        assertTrue(ready.isReady)
        assertNull(ready.primaryMissing)
        assertEquals(listOf(ReminderPermission.NOTIFICATIONS), noNotifications.missing)
        assertEquals(ReminderPermission.NOTIFICATIONS, noNotifications.primaryMissing)
        assertEquals(listOf(ReminderPermission.EXACT_REMINDERS), noExact.missing)
        assertEquals(ReminderPermission.EXACT_REMINDERS, noExact.primaryMissing)
        assertEquals(
            listOf(ReminderPermission.NOTIFICATIONS, ReminderPermission.EXACT_REMINDERS),
            neither.missing,
        )
        assertEquals(ReminderPermission.NOTIFICATIONS, neither.primaryMissing)
        assertFalse(neither.isReady)
    }

    @Test
    fun `usage switch requests access only when the user turns it on`() {
        assertEquals(
            UsageAccessToggleDecision.DISABLE,
            decideUsageAccessToggle(wantsEnabled = false, accessGranted = false),
        )
        assertEquals(
            UsageAccessToggleDecision.REQUEST_ACCESS,
            decideUsageAccessToggle(wantsEnabled = true, accessGranted = false),
        )
        assertEquals(
            UsageAccessToggleDecision.ENABLE,
            decideUsageAccessToggle(wantsEnabled = true, accessGranted = true),
        )
        assertFalse(effectiveUsageEnabled(storedEnabled = true, accessGranted = false))
        assertTrue(effectiveUsageEnabled(storedEnabled = true, accessGranted = true))
    }

    @Test
    fun `pending usage access resolves only on the return trip`() {
        assertFalse(shouldResolvePendingUsageAccess(null, accessGranted = true, returning = true))
        assertFalse(
            shouldResolvePendingUsageAccess(
                "usage",
                accessGranted = false,
                returning = true,
            ),
        )
        assertFalse(
            shouldResolvePendingUsageAccess(
                "usage",
                accessGranted = true,
                returning = false,
            ),
        )
        assertTrue(
            shouldResolvePendingUsageAccess(
                "usage",
                accessGranted = true,
                returning = true,
            ),
        )
    }

    @Test
    fun `first expected night is the next bedtime after onboarding`() {
        val completed = ZonedDateTime.of(2026, 12, 18, 18, 0, 0, 0, zone)

        val first = firstExpectedReminderNight(
            completed.toInstant().toEpochMilli(),
            zone,
            LocalTime.of(21, 30),
        )

        assertEquals(LocalDate.of(2026, 12, 18), first?.nightOf)
        assertEquals(
            ZonedDateTime.of(2026, 12, 18, 21, 30, 0, 0, zone),
            first?.bedtime,
        )
    }

    @Test
    fun `first expected night rolls forward when bedtime already passed`() {
        val completed = ZonedDateTime.of(2026, 12, 18, 22, 0, 0, 0, zone)

        val first = firstExpectedReminderNight(
            completed.toInstant().toEpochMilli(),
            zone,
            LocalTime.of(21, 30),
        )

        assertEquals(LocalDate.of(2026, 12, 19), first?.nightOf)
        assertEquals(
            ZonedDateTime.of(2026, 12, 19, 21, 30, 0, 0, zone),
            first?.bedtime,
        )
    }

    @Test
    fun `after midnight bedtime belongs to the following calendar day`() {
        val completed = ZonedDateTime.of(2026, 12, 18, 23, 0, 0, 0, zone)

        val first = firstExpectedReminderNight(
            completed.toInstant().toEpochMilli(),
            zone,
            LocalTime.of(0, 30),
        )

        assertEquals(LocalDate.of(2026, 12, 18), first?.nightOf)
        assertEquals(
            ZonedDateTime.of(2026, 12, 19, 0, 30, 0, 0, zone),
            first?.bedtime,
        )
    }

    @Test
    fun `battery prompt waits for the full delivery grace window`() {
        val completed = ZonedDateTime.of(2026, 12, 18, 18, 0, 0, 0, zone)
        val firstBedtime = ZonedDateTime.of(2026, 12, 18, 21, 30, 0, 0, zone)
        val base = context(
            completed = completed,
            now = firstBedtime.plusMinutes(60),
        )

        assertNull(nextDeferredPermissionPrompt(base))
        assertEquals(
            DeferredPermissionPrompt.BATTERY_OPTIMIZATION,
            nextDeferredPermissionPrompt(base.copy(now = firstBedtime.plusMinutes(61))),
        )
    }

    @Test
    fun `battery prompt does not wait until the next day`() {
        val completed = ZonedDateTime.of(2026, 12, 18, 18, 0, 0, 0, zone)
        val firstBedtime = ZonedDateTime.of(2026, 12, 18, 21, 30, 0, 0, zone)
        val base = context(
            completed = completed,
            now = firstBedtime.plusMinutes(61),
        )

        assertEquals(
            DeferredPermissionPrompt.BATTERY_OPTIMIZATION,
            nextDeferredPermissionPrompt(base),
        )
        assertNull(
            nextDeferredPermissionPrompt(
                base.copy(now = firstBedtime.plusHours(6)),
            ),
        )
    }

    @Test
    fun `battery prompt requires both reminder permissions and no handled night`() {
        val completed = ZonedDateTime.of(2026, 12, 18, 18, 0, 0, 0, zone)
        val now = ZonedDateTime.of(2026, 12, 18, 23, 0, 0, 0, zone)
        val base = context(completed, now)
        val firstNight = LocalDate.of(2026, 12, 18).toEpochDay()

        assertNull(nextDeferredPermissionPrompt(base.copy(notificationsGranted = false)))
        assertNull(nextDeferredPermissionPrompt(base.copy(exactRemindersGranted = false)))
        assertNull(nextDeferredPermissionPrompt(base.copy(handledNightEpochDays = setOf(firstNight))))
        assertNull(nextDeferredPermissionPrompt(base.copy(lightsOutDisabled = true)))
        assertNull(nextDeferredPermissionPrompt(base.copy(batteryOptimizationIgnored = true)))
        assertNull(nextDeferredPermissionPrompt(base.copy(batteryPromptShown = true)))
    }

    @Test
    fun `full screen prompt follows the first lights out after onboarding`() {
        val completed = ZonedDateTime.of(2026, 12, 18, 18, 0, 0, 0, zone)
        val now = ZonedDateTime.of(2026, 12, 18, 22, 0, 0, 0, zone)
        val base = context(completed, now).copy(
            exactRemindersGranted = true,
            batteryOptimizationIgnored = true,
            lightsOutFiredAtMs = listOf(completed.plusMinutes(210).toInstant().toEpochMilli()),
        )

        assertEquals(
            DeferredPermissionPrompt.FULL_SCREEN,
            nextDeferredPermissionPrompt(base),
        )
        assertNull(nextDeferredPermissionPrompt(base.copy(apiLevel = 33)))
        assertNull(nextDeferredPermissionPrompt(base.copy(strictMode = false)))
        assertNull(nextDeferredPermissionPrompt(base.copy(fullScreenGranted = true)))
        assertNull(nextDeferredPermissionPrompt(base.copy(fullScreenPromptShown = true)))
        assertNull(nextDeferredPermissionPrompt(base.copy(notificationsGranted = false)))
        assertNull(
            nextDeferredPermissionPrompt(
                base.copy(
                    lightsOutFiredAtMs = listOf(
                        completed.minusMinutes(1).toInstant().toEpochMilli(),
                    ),
                ),
            ),
        )
    }

    private fun context(
        completed: ZonedDateTime,
        now: ZonedDateTime,
    ): DeferredPermissionPromptContext = DeferredPermissionPromptContext(
        onboardingCompletedAtMs = completed.toInstant().toEpochMilli(),
        now = now,
        bedtime = LocalTime.of(21, 30),
        apiLevel = 35,
        strictMode = true,
        notificationsGranted = true,
        exactRemindersGranted = true,
        fullScreenGranted = false,
        batteryOptimizationIgnored = false,
        fullScreenPromptShown = false,
        batteryPromptShown = false,
        lightsOutDisabled = false,
        lightsOutFiredAtMs = emptyList(),
        handledNightEpochDays = emptySet(),
    )
}
