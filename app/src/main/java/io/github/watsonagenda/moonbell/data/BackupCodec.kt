package io.github.watsonagenda.moonbell.data

import io.github.watsonagenda.moonbell.domain.ExperimentArchive
import io.github.watsonagenda.moonbell.domain.NightLogEntry
import io.github.watsonagenda.moonbell.domain.RitualExperiment
import java.time.LocalTime
import org.json.JSONArray
import org.json.JSONObject

class BackupFormatException(message: String) : Exception(message)

data class BackupSnapshot(
    val exportedAtMs: Long,
    val appVersion: String,
    val settings: MoonbellSettings,
)

/**
 * Pure versioned codec for user-initiated local backups. It never touches the
 * network and never stores credentials: the payload is a plain data snapshot.
 */
object BackupCodec {
    const val SCHEMA_VERSION = 1

    fun encode(settings: MoonbellSettings, exportedAtMs: Long, appVersion: String): String {
        val data = JSONObject()
            .put("bedtimeMinutes", settings.bedtime.toSecondOfDay() / 60)
            .put("wakeMinutes", settings.wakeTime.toSecondOfDay() / 60)
            .put("morningAnchorEnabled", settings.morningAnchorEnabled)
            .put("windDownAudioEnabled", settings.windDownAudioEnabled)
            .put("disabledStepKeys", JSONArray(settings.disabledStepKeys.sorted()))
            .put("stepOffsets", JSONObject().apply {
                settings.stepOffsets.forEach { (key, offset) -> put(key, offset) }
            })
            .put("strictMode", settings.strictMode)
            .put("theme", if (settings.theme == ThemeChoice.DAWN) "dawn" else "night")
            .put("onboardingDone", settings.onboardingDone)
            .put("ackedNightEpochDay", settings.ackedNightEpochDay ?: JSONObject.NULL)
            .put("lastAckNightEpochDay", settings.lastAckNightEpochDay ?: JSONObject.NULL)
            .put("streak", settings.streak)
            .put("cumulativeNights", settings.cumulativeNights)
            .put("usageNudgesEnabled", settings.usageNudgesEnabled)
            .put("usageStartMinutes", settings.usageStart.toSecondOfDay() / 60)
            .put("usageIntervalMinutes", settings.usageIntervalMinutes)
            .put("watchedPackages", JSONArray(settings.watchedPackages.sorted()))
            .put("usageSnoozeUntilEpochMs", settings.usageSnoozeUntilEpochMs)
            .put("usagePullBackEnabled", settings.usagePullBackEnabled)
            .put("pullBackShownNightEpochDay", settings.pullBackShownNightEpochDay)
            .put("pullBackSnoozePackage", settings.pullBackSnoozePackage)
            .put("lateNightPullBackEnabled", settings.lateNightPullBackEnabled)
            .put("lateNight90DoneNight", settings.lateNight90DoneNight)
            .put("lateNight180DoneNight", settings.lateNight180DoneNight)
            .put("warmScreenReminderEnabled", settings.warmScreenReminderEnabled)
            .put("warmScreenShownNightEpochDay", settings.warmScreenShownNightEpochDay)
            .put("lastUsageReply", settings.lastUsageReply ?: JSONObject.NULL)
            .put("lastUsageReplyAtEpochMs", settings.lastUsageReplyAtEpochMs)
            .put("nightlyBorrowMinutes", settings.nightlyBorrowMinutes)
            .put("weeklyBorrowMinutes", settings.weeklyBorrowMinutes)
            .put("ledgerNightEpochDay", settings.ledgerNightEpochDay)
            .put("borrowedTonightMinutes", settings.borrowedTonightMinutes)
            .put("ledgerWeekStartEpochDay", settings.ledgerWeekStartEpochDay)
            .put("borrowedThisWeekMinutes", settings.borrowedThisWeekMinutes)
            .put("hardFrictionEnabled", settings.hardFrictionEnabled)
            .put("usageEvents", encodeEvents(settings.usageEvents))
            .put("doneStepKeysTonight", JSONArray(settings.doneStepKeysTonight.sorted()))
            .put("stepDoneNightEpochDay", settings.stepDoneNightEpochDay)
            .put("borrowFifteenUsedNightEpochDay", settings.borrowFifteenUsedNightEpochDay)
            .put("borrowFifteenTriggerAtEpochMs", settings.borrowFifteenTriggerAtEpochMs)
            .put("tomorrowNote", settings.tomorrowNote ?: JSONObject.NULL)
            .put("tomorrowNoteDeliveryNightEpochDay", settings.tomorrowNoteDeliveryNightEpochDay)
            .put("nightLog", encodeNightLog(settings.nightLog))
            .put("experiment", settings.experiment?.let { encodeExperiment(it) } ?: JSONObject.NULL)
            .put("experimentHistory", encodeExperimentHistory(settings.experimentHistory))
            .put("dayEyeCareEnabled", settings.dayEyeCareEnabled)
            .put("dayEyeCareSessionStartEpochMs", settings.dayEyeCareSessionStartEpochMs)
            .put("dayEyeCareLastCheckEpochMs", settings.dayEyeCareLastCheckEpochMs)
            .put("dayEyeCareLastReminderEpochMs", settings.dayEyeCareLastReminderEpochMs)
            .put("dayEyeCareReminderDayEpochDay", settings.dayEyeCareReminderDayEpochDay)
            .put("dayEyeCareRemindersToday", settings.dayEyeCareRemindersToday)
            .put("whiteSpaceEnabled", settings.whiteSpaceEnabled)
            .put("whiteSpaceMinutes", settings.whiteSpaceTime.toSecondOfDay() / 60)

        return JSONObject()
            .put("schemaVersion", SCHEMA_VERSION)
            .put("exportedAt", exportedAtMs)
            .put("appVersion", appVersion)
            .put("data", data)
            .toString()
    }

