package io.github.watsonagenda.moonbell.data

import android.content.Context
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

private val Context.moonbellDataStore by preferencesDataStore(name = "moonbell")

enum class ThemeChoice { NIGHT, DAWN }

data class MoonbellSettings(
    val bedtime: LocalTime = LocalTime.of(21, 30),
    val wakeTime: LocalTime = LocalTime.of(6, 30),
    /** Protocol step keys the user has switched off. Everything else is on. */
    val disabledStepKeys: Set<String> = emptySet(),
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
) {
    fun isAckedFor(nightOf: LocalDate): Boolean = ackedNightEpochDay == nightOf.toEpochDay()
}

class SettingsRepository(private val context: Context) {

    val settings: Flow<MoonbellSettings> = context.moonbellDataStore.data.map { prefs ->
        MoonbellSettings(
            bedtime = LocalTime.ofSecondOfDay(((prefs[KEY_BEDTIME_MINUTES] ?: DEFAULT_BEDTIME_MINUTES) * 60).toLong()),
            wakeTime = LocalTime.ofSecondOfDay(((prefs[KEY_WAKE_MINUTES] ?: DEFAULT_WAKE_MINUTES) * 60).toLong()),
            disabledStepKeys = prefs[KEY_DISABLED_STEPS] ?: emptySet(),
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
        )
    }

    suspend fun setBedtime(value: LocalTime) {
        context.moonbellDataStore.edit { it[KEY_BEDTIME_MINUTES] = value.toSecondOfDay() / 60 }
    }

    suspend fun setWakeTime(value: LocalTime) {
        context.moonbellDataStore.edit { it[KEY_WAKE_MINUTES] = value.toSecondOfDay() / 60 }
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

    suspend fun recordUsageReply(reply: String) {
        context.moonbellDataStore.edit {
            it[KEY_LAST_USAGE_REPLY] = reply
            it[KEY_LAST_USAGE_REPLY_AT] = System.currentTimeMillis()
        }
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

    private companion object {
        val KEY_BEDTIME_MINUTES = intPreferencesKey("bedtime_minutes")
        val KEY_WAKE_MINUTES = intPreferencesKey("wake_minutes")
        val KEY_DISABLED_STEPS = stringSetPreferencesKey("disabled_steps")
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
        const val DEFAULT_BEDTIME_MINUTES = 21 * 60 + 30
        const val DEFAULT_WAKE_MINUTES = 6 * 60 + 30
        const val DEFAULT_USAGE_START_MINUTES = 19 * 60
        const val DEFAULT_USAGE_INTERVAL = 20
    }
}
