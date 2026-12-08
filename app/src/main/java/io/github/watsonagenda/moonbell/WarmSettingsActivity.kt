package io.github.watsonagenda.moonbell

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast

/**
 * v2.11: the warm-screen notification's settings shortcut. A transparent
 * trampoline so a tap always opens something — display settings when the ROM
 * has them, the top-level settings otherwise, and a toast when neither
 * resolves. Mirrors the pull-back page's fallback (some OEMs drop
 * ACTION_DISPLAY_SETTINGS, and a notification action cannot check for that
 * itself).
 */
class WarmSettingsActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val opened = runCatching {
            startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS))
        }.isSuccess || runCatching {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }.isSuccess
        if (!opened) {
            Toast.makeText(this, R.string.pull_back_eye_failed, Toast.LENGTH_SHORT).show()
        }
        finish()
    }
}
