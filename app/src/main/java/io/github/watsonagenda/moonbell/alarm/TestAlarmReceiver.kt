package io.github.watsonagenda.moonbell.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import io.github.watsonagenda.moonbell.data.Diagnostics
import io.github.watsonagenda.moonbell.data.RuntimePrefs
import io.github.watsonagenda.moonbell.notify.MoonbellNotifications

private const val TEST_ALARM_DELIVERY_TIMEOUT_MS = 90_000L

class TestAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val scheduledAt = intent?.getLongExtra(EXTRA_SCHEDULED_AT_MS, 0L) ?: 0L
        val now = System.currentTimeMillis()
        if (!ReliabilityTest.isDeliveryFresh(scheduledAt, now)) {
            Diagnostics.log(context, "Health", "test alarm expired")
            return
        }
        Diagnostics.log(context, "Health", "test alarm fired")
        // The receipt is what makes the reliability self-check verifiable: on ROMs
        // that silently drop scheduled work the alarm never arrives and this stays
        // unset, so the UI can report a silent miss instead of "scheduled".
        RuntimePrefs.setTestAlarmDeliveredAt(context, now)
        MoonbellNotifications.showTest(context)
    }

    companion object {
        const val EXTRA_SCHEDULED_AT_MS = "scheduled_at_ms"
    }
}

object ReliabilityTest {
    private const val REQUEST_CODE = 901

    /** Schedules a real exact alarm in ~10s; false means exact alarms are not available. */
    fun schedule(context: Context): Boolean {
        val manager = context.getSystemService(AlarmManager::class.java)
        // Stamped on success below; a later receiver call turns it into a receipt.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !manager.canScheduleExactAlarms()) {
            return false
        }
        val scheduledAt = System.currentTimeMillis()
        val pending = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, TestAlarmReceiver::class.java).apply {
                putExtra(TestAlarmReceiver.EXTRA_SCHEDULED_AT_MS, scheduledAt)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return try {
            manager.setExactAndAllowWhileIdle(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                SystemClock.elapsedRealtime() + 10_000L,
                pending,
            )
            Diagnostics.log(context, "Health", "test alarm scheduled")
            RuntimePrefs.setTestAlarmScheduledAt(context, scheduledAt)
            true
        } catch (error: Exception) {
            Diagnostics.log(context, "Health", "test alarm failed ${error.message}")
            false
        }
    }

    /**
     * Outcome of the last test alarm, from the user's point of view:
     * nothing pending, still waiting, delivered, or scheduled-but-dropped.
     */
    enum class Status { IDLE, PENDING, DELIVERED, DROPPED }

    /** Reads the receipt written by [TestAlarmReceiver] against the request time. */
    fun status(context: Context): Status =
        status(
            scheduledAt = RuntimePrefs.testAlarmScheduledAt(context),
            deliveredAt = RuntimePrefs.testAlarmDeliveredAt(context),
            nowMs = System.currentTimeMillis(),
        )

    internal fun status(scheduledAt: Long, deliveredAt: Long, nowMs: Long): Status {
        if (scheduledAt <= 0L) return Status.IDLE
        if (deliveredAt >= scheduledAt && isDeliveryFresh(scheduledAt, deliveredAt)) {
            return Status.DELIVERED
        }
        return if (isDeliveryFresh(scheduledAt, nowMs)) Status.PENDING else Status.DROPPED
    }

    internal fun isDeliveryFresh(scheduledAt: Long, nowMs: Long): Boolean =
        scheduledAt > 0L && nowMs - scheduledAt < TEST_ALARM_DELIVERY_TIMEOUT_MS
}
