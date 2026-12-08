package io.github.watsonagenda.moonbell.data

import android.content.Context
import android.provider.Settings
import io.github.watsonagenda.moonbell.domain.WarmScreenGate

/**
 * Reads the system's night-display state for the v2.11 warm-screen reminder.
 * AOSP night light stores `night_display_activated` (1 = on) and
 * `night_display_auto_mode` (>0 = scheduled); OEM eye-comfort modes that do not
 * expose these keys report [WarmScreenGate.NightModeState.UNKNOWN] and the
 * reminder degrades to a gentle nightly suggestion. Read-only — Settings.Secure
 * reads need no permission.
 */
object ScreenComfort {

    fun state(context: Context): WarmScreenGate.NightModeState {
        val resolver = context.contentResolver
        return try {
            val activated = Settings.Secure.getInt(resolver, "night_display_activated", -1)
            val auto = Settings.Secure.getInt(resolver, "night_display_auto_mode", -1)
            when {
                activated == 1 -> WarmScreenGate.NightModeState.ON
                auto > 0 -> WarmScreenGate.NightModeState.AUTO
                activated == 0 || auto == 0 -> WarmScreenGate.NightModeState.OFF
                else -> WarmScreenGate.NightModeState.UNKNOWN
            }
        } catch (_: Exception) {
            WarmScreenGate.NightModeState.UNKNOWN
        }
    }
}
