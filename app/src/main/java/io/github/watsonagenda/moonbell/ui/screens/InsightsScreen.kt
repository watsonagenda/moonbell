package io.github.watsonagenda.moonbell.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.watsonagenda.moonbell.R
import io.github.watsonagenda.moonbell.data.AuditLog
import io.github.watsonagenda.moonbell.data.InsightsCsv
import io.github.watsonagenda.moonbell.domain.ExperimentComparison
import io.github.watsonagenda.moonbell.domain.InsightsEngine
import io.github.watsonagenda.moonbell.domain.ExperimentResultDirection
import io.github.watsonagenda.moonbell.domain.ExperimentArchive
import io.github.watsonagenda.moonbell.domain.InsightsReport
import io.github.watsonagenda.moonbell.domain.NightInsight
import io.github.watsonagenda.moonbell.domain.RitualStepSpec
import io.github.watsonagenda.moonbell.domain.WindDownProtocol
import io.github.watsonagenda.moonbell.domain.canKeepExperimentResult
import io.github.watsonagenda.moonbell.domain.resultDirection
import io.github.watsonagenda.moonbell.ui.MainUiState
import io.github.watsonagenda.moonbell.ui.components.GlassPanel
import io.github.watsonagenda.moonbell.ui.components.GradientButton
import io.github.watsonagenda.moonbell.ui.components.SectionLabel
import io.github.watsonagenda.moonbell.ui.theme.AuroraTeal
import io.github.watsonagenda.moonbell.ui.theme.AuroraViolet
import io.github.watsonagenda.moonbell.ui.theme.MoonCream
import io.github.watsonagenda.moonbell.ui.theme.NightDeep
import io.github.watsonagenda.moonbell.ui.theme.Success
import io.github.watsonagenda.moonbell.ui.theme.TextOnAccent
import io.github.watsonagenda.moonbell.ui.theme.TextPrimary
import io.github.watsonagenda.moonbell.ui.theme.TextSecondary
import io.github.watsonagenda.moonbell.ui.theme.TextTertiary
import io.github.watsonagenda.moonbell.ui.theme.Warning
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToLong

private val SHORT_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("M/d")

