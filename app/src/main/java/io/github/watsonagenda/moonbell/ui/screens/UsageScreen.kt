package io.github.watsonagenda.moonbell.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.watsonagenda.moonbell.R
import io.github.watsonagenda.moonbell.data.InstalledApp
import io.github.watsonagenda.moonbell.data.ScreenComfort
import io.github.watsonagenda.moonbell.data.UsageMonitor
import io.github.watsonagenda.moonbell.domain.effectiveUsageEnabled
import io.github.watsonagenda.moonbell.domain.UsageLedger
import io.github.watsonagenda.moonbell.domain.WarmScreenGate
import io.github.watsonagenda.moonbell.ui.MainUiState
import io.github.watsonagenda.moonbell.ui.MoonbellFormat
import io.github.watsonagenda.moonbell.ui.Permissions
import io.github.watsonagenda.moonbell.ui.components.DividerLine
import io.github.watsonagenda.moonbell.ui.components.GlassPanel
import io.github.watsonagenda.moonbell.ui.components.SectionLabel
import io.github.watsonagenda.moonbell.ui.components.SettingRow
import io.github.watsonagenda.moonbell.ui.components.StatusDot
import io.github.watsonagenda.moonbell.ui.components.TimePickerDialog
import io.github.watsonagenda.moonbell.ui.theme.AuroraViolet
import io.github.watsonagenda.moonbell.ui.theme.MoonCream
import io.github.watsonagenda.moonbell.ui.theme.NightDeep
import io.github.watsonagenda.moonbell.ui.theme.TextPrimary
import io.github.watsonagenda.moonbell.ui.theme.AuroraTeal
import io.github.watsonagenda.moonbell.ui.theme.TextSecondary
import io.github.watsonagenda.moonbell.ui.theme.TextTertiary
import java.time.LocalTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class AppList(
    val apps: List<InstalledApp> = emptyList(),
    val icons: Map<String, ImageBitmap?> = emptyMap(),
)

