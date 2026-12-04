package io.github.watsonagenda.moonbell.tile

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import io.github.watsonagenda.moonbell.MainActivity
import io.github.watsonagenda.moonbell.MoonbellApp
import io.github.watsonagenda.moonbell.R
import io.github.watsonagenda.moonbell.data.AppLanguage
import io.github.watsonagenda.moonbell.ui.MoonbellFormat
import io.github.watsonagenda.moonbell.ui.buildMainUiState
import java.time.ZonedDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Quick Settings tile: the bedtime countdown without opening the app.
 * The system calls [onStartListening] whenever the panel is expanded, so the
 * tile always re-reads the current plan instead of caching a stale time.
 */
class MoonbellTileService : TileService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onStartListening() {
        super.onStartListening()
        scope.launch { refresh() }
    }

    private suspend fun refresh() {
        val tile = qsTile ?: return
        val app = applicationContext as? MoonbellApp ?: return
        val settings = withContext(Dispatchers.IO) {
            app.container.settingsRepository.settingsSnapshot()
        }
        val now = ZonedDateTime.now()
        val ui = buildMainUiState(settings, now)
        val strings = AppLanguage.wrap(this)

        tile.label = strings.getString(R.string.app_name)
        tile.icon = Icon.createWithResource(this, R.drawable.ic_tile)
        tile.state = when {
            ui.acked -> Tile.STATE_INACTIVE
            ui.pastBedtime || ui.minutesToBedtime <= 180 -> Tile.STATE_ACTIVE
            else -> Tile.STATE_INACTIVE
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when {
                ui.acked -> strings.getString(R.string.tile_acked)
                ui.pastBedtime -> strings.getString(R.string.tile_past)
                else -> strings.getString(
                    R.string.tile_countdown,
                    MoonbellFormat.minutesText(strings, ui.minutesToBedtime),
                )
            }
        }
        tile.updateTile()
    }

    override fun onClick() {
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pending = PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            startActivityAndCollapse(pending)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