@Composable
fun InsightsScreen(
    ui: MainUiState,
    onBack: () -> Unit,
    onOpenUsage: () -> Unit,
    onStartExperiment: (String, Int) -> Unit,
    onStopExperiment: () -> Unit,
    onKeepExperiment: () -> Unit,
    onRepeatExperiment: (ExperimentArchive) -> Unit,
    onClearHistory: () -> Unit,
) {
    val context = LocalContext.current
    var periodDays by rememberSaveable { mutableIntStateOf(7) }
    var pendingExperiment by remember { mutableStateOf<String?>(null) }
    var experimentDelta by rememberSaveable { mutableIntStateOf(30) }
    var experimentLater by rememberSaveable { mutableStateOf(false) }
    val report = remember(ui.settings, ui.now, periodDays) {
        InsightsEngine.report(
            settings = ui.settings,
            now = ui.now,
            periodDays = periodDays,
            auditEvents = AuditLog.events(context),
        )
    }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val ok = runCatching {
            context.contentResolver.openOutputStream(uri)?.use { output ->
                output.write(InsightsCsv.render(report).toByteArray(Charsets.UTF_8))
            } != null
        }.getOrDefault(false)
        Toast.makeText(
            context,
            if (ok) R.string.insights_export_done else R.string.insights_export_failed,
            Toast.LENGTH_SHORT,
        ).show()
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
                Text(
                    text = stringResource(R.string.insights_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = TextPrimary,
                )
            }
        }
        item {
            Text(
                text = stringResource(R.string.insights_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
            )
        }
        item {
            PeriodSelector(
                periodDays = periodDays,
                onSelect = { periodDays = it },
            )
        }
        item {
            SummaryCard(
                report = report,
                morningAnchorEnabled = ui.settings.morningAnchorEnabled,
                lateNightEnabled = ui.settings.lateNightPullBackEnabled &&
                    ui.settings.usageNudgesEnabled &&
                    ui.settings.watchedPackages.isNotEmpty(),
                onTryExperiment = onStartExperiment,
                onOpenUsage = onOpenUsage,
            )
        }
        item {
            SectionLabel(stringResource(R.string.insights_chart_title), Modifier.padding(start = 4.dp))
        }
        item {
            ChartCard(report)
        }
        item {
            SectionLabel(stringResource(R.string.insights_borrow_title), Modifier.padding(start = 4.dp))
        }
        item {
            BorrowCard(report)
        }
        item {
            SectionLabel(stringResource(R.string.insights_weekday_title), Modifier.padding(start = 4.dp))
        }
        item {
            WeekdayCard(report)
        }
        item {
            SectionLabel(stringResource(R.string.insights_regularity_title), Modifier.padding(start = 4.dp))
        }
        item {
            RegularityCard(report)
        }
        item {
            SectionLabel(stringResource(R.string.insights_experiment_title), Modifier.padding(start = 4.dp))
        }
        item {
            ExperimentCard(
                report = report,
                settings = ui.settings,
                onChoose = { key ->
                    val spec = WindDownProtocol.steps.firstOrNull { it.key == key }
                    if (spec != null) {
                        val base = ui.settings.stepOffsets[key] ?: spec.offsetMinutes
                        val earlier = deltaOptions(base, earlier = true)
                        val later = deltaOptions(base, earlier = false)
                        experimentLater = earlier.isEmpty()
                        val amounts = if (experimentLater) later else earlier
                        experimentDelta = amounts.lastOrNull { it <= 30 }
                            ?: amounts.firstOrNull()
                            ?: 30
                    }
                    pendingExperiment = key
                },
                onStop = onStopExperiment,
                onKeep = onKeepExperiment,
                onRepeat = onRepeatExperiment,
                onClearHistory = onClearHistory,
            )
        }
        item {
            GradientButton(
                text = stringResource(R.string.insights_export),
                onClick = {
                    exportLauncher.launch("moonbell-insights-${report.end}.csv")
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            Text(
                text = stringResource(R.string.insights_privacy),
                style = MaterialTheme.typography.bodySmall,
                color = TextTertiary,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            )
        }
    }

    pendingExperiment?.let { key ->
        val spec = WindDownProtocol.steps.firstOrNull { it.key == key }
        if (spec != null) {
            val base = ui.settings.stepOffsets[key] ?: spec.offsetMinutes
            // Same bounds as the ritual editor: the moved step must stay
            // between 720 minutes before lights-out and five minutes before it.
            val earlierOptions = deltaOptions(base, earlier = true)
            val laterOptions = deltaOptions(base, earlier = false)
            val amounts = if (experimentLater) laterOptions else earlierOptions
            val selectedAmount = if (experimentDelta in amounts) {
                experimentDelta
            } else {
                amounts.firstOrNull() ?: experimentDelta
            }
            AlertDialog(
                onDismissRequest = { pendingExperiment = null },
                containerColor = NightDeep,
                titleContentColor = TextPrimary,
                title = { Text(stringResource(R.string.insights_experiment_confirm_title)) },
                text = {
                    Column {
                        val direction = stringResource(
                            if (experimentLater) {
                                R.string.insights_experiment_sentence_later
                            } else {
                                R.string.insights_experiment_sentence_earlier
                            },
                        )
                        Text(
                            text = stringResource(
                                R.string.insights_experiment_confirm_text,
                                stringResource(spec.titleRes),
                                direction,
                                selectedAmount,
                            ),
                            color = TextSecondary,
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = stringResource(R.string.insights_experiment_amount),
                            style = MaterialTheme.typography.labelMedium,
                            color = TextTertiary,
                        )
                        Spacer(Modifier.height(8.dp))
                        DirectionSelector(
                            later = experimentLater,
                            earlierAvailable = earlierOptions.isNotEmpty(),
                            laterAvailable = laterOptions.isNotEmpty(),
                            onSelect = { later ->
                                experimentLater = later
                                val options = if (later) laterOptions else earlierOptions
                                if (experimentDelta !in options) {
                                    experimentDelta = options.firstOrNull() ?: experimentDelta
                                }
                            },
                        )
                        if (laterOptions.isEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.insights_experiment_no_later),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextTertiary,
                            )
                        }
                        if (earlierOptions.isEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.insights_experiment_no_earlier),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextTertiary,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        DeltaSelector(
                            options = amounts,
                            delta = selectedAmount,
                            onSelect = { experimentDelta = it },
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            pendingExperiment = null
                            onStartExperiment(
                                key,
                                if (experimentLater) selectedAmount else -selectedAmount,
                            )
                        },
                        enabled = amounts.isNotEmpty(),
                    ) {
                        Text(stringResource(R.string.insights_experiment_start), color = MoonCream)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { pendingExperiment = null }) {
                        Text(stringResource(R.string.action_cancel), color = TextPrimary)
                    }
                },
            )
        }
    }
}

