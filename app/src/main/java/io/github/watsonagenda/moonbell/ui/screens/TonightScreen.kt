package io.github.watsonagenda.moonbell.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeState
import io.github.watsonagenda.moonbell.R
import io.github.watsonagenda.moonbell.domain.PlannedStep
import io.github.watsonagenda.moonbell.domain.ReminderPermission
import io.github.watsonagenda.moonbell.domain.ReminderReadiness
import io.github.watsonagenda.moonbell.domain.RitualStepKind
import io.github.watsonagenda.moonbell.domain.RingMarker
import io.github.watsonagenda.moonbell.domain.RitualFold
import io.github.watsonagenda.moonbell.domain.activeCutoffs
import io.github.watsonagenda.moonbell.domain.isStillWindingWindow
import io.github.watsonagenda.moonbell.domain.nextRingStep
import io.github.watsonagenda.moonbell.domain.nextTonightStep
import io.github.watsonagenda.moonbell.domain.futureUndoneCount
import io.github.watsonagenda.moonbell.domain.ringMarkerAngles
import io.github.watsonagenda.moonbell.domain.shouldAllowFifteenMore
import io.github.watsonagenda.moonbell.domain.StepState
import io.github.watsonagenda.moonbell.domain.tonightRingMinute
import io.github.watsonagenda.moonbell.domain.tonightRingProgress
import io.github.watsonagenda.moonbell.domain.UsageLedger
import io.github.watsonagenda.moonbell.domain.WindDownProtocol
import io.github.watsonagenda.moonbell.ui.MainUiState
import io.github.watsonagenda.moonbell.ui.MoonbellFormat
import io.github.watsonagenda.moonbell.ui.components.DividerLine
import io.github.watsonagenda.moonbell.ui.components.GlassPanel
import io.github.watsonagenda.moonbell.ui.components.GradientButton
import io.github.watsonagenda.moonbell.ui.components.RitualStepRow
import io.github.watsonagenda.moonbell.ui.components.SectionLabel
import io.github.watsonagenda.moonbell.ui.components.SettingRow
import io.github.watsonagenda.moonbell.ui.theme.AuroraTeal
import io.github.watsonagenda.moonbell.ui.theme.Danger
import io.github.watsonagenda.moonbell.ui.theme.MoonCream
import io.github.watsonagenda.moonbell.ui.theme.MoonWarm
import io.github.watsonagenda.moonbell.ui.theme.Success
import io.github.watsonagenda.moonbell.ui.theme.TextPrimary
import io.github.watsonagenda.moonbell.ui.theme.TextSecondary
import io.github.watsonagenda.moonbell.ui.theme.TextTertiary
import io.github.watsonagenda.moonbell.ui.theme.Warning
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private const val TOMORROW_NOTE_MAX_CHARS = 500

