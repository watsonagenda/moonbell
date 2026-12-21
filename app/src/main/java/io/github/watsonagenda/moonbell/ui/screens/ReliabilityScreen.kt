package io.github.watsonagenda.moonbell.ui.screens

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import io.github.watsonagenda.moonbell.alarm.ReliabilityTest
import io.github.watsonagenda.moonbell.data.MoonbellSettings
import io.github.watsonagenda.moonbell.data.OemGuidance
import io.github.watsonagenda.moonbell.data.SoakReport
import io.github.watsonagenda.moonbell.ui.Permissions
import io.github.watsonagenda.moonbell.ui.components.DividerLine
import io.github.watsonagenda.moonbell.ui.components.GlassPanel
import io.github.watsonagenda.moonbell.ui.components.GradientButton
import io.github.watsonagenda.moonbell.ui.components.SectionLabel
import io.github.watsonagenda.moonbell.data.AuditEntry
import io.github.watsonagenda.moonbell.data.AuditLog
import io.github.watsonagenda.moonbell.data.Diagnostics
import io.github.watsonagenda.moonbell.ui.MoonbellFormat
import io.github.watsonagenda.moonbell.ui.components.SettingRow
import io.github.watsonagenda.moonbell.ui.components.StatusDot
import io.github.watsonagenda.moonbell.ui.theme.TextPrimary
import io.github.watsonagenda.moonbell.ui.theme.TextSecondary
import io.github.watsonagenda.moonbell.ui.theme.TextTertiary
import io.github.watsonagenda.moonbell.ui.theme.Success
import io.github.watsonagenda.moonbell.ui.theme.Warning
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ReliabilityScreen(settings: MoonbellSettings, onBack: () -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var refresh by remember { mutableIntStateOf(0) }
    var testStatus by remember { mutableStateOf(ReliabilityTest.status(context)) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refresh++
                testStatus = ReliabilityTest.status(context)
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(testStatus) {
        while (testStatus == ReliabilityTest.Status.PENDING) {
            delay(2_000L)
            testStatus = ReliabilityTest.status(context)
        }
    }

    val notificationsOk = remember(refresh) { Permissions.notificationsGranted(context) }
    val exactOk = remember(refresh) { Permissions.canScheduleExactAlarms(context) }
    val fullScreenOk = remember(refresh) { Permissions.canUseFullScreenIntent(context) }
    val batteryOk = remember(refresh) { Permissions.batteryOptimizationIgnored(context) }
    val usageOk = remember(refresh) { Permissions.usageAccessGranted(context) }
    val promotedOk = remember(refresh) { Permissions.canPostPromotedNotifications(context) }
    val guide = remember { OemGuidance.guide() }
    var testMessage by remember { mutableStateOf<String?>(null) }
    var oemMessage by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 6.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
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
                        text = stringResource(R.string.reliability_title),
                        style = MaterialTheme.typography.headlineLarge,
                        color = TextPrimary,
                    )
                    Text(
                        text = stringResource(R.string.reliability_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextTertiary,
                    )
                }
            }
        }

        item { SectionLabel(stringResource(R.string.reliability_health), Modifier.padding(start = 4.dp, top = 4.dp)) }
        item { AuditSection(settings, parentRefresh = refresh) }
        item {
            GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                Column {
                    HealthRow(
                        title = stringResource(R.string.settings_notifications),
                        subtitle = stringResource(R.string.settings_notifications_desc),
                        granted = notificationsOk,
                        onClick = { Permissions.openNotificationSettings(context) },
                    )
                    DividerLine()
                    HealthRow(
                        title = stringResource(R.string.settings_exact_alarm),
                        subtitle = stringResource(R.string.settings_exact_alarm_desc),
                        granted = exactOk,
                        onClick = { Permissions.openExactAlarmSettings(context) },
                    )
                    DividerLine()
                    HealthRow(
                        title = stringResource(R.string.settings_fullscreen),
                        subtitle = stringResource(R.string.settings_fullscreen_desc),
                        granted = fullScreenOk,
                        onClick = { Permissions.openFullScreenIntentSettings(context) },
                    )
                    DividerLine()
                    HealthRow(
                        title = stringResource(R.string.settings_battery),
                        subtitle = stringResource(R.string.settings_battery_desc),
                        granted = batteryOk,
                        onClick = { Permissions.requestIgnoreBatteryOptimizations(context) },
                    )
                    DividerLine()
                    HealthRow(
                        title = stringResource(R.string.settings_usage_title),
                        subtitle = stringResource(R.string.reliability_usage_desc),
                        granted = usageOk,
                        optional = true,
                        onClick = { Permissions.openUsageAccessSettings(context) },
                    )
                    if (Build.VERSION.SDK_INT >= 36) {
                        DividerLine()
                        HealthRow(
                            title = stringResource(R.string.settings_live_card),
                            subtitle = stringResource(R.string.reliability_live_desc),
                            granted = promotedOk,
                            optional = true,
                            onClick = { Permissions.openPromotedNotificationSettings(context) },
                        )
                    }
                }
            }
        }

        item { SectionLabel(stringResource(R.string.reliability_test_title), Modifier.padding(start = 4.dp, top = 4.dp)) }
        item {
            GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.reliability_test_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                    GradientButton(
                        text = stringResource(R.string.reliability_test_button),
                        onClick = {
                            if (ReliabilityTest.schedule(context)) {
                                testMessage = null
                                testStatus = ReliabilityTest.status(context)
                            } else {
                                testMessage = context.getString(R.string.reliability_test_blocked)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    testMessage?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                    // The verifiable part: what actually happened to the last test.
                    val statusText = when (testStatus) {
                        ReliabilityTest.Status.DELIVERED -> context.getString(R.string.reliability_test_delivered)
                        ReliabilityTest.Status.DROPPED -> context.getString(R.string.reliability_test_dropped)
                        ReliabilityTest.Status.PENDING -> context.getString(R.string.reliability_test_pending)
                        ReliabilityTest.Status.IDLE -> null
                    }
                    statusText?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = when (testStatus) {
                                ReliabilityTest.Status.DELIVERED -> Success
                                ReliabilityTest.Status.DROPPED -> Warning
                                else -> TextSecondary
                            },
                        )
                    }
                }
            }
        }

        item { SectionLabel(stringResource(R.string.reliability_oem_title), Modifier.padding(start = 4.dp, top = 4.dp)) }
        item {
            GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                Column {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.reliability_oem_detected, guide.brand),
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                        listOf(
                            R.string.reliability_step_autostart,
                            R.string.reliability_step_battery,
                            R.string.reliability_step_background,
                            R.string.reliability_step_lock,
                            R.string.reliability_step_power_saver,
                        ).forEach { step ->
                            Text(
                                text = stringResource(step),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                        Text(
                            text = stringResource(R.string.reliability_oem_fallback),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextTertiary,
                        )
                    }
                    DividerLine()
                    SettingRow(
                        title = stringResource(R.string.reliability_open_autostart),
                        onClick = {
                            if (!OemGuidance.tryOpen(context, guide.autostart)) {
                                OemGuidance.openAppDetails(context)
                                oemMessage = context.getString(R.string.reliability_oem_fallback)
                            }
                        },
                    )
                    DividerLine()
                    SettingRow(
                        title = stringResource(R.string.reliability_open_power),
                        onClick = {
                            if (!OemGuidance.tryOpen(context, guide.power)) {
                                OemGuidance.openAppDetails(context)
                                oemMessage = context.getString(R.string.reliability_oem_fallback)
                            }
                        },
                    )
                    DividerLine()
                    SettingRow(
                        title = stringResource(R.string.reliability_open_app_info),
                        onClick = { OemGuidance.openAppDetails(context) },
                    )
                    DividerLine()
                    SettingRow(
                        title = stringResource(R.string.reliability_open_battery_optimization),
                        onClick = { Permissions.requestIgnoreBatteryOptimizations(context) },
                    )
                    oemMessage?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextTertiary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HealthRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    optional: Boolean = false,
    onClick: () -> Unit,
) {
    SettingRow(
        title = title,
        subtitle = subtitle,
        onClick = onClick,
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (optional) {
                    Text(
                        text = stringResource(R.string.reliability_optional),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary,
                    )
                    Spacer(Modifier.width(8.dp))
                }
                StatusDot(granted)
            }
        },
    )
}