@Composable
private fun PeriodSelector(periodDays: Int, onSelect: (Int) -> Unit) {
    val options = listOf(
        7 to R.string.insights_period_week,
        30 to R.string.insights_period_month,
    )
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { (days, labelRes) ->
            val selected = periodDays == days
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (selected) Color.White.copy(alpha = 0.12f) else Color.Transparent)
                    .selectable(
                        selected = selected,
                        onClick = { onSelect(days) },
                        role = Role.Tab,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(labelRes),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (selected) MoonCream else TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun SummaryCard(
    report: InsightsReport,
    morningAnchorEnabled: Boolean,
    lateNightEnabled: Boolean,
    onTryExperiment: (String, Int) -> Unit,
    onOpenUsage: () -> Unit,
) {
    GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(26.dp)) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Outlined.BarChart,
                    contentDescription = null,
                    tint = AuroraViolet,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(
                        R.string.insights_confirmed,
                        report.confirmedNights,
                        report.periodDays,
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.insights_semantics_note),
                style = MaterialTheme.typography.bodySmall,
                color = TextTertiary,
            )
            report.averageDelayMinutes?.let { average ->
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(
                        R.string.insights_avg_delay,
                        delayLabel(average.roundToLong()),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
                val previous = report.previousAverageDelayMinutes
                if (previous != null) {
                    val diff = average - previous
                    val trend = when {
                        abs(diff) < 2 -> stringResource(
                            R.string.insights_trend_same,
                            report.periodDays,
                        )
                        diff > 0 -> stringResource(
                            R.string.insights_trend_more,
                            report.periodDays,
                            diff.roundToLong(),
                        )
                        else -> stringResource(
                            R.string.insights_trend_less,
                            report.periodDays,
                            abs(diff).roundToLong(),
                        )
                    }
                    Text(
                        text = trend,
                        style = MaterialTheme.typography.bodySmall,
                        color = when {
                            diff < -2 -> Success
                            diff > 2 -> Warning
                            else -> TextTertiary
                        },
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile(
                    value = stringResource(R.string.insights_borrowed, report.borrowedMinutes),
                    modifier = Modifier.weight(1f),
                )
                StatTile(
                    value = stringResource(R.string.insights_nudges, report.nudgeCount),
                    modifier = Modifier.weight(1f),
                )
            }
            report.topApp?.let {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.insights_top_app, it),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTertiary,
                )
            }
            if (morningAnchorEnabled) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(
                        if (report.morningAnchorNoteCount > 0) {
                            R.string.insights_wake_notes_count
                        } else {
                            R.string.insights_wake_notes_empty
                        },
                        report.morningAnchorNoteCount,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTertiary,
                )
            }
            if (lateNightEnabled) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(
                        R.string.insights_late_night_count,
                        report.lateNightReminderCount,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTertiary,
                )
                TryOneThingButton(
                    suggestion = stringResource(R.string.insights_try_late_night),
                    onClick = onOpenUsage,
                )
            }
            if (report.confirmedNights == 0) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.insights_no_data),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTertiary,
                )
            } else if ((report.averageDelayMinutes ?: 0.0) > 5.0) {
                Spacer(Modifier.height(8.dp))
                TryOneThingButton(
                    suggestion = stringResource(R.string.insights_try_phone_away),
                    onClick = { onTryExperiment("phone_away", 30) },
                )
            }
        }
    }
}

