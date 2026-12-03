package io.github.watsonagenda.moonbell.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import io.github.watsonagenda.moonbell.data.Diagnostics
import io.github.watsonagenda.moonbell.notify.MoonbellNotifications

class TestAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        Diagnostics.log(context, "Health", "test alarm fired")
        MoonbellNotifications.showTest(context)
    }
}

object ReliabilityTest {
    private const val REQUEST_CODE = 901

    /** Schedules a real exact alarm in ~10s; false means exact alarms are not available. */
    fun schedule(context: Context): Boolean {
        val manager = context.getSystemService(AlarmManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !manager.canScheduleExactAlarms()) {
            return false
        }
        val pending = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, TestAlarmReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return try {
            manager.setExactAndAllowWhileIdle(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                SystemClock.elapsedRealtime() + 10_000L,
                pending,
            )
            Diagnostics.log(context, "Health", "test alarm scheduled")
            true
        } catch (error: Exception) {
            Diagnostics.log(context, "Health", "test alarm failed ${error.message}")
            false
        }
    }
}
