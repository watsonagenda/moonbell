package io.github.watsonagenda.moonbell.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeState
import io.github.watsonagenda.moonbell.R
import io.github.watsonagenda.moonbell.domain.PlannedStep
import io.github.watsonagenda.moonbell.domain.ReminderPermission
import io.github.watsonagenda.moonbell.domain.ReminderReadiness
import io.github.watsonagenda.moonbell.domain.RitualStepKind
import io.github.watsonagenda.moonbell.domain.UsageLedger
import io.github.watsonagenda.moonbell.domain.WindDownProtocol
import io.github.watsonagenda.moonbell.ui.MainUiState
import io.github.watsonagenda.moonbell.ui.MoonbellFormat
import io.github.watsonagenda.moonbell.ui.components.CrescentMoon
import io.github.watsonagenda.moonbell.ui.components.DividerLine
import io.github.watsonagenda.moonbell.ui.components.GlassPanel
import io.github.watsonagenda.moonbell.ui.components.GradientButton
import io.github.watsonagenda.moonbell.ui.components.IconCircle
import io.github.watsonagenda.moonbell.ui.components.MoonOrbit
import io.github.watsonagenda.moonbell.ui.components.RitualStepRow
import io.github.watsonagenda.moonbell.ui.components.SectionLabel
import io.github.watsonagenda.moonbell.ui.components.SettingRow
import io.github.watsonagenda.moonbell.ui.theme.AuroraTeal
import io.github.watsonagenda.moonbell.ui.theme.Danger
import io.github.watsonagenda.moonbell.ui.theme.MoonCream
import io.github.watsonagenda.moonbell.ui.theme.Success
import io.github.watsonagenda.moonbell.ui.theme.TextPrimary
import io.github.watsonagenda.moonbell.ui.theme.TextSecondary
import io.github.watsonagenda.moonbell.ui.theme.TextTertiary
import io.github.watsonagenda.moonbell.ui.theme.Warning
import java.time.temporal.ChronoUnit
import kotlin.math.abs

@Composable
fun TonightScreen(
    ui: MainUiState,
    onAck: () -> Unit,
    onOpenAmbient: () -> Unit,
    onOpenInsights: () -> Unit,
    onOpenUsage: () -> Unit,
    readiness: ReminderReadiness,
    onOpenNotifications: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    audioPlaying: Boolean = false,
    onToggleAudio: () -> Unit = {},
    hazeState: HazeState? = null,
    heroHaze: Boolean = true,
    toolsInitiallyOpen: Boolean = false,
) {
    val context = LocalContext.current
    var toolsOpen by rememberSaveable { mutableStateOf(toolsInitiallyOpen) }
    val weekStart = remember(ui.now) { UsageLedger.weekStart(ui.now.toLocalDate()) }
    val usedTonight = UsageLedger.usedTonight(ui.settings, ui.nightOf)
    val usedWeek = UsageLedger.usedThisWeek(ui.settings, weekStart)
    val recap = remember(ui.settings.usageEvents, ui.now, weekStart) {
        UsageLedger.recap(ui.settings.usageEvents, ui.now, weekStart)
    }
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Spacer(Modifier.height(0.dp))
        if (!readiness.isReady) {
            PermissionStatusLine(
                readiness = readiness,
                onOpenNotifications = onOpenNotifications,
                onOpenExactAlarmSettings = onOpenExactAlarmSettings,
            )
        }
        HeaderRow(ui)
        ui.nextStep?.let { NextUpCard(ui, it) }
        HeroCard(ui, if (heroHaze) hazeState else null)
        if (ui.morningInsightsAvailable) {
            MorningInsightsLine(onOpenInsights)
        }
        if (ui.experimentLineVisible) {
            ExperimentLine(ui, onOpenInsights)
        }
        if (ui.settings.windDownAudioEnabled && !ui.acked) {
            RainCard(audioPlaying, onToggleAudio)
        }
        TonightToolsCard(
            ui = ui,
            recap = recap,
            usedTonight = usedTonight,
            usedWeek = usedWeek,
            expanded = toolsOpen,
            onToggleExpanded = { toolsOpen = !toolsOpen },
            onOpenAmbient = onOpenAmbient,
            onOpenUsage = onOpenUsage,
        )
        Column(Modifier.padding(top = 8.dp, start = 4.dp)) {
            SectionLabel(text = stringResource(R.string.home_tonight_ritual))
            ui.plan.steps.firstOrNull { it.spec.key != "lights_out" }?.let { first ->
                Text(
                    text = stringResource(
                        R.string.home_ritual_window,
                        MoonbellFormat.time(context, first.at.toLocalTime()),
                        MoonbellFormat.time(context, ui.settings.bedtime),
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                )
            }
        }
        ui.plan.steps.forEach { step ->
            RitualStepRow(
                step = step,
                state = ui.plan.stateOf(step, ui.now),
                timeText = MoonbellFormat.time(context, step.at.toLocalTime()),
                caption = if (step.spec.kind == RitualStepKind.CUTOFF) {
                    stringResource(
                        R.string.step_cutoff_until,
                        MoonbellFormat.time(context, ui.settings.bedtime),
                    )
                } else {
                    null
                },
                cutoffInEffect = ui.plan.cutoffWindowOpen(step, ui.now),
            )
        }
        when {
            ui.acked -> GoodNightCard(ui)
            ui.pastBedtime || ui.nearBedtime -> AckCard(ui, onAck)
        }
        Spacer(Modifier.height(120.dp))
    }
}

