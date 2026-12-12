package io.github.watsonagenda.moonbell.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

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

    fun record(context: Context, event: String, detail: String) {
        val prefs = prefs(context)
        val raw = prefs.getString(KEY_EVENTS, "[]") ?: "[]"
        val array = JSONArray(raw)
        array.put(
            JSONObject()
                .put("t", System.currentTimeMillis())
                .put("e", event)
                .put("d", detail),
        )
        while (array.length() > MAX_EVENTS) {
            array.remove(0)
        }
        prefs.edit().putString(KEY_EVENTS, array.toString()).apply()
    }

    fun events(context: Context): List<AuditEntry> {
        val prefs = prefs(context)
        val raw = prefs.getString(KEY_EVENTS, "[]") ?: "[]"
        val array = JSONArray(raw)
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

    /** One compact text line per event, newest first — pasted into diagnostics. */
    fun bundleText(context: Context): String =
        events(context).joinToString("\n") { entry ->
            "${java.time.Instant.ofEpochMilli(entry.timestampMs)} ${entry.event} ${entry.detail}"
        }

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

data class AuditEntry(
    val timestampMs: Long,
    val event: String,
    val detail: String,
) {
    fun at(): java.time.ZonedDateTime =
        java.time.Instant.ofEpochMilli(timestampMs).atZone(java.time.ZoneId.systemDefault())
}
