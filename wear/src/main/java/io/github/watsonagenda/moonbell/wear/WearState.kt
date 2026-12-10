package io.github.watsonagenda.moonbell.wear

import android.content.ComponentName
import android.content.Context
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester
import com.google.android.gms.wearable.DataMap

/** The last snapshot the phone pushed over the Wear Data Layer. */
data class WearState(
    val bedtime: String = "",
    val bedtimeEpochMs: Long = 0L,
    val nextTitle: String = "",
    val nextTime: String = "",
    val windDownStartEpochMs: Long = 0L,
    val acked: Boolean = false,
    val strict: Boolean = true,
    val cumulativeNights: Int = 0,
    val updatedAt: Long = 0L,
) {
    val hasData: Boolean get() = updatedAt > 0L
}

object WearStateStore {
    private const val PREFS = "moonbell_wear_state"
    private const val KEY_BEDTIME = "bedtime"
    private const val KEY_BEDTIME_AT = "bedtime_at"
    private const val KEY_NEXT_TITLE = "next_title"
    private const val KEY_NEXT_TIME = "next_time"
    private const val KEY_WIND_DOWN_START_AT = "wind_down_start_at"
    private const val KEY_ACKED = "acked"
    private const val KEY_STRICT = "strict"
    private const val KEY_STREAK = "streak"
    private const val KEY_UPDATED_AT = "updated_at"

    fun save(context: Context, data: DataMap) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_BEDTIME, data.getString("bedtime", ""))
            .putLong(KEY_BEDTIME_AT, data.getLong("bedtimeEpochMs", 0L))
            .putString(KEY_NEXT_TITLE, data.getString("nextTitle", ""))
            .putString(KEY_NEXT_TIME, data.getString("nextTime", ""))
            .putLong(KEY_WIND_DOWN_START_AT, data.getLong("windDownStartEpochMs", 0L))
            .putBoolean(KEY_ACKED, data.getBoolean("acked", false))
            .putBoolean(KEY_STRICT, data.getBoolean("strict", true))
            .putInt(KEY_STREAK, data.getInt("streak", 0))
            .putLong(KEY_UPDATED_AT, data.getLong("updatedAt", 0L))
            .apply()
        MoonbellTileService.requestUpdate(context)
        requestComplicationUpdate(context)
    }

    fun load(context: Context): WearState {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return WearState(
            bedtime = prefs.getString(KEY_BEDTIME, "").orEmpty(),
            bedtimeEpochMs = prefs.getLong(KEY_BEDTIME_AT, 0L),
            nextTitle = prefs.getString(KEY_NEXT_TITLE, "").orEmpty(),
            nextTime = prefs.getString(KEY_NEXT_TIME, "").orEmpty(),
            windDownStartEpochMs = prefs.getLong(KEY_WIND_DOWN_START_AT, 0L),
            acked = prefs.getBoolean(KEY_ACKED, false),
            strict = prefs.getBoolean(KEY_STRICT, true),
            cumulativeNights = prefs.getInt(KEY_STREAK, 0),
            updatedAt = prefs.getLong(KEY_UPDATED_AT, 0L),
        )
    }

    private fun requestComplicationUpdate(context: Context) {
        runCatching {
            ComplicationDataSourceUpdateRequester.create(
                context,
                ComponentName(context, MoonbellComplicationService::class.java),
            ).requestUpdateAll()
        }
    }
}