    fun decode(raw: String): BackupSnapshot = try {
        decodeValid(raw)
    } catch (error: BackupFormatException) {
        throw error
    } catch (_: Exception) {
        throw BackupFormatException("Invalid backup payload")
    }

    private fun decodeValid(raw: String): BackupSnapshot {
        val root = try {
            JSONObject(raw)
        } catch (_: Exception) {
            throw BackupFormatException("Not a JSON backup")
        }
        if (root.optInt("schemaVersion", -1) != SCHEMA_VERSION) {
            throw BackupFormatException("Unsupported backup schema")
        }
        val exportedAtMs = root.optLong("exportedAt", 0L)
        if (exportedAtMs <= 0L) {
            throw BackupFormatException("Missing backup time")
        }
        val appVersion = root.optString("appVersion")
        if (appVersion.isBlank()) {
            throw BackupFormatException("Missing app version")
        }
        val data = root.optJSONObject("data") ?: throw BackupFormatException("Missing backup data")

        return BackupSnapshot(
            exportedAtMs = exportedAtMs,
            appVersion = appVersion,
            settings = MoonbellSettings(
                bedtime = localTime(data, "bedtimeMinutes"),
                wakeTime = localTime(data, "wakeMinutes"),
                morningAnchorEnabled = data.getBoolean("morningAnchorEnabled"),
                windDownAudioEnabled = data.getBoolean("windDownAudioEnabled"),
                disabledStepKeys = stringSet(data, "disabledStepKeys"),
                stepOffsets = stringIntMap(data, "stepOffsets"),
                strictMode = data.getBoolean("strictMode"),
                theme = if (data.getString("theme") == "dawn") ThemeChoice.DAWN else ThemeChoice.NIGHT,
                onboardingDone = data.getBoolean("onboardingDone"),
                ackedNightEpochDay = optNullableLong(data, "ackedNightEpochDay"),
                lastAckNightEpochDay = optNullableLong(data, "lastAckNightEpochDay"),
                streak = data.getInt("streak"),
                cumulativeNights = data.getInt("cumulativeNights"),
                usageNudgesEnabled = data.getBoolean("usageNudgesEnabled"),
                usageStart = localTime(data, "usageStartMinutes"),
                usageIntervalMinutes = data.getInt("usageIntervalMinutes"),
                watchedPackages = stringSet(data, "watchedPackages"),
                usageSnoozeUntilEpochMs = data.getLong("usageSnoozeUntilEpochMs"),
                usagePullBackEnabled = data.getBoolean("usagePullBackEnabled"),
                pullBackShownNightEpochDay = data.getLong("pullBackShownNightEpochDay"),
                pullBackSnoozePackage = data.getString("pullBackSnoozePackage"),
                lateNightPullBackEnabled = data.getBoolean("lateNightPullBackEnabled"),
                lateNight90DoneNight = data.getLong("lateNight90DoneNight"),
                lateNight180DoneNight = data.getLong("lateNight180DoneNight"),
                warmScreenReminderEnabled = data.getBoolean("warmScreenReminderEnabled"),
                warmScreenShownNightEpochDay = data.getLong("warmScreenShownNightEpochDay"),
                lastUsageReply = optNullableString(data, "lastUsageReply"),
                lastUsageReplyAtEpochMs = data.getLong("lastUsageReplyAtEpochMs"),
                nightlyBorrowMinutes = data.getInt("nightlyBorrowMinutes"),
                weeklyBorrowMinutes = data.getInt("weeklyBorrowMinutes"),
                ledgerNightEpochDay = data.getLong("ledgerNightEpochDay"),
                borrowedTonightMinutes = data.getInt("borrowedTonightMinutes"),
                ledgerWeekStartEpochDay = data.getLong("ledgerWeekStartEpochDay"),
                borrowedThisWeekMinutes = data.getInt("borrowedThisWeekMinutes"),
                hardFrictionEnabled = data.getBoolean("hardFrictionEnabled"),
                usageEvents = decodeEvents(data.getJSONArray("usageEvents")),
                doneStepKeysTonight = stringSet(data, "doneStepKeysTonight"),
                stepDoneNightEpochDay = data.getLong("stepDoneNightEpochDay"),
                borrowFifteenUsedNightEpochDay = data.getLong("borrowFifteenUsedNightEpochDay"),
            borrowFifteenTriggerAtEpochMs = data.getLong("borrowFifteenTriggerAtEpochMs"),
                tomorrowNote = optNullableString(data, "tomorrowNote"),
                tomorrowNoteDeliveryNightEpochDay = data.getLong("tomorrowNoteDeliveryNightEpochDay"),
                nightLog = decodeNightLog(data.getJSONArray("nightLog")),
                experiment = decodeExperiment(data.opt("experiment")),
                experimentHistory = decodeExperimentHistory(data.getJSONArray("experimentHistory")),
                dayEyeCareEnabled = data.getBoolean("dayEyeCareEnabled"),
                dayEyeCareSessionStartEpochMs = data.getLong("dayEyeCareSessionStartEpochMs"),
                dayEyeCareLastCheckEpochMs = data.getLong("dayEyeCareLastCheckEpochMs"),
                dayEyeCareLastReminderEpochMs = data.getLong("dayEyeCareLastReminderEpochMs"),
                dayEyeCareReminderDayEpochDay = data.getLong("dayEyeCareReminderDayEpochDay"),
                dayEyeCareRemindersToday = data.getInt("dayEyeCareRemindersToday"),
                whiteSpaceEnabled = data.getBoolean("whiteSpaceEnabled"),
                whiteSpaceTime = localTime(data, "whiteSpaceMinutes"),
            ),
        )
    }

