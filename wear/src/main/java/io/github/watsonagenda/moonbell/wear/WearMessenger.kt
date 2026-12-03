package io.github.watsonagenda.moonbell.wear

import android.content.Context
import com.google.android.gms.wearable.Wearable

/**
 * Messages only ever travel to nearby (Bluetooth) nodes. The watch never opens a
 * socket and the phone never gains an internet permission: Google Play services
 * moves these tiny payloads over the paired connection.
 */
object WearMessenger {
    const val PATH_STATE = "/moonbell/state"
    const val PATH_REQUEST_STATE = "/moonbell/request_state"
    const val PATH_CONFIRM_IN_BED = "/moonbell/confirm_in_bed"

    fun requestState(context: Context) {
        if (!gmsAvailable(context)) return
        runCatching {
            Wearable.getNodeClient(context).connectedNodes
                .addOnSuccessListener { nodes ->
                    nodes.filter { it.isNearby }.forEach { node ->
                        runCatching {
                            Wearable.getMessageClient(context)
                                .sendMessage(node.id, PATH_REQUEST_STATE, ByteArray(0))
                        }
                    }
                }
        }
    }

    /** Sends the confirmation to every nearby phone and reports how many accepted it. */
    fun confirmInBed(context: Context, onResult: (Int) -> Unit) {
        if (!gmsAvailable(context)) {
            onResult(0)
            return
        }
        runCatching {
            Wearable.getNodeClient(context).connectedNodes
                .addOnSuccessListener { nodes ->
                    val nearby = nodes.filter { it.isNearby }
                    if (nearby.isEmpty()) {
                        onResult(0)
                        return@addOnSuccessListener
                    }
                    var remaining = nearby.size
                    var sent = 0
                    nearby.forEach { node ->
                        Wearable.getMessageClient(context)
                            .sendMessage(node.id, PATH_CONFIRM_IN_BED, ByteArray(0))
                            .addOnSuccessListener { sent += 1 }
                            .addOnCompleteListener {
                                remaining -= 1
                                if (remaining == 0) onResult(sent)
                            }
                    }
                }
                .addOnFailureListener { onResult(0) }
        }.onFailure { onResult(0) }
    }

    private fun gmsAvailable(context: Context): Boolean = runCatching {
        context.packageManager.getPackageInfo("com.google.android.gms", 0)
        true
    }.getOrDefault(false)
}
