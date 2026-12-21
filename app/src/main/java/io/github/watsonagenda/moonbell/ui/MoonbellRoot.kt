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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.LightMode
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
import io.github.watsonagenda.moonbell.R
import io.github.watsonagenda.moonbell.audio.WindDownAudioService
import io.github.watsonagenda.moonbell.MoonbellApp
import io.github.watsonagenda.moonbell.data.AuditLog
import io.github.watsonagenda.moonbell.data.Diagnostics
import io.github.watsonagenda.moonbell.data.SettingsRepository
import io.github.watsonagenda.moonbell.domain.SleepPlanEngine
import io.github.watsonagenda.moonbell.notify.MoonbellNotifications
import io.github.watsonagenda.moonbell.ui.components.AuroraBackground
import io.github.watsonagenda.moonbell.ui.components.GlassPanel
import io.github.watsonagenda.moonbell.ui.screens.OnboardingScreen
import io.github.watsonagenda.moonbell.ui.screens.DayScreen
import io.github.watsonagenda.moonbell.ui.screens.ReliabilityScreen
import io.github.watsonagenda.moonbell.ui.screens.RitualScreen
import io.github.watsonagenda.moonbell.ui.screens.InsightsScreen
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
    forceUsageGranted: Boolean = false,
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
            delay(20_000)
            now = ZonedDateTime.now()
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
    val usageGranted = forceUsageGranted ||
        remember(resumeTick, permissionTick) { Permissions.usageAccessGranted(context) }
    val audioPlaying by WindDownAudioService.playing.collectAsState()
    val scope = rememberCoroutineScope()
    // Haze refraction is opt-in (debug `--es hero haze`): its daylight material
    // fights the night palette, so the default is the hand-tuned dark glass.
    val hazeState: HazeState? = if (heroHaze) rememberHazeState() else null
    var showUsage by rememberSaveable { mutableStateOf(initialUsage) }
    var showReliability by rememberSaveable { mutableStateOf(initialReliability) }
    var showInsights by rememberSaveable { mutableStateOf(initialInsights) }
    var showAmbient by rememberSaveable { mutableStateOf(initialAmbient) }
    var showRitual by rememberSaveable { mutableStateOf(false) }
    var awaitingUsageGrant by rememberSaveable { mutableStateOf(false) }
    var enableOnUsageGrant by rememberSaveable { mutableStateOf(false) }
    val openUsageAccess: () -> Unit = {
        if (forceUsageGranted) {
            permissionTick++
        } else {
            Permissions.openUsageAccessSettings(context)
        }
    }
    LaunchedEffect(resumeTick, permissionTick) {
        if (awaitingUsageGrant) {
            awaitingUsageGrant = false
            val enableWhenGranted = enableOnUsageGrant
            enableOnUsageGrant = false
            if (usageGranted && (enableWhenGranted || settings.dayEyeCareEnabled)) {
                if (enableWhenGranted && !settings.dayEyeCareEnabled) {
                    repo.setDayEyeCareEnabled(true)
                }
                app.container.reminderScheduler.scheduleDayEyeCareCheck(repo.settingsSnapshot())
            }
        }
        if (!usageGranted && settings.dayEyeCareEnabled) {
            repo.setDayEyeCareEnabled(false)
            app.container.reminderScheduler.cancelDayEyeCareCheck()
            MoonbellNotifications.cancelEyeCare(context)
            Diagnostics.log(context, "EyeCare", "disabled: usage access revoked")
        }
    }
    BackHandler(enabled = showUsage || showReliability || showInsights || showRitual) {
        when {
            showInsights -> showInsights = false
            showReliability -> showReliability = false
            showRitual -> showRitual = false
            else -> showUsage = false
        }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { permissionTick++ }
    val requestNotifications: () -> Unit = {
        if (Build.VERSION.SDK_INT >= 33) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            Permissions.openNotificationSettings(context)
        }
    }

    val onAck: () -> Unit = {
        scope.launch {
            io.github.watsonagenda.moonbell.notify.BedtimeActions.acknowledge(context, "app")
        }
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
                    exactAlarmsOk = remember(resumeTick) { Permissions.canScheduleExactAlarms(context) },
                    batteryOk = remember(resumeTick) { Permissions.batteryOptimizationIgnored(context) },
                    fullScreenOk = remember(resumeTick) { Permissions.canUseFullScreenIntent(context) },
                    usageOk = remember(resumeTick) { Permissions.usageAccessGranted(context) },
                    onRequestNotifications = requestNotifications,
                    onRequestBatteryExemption = {
                        Permissions.requestIgnoreBatteryOptimizations(context)
                    },
                    onOpenFullScreenSettings = {
                        Permissions.openFullScreenIntentSettings(context)
                    },
                    onOpenUsageSettings = {
                        Permissions.openUsageAccessSettings(context)
                    },
                    onDone = { bedtime, wake ->
                        scope.launch {
                            repo.setBedtime(bedtime)
                            repo.setWakeTime(wake)
                            repo.setLiteProtocolDefaults()
                            repo.setOnboardingDone(true)
                        }
                        requestNotifications()
                    },
                    onOpenReliability = { bedtime, wake ->
                        scope.launch {
                            repo.setBedtime(bedtime)
                            repo.setWakeTime(wake)
                            repo.setOnboardingDone(true)
                        }
                        requestNotifications()
                        showReliability = true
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

            showRitual -> {
                Box(Modifier.fillMaxSize()) {
                    RitualScreen(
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
                    TextButton(
                        onClick = { showRitual = false },
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .statusBarsPadding(),
                    ) {
                        Text(stringResource(R.string.action_back))
                    }
                }
            }

            showUsage -> {
                UsageScreen(
                    ui = ui,
                    onBack = { showUsage = false },
                    onEnabledChange = { scope.launch { repo.setUsageNudgesEnabled(it) } },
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
                            onOpenAmbient = { showAmbient = true },
                            onOpenInsights = { showInsights = true },
                            onOpenUsage = { showUsage = true },
                            onOpenRitual = { showRitual = true },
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
                        )
                        1 -> DayScreen(
                            enabled = ui.settings.dayEyeCareEnabled,
                            usageGranted = usageGranted,
                            onEnabledChange = {
                                scope.launch {
                                    if (it && !usageGranted) {
                                        enableOnUsageGrant = true
                                        awaitingUsageGrant = true
                                        openUsageAccess()
                                        return@launch
                                    }
                                    enableOnUsageGrant = false
                                    awaitingUsageGrant = false
                                    repo.setDayEyeCareEnabled(it)
                                    if (it) {
                                        app.container.reminderScheduler
                                            .scheduleDayEyeCareCheck(repo.settingsSnapshot())
                                    } else {
                                        app.container.reminderScheduler.cancelDayEyeCareCheck()
                                        MoonbellNotifications.cancelEyeCare(context)
                                    }
                                }
                            },
                            onOpenUsageSettings = {
                                enableOnUsageGrant = false
                                awaitingUsageGrant = true
                                openUsageAccess()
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

@Composable
private fun BottomNav(
    selectedTab: Int,
    onSelect: (Int) -> Unit,
    hazeState: HazeState? = null,
    modifier: Modifier = Modifier,
) {
    val items: List<Pair<ImageVector, Int>> = listOf(
        Icons.Outlined.DarkMode to R.string.tab_tonight,
        Icons.Outlined.LightMode to R.string.tab_day,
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