/** A one-tap suggestion: try a specific experiment to improve this metric. */
@Composable
private fun TryOneThingButton(suggestion: String, onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Text(
            text = stringResource(R.string.insights_try_one_thing),
            style = MaterialTheme.typography.labelMedium,
            color = AuroraTeal,
        )
        Text(
            text = " · $suggestion",
            style = MaterialTheme.typography.labelMedium,
            color = TextTertiary,
        )
    }
}

@Composable
private fun StatTile(value: String, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
        )
    }
}

@Composable
private fun ChartCard(report: InsightsReport) {
    GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(26.dp)) {
        Column(Modifier.padding(16.dp)) {
            if (report.nights.isEmpty()) {
                Text(
                    text = stringResource(R.string.insights_chart_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextTertiary,
                )
            } else {
                DelayChart(report.nights)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .width(14.dp)
                            .height(2.dp)
                            .background(Color.White.copy(alpha = 0.3f)),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.insights_chart_legend),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = SHORT_DATE.format(report.nights.first().night),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary,
                    )
                    Text(
                        text = SHORT_DATE.format(report.nights.last().night),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary,
                    )
                }
            }
        }
    }
}

@Composable
private fun DelayChart(nights: List<NightInsight>) {
    val average = nights.map { it.delayMinutes.toDouble() }.average().roundToLong()
    val description = stringResource(
        R.string.insights_chart_desc,
        nights.size,
        delayLabel(average),
    )
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(132.dp)
            .semantics { contentDescription = description },
    ) {
        val baselineY = size.height * 0.62f
        val maxAbs = max(45f, nights.maxOf { abs(it.delayMinutes).toFloat() })
        val slot = size.width / nights.size
        val barWidth = (slot * 0.62f).coerceAtMost(18.dp.toPx()).coerceAtLeast(2.dp.toPx())
        val radius = barWidth / 2f
        drawLine(
            color = Color.White.copy(alpha = 0.18f),
            start = Offset(0f, baselineY),
            end = Offset(size.width, baselineY),
            strokeWidth = 1.dp.toPx(),
        )
        nights.forEachIndexed { index, night ->
            val value = night.delayMinutes.toFloat()
            val up = baselineY - 8.dp.toPx()
            val down = size.height - baselineY - 8.dp.toPx()
            val height = (abs(value) / maxAbs) * if (value >= 0f) up else down
            val top = if (value >= 0f) baselineY - height else baselineY
            val color = when {
                value > 2f -> MoonCream
                value < -2f -> AuroraTeal
                else -> TextTertiary
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(index * slot + (slot - barWidth) / 2f, top),
                size = Size(barWidth, max(2.dp.toPx(), height)),
                cornerRadius = CornerRadius(radius, radius),
            )
        }
    }
}