@Composable
fun TonightScreen(
    ui: MainUiState,
    onAck: () -> Unit,
    onStepDone: (String) -> Unit = {},
    onCallItForTonight: () -> Unit = {},
    onBorrowFifteen: () -> Unit = {},
    onTomorrowNote: (String?) -> Unit = {},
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
    var showAllSteps by rememberSaveable { mutableStateOf(false) }
    val screenNow = tonightRingMinute(ui.now)
    val pastBedtime = !screenNow.isBefore(ui.bedtime)
    val nearBedtime = !screenNow.isBefore(ui.bedtime.minusMinutes(15))
    val weekStart = remember(ui.now) { UsageLedger.weekStart(ui.now.toLocalDate()) }
    val usedTonight = UsageLedger.usedTonight(ui.settings, ui.nightOf)
    val usedWeek = UsageLedger.usedThisWeek(ui.settings, weekStart)
    val recap = remember(ui.settings.usageEvents, ui.now, weekStart) {
        UsageLedger.recap(ui.settings.usageEvents, ui.now, weekStart)
    }
    val enabledKeys = ui.plan.steps.mapTo(mutableSetOf()) { it.spec.key }
    val doneKeys = ui.settings.doneStepKeysTonight
        .takeIf { ui.settings.stepDoneNightEpochDay == ui.nightOf.toEpochDay() }
        ?: emptySet()
    val currentTomorrowNote = ui.settings.tomorrowNote
        ?.takeIf { ui.settings.tomorrowNoteDeliveryNightEpochDay == ui.nightOf.plusDays(1).toEpochDay() }
    val futureUndoneSteps = futureUndoneCount(ui.plan, screenNow, doneKeys)
    val exitsAvailable = !ui.acked &&
        isStillWindingWindow(ui.nightOf, ui.settings.bedtime, screenNow)
    val (visibleSpecs, hiddenCount) = RitualFold.visibleAndHidden(
        plan = ui.plan,
        now = screenNow,
        offsetOverrides = ui.settings.stepOffsets,
        availableKeys = enabledKeys,
    )
    val visibleSteps = visibleSpecs.mapNotNull { spec ->
        ui.plan.steps.firstOrNull { it.spec.key == spec.key }
    }
    val folded = !showAllSteps
    val stepsToShow = if (folded) visibleSteps else ui.plan.steps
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
        TonightRingHero(
            ui = ui,
            hazeState = if (heroHaze) hazeState else null,
            ringNow = screenNow,
            doneKeys = doneKeys,
        )
        if (exitsAvailable && futureUndoneSteps > 0) {
            StillWindingCard(
                undoneStepCount = futureUndoneSteps,
                canBorrow = shouldAllowFifteenMore(ui.settings, ui.nightOf),
                tomorrowNote = currentTomorrowNote,
                onCallItForTonight = onCallItForTonight,
                onBorrowFifteen = onBorrowFifteen,
                onTomorrowNote = onTomorrowNote,
            )
        }
        // The bedside actions (confirm / good night) belong to the hero: once
        // the ring reaches lights-out the primary one-tap action must stay
        // visible at the top of the screen instead of landing behind the
        // floating bottom navigation, where the long list pushes it off.
        when {
            ui.acked -> GoodNightCard(ui)
            pastBedtime || nearBedtime -> AckCard(ui, pastBedtime, onAck)
        }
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
        stepsToShow.forEach { step ->
            val isDone = step.spec.key in doneKeys
            RitualStepRow(
                step = step,
                state = if (isDone) StepState.PAST else ui.plan.stateOf(step, screenNow),
                timeText = MoonbellFormat.time(context, step.at.toLocalTime()),
                caption = if (step.spec.kind == RitualStepKind.CUTOFF) {
                    stringResource(
                        R.string.step_cutoff_until,
                        MoonbellFormat.time(context, ui.settings.bedtime),
                    )
                } else {
                    null
                },
                cutoffInEffect = ui.plan.cutoffWindowOpen(step, screenNow),
                isDone = isDone,
                onDone = if (step.spec.key == "lights_out") null else ({ onStepDone(step.spec.key) }),
            )
        }
        if (hiddenCount > 0) {
            GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                val settled = folded && visibleSteps.isEmpty()
                SettingRow(
                    title = stringResource(
                        if (settled) {
                            R.string.ritual_fold_title_settled
                        } else {
                            R.string.ritual_fold_title
                        },
                    ),
                    subtitle = if (folded && !settled) {
                        pluralStringResource(
                            R.plurals.home_steps_fold_summary,
                            hiddenCount,
                            hiddenCount,
                        )
                    } else {
                        null
                    },
                    valueText = stringResource(
                        if (folded) {
                            R.string.settings_advanced_show
                        } else {
                            R.string.settings_advanced_hide
                        },
                    ),
                    onClick = { showAllSteps = !showAllSteps },
                )
            }
        }
        Spacer(Modifier.height(132.dp))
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
private fun TonightRingHero(
    ui: MainUiState,
    hazeState: HazeState?,
    ringNow: ZonedDateTime,
    doneKeys: Set<String>,
) {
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
            TonightRing(ui, ringNow)
            Spacer(Modifier.height(14.dp))
            val ordinaryTotal = ui.plan.steps.count { it.spec.key != "lights_out" }
            val ordinaryDone = ui.plan.steps.count {
                it.spec.key != "lights_out" && it.spec.key in doneKeys
            }
            nextRingStep(ui.plan, ringNow, doneKeys)?.let { step ->
                NextUpLine(
                    step = step,
                    ringNow = ringNow,
                    doneCount = ordinaryDone,
                    totalCount = ordinaryTotal,
                )
            }
            ActiveCutoffsLine(activeCutoffs(ui.plan, ringNow))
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

@Immutable
private data class TonightRingScene(
    val progress: Float,
    val markers: List<RingMarker>,
)

@Composable
private fun TonightRing(ui: MainUiState, ringNow: java.time.ZonedDateTime) {
    val context = LocalContext.current
    val doneKeys = ui.settings.doneStepKeysTonight
        .takeIf { ui.settings.stepDoneNightEpochDay == ui.nightOf.toEpochDay() }
        ?: emptySet()
    // The root clock refreshes on aligned twenty-second boundaries. Quantising
    // to its minute bucket changes the Canvas input at most once a minute, and
    // the :20/:40 recompositions skip the Canvas body.
    val scene = remember(
        ringNow,
        ui.bedtime,
        ui.settings.doneStepKeysTonight,
        ui.settings.stepDoneNightEpochDay,
        ui.settings.disabledStepKeys,
        ui.settings.stepOffsets,
    ) {
        TonightRingScene(
            progress = tonightRingProgress(ui.plan, ringNow),
            markers = ringMarkerAngles(ui.plan, ringNow, doneKeys),
        )
    }
    val remainingMinutes = ChronoUnit.MINUTES.between(ringNow, ui.bedtime).coerceAtLeast(0)
    val countdown = "${remainingMinutes / 60}:${(remainingMinutes % 60).toString().padStart(2, '0')}"
    val lightsOut = MoonbellFormat.time(context, ui.bedtime.toLocalTime())
    val atOrPastBedtime = !ringNow.isBefore(ui.bedtime)
    val ringDescription = if (atOrPastBedtime) {
        stringResource(R.string.home_ring_description_full, lightsOut)
    } else {
        stringResource(R.string.home_ring_description, countdown, lightsOut)
    }
    TonightRingCanvas(
        scene = scene,
        ringDescription = ringDescription,
        centerText = if (atOrPastBedtime) {
            stringResource(R.string.home_ring_lights_out_reached)
        } else {
            stringResource(R.string.home_tonight_countdown, countdown)
        },
        lightsOutText = stringResource(R.string.home_lights_out_at, lightsOut),
    )
}

@Composable
private fun TonightRingCanvas(
    scene: TonightRingScene,
    ringDescription: String,
    centerText: String,
    lightsOutText: String,
) {
    Box(
        modifier = Modifier
            .size(232.dp)
            .clearAndSetSemantics { contentDescription = ringDescription },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 12.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(
                color = Color.White.copy(alpha = 0.12f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            if (scene.progress > 0f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        0f to MoonWarm,
                        1f to MoonCream,
                    ),
                    startAngle = -90f,
                    sweepAngle = 360f * scene.progress,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
            val trackRadius = size.minDimension / 2f - stroke / 2f
            scene.markers.forEach { marker ->
                val radians = Math.toRadians((marker.angle - 90f).toDouble())
                val center = Offset(
                    x = size.width / 2f + trackRadius * cos(radians).toFloat(),
                    y = size.height / 2f + trackRadius * sin(radians).toFloat(),
                )
                drawCircle(
                    color = MoonCream,
                    radius = if (marker.isNext) 6.dp.toPx() else 3.dp.toPx(),
                    center = center,
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerText,
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary,
                textAlign = TextAlign.Center,
            )
            Text(
                text = lightsOutText,
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
            )
        }
    }
}

@Composable
private fun NextUpLine(
    step: PlannedStep,
    ringNow: java.time.ZonedDateTime,
    doneCount: Int,
    totalCount: Int,
) {
    val context = LocalContext.current
    val minutes = ChronoUnit.MINUTES.between(ringNow, step.at).coerceAtLeast(0)
    val text = if (doneCount > 0) {
        R.string.home_next_up_progress_line
    } else {
        R.string.home_next_up_line
    }
    Text(
        text = stringResource(
            text,
            doneCount,
            totalCount,
            MoonbellFormat.time(context, step.at.toLocalTime()),
            stringResource(step.spec.titleRes),
            MoonbellFormat.minutesText(context, minutes),
        ),
        style = MaterialTheme.typography.labelLarge,
        color = TextPrimary,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
    )
}

@Composable
private fun ActiveCutoffsLine(cutoffs: List<PlannedStep>) {
    if (cutoffs.isEmpty()) return
    val context = LocalContext.current
    var expanded by rememberSaveable(cutoffs.size) { mutableStateOf(false) }
    val canExpand = cutoffs.size > 1
    val status = stringResource(R.string.step_cutoff_in_effect)
    val line = if (canExpand) {
        stringResource(R.string.home_cutoffs_in_effect, status, cutoffs.size)
    } else {
        val cutoff = cutoffs.single()
        stringResource(
            R.string.home_cutoff_in_effect_detail,
            stringResource(cutoff.spec.titleRes),
            MoonbellFormat.time(context, cutoff.at.toLocalTime()),
            status,
        )
    }
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (canExpand) {
                        Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(role = Role.Button) { expanded = !expanded }
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = 4.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = line,
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
                textAlign = if (canExpand) TextAlign.End else TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            if (canExpand) {
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = stringResource(
                        if (expanded) {
                            R.string.home_cutoffs_collapse
                        } else {
                            R.string.home_cutoffs_expand
                        },
                    ),
                    tint = TextTertiary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        if (canExpand && expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                cutoffs.forEach { cutoff ->
                    Text(
                        text = stringResource(
                            R.string.home_cutoff_detail,
                            stringResource(cutoff.spec.titleRes),
                            MoonbellFormat.time(context, cutoff.at.toLocalTime()),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun StillWindingCard(
    undoneStepCount: Int,
    canBorrow: Boolean,
    tomorrowNote: String?,
    onCallItForTonight: () -> Unit,
    onBorrowFifteen: () -> Unit,
    onTomorrowNote: (String?) -> Unit,
) {
    var editingTomorrowNote by rememberSaveable { mutableStateOf(false) }
    GlassPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
    ) {
        Column(Modifier.padding(18.dp)) {
            Text(
                text = stringResource(R.string.home_still_winding_title),
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
            )
            Text(
                text = pluralStringResource(
                    R.plurals.home_still_winding_steps_left,
                    undoneStepCount,
                    undoneStepCount,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TextButton(
                    enabled = canBorrow,
                    onClick = onBorrowFifteen,
                ) {
                    Text(
                        text = stringResource(
                            if (canBorrow) R.string.home_borrow_fifteen else R.string.home_borrow_fifteen_used,
                        ),
                        color = if (canBorrow) MoonCream else TextTertiary,
                    )
                }
                TextButton(onClick = { editingTomorrowNote = true }) {
                    Text(
                        text = stringResource(
                            if (tomorrowNote == null) {
                                R.string.home_tomorrow_note_add
                            } else {
                                R.string.home_tomorrow_note_edit
                            },
                        ),
                        color = MoonCream,
                    )
                }
            }
            if (tomorrowNote != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.home_tomorrow_note_saved, tomorrowNote),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onCallItForTonight) {
                Text(
                    text = stringResource(R.string.home_tonight_close),
                    color = MoonCream,
                )
            }
        }
    }

    if (editingTomorrowNote) {
        TomorrowNoteDialog(
            initialNote = tomorrowNote,
            onDismiss = { editingTomorrowNote = false },
            onSave = { note ->
                editingTomorrowNote = false
                onTomorrowNote(note)
            },
        )
    }
}

@Composable
private fun TomorrowNoteDialog(
    initialNote: String?,
    onDismiss: () -> Unit,
    onSave: (String?) -> Unit,
) {
    var note by rememberSaveable { mutableStateOf(initialNote.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.home_tomorrow_note_title)) },
        text = {
            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(TOMORROW_NOTE_MAX_CHARS) },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(note.trim().takeIf { it.isNotEmpty() }) }) {
                Text(stringResource(R.string.home_tomorrow_note_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
        },
    )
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
private fun AckCard(ui: MainUiState, pastBedtime: Boolean, onAck: () -> Unit) {
    val prompt = if (pastBedtime) {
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