    private fun localTime(data: JSONObject, key: String): LocalTime =
        LocalTime.ofSecondOfDay(data.getInt(key) * 60L)

    private fun stringSet(data: JSONObject, key: String): Set<String> =
        buildSet {
            val array = data.getJSONArray(key)
            for (index in 0 until array.length()) add(array.getString(index))
        }

    private fun stringIntMap(data: JSONObject, key: String): Map<String, Int> =
        buildMap {
            val map = data.getJSONObject(key)
            map.keys().forEach { name -> put(name, map.getInt(name)) }
        }

    private fun optNullableLong(data: JSONObject, key: String): Long? =
        if (data.isNull(key)) null else data.getLong(key)

    private fun optNullableInt(data: JSONObject, key: String): Int? =
        if (data.isNull(key)) null else data.getInt(key)

    private fun optNullableString(data: JSONObject, key: String): String? =
        if (data.isNull(key)) null else data.getString(key)

    private fun encodeEvents(events: List<UsageEvent>): JSONArray = JSONArray().apply {
        events.forEach { event ->
            put(
                JSONObject()
                    .put("epochMs", event.epochMs)
                    .put("appLabel", event.appLabel)
                    .put("reply", event.reply),
            )
        }
    }

    private fun decodeEvents(array: JSONArray): List<UsageEvent> = buildList {
        for (index in 0 until array.length()) {
            val item = array.getJSONObject(index)
            add(
                UsageEvent(
                    epochMs = item.getLong("epochMs"),
                    appLabel = item.getString("appLabel"),
                    reply = item.getString("reply"),
                ),
            )
        }
    }

