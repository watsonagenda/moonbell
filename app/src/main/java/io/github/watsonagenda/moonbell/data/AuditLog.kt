package io.github.watsonagenda.moonbell.data

import android.content.Context
import android.content.SharedPreferences
import io.github.watsonagenda.moonbell.domain.SleepPlanEngine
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
    // A 30-night soak window holds at most ~17 events a night (12 steps, the
    // acknowledgement, two late-night checks and their notifications), so 768
    // keeps the whole window plus headroom in one ring buffer.
    private const val MAX_EVENTS = 768

    const val EVENT_STEP_FIRED = "step_fired"
    const val EVENT_ACK = "ack"
    const val EVENT_LATE_NIGHT_CHECK = "late_night_check"
    const val EVENT_LATE_NIGHT_FIRED = "late_night_fired"

    /** Night-epoch-day key so an event never depends on the export-time bedtime. */
    private const val KEY_NIGHT = "n"

    /**
     * Appends one event. [nightEpochDay] is written when known so a later
     * export does not have to infer the night from a bedtime that may have
     * changed since.
     */
    fun record(context: Context, event: String, detail: String, nightEpochDay: Long?) {
        // Two receivers can write in the same window on the shared scope, and a
        // lost event is exactly the silent failure this log exists to surface,
        // so the read-modify-write runs under the same lock the diagnostics log
        // uses. The write is committed rather than applied, so a receiver that
        // finishes before the process dies leaves the event on disk.
        synchronized(prefs(context)) {
            val prefs = prefs(context)
            val raw = prefs.getString(KEY_EVENTS, "[]") ?: "[]"
            val array = JSONArray(raw)
            array.put(
                JSONObject()
                    .put("t", System.currentTimeMillis())
                    .apply { nightEpochDay?.let { put(KEY_NIGHT, it) } }
                    .put("e", event)
                    .put("d", detail),
            )
            while (array.length() > MAX_EVENTS) {
                array.remove(0)
            }
            prefs.edit().putString(KEY_EVENTS, array.toString()).commit()
        }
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
            result.add(
                AuditEntry(
                    timestampMs = time,
                    event = event,
                    detail = obj.optString("d", ""),
                    nightEpochDay = if (obj.has(KEY_NIGHT)) obj.optLong(KEY_NIGHT) else null,
                ),
            )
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
    val nightEpochDay: Long? = null,
) {
    fun at(): java.time.ZonedDateTime =
        java.time.Instant.ofEpochMilli(timestampMs).atZone(java.time.ZoneId.systemDefault())

    /**
     * The same instant resolved in an explicit [zone]. Callers that already
     * know the zone they are reporting in must use this, so one report never
     * mixes the export zone with the device's current one.
     */
    fun at(zone: java.time.ZoneId): java.time.ZonedDateTime =
        java.time.Instant.ofEpochMilli(timestampMs).atZone(zone)

    /**
     * The night this event belongs to. Events recorded before the night key
     * existed are mapped through the night-window rule using the bedtime in
     * effect now, which is the only inference available for them.
     */
    fun night(
        settings: MoonbellSettings,
        zone: java.time.ZoneId,
    ): java.time.LocalDate =
        nightEpochDay?.let { java.time.LocalDate.ofEpochDay(it) }
            ?: SleepPlanEngine.currentNight(
                java.time.Instant.ofEpochMilli(timestampMs).atZone(zone),
                settings.bedtime,
            )
}
