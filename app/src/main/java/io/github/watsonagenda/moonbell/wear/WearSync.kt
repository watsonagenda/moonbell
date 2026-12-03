package io.github.watsonagenda.moonbell.wear

import android.content.Context
import android.content.Intent
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.DataMap
import com.google.android.gms.wearable.Wearable
import io.github.watsonagenda.moonbell.BedtimeActivity
import io.github.watsonagenda.moonbell.MoonbellApp
import io.github.watsonagenda.moonbell.R
import io.github.watsonagenda.moonbell.data.AppLanguage
import io.github.watsonagenda.moonbell.data.MoonbellSettings
import io.github.watsonagenda.moonbell.domain.SleepPlanEngine
import io.github.watsonagenda.moonbell.domain.WindDownProtocol
import io.github.watsonagenda.moonbell.notify.MoonbellNotifications
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.launch

/**
 * Phone half of the Wear OS companion. State is pushed over the Wear Data Layer
 * (Bluetooth to nearby nodes only); the phone APK still has no internet permission.
 */
object WearSync {
    const val PATH_STATE = "/moonbell/state"
    const val PATH_REQUEST_STATE = "/moonbell/request_state"
    const val PATH_CONFIRM_IN_BED = "/moonbell/confirm_in_bed"

    private const val GMS_PACKAGE = "com.google.android.gms"
    private val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    fun gmsAvailable(context: Context): Boolean = runCatching {
        context.packageManager.getPackageInfo(GMS_PACKAGE, 0)
        true
    }.getOrDefault(false)

    /** Push the current plan to every paired, nearby watch. Safe on phones without GMS. */
    suspend fun pushState(context: Context, settings: MoonbellSettings? = null) {
        if (!gmsAvailable(context)) return
        val app = context.applicationContext as? MoonbellApp ?: return
        val snapshot = settings ?: app.container.settingsRepository.settingsSnapshot()
        val data = stateMap(context, snapshot)
        runCatching {
            val nodes = Tasks.await(
                Wearable.getNodeClient(context).connectedNodes,
                5,
                TimeUnit.SECONDS,
            )
            nodes.filter { it.isNearby }.forEach { node ->
                runCatching {
                    Tasks.await(
                        Wearable.getMessageClient(context)
                            .sendMessage(node.id, PATH_STATE, data.toByteArray()),
                        5,
                        TimeUnit.SECONDS,
                    )
                }
            }
        }
    }

    /** Reply to a watch that just asked for state. */
    suspend fun pushStateToNode(context: Context, nodeId: String) {
        if (!gmsAvailable(context)) return
        val app = context.applicationContext as? MoonbellApp ?: return
        val settings = app.container.settingsRepository.settingsSnapshot()
        val data = stateMap(context, settings)
        runCatching {
            Tasks.await(
                Wearable.getMessageClient(context)
                    .sendMessage(nodeId, PATH_STATE, data.toByteArray()),
                5,
                TimeUnit.SECONDS,
            )
        }
    }

    fun isNearbyNode(context: Context, nodeId: String): Boolean = runCatching {
        val nodes = Tasks.await(
            Wearable.getNodeClient(context).connectedNodes,
            3,
            TimeUnit.SECONDS,
        )
        nodes.any { it.id == nodeId && it.isNearby }
    }.getOrDefault(false)

    fun stateMap(context: Context, settings: MoonbellSettings): DataMap {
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
        val localized = AppLanguage.wrap(context)
        return DataMap().apply {
            putString("bedtime", settings.bedtime.format(TIME_FORMAT))
            putLong("bedtimeEpochMs", plan.bedtime.toInstant().toEpochMilli())
            putString(
                "nextTitle",
                next?.let { localized.getString(it.spec.titleRes) }
                    ?: localized.getString(R.string.wear_prepare_bed),
            )
            putString("nextTime", next?.at?.format(TIME_FORMAT).orEmpty())
            putBoolean("acked", settings.isAckedFor(night))
            putBoolean("strict", settings.strictMode)
            putInt("streak", settings.streak)
            putLong("updatedAt", System.currentTimeMillis())
        }
    }

    /** Called by the bridge service after the user confirms from the watch. */
    suspend fun acknowledgeFromWatch(context: Context) {
        val app = context.applicationContext as? MoonbellApp ?: return
        val settings = app.container.settingsRepository.settingsSnapshot()
        val now = ZonedDateTime.now()
        val night = SleepPlanEngine.currentNight(now, settings.bedtime)
        app.container.settingsRepository.acknowledgeBedtime(night)
        MoonbellNotifications.cancelAll(context)
        app.container.reminderScheduler.cancelEscalations(night)
        io.github.watsonagenda.moonbell.audio.WindDownAudioService.stop(context)
        context.sendBroadcast(
            Intent(BedtimeActivity.ACTION_CLOSE_BEDTIME).setPackage(context.packageName),
        )
        // The settings flow also pushes; this makes the watch update even when only
        // the bridge service is alive.
        app.appScope.launch { pushState(context) }
    }
}
