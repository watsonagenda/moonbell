package io.github.watsonagenda.moonbell.ui.screens

import android.content.Context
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.watsonagenda.moonbell.R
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
import io.github.watsonagenda.moonbell.ui.theme.TextPrimary
import io.github.watsonagenda.moonbell.ui.theme.TextSecondary
import io.github.watsonagenda.moonbell.ui.theme.TextTertiary
import java.time.LocalTime

@Composable
fun SettingsScreen(
    ui: MainUiState,
    onEditBedtime: (LocalTime) -> Unit,
    onEditWake: (LocalTime) -> Unit,
    onStrictChange: (Boolean) -> Unit,
    onRequestNotifications: () -> Unit,
) {
    val context = LocalContext.current
    var picker by remember { mutableStateOf<String?>(null) }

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
    val version = remember { versionName(context) }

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
                    DividerLine()
                    SettingRow(
                        title = stringResource(R.string.settings_wake_time),
                        valueText = MoonbellFormat.time(context, ui.settings.wakeTime),
                        onClick = { picker = "wake" },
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
                }
            }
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
    }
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
