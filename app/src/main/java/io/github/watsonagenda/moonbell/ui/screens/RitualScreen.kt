package io.github.watsonagenda.moonbell.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.watsonagenda.moonbell.R
import io.github.watsonagenda.moonbell.domain.RitualStepSpec
import io.github.watsonagenda.moonbell.domain.RitualFold
import io.github.watsonagenda.moonbell.domain.WindDownProtocol
import io.github.watsonagenda.moonbell.ui.MainUiState
import io.github.watsonagenda.moonbell.ui.MoonbellFormat
import io.github.watsonagenda.moonbell.ui.components.DividerLine
import io.github.watsonagenda.moonbell.ui.components.EvidenceBadge
import io.github.watsonagenda.moonbell.ui.components.GlassPanel
import io.github.watsonagenda.moonbell.ui.components.IconCircle
import io.github.watsonagenda.moonbell.ui.components.SettingRow
import io.github.watsonagenda.moonbell.ui.components.TimePickerDialog
import io.github.watsonagenda.moonbell.ui.theme.AuroraTeal
import io.github.watsonagenda.moonbell.ui.theme.AuroraViolet
import io.github.watsonagenda.moonbell.ui.theme.MoonCream
import io.github.watsonagenda.moonbell.ui.theme.NightDeep
import io.github.watsonagenda.moonbell.ui.theme.TextPrimary
import io.github.watsonagenda.moonbell.ui.theme.TextSecondary
import io.github.watsonagenda.moonbell.ui.theme.TextTertiary
import kotlin.math.abs