@Composable
fun UsageScreen(
    ui: MainUiState,
    onBack: () -> Unit,
    onEnabledChange: (Boolean) -> Unit,
    onStartChange: (LocalTime) -> Unit,
    onIntervalChange: (Int) -> Unit,
    onPullBackChange: (Boolean) -> Unit,
    onLateNightChange: (Boolean) -> Unit,
    onWarmScreenChange: (Boolean) -> Unit,
    onToggleWatched: (String, Boolean) -> Unit,
    onNightlyAllowanceChange: (Int) -> Unit,
    onWeeklyAllowanceChange: (Int) -> Unit,
    onHardFrictionChange: (Boolean) -> Unit,
    onClearEvents: () -> Unit,
) {
    val context = LocalContext.current
    val settings = ui.settings

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var refresh by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refresh++
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    val usageGranted = remember(refresh) { Permissions.usageAccessGranted(context) }
    val nightState = remember(refresh) { ScreenComfort.state(context) }
    // The PackageManager scan + icon decode are too slow for composition; run both on IO.
    val appList by produceState(AppList(), refresh) {
        value = withContext(Dispatchers.IO) {
            val loaded = UsageMonitor.launchableApps(context)
            AppList(
                apps = loaded,
                icons = loaded.associate { app ->
                    app.packageName to runCatching { app.icon.toBitmap(96, 96).asImageBitmap() }.getOrNull()
                },
            )
        }
    }
    val apps = appList.apps
    var search by rememberSaveable { mutableStateOf("") }
    var showStartPicker by remember { mutableStateOf(false) }
    var showIntervalDialog by remember { mutableStateOf(false) }
    var showNightlyDialog by remember { mutableStateOf(false) }
    var showWeeklyDialog by remember { mutableStateOf(false) }
    var moreSettingsOpen by remember { mutableStateOf(false) }
    val weekStart = remember(ui.now) { UsageLedger.weekStart(ui.now.toLocalDate()) }
    // D050: show what was spent, not what is left — an observation, not a debt.
    val usedTonight = UsageLedger.usedTonight(settings, ui.nightOf)
    val usedWeek = UsageLedger.usedThisWeek(settings, weekStart)
    val recap = remember(settings.usageEvents, ui.now, weekStart) {
        UsageLedger.recap(settings.usageEvents, ui.now, weekStart)
    }
    val usageActive = effectiveUsageEnabled(settings.usageNudgesEnabled, usageGranted)
    val filteredApps = remember(apps, search) {
        if (search.isBlank()) {
            apps
        } else {
            apps.filter { it.label.contains(search, ignoreCase = true) }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 6.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                        tint = TextPrimary,
                    )
                }
                Spacer(Modifier.width(4.dp))
                Column {
                    Text(
                        text = stringResource(R.string.usage_title),
                        style = MaterialTheme.typography.headlineLarge,
                        color = TextPrimary,
                    )
                }
            }
        }
        item {
            Text(
                text = stringResource(R.string.usage_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
            )
        }
        item {
            GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                SettingRow(
                    title = stringResource(R.string.usage_permission_title),
                    subtitle = stringResource(R.string.usage_permission_desc),
                    onClick = { Permissions.openUsageAccessSettings(context) },
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusDot(usageGranted)
                            Text(
                                text = stringResource(
                                    if (usageGranted) R.string.settings_granted else R.string.settings_enable,
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (usageGranted) TextSecondary else AuroraViolet,
                            )
                        }
                    },
                )
            }
        }
        item {
            GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                Column {
                    SettingRow(
                        title = stringResource(R.string.usage_enable),
                        subtitle = stringResource(R.string.usage_enable_desc),
                        trailing = {
                            Switch(
                                checked = usageActive,
                                onCheckedChange = onEnabledChange,
                                colors = SwitchDefaults.colors(
                                    checkedTrackColor = AuroraViolet.copy(alpha = 0.65f),
                                    checkedThumbColor = MoonCream,
                                ),
                            )
                        },
                    )
                    if (!usageActive && !moreSettingsOpen) {
                    DividerLine()
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { moreSettingsOpen = true }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.usage_more_settings),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = stringResource(R.string.usage_more_settings_show),
                            style = MaterialTheme.typography.labelMedium,
                            color = AuroraTeal,
                        )
                    }
                    } else {
                    SettingRow(
                        title = stringResource(R.string.usage_window),
                        valueText = MoonbellFormat.time(context, settings.usageStart),
                        onClick = { showStartPicker = true },
                    )
                    DividerLine()
                    SettingRow(
                        title = stringResource(R.string.usage_interval),
                        valueText = stringResource(
                            R.string.usage_interval_minutes,
                            settings.usageIntervalMinutes,
                        ),
                        onClick = { showIntervalDialog = true },
                    )
                    DividerLine()
                    SettingRow(
                        title = stringResource(R.string.usage_pull_back_title),
                        subtitle = stringResource(R.string.usage_pull_back_desc),
                        trailing = {
                            Switch(
                                checked = settings.usagePullBackEnabled,
                                onCheckedChange = onPullBackChange,
                                colors = SwitchDefaults.colors(
                                    checkedTrackColor = AuroraViolet.copy(alpha = 0.65f),
                                    checkedThumbColor = MoonCream,
                                ),
                            )
                        },
                    )
                    DividerLine()
                    SettingRow(
                        title = stringResource(R.string.settings_late_night),
                        subtitle = stringResource(R.string.settings_late_night_desc),
                        trailing = {
                            Switch(
                                checked = settings.lateNightPullBackEnabled,
                                onCheckedChange = onLateNightChange,
                                colors = SwitchDefaults.colors(
                                    checkedTrackColor = AuroraViolet.copy(alpha = 0.65f),
                                    checkedThumbColor = MoonCream,
                                ),
                            )
                        },
                    )
                    DividerLine()
                    SettingRow(
                        title = stringResource(R.string.usage_warm_screen_title),
                        subtitle = stringResource(R.string.usage_warm_screen_desc),
                        trailing = {
                            Switch(
                                checked = settings.warmScreenReminderEnabled,
                                onCheckedChange = onWarmScreenChange,
                                colors = SwitchDefaults.colors(
                                    checkedTrackColor = AuroraViolet.copy(alpha = 0.65f),
                                    checkedThumbColor = MoonCream,
                                ),
                            )
                        },
                    )
                    DividerLine()
                    SettingRow(
                        title = stringResource(R.string.usage_warm_screen_status),
                        valueText = stringResource(
                            when (nightState) {
                                WarmScreenGate.NightModeState.ON ->
                                    R.string.usage_warm_screen_state_on
                                WarmScreenGate.NightModeState.AUTO ->
                                    R.string.usage_warm_screen_state_auto
                                WarmScreenGate.NightModeState.OFF ->
                                    R.string.usage_warm_screen_state_off
                                WarmScreenGate.NightModeState.UNKNOWN ->
                                    R.string.usage_warm_screen_state_unknown
                            },
                        ),
                    )
                    }
                }
            }
        }
        item {
            Column(Modifier.padding(top = 4.dp)) {
                SectionLabel(stringResource(R.string.usage_budget_title), Modifier.padding(start = 4.dp))
            }
        }
        item {
            GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                Column {
                    SettingRow(
                        title = stringResource(R.string.usage_budget_tonight),
                        valueText = stringResource(
                            R.string.usage_budget_used,
                            usedTonight,
                        ),
                    )
                    DividerLine()
                    SettingRow(
                        title = stringResource(R.string.usage_budget_week),
                        valueText = stringResource(
                            R.string.usage_budget_used,
                            usedWeek,
                        ),
                    )
                    DividerLine()
                    SettingRow(
                        title = stringResource(R.string.usage_allowance_night),
                        valueText = stringResource(R.string.usage_minutes_short, settings.nightlyBorrowMinutes),
                        onClick = { showNightlyDialog = true },
                    )
                    DividerLine()
                    SettingRow(
                        title = stringResource(R.string.usage_allowance_week),
                        valueText = stringResource(R.string.usage_minutes_short, settings.weeklyBorrowMinutes),
                        onClick = { showWeeklyDialog = true },
                    )
                    DividerLine()
                    SettingRow(
                        title = stringResource(R.string.usage_hard_friction),
                        subtitle = stringResource(R.string.usage_hard_friction_desc),
                        trailing = {
                            Switch(
                                checked = settings.hardFrictionEnabled,
                                onCheckedChange = onHardFrictionChange,
                                colors = SwitchDefaults.colors(
                                    checkedTrackColor = AuroraViolet.copy(alpha = 0.65f),
                                    checkedThumbColor = MoonCream,
                                ),
                            )
                        },
                    )
                }
            }
        }
        item {
            Column(Modifier.padding(top = 4.dp)) {
                SectionLabel(stringResource(R.string.usage_recap_title), Modifier.padding(start = 4.dp))
            }
        }
        item {
            GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.padding(16.dp)) {
                    if (recap.totalReplies == 0 &&
                        recap.pullBackCount == 0 &&
                        recap.keptCount == 0
                    ) {
                        Text(
                            text = stringResource(R.string.usage_recap_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextTertiary,
                        )
                    } else {
                        if (recap.totalReplies > 0) {
                            Text(
                                text = stringResource(
                                    R.string.usage_recap_summary,
                                    recap.totalReplies,
                                    recap.borrowedMinutes,
                                ),
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                            )
                            Spacer(Modifier.height(4.dp))
                        }
                        if (recap.topApp != null) {
                            Text(
                                text = stringResource(R.string.usage_recap_top_app, recap.topApp),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                        if (recap.busiestHour != null) {
                            Text(
                                text = stringResource(R.string.usage_recap_busiest, recap.busiestHour),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                        if (recap.pullBackCount > 0) {
                            Text(
                                text = stringResource(
                                    R.string.usage_recap_pull_back,
                                    recap.pullBackCount,
                                    recap.keptCount,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        } else if (recap.keptCount > 0) {
                            Text(
                                text = stringResource(
                                    R.string.usage_recap_kept,
                                    recap.keptCount,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        DividerLine()
                        SettingRow(
                            title = stringResource(R.string.usage_recap_clear),
                            onClick = onClearEvents,
                        )
                    }
                }
            }
        }
        item {
            Column(Modifier.padding(top = 4.dp)) {
                SectionLabel(stringResource(R.string.usage_apps_title), Modifier.padding(start = 4.dp))
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.usage_apps_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTertiary,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
        }
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = {
                    Text(
                        text = stringResource(R.string.usage_app_search),
                        color = TextTertiary,
                    )
                },
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedBorderColor = AuroraViolet,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.14f),
                    focusedContainerColor = Color.White.copy(alpha = 0.04f),
                    unfocusedContainerColor = Color.White.copy(alpha = 0.04f),
                    cursorColor = MoonCream,
                ),
            )
        }
        if (filteredApps.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.usage_apps_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextTertiary,
                    modifier = Modifier.padding(8.dp),
                )
            }
        } else {
            items(filteredApps, key = { it.packageName }) { app ->
                AppRow(
                    app = app,
                    iconBitmap = appList.icons[app.packageName],
                    watched = app.packageName in settings.watchedPackages,
                    onToggle = { onToggleWatched(app.packageName, it) },
                )
            }
        }
        item {
            Text(
                text = stringResource(R.string.usage_note),
                style = MaterialTheme.typography.bodySmall,
                color = TextTertiary,
                modifier = Modifier.padding(top = 6.dp, start = 4.dp, end = 4.dp),
            )
        }
    }

    if (showStartPicker) {
        TimePickerDialog(
            title = stringResource(R.string.usage_window),
            initial = settings.usageStart,
            onDismiss = { showStartPicker = false },
            onConfirm = {
                showStartPicker = false
                onStartChange(it)
            },
        )
    }
    if (showIntervalDialog) {
        IntervalDialog(
            current = settings.usageIntervalMinutes,
            onDismiss = { showIntervalDialog = false },
            onSelect = {
                showIntervalDialog = false
                onIntervalChange(it)
            },
        )
    }
    if (showNightlyDialog) {
        MinutesDialog(
            titleRes = R.string.usage_allowance_night,
            options = listOf(5, 10, 15, 20, 30),
            current = settings.nightlyBorrowMinutes,
            onDismiss = { showNightlyDialog = false },
            onSelect = {
                showNightlyDialog = false
                onNightlyAllowanceChange(it)
            },
        )
    }
    if (showWeeklyDialog) {
        MinutesDialog(
            titleRes = R.string.usage_allowance_week,
            options = listOf(30, 60, 90, 120),
            current = settings.weeklyBorrowMinutes,
            onDismiss = { showWeeklyDialog = false },
            onSelect = {
                showWeeklyDialog = false
                onWeeklyAllowanceChange(it)
            },
        )
    }
}

@Composable
private fun AppRow(
    app: InstalledApp,
    iconBitmap: ImageBitmap?,
    watched: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (iconBitmap != null) {
                Image(
                    bitmap = iconBitmap,
                    contentDescription = null,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp)),
                    contentScale = ContentScale.Fit,
                )
            } else {
                Box(
                    Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(Color.White.copy(alpha = 0.08f)),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                )
                Text(
                    text = if (app.usageTodayMs > 0) {
                        stringResource(
                            R.string.usage_today,
                            MoonbellFormat.minutesText(context, app.usageTodayMs / 60_000L),
                        )
                    } else {
                        stringResource(R.string.usage_not_used_today)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                )
            }
            Checkbox(
                checked = watched,
                onCheckedChange = onToggle,
                colors = CheckboxDefaults.colors(
                    checkedColor = AuroraViolet,
                    checkmarkColor = MoonCream,
                    uncheckedColor = Color.White.copy(alpha = 0.25f),
                ),
            )
        }
    }
}

@Composable
private fun MinutesDialog(
    titleRes: Int,
    options: List<Int>,
    current: Int,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NightDeep,
        titleContentColor = TextPrimary,
        title = { Text(stringResource(titleRes)) },
        text = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                options.forEach { minutes ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelect(minutes) }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.usage_minutes_short, minutes),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (minutes == current) MoonCream else TextPrimary,
                        )
                        Spacer(Modifier.weight(1f))
                        if (minutes == current) {
                            Icon(Icons.Outlined.Check, contentDescription = null, tint = MoonCream)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel), color = TextPrimary)
            }
        },
    )
}

@Composable
private fun IntervalDialog(
    current: Int,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit,
) {
    val options = listOf(10, 15, 20, 30, 45, 60)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NightDeep,
        titleContentColor = TextPrimary,
        title = { Text(stringResource(R.string.usage_interval)) },
        text = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                options.forEach { minutes ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelect(minutes) }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.usage_interval_minutes, minutes),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (minutes == current) MoonCream else TextPrimary,
                        )
                        Spacer(Modifier.weight(1f))
                        if (minutes == current) {
                            Icon(Icons.Outlined.Check, contentDescription = null, tint = MoonCream)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel), color = TextPrimary)
            }
        },
    )
}
