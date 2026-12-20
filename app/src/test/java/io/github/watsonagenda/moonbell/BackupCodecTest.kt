package io.github.watsonagenda.moonbell

import io.github.watsonagenda.moonbell.data.BackupCodec
import io.github.watsonagenda.moonbell.data.BackupFormatException
import io.github.watsonagenda.moonbell.data.MoonbellSettings
import io.github.watsonagenda.moonbell.data.ThemeChoice
import io.github.watsonagenda.moonbell.data.UsageEvent
import io.github.watsonagenda.moonbell.domain.ExperimentArchive
import io.github.watsonagenda.moonbell.domain.NightLogEntry
import io.github.watsonagenda.moonbell.domain.RitualExperiment
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

class BackupCodecTest {

    @Test
    fun `round trips representative local data`() {
        val settings = MoonbellSettings(
            bedtime = LocalTime.of(22, 15),
            wakeTime = LocalTime.of(6, 45),
            morningAnchorEnabled = false,
            windDownAudioEnabled = true,
            disabledStepKeys = setOf("phone_away"),
            stepOffsets = mapOf("phone_away" to -45),
            strictMode = false,
            theme = ThemeChoice.DAWN,
            onboardingDone = true,
            ackedNightEpochDay = 20000L,
            lastAckNightEpochDay = 20000L,
            streak = 3,
            cumulativeNights = 14,
            usageNudgesEnabled = true,
            usageStart = LocalTime.of(19, 30),
            usageIntervalMinutes = 25,
            watchedPackages = setOf("com.example.app"),
            usageSnoozeUntilEpochMs = 1764,
            usagePullBackEnabled = false,
            pullBackShownNightEpochDay = 20000L,
            pullBackSnoozePackage = "com.example.app",
            lateNightPullBackEnabled = true,
            lateNight90DoneNight = 20001L,
            lateNight180DoneNight = 20002L,
            warmScreenReminderEnabled = false,
            warmScreenShownNightEpochDay = 20003L,
            lastUsageReply = "kept",
            lastUsageReplyAtEpochMs = 1764,
            nightlyBorrowMinutes = 20,
            weeklyBorrowMinutes = 90,
            ledgerNightEpochDay = 20004L,
            borrowedTonightMinutes = 10,
            ledgerWeekStartEpochDay = 20005L,
            borrowedThisWeekMinutes = 40,
            hardFrictionEnabled = true,
            usageEvents = listOf(UsageEvent(1764, "Example", "borrow")),
            doneStepKeysTonight = setOf("phone_away"),
            stepDoneNightEpochDay = 20004L,
            borrowFifteenUsedNightEpochDay = 20004L,
            borrowFifteenTriggerAtEpochMs = 1765L,
            tomorrowNote = "Finish the note",
            tomorrowNoteDeliveryNightEpochDay = 20004L,
            nightLog = listOf(NightLogEntry(20000L, 1764, 1765, 3)),
            experiment = RitualExperiment(
                stepKey = "phone_away",
                deltaMinutes = -45,
                startEpochDay = 20000L,
                endEpochDay = 20006L,
                previousOffsetMinutes = -30,
                startedAtEpochMs = 1764,
            ),
            experimentHistory = listOf(
                ExperimentArchive(
                    stepKey = "dim_lights",
                    deltaMinutes = -15,
                    startEpochDay = 20007L,
                    endEpochDay = 20013L,
                    baselineNights = 6,
                    experimentNights = 7,
                    baselineAverageDelay = 28.0,
                    experimentAverageDelay = 27.0,
                    endedAtEpochMs = 1764,
                    applied = true,
                ),
            ),
            dayEyeCareEnabled = true,
            dayEyeCareSessionStartEpochMs = 1764,
            dayEyeCareLastCheckEpochMs = 1765,
            dayEyeCareLastReminderEpochMs = 1766,
            dayEyeCareReminderDayEpochDay = 20014L,
            dayEyeCareRemindersToday = 2,
            whiteSpaceEnabled = true,
            whiteSpaceTime = LocalTime.of(14, 0),
        )

        val payload = BackupCodec.encode(settings, 1764, "2.12.0")
        val snapshot = BackupCodec.decode(payload)

        assertEquals(1764L, snapshot.exportedAtMs)
        assertEquals("2.12.0", snapshot.appVersion)
        assertEquals(settings, snapshot.settings)
    }

    @Test
    fun `rejects malformed payloads`() {
        try {
            BackupCodec.decode("{not-json")
            fail("Malformed JSON should not decode")
        } catch (_: BackupFormatException) {
        }
    }

    @Test
    fun `rejects unknown schema versions before mutation`() {
        val payload = BackupCodec.encode(MoonbellSettings(), 1764, "2.12.0")
            .replace("\"schemaVersion\":1", "\"schemaVersion\":2")

        try {
            BackupCodec.decode(payload)
            fail("Unknown schema should not decode")
        } catch (_: BackupFormatException) {
        }
    }
}