@Composable
private fun BorrowCard(report: InsightsReport) {
    GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(26.dp)) {
        Column(Modifier.padding(16.dp)) {
            val comparison = report.borrowComparison
            if (comparison == null) {
                Text(
                    text = stringResource(R.string.insights_borrow_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextTertiary,
                )
            } else {
                Text(
                    text = stringResource(
                        R.string.insights_borrow_counts,
                        comparison.borrowedNights,
                        comparison.plainNights,
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextTertiary,
                )
                Spacer(Modifier.height(6.dp))
                val diff = comparison.differenceMinutes
                val phrase = when {
                    abs(diff) < 2 -> stringResource(R.string.insights_borrow_same)
                    diff > 0 -> stringResource(R.string.insights_borrow_more, diff.roundToLong())
                    else -> stringResource(R.string.insights_borrow_less, abs(diff).roundToLong())
                }
                Text(
                    text = stringResource(R.string.insights_borrow_text, phrase),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (diff > 2) Warning else Success,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.insights_correlation_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                )
            }
        }
    }
}

@Composable
private fun WeekdayCard(report: InsightsReport) {
    GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(26.dp)) {
        Column(Modifier.padding(16.dp)) {
            val comparison = report.weekdayComparison
            if (comparison == null) {
                Text(
                    text = stringResource(R.string.insights_weekday_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextTertiary,
                )
            } else {
                Text(
                    text = stringResource(
                        R.string.insights_weekday_counts,
                        comparison.weekdayNights,
                        comparison.weekendNights,
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextTertiary,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(
                        R.string.insights_weekday_text,
                        delayLabel(comparison.weekdayAverageDelay.roundToLong()),
                        delayLabel(comparison.weekendAverageDelay.roundToLong()),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(4.dp))
                val diff = comparison.differenceMinutes
                val phrase = when {
                    abs(diff) < 2 -> stringResource(R.string.insights_weekday_same)
                    diff > 0 -> stringResource(R.string.insights_weekday_more, diff.roundToLong())
                    else -> stringResource(R.string.insights_weekday_less, abs(diff).roundToLong())
                }
                Text(
                    text = phrase,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (diff > 2) Warning else Success,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.insights_weekday_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                )
            }
        }
    }
}

@Composable
private fun RegularityCard(report: InsightsReport) {
    GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(26.dp)) {
        Column(Modifier.padding(16.dp)) {
            val summary = report.regularity
            if (summary == null) {
                Text(
                    text = stringResource(R.string.insights_regularity_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextTertiary,
                )
            } else {
                Text(
                    text = pluralStringResource(
                        R.plurals.insights_regularity_counts,
                        summary.pairedNights,
                        summary.pairedNights,
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextTertiary,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(
                        R.string.insights_regularity_text,
                        summary.averageChangeMinutes.roundToLong(),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(4.dp))
                val average = summary.averageChangeMinutes
                val band = when {
                    average <= 15.0 -> stringResource(R.string.insights_regularity_steady)
                    average <= 45.0 -> stringResource(R.string.insights_regularity_wobbly)
                    else -> stringResource(R.string.insights_regularity_irregular)
                }
                Text(
                    text = band,
                    style = MaterialTheme.typography.titleSmall,
                    color = when {
                        average <= 15.0 -> Success
                        average <= 45.0 -> TextSecondary
                        else -> Warning
                    },
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.insights_regularity_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                )
                if (average > 45.0) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.insights_try_fixed_wake),
                        style = MaterialTheme.typography.labelMedium,
                        color = AuroraTeal,
                    )
                }
            }
        }
    }
}

/**
 * A repeat replays the archived direction and amount, so it only fits while
 * the step still has room for it inside the ritual editor's bounds. A kept
 * later experiment, for example, leaves the step where repeating it would
 * cross lights-out — the row hides the action instead of dead-ending.
 */
private fun repeatFits(
    record: ExperimentArchive,
    settings: io.github.watsonagenda.moonbell.data.MoonbellSettings,
): Boolean {
    val spec = WindDownProtocol.steps.firstOrNull { it.key == record.stepKey } ?: return false
    if (record.stepKey in settings.disabledStepKeys) return false
    val base = settings.stepOffsets[record.stepKey] ?: spec.offsetMinutes
    return (base + record.deltaMinutes) in -720..-5
}

@Composable
private fun ExperimentCard(
    report: InsightsReport,
    settings: io.github.watsonagenda.moonbell.data.MoonbellSettings,
    onChoose: (String) -> Unit,
    onStop: () -> Unit,
    onKeep: () -> Unit,
    onRepeat: (ExperimentArchive) -> Unit,
    onClearHistory: () -> Unit,
) {
    GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(26.dp)) {
        Column(Modifier.padding(16.dp)) {
            val comparison = report.experiment
            if (comparison == null) {
                Text(
                    text = stringResource(R.string.insights_experiment_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.insights_experiment_choose),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextTertiary,
                )
                val options = WindDownProtocol.steps.filter {
                    it.key != "lights_out" && it.key !in settings.disabledStepKeys &&
                        stepCanExperiment(it, settings)
                }
                options.forEach { spec ->
                    ExperimentOption(spec = spec, onClick = { onChoose(spec.key) })
                }
                if (report.experimentHistory.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(Color.White.copy(alpha = 0.06f)),
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.insights_history_title),
                            style = MaterialTheme.typography.labelMedium,
                            color = TextTertiary,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = onClearHistory) {
                            Text(
                                text = stringResource(R.string.insights_history_clear),
                                style = MaterialTheme.typography.labelMedium,
                                color = TextTertiary,
                            )
                        }
                    }
                    report.experimentHistory
                        .sortedByDescending { it.startEpochDay }
                        .forEach { record ->
                            ExperimentHistoryRow(
                                record = record,
                                onRepeat = if (repeatFits(record, settings)) {
                                    { onRepeat(record) }
                                } else {
                                    null
                                },
                            )
                        }
                }
            } else {
                ExperimentResult(comparison, settings.experimentHistory, onStop, onKeep)
            }
        }
    }
}

