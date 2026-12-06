package io.github.watsonagenda.moonbell.wear

import android.app.PendingIntent
import android.content.Intent
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationText
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.RangedValueComplicationData
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService

/**
 * Watch-face complications backed by the last state the phone pushed. Short text
 * shows the lights-out countdown; watch faces that support ranged values get a
 * wind-down progress ring instead. Everything is computed from the locally stored
 * snapshot — no network, no phone round-trip on every tick.
 */
class MoonbellComplicationService : SuspendingComplicationDataSourceService() {

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? =
        when (request.complicationType) {
            ComplicationType.SHORT_TEXT -> shortText(WearStateStore.load(this))
            ComplicationType.RANGED_VALUE -> rangedValue(WearStateStore.load(this))
            else -> null
        }

    override fun getPreviewData(type: ComplicationType): ComplicationData? = when (type) {
        ComplicationType.SHORT_TEXT -> shortText(previewState())
        ComplicationType.RANGED_VALUE -> rangedValue(previewState())
        else -> null
    }

    private fun shortText(state: WearState): ComplicationData {
        val now = System.currentTimeMillis()
        val label = labelFor(state, now)
        val value = valueFor(state, now)
        return ShortTextComplicationData.Builder(
            text = text(value),
            contentDescription = text("$label $value"),
        )
            .setTitle(text(label))
            .setTapAction(openApp())
            .build()
    }

    private fun rangedValue(state: WearState): ComplicationData {
        val now = System.currentTimeMillis()
        val bedtime = state.bedtimeEpochMs
        val start = state.windDownStartEpochMs
        val percent = if (
            state.acked || bedtime <= 0L || start <= 0L || bedtime <= start
        ) {
            if (state.acked) 100f else 0f
        } else {
            (((now - start).toFloat() / (bedtime - start).toFloat()) * 100f)
                .coerceIn(0f, 100f)
        }
        val label = labelFor(state, now)
        val value = valueFor(state, now)
        return RangedValueComplicationData.Builder(
            value = percent,
            min = 0f,
            max = 100f,
            contentDescription = text("$label $value"),
        )
            .setValueType(RangedValueComplicationData.TYPE_PERCENTAGE)
            .setTitle(text(label))
            .setText(text(value))
            .setTapAction(openApp())
            .build()
    }

    private fun labelFor(state: WearState, now: Long): String = when {
        state.acked -> getString(R.string.complication_label_acked)
        !state.hasData || state.bedtimeEpochMs <= 0L -> getString(R.string.complication_label_app)
        state.bedtimeEpochMs <= now -> getString(R.string.complication_label_passed)
        else -> getString(R.string.complication_label_countdown)
    }

    private fun valueFor(state: WearState, now: Long): String {
        if (state.acked) return getString(R.string.complication_value_goodnight)
        if (!state.hasData || state.bedtimeEpochMs <= 0L) return getString(R.string.complication_value_sync)
        val minutes = ((state.bedtimeEpochMs - now) / 60_000L).toInt()
        return if (minutes >= 0) {
            shortDuration(minutes)
        } else {
            getString(R.string.complication_value_over, shortDuration(-minutes))
        }
    }

    /** Complications get very little room: 3 h 5 m -> "3时5分". */
    private fun shortDuration(minutes: Int): String {
        val hours = minutes / 60
        val rest = minutes % 60
        return when {
            hours > 0 && rest > 0 -> getString(R.string.complication_duration_hm, hours, rest)
            hours > 0 -> getString(R.string.complication_duration_h, hours)
            else -> getString(R.string.complication_duration_m, rest)
        }
    }

    private fun text(value: String): ComplicationText = PlainComplicationText.Builder(value).build()

    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        this,
        0,
        Intent(this, WearMainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun previewState(): WearState {
        val now = System.currentTimeMillis()
        return WearState(
            bedtime = "21:30",
            bedtimeEpochMs = now + 135 * 60_000L,
            nextTitle = getString(R.string.complication_preview_next),
            nextTime = "20:15",
            windDownStartEpochMs = now - 45 * 60_000L,
            updatedAt = now,
        )
    }
}
