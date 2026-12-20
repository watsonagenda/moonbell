package io.github.watsonagenda.moonbell.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.watsonagenda.moonbell.R
import io.github.watsonagenda.moonbell.domain.ReminderReadiness
import io.github.watsonagenda.moonbell.domain.WindDownProtocol
import io.github.watsonagenda.moonbell.ui.MoonbellFormat
import io.github.watsonagenda.moonbell.ui.components.DividerLine
import io.github.watsonagenda.moonbell.ui.components.CrescentMoon
import io.github.watsonagenda.moonbell.ui.components.GlassPanel
import io.github.watsonagenda.moonbell.ui.components.GradientButton
import io.github.watsonagenda.moonbell.ui.components.SettingRow
import io.github.watsonagenda.moonbell.ui.components.TimePickerDialog
import io.github.watsonagenda.moonbell.ui.theme.AuroraViolet
import io.github.watsonagenda.moonbell.ui.theme.AuroraTeal
import io.github.watsonagenda.moonbell.ui.theme.MoonCream
import io.github.watsonagenda.moonbell.ui.theme.TextPrimary
import io.github.watsonagenda.moonbell.ui.theme.TextSecondary
import io.github.watsonagenda.moonbell.ui.theme.TextTertiary
import io.github.watsonagenda.moonbell.ui.theme.Warning
import java.time.LocalTime

@Composable
fun OnboardingScreen(
    initialBedtime: LocalTime,
    initialWake: LocalTime,
    notificationsGranted: Boolean,
    exactAlarmsOk: Boolean,
    onRequestNotifications: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onSkip: (LocalTime, LocalTime) -> Unit,
    onStart: (LocalTime, LocalTime) -> Unit,
) {
    val screenContext = LocalContext.current
    var page by remember { mutableIntStateOf(0) }
    var bedtime by remember { mutableStateOf(initialBedtime) }
    var wake by remember { mutableStateOf(initialWake) }
    var picker by remember { mutableStateOf<String?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 28.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = { onSkip(bedtime, wake) }) {
                Text(stringResource(R.string.onboarding_skip), color = TextTertiary)
            }
        }

        Box(Modifier.weight(1f)) {
            AnimatedContent(
                targetState = page,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "onboarding-page",
            ) { current ->
                when (current) {
                    0 -> OnboardingConceptPage()
                    1 -> OnboardingBedtimePage(
                        bedtime = bedtime,
                        wake = wake,
                        bedtimeText = MoonbellFormat.time(screenContext, bedtime),
                        wakeText = MoonbellFormat.time(screenContext, wake),
                        onEditBedtime = { picker = "bedtime" },
                        onEditWake = { picker = "wake" },
                        readiness = ReminderReadiness(notificationsGranted, exactAlarmsOk),
                        onRequestNotifications = onRequestNotifications,
                        onOpenExactAlarmSettings = onOpenExactAlarmSettings,
                    )
                }
            }
        }

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
        ) {
            repeat(2) { index ->
                Box(
                    Modifier
                        .padding(horizontal = 4.dp)
                        .size(if (index == page) 8.dp else 6.dp)
                        .clip(CircleShape)
                        .background(if (index == page) MoonCream else Color.White.copy(alpha = 0.18f)),
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        GradientButton(
            text = stringResource(if (page < 1) R.string.onboarding_next else R.string.onboarding_start),
            onClick = {
                if (page < 1) page++ else onStart(bedtime, wake)
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(30.dp))
    }

    when (picker) {
        "bedtime" -> TimePickerDialog(
            title = stringResource(R.string.picker_bedtime_title),
            initial = bedtime,
            onDismiss = { picker = null },
            onConfirm = {
                picker = null
                bedtime = it
            },
        )
        "wake" -> TimePickerDialog(
            title = stringResource(R.string.picker_wake_title),
            initial = wake,
            onDismiss = { picker = null },
            onConfirm = {
                picker = null
                wake = it
            },
        )
    }
}

@Composable
private fun OnboardingConceptPage() {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(24.dp))
        CrescentMoon(size = 148.dp)
        Spacer(Modifier.height(26.dp))
        Text(
            text = stringResource(R.string.onboarding_title_1),
            style = MaterialTheme.typography.headlineLarge,
            color = TextPrimary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.onboarding_body_1),
            style = MaterialTheme.typography.bodyLarge,
            color = TextSecondary,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun OnboardingBedtimePage(
    bedtime: LocalTime,
    wake: LocalTime,
    bedtimeText: String,
    wakeText: String,
    onEditBedtime: () -> Unit,
    onEditWake: () -> Unit,
    readiness: ReminderReadiness,
    onRequestNotifications: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
) {
    val context = LocalContext.current
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(24.dp))
        Text(
            text = stringResource(R.string.onboarding_title_2),
            style = MaterialTheme.typography.headlineLarge,
            color = TextPrimary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(
                R.string.onboarding_body_2,
                MoonbellFormat.time(context, WindDownProtocol.ladderStart(bedtime)),
            ),
            style = MaterialTheme.typography.bodyLarge,
            color = TextSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(30.dp))
        GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(26.dp)) {
            Column {
                SettingRow(
                    title = stringResource(R.string.onboarding_bedtime_label),
                    valueText = bedtimeText,
                    onClick = onEditBedtime,
                )
                SettingRow(
                    title = stringResource(R.string.onboarding_wake_label),
                    valueText = wakeText,
                    onClick = onEditWake,
                )
            }
        }
        val inBedHours = if (wake.isAfter(bedtime)) {
            java.time.Duration.between(bedtime, wake).toHours()
        } else {
            java.time.Duration.between(bedtime, wake).plusHours(24).toHours()
        }
        if (inBedHours > 10) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.onboarding_duration_hint, inBedHours),
                style = MaterialTheme.typography.bodySmall,
                color = Warning,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(26.dp))
        Text(
            text = stringResource(R.string.onboarding_reassurance),
            style = MaterialTheme.typography.bodySmall,
            color = TextTertiary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(18.dp))
        GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(26.dp)) {
            Column {
                OnboardingPermissionRow(
                    icon = Icons.Outlined.NotificationsActive,
                    title = stringResource(R.string.onboarding_notifications),
                    subtitle = stringResource(R.string.onboarding_notifications_desc),
                    granted = readiness.notificationsGranted,
                    enabled = !readiness.notificationsGranted,
                    onClick = onRequestNotifications,
                )
                if (!readiness.exactRemindersGranted) {
                    DividerLine()
                    OnboardingPermissionRow(
                        icon = Icons.Outlined.Alarm,
                        title = stringResource(R.string.settings_exact_alarm),
                        subtitle = stringResource(R.string.onboarding_exact_reminders_desc),
                        granted = false,
                        onClick = onOpenExactAlarmSettings,
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingPermissionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    SettingRow(
        title = title,
        subtitle = subtitle,
        enabled = enabled,
        onClick = onClick,
        trailing = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (granted) AuroraTeal else AuroraViolet,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = stringResource(if (granted) R.string.settings_granted else R.string.settings_enable),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (granted) TextSecondary else AuroraViolet,
                )
            }
        },
    )
}
