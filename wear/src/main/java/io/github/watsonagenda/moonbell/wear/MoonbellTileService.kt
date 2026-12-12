package io.github.watsonagenda.moonbell.wear

import android.content.Context
import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.TimelineBuilders.Timeline
import androidx.wear.protolayout.layout.column
import androidx.wear.protolayout.modifiers.clickable
import androidx.wear.protolayout.material3.MaterialScope
import androidx.wear.protolayout.material3.Typography.BODY_MEDIUM
import androidx.wear.protolayout.material3.Typography.DISPLAY_SMALL
import androidx.wear.protolayout.material3.Typography.LABEL_MEDIUM
import androidx.wear.protolayout.material3.primaryLayout
import androidx.wear.protolayout.material3.text
import androidx.wear.protolayout.types.layoutString
import androidx.wear.tiles.EventBuilders
import androidx.wear.tiles.Material3TileService
import androidx.wear.tiles.RequestBuilders.TileRequest
import androidx.wear.tiles.TileBuilders.Tile
import androidx.wear.tiles.TileService
import androidx.wear.tiles.tile
import androidx.wear.protolayout.DimensionBuilders.expand
import com.google.common.util.concurrent.ListenableFuture
import kotlin.time.Duration.Companion.seconds

class MoonbellTileService : Material3TileService() {
    override suspend fun MaterialScope.tileResponse(requestParams: TileRequest): Tile {
        val context = this@MoonbellTileService
        val state = WearStateStore.load(context)
        val bedtime = state.bedtime.ifBlank { "--:--" }
        val next = when {
            state.acked && state.cumulativeNights > 0 ->
                context.getString(R.string.tile_acked_streak, state.cumulativeNights)
            state.acked -> context.getString(R.string.tile_acked)
            state.nextTitle.isNotBlank() -> state.nextTitle
            else -> context.getString(R.string.tile_open_sync)
        }
        val openApp = clickable(
            ActionBuilders.LaunchAction.Builder()
                .setAndroidActivity(
                    ActionBuilders.AndroidActivity.Builder()
                        .setPackageName(packageName)
                        .setClassName(WearMainActivity::class.java.name)
                        .build(),
                )
                .build(),
        )
        val layout = primaryLayout(
            titleSlot = {
                text(context.getString(R.string.tile_title).layoutString, typography = LABEL_MEDIUM)
            },
            onClick = openApp,
            mainSlot = {
                column(
                    text(bedtime.layoutString, typography = DISPLAY_SMALL),
                    text(next.layoutString, typography = BODY_MEDIUM),
                    width = expand(),
                )
            },
        )
        return tile(
            Timeline.fromLayoutElement(layout),
            freshness = if (state.hasData) 60.seconds else 0.seconds,
        )
    }

    override fun onTileAddEvent(requestParams: EventBuilders.TileAddEvent) {
        super.onTileAddEvent(requestParams)
        WearMessenger.requestState(this)
    }

    override fun onRecentInteractionEventsAsync(
        events: List<EventBuilders.TileInteractionEvent>,
    ): ListenableFuture<Void> {
        if (events.any { it.eventType == EventBuilders.TileInteractionEvent.ENTER }) {
            WearMessenger.requestState(this)
        }
        return super.onRecentInteractionEventsAsync(events)
    }

    companion object {
        fun requestUpdate(context: Context) {
            runCatching {
                TileService.getUpdater(context).requestUpdate(MoonbellTileService::class.java)
            }
        }
    }
}