@Composable
fun RitualScreen(
    ui: MainUiState,
    onToggleStep: (String, Boolean) -> Unit,
    onEditBedtime: (java.time.LocalTime) -> Unit,
    onEditWake: (java.time.LocalTime) -> Unit,
    onOffsetChange: (String, Int?) -> Unit,
) {
    val context = LocalContext.current
    var picker by remember { mutableStateOf<String?>(null) }
    var editingSpec by remember { mutableStateOf<RitualStepSpec?>(null) }
    var showAllSteps by rememberSaveable { mutableStateOf(false) }
    val night = ui.nightOf
    val experiment = ui.settings.experiment
    // While the record exists — upcoming, active or finished — the repository
    // owns the step's offset; only a finished run gets the ended wording.
    val experimentFinished = experiment?.isFinished(night) == true
    // The step stays locked while an experiment record exists — active or
    // finished — because the repository still owns its offset until the user
    // ends the experiment in Insights.
    val lockedSpec = experiment?.let { stored ->
        WindDownProtocol.steps.firstOrNull { it.key == stored.stepKey }
    }
    // The protocol is twelve cards. Show the live step and the two behind it
    // and fold the rest into one row, using the wording the settings page
    // already uses for folds, so this reads as a known gesture rather than a
    // new control. After lights-out the fold row is the whole protocol, which
    // is honest: nothing else in the night is still ahead.
    // Steps the user switched off stay listed so they can be turned back on
    // here, which is how the page behaved before the fold; the plan only knows
    // about enabled steps. Anchor the fold on the plan, then widen the visible
    // slice back to the full protocol order.
    val (leadingPlanSteps, hiddenCount) = RitualFold.visibleAndHidden(ui.plan, ui.now)
    val folded = hiddenCount > 0 && !showAllSteps
    val stepsToShow = if (folded) {
        val leadingKeys = leadingPlanSteps.map { it.spec.key }.toSet()
        WindDownProtocol.steps.filter { it.key in leadingKeys }
    } else {
        WindDownProtocol.steps
    }
    // After lights-out nothing is ahead, so the fold is the whole protocol.
    val foldRowNeeded = hiddenCount > 0

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 10.dp, bottom = 132.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(Modifier.padding(top = 6.dp)) {
                Text(
                    text = stringResource(R.string.ritual_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = TextPrimary,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.ritual_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            }
        }
        if (lockedSpec != null) {
            item {
                GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
                    Row(
                        Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Outlined.Science,
                            contentDescription = null,
                            tint = AuroraTeal,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(
                                if (experimentFinished) {
                                    R.string.ritual_experiment_finished_lock
                                } else {
                                    R.string.ritual_experiment_lock
                                },
                                stringResource(lockedSpec.titleRes),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                }
            }
        }
        item {
            GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(26.dp)) {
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
        items(stepsToShow) { step ->
            val effectiveOffset = ui.settings.stepOffsets[step.key] ?: step.offsetMinutes
            val locked = step.key == lockedSpec?.key
            RitualSpecCard(
                spec = step,
                effectiveOffset = effectiveOffset,
                enabled = step.key !in ui.settings.disabledStepKeys,
                locked = locked,
                onToggle = if (locked) null else ({ onToggleStep(step.key, it) }),
                onEdit = if (step.key == "lights_out" || locked) null else ({ editingSpec = step }),
            )
        }
        if (folded) {
            item {
                GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                    // With nothing left to start, the row must not count what the
                    // user "still owes": after bedtime "N more" reads as a debt on
                    // a night they already closed. Describe the fact only.
                    val settled = leadingPlanSteps.isEmpty()
                    SettingRow(
                        title = stringResource(
                            if (settled) {
                                R.string.ritual_fold_title_settled
                            } else {
                                R.string.ritual_fold_title
                            },
                        ),
                        subtitle = if (settled) {
                            null
                        } else {
                            stringResource(R.string.ritual_fold_summary, hiddenCount)
                        },
                        valueText = stringResource(R.string.settings_advanced_show),
                        onClick = { showAllSteps = true },
                    )
                }
            }
        } else if (foldRowNeeded) {
            item {
                GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                    SettingRow(
                        title = stringResource(R.string.ritual_fold_title),
                        valueText = stringResource(R.string.settings_advanced_hide),
                        onClick = { showAllSteps = false },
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

    editingSpec?.let { spec ->
        val effective = ui.settings.stepOffsets[spec.key] ?: spec.offsetMinutes
        OffsetDialog(
            spec = spec,
            effectiveOffset = effective,
            onOffsetChange = onOffsetChange,
            onDismiss = { editingSpec = null },
        )
    }
}

@Composable
private fun OffsetDialog(
    spec: RitualStepSpec,
    effectiveOffset: Int,
    onOffsetChange: (String, Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var offset by remember(spec.key) { mutableIntStateOf(effectiveOffset) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NightDeep,
        titleContentColor = TextPrimary,
        title = { Text(stringResource(R.string.ritual_adjust_title)) },
        text = {
            Column(Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(
                        R.string.ritual_current_offset,
                        MoonbellFormat.minutesText(context, abs(offset).toLong()),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
                Spacer(Modifier.height(10.dp))
                TextButton(onClick = {
                    offset = (offset - 15).coerceIn(-720, -5)
                    onOffsetChange(spec.key, offset)
                }) {
                    Text(stringResource(R.string.ritual_earlier_15), color = TextPrimary)
                }
                TextButton(onClick = {
                    offset = (offset + 15).coerceIn(-720, -5)
                    onOffsetChange(spec.key, offset)
                }) {
                    Text(stringResource(R.string.ritual_later_15), color = TextPrimary)
                }
                TextButton(onClick = {
                    offset = spec.offsetMinutes
                    onOffsetChange(spec.key, null)
                }) {
                    Text(stringResource(R.string.ritual_reset_default), color = MoonCream)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_done), color = MoonCream)
            }
        },
    )
}

@Composable
private fun RitualSpecCard(
    spec: RitualStepSpec,
    effectiveOffset: Int,
    enabled: Boolean,
    locked: Boolean,
    onToggle: ((Boolean) -> Unit)?,
    onEdit: (() -> Unit)?,
) {
    val context = LocalContext.current
    val isLightsOut = spec.key == "lights_out"
    GlassPanel(
        Modifier
            .fillMaxWidth()
            .then(if (onEdit != null) Modifier.clickable { onEdit() } else Modifier),
        shape = RoundedCornerShape(24.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconCircle(icon = spec.icon, size = 42.dp, tint = MoonCream)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(spec.titleRes),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    Text(
                        text = if (isLightsOut) {
                            stringResource(R.string.home_lights_out)
                        } else {
                            stringResource(
                                R.string.ritual_minutes_before,
                                MoonbellFormat.minutesText(context, abs(effectiveOffset).toLong()),
                            )
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary,
                    )
                }
                if (isLightsOut) {
                    Text(
                        text = stringResource(R.string.step_locked),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary,
                    )
                } else if (locked || onToggle == null) {
                    Text(
                        text = stringResource(R.string.ritual_experiment_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = AuroraTeal,
                    )
                } else {
                    Switch(
                        checked = enabled,
                        onCheckedChange = { onToggle?.invoke(it) },
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = AuroraViolet.copy(alpha = 0.65f),
                            checkedThumbColor = MoonCream,
                        ),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(spec.bodyRes),
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                EvidenceBadge(spec.strength)
                if (spec.citationLabel != null) {
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.citation_prefix, spec.citationLabel),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary,
                    )
                }
                if (onEdit != null) {
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = stringResource(R.string.ritual_adjust),
                        style = MaterialTheme.typography.labelSmall,
                        color = AuroraTeal,
                    )
                }
            }
        }
    }
}