@Composable
private fun ExperimentOption(spec: RitualStepSpec, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Outlined.Science,
            contentDescription = null,
            tint = AuroraTeal,
            modifier = Modifier.size(17.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = stringResource(spec.titleRes),
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimary,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = stringResource(R.string.insights_experiment_adjust),
            style = MaterialTheme.typography.labelMedium,
            color = AuroraTeal,
        )
    }
}

private val DELTA_AMOUNTS = listOf(15, 30, 45, 60)

/**
 * Amounts whose moved target stays inside the ritual editor's bounds
 * (-720..-5 minutes relative to lights-out). Checked in both directions, so a
 * step that sits outside the range (from older builds) only offers moves that
 * bring it back in, and an empty list means that direction cannot start.
 */
private fun deltaOptions(base: Int, earlier: Boolean): List<Int> = DELTA_AMOUNTS.filter {
    (if (earlier) base - it else base + it) in -720..-5
}

/** Whether any experiment direction has room for this step. */
private fun stepCanExperiment(
    spec: RitualStepSpec,
    settings: io.github.watsonagenda.moonbell.data.MoonbellSettings,
): Boolean {
    val base = settings.stepOffsets[spec.key] ?: spec.offsetMinutes
    return deltaOptions(base, earlier = true).isNotEmpty() ||
        deltaOptions(base, earlier = false).isNotEmpty()
}

@Composable
private fun DirectionSelector(
    later: Boolean,
    earlierAvailable: Boolean,
    laterAvailable: Boolean,
    onSelect: (Boolean) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(false, true).forEach { isLater ->
            val selected = later == isLater
            val enabled = if (isLater) laterAvailable else earlierAvailable
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        when {
                            selected -> Color.White.copy(alpha = 0.14f)
                            enabled -> Color.White.copy(alpha = 0.05f)
                            else -> Color.White.copy(alpha = 0.03f)
                        },
                    )
                    .selectable(
                        selected = selected,
                        enabled = enabled,
                        onClick = { onSelect(isLater) },
                        role = Role.RadioButton,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(
                        if (isLater) {
                            R.string.insights_experiment_dir_later
                        } else {
                            R.string.insights_experiment_dir_earlier
                        },
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = when {
                        selected -> MoonCream
                        enabled -> TextSecondary
                        else -> TextTertiary.copy(alpha = 0.45f)
                    },
                )
            }
        }
    }
}

