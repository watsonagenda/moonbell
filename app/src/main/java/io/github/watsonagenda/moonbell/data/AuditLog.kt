package io.github.watsonagenda.moonbell.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Local, opt-out-of-nothing audit trail for the reminder chain: every step
 * alarm that fires, every acknowledgement and every schedule change is
 * appended to a small ring buffer in SharedPreferences. No network, no
 * telemetry — the log exists so the reliability screen can show, the morning
 * after, whether last night's chain actually ran, instead of failing silently.
 */
object AuditLog {

    private const val PREFS = "moonbell_audit"
    private const val KEY_EVENTS = "events"
    private const val MAX_EVENTS = 60

    const val EVENT_STEP_FIRED = "step_fired"
    const val EVENT_ACK = "ack"
    const val EVENT_SCHEDULED = "scheduled"

    fun record(context: Context, event: String, detail: String) {
        prefs(context).edit().apply {
            val array = JSONArray(getString(KEY_EVENTS, "[]"))
            val entry = JSONObject()
                .put("t", System.currentTimeMillis())
                .put("e", event)
                .put("d", detail)
            array.put(entry)
            while (array.length() > MAX_EVENTS) {
                array.remove(0)
            }
            putString(KEY_EVENTS, array.toString())
        }.apply()
    }

    fun events(context: Context): List<AuditEntry> {
        val array = JSONArray(getString(prefs(context), KEY_EVENTS))
        val result = mutableListOf<AuditEntry>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val time = obj.optLong("t", 0L)
            val event = obj.optString("e", "")
            if (time <= 0L || event.isEmpty()) continue
            result.add(AuditEntry(time, event, obj.optString("d", "")))
        }
        return result.sortedByDescending { it.timestampMs }
    }

    /** The most recent step-alarm firing, or null when none was recorded. */
    fun lastStepFired(context: Context): AuditEntry? =
        events(context).firstOrNull { it.event == EVENT_STEP_FIRED }

    private fun getString(prefs: SharedPreferences, key: String): String =
        prefs.getString(key, "[]") ?: "[]"

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

data class AuditEntry(
    val timestampMs: Long,
    val event: String,
    val detail: String,
) {
    fun at(zone: ZoneId = ZoneId.systemDefault()): ZonedDateTime =
        Instant.ofEpochMilli(timestampMs).atZone(zone)
}