    private fun encodeNightLog(entries: List<NightLogEntry>): JSONArray = JSONArray().apply {
        entries.forEach { entry ->
            put(
                JSONObject()
                    .put("nightEpochDay", entry.nightEpochDay)
                    .put("bedtimeEpochMs", entry.bedtimeEpochMs)
                    .put("ackedAtEpochMs", entry.ackedAtEpochMs)
                    .put("streak", entry.streak),
            )
        }
    }

    private fun decodeNightLog(array: JSONArray): List<NightLogEntry> = buildList {
        for (index in 0 until array.length()) {
            val item = array.getJSONObject(index)
            add(
                NightLogEntry(
                    nightEpochDay = item.getLong("nightEpochDay"),
                    bedtimeEpochMs = item.getLong("bedtimeEpochMs"),
                    ackedAtEpochMs = item.getLong("ackedAtEpochMs"),
                    streak = item.getInt("streak"),
                ),
            )
        }
    }

    private fun encodeExperiment(experiment: RitualExperiment): JSONObject = JSONObject()
        .put("stepKey", experiment.stepKey)
        .put("deltaMinutes", experiment.deltaMinutes)
        .put("startEpochDay", experiment.startEpochDay)
        .put("endEpochDay", experiment.endEpochDay)
        .put("previousOffsetMinutes", experiment.previousOffsetMinutes ?: JSONObject.NULL)
        .put("startedAtEpochMs", experiment.startedAtEpochMs)

    private fun decodeExperiment(value: Any?): RitualExperiment? {
        if (value == JSONObject.NULL || value == null) return null
        val item = value as? JSONObject ?: throw BackupFormatException("Invalid experiment")
        return RitualExperiment(
            stepKey = item.getString("stepKey"),
            deltaMinutes = item.getInt("deltaMinutes"),
            startEpochDay = item.getLong("startEpochDay"),
            endEpochDay = item.getLong("endEpochDay"),
            previousOffsetMinutes = optNullableInt(item, "previousOffsetMinutes"),
            startedAtEpochMs = item.getLong("startedAtEpochMs"),
        )
    }

    private fun encodeExperimentHistory(history: List<ExperimentArchive>): JSONArray =
        JSONArray().apply {
            history.forEach { record ->
                put(
                    JSONObject()
                        .put("stepKey", record.stepKey)
                        .put("deltaMinutes", record.deltaMinutes)
                        .put("startEpochDay", record.startEpochDay)
                        .put("endEpochDay", record.endEpochDay)
                        .put("baselineNights", record.baselineNights)
                        .put("experimentNights", record.experimentNights)
                        .put("baselineAverageDelay", record.baselineAverageDelay ?: JSONObject.NULL)
                        .put("experimentAverageDelay", record.experimentAverageDelay ?: JSONObject.NULL)
                        .put("endedAtEpochMs", record.endedAtEpochMs)
                        .put("applied", record.applied),
                )
            }
        }

    private fun decodeExperimentHistory(array: JSONArray): List<ExperimentArchive> = buildList {
        for (index in 0 until array.length()) {
            val item = array.getJSONObject(index)
            add(
                ExperimentArchive(
                    stepKey = item.getString("stepKey"),
                    deltaMinutes = item.getInt("deltaMinutes"),
                    startEpochDay = item.getLong("startEpochDay"),
                    endEpochDay = item.getLong("endEpochDay"),
                    baselineNights = item.getInt("baselineNights"),
                    experimentNights = item.getInt("experimentNights"),
                    baselineAverageDelay = optNullableDouble(item, "baselineAverageDelay"),
                    experimentAverageDelay = optNullableDouble(item, "experimentAverageDelay"),
                    endedAtEpochMs = item.getLong("endedAtEpochMs"),
                    applied = item.getBoolean("applied"),
                ),
            )
        }
    }

    private fun optNullableDouble(data: JSONObject, key: String): Double? =
        if (data.isNull(key)) null else data.getDouble(key)
}