@Composable
private fun DeltaSelector(options: List<Int>, delta: Int, onSelect: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { minutes ->
            val selected = delta == minutes
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (selected) {
                            Color.White.copy(alpha = 0.14f)
                        } else {
                            Color.White.copy(alpha = 0.05f)
                        },
                    )
                    .selectable(
                        selected = selected,
                        onClick = { onSelect(minutes) },
                        role = Role.RadioButton,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.insights_experiment_minutes, minutes),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) MoonCream else TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun deltaPhrase(deltaMinutes: Int): String = stringResource(
    if (deltaMinutes > 0) {
        R.string.insights_experiment_phrase_later
    } else {
        R.string.insights_experiment_phrase_earlier
    },
    abs(deltaMinutes),
)

@Composable
private fun ExperimentResult(
    comparison: ExperimentComparison,
    history: List<ExperimentArchive>,
    onStop: () -> Unit,
    onKeep: () -> Unit,
) {
    val spec = WindDownProtocol.steps.firstOrNull { it.key == comparison.experiment.stepKey }
    if (spec != null) {
        Text(
            text = stringResource(
                R.string.insights_experiment_running,
                stringResource(spec.titleRes),
                deltaPhrase(comparison.experiment.deltaMinutes),
            ),
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
        )
    }
    Spacer(Modifier.height(2.dp))
    Text(
        text = when {
            comparison.active -> stringResource(
                R.string.insights_experiment_active,
                comparison.daysLeft,
            )
            comparison.finished -> stringResource(R.string.insights_experiment_finished)
            // Lights-out had already passed when it was started, so it begins
            // with the next night instead of claiming the night in progress.
            else -> stringResource(R.string.insights_experiment_upcoming)
        },
        style = MaterialTheme.typography.labelMedium,
        color = if (comparison.active) AuroraTeal else TextTertiary,
    )
    Spacer(Modifier.height(10.dp))
    val baseline = comparison.baselineAverageDelay
    val during = comparison.experimentAverageDelay
    if (baseline == null || during == null) {
        Text(
            text = stringResource(R.string.insights_experiment_waiting),
            style = MaterialTheme.typography.bodySmall,
            color = TextTertiary,
        )
    } else {
        Text(
            text = stringResource(
                R.string.insights_experiment_baseline,
                delayLabel(baseline.roundToLong()),
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
        )
        Text(
            text = stringResource(
                R.string.insights_experiment_during,
                delayLabel(during.roundToLong()),
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
        )
        val diff = comparison.differenceMinutes
        if (diff != null) {
            val direction = comparison.resultDirection()
            val phrase = when {
                abs(diff) < 2 -> stringResource(R.string.insights_experiment_change_same)
                diff > 0 -> stringResource(
                    R.string.insights_experiment_change_more,
                    diff.roundToLong(),
                )
                else -> stringResource(
                    R.string.insights_experiment_change_less,
                    abs(diff).roundToLong(),
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.insights_experiment_change, phrase),
                style = MaterialTheme.typography.titleSmall,
                color = when (direction) {
                    ExperimentResultDirection.EXPECTED -> Success
                    ExperimentResultDirection.OPPOSITE -> Warning
                    else -> TextTertiary
                },
            )
            ExperimentDirectionNote(direction)
        }
    }
    Spacer(Modifier.height(8.dp))
    Text(
        text = stringResource(R.string.insights_correlation_note),
        style = MaterialTheme.typography.labelSmall,
        color = TextTertiary,
    )
    Text(
        text = stringResource(R.string.insights_experiment_regression_note),
        style = MaterialTheme.typography.labelSmall,
        color = TextTertiary,
    )
    Spacer(Modifier.height(6.dp))
    if (comparison.finished) {
        if (canKeepExperimentResult(
                comparison.experiment,
                comparison,
                history,
            )
        ) {
            TextButton(onClick = onKeep) {
                Text(
                    text = stringResource(R.string.insights_experiment_keep),
                    color = if (comparison.resultDirection() == ExperimentResultDirection.EXPECTED) {
                        Success
                    } else {
                        TextPrimary
                    },
                )
            }
        } else {
            Text(
                text = stringResource(R.string.insights_experiment_repeat_to_decide),
                style = MaterialTheme.typography.bodySmall,
                color = TextTertiary,
            )
        }
    }
    TextButton(onClick = onStop) {
        Text(
            text = stringResource(R.string.insights_experiment_stop),
            color = MoonCream,
        )
    }
}

@Composable
private fun ExperimentHistoryRow(record: ExperimentArchive, onRepeat: (() -> Unit)?) {
    val spec = WindDownProtocol.steps.firstOrNull { it.key == record.stepKey } ?: return
    val baseline = record.baselineAverageDelay
    val during = record.experimentAverageDelay
    val diff = record.differenceMinutes
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 10.dp),
    ) {
        Text(
            text = stringResource(
                R.string.insights_history_entry,
                stringResource(spec.titleRes),
                deltaPhrase(record.deltaMinutes),
            ),
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimary,
        )
        Text(
            text = stringResource(
                R.string.insights_history_span,
                SHORT_DATE.format(record.start),
                SHORT_DATE.format(record.end),
                record.baselineNights,
                record.experimentNights,
            ),
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary,
        )
        if (baseline != null && during != null) {
            Text(
                text = stringResource(
                    R.string.insights_history_result,
                    delayLabel(baseline.roundToLong()),
                    delayLabel(during.roundToLong()),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
            if (diff != null) {
                val direction = record.resultDirection()
                val phrase = when {
                    abs(diff) < 2 -> stringResource(R.string.insights_experiment_change_same)
                    diff > 0 -> stringResource(
                        R.string.insights_experiment_change_more,
                        diff.roundToLong(),
                    )
                    else -> stringResource(
                        R.string.insights_experiment_change_less,
                        abs(diff).roundToLong(),
                    )
                }
                Text(
                    text = stringResource(R.string.insights_experiment_change, phrase),
                    style = MaterialTheme.typography.labelMedium,
                    color = when (direction) {
                        ExperimentResultDirection.EXPECTED -> Success
                        ExperimentResultDirection.OPPOSITE -> Warning
                        else -> TextTertiary
                    },
                )
                ExperimentDirectionNote(direction)
            }
        } else {
            Text(
                text = stringResource(R.string.insights_history_no_result),
                style = MaterialTheme.typography.bodySmall,
                color = TextTertiary,
            )
        }
        if (record.applied) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.insights_history_kept),
                style = MaterialTheme.typography.labelSmall,
                color = Success,
            )
        }
        if (onRepeat != null) {
            TextButton(
                onClick = onRepeat,
                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
            ) {
                Text(
                    text = stringResource(R.string.insights_history_repeat),
                    style = MaterialTheme.typography.labelMedium,
                    color = AuroraTeal,
                )
            }
        }
    }
}

@Composable
private fun ExperimentDirectionNote(direction: ExperimentResultDirection?) {
    if (direction != ExperimentResultDirection.OPPOSITE) return
    Text(
        text = stringResource(R.string.insights_experiment_change_opposite),
        style = MaterialTheme.typography.bodySmall,
        color = Warning,
    )
}

@Composable
private fun delayLabel(minutes: Long): String = when {
    abs(minutes) <= 2 -> stringResource(R.string.insights_delay_on_time)
    minutes > 0 -> stringResource(R.string.insights_delay_late, minutes)
    else -> stringResource(R.string.insights_delay_early, abs(minutes))
}
