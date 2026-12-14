package io.github.watsonagenda.moonbell.wear

import android.content.Context
import io.github.watsonagenda.moonbell.data.MoonbellSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The F-Droid half of the watch companion: there is no watch companion here.
 * Google Play services is not a free dependency, so the foss build drops both the
 * library and the bridge service that would have spoken to it. Everything else
 * stays — reminders, escalation, backup, insights — and this no-op keeps every
 * caller compiling with no Wear Data Layer type left on the classpath.
 */
object SurfacePush {
    /** False here: the foss build ships no Wear Data Layer bridge. */
    val watchCompanionAvailable: Boolean = false

    suspend fun toWatch(context: Context, settings: MoonbellSettings? = null) {
        // No watch to push to.
    }

    fun launch(scope: CoroutineScope, context: Context, settings: MoonbellSettings? = null) {
        // Nothing to launch.
    }
}
