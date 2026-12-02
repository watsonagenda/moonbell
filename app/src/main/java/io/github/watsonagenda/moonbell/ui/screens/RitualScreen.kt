package io.github.watsonagenda.moonbell.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.watsonagenda.moonbell.R
import io.github.watsonagenda.moonbell.domain.RitualStepSpec
import io.github.watsonagenda.moonbell.domain.WindDownProtocol
import io.github.watsonagenda.moonbell.ui.MainUiState
import io.github.watsonagenda.moonbell.ui.MoonbellFormat
import io.github.watsonagenda.moonbell.ui.components.DividerLine
import io.github.watsonagenda.moonbell.ui.components.EvidenceBadge
import io.github.watsonagenda.moonbell.ui.components.GlassPanel
import io.github.watsonagenda.moonbell.ui.components.IconCircle
import io.github.watsonagenda.moonbell.ui.components.SettingRow
import io.github.watsonagenda.moonbell.ui.components.TimePickerDialog
import io.github.watsonagenda.moonbell.ui.theme.AuroraViolet
import io.github.watsonagenda.moonbell.ui.theme.MoonCream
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
) {
    val context = LocalContext.current
    var picker by remember { mutableStateOf<String?>(null) }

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
        items(WindDownProtocol.steps) { spec ->
            RitualSpecCard(
                spec = spec,
                enabled = spec.key !in ui.settings.disabledStepKeys,
                onToggle = { onToggleStep(spec.key, it) },
            )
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
private fun RitualSpecCard(
    spec: RitualStepSpec,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val isLightsOut = spec.offsetMinutes == 0
    GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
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
                                MoonbellFormat.minutesText(context, abs(spec.offsetMinutes).toLong()),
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
                } else {
                    Switch(
                        checked = enabled,
                        onCheckedChange = onToggle,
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
            }
        }
    }
}
