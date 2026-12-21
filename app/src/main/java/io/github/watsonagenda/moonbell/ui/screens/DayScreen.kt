package io.github.watsonagenda.moonbell.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.watsonagenda.moonbell.R
import io.github.watsonagenda.moonbell.ui.components.DividerLine
import io.github.watsonagenda.moonbell.ui.components.GlassPanel
import io.github.watsonagenda.moonbell.ui.components.SectionLabel
import io.github.watsonagenda.moonbell.ui.components.SettingRow
import io.github.watsonagenda.moonbell.ui.theme.AuroraViolet
import io.github.watsonagenda.moonbell.ui.theme.MoonCream
import io.github.watsonagenda.moonbell.ui.theme.TextPrimary
import io.github.watsonagenda.moonbell.ui.theme.TextSecondary

/**
 * One clean off state and one switch. Usage access is the feature's truth:
 * if it is missing, the switch stays off instead of silently pretending.
 */
@Composable
fun DayScreen(
    enabled: Boolean,
    usageGranted: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    onOpenUsageSettings: () -> Unit,
) {
    val toggleTitle = stringResource(R.string.day_screen_toggle_title)
    val toggleDescription = stringResource(R.string.day_screen_toggle_desc)
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SectionLabel(text = stringResource(R.string.tab_day))
        Text(
            text = stringResource(R.string.day_screen_title),
            style = MaterialTheme.typography.headlineLarge,
            color = TextPrimary,
        )
        GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
            Column {
                SettingRow(
                    title = toggleTitle,
                    subtitle = toggleDescription,
                    trailing = {
                        Switch(
                            checked = enabled,
                            onCheckedChange = onEnabledChange,
                            modifier = Modifier
                                .testTag("day-eye-care-switch")
                                .semantics {
                                    contentDescription = "$toggleTitle. $toggleDescription"
                                },
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = AuroraViolet.copy(alpha = 0.65f),
                                checkedThumbColor = MoonCream,
                            ),
                        )
                    },
                )
                if (!usageGranted) {
                    DividerLine()
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.day_screen_usage_required),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                        TextButton(onClick = onOpenUsageSettings) {
                            Text(stringResource(R.string.day_screen_open_settings))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(120.dp))
    }
}