@Composable
private fun HeaderRow(ui: MainUiState) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = MoonbellFormat.dateLabel(ui.now).uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = TextTertiary,
                letterSpacing = 1.4.sp,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(ui.greetingRes),
                style = MaterialTheme.typography.headlineLarge,
                color = TextPrimary,
            )
        }
        if (ui.settings.cumulativeNights > 0) {
            GlassPanel(shape = CircleShape) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        Icons.Outlined.DarkMode,
                        contentDescription = null,
                        tint = MoonCream,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = stringResource(R.string.home_streak, ui.settings.cumulativeNights),
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun MorningInsightsLine(onOpenInsights: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .clickable(onClick = onOpenInsights)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            Icons.Outlined.BarChart,
            contentDescription = null,
            tint = AuroraTeal,
            modifier = Modifier.size(15.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.insights_morning_title),
                style = MaterialTheme.typography.labelMedium,
                color = AuroraTeal,
            )
            Text(
                text = stringResource(R.string.insights_morning_desc),
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary,
            )
        }
    }
}

@Composable
private fun HeroCard(ui: MainUiState, hazeState: HazeState?) {
    val context = LocalContext.current
    GlassPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(32.dp),
        hazeState = hazeState,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(56.dp)) {
                MoonOrbit(size = 56.dp)
                CrescentMoon(size = 36.dp)
            }
            Text(
                text = MoonbellFormat.time(context, ui.settings.bedtime),
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary,
            )
            Text(
                text = stringResource(R.string.home_lights_out).uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
                letterSpacing = 2.2.sp,
            )
            Spacer(Modifier.height(14.dp))
            CountdownChip(ui)
            Spacer(Modifier.height(14.dp))
            RitualProgress(ui)
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(
                    R.string.home_sleep_window,
                    "${MoonbellFormat.time(context, ui.bedtime.toLocalTime())} → " +
                        "${MoonbellFormat.time(context, ui.wake.toLocalTime())} · " +
                        MoonbellFormat.minutesText(context, ui.sleepWindowMinutes),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = TextTertiary,
            )
        }
    }
}

/**
 * A compact line under the hero card: the running 7-day experiment (which
 * night the user is on) or, once it is over, a prompt to review the result.
 * Tapping opens the insights page.
 */
