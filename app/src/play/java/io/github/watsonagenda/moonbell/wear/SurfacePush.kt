package io.github.watsonagenda.moonbell.wear

import android.content.Context
import io.github.watsonagenda.moonbell.data.MoonbellSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The Google-Play-services half of the watch companion. The two build flavors each
 * provide this entry point so the shared callers never import a Wear Data Layer
 * type themselves; without that seam the foss variant would stop compiling the
 * moment the wearable dependency left its classpath.
 */
object SurfacePush {
    /** True in the variants that ship the Wear Data Layer bridge. */
    val watchCompanionAvailable: Boolean = true

    suspend fun toWatch(context: Context, settings: MoonbellSettings? = null) {
        WearSync.pushState(context, settings)
    }

    fun launch(scope: CoroutineScope, context: Context, settings: MoonbellSettings? = null) {
        scope.launch { toWatch(context, settings) }
    }
}
