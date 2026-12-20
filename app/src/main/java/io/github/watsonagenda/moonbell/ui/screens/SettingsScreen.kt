package io.github.watsonagenda.moonbell.ui.screens

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.watsonagenda.moonbell.R
import io.github.watsonagenda.moonbell.data.AppLanguage
import io.github.watsonagenda.moonbell.data.Backup
import io.github.watsonagenda.moonbell.data.BackupSnapshot
import io.github.watsonagenda.moonbell.data.Diagnostics
import io.github.watsonagenda.moonbell.domain.effectiveUsageEnabled
import io.github.watsonagenda.moonbell.domain.WindDownProtocol
import io.github.watsonagenda.moonbell.ui.MainUiState
import io.github.watsonagenda.moonbell.ui.Permissions
import io.github.watsonagenda.moonbell.ui.MoonbellFormat
import io.github.watsonagenda.moonbell.ui.MoonbellLinks
import io.github.watsonagenda.moonbell.ui.components.DividerLine
import io.github.watsonagenda.moonbell.ui.components.GlassPanel
import io.github.watsonagenda.moonbell.ui.components.SectionLabel
import io.github.watsonagenda.moonbell.ui.components.SettingRow
import io.github.watsonagenda.moonbell.ui.components.StatusDot
import io.github.watsonagenda.moonbell.ui.components.TimePickerDialog
import io.github.watsonagenda.moonbell.ui.theme.AuroraTeal
import io.github.watsonagenda.moonbell.ui.theme.AuroraViolet
import io.github.watsonagenda.moonbell.ui.theme.MoonCream
import io.github.watsonagenda.moonbell.ui.theme.NightDeep
import io.github.watsonagenda.moonbell.ui.theme.TextPrimary
import io.github.watsonagenda.moonbell.ui.theme.TextSecondary
import io.github.watsonagenda.moonbell.ui.theme.TextTertiary
import android.widget.Toast
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.launch
import java.time.LocalTime

