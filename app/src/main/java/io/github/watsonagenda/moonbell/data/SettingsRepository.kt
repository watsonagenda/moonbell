package io.github.watsonagenda.moonbell.data

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.watsonagenda.moonbell.domain.ACK_EARLY_WINDOW_MINUTES
import io.github.watsonagenda.moonbell.domain.CumulativeNights
import io.github.watsonagenda.moonbell.domain.ExperimentArchive
import io.github.watsonagenda.moonbell.domain.InsightsEngine
import io.github.watsonagenda.moonbell.domain.NightLogEntry
import io.github.watsonagenda.moonbell.domain.RitualExperiment
import io.github.watsonagenda.moonbell.domain.SleepPlanEngine
import io.github.watsonagenda.moonbell.domain.WindDownProtocol
import io.github.watsonagenda.moonbell.domain.canKeepExperimentResult
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.abs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.moonbellDataStore by preferencesDataStore(name = "moonbell")

enum class ThemeChoice { NIGHT, DAWN }

data class UsageEvent(
    val epochMs: Long,
    val appLabel: String,
    val reply: String,
)

data class MoonbellSettings(
    val bedtime: LocalTime = LocalTime.of(21, 30),
    val wakeTime: LocalTime = LocalTime.of(6, 30),
    val morningAnchorEnabled: Boolean = true,
    /** Nights when a wake-anchor note was actually posted; local habit signal only. */
    val morningAnchorNoteDays: Set<Long> = emptySet(),
    /** Opt-in local rain loop for the wind-down window. */
    val windDownAudioEnabled: Boolean = false,
    /** Protocol step keys the user has switched off. Everything else is on. */
    val disabledStepKeys: Set<String> = emptySet(),
    /** Per-step offset overrides in minutes relative to lights-out. */
    val stepOffsets: Map<String, Int> = emptyMap(),
    val strictMode: Boolean = true,
    val theme: ThemeChoice = ThemeChoice.NIGHT,
    val onboardingDone: Boolean = false,
    val ackedNightEpochDay: Long? = null,
    val lastAckNightEpochDay: Long? = null,
    val streak: Int = 0,
    /** D050: cumulative confirmed nights, only grows, independent of nightLog trimming. */
    val cumulativeNights: Int = 0,
    // Usage awareness (v0.2)
    val usageNudgesEnabled: Boolean = false,
    val usageStart: LocalTime = LocalTime.of(19, 0),
    val usageIntervalMinutes: Int = 20,
    val watchedPackages: Set<String> = emptySet(),
    val usageSnoozeUntilEpochMs: Long = 0L,
    /** High-priority pull-back after 45+ minutes in a watched app this evening (v2.9). */
    val usagePullBackEnabled: Boolean = true,
    val pullBackShownNightEpochDay: Long = 0L,
    /** The watched app the v2.10 15-minute promise belongs to; blank when none. */
    val pullBackSnoozePackage: String = "",
    /** Late-night quiet pull-back at +90 and +180 min past lights-out (default follows usage). */
    val lateNightPullBackEnabled: Boolean = true,
    val lateNight90DoneNight: Long = 0L,
    val lateNight180DoneNight: Long = 0L,
    /** v2.11: quietly suggest the system eye comfort / night mode once a night. */
    val warmScreenReminderEnabled: Boolean = true,
    val warmScreenShownNightEpochDay: Long = 0L,
    val lastUsageReply: String? = null,
    val lastUsageReplyAtEpochMs: Long = 0L,
    // Borrow ledger & friction (v0.3)
    val nightlyBorrowMinutes: Int = 15,
    val weeklyBorrowMinutes: Int = 60,
    val ledgerNightEpochDay: Long = 0L,
    val borrowedTonightMinutes: Int = 0,
    val ledgerWeekStartEpochDay: Long = 0L,
    val borrowedThisWeekMinutes: Int = 0,
    val hardFrictionEnabled: Boolean = false,
    val usageEvents: List<UsageEvent> = emptyList(),
    /** v2.15: steps the user marked done for tonight, kept only with their night guard. */
    val doneStepKeysTonight: Set<String> = emptySet(),
    val stepDoneNightEpochDay: Long = 0L,
    /** One bounded "a little more time" exit per night. */
    val borrowFifteenUsedNightEpochDay: Long = 0L,
    /** When the bounded follow-up should fire; zero means no armed follow-up. */
    val borrowFifteenTriggerAtEpochMs: Long = 0L,
    /** One local line, scoped to the night that should deliver it. */
    val tomorrowNote: String? = null,
    val tomorrowNoteDeliveryNightEpochDay: Long = 0L,
    // Local insights (v2.0)
    val nightLog: List<NightLogEntry> = emptyList(),
    val experiment: RitualExperiment? = null,
    val experimentHistory: List<ExperimentArchive> = emptyList(),
    // Daytime eye care (opt-in 20-20-20)
    val dayEyeCareEnabled: Boolean = false,
    val dayEyeCareSessionStartEpochMs: Long = 0L,
    val dayEyeCareLastCheckEpochMs: Long = 0L,
    val dayEyeCareLastReminderEpochMs: Long = 0L,
    val dayEyeCareReminderDayEpochDay: Long = 0L,
    val dayEyeCareRemindersToday: Int = 0,
    // Daytime white space (opt-in daily autonomy nudge)
    val whiteSpaceEnabled: Boolean = false,
    val whiteSpaceTime: LocalTime = LocalTime.of(14, 0),
) {
    fun isAckedFor(nightOf: LocalDate): Boolean = ackedNightEpochDay == nightOf.toEpochDay()

    fun effectiveOffset(specKey: String, defaultOffset: Int): Int =
        stepOffsets[specKey] ?: defaultOffset
}

data class BorrowResult(
    val granted: Boolean,
    val usedTonight: Int,
    val usedThisWeek: Int,
)

internal fun decideBorrow(
    nightlyAllowance: Int,
    weeklyAllowance: Int,
    tonightUsed: Int,
    weekUsed: Int,
    minutes: Int,
): BorrowResult {
    val cappedTonightUsed = tonightUsed.coerceIn(0, nightlyAllowance.coerceAtLeast(0))
    val cappedWeekUsed = weekUsed.coerceIn(0, weeklyAllowance.coerceAtLeast(0))
    val remainingTonight = (nightlyAllowance.coerceAtLeast(0) - cappedTonightUsed)
    val remainingWeek = (weeklyAllowance.coerceAtLeast(0) - cappedWeekUsed)
    return if (minutes > remainingTonight || minutes > remainingWeek) {
        BorrowResult(false, cappedTonightUsed, cappedWeekUsed)
    } else {
        BorrowResult(true, cappedTonightUsed + minutes, cappedWeekUsed + minutes)
    }
}

class SettingsRepository(private val context: Context) {

