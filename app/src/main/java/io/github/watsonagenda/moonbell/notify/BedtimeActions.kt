package io.github.watsonagenda.moonbell.notify

import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.updateAll
import io.github.watsonagenda.moonbell.BedtimeActivity
import io.github.watsonagenda.moonbell.MoonbellApp
import io.github.watsonagenda.moonbell.audio.WindDownAudioService
import io.github.watsonagenda.moonbell.data.Diagnostics
import io.github.watsonagenda.moonbell.data.AuditLog
import io.github.watsonagenda.moonbell.domain.SleepPlanEngine
import io.github.watsonagenda.moonbell.wear.SurfacePush
import io.github.watsonagenda.moonbell.widget.MoonbellWidget
import java.time.LocalDate
import java.time.ZonedDateTime

/**
 * One acknowledgement path shared by the app, notifications, the widget, the
 * Quick Settings tile shortcut and the watch. Keeping it in one place means
 * every entry point stops the same things and refreshes the same surfaces.
 */
object BedtimeActions {

    suspend fun acknowledge(context: Context, source: String, night: LocalDate? = null): Boolean {
        val app = context.applicationContext as? MoonbellApp ?: return false
        val settings = app.container.settingsRepository.settingsSnapshot()
        val targetNight = night ?: SleepPlanEngine.currentNight(ZonedDateTime.now(), settings.bedtime)
        val accepted = app.container.settingsRepository.acknowledgeBedtime(targetNight)
        if (!accepted) {
            Diagnostics.log(context, "AckRejected", "$source night=$targetNight")
            return false
        }
        Diagnostics.log(context, "Ack", "$source night=$targetNight")
        AuditLog.record(context, AuditLog.EVENT_ACK, source, targetNight.toEpochDay())
        MoonbellNotifications.cancelAll(context)
        app.container.reminderScheduler.cancelEscalations(targetNight)
        WindDownAudioService.stop(context)
        context.sendBroadcast(
            Intent(BedtimeActivity.ACTION_CLOSE_BEDTIME).setPackage(context.packageName),
        )
        runCatching { MoonbellWidget().updateAll(context) }
        runCatching { SurfacePush.toWatch(context) }
        return true
    }
}
