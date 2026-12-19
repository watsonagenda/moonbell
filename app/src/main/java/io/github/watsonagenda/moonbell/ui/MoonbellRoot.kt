package io.github.watsonagenda.moonbell.ui

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.rememberHazeState
import io.github.watsonagenda.moonbell.alarm.DayEyeCareReceiver
import io.github.watsonagenda.moonbell.R
import io.github.watsonagenda.moonbell.audio.WindDownAudioService
import io.github.watsonagenda.moonbell.MoonbellApp
import io.github.watsonagenda.moonbell.data.AuditLog
import io.github.watsonagenda.moonbell.data.RuntimePrefs
import io.github.watsonagenda.moonbell.data.SettingsRepository
import io.github.watsonagenda.moonbell.domain.DeferredPermissionPrompt
import io.github.watsonagenda.moonbell.domain.DeferredPermissionPromptContext
import io.github.watsonagenda.moonbell.domain.ReminderReadiness
import io.github.watsonagenda.moonbell.domain.UsageAccessToggleDecision
import io.github.watsonagenda.moonbell.domain.decideUsageAccessToggle
import io.github.watsonagenda.moonbell.domain.shouldResolvePendingUsageAccess
import io.github.watsonagenda.moonbell.domain.SleepPlanEngine
import io.github.watsonagenda.moonbell.domain.isStillWindingWindow
import io.github.watsonagenda.moonbell.domain.WindDownProtocol
import io.github.watsonagenda.moonbell.domain.nextDeferredPermissionPrompt
import io.github.watsonagenda.moonbell.notify.MoonbellNotifications
import io.github.watsonagenda.moonbell.ui.components.AuroraBackground
import io.github.watsonagenda.moonbell.ui.components.GlassPanel
import io.github.watsonagenda.moonbell.ui.screens.OnboardingScreen
import io.github.watsonagenda.moonbell.ui.screens.ReliabilityScreen
import io.github.watsonagenda.moonbell.ui.screens.InsightsScreen
import io.github.watsonagenda.moonbell.ui.screens.RitualScreen
import io.github.watsonagenda.moonbell.ui.screens.SettingsScreen
import io.github.watsonagenda.moonbell.ui.screens.TonightScreen
import io.github.watsonagenda.moonbell.ui.screens.UsageScreen
import io.github.watsonagenda.moonbell.ui.theme.MoonCream
import io.github.watsonagenda.moonbell.ui.theme.TextTertiary
import java.time.ZonedDateTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun MoonbellRoot(
    initialTab: Int = 0,
    forceHome: Boolean = false,
    heroHaze: Boolean = false,
    initialUsage: Boolean = false,
    initialReliability: Boolean = false,
    initialInsights: Boolean = false,
    initialAmbient: Boolean = false,
    seedInsights: Boolean = false,
    seedExperiment: Boolean = false,
    seedActiveExperiment: Boolean = false,
    seedLaterExperiment: Boolean = false,
    openAdvanced: Boolean = false,
    showBackupRestore: Boolean = false,
    seedAudit: Boolean = false,
    openTools: Boolean = false,
) {
    val context = LocalContext.current
    val app = context.applicationContext as MoonbellApp
    val repo: SettingsRepository = app.container.settingsRepository

    val settingsOrNull by repo.settings.collectAsState(initial = null)
    var now by remember { mutableStateOf(ZonedDateTime.now()) }
    var resumeTick by remember { mutableIntStateOf(0) }
    var permissionTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) {
            val current = ZonedDateTime.now()
            now = current
            delay(millisUntilNextClockTick(current, 20_000L))
        }
    }

    LaunchedEffect(seedInsights, seedExperiment, seedActiveExperiment, seedLaterExperiment) {
        if (seedInsights) {
            repo.seedDemoInsights(ZonedDateTime.now())
        }
        if (seedExperiment) {
            repo.seedFinishedExperiment(ZonedDateTime.now())
        }
        if (seedActiveExperiment) {
            repo.seedActiveExperiment(ZonedDateTime.now())
        }
        if (seedLaterExperiment) {
            repo.seedActiveExperiment(ZonedDateTime.now(), deltaMinutes = 30)
        }
    }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                now = ZonedDateTime.now()
                resumeTick++
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    val settings = settingsOrNull ?: return
    LaunchedEffect(settings.onboardingDone) {
        if (settings.onboardingDone) {
            ensureOnboardingCompletedAt(context)
        }
    }
    var auditSeedComplete by remember(seedAudit) { mutableStateOf(!seedAudit) }
    LaunchedEffect(seedAudit, settings) {
        if (seedAudit && !auditSeedComplete) {
            // Keep the audit panel from reading its memoized empty state before the
            // debug seed exists; the UI stays gated until this write completes.
            AuditLog.record(
                context,
                AuditLog.EVENT_STEP_FIRED,
                "lights_out",
                SleepPlanEngine.currentNight(now, settings.bedtime).toEpochDay(),
            )
            auditSeedComplete = true
        }
    }
    val ui = remember(settings, now) { buildMainUiState(settings, now) }
    val audioPlaying by WindDownAudioService.playing.collectAsState()
    val scope = rememberCoroutineScope()
    // Haze refraction is opt-in (debug `--es hero haze`): its daylight material
    // fights the night palette, so the default is the hand-tuned dark glass.
    val hazeState: HazeState? = if (heroHaze) rememberHazeState() else null
    var showUsage by rememberSaveable { mutableStateOf(initialUsage) }
    var showReliability by rememberSaveable { mutableStateOf(initialReliability) }
    var showInsights by rememberSaveable { mutableStateOf(initialInsights) }
    var showAmbient by rememberSaveable { mutableStateOf(initialAmbient) }
    BackHandler(enabled = showUsage || showReliability || showInsights) {
        when {
            showInsights -> showInsights = false
            showReliability -> showReliability = false
            else -> showUsage = false
        }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { permissionTick++ }
    val requestNotifications: () -> Unit = {
        // The grant state, not the request bookmark, decides where to go: a user
        // who already approved notifications must stay in the app.
        if (!Permissions.notificationsGranted(context)) {
            // Android grants only one system dialog per install. A repeated call can
            // silently no-op, so later requests must deep-link to the settings page.
            val wasRequested = RuntimePrefs.notificationPromptRequested(context)
            RuntimePrefs.setNotificationPromptRequested(context, true)
            if (Build.VERSION.SDK_INT >= 33 && !wasRequested) {
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                Permissions.openNotificationSettings(context)
            }
        }
    }

    val onAck: () -> Unit = {
        scope.launch {
            io.github.watsonagenda.moonbell.notify.BedtimeActions.acknowledge(context, "app")
        }
    }

    val notificationsOk = remember(resumeTick, permissionTick) {
        Permissions.notificationsGranted(context)
    }
    val exactAlarmsOk = remember(resumeTick) {
        Permissions.canScheduleExactAlarms(context)
    }
    val usageAccessOk = remember(resumeTick) {
        Permissions.usageAccessGranted(context)
    }
    val readiness = remember(notificationsOk, exactAlarmsOk) {
        ReminderReadiness(notificationsGranted = notificationsOk, exactRemindersGranted = exactAlarmsOk)
    }

    LaunchedEffect(usageAccessOk, settings.usageNudgesEnabled, settings.dayEyeCareEnabled) {
        if (!usageAccessOk && (settings.usageNudgesEnabled || settings.dayEyeCareEnabled)) {
            repo.setUsageNudgesEnabled(false)
            repo.setDayEyeCareEnabled(false)
            app.container.reminderScheduler.cancelDayEyeCareCheck()
            MoonbellNotifications.cancelEyeCare(context)
        }
    }

    LaunchedEffect(resumeTick, usageAccessOk, settings.usageNudgesEnabled, settings.dayEyeCareEnabled) {
        val pendingTarget = RuntimePrefs.pendingUsageAccessTarget(context)
        val returning = RuntimePrefs.pendingUsageAccessReturning(context)
        if (!shouldResolvePendingUsageAccess(pendingTarget, usageAccessOk, returning)) {
            RuntimePrefs.clearPendingUsageAccess(context)
            return@LaunchedEffect
        }
        RuntimePrefs.setPendingUsageAccessReturning(context, false)
        when (pendingTarget) {
            RuntimePrefs.USAGE_TARGET -> repo.setUsageNudgesEnabled(true)
            RuntimePrefs.DAY_EYE_CARE_TARGET -> {
                repo.setDayEyeCareEnabled(true)
                app.container.reminderScheduler.scheduleDayEyeCareCheck(repo.settingsSnapshot())
            }
        }
    }

    val onUsageEnabledChange: (Boolean) -> Unit = { enabled ->
        when (decideUsageAccessToggle(enabled, usageAccessOk)) {
            UsageAccessToggleDecision.ENABLE -> scope.launch { repo.setUsageNudgesEnabled(true) }
            UsageAccessToggleDecision.DISABLE -> scope.launch { repo.setUsageNudgesEnabled(false) }
            UsageAccessToggleDecision.REQUEST_ACCESS -> {
                RuntimePrefs.setPendingUsageAccessTarget(context, RuntimePrefs.USAGE_TARGET)
                Permissions.openUsageAccessSettings(context)
            }
        }
    }

    val onDayEyeCareChange: (Boolean) -> Unit = { enabled ->
        when (decideUsageAccessToggle(enabled, usageAccessOk)) {
            UsageAccessToggleDecision.ENABLE -> scope.launch {
                repo.setDayEyeCareEnabled(true)
                app.container.reminderScheduler.scheduleDayEyeCareCheck(repo.settingsSnapshot())
            }
            UsageAccessToggleDecision.DISABLE -> scope.launch {
                repo.setDayEyeCareEnabled(false)
                app.container.reminderScheduler.cancelDayEyeCareCheck()
                MoonbellNotifications.cancelEyeCare(context)
            }
            UsageAccessToggleDecision.REQUEST_ACCESS -> {
                RuntimePrefs.setPendingUsageAccessTarget(context, RuntimePrefs.DAY_EYE_CARE_TARGET)
                Permissions.openUsageAccessSettings(context)
            }
        }
    }

    val promptContext = remember(
        settings,
        resumeTick,
        now,
        exactAlarmsOk,
    ) {
        val onboardingCompletedAtMs = RuntimePrefs.onboardingCompletedAt(context)
        val batteryPromptShown = RuntimePrefs.batteryPromptShown(context)
        val events = if (
            onboardingCompletedAtMs > 0L &&
            !batteryPromptShown &&
            notificationsOk &&
            exactAlarmsOk &&
            "lights_out" !in settings.disabledStepKeys
        ) {
            AuditLog.events(context)
        } else {
            emptyList()
        }
        DeferredPermissionPromptContext(
            onboardingCompletedAtMs = onboardingCompletedAtMs,
            now = now,
            bedtime = settings.bedtime,
            apiLevel = Build.VERSION.SDK_INT,
            strictMode = settings.strictMode,
            notificationsGranted = notificationsOk,
            exactRemindersGranted = exactAlarmsOk,
            fullScreenGranted = Permissions.canUseFullScreenIntent(context),
            batteryOptimizationIgnored = Permissions.batteryOptimizationIgnored(context),
            fullScreenPromptShown = RuntimePrefs.fullScreenPromptShown(context),
            batteryPromptShown = batteryPromptShown,
            lightsOutDisabled = "lights_out" in settings.disabledStepKeys,
            lightsOutFiredAtMs = events
                .filter { it.event == AuditLog.EVENT_STEP_FIRED && it.detail == "lights_out" }
                .map { it.timestampMs },
            handledNightEpochDays = events
                .filter {
                    (it.event == AuditLog.EVENT_STEP_FIRED && it.detail == "lights_out") ||
                        it.event == AuditLog.EVENT_ACK
                }
                .mapNotNull { it.nightEpochDay }
                .toSet(),
        )
    }
    var activePrompt by remember { mutableStateOf<DeferredPermissionPrompt?>(null) }
    LaunchedEffect(promptContext) {
        activePrompt = nextDeferredPermissionPrompt(promptContext)
    }

    activePrompt?.let { prompt ->
        AlertDialog(
            onDismissRequest = {
                when (prompt) {
                    DeferredPermissionPrompt.BATTERY_OPTIMIZATION ->
                        RuntimePrefs.setBatteryPromptShown(context, true)
                    DeferredPermissionPrompt.FULL_SCREEN ->
                        RuntimePrefs.setFullScreenPromptShown(context, true)
                }
                activePrompt = null
            },
            title = {
                Text(
                    stringResource(
                        if (prompt == DeferredPermissionPrompt.BATTERY_OPTIMIZATION) {
                            R.string.permission_battery_prompt_title
                        } else {
                            R.string.permission_fullscreen_prompt_title
                        },
                    ),
                    color = io.github.watsonagenda.moonbell.ui.theme.TextPrimary,
                )
            },
            text = {
                Text(
                    stringResource(
                        if (prompt == DeferredPermissionPrompt.BATTERY_OPTIMIZATION) {
                            R.string.permission_battery_prompt_body
                        } else {
                            R.string.permission_fullscreen_prompt_body
                        },
                        if (prompt == DeferredPermissionPrompt.BATTERY_OPTIMIZATION) {
                            MoonbellFormat.time(
                                context,
                                promptContext.bedtime,
                            )
                        } else {
                            ""
                        },
                    ),
                    color = io.github.watsonagenda.moonbell.ui.theme.TextSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        when (prompt) {
                            DeferredPermissionPrompt.BATTERY_OPTIMIZATION ->
                                RuntimePrefs.setBatteryPromptShown(context, true)
                            DeferredPermissionPrompt.FULL_SCREEN ->
                                RuntimePrefs.setFullScreenPromptShown(context, true)
                        }
                        activePrompt = null
                        if (prompt == DeferredPermissionPrompt.BATTERY_OPTIMIZATION) {
                            Permissions.requestIgnoreBatteryOptimizations(context)
                        } else {
                            Permissions.openFullScreenIntentSettings(context)
                        }
                    },
                ) { Text(stringResource(R.string.action_open)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    when (prompt) {
                        DeferredPermissionPrompt.BATTERY_OPTIMIZATION ->
                            RuntimePrefs.setBatteryPromptShown(context, true)
                        DeferredPermissionPrompt.FULL_SCREEN ->
                            RuntimePrefs.setFullScreenPromptShown(context, true)
                    }
                    activePrompt = null
                }) { Text(stringResource(R.string.action_later)) }
            },
        )
    }

    AuroraBackground(Modifier.fillMaxSize().testTag("moonbell-root"), hazeState = hazeState) {
        when {
            seedAudit && !auditSeedComplete -> Box(Modifier.fillMaxSize())

            !settings.onboardingDone && !forceHome -> {
                OnboardingScreen(
                    initialBedtime = settings.bedtime,
                    initialWake = settings.wakeTime,
                    notificationsGranted = remember(resumeTick, permissionTick) {
                        Permissions.notificationsGranted(context)
                    },
                    exactAlarmsOk = exactAlarmsOk,
                    onRequestNotifications = requestNotifications,
                    onOpenExactAlarmSettings = {
                        Permissions.openExactAlarmSettings(context)
                    },
                    onSkip = { bedtime, wake ->
                        scope.launch {
                            repo.setBedtime(bedtime)
                            repo.setWakeTime(wake)
                            repo.setLiteProtocolDefaults()
                            ensureOnboardingCompletedAt(context)
                            repo.setOnboardingDone(true)
                        }
                    },
                    onStart = { bedtime, wake ->
                        scope.launch {
                            repo.setBedtime(bedtime)
                            repo.setWakeTime(wake)
                            repo.setLiteProtocolDefaults()
                            ensureOnboardingCompletedAt(context)
                            repo.setOnboardingDone(true)
                        }
                        requestNotifications()
                    },
                )
            }

            showReliability -> {
                ReliabilityScreen(
                    settings = settings,
                    onBack = { showReliability = false },
                )
            }

            showAmbient -> {
                io.github.watsonagenda.moonbell.ui.screens.AmbientScreen(
                    ui = ui,
                    onAck = onAck,
                    onExit = { showAmbient = false },
                )
            }

            showInsights -> {
                InsightsScreen(
                    ui = ui,
                    onBack = { showInsights = false },
                    onOpenUsage = {
                        showInsights = false
                        showUsage = true
                    },
                    onStartExperiment = { key, delta ->
                        scope.launch {
                            val started = repo.startExperiment(
                                key,
                                delta,
                                SleepPlanEngine.firstExperimentNight(ui.now, ui.settings.bedtime),
                            )
                            // A second tap or a race also reports null after the
                            // first call stored the run; only toast when nothing
                            // is running.
                            if (started == null && repo.settingsSnapshot().experiment == null) {
                                Toast.makeText(
                                    context,
                                    R.string.insights_experiment_failed,
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        }
                    },
                    onStopExperiment = {
                        scope.launch { repo.stopExperiment(ui.now) }
                    },
                    onKeepExperiment = {
                        scope.launch { repo.keepExperimentOffset(ui.now) }
                    },
                    onRepeatExperiment = { record ->
                        scope.launch {
                            val started = repo.repeatExperiment(
                                record,
                                SleepPlanEngine.firstExperimentNight(ui.now, ui.settings.bedtime),
                            )
                            if (started == null && repo.settingsSnapshot().experiment == null) {
                                Toast.makeText(
                                    context,
                                    R.string.insights_experiment_failed,
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        }
                    },
                    onClearHistory = {
                        scope.launch { repo.clearExperimentHistory() }
                    },
                )
            }

            showUsage -> {
                UsageScreen(
                    ui = ui,
                    onBack = { showUsage = false },
                    onEnabledChange = onUsageEnabledChange,
                    onStartChange = { scope.launch { repo.setUsageStart(it) } },
                    onIntervalChange = { scope.launch { repo.setUsageIntervalMinutes(it) } },
                    onPullBackChange = { scope.launch { repo.setUsagePullBackEnabled(it) } },
                    onLateNightChange = { scope.launch { repo.setLateNightPullBackEnabled(it) } },
                    onWarmScreenChange = { scope.launch { repo.setWarmScreenReminderEnabled(it) } },
                    onToggleWatched = { pkg, watched ->
                        scope.launch { repo.setWatchedPackage(pkg, watched) }
                    },
                    onNightlyAllowanceChange = { scope.launch { repo.setNightlyBorrowMinutes(it) } },
                    onWeeklyAllowanceChange = { scope.launch { repo.setWeeklyBorrowMinutes(it) } },
                    onHardFrictionChange = { scope.launch { repo.setHardFrictionEnabled(it) } },
                    onClearEvents = { scope.launch { repo.clearUsageEvents() } },
                )
            }

            else -> {
                var tab by rememberSaveable { mutableIntStateOf(initialTab) }
                Box(Modifier.fillMaxSize()) {
                    when (tab) {
                        0 -> TonightScreen(
                            ui = ui,
                            toolsInitiallyOpen = openTools,
                            onAck = onAck,
                            onStepDone = { key ->
                                scope.launch {
                                    if (key != "lights_out") repo.markStepDone(key, ui.nightOf)
                                    app.container.reminderScheduler.cancelStep(
                                        ui.nightOf,
                                        key,
                                        repo.settingsSnapshot(),
                                    )
                                }
                            },
                            onCallItForTonight = {
                                scope.launch {
                                    val settings = repo.settingsSnapshot()
                                    val plan = SleepPlanEngine.planFor(
                                        nightOf = ui.nightOf,
                                        bedtime = settings.bedtime,
                                        zone = ui.now.zone,
                                        specs = WindDownProtocol.steps,
                                        enabledKeys = WindDownProtocol.enabledKeys(settings.disabledStepKeys),
                                        offsetOverrides = settings.stepOffsets,
                                    )
                                    plan.steps
                                        .filterNot { it.spec.key == "lights_out" }
                                        .forEach { repo.markStepDone(it.spec.key, ui.nightOf) }
                                    app.container.reminderScheduler.cancelFifteenMoreCheck(ui.nightOf)
                                    plan.steps
                                        .filterNot { it.spec.key == "lights_out" }
                                        .forEach { step ->
                                            app.container.reminderScheduler.cancelStep(
                                                ui.nightOf,
                                                step.spec.key,
                                                settings,
                                            )
                                        }
                                }
                            },
                            onBorrowFifteen = {
                                scope.launch {
                                    if (
                                        isStillWindingWindow(ui.nightOf, settings.bedtime, ui.now) &&
                                        repo.borrowFifteenMore(
                                            ui.nightOf,
                                            ui.now.plusMinutes(15).toInstant().toEpochMilli(),
                                        )
                                    ) {
                                        app.container.reminderScheduler.scheduleFifteenMoreCheck(
                                            ui.nightOf,
                                            ui.now.plusMinutes(15),
                                        )
                                    }
                                }
                            },
                            onTomorrowNote = { note ->
                                scope.launch {
                                    if (isStillWindingWindow(ui.nightOf, settings.bedtime, ui.now)) {
                                        repo.setTomorrowNote(note, ui.nightOf.plusDays(1))
                                        app.container.reminderScheduler.rescheduleTomorrowNoteCheck(
                                            repo.settingsSnapshot(),
                                            ui.now,
                                        )
                                    }
                                }
                            },
                            onOpenAmbient = { showAmbient = true },
                            onOpenInsights = { showInsights = true },
                            onOpenUsage = { showUsage = true },
                            audioPlaying = audioPlaying,
                            onToggleAudio = {
                                if (audioPlaying) {
                                    WindDownAudioService.stop(context)
                                } else {
                                    WindDownAudioService.start(context)
                                }
                            },
                            hazeState = hazeState,
                            heroHaze = heroHaze,
                            readiness = readiness,
                            onOpenNotifications = {
                                Permissions.openNotificationSettings(context)
                            },
                            onOpenExactAlarmSettings = {
                                Permissions.openExactAlarmSettings(context)
                            },
                        )
                        1 -> RitualScreen(
                            ui = ui,
                            onToggleStep = { key, enabled ->
                                scope.launch { repo.setStepEnabled(key, enabled) }
                            },
                            onEditBedtime = { scope.launch { repo.setBedtime(it) } },
                            onEditWake = { scope.launch { repo.setWakeTime(it) } },
                            onOffsetChange = { key, minutes ->
                                scope.launch { repo.setStepOffset(key, minutes) }
                            },
                        )
                        else -> SettingsScreen(
                            ui = ui,
                            openAdvanced = openAdvanced,
                            showBackupRestore = showBackupRestore,
                            onEditBedtime = { scope.launch { repo.setBedtime(it) } },
                            onEditWake = { scope.launch { repo.setWakeTime(it) } },
                            onMorningAnchorChange = { scope.launch { repo.setMorningAnchorEnabled(it) } },
                            onWhiteSpaceChange = { scope.launch { repo.setWhiteSpaceEnabled(it) } },
                            onWhiteSpaceTimeChange = { scope.launch { repo.setWhiteSpaceTime(it) } },
                            onWindDownAudioChange = {
                                scope.launch { repo.setWindDownAudioEnabled(it) }
                                if (!it) WindDownAudioService.stop(context)
                            },
                            onDayEyeCareChange = onDayEyeCareChange,
                            onStrictChange = { scope.launch { repo.setStrictMode(it) } },
                            onRequestNotifications = requestNotifications,
                            onOpenUsage = { showUsage = true },
                            onOpenInsights = { showInsights = true },
                            onOpenReliability = { showReliability = true },
                        )
                    }
                    BottomNav(
                        selectedTab = tab,
                        onSelect = { tab = it },
                        hazeState = hazeState,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }
        }
    }
}

internal fun millisUntilNextClockTick(now: ZonedDateTime, intervalMillis: Long): Long {
    require(intervalMillis > 0L) { "intervalMillis must be positive" }
    return intervalMillis -
        Math.floorMod(now.toInstant().toEpochMilli(), intervalMillis)
}

private fun ensureOnboardingCompletedAt(context: android.content.Context) {
    if (RuntimePrefs.onboardingCompletedAt(context) == 0L) {
        RuntimePrefs.setOnboardingCompletedAt(context, System.currentTimeMillis())
    }
}

@Composable
private fun BottomNav(
    selectedTab: Int,
    onSelect: (Int) -> Unit,
    hazeState: HazeState? = null,
    modifier: Modifier = Modifier,
) {
    val items: List<Pair<ImageVector, Int>> = listOf(
        Icons.Outlined.DarkMode to R.string.tab_tonight,
        Icons.Outlined.Spa to R.string.tab_ritual,
        Icons.Outlined.Settings to R.string.tab_settings,
    )
    GlassPanel(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 28.dp, vertical = 14.dp),
        shape = RoundedCornerShape(30.dp),
        fill = Color(0xE60B0E1E),
        hazeState = hazeState,
    ) {
        Row(Modifier.fillMaxWidth().padding(6.dp)) {
            items.forEachIndexed { index, item ->
                val selected = index == selectedTab
                val tint by animateColorAsState(if (selected) MoonCream else TextTertiary, label = "tab-tint")
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(24.dp))
                        .then(
                            if (selected) {
                                Modifier.background(
                                    Brush.horizontalGradient(
                                        listOf(Color.White.copy(alpha = 0.12f), Color.White.copy(alpha = 0.04f)),
                                    ),
                                )
                            } else {
                                Modifier
                            },
                        )
                        .selectable(
                            selected = selected,
                            onClick = { onSelect(index) },
                            role = Role.Tab,
                        )
                        .heightIn(min = 48.dp)
                        .padding(vertical = 11.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(item.first, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = stringResource(item.second),
                        style = MaterialTheme.typography.labelMedium,
                        color = tint,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    )
                }
            }
        }
    }
}
