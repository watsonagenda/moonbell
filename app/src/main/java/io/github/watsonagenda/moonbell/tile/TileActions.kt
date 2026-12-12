package io.github.watsonagenda.moonbell.tile

/**
 * What one tap on the Quick Settings tile should do, derived only from the two
 * facts the tile can observe. Pure, so the rule is unit-testable without
 * Android.
 */
internal enum class TileAction { OPEN_APP, START_RAIN, STOP_RAIN }

internal object TileActions {

    fun decide(windDownAvailable: Boolean, rainPlaying: Boolean): TileAction = when {
        rainPlaying -> TileAction.STOP_RAIN
        windDownAvailable -> TileAction.START_RAIN
        else -> TileAction.OPEN_APP
    }
}
