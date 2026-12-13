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
}