@Composable
fun SettingsScreen(
    ui: MainUiState,
    openAdvanced: Boolean = false,
    showBackupRestore: Boolean = false,
    onEditBedtime: (LocalTime) -> Unit,
    onEditWake: (LocalTime) -> Unit,
    onMorningAnchorChange: (Boolean) -> Unit,
    onWhiteSpaceChange: (Boolean) -> Unit,
    onWhiteSpaceTimeChange: (LocalTime) -> Unit,
    onWindDownAudioChange: (Boolean) -> Unit,
    onDayEyeCareChange: (Boolean) -> Unit,
    onStrictChange: (Boolean) -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenUsage: () -> Unit,
    onOpenInsights: () -> Unit,
    onOpenReliability: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var picker by remember { mutableStateOf<String?>(null) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var advancedOpen by rememberSaveable { mutableStateOf(false) }
    var pendingRestore by remember { mutableStateOf<BackupSnapshot?>(null) }
    // Debug-only entry: open the Advanced fold, or surface the restore confirm
    // dialog, so CI screenshots each state without tapping through the page.
    LaunchedEffect(openAdvanced) {
        if (openAdvanced) advancedOpen = true
    }
    LaunchedEffect(showBackupRestore) {
        if (showBackupRestore) {
            pendingRestore = BackupSnapshot(
                exportedAtMs = System.currentTimeMillis(),
                appVersion = "screenshot",
                settings = ui.settings,
            )
        }
    }
    val repository = remember {
        (context.applicationContext as io.github.watsonagenda.moonbell.MoonbellApp).container.settingsRepository
    }
    val languageTag = remember { AppLanguage.stored(context) }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var refresh by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refresh++
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    val notificationsOk = remember(refresh) { Permissions.notificationsGranted(context) }
    val exactAlarmsOk = remember(refresh) { Permissions.canScheduleExactAlarms(context) }
    val batteryOk = remember(refresh) { Permissions.batteryOptimizationIgnored(context) }
    val fullScreenOk = remember(refresh) { Permissions.canUseFullScreenIntent(context) }
    val usageOk = remember(refresh) { Permissions.usageAccessGranted(context) }
    val promotedOk = remember(refresh) { Permissions.canPostPromotedNotifications(context) }
    val version = remember { versionName(context) }
    val diagnosticsEnabled = remember(refresh) { Diagnostics.isEnabled(context) }
    val diagnosticsLocation = remember(refresh) { Diagnostics.locationLabel(context) }
    val folderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            Diagnostics.setTreeUri(context, uri)
            refresh++
        }
    }

    val createBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(Backup.MIME_TYPE),
    ) { uri ->
        uri?.let { target ->
            scope.launch {
                Backup.create(context, repository, target, version).fold(
                    onSuccess = {
                        Toast.makeText(context, R.string.settings_backup_created, Toast.LENGTH_SHORT).show()
                    },
                    onFailure = {
                        Toast.makeText(context, R.string.settings_backup_failed, Toast.LENGTH_SHORT).show()
                    },
                )
            }
        }
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        uri?.let { source ->
            scope.launch {
                Backup.read(context, source).fold(
                    onSuccess = { snapshot -> pendingRestore = snapshot },
                    onFailure = {
                        Toast.makeText(context, R.string.settings_backup_failed, Toast.LENGTH_SHORT).show()
                    },
                )
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 10.dp, bottom = 132.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineLarge,
                color = TextPrimary,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        item { SectionLabel(stringResource(R.string.settings_schedule), Modifier.padding(start = 4.dp, top = 4.dp)) }
        item {
            GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                Column {
                    SettingRow(
                        title = stringResource(R.string.settings_bedtime),
                        valueText = MoonbellFormat.time(context, ui.settings.bedtime),
                        onClick = { picker = "bedtime" },
                    )
                    Text(
                        text = stringResource(
                            R.string.settings_bedtime_ladder_hint,
                            MoonbellFormat.time(
                                context,
                                WindDownProtocol.ladderStart(ui.settings.bedtime),
                            ),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextTertiary,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                    )
                    DividerLine()
                    SettingRow(
                        title = stringResource(R.string.settings_wake_time),
                        valueText = MoonbellFormat.time(context, ui.settings.wakeTime),
                        onClick = { picker = "wake" },
                    )
                    DividerLine()
                    SettingRow(
                        title = stringResource(R.string.settings_morning_anchor),
                        subtitle = stringResource(R.string.settings_morning_anchor_desc),
                        trailing = {
                            Switch(
                                checked = ui.settings.morningAnchorEnabled,
                                onCheckedChange = onMorningAnchorChange,
                                colors = SwitchDefaults.colors(
                                    checkedTrackColor = AuroraViolet.copy(alpha = 0.65f),
                                    checkedThumbColor = MoonCream,
                                ),
                            )
                        },
                    )
                    if (ui.settings.whiteSpaceEnabled) {
                        DividerLine()
                        SettingRow(
                            title = stringResource(R.string.settings_white_space_time),
                            valueText = MoonbellFormat.time(context, ui.settings.whiteSpaceTime),
                            onClick = { picker = "white_space" },
                        )
                    }
                    DividerLine()
                    SettingRow(
                        title = stringResource(R.string.settings_white_space),
                        subtitle = stringResource(R.string.settings_white_space_desc),
                        trailing = {
                            Switch(
                                checked = ui.settings.whiteSpaceEnabled,
                                onCheckedChange = onWhiteSpaceChange,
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
            GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                SettingRow(
                    title = stringResource(R.string.settings_strict),
                    subtitle = stringResource(R.string.settings_strict_desc),
                    trailing = {
                        Switch(
                            checked = ui.settings.strictMode,
                            onCheckedChange = onStrictChange,
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = AuroraViolet.copy(alpha = 0.65f),
                                checkedThumbColor = MoonCream,
                            ),
                        )
                    },
                )
            }
        }

        item {
            GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                Column {
                    SettingRow(
                        title = stringResource(R.string.settings_advanced),
                        valueText = stringResource(
                            if (advancedOpen) {
                                R.string.settings_advanced_hide
                            } else {
                                R.string.settings_advanced_show
                            },
                        ),
                        onClick = { advancedOpen = !advancedOpen },
                    )
                    if (advancedOpen) {
                        DividerLine()
                        SettingRow(
                            title = stringResource(R.string.settings_wind_down_audio),
                            subtitle = stringResource(R.string.settings_wind_down_audio_desc),
                            trailing = {
                                Switch(
                                    checked = ui.settings.windDownAudioEnabled,
                                    onCheckedChange = onWindDownAudioChange,
                                    colors = SwitchDefaults.colors(
                                        checkedTrackColor = AuroraViolet.copy(alpha = 0.65f),
                                        checkedThumbColor = MoonCream,
                                    ),
                                )
                            },
                        )
                        DividerLine()
                        SettingRow(
                            title = stringResource(R.string.settings_day_eye_care),
                            subtitle = stringResource(R.string.settings_day_eye_care_desc),
                            trailing = {
                                Switch(
                                    checked = effectiveUsageEnabled(ui.settings.dayEyeCareEnabled, usageOk),
                                    onCheckedChange = onDayEyeCareChange,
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
        }
        item {
            GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                SettingRow(
                    title = stringResource(R.string.settings_usage_title),
                    subtitle = stringResource(R.string.settings_usage_desc),
                    onClick = onOpenUsage,
                )
            }
        }
        item {
            GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                SettingRow(
                    title = stringResource(R.string.settings_insights_title),
                    subtitle = stringResource(R.string.settings_insights_desc),
                    onClick = onOpenInsights,
                )
            }
        }
        item {
            GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                SettingRow(
                    title = stringResource(R.string.settings_reliability_title),
                    subtitle = stringResource(R.string.settings_reliability_desc),
                    onClick = onOpenReliability,
                )
            }
        }
        item {
            GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                SettingRow(
                    title = stringResource(R.string.settings_language),
                    valueText = languageLabel(context, languageTag),
                    onClick = { showLanguageDialog = true },
                )
            }
        }

        item { SectionLabel(stringResource(R.string.settings_permissions), Modifier.padding(start = 4.dp, top = 4.dp)) }
        item {
            GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                Column {
                    PermissionRow(
                        title = stringResource(R.string.settings_notifications),
                        subtitle = stringResource(R.string.settings_notifications_desc),
                        granted = notificationsOk,
                        onClick = {
                            if (!notificationsOk && android.os.Build.VERSION.SDK_INT >= 33) {
                                onRequestNotifications()
                            } else {
                                Permissions.openNotificationSettings(context)
                            }
                        },
                    )
                    DividerLine()
                    PermissionRow(
                        title = stringResource(R.string.settings_exact_alarm),
                        subtitle = stringResource(R.string.settings_exact_alarm_desc),
                        granted = exactAlarmsOk,
                        onClick = { Permissions.openExactAlarmSettings(context) },
                    )
                    DividerLine()
                    PermissionRow(
                        title = stringResource(R.string.settings_battery),
                        subtitle = stringResource(R.string.settings_battery_desc),
                        granted = batteryOk,
                        onClick = { Permissions.requestIgnoreBatteryOptimizations(context) },
                    )
                    DividerLine()
                    PermissionRow(
                        title = stringResource(R.string.settings_fullscreen),
                        subtitle = stringResource(R.string.settings_fullscreen_desc),
                        granted = fullScreenOk,
                        onClick = { Permissions.openFullScreenIntentSettings(context) },
                    )
                    if (android.os.Build.VERSION.SDK_INT >= 36) {
                        DividerLine()
                        PermissionRow(
                            title = stringResource(R.string.settings_live_card),
                            subtitle = stringResource(R.string.settings_live_card_desc),
                            granted = promotedOk,
                            onClick = { Permissions.openPromotedNotificationSettings(context) },
                        )
                    }
                }
            }
        }

        if (advancedOpen) {
            item {
                SectionLabel(stringResource(R.string.settings_diagnostics), Modifier.padding(start = 4.dp, top = 4.dp))
            }
            item {
                GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                    Column {
                        SettingRow(
                            title = stringResource(R.string.diagnostics_enabled),
                            subtitle = stringResource(R.string.diagnostics_enabled_desc),
                            trailing = {
                                Switch(
                                    checked = diagnosticsEnabled,
                                    onCheckedChange = {
                                        Diagnostics.setEnabled(context, it)
                                        refresh++
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedTrackColor = AuroraViolet.copy(alpha = 0.65f),
                                        checkedThumbColor = MoonCream,
                                    ),
                                )
                            },
                        )
                        DividerLine()
                        SettingRow(
                            title = stringResource(R.string.diagnostics_location),
                            valueText = diagnosticsLocation
                                ?: stringResource(R.string.diagnostics_location_default),
                            onClick = { folderPicker.launch(null) },
                        )
                        DividerLine()
                        SettingRow(
                            title = stringResource(R.string.diagnostics_share),
                            onClick = { Diagnostics.share(context) },
                        )
                        DividerLine()
                        SettingRow(
                            title = stringResource(R.string.diagnostics_clear),
                            onClick = {
                                Diagnostics.clear(context)
                                refresh++
                            },
                        )
                    }
                }
            }
            item {
                Text(
                    text = stringResource(R.string.diagnostics_privacy),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTertiary,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }

        item { SectionLabel(stringResource(R.string.settings_backup), Modifier.padding(start = 4.dp, top = 4.dp)) }
        item {
            GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                Column {
                    SettingRow(
                        title = stringResource(R.string.settings_backup_create),
                        subtitle = stringResource(R.string.settings_backup_create_desc),
                        onClick = {
                            createBackupLauncher.launch("moonbell-backup-${LocalDate.now()}.json")
                        },
                    )
                    DividerLine()
                    SettingRow(
                        title = stringResource(R.string.settings_backup_restore),
                        subtitle = stringResource(R.string.settings_backup_restore_desc),
                        onClick = { restoreBackupLauncher.launch(arrayOf(Backup.MIME_TYPE)) },
                    )
                }
            }
        }
        item {
            Text(
                text = stringResource(R.string.settings_backup_privacy),
                style = MaterialTheme.typography.bodySmall,
                color = TextTertiary,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }

        item { SectionLabel(stringResource(R.string.settings_about), Modifier.padding(start = 4.dp, top = 4.dp)) }
        item {
            GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                Column {
                    SettingRow(
                        title = stringResource(R.string.settings_science),
                        subtitle = stringResource(R.string.settings_science_desc),
                        onClick = { Permissions.openUrl(context, MoonbellLinks.SCIENCE_DOC) },
                    )
                    DividerLine()
                    SettingRow(
                        title = stringResource(R.string.settings_github),
                        onClick = { Permissions.openUrl(context, MoonbellLinks.GITHUB) },
                    )
                    DividerLine()
                    SettingRow(
                        title = stringResource(R.string.settings_license),
                        onClick = { Permissions.openUrl(context, MoonbellLinks.LICENSE) },
                    )
                    DividerLine()
                    SettingRow(
                        title = stringResource(R.string.settings_version, version),
                    )
                }
            }
        }
    }

    when (picker) {
        "bedtime" -> TimePickerDialog(
            title = stringResource(R.string.picker_bedtime_title),
            initial = ui.settings.bedtime,
            onDismiss = { picker = null },
            onConfirm = {
                picker = null
                onEditBedtime(it)
            },
        )
        "wake" -> TimePickerDialog(
            title = stringResource(R.string.picker_wake_title),
            initial = ui.settings.wakeTime,
            onDismiss = { picker = null },
            onConfirm = {
                picker = null
                onEditWake(it)
            },
        )
        "white_space" -> TimePickerDialog(
            title = stringResource(R.string.settings_white_space_time),
            initial = ui.settings.whiteSpaceTime,
            onDismiss = { picker = null },
            onConfirm = {
                picker = null
                onWhiteSpaceTimeChange(it)
            },
        )
    }

    if (showLanguageDialog) {
        LanguageDialog(
            current = languageTag,
            onDismiss = { showLanguageDialog = false },
            onSelect = { tag ->
                showLanguageDialog = false
                AppLanguage.set(context, tag)
                AppLanguage.findActivity(context)?.recreate()
            },
        )
    }
    pendingRestore?.let { snapshot ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            containerColor = NightDeep,
            titleContentColor = TextPrimary,
            title = { Text(stringResource(R.string.settings_backup_restore_confirm_title)) },
            text = {
                Text(
                    text = stringResource(
                        R.string.settings_backup_restore_confirm_body,
                        backupDateLabel(context, snapshot.exportedAtMs),
                        snapshot.settings.cumulativeNights,
                        snapshot.settings.usageEvents.size,
                        snapshot.settings.experimentHistory.size,
                    ),
                    color = TextSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingRestore = null
                        scope.launch {
                            Backup.restore(repository, snapshot).fold(
                                onSuccess = {
                                    Toast.makeText(context, R.string.settings_backup_restored, Toast.LENGTH_SHORT).show()
                                },
                                onFailure = {
                                    Toast.makeText(context, R.string.settings_backup_failed, Toast.LENGTH_SHORT).show()
                                },
                            )
                        }
                    },
                ) {
                    Text(stringResource(R.string.settings_backup_restore_confirm_positive), color = AuroraTeal)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestore = null }) {
                    Text(stringResource(R.string.action_cancel), color = TextPrimary)
                }
            },
        )
    }

}

@Composable
private fun LanguageDialog(
    current: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
) {
    val options = listOf(
        AppLanguage.SYSTEM to stringResource(R.string.settings_language_system),
        AppLanguage.CHINESE to stringResource(R.string.language_chinese),
        AppLanguage.ENGLISH to stringResource(R.string.language_english),
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NightDeep,
        titleContentColor = TextPrimary,
        title = { Text(stringResource(R.string.settings_language)) },
        text = {
            Column(Modifier.fillMaxWidth()) {
                options.forEach { (tag, label) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelect(tag) }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (tag == current) MoonCream else TextPrimary,
                        )
                        Spacer(Modifier.weight(1f))
                        if (tag == current) {
                            Text(text = "✓", style = MaterialTheme.typography.titleMedium, color = MoonCream)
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

private fun languageLabel(context: Context, tag: String): String = when (tag) {
    AppLanguage.SYSTEM -> context.getString(R.string.settings_language_system)
    AppLanguage.ENGLISH -> context.getString(R.string.language_english)
    else -> context.getString(R.string.language_chinese)
}

@Composable
private fun PermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    onClick: () -> Unit,
) {
    SettingRow(
        title = title,
        subtitle = subtitle,
        onClick = onClick,
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusDot(granted)
                Text(
                    text = stringResource(if (granted) R.string.settings_granted else R.string.settings_enable),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (granted) TextSecondary else AuroraTeal,
                )
            }
        },
    )
}

private fun versionName(context: Context): String = try {
    context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0.1.0"
} catch (_: Exception) {
    "0.1.0"
}

private fun backupDateLabel(context: Context, epochMs: Long): String =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        .withLocale(context.resources.configuration.locales[0])
        .format(Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()))