@Composable
private fun AuditSection(settings: MoonbellSettings, parentRefresh: Int) {
    val context = LocalContext.current
    var localRefresh by remember { mutableIntStateOf(0) }
    var reportMessage by remember { mutableStateOf<String?>(null) }
    var exportMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    // AuditLog.events parses the whole ring buffer from SharedPreferences, so
    // the load runs off the main thread and reruns whenever the screen
    // resumes (parentRefresh) or the user files a report (localRefresh).
    val lastLightsOut by produceState<AuditEntry?>(null, parentRefresh, localRefresh) {
        value = withContext(Dispatchers.IO) {
            AuditLog.events(context).firstOrNull {
                it.event == AuditLog.EVENT_STEP_FIRED && it.detail == "lights_out"
            }
        }
    }
    val minutesAgo = lastLightsOut?.let {
        java.time.Duration.between(it.at(), java.time.ZonedDateTime.now()).toMinutes()
    }
    GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.audit_title),
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
            )
            Spacer(Modifier.height(8.dp))
            when {
                lastLightsOut == null -> Text(
                    text = stringResource(R.string.audit_no_data),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTertiary,
                )
                minutesAgo != null && minutesAgo <= 24 * 60 -> Text(
                    text = stringResource(
                        R.string.audit_ok,
                        MoonbellFormat.minutesText(context, minutesAgo),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = Success,
                )
                else -> Text(
                    text = stringResource(
                        R.string.audit_stale,
                        MoonbellFormat.minutesText(context, (minutesAgo ?: 0)),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = Warning,
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.audit_report_note),
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary,
            )
            Spacer(Modifier.height(8.dp))
            GradientButton(
                text = stringResource(R.string.audit_report_missed),
                onClick = {
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            Diagnostics.setEnabled(context, true)
                            Diagnostics.log(context, "Audit", "user reported last night did not ring")
                            AuditLog.bundleText(context).lineSequence().forEach { line ->
                                Diagnostics.log(context, "Audit", line)
                            }
                        }
                        val shared = Diagnostics.share(
                            context = context,
                            subject = context.getString(R.string.audit_report_subject),
                            message = context.getString(R.string.audit_report_body),
                        )
                        reportMessage = if (shared) {
                            null
                        } else {
                            context.getString(R.string.audit_report_failed)
                        }
                        localRefresh++
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            reportMessage?.let {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                )
            }
            Spacer(Modifier.height(8.dp))
            SettingRow(
                title = stringResource(R.string.soak_export),
                subtitle = stringResource(R.string.soak_export_desc),
                onClick = {
                    scope.launch {
                        val nights = withContext(Dispatchers.IO) {
                            SoakReport.nights(
                                auditEvents = AuditLog.events(context),
                                settings = settings,
                                now = java.time.ZonedDateTime.now(),
                            )
                        }
                        val shared = Diagnostics.shareText(
                            context = context,
                            text = SoakReport.renderCsv(nights),
                            subject = context.getString(R.string.soak_export_subject),
                            message = context.getString(R.string.soak_export_body),
                            fileName = "moonbell-soak.csv",
                        )
                        exportMessage = if (shared) {
                            null
                        } else {
                            context.getString(R.string.soak_export_failed)
                        }
                    }
                },
            )
            exportMessage?.let {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                )
            }
        }
    }
}