    val settings: Flow<MoonbellSettings> = context.moonbellDataStore.data.map { prefs ->
        MoonbellSettings(
            bedtime = LocalTime.ofSecondOfDay(((prefs[KEY_BEDTIME_MINUTES] ?: DEFAULT_BEDTIME_MINUTES) * 60).toLong()),
            wakeTime = LocalTime.ofSecondOfDay(((prefs[KEY_WAKE_MINUTES] ?: DEFAULT_WAKE_MINUTES) * 60).toLong()),
            morningAnchorEnabled = prefs[KEY_MORNING_ANCHOR] ?: true,
            morningAnchorNoteDays = (prefs[KEY_MORNING_ANCHOR_NOTE_DAYS] ?: emptySet())
                .mapNotNull { it.toLongOrNull() }
                .toSet(),
            windDownAudioEnabled = prefs[KEY_WIND_DOWN_AUDIO] ?: false,
            disabledStepKeys = prefs[KEY_DISABLED_STEPS] ?: emptySet(),
            stepOffsets = parseOffsets(prefs[KEY_STEP_OFFSETS] ?: emptySet()),
            strictMode = prefs[KEY_STRICT_MODE] ?: true,
            theme = if (prefs[KEY_THEME] == "dawn") ThemeChoice.DAWN else ThemeChoice.NIGHT,
            onboardingDone = prefs[KEY_ONBOARDING_DONE] ?: false,
            ackedNightEpochDay = prefs[KEY_ACKED_NIGHT],
            lastAckNightEpochDay = prefs[KEY_LAST_ACK_NIGHT],
            streak = prefs[KEY_STREAK] ?: 0,
            cumulativeNights = prefs[KEY_CUMULATIVE_NIGHTS] ?: 0,
            usageNudgesEnabled = prefs[KEY_USAGE_ENABLED] ?: false,
            usageStart = LocalTime.ofSecondOfDay(((prefs[KEY_USAGE_START_MINUTES] ?: DEFAULT_USAGE_START_MINUTES) * 60).toLong()),
            usageIntervalMinutes = prefs[KEY_USAGE_INTERVAL] ?: DEFAULT_USAGE_INTERVAL,
            watchedPackages = prefs[KEY_WATCHED_PACKAGES] ?: emptySet(),
            usageSnoozeUntilEpochMs = prefs[KEY_USAGE_SNOOZE_UNTIL] ?: 0L,
            usagePullBackEnabled = prefs[KEY_USAGE_PULL_BACK] ?: true,
            pullBackShownNightEpochDay = prefs[KEY_PULL_BACK_NIGHT] ?: 0L,
            pullBackSnoozePackage = prefs[KEY_PULL_BACK_SNOOZE_PKG].orEmpty(),
            lateNightPullBackEnabled = prefs[KEY_LATE_NIGHT_ENABLED] ?: true,
            lateNight90DoneNight = prefs[KEY_LATE_NIGHT_90_DONE] ?: 0L,
            lateNight180DoneNight = prefs[KEY_LATE_NIGHT_180_DONE] ?: 0L,
            warmScreenReminderEnabled = prefs[KEY_WARM_SCREEN] ?: true,
            warmScreenShownNightEpochDay = prefs[KEY_WARM_SCREEN_NIGHT] ?: 0L,
            lastUsageReply = prefs[KEY_LAST_USAGE_REPLY],
            lastUsageReplyAtEpochMs = prefs[KEY_LAST_USAGE_REPLY_AT] ?: 0L,
            nightlyBorrowMinutes = prefs[KEY_NIGHTLY_BORROW] ?: DEFAULT_NIGHTLY_BORROW,
            weeklyBorrowMinutes = prefs[KEY_WEEKLY_BORROW] ?: DEFAULT_WEEKLY_BORROW,
            ledgerNightEpochDay = prefs[KEY_LEDGER_NIGHT] ?: 0L,
            borrowedTonightMinutes = prefs[KEY_BORROWED_TONIGHT] ?: 0,
            ledgerWeekStartEpochDay = prefs[KEY_LEDGER_WEEK] ?: 0L,
            borrowedThisWeekMinutes = prefs[KEY_BORROWED_WEEK] ?: 0,
            hardFrictionEnabled = prefs[KEY_HARD_FRICTION] ?: false,
            usageEvents = parseEvents(prefs[KEY_USAGE_EVENTS]),
            doneStepKeysTonight = prefs[KEY_DONE_STEPS_TONIGHT] ?: emptySet(),
            stepDoneNightEpochDay = prefs[KEY_STEP_DONE_NIGHT] ?: 0L,
            borrowFifteenUsedNightEpochDay = prefs[KEY_BORROW_FIFTEEN_NIGHT] ?: 0L,
            borrowFifteenTriggerAtEpochMs = prefs[KEY_BORROW_FIFTEEN_TRIGGER] ?: 0L,
            tomorrowNote = prefs[KEY_TOMORROW_NOTE],
            tomorrowNoteDeliveryNightEpochDay = prefs[KEY_TOMORROW_NOTE_NIGHT] ?: 0L,
            nightLog = parseNightLog(prefs[KEY_NIGHT_LOG]),
            experiment = parseExperiment(prefs[KEY_EXPERIMENT]),
            experimentHistory = parseExperimentHistory(prefs[KEY_EXPERIMENT_HISTORY]),
            dayEyeCareEnabled = prefs[KEY_DAY_EYE_CARE] ?: false,
            dayEyeCareSessionStartEpochMs = prefs[KEY_DAY_EYE_CARE_SESSION] ?: 0L,
            dayEyeCareLastCheckEpochMs = prefs[KEY_DAY_EYE_CARE_LAST_CHECK] ?: 0L,
            dayEyeCareLastReminderEpochMs = prefs[KEY_DAY_EYE_CARE_LAST_REMINDER] ?: 0L,
            dayEyeCareReminderDayEpochDay = prefs[KEY_DAY_EYE_CARE_REMINDER_DAY] ?: 0L,
            dayEyeCareRemindersToday = prefs[KEY_DAY_EYE_CARE_REMINDERS_TODAY] ?: 0,
            whiteSpaceEnabled = prefs[KEY_WHITE_SPACE] ?: false,
            whiteSpaceTime = LocalTime.ofSecondOfDay(((prefs[KEY_WHITE_SPACE_MINUTES] ?: DEFAULT_WHITE_SPACE_MINUTES) * 60).toLong()),
        )
    }

    suspend fun setBedtime(value: LocalTime) {
        context.moonbellDataStore.edit { it[KEY_BEDTIME_MINUTES] = value.toSecondOfDay() / 60 }
    }

    suspend fun setWakeTime(value: LocalTime) {
        context.moonbellDataStore.edit { it[KEY_WAKE_MINUTES] = value.toSecondOfDay() / 60 }
    }

    suspend fun setMorningAnchorEnabled(enabled: Boolean) {
        context.moonbellDataStore.edit { it[KEY_MORNING_ANCHOR] = enabled }
    }

    /** Records only that the wake-anchor note posted; never infers user behavior. */
    suspend fun recordMorningAnchorNote(nightOf: LocalDate) {
        context.moonbellDataStore.edit { prefs ->
            val days = (prefs[KEY_MORNING_ANCHOR_NOTE_DAYS] ?: emptySet())
                .mapNotNull { it.toLongOrNull() }
                .toMutableSet()
            days += nightOf.toEpochDay()
            prefs[KEY_MORNING_ANCHOR_NOTE_DAYS] = days
                .sortedByDescending { it }
                .take(MORNING_ANCHOR_NOTE_CAP)
                .map(Long::toString)
                .toSet()
        }
    }

    suspend fun setWindDownAudioEnabled(enabled: Boolean) {
        context.moonbellDataStore.edit { it[KEY_WIND_DOWN_AUDIO] = enabled }
    }

    suspend fun setStrictMode(enabled: Boolean) {
        context.moonbellDataStore.edit { it[KEY_STRICT_MODE] = enabled }
    }

    suspend fun setTheme(theme: ThemeChoice) {
        context.moonbellDataStore.edit { it[KEY_THEME] = if (theme == ThemeChoice.DAWN) "dawn" else "night" }
    }

