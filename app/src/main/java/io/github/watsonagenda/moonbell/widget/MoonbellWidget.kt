package io.github.watsonagenda.moonbell.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.action.clickable
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import io.github.watsonagenda.moonbell.BedtimeActivity
import io.github.watsonagenda.moonbell.MainActivity
import io.github.watsonagenda.moonbell.MoonbellApp
import io.github.watsonagenda.moonbell.R
import io.github.watsonagenda.moonbell.audio.WindDownAudioService
import io.github.watsonagenda.moonbell.data.AppLanguage
import io.github.watsonagenda.moonbell.domain.SleepPlanEngine
import io.github.watsonagenda.moonbell.domain.WindDownProtocol
import io.github.watsonagenda.moonbell.notify.MoonbellNotifications
import java.time.Duration
import java.time.ZonedDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MoonbellWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as MoonbellApp
        val settings = withContext(Dispatchers.IO) {
            app.container.settingsRepository.settingsSnapshot()
        }
        val localized = AppLanguage.wrap(context)
        val now = ZonedDateTime.now()
        val night = SleepPlanEngine.currentNight(now, settings.bedtime)
        val plan = SleepPlanEngine.planFor(
            nightOf = night,
            bedtime = settings.bedtime,
            zone = now.zone,
            specs = WindDownProtocol.steps,
            enabledKeys = WindDownProtocol.enabledKeys(settings.disabledStepKeys),
            offsetOverrides = settings.stepOffsets,
        )
        val next = plan.nextStep(now)
        val acked = settings.isAckedFor(night)
        val minutes = Duration.between(now, plan.bedtime).toMinutes()
        val snapshot = Snapshot(
            bedtime = io.github.watsonagenda.moonbell.ui.MoonbellFormat.time(localized, settings.bedtime),
            countdown = when {
                acked -> localized.getString(R.string.home_goodnight_title)
                minutes >= 0 -> localized.getString(
                    R.string.home_in,
                    io.github.watsonagenda.moonbell.ui.MoonbellFormat.minutesText(localized, minutes),
                )
                else -> localized.getString(R.string.home_lights_out_passed)
            },
            nextTitle = next?.let { localized.getString(it.spec.titleRes) }
                ?: localized.getString(R.string.wear_prepare_bed),
            nextTime = next?.let {
                io.github.watsonagenda.moonbell.ui.MoonbellFormat.time(localized, it.at.toLocalTime())
            }.orEmpty(),
            acked = acked,
        )
        provideContent { WidgetContent(snapshot) }
    }

    private data class Snapshot(
        val bedtime: String,
        val countdown: String,
        val nextTitle: String,
        val nextTime: String,
        val acked: Boolean,
    )

    @Composable
    private fun WidgetContent(snapshot: Snapshot) {
        val context = LocalContext.current
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ColorProvider(Color(0xFF0B0E1E)))
                .padding(14.dp)
                .clickable(actionStartActivity(Intent(context, MainActivity::class.java))),
            verticalAlignment = Alignment.Top,
            horizontalAlignment = Alignment.Start,
        ) {
            Text(
                text = "晚钟",
                style = TextStyle(
                    color = ColorProvider(Color(0xFFA9A5CC)),
                    fontSize = 10.sp,
                ),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = snapshot.bedtime,
                    style = TextStyle(
                        color = ColorProvider(Color(0xFFF5F3FF)),
                        fontSize = 27.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                Spacer(GlanceModifier.width(7.dp))
                Text(
                    text = "熄灯",
                    style = TextStyle(
                        color = ColorProvider(Color(0xFF6E6A93)),
                        fontSize = 9.sp,
                    ),
                )
            }
            Text(
                text = snapshot.countdown,
                style = TextStyle(
                    color = ColorProvider(if (snapshot.acked) Color(0xFF69E6B1) else Color(0xFFF7E8C2)),
                    fontSize = 11.sp,
                ),
            )
            Spacer(GlanceModifier.height(5.dp))
            Text(
                text = snapshot.nextTitle,
                style = TextStyle(
                    color = ColorProvider(Color(0xFFF5F3FF)),
                    fontSize = 12.sp,
                ),
                maxLines = 1,
            )
            if (!snapshot.acked) {
                Spacer(GlanceModifier.height(7.dp))
                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .height(30.dp)
                        .cornerRadius(15.dp)
                        .background(ColorProvider(Color(0xFF8B7CF6)))
                        .clickable(actionRunCallback<AckAction>()),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "我上床了",
                        style = TextStyle(
                            color = ColorProvider(Color(0xFF0B0A18)),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
            }
        }
    }
}

class MoonbellWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MoonbellWidget()
}

class AckAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val app = context.applicationContext as? MoonbellApp ?: return
        val settings = withContext(Dispatchers.IO) {
            app.container.settingsRepository.settingsSnapshot()
        }
        val night = SleepPlanEngine.currentNight(ZonedDateTime.now(), settings.bedtime)
        withContext(Dispatchers.IO) {
            app.container.settingsRepository.acknowledgeBedtime(night)
        }
        MoonbellNotifications.cancelAll(context)
        app.container.reminderScheduler.cancelEscalations(night)
        WindDownAudioService.stop(context)
        context.sendBroadcast(
            Intent(BedtimeActivity.ACTION_CLOSE_BEDTIME).setPackage(context.packageName),
        )
        MoonbellWidget().update(context, glanceId)
    }
}
