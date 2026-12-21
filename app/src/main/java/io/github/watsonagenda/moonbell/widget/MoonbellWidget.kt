package io.github.watsonagenda.moonbell.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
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
import io.github.watsonagenda.moonbell.data.MoonbellSettings
import io.github.watsonagenda.moonbell.domain.ACK_EARLY_WINDOW_MINUTES
import io.github.watsonagenda.moonbell.domain.CleanNight
import io.github.watsonagenda.moonbell.domain.SleepPlanEngine
import io.github.watsonagenda.moonbell.domain.WindDownProtocol
import io.github.watsonagenda.moonbell.notify.MoonbellNotifications
import io.github.watsonagenda.moonbell.ui.MoonbellFormat
import java.time.Duration
import java.time.ZonedDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MoonbellWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as MoonbellApp
        val initial = withContext(Dispatchers.IO) {
            app.container.settingsRepository.settingsSnapshot()
        }
        provideContent {
            // While a Glance session is alive, collectAsState recomposes on DataStore
            // writes; update() alone would only re-read Glance's own state store.
            val settings by app.container.settingsRepository.settings
                .collectAsState(initial = initial)
            WidgetContent(settings)
        }
    }

    @Composable
    private fun WidgetContent(settings: MoonbellSettings) {
        val context = LocalContext.current
        val strings = AppLanguage.wrap(context)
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
        // Same clean-night rule as the Tonight screen, from the single
        // domain definition: confirmed, nothing borrowed for this night
        // (stale ledger counts as none), and no active usage snooze.
        val cleanTonight = CleanNight.isClean(
            settings = settings,
            nightOf = night,
            acked = acked,
            nowMs = now.toInstant().toEpochMilli(),
        )
        // The button shares the repository's ack window; outside it a tap would
        // be rejected, so don't offer one that cannot do anything.
        val canAck = !acked && minutes <= ACK_EARLY_WINDOW_MINUTES
        val countdown = when {
            acked && cleanTonight -> strings.getString(R.string.home_goodnight_clean_title)
            acked -> strings.getString(R.string.home_goodnight_title)
            minutes >= 0 -> strings.getString(
                R.string.home_in,
                MoonbellFormat.minutesText(strings, minutes),
            )
            else -> strings.getString(R.string.home_lights_out_passed)
        }
        val bedtime = MoonbellFormat.time(strings, settings.bedtime)
        val nextTitle = next?.let { strings.getString(it.spec.titleRes) }
            ?: strings.getString(R.string.wear_prepare_bed)
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ColorProvider(Color(0xFF0B0E1E)))
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .clickable(actionStartActivity(Intent(context, MainActivity::class.java))),
            verticalAlignment = Alignment.Top,
            horizontalAlignment = Alignment.Start,
        ) {
            Text(
                text = strings.getString(R.string.app_name),
                style = TextStyle(
                    color = ColorProvider(Color(0xFFA9A5CC)),
                    fontSize = 9.sp,
                ),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = bedtime,
                    style = TextStyle(
                        color = ColorProvider(Color(0xFFF5F3FF)),
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                Spacer(GlanceModifier.width(6.dp))
                Text(
                    text = strings.getString(R.string.home_lights_out),
                    style = TextStyle(
                        color = ColorProvider(Color(0xFF6E6A93)),
                        fontSize = 8.sp,
                    ),
                )
            }
            Text(
                text = countdown,
                style = TextStyle(
                    color = ColorProvider(if (acked) Color(0xFF69E6B1) else Color(0xFFF7E8C2)),
                    fontSize = 10.sp,
                ),
            )
            Spacer(GlanceModifier.height(3.dp))
            Text(
                text = nextTitle,
                style = TextStyle(
                    color = ColorProvider(Color(0xFFF5F3FF)),
                    fontSize = 11.sp,
                ),
                maxLines = 1,
            )
            if (canAck) {
                Spacer(GlanceModifier.height(4.dp))
                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .height(24.dp)
                        .cornerRadius(12.dp)
                        .background(ColorProvider(Color(0xFF8B7CF6)))
                        .clickable(actionRunCallback<AckAction>()),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = strings.getString(R.string.home_im_in_bed),
                        style = TextStyle(
                            color = ColorProvider(Color(0xFF0B0A18)),
                            fontSize = 10.sp,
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
        io.github.watsonagenda.moonbell.notify.BedtimeActions.acknowledge(context, "widget", night)
        MoonbellWidget().update(context, glanceId)
    }
}
