package io.github.watsonagenda.moonbell

import android.content.Context
import io.github.watsonagenda.moonbell.data.AppLanguage
import io.github.watsonagenda.moonbell.ui.screens.DayCareRestScreen
import io.github.watsonagenda.moonbell.ui.theme.MoonbellTheme
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

/** The quiet end of a daytime eye-care nudge: one 20-second task, one exit. */
class DayCareRestActivity : ComponentActivity() {

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(AppLanguage.wrap(base))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            MoonbellTheme {
                DayCareRestScreen(
                    onDone = {
                        io.github.watsonagenda.moonbell.notify.MoonbellNotifications
                            .cancelEyeCare(this)
                        finish()
                    },
                )
            }
        }
    }
}
