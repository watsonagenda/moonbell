package io.github.watsonagenda.moonbell.data

import android.content.Context

/**
 * Small runtime prefs that are not user settings: what the process last
 * applied and how far the alarm window reaches. They exist so a process woken
 * just to run one receiver can tell "nothing changed" apart from a real
 * settings edit without redoing the expensive work.
 */
object RuntimePrefs {
    private const val NAME = "moonbell_runtime"
    private const val KEY_SETTINGS_SIGNATURE = "settings_signature"
    private const val KEY_ARMED_THROUGH = "armed_through_epoch_day"
    private const val KEY_LAST_SURFACE_PUSH = "last_surface_push"
    private const val KEY_TEST_ALARM_SCHEDULED = "test_alarm_scheduled_at"
    private const val KEY_TEST_ALARM_DELIVERED = "test_alarm_delivered_at"
    private const val KEY_ONBOARDING_COMPLETED_AT = "onboarding_completed_at"
    private const val KEY_NOTIFICATION_PROMPT_REQUESTED = "notification_prompt_requested"
    private const val KEY_FULL_SCREEN_PROMPT_SHOWN = "full_screen_prompt_shown"
    private const val KEY_BATTERY_PROMPT_SHOWN = "battery_prompt_shown"
    private const val KEY_PENDING_USAGE_ACCESS_TARGET = "pending_usage_access_target"
    private const val KEY_PENDING_USAGE_ACCESS_RETURNING = "pending_usage_access_returning"

    const val USAGE_TARGET = "usage"
    const val DAY_EYE_CARE_TARGET = "day_eye_care"

    private fun prefs(context: Context) =
        context.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun settingsSignature(context: Context): String? =
        prefs(context).getString(KEY_SETTINGS_SIGNATURE, null)

    fun setSettingsSignature(context: Context, signature: String) {
        prefs(context).edit().putString(KEY_SETTINGS_SIGNATURE, signature).apply()
    }

    fun armedThrough(context: Context): Long =
        prefs(context).getLong(KEY_ARMED_THROUGH, 0L)

    fun setArmedThrough(context: Context, epochDay: Long) {
        prefs(context).edit().putLong(KEY_ARMED_THROUGH, epochDay).apply()
    }

    fun lastSurfacePush(context: Context): Long =
        prefs(context).getLong(KEY_LAST_SURFACE_PUSH, 0L)

    fun setLastSurfacePush(context: Context, elapsedRealtimeMs: Long) {
        prefs(context).edit().putLong(KEY_LAST_SURFACE_PUSH, elapsedRealtimeMs).apply()
    }

    /**
     * When the user last asked for a test alarm (epoch ms, 0 = never). A test is
     * pending once scheduled and stops being pending when it is delivered.
     */
    fun testAlarmScheduledAt(context: Context): Long =
        prefs(context).getLong(KEY_TEST_ALARM_SCHEDULED, 0L)

    fun setTestAlarmScheduledAt(context: Context, epochMs: Long) {
        prefs(context).edit().putLong(KEY_TEST_ALARM_SCHEDULED, epochMs).apply()
    }

    /** When a scheduled test alarm actually reached the receiver (epoch ms, 0 = never). */
    fun testAlarmDeliveredAt(context: Context): Long =
        prefs(context).getLong(KEY_TEST_ALARM_DELIVERED, 0L)

    fun setTestAlarmDeliveredAt(context: Context, epochMs: Long) {
        prefs(context).edit().putLong(KEY_TEST_ALARM_DELIVERED, epochMs).apply()
    }

    /** First onboarding completion after this install, used for deferred guidance only. */
    fun onboardingCompletedAt(context: Context): Long =
        prefs(context).getLong(KEY_ONBOARDING_COMPLETED_AT, 0L)

    fun setOnboardingCompletedAt(context: Context, epochMs: Long) {
        prefs(context).edit().putLong(KEY_ONBOARDING_COMPLETED_AT, epochMs).apply()
    }

    /**
     * Android shows the POST_NOTIFICATIONS dialog once per install. After the
     * first request, a still-missing permission must deep-link to app settings
     * instead of launching a request that can silently do nothing.
     */
    fun notificationPromptRequested(context: Context): Boolean =
        prefs(context).getBoolean(KEY_NOTIFICATION_PROMPT_REQUESTED, false)

    fun setNotificationPromptRequested(context: Context, requested: Boolean) {
        prefs(context).edit().putBoolean(KEY_NOTIFICATION_PROMPT_REQUESTED, requested).apply()
    }

    fun fullScreenPromptShown(context: Context): Boolean =
        prefs(context).getBoolean(KEY_FULL_SCREEN_PROMPT_SHOWN, false)

    fun setFullScreenPromptShown(context: Context, shown: Boolean) {
        prefs(context).edit().putBoolean(KEY_FULL_SCREEN_PROMPT_SHOWN, shown).apply()
    }

    fun batteryPromptShown(context: Context): Boolean =
        prefs(context).getBoolean(KEY_BATTERY_PROMPT_SHOWN, false)

    fun setBatteryPromptShown(context: Context, shown: Boolean) {
        prefs(context).edit().putBoolean(KEY_BATTERY_PROMPT_SHOWN, shown).apply()
    }

    /** The switch that asked for usage access, resolved on the return trip only. */
    fun pendingUsageAccessTarget(context: Context): String? =
        prefs(context).getString(KEY_PENDING_USAGE_ACCESS_TARGET, null)

    fun pendingUsageAccessReturning(context: Context): Boolean =
        prefs(context).getBoolean(KEY_PENDING_USAGE_ACCESS_RETURNING, false)

    fun setPendingUsageAccessTarget(context: Context, target: String?) {
        prefs(context).edit()
            .putString(KEY_PENDING_USAGE_ACCESS_TARGET, target)
            .putBoolean(KEY_PENDING_USAGE_ACCESS_RETURNING, target != null)
            .apply()
    }

    fun clearPendingUsageAccess(context: Context) {
        prefs(context).edit()
            .remove(KEY_PENDING_USAGE_ACCESS_TARGET)
            .putBoolean(KEY_PENDING_USAGE_ACCESS_RETURNING, false)
            .apply()
    }

    fun setPendingUsageAccessReturning(context: Context, returning: Boolean) {
        prefs(context).edit()
            .putBoolean(KEY_PENDING_USAGE_ACCESS_RETURNING, returning)
            .apply()
    }
}
