package io.github.watsonagenda.moonbell.wear

import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import io.github.watsonagenda.moonbell.MoonbellApp
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

class WearBridgeService : WearableListenerService() {
    override fun onMessageReceived(event: MessageEvent) {
        val app = applicationContext as? MoonbellApp ?: return
        when (event.path) {
            WearSync.PATH_REQUEST_STATE -> {
                if (!WearSync.isNearbyNode(this, event.sourceNodeId)) return
                app.appScope.launch {
                    WearSync.pushStateToNode(this@WearBridgeService, event.sourceNodeId)
                }
            }

            WearSync.PATH_CONFIRM_IN_BED -> {
                if (!WearSync.isNearbyNode(this, event.sourceNodeId)) return
                runBlocking { WearSync.acknowledgeFromWatch(this@WearBridgeService) }
            }
        }
    }
}