@Composable
private fun ExperimentLine(ui: MainUiState, onOpenInsights: () -> Unit) {
    val experiment = ui.settings.experiment ?: return
    val spec = WindDownProtocol.steps.firstOrNull { it.key == experiment.stepKey } ?: return
    // The page's bed-night, not the wall-clock date: after midnight the night in
    // progress still belongs to the previous evening.
    val night = ui.nightOf
    val finished = night.isAfter(experiment.end)
    if (!finished && !experiment.isActive(night)) return
    val text = if (finished) {
        stringResource(R.string.home_experiment_done)
    } else {
        val phrase = stringResource(
            if (experiment.deltaMinutes > 0) {
                R.string.insights_experiment_phrase_later
            } else {
                R.string.insights_experiment_phrase_earlier
            },
            abs(experiment.deltaMinutes),
        )
        stringResource(
            R.string.home_experiment_running,
            stringResource(spec.titleRes),
            phrase,
            ChronoUnit.DAYS.between(experiment.start, night).toInt() + 1,
        )
    }
    val tint = if (finished) Success else AuroraTeal
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .clickable(onClick = onOpenInsights)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            Icons.Outlined.Science,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = tint,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun CountdownChip(ui: MainUiState) {
    val context = LocalContext.current
    val text = when {
        ui.acked -> stringResource(R.string.home_goodnight_title)
        ui.pastBedtime -> stringResource(R.string.home_lights_out_passed)
        else -> stringResource(R.string.home_in, MoonbellFormat.minutesText(context, ui.minutesToBedtime))
    }
    val tint = when {
        ui.acked -> Success
        ui.pastBedtime -> Danger
        else -> MoonCream
    }
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.06f))
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(tint))
        Text(text = text, style = MaterialTheme.typography.labelLarge, color = tint)
    }
}

@Composable
private fun RitualProgress(ui: MainUiState) {
    val total = ui.plan.steps.size
    if (total <= 0) return
    val done = if (ui.acked) {
        total
    } else {
        ui.plan.steps.count { !it.at.isAfter(ui.now) }
    }
    val complete = done >= total
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Outlined.BarChart,
                contentDescription = null,
                tint = TextTertiary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.home_ritual_progress),
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.home_ritual_progress_count, done, total),
                style = MaterialTheme.typography.labelSmall,
                color = if (complete) Success else TextSecondary,
            )
        }
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.08f)),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(done.toFloat() / total)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(if (complete) Success.copy(alpha = 0.8f) else MoonCream.copy(alpha = 0.7f)),
            )
        }
    }
}

@Composable
private fun NextUpCard(ui: MainUiState, step: PlannedStep) {
    val context = LocalContext.current
    val minutes = java.time.temporal.ChronoUnit.MINUTES.between(ui.now, step.at).coerceAtLeast(0)
    GlassPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconCircle(icon = step.spec.icon, size = 52.dp, tint = MoonCream)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.home_next_up).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                    letterSpacing = 1.4.sp,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(step.spec.titleRes),
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = MoonbellFormat.time(context, step.at.toLocalTime()),
                    style = MaterialTheme.typography.titleMedium,
                    color = MoonCream,
                )
                Text(
                    text = stringResource(R.string.home_in, MoonbellFormat.minutesText(context, minutes)),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                )
            }
        }
    }
}

@Composable
private fun RainCard(playing: Boolean, onToggle: () -> Unit) {
    GlassPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.audio_card_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
                Text(
                    text = stringResource(if (playing) R.string.audio_playing else R.string.audio_card_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (playing) MoonCream else TextTertiary,
                )
            }
            TextButton(onClick = onToggle) {
                Text(
                    text = stringResource(if (playing) R.string.audio_stop else R.string.audio_play),
                    color = MoonCream,
                )
            }
        }
    }
}

