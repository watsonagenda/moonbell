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
import java.time.LocalDate
import java.time.LocalTime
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
    // Usage awareness (v0.2)
    val usageNudgesEnabled: Boolean = false,
    val usageStart: LocalTime = LocalTime.of(19, 0),
    val usageIntervalMinutes: Int = 20,
    val watchedPackages: Set<String> = emptySet(),
    val usageSnoozeUntilEpochMs: Long = 0L,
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
) {
    fun isAckedFor(nightOf: LocalDate): Boolean = ackedNightEpochDay == nightOf.toEpochDay()

    fun effectiveOffset(specKey: String, defaultOffset: Int): Int =
        stepOffsets[specKey] ?: defaultOffset
}

data class BorrowResult(
    val granted: Boolean,
    val remainingTonight: Int,
    val remainingWeek: Int,
)

class SettingsRepository(private val context: Context) {

    val settings: Flow<MoonbellSettings> = context.moonbellDataStore.data.map { prefs ->
        MoonbellSettings(
            bedtime = LocalTime.ofSecondOfDay(((prefs[KEY_BEDTIME_MINUTES] ?: DEFAULT_BEDTIME_MINUTES) * 60).toLong()),
            wakeTime = LocalTime.ofSecondOfDay(((prefs[KEY_WAKE_MINUTES] ?: DEFAULT_WAKE_MINUTES) * 60).toLong()),
            morningAnchorEnabled = prefs[KEY_MORNING_ANCHOR] ?: true,
            windDownAudioEnabled = prefs[KEY_WIND_DOWN_AUDIO] ?: false,
            disabledStepKeys = prefs[KEY_DISABLED_STEPS] ?: emptySet(),
            stepOffsets = parseOffsets(prefs[KEY_STEP_OFFSETS] ?: emptySet()),
            strictMode = prefs[KEY_STRICT_MODE] ?: true,
            theme = if (prefs[KEY_THEME] == "dawn") ThemeChoice.DAWN else ThemeChoice.NIGHT,
            onboardingDone = prefs[KEY_ONBOARDING_DONE] ?: false,
            ackedNightEpochDay = prefs[KEY_ACKED_NIGHT],
            lastAckNightEpochDay = prefs[KEY_LAST_ACK_NIGHT],
            streak = prefs[KEY_STREAK] ?: 0,
            usageNudgesEnabled = prefs[KEY_USAGE_ENABLED] ?: false,
            usageStart = LocalTime.ofSecondOfDay(((prefs[KEY_USAGE_START_MINUTES] ?: DEFAULT_USAGE_START_MINUTES) * 60).toLong()),
            usageIntervalMinutes = prefs[KEY_USAGE_INTERVAL] ?: DEFAULT_USAGE_INTERVAL,
            watchedPackages = prefs[KEY_WATCHED_PACKAGES] ?: emptySet(),
            usageSnoozeUntilEpochMs = prefs[KEY_USAGE_SNOOZE_UNTIL] ?: 0L,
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

    suspend fun setStepEnabled(key: String, enabled: Boolean) {
        context.moonbellDataStore.edit { prefs ->
            val current = prefs[KEY_DISABLED_STEPS] ?: emptySet()
            prefs[KEY_DISABLED_STEPS] = if (enabled) current - key else current + key
        }
    }

    /** Pass null to restore the protocol's default offset for this step. */
    suspend fun setStepOffset(key: String, offsetMinutes: Int?) {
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

    suspend fun recordUsageReply(reply: String, appLabel: String?) {
        context.moonbellDataStore.edit { prefs ->
            prefs[KEY_LAST_USAGE_REPLY] = reply
            prefs[KEY_LAST_USAGE_REPLY_AT] = System.currentTimeMillis()
            appendEvent(prefs, UsageEvent(System.currentTimeMillis(), appLabel ?: "", reply))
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
        val snapshot = settingsSnapshot()
        val tonightUsed = if (snapshot.ledgerNightEpochDay == nightOf.toEpochDay()) {
            snapshot.borrowedTonightMinutes
        } else {
            0
        }
        val weekUsed = if (snapshot.ledgerWeekStartEpochDay == weekStart.toEpochDay()) {
            snapshot.borrowedThisWeekMinutes
        } else {
            0
        }
        val remainingTonight = (snapshot.nightlyBorrowMinutes - tonightUsed).coerceAtLeast(0)
        val remainingWeek = (snapshot.weeklyBorrowMinutes - weekUsed).coerceAtLeast(0)
        if (minutes > remainingTonight || minutes > remainingWeek) {
            return BorrowResult(false, remainingTonight, remainingWeek)
        }
        context.moonbellDataStore.edit { prefs ->
            prefs[KEY_LEDGER_NIGHT] = nightOf.toEpochDay()
            prefs[KEY_BORROWED_TONIGHT] = tonightUsed + minutes
            prefs[KEY_LEDGER_WEEK] = weekStart.toEpochDay()
            prefs[KEY_BORROWED_WEEK] = weekUsed + minutes
            prefs[KEY_USAGE_SNOOZE_UNTIL] = nowMs + minutes * 60_000L
            appendEvent(prefs, UsageEvent(nowMs, appLabel, REPLY_BORROW))
        }
        return BorrowResult(true, remainingTonight - minutes, remainingWeek - minutes)
    }

    /** Synchronous-ish snapshot for broadcast receivers and schedulers. */
    suspend fun settingsSnapshot(): MoonbellSettings = settings.first()

    /** Idempotent: confirming twice for the same night never double-counts the streak. */
    suspend fun acknowledgeBedtime(nightOf: LocalDate) {
        context.moonbellDataStore.edit { prefs ->
            val night = nightOf.toEpochDay()
            if (prefs[KEY_ACKED_NIGHT] == night) return@edit
            val last = prefs[KEY_LAST_ACK_NIGHT]
            val streak = if (last != null && last == night - 1) (prefs[KEY_STREAK] ?: 0) + 1 else 1
            prefs[KEY_ACKED_NIGHT] = night
            prefs[KEY_LAST_ACK_NIGHT] = night
            prefs[KEY_STREAK] = streak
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

    private companion object {
        val KEY_BEDTIME_MINUTES = intPreferencesKey("bedtime_minutes")
        val KEY_WAKE_MINUTES = intPreferencesKey("wake_minutes")
        val KEY_MORNING_ANCHOR = booleanPreferencesKey("morning_anchor_enabled")
        val KEY_WIND_DOWN_AUDIO = booleanPreferencesKey("wind_down_audio")
        val KEY_DISABLED_STEPS = stringSetPreferencesKey("disabled_steps")
        val KEY_STEP_OFFSETS = stringSetPreferencesKey("step_offsets")
        val KEY_STRICT_MODE = booleanPreferencesKey("strict_mode")
        val KEY_THEME = stringPreferencesKey("theme")
        val KEY_ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val KEY_ACKED_NIGHT = longPreferencesKey("acked_night")
        val KEY_LAST_ACK_NIGHT = longPreferencesKey("last_ack_night")
        val KEY_STREAK = intPreferencesKey("streak")
        val KEY_USAGE_ENABLED = booleanPreferencesKey("usage_nudges_enabled")
        val KEY_USAGE_START_MINUTES = intPreferencesKey("usage_start_minutes")
        val KEY_USAGE_INTERVAL = intPreferencesKey("usage_interval_minutes")
        val KEY_WATCHED_PACKAGES = stringSetPreferencesKey("watched_packages")
        val KEY_USAGE_SNOOZE_UNTIL = longPreferencesKey("usage_snooze_until")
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
        const val DEFAULT_BEDTIME_MINUTES = 21 * 60 + 30
        const val DEFAULT_WAKE_MINUTES = 6 * 60 + 30
        const val DEFAULT_USAGE_START_MINUTES = 19 * 60
        const val DEFAULT_USAGE_INTERVAL = 20
        const val DEFAULT_NIGHTLY_BORROW = 15
        const val DEFAULT_WEEKLY_BORROW = 60
        const val REPLY_BORROW = "borrow"
    }
}