    suspend fun setOnboardingDone(done: Boolean) {
        context.moonbellDataStore.edit { it[KEY_ONBOARDING_DONE] = done }
    }

    /**
     * First run starts quiet: five high-leverage steps, not the full 12-step
     * wall. An absent key means the user has not chosen anything yet.
     */
    suspend fun setLiteProtocolDefaults() {
        context.moonbellDataStore.edit { prefs ->
            if (prefs[KEY_DISABLED_STEPS] == null) {
                prefs[KEY_DISABLED_STEPS] = WindDownProtocol.defaultDisabledKeys()
            }
        }
    }

    // --- Daytime eye care (opt-in 20-20-20) --------------------------------

    /** Turning the reminder off also clears the live session and counters. */
    suspend fun setDayEyeCareEnabled(enabled: Boolean) {
        context.moonbellDataStore.edit { prefs ->
            prefs[KEY_DAY_EYE_CARE] = enabled
            if (!enabled) {
                prefs[KEY_DAY_EYE_CARE_SESSION] = 0L
                prefs[KEY_DAY_EYE_CARE_LAST_CHECK] = 0L
                prefs[KEY_DAY_EYE_CARE_LAST_REMINDER] = 0L
                prefs[KEY_DAY_EYE_CARE_REMINDER_DAY] = 0L
                prefs[KEY_DAY_EYE_CARE_REMINDERS_TODAY] = 0
            }
        }
    }

    suspend fun markDayEyeCareSessionStart(epochMs: Long) {
        context.moonbellDataStore.edit { it[KEY_DAY_EYE_CARE_SESSION] = epochMs }
    }

    // --- Daytime white space (opt-in daily autonomy nudge) ------------------

    suspend fun setWhiteSpaceEnabled(enabled: Boolean) {
        context.moonbellDataStore.edit { it[KEY_WHITE_SPACE] = enabled }
    }

    suspend fun setWhiteSpaceTime(value: LocalTime) {
        context.moonbellDataStore.edit { it[KEY_WHITE_SPACE_MINUTES] = value.toSecondOfDay() / 60 }
    }

    suspend fun clearDayEyeCareSession() {
        context.moonbellDataStore.edit { it[KEY_DAY_EYE_CARE_SESSION] = 0L }
    }

    suspend fun markDayEyeCareLastCheck(epochMs: Long) {
        context.moonbellDataStore.edit { it[KEY_DAY_EYE_CARE_LAST_CHECK] = epochMs }
    }

    suspend fun markDayEyeCareReminder(epochMs: Long, epochDay: Long, count: Int) {
        context.moonbellDataStore.edit { prefs ->
            prefs[KEY_DAY_EYE_CARE_LAST_REMINDER] = epochMs
            prefs[KEY_DAY_EYE_CARE_REMINDER_DAY] = epochDay
            prefs[KEY_DAY_EYE_CARE_REMINDERS_TODAY] = count
        }
    }

    suspend fun setStepEnabled(key: String, enabled: Boolean) {
        if (!enabled && settingsSnapshot().experiment?.stepKey == key) return
        context.moonbellDataStore.edit { prefs ->
            val current = prefs[KEY_DISABLED_STEPS] ?: emptySet()
            prefs[KEY_DISABLED_STEPS] = if (enabled) current - key else current + key
        }
    }

    /** Pass null to restore the protocol's default offset for this step. */
    suspend fun setStepOffset(key: String, offsetMinutes: Int?) {
        // The active experiment owns its step for the seven days; ending the
        // experiment in Insights restores the previous value.
        if (settingsSnapshot().experiment?.stepKey == key) return
        context.moonbellDataStore.edit { prefs ->
            val current = parseOffsets(prefs[KEY_STEP_OFFSETS] ?: emptySet()).toMutableMap()
            if (offsetMinutes == null) current.remove(key) else current[key] = offsetMinutes
            prefs[KEY_STEP_OFFSETS] = current.map { (k, v) -> "$k=$v" }.toSet()
        }
    }

    // --- Usage awareness -------------------------------------------------

    suspend fun setUsageNudgesEnabled(enabled: Boolean) {
        context.moonbellDataStore.edit { it[KEY_USAGE_ENABLED] = enabled }
    }

    suspend fun setUsageStart(value: LocalTime) {
        context.moonbellDataStore.edit { it[KEY_USAGE_START_MINUTES] = value.toSecondOfDay() / 60 }
    }

