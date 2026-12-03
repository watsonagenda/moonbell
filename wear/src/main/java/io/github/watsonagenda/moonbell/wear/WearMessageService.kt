package io.github.watsonagenda.moonbell.wear

import com.google.android.gms.wearable.DataMap
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService

class WearMessageService : WearableListenerService() {
    override fun onMessageReceived(event: MessageEvent) {
        if (event.path == WearMessenger.PATH_STATE) {
            runCatching { WearStateStore.save(this, DataMap.fromByteArray(event.data)) }
        }
    }
}