@Composable
private fun TonightToolsCard(
    ui: MainUiState,
    recap: io.github.watsonagenda.moonbell.domain.UsageRecap,
    usedTonight: Int,
    usedWeek: Int,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onOpenAmbient: () -> Unit,
    onOpenUsage: () -> Unit,
) {
    GlassPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
    ) {
        Column {
            SettingRow(
                title = stringResource(R.string.home_tools_title),
                subtitle = stringResource(R.string.home_tools_summary, usedTonight),
                valueText = stringResource(
                    if (expanded) R.string.home_tools_hide else R.string.home_tools_show,
                ),
                onClick = onToggleExpanded,
            )
            if (expanded) {
                DividerLine()
                SettingRow(
                    title = stringResource(R.string.ambient_card_title),
                    subtitle = stringResource(R.string.ambient_card_desc),
                    valueText = stringResource(R.string.ambient_enter),
                    onClick = onOpenAmbient,
                )
                DividerLine()
                SettingRow(
                    title = stringResource(R.string.usage_budget_tonight),
                    valueText = stringResource(R.string.usage_budget_used, usedTonight),
                )
                DividerLine()
                SettingRow(
                    title = stringResource(R.string.usage_budget_week),
                    valueText = stringResource(R.string.usage_budget_used, usedWeek),
                )
                DividerLine()
                Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                    val recapText = if (
                        recap.totalReplies == 0 &&
                        recap.pullBackCount == 0 &&
                        recap.keptCount == 0
                    ) {
                        stringResource(R.string.usage_recap_empty)
                    } else if (recap.totalReplies > 0) {
                        stringResource(
                            R.string.usage_recap_summary,
                            recap.totalReplies,
                            recap.borrowedMinutes,
                        )
                    } else {
                        stringResource(R.string.usage_recap_title)
                    }
                    Text(
                        text = recapText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                    )
                    if (recap.pullBackCount > 0) {
                        Spacer(Modifier.height(4.dp))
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
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.usage_recap_kept, recap.keptCount),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                }
                DividerLine()
                SettingRow(
                    title = stringResource(R.string.usage_recap_title),
                    subtitle = stringResource(R.string.settings_usage_desc),
                    valueText = stringResource(R.string.action_open),
                    onClick = onOpenUsage,
                )
            }
        }
    }
}

@Composable
private fun AckCard(ui: MainUiState, onAck: () -> Unit) {
    val prompt = if (ui.pastBedtime) {
        stringResource(R.string.home_past_lights_out)
    } else {
        stringResource(R.string.home_ack_prompt)
    }
    GlassPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        borderColors = listOf(Danger.copy(alpha = 0.55f), Color.Transparent),
    ) {
        Column(Modifier.padding(18.dp)) {
            Text(
                text = prompt,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
            )
            Spacer(Modifier.height(14.dp))
            GradientButton(
                text = stringResource(R.string.home_im_in_bed),
                onClick = onAck,
                modifier = Modifier.fillMaxWidth(),
                icon = Icons.Outlined.DarkMode,
            )
        }
    }
}

@Composable
private fun GoodNightCard(ui: MainUiState) {
    val context = LocalContext.current
    GlassPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Success.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.DarkMode,
                    contentDescription = null,
                    tint = Success,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text(
                    text = if (ui.cleanTonight) {
                        stringResource(R.string.home_goodnight_clean_title)
                    } else {
                        stringResource(R.string.home_goodnight_title)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
                Text(
                    text = stringResource(
                        if (ui.cleanTonight) R.string.home_goodnight_clean_body else R.string.home_goodnight_body,
                        MoonbellFormat.time(context, ui.wake.toLocalTime()),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun PermissionStatusLine(
    readiness: ReminderReadiness,
    onOpenNotifications: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
) {
    val message = stringResource(
        R.string.home_reminder_not_ready,
        when (readiness.primaryMissing) {
            ReminderPermission.EXACT_REMINDERS -> stringResource(R.string.home_missing_exact_reminders)
            ReminderPermission.NOTIFICATIONS, null -> stringResource(R.string.home_missing_notifications)
        },
    )
    val target: () -> Unit = when (readiness.primaryMissing) {
        ReminderPermission.EXACT_REMINDERS -> onOpenExactAlarmSettings
        ReminderPermission.NOTIFICATIONS, null -> onOpenNotifications
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Warning.copy(alpha = 0.14f))
            .clickable(onClick = target)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Outlined.NotificationsActive,
            contentDescription = message,
            tint = Warning,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = TextPrimary,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = stringResource(R.string.action_fix),
            style = MaterialTheme.typography.labelMedium,
            color = AuroraTeal,
        )
    }
}