    suspend fun setUsageIntervalMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(10, 60)
        context.moonbellDataStore.edit { it[KEY_USAGE_INTERVAL] = clamped }
    }

    suspend fun setWatchedPackage(packageName: String, watched: Boolean) {
        context.moonbellDataStore.edit { prefs ->
            val current = prefs[KEY_WATCHED_PACKAGES] ?: emptySet()
            prefs[KEY_WATCHED_PACKAGES] =
                if (watched) current + packageName else current - packageName
        }
    }

    suspend fun snoozeUsageNudges(untilEpochMs: Long) {
        context.moonbellDataStore.edit { it[KEY_USAGE_SNOOZE_UNTIL] = untilEpochMs }
    }

    suspend fun setUsagePullBackEnabled(enabled: Boolean) {
        context.moonbellDataStore.edit { it[KEY_USAGE_PULL_BACK] = enabled }
    }

    /** Remembers that the pull-back already ran for this night. */
    suspend fun markPullBackShown(night: LocalDate) {
        context.moonbellDataStore.edit { it[KEY_PULL_BACK_NIGHT] = night.toEpochDay() }
    }

    /**
     * Starts the v2.10 15-minute snooze and remembers which app the promise
     * belongs to, so the follow-up only comes back if that same app is still
     * in front.
     */
    suspend fun beginPullBackSnooze(untilEpochMs: Long, packageName: String) {
        context.moonbellDataStore.edit { prefs ->
            prefs[KEY_USAGE_SNOOZE_UNTIL] = untilEpochMs
            prefs[KEY_PULL_BACK_SNOOZE_PKG] = packageName
        }
    }

    suspend fun setWarmScreenReminderEnabled(enabled: Boolean) {
        context.moonbellDataStore.edit { it[KEY_WARM_SCREEN] = enabled }
    }

    suspend fun setLateNightPullBackEnabled(enabled: Boolean) {
        context.moonbellDataStore.edit { it[KEY_LATE_NIGHT_ENABLED] = enabled }
    }

    suspend fun markLateNight90Done(night: LocalDate) {
        context.moonbellDataStore.edit { it[KEY_LATE_NIGHT_90_DONE] = night.toEpochDay() }
    }

    suspend fun markLateNight180Done(night: LocalDate) {
        context.moonbellDataStore.edit { it[KEY_LATE_NIGHT_180_DONE] = night.toEpochDay() }
    }

    /** Remembers that the warm-screen reminder already ran for this night. */
    suspend fun markWarmScreenShown(night: LocalDate) {
        context.moonbellDataStore.edit { it[KEY_WARM_SCREEN_NIGHT] = night.toEpochDay() }
    }

    suspend fun recordUsageReply(reply: String, appLabel: String?) {
        context.moonbellDataStore.edit { prefs ->
            prefs[KEY_LAST_USAGE_REPLY] = reply
            prefs[KEY_LAST_USAGE_REPLY_AT] = System.currentTimeMillis()
            appendEvent(prefs, UsageEvent(System.currentTimeMillis(), appLabel ?: "", reply))
        }
    }

    /**
     * Appends a pull-back marker ("pullback", "promise" or "kept") to the local
     * event log without touching the last-reply fields — markers annotate the
     * evening for the weekly recap rather than answering a check-in.
     */
    suspend fun recordUsageMarker(kind: String, appLabel: String) {
        context.moonbellDataStore.edit { prefs ->
            appendEvent(prefs, UsageEvent(System.currentTimeMillis(), appLabel, kind))
        }
    }

    suspend fun clearUsageEvents() {
        context.moonbellDataStore.edit { it.remove(KEY_USAGE_EVENTS) }
    }

    // --- Borrow ledger ---------------------------------------------------

    suspend fun setNightlyBorrowMinutes(minutes: Int) {
        context.moonbellDataStore.edit { it[KEY_NIGHTLY_BORROW] = minutes.coerceIn(5, 60) }
    }

    suspend fun setWeeklyBorrowMinutes(minutes: Int) {
        context.moonbellDataStore.edit { it[KEY_WEEKLY_BORROW] = minutes.coerceIn(30, 240) }
    }

    suspend fun setHardFrictionEnabled(enabled: Boolean) {
        context.moonbellDataStore.edit { it[KEY_HARD_FRICTION] = enabled }
    }

    /**
     * "Borrow 5 more minutes": both a nightly and a weekly budget must have room.
     * Applies a short nudge snooze and appends a ledger event. Called after an
     * optional math challenge has already been solved.
     */
    suspend fun borrowMinutes(
        minutes: Int,
        appLabel: String,
        nightOf: LocalDate,
        weekStart: LocalDate,
        nowMs: Long = System.currentTimeMillis(),
    ): BorrowResult {
        // Read-check-write happens inside the serialized edit: two quick taps
        // must not both pass the budget check and lose an increment.
        var result = BorrowResult(false, 0, 0)
        context.moonbellDataStore.edit { prefs ->
            val nightlyAllowance = prefs[KEY_NIGHTLY_BORROW] ?: DEFAULT_NIGHTLY_BORROW
            val weeklyAllowance = prefs[KEY_WEEKLY_BORROW] ?: DEFAULT_WEEKLY_BORROW
            val tonightUsed = if (prefs[KEY_LEDGER_NIGHT] == nightOf.toEpochDay()) {
                prefs[KEY_BORROWED_TONIGHT] ?: 0
            } else {
                0
            }
            val weekUsed = if (prefs[KEY_LEDGER_WEEK] == weekStart.toEpochDay()) {
                prefs[KEY_BORROWED_WEEK] ?: 0
            } else {
                0
            }
            val decision = decideBorrow(
                nightlyAllowance,
                weeklyAllowance,
                tonightUsed,
                weekUsed,
                minutes,
            )
            if (!decision.granted) {
                result = decision
                return@edit
            }
            prefs[KEY_LEDGER_NIGHT] = nightOf.toEpochDay()
            prefs[KEY_BORROWED_TONIGHT] = decision.usedTonight
            prefs[KEY_LEDGER_WEEK] = weekStart.toEpochDay()
            prefs[KEY_BORROWED_WEEK] = decision.usedThisWeek
            prefs[KEY_USAGE_SNOOZE_UNTIL] = nowMs + minutes * 60_000L
            appendEvent(prefs, UsageEvent(nowMs, appLabel, REPLY_BORROW))
            result = decision
        }
        return result
    }

    suspend fun markStepDone(stepKey: String, nightOf: LocalDate) {
        if (stepKey == "lights_out") return
        context.moonbellDataStore.edit { prefs ->
            val currentNight = prefs[KEY_STEP_DONE_NIGHT] ?: 0L
            if (currentNight != nightOf.toEpochDay()) {
                prefs[KEY_DONE_STEPS_TONIGHT] = setOf(stepKey)
            } else {
                prefs[KEY_DONE_STEPS_TONIGHT] = (prefs[KEY_DONE_STEPS_TONIGHT] ?: emptySet()) + stepKey
            }
            prefs[KEY_STEP_DONE_NIGHT] = nightOf.toEpochDay()
        }
    }

    suspend fun borrowFifteenMore(nightOf: LocalDate, triggerAtMs: Long): Boolean {
        if (settingsSnapshot().borrowFifteenUsedNightEpochDay == nightOf.toEpochDay()) return false
        var claimed = false
        context.moonbellDataStore.edit { prefs ->
            if (prefs[KEY_BORROW_FIFTEEN_NIGHT] == nightOf.toEpochDay()) return@edit
            prefs[KEY_BORROW_FIFTEEN_NIGHT] = nightOf.toEpochDay()
            prefs[KEY_BORROW_FIFTEEN_TRIGGER] = triggerAtMs
            claimed = true
        }
        return claimed
    }

    /** One local line, scoped to the delivery night so it cannot become permanent debt. */
    suspend fun setTomorrowNote(note: String?, deliveryNight: LocalDate) {
        context.moonbellDataStore.edit { prefs ->
            if (note.isNullOrBlank()) {
                prefs.remove(KEY_TOMORROW_NOTE)
            } else {
                prefs[KEY_TOMORROW_NOTE] = note.take(TOMORROW_NOTE_MAX_CHARS)
            }
            prefs[KEY_TOMORROW_NOTE_NIGHT] = deliveryNight.toEpochDay()
        }
    }

    /** Synchronous-ish snapshot for broadcast receivers and schedulers. */
    suspend fun settingsSnapshot(): MoonbellSettings = settings.first()

    /**
     * Idempotent: confirming twice for the same night never double-counts the
     * streak. Returns false when the tap is outside the night's ack window, so
     * the caller can tell the user instead of silently silencing the evening.
     */
    suspend fun acknowledgeBedtime(
        nightOf: LocalDate,
        ackedAtMs: Long = System.currentTimeMillis(),
    ): Boolean {
        val snapshot = settingsSnapshot()
        val bedtimeMs = SleepPlanEngine
            .bedtimeInstant(nightOf, snapshot.bedtime, ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
        // The in-app button appears 15 minutes before lights-out; the tile and
        // shortcut are allowed to act earlier. Reject taps from the rest of the
        // day so a stray shortcut tap cannot mark a future night confirmed and
        // suppress every reminder that evening.
        if (ackedAtMs < bedtimeMs - ACK_EARLY_WINDOW_MINUTES * 60_000L) {
            return false
        }
        context.moonbellDataStore.edit { prefs ->
            val night = nightOf.toEpochDay()
            val last = prefs[KEY_LAST_ACK_NIGHT]
            // Acknowledgements may arrive out of order (timezone changes, a
            // stale notification). Only the newest night may move the pointers
            // forward; older nights are still recorded in the log. D050: the
            // cumulative count only grows — a missed night never resets it.
            if (last == null || night > last) {
                val streak = if (last != null && last == night - 1) {
                    (prefs[KEY_STREAK] ?: 0) + 1
                } else {
                    1
                }
                prefs[KEY_ACKED_NIGHT] = night
                prefs[KEY_LAST_ACK_NIGHT] = night
                prefs[KEY_STREAK] = streak
                val existing = prefs[KEY_CUMULATIVE_NIGHTS] ?: 0
                prefs[KEY_CUMULATIVE_NIGHTS] = CumulativeNights.afterConfirmation(
                    priorCount = existing,
                    priorLogSize = parseNightLog(prefs[KEY_NIGHT_LOG]).size,
                )
            }
            val streak = prefs[KEY_STREAK] ?: 0
            val log = parseNightLog(prefs[KEY_NIGHT_LOG]).toMutableList()
            val index = log.indexOfFirst { it.nightEpochDay == night }
            // Keep the first confirmation time and frozen lights-out; a later
            // duplicate must not rewrite history.
            if (index < 0) {
                log.add(NightLogEntry(night, bedtimeMs, ackedAtMs, streak))
            }
            prefs[KEY_NIGHT_LOG] = encodeNightLog(
                log.sortedBy { it.nightEpochDay }.takeLast(NIGHT_LOG_CAP),
            )
        }
        return true
    }

    // --- Local insights & 7-day experiment -------------------------------

    /**
     * Moves one ritual step earlier or later for seven nights; the sign of
     * [deltaMinutes] picks the direction. The previous override is stored so
     * [stopExperiment] can restore exactly what the user had before. The moved
     * step has to stay inside the same range the ritual editor allows
     * (720 minutes before lights-out … 5), otherwise nothing starts.
     */
    suspend fun startExperiment(
        stepKey: String,
        deltaMinutes: Int,
        today: LocalDate,
    ): RitualExperiment? {
        val snapshot = settingsSnapshot()
        if (snapshot.experiment != null) return null
        if (stepKey == "lights_out" || stepKey in snapshot.disabledStepKeys) return null
        val spec = WindDownProtocol.steps.firstOrNull { it.key == stepKey } ?: return null
        val amount = abs(deltaMinutes)
        if (amount < 15 || amount > 120) return null
        val previous = snapshot.stepOffsets[stepKey]
        val base = previous ?: spec.offsetMinutes
        val target = base + if (deltaMinutes > 0) amount else -amount
        if (target < -720 || target > -5) return null
        val experiment = RitualExperiment(
            stepKey = stepKey,
            deltaMinutes = if (deltaMinutes > 0) amount else -amount,
            startEpochDay = today.toEpochDay(),
            endEpochDay = today.plusDays(6).toEpochDay(),
            previousOffsetMinutes = previous,
            startedAtEpochMs = System.currentTimeMillis(),
        )
        var started = false
        context.moonbellDataStore.edit { prefs ->
            // Re-check inside the serialized edit so two quick taps cannot both
            // start an experiment and leave overlapping offsets behind.
            if (prefs[KEY_EXPERIMENT] != null) return@edit
            val offsets = snapshot.stepOffsets.toMutableMap()
            offsets[stepKey] = base + experiment.deltaMinutes
            prefs[KEY_STEP_OFFSETS] = offsets.map { (key, value) -> "$key=$value" }.toSet()
            prefs[KEY_EXPERIMENT] = encodeExperiment(experiment)
            started = true
        }
        return if (started) experiment else null
    }

    /**
     * Starts a fresh run of an archived experiment's setup (same step, same
     * direction and amount) beginning today; [startExperiment]'s guards apply.
     */
    suspend fun repeatExperiment(archive: ExperimentArchive, today: LocalDate): RitualExperiment? =
        startExperiment(archive.stepKey, archive.deltaMinutes, today)

    /**
     * Ends the experiment and puts the step back where it was. The result is
     * frozen into the experiment history so the user can revisit it later.
     */
    suspend fun stopExperiment(now: ZonedDateTime = ZonedDateTime.now()): ExperimentArchive? {
        val snapshot = settingsSnapshot()
        val experiment = snapshot.experiment ?: return null
        val archive = InsightsEngine.experimentComparison(snapshot, now)?.let {
            ExperimentArchive.of(experiment, it, System.currentTimeMillis())
        }
        var stored: ExperimentArchive? = null
        context.moonbellDataStore.edit { prefs ->
            // Two quick taps (keep-then-end included) must not both act on the
            // same experiment; only the edit that still finds it stored wins.
            if (parseExperiment(prefs[KEY_EXPERIMENT]) != experiment) return@edit
            val offsets = snapshot.stepOffsets.toMutableMap()
            val previous = experiment.previousOffsetMinutes
            if (previous == null) {
                offsets.remove(experiment.stepKey)
            } else {
                offsets[experiment.stepKey] = previous
            }
            prefs[KEY_STEP_OFFSETS] = offsets.map { (key, value) -> "$key=$value" }.toSet()
            prefs.remove(KEY_EXPERIMENT)
            if (archive != null) {
                val history = parseExperimentHistory(prefs[KEY_EXPERIMENT_HISTORY])
                    .toMutableList()
                history.add(archive)
                prefs[KEY_EXPERIMENT_HISTORY] = encodeExperimentHistory(
                    history.sortedBy { it.startEpochDay }.takeLast(EXPERIMENT_HISTORY_CAP),
                )
            }
            stored = archive
        }
        return stored
    }

    /**
     * Ends the experiment while keeping the tested offset permanently: the step
     * stays where the experiment put it and the archive records that it was kept.
     */
    suspend fun keepExperimentOffset(now: ZonedDateTime = ZonedDateTime.now()): ExperimentArchive? {
        val snapshot = settingsSnapshot()
        val experiment = snapshot.experiment ?: return null
        val comparison = InsightsEngine.experimentComparison(snapshot, now)
        val archive = comparison?.let {
            ExperimentArchive.of(experiment, it, System.currentTimeMillis(), applied = true)
        }
        // The two-run gate lives here, not just in the hidden button, so a
        // stale UI cannot keep a single noisy result.
        if (comparison == null ||
            !canKeepExperimentResult(experiment, comparison, snapshot.experimentHistory)
        ) {
            return null
        }
        var stored: ExperimentArchive? = null
        context.moonbellDataStore.edit { prefs ->
            // Same guard as [stopExperiment]: the first action to reach the
            // serialized edit ends the experiment, later taps find nothing.
            if (parseExperiment(prefs[KEY_EXPERIMENT]) != experiment) return@edit
            prefs.remove(KEY_EXPERIMENT)
            if (archive != null) {
                val history = parseExperimentHistory(prefs[KEY_EXPERIMENT_HISTORY])
                    .toMutableList()
                history.add(archive)
                prefs[KEY_EXPERIMENT_HISTORY] = encodeExperimentHistory(
                    history.sortedBy { it.startEpochDay }.takeLast(EXPERIMENT_HISTORY_CAP),
                )
            }
            stored = archive
        }
        return stored
    }

    /** Removes every archived experiment result; nothing leaves the device. */
    suspend fun clearExperimentHistory() {
        context.moonbellDataStore.edit { prefs ->
            prefs.remove(KEY_EXPERIMENT_HISTORY)
        }
    }

    suspend fun backupPayload(exportedAtMs: Long, appVersion: String): String {
        return BackupCodec.encode(settingsSnapshot(), exportedAtMs, appVersion)
    }

    suspend fun restore(snapshot: BackupSnapshot) {
        context.moonbellDataStore.edit { prefs ->
            prefs.clear()
            writeBackup(prefs, snapshot.settings)
        }
    }

    /**
     * Debug-only fixture for the emulator screenshot job. Release builds never
     * call this; it writes realistic local records so the chart and experiment
     * cards can be checked visually.
     */
    suspend fun seedDemoInsights(now: ZonedDateTime) {
        val today = now.toLocalDate()
        val zone = now.zone
        val delays = listOf(18L, 42L, 25L, 12L, 55L, 30L, 20L, 65L, 15L, 35L, 48L, 10L)
        val entries = (0 until 12).map { index ->
            val night = today.minusDays((11 - index).toLong())
            val bedtime = SleepPlanEngine.bedtimeInstant(night, LocalTime.of(21, 30), zone)
            NightLogEntry(
                nightEpochDay = night.toEpochDay(),
                bedtimeEpochMs = bedtime.toInstant().toEpochMilli(),
                ackedAtEpochMs = bedtime.plusMinutes(delays[index]).toInstant().toEpochMilli(),
                streak = index + 1,
            )
        }
        val events = buildList {
            entries.forEachIndexed { index, entry ->
                val night = LocalDate.ofEpochDay(entry.nightEpochDay)
                val base = SleepPlanEngine.bedtimeInstant(night, LocalTime.of(21, 30), zone)
                if (index % 3 == 0) {
                    add(
                        UsageEvent(
                            epochMs = base.plusMinutes(40).toInstant().toEpochMilli(),
                            appLabel = "抖音",
                            reply = "borrow",
                        ),
                    )
                }
                if (index % 2 == 0) {
                    add(
                        UsageEvent(
                            epochMs = base.plusMinutes(25).toInstant().toEpochMilli(),
                            appLabel = if (index % 4 == 0) "抖音" else "微信",
                            reply = if (index % 4 == 0) "video" else "chat",
                        ),
                    )
                }
            }
        }
        context.moonbellDataStore.edit { prefs ->
            prefs[KEY_NIGHT_LOG] = encodeNightLog(entries)
            prefs[KEY_USAGE_EVENTS] = encodeEvents(events)
            prefs[KEY_EXPERIMENT_HISTORY] = encodeExperimentHistory(
                listOf(
                    ExperimentArchive(
                        stepKey = "phone_away",
                        deltaMinutes = -30,
                        startEpochDay = today.minusDays(20).toEpochDay(),
                        endEpochDay = today.minusDays(14).toEpochDay(),
                        baselineNights = 7,
                        experimentNights = 7,
                        baselineAverageDelay = 41.0,
                        experimentAverageDelay = 33.0,
                        endedAtEpochMs = now.minusDays(13).toInstant().toEpochMilli(),
                        applied = true,
                    ),
                    ExperimentArchive(
                        stepKey = "dim_lights",
                        deltaMinutes = -15,
                        startEpochDay = today.minusDays(45).toEpochDay(),
                        endEpochDay = today.minusDays(39).toEpochDay(),
                        baselineNights = 6,
                        experimentNights = 7,
                        baselineAverageDelay = 28.0,
                        experimentAverageDelay = 27.0,
                        endedAtEpochMs = now.minusDays(38).toInstant().toEpochMilli(),
                    ),
                ),
            )
        }
    }

    /**
     * Debug-only fixture: a finished experiment over the seeded fixture nights so
     * the result card (averages plus keep/restore actions) can be screenshotted.
     */
    suspend fun seedFinishedExperiment(now: ZonedDateTime) {
        val today = now.toLocalDate()
        context.moonbellDataStore.edit { prefs ->
            // Rebuild from a clean pre-experiment state so re-seeding (and the
            // active fixture) can never stack offsets: the step starts from its
            // protocol default, exactly like startExperiment on a fresh install.
            val offsets = parseOffsets(prefs[KEY_STEP_OFFSETS] ?: emptySet()).toMutableMap()
            offsets.remove("phone_away")
            val base = WindDownProtocol.steps.first { it.key == "phone_away" }.offsetMinutes
            val experiment = RitualExperiment(
                stepKey = "phone_away",
                deltaMinutes = -30,
                startEpochDay = today.minusDays(7).toEpochDay(),
                endEpochDay = today.minusDays(1).toEpochDay(),
                previousOffsetMinutes = null,
                startedAtEpochMs = now.minusDays(7).toInstant().toEpochMilli(),
            )
            offsets["phone_away"] = base + experiment.deltaMinutes
            prefs[KEY_STEP_OFFSETS] = offsets.map { (key, value) -> "$key=$value" }.toSet()
            prefs[KEY_EXPERIMENT] = encodeExperiment(experiment)
        }
    }

    /**
     * Debug-only fixture: an experiment in its fourth of seven nights so the
     * Tonight page can show the running line in screenshots.
     */
    suspend fun seedActiveExperiment(now: ZonedDateTime, deltaMinutes: Int = -30) {
        val today = now.toLocalDate()
        context.moonbellDataStore.edit { prefs ->
            val offsets = parseOffsets(prefs[KEY_STEP_OFFSETS] ?: emptySet()).toMutableMap()
            offsets.remove("phone_away")
            val base = WindDownProtocol.steps.first { it.key == "phone_away" }.offsetMinutes
            val experiment = RitualExperiment(
                stepKey = "phone_away",
                deltaMinutes = deltaMinutes,
                startEpochDay = today.minusDays(3).toEpochDay(),
                endEpochDay = today.plusDays(3).toEpochDay(),
                previousOffsetMinutes = null,
                startedAtEpochMs = now.minusDays(3).toInstant().toEpochMilli(),
            )
            offsets["phone_away"] = base + experiment.deltaMinutes
            prefs[KEY_STEP_OFFSETS] = offsets.map { (key, value) -> "$key=$value" }.toSet()
            prefs[KEY_EXPERIMENT] = encodeExperiment(experiment)
        }
    }

    private fun appendEvent(prefs: MutablePreferences, event: UsageEvent) {
        val current = parseEvents(prefs[KEY_USAGE_EVENTS]).toMutableList()
        current.add(event)
        // Keep the latest 300 events; the recap only needs a week.
        val trimmed = current.takeLast(300)
        prefs[KEY_USAGE_EVENTS] = encodeEvents(trimmed)
    }

    private fun parseOffsets(stored: Set<String>): Map<String, Int> = stored.mapNotNull { entry ->
        val index = entry.indexOf('=')
        if (index <= 0) return@mapNotNull null
        val key = entry.substring(0, index)
        val value = entry.substring(index + 1).toIntOrNull() ?: return@mapNotNull null
        key to value
    }.toMap()

    private fun parseEvents(raw: String?): List<UsageEvent> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val obj = array.optJSONObject(index) ?: continue
                    add(
                        UsageEvent(
                            epochMs = obj.optLong("t"),
                            appLabel = obj.optString("app"),
                            reply = obj.optString("reply"),
                        ),
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encodeEvents(events: List<UsageEvent>): String {
        val array = JSONArray()
        events.forEach { event ->
            array.put(
                JSONObject()
                    .put("t", event.epochMs)
                    .put("app", event.appLabel)
                    .put("reply", event.reply),
            )
        }
        return array.toString()
    }

    private fun parseNightLog(raw: String?): List<NightLogEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val obj = array.optJSONObject(index) ?: continue
                    val night = obj.optLong("n", 0L)
                    val ackedAt = obj.optLong("t", 0L)
                    if (night != 0L && ackedAt > 0L) {
                        add(
                            NightLogEntry(
                                nightEpochDay = night,
                                bedtimeEpochMs = obj.optLong("b", 0L),
                                ackedAtEpochMs = ackedAt,
                                streak = obj.optInt("s", 0),
                            ),
                        )
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encodeNightLog(entries: List<NightLogEntry>): String {
        val array = JSONArray()
        entries.forEach { entry ->
            array.put(
                JSONObject()
                    .put("n", entry.nightEpochDay)
                    .put("b", entry.bedtimeEpochMs)
                    .put("t", entry.ackedAtEpochMs)
                    .put("s", entry.streak),
            )
        }
        return array.toString()
    }

    private fun parseExperiment(raw: String?): RitualExperiment? {
        if (raw.isNullOrBlank()) return null
        return try {
            val obj = JSONObject(raw)
            val stepKey = obj.optString("step")
            if (stepKey.isBlank()) return null
            RitualExperiment(
                stepKey = stepKey,
                deltaMinutes = obj.optInt("delta", -30),
                startEpochDay = obj.optLong("start", 0L),
                endEpochDay = obj.optLong("end", 0L),
                previousOffsetMinutes = if (obj.isNull("previous")) null else obj.optInt("previous"),
                startedAtEpochMs = obj.optLong("created", 0L),
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun encodeExperiment(experiment: RitualExperiment): String = JSONObject()
        .put("step", experiment.stepKey)
        .put("delta", experiment.deltaMinutes)
        .put("start", experiment.startEpochDay)
        .put("end", experiment.endEpochDay)
        .put("previous", experiment.previousOffsetMinutes ?: JSONObject.NULL)
        .put("created", experiment.startedAtEpochMs)
        .toString()

    private fun parseExperimentHistory(raw: String?): List<ExperimentArchive> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val obj = array.optJSONObject(index) ?: continue
                    val stepKey = obj.optString("step")
                    if (stepKey.isBlank()) continue
                    add(
                        ExperimentArchive(
                            stepKey = stepKey,
                            deltaMinutes = obj.optInt("delta", -30),
                            startEpochDay = obj.optLong("start", 0L),
                            endEpochDay = obj.optLong("end", 0L),
                            baselineNights = obj.optInt("bn", 0),
                            experimentNights = obj.optInt("en", 0),
                            baselineAverageDelay = optNullableDouble(obj, "bd"),
                            experimentAverageDelay = optNullableDouble(obj, "ed"),
                            endedAtEpochMs = obj.optLong("at", 0L),
                            applied = obj.optBoolean("ap", false),
                        ),
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun optNullableDouble(obj: JSONObject, key: String): Double? =
        if (obj.isNull(key)) null else obj.optDouble(key).takeIf { !it.isNaN() }

    private fun writeBackup(prefs: MutablePreferences, settings: MoonbellSettings) {
        prefs[KEY_BEDTIME_MINUTES] = settings.bedtime.toSecondOfDay() / 60
        prefs[KEY_WAKE_MINUTES] = settings.wakeTime.toSecondOfDay() / 60
        prefs[KEY_MORNING_ANCHOR] = settings.morningAnchorEnabled
        prefs[KEY_WIND_DOWN_AUDIO] = settings.windDownAudioEnabled
        prefs[KEY_DISABLED_STEPS] = settings.disabledStepKeys
        prefs[KEY_STEP_OFFSETS] = settings.stepOffsets.map { (key, value) -> "$key=$value" }.toSet()
        prefs[KEY_STRICT_MODE] = settings.strictMode
        prefs[KEY_THEME] = if (settings.theme == ThemeChoice.DAWN) "dawn" else "night"
        prefs[KEY_ONBOARDING_DONE] = settings.onboardingDone
        if (settings.ackedNightEpochDay != null) prefs[KEY_ACKED_NIGHT] = settings.ackedNightEpochDay
        else prefs.remove(KEY_ACKED_NIGHT)
        if (settings.lastAckNightEpochDay != null) prefs[KEY_LAST_ACK_NIGHT] = settings.lastAckNightEpochDay
        else prefs.remove(KEY_LAST_ACK_NIGHT)
        prefs[KEY_STREAK] = settings.streak
        prefs[KEY_CUMULATIVE_NIGHTS] = settings.cumulativeNights
        prefs[KEY_USAGE_ENABLED] = settings.usageNudgesEnabled
        prefs[KEY_USAGE_START_MINUTES] = settings.usageStart.toSecondOfDay() / 60
        prefs[KEY_USAGE_INTERVAL] = settings.usageIntervalMinutes
        prefs[KEY_WATCHED_PACKAGES] = settings.watchedPackages
        prefs[KEY_USAGE_SNOOZE_UNTIL] = settings.usageSnoozeUntilEpochMs
        prefs[KEY_USAGE_PULL_BACK] = settings.usagePullBackEnabled
        prefs[KEY_PULL_BACK_NIGHT] = settings.pullBackShownNightEpochDay
        prefs[KEY_PULL_BACK_SNOOZE_PKG] = settings.pullBackSnoozePackage
        prefs[KEY_LATE_NIGHT_ENABLED] = settings.lateNightPullBackEnabled
        prefs[KEY_LATE_NIGHT_90_DONE] = settings.lateNight90DoneNight
        prefs[KEY_LATE_NIGHT_180_DONE] = settings.lateNight180DoneNight
        prefs[KEY_WARM_SCREEN] = settings.warmScreenReminderEnabled
        prefs[KEY_WARM_SCREEN_NIGHT] = settings.warmScreenShownNightEpochDay
        if (settings.lastUsageReply != null) prefs[KEY_LAST_USAGE_REPLY] = settings.lastUsageReply
        else prefs.remove(KEY_LAST_USAGE_REPLY)
        prefs[KEY_LAST_USAGE_REPLY_AT] = settings.lastUsageReplyAtEpochMs
        prefs[KEY_NIGHTLY_BORROW] = settings.nightlyBorrowMinutes
        prefs[KEY_WEEKLY_BORROW] = settings.weeklyBorrowMinutes
        prefs[KEY_LEDGER_NIGHT] = settings.ledgerNightEpochDay
        prefs[KEY_BORROWED_TONIGHT] = settings.borrowedTonightMinutes
        prefs[KEY_LEDGER_WEEK] = settings.ledgerWeekStartEpochDay
        prefs[KEY_BORROWED_WEEK] = settings.borrowedThisWeekMinutes
        prefs[KEY_HARD_FRICTION] = settings.hardFrictionEnabled
        prefs[KEY_USAGE_EVENTS] = encodeEvents(settings.usageEvents)
        prefs[KEY_DONE_STEPS_TONIGHT] = settings.doneStepKeysTonight
        prefs[KEY_STEP_DONE_NIGHT] = settings.stepDoneNightEpochDay
        prefs[KEY_BORROW_FIFTEEN_NIGHT] = settings.borrowFifteenUsedNightEpochDay
        prefs[KEY_BORROW_FIFTEEN_TRIGGER] = settings.borrowFifteenTriggerAtEpochMs
        if (settings.tomorrowNote != null) prefs[KEY_TOMORROW_NOTE] = settings.tomorrowNote
        else prefs.remove(KEY_TOMORROW_NOTE)
        prefs[KEY_TOMORROW_NOTE_NIGHT] = settings.tomorrowNoteDeliveryNightEpochDay
        prefs[KEY_NIGHT_LOG] = encodeNightLog(settings.nightLog)
        if (settings.experiment != null) prefs[KEY_EXPERIMENT] = encodeExperiment(settings.experiment)
        else prefs.remove(KEY_EXPERIMENT)
        prefs[KEY_EXPERIMENT_HISTORY] = encodeExperimentHistory(settings.experimentHistory)
        prefs[KEY_DAY_EYE_CARE] = settings.dayEyeCareEnabled
        prefs[KEY_DAY_EYE_CARE_SESSION] = settings.dayEyeCareSessionStartEpochMs
        prefs[KEY_DAY_EYE_CARE_LAST_CHECK] = settings.dayEyeCareLastCheckEpochMs
        prefs[KEY_DAY_EYE_CARE_LAST_REMINDER] = settings.dayEyeCareLastReminderEpochMs
        prefs[KEY_DAY_EYE_CARE_REMINDER_DAY] = settings.dayEyeCareReminderDayEpochDay
        prefs[KEY_DAY_EYE_CARE_REMINDERS_TODAY] = settings.dayEyeCareRemindersToday
        prefs[KEY_WHITE_SPACE] = settings.whiteSpaceEnabled
        prefs[KEY_WHITE_SPACE_MINUTES] = settings.whiteSpaceTime.toSecondOfDay() / 60
    }

    private fun encodeExperimentHistory(history: List<ExperimentArchive>): String {
        val array = JSONArray()
        history.forEach { record ->
            array.put(
                JSONObject()
                    .put("step", record.stepKey)
                    .put("delta", record.deltaMinutes)
                    .put("start", record.startEpochDay)
                    .put("end", record.endEpochDay)
                    .put("bn", record.baselineNights)
                    .put("en", record.experimentNights)
                    .put("bd", record.baselineAverageDelay ?: JSONObject.NULL)
                    .put("ed", record.experimentAverageDelay ?: JSONObject.NULL)
                    .put("at", record.endedAtEpochMs)
                    .put("ap", record.applied),
            )
        }
        return array.toString()
    }

    private companion object {
        val KEY_BEDTIME_MINUTES = intPreferencesKey("bedtime_minutes")
        val KEY_WAKE_MINUTES = intPreferencesKey("wake_minutes")
        val KEY_MORNING_ANCHOR = booleanPreferencesKey("morning_anchor_enabled")
        val KEY_MORNING_ANCHOR_NOTE_DAYS = stringSetPreferencesKey("morning_anchor_note_days")
        val KEY_WIND_DOWN_AUDIO = booleanPreferencesKey("wind_down_audio")
        val KEY_DAY_EYE_CARE = booleanPreferencesKey("day_eye_care_enabled")
        val KEY_DAY_EYE_CARE_SESSION = longPreferencesKey("day_eye_care_session_start")
        val KEY_DAY_EYE_CARE_LAST_CHECK = longPreferencesKey("day_eye_care_last_check")
        val KEY_DAY_EYE_CARE_LAST_REMINDER = longPreferencesKey("day_eye_care_last_reminder")
        val KEY_DAY_EYE_CARE_REMINDER_DAY = longPreferencesKey("day_eye_care_reminder_day")
        val KEY_DAY_EYE_CARE_REMINDERS_TODAY = intPreferencesKey("day_eye_care_reminders_today")
        val KEY_WHITE_SPACE = booleanPreferencesKey("white_space_enabled")
        val KEY_WHITE_SPACE_MINUTES = intPreferencesKey("white_space_minutes")
        val KEY_DISABLED_STEPS = stringSetPreferencesKey("disabled_steps")
        val KEY_STEP_OFFSETS = stringSetPreferencesKey("step_offsets")
        val KEY_STRICT_MODE = booleanPreferencesKey("strict_mode")
        val KEY_THEME = stringPreferencesKey("theme")
        val KEY_ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val KEY_ACKED_NIGHT = longPreferencesKey("acked_night")
        val KEY_LAST_ACK_NIGHT = longPreferencesKey("last_ack_night")
        val KEY_STREAK = intPreferencesKey("streak")
        val KEY_CUMULATIVE_NIGHTS = intPreferencesKey("cumulative_nights")
        val KEY_USAGE_ENABLED = booleanPreferencesKey("usage_nudges_enabled")
        val KEY_USAGE_START_MINUTES = intPreferencesKey("usage_start_minutes")
        val KEY_USAGE_INTERVAL = intPreferencesKey("usage_interval_minutes")
        val KEY_WATCHED_PACKAGES = stringSetPreferencesKey("watched_packages")
        val KEY_USAGE_SNOOZE_UNTIL = longPreferencesKey("usage_snooze_until")
        val KEY_USAGE_PULL_BACK = booleanPreferencesKey("usage_pull_back")
        val KEY_PULL_BACK_NIGHT = longPreferencesKey("pull_back_night")
        val KEY_PULL_BACK_SNOOZE_PKG = stringPreferencesKey("pull_back_snooze_pkg")
        val KEY_LATE_NIGHT_ENABLED = booleanPreferencesKey("late_night_pull_back_enabled")
        val KEY_LATE_NIGHT_90_DONE = longPreferencesKey("late_night_90_done_night")
        val KEY_LATE_NIGHT_180_DONE = longPreferencesKey("late_night_180_done_night")
        val KEY_WARM_SCREEN = booleanPreferencesKey("warm_screen_reminder")
        val KEY_WARM_SCREEN_NIGHT = longPreferencesKey("warm_screen_night")
        val KEY_LAST_USAGE_REPLY = stringPreferencesKey("last_usage_reply")
        val KEY_LAST_USAGE_REPLY_AT = longPreferencesKey("last_usage_reply_at")
        val KEY_NIGHTLY_BORROW = intPreferencesKey("nightly_borrow_minutes")
        val KEY_WEEKLY_BORROW = intPreferencesKey("weekly_borrow_minutes")
        val KEY_LEDGER_NIGHT = longPreferencesKey("ledger_night")
        val KEY_BORROWED_TONIGHT = intPreferencesKey("borrowed_tonight_minutes")
        val KEY_LEDGER_WEEK = longPreferencesKey("ledger_week_start")
        val KEY_BORROWED_WEEK = intPreferencesKey("borrowed_week_minutes")
        val KEY_HARD_FRICTION = booleanPreferencesKey("hard_friction")
        val KEY_USAGE_EVENTS = stringPreferencesKey("usage_events")
        val KEY_DONE_STEPS_TONIGHT = stringSetPreferencesKey("done_steps_tonight")
        val KEY_STEP_DONE_NIGHT = longPreferencesKey("step_done_night")
        val KEY_BORROW_FIFTEEN_NIGHT = longPreferencesKey("borrow_fifteen_night")
        val KEY_BORROW_FIFTEEN_TRIGGER = longPreferencesKey("borrow_fifteen_trigger_at")
        val KEY_TOMORROW_NOTE = stringPreferencesKey("tomorrow_note")
        val KEY_TOMORROW_NOTE_NIGHT = longPreferencesKey("tomorrow_note_night")
        val KEY_NIGHT_LOG = stringPreferencesKey("night_log")
        val KEY_EXPERIMENT = stringPreferencesKey("experiment")
        val KEY_EXPERIMENT_HISTORY = stringPreferencesKey("experiment_history")
        const val DEFAULT_BEDTIME_MINUTES = 21 * 60 + 30
        const val DEFAULT_WAKE_MINUTES = 6 * 60 + 30
        const val MORNING_ANCHOR_NOTE_CAP = 90
        const val DEFAULT_USAGE_START_MINUTES = 19 * 60
        const val DEFAULT_WHITE_SPACE_MINUTES = 14 * 60
        const val DEFAULT_USAGE_INTERVAL = 20
        const val DEFAULT_NIGHTLY_BORROW = 15
        const val DEFAULT_WEEKLY_BORROW = 60
        const val REPLY_BORROW = "borrow"
        const val TOMORROW_NOTE_MAX_CHARS = 500
        const val NIGHT_LOG_CAP = 400
        const val EXPERIMENT_HISTORY_CAP = 8
    }
}
