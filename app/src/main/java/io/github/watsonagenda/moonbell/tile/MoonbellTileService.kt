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
import io.github.watsonagenda.moonbell.alarm.ReminderScheduler
import io.github.watsonagenda.moonbell.audio.WindDownAudioService
import io.github.watsonagenda.moonbell.data.AppLanguage
import io.github.watsonagenda.moonbell.ui.MainUiState
import io.github.watsonagenda.moonbell.ui.MoonbellFormat
import io.github.watsonagenda.moonbell.ui.buildMainUiState
import java.time.ZonedDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Quick Settings tile: the bedtime countdown without opening the app, plus the
 * wind-down rain toggle. Inside the wind-down window a tap starts the local
 * rain and a second tap stops it; at any other time it still opens Moonbell.
 * The system calls [onStartListening] whenever the panel is expanded, so the
 * tile always re-reads the current plan instead of caching a stale time.
 */
class MoonbellTileService : TileService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var rainJob: Job? = null
    private var ui: MainUiState? = null
    @Volatile private var rainPlaying = false

    override fun onStartListening() {
        super.onStartListening()
        scope.launch {
            rainPlaying = WindDownAudioService.playing.value
            rainJob?.cancel()
            rainJob = scope.launch {
                WindDownAudioService.playing.collect { playing ->
                    rainPlaying = playing
                    renderTile()
                }
            }
            val app = applicationContext as? MoonbellApp ?: return@launch
            val settings = withContext(Dispatchers.IO) {
                app.container.settingsRepository.settingsSnapshot()
            }
            ui = buildMainUiState(settings, ZonedDateTime.now())
            renderTile()
        }
    }

    private val windDownAvailable: Boolean
        get() {
            val state = ui ?: return false
            return state.settings.windDownAudioEnabled && !state.acked &&
                state.minutesToBedtime <= ReminderScheduler.CAPSULE_LEAD_MINUTES
        }

    private fun renderTile() {
        val tile = qsTile ?: return
        val state = ui ?: return
        val strings = AppLanguage.wrap(this)
        val action = TileActions.decide(windDownAvailable, rainPlaying)

        tile.label = strings.getString(R.string.app_name)
        tile.icon = Icon.createWithResource(this, R.drawable.ic_tile)
        tile.state = when {
            action == TileAction.STOP_RAIN -> Tile.STATE_ACTIVE
            action == TileAction.START_RAIN -> Tile.STATE_ACTIVE
            state.acked -> Tile.STATE_INACTIVE
            state.pastBedtime || state.minutesToBedtime <= 180 -> Tile.STATE_ACTIVE
            else -> Tile.STATE_INACTIVE
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when {
                action == TileAction.STOP_RAIN ->
                    strings.getString(R.string.tile_rain_playing)
                action == TileAction.START_RAIN ->
                    strings.getString(R.string.tile_rain_start)
                state.acked -> strings.getString(R.string.tile_acked)
                state.pastBedtime -> strings.getString(R.string.tile_past)
                else -> strings.getString(
                    R.string.tile_countdown,
                    MoonbellFormat.minutesText(strings, state.minutesToBedtime),
                )
            }
        }
        tile.updateTile()
    }

    override fun onClick() {
        when (TileActions.decide(windDownAvailable, rainPlaying)) {
            TileAction.STOP_RAIN -> WindDownAudioService.stop(this)
            TileAction.START_RAIN -> WindDownAudioService.start(this)
            TileAction.OPEN_APP -> openApp()
        }
    }

    private fun openApp() {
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
        rainJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }
}
