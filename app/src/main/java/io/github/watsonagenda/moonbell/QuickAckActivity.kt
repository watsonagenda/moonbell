package io.github.watsonagenda.moonbell

import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import io.github.watsonagenda.moonbell.data.AppLanguage
import io.github.watsonagenda.moonbell.notify.BedtimeActions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Invisible activity behind the "I'm in bed" launcher shortcut. It records the
 * same acknowledgement as the in-app button and disappears immediately.
 */
class QuickAckActivity : ComponentActivity() {

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(AppLanguage.wrap(base))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        scope.launch {
            try {
                val recorded = BedtimeActions.acknowledge(this@QuickAckActivity, "shortcut")
                Toast.makeText(
                    this@QuickAckActivity,
                    if (recorded) R.string.shortcut_ack_done else R.string.shortcut_ack_too_early,
                    Toast.LENGTH_SHORT,
                ).show()
            } finally {
                finish()
            }
        }
    }
}
