package io.github.watsonagenda.moonbell.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.background
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.watsonagenda.moonbell.R
import io.github.watsonagenda.moonbell.domain.PlannedStep
import io.github.watsonagenda.moonbell.ui.MainUiState
import io.github.watsonagenda.moonbell.ui.MoonbellFormat
import io.github.watsonagenda.moonbell.ui.components.CrescentMoon
import io.github.watsonagenda.moonbell.ui.components.GlassPanel
import io.github.watsonagenda.moonbell.ui.components.GradientButton
import io.github.watsonagenda.moonbell.ui.components.IconCircle
import io.github.watsonagenda.moonbell.ui.components.MoonOrbit
import io.github.watsonagenda.moonbell.ui.components.RitualStepRow
import io.github.watsonagenda.moonbell.ui.components.SectionLabel
import io.github.watsonagenda.moonbell.ui.theme.Danger
import io.github.watsonagenda.moonbell.ui.theme.MoonCream
import io.github.watsonagenda.moonbell.ui.theme.Success
import io.github.watsonagenda.moonbell.ui.theme.TextPrimary
import io.github.watsonagenda.moonbell.ui.theme.TextSecondary
import io.github.watsonagenda.moonbell.ui.theme.TextTertiary

@Composable
fun TonightScreen(ui: MainUiState, onAck: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 10.dp, bottom = 132.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { HeaderRow(ui) }
        item { HeroCard(ui) }
        if (ui.nextStep != null) {
            item { NextUpCard(ui, ui.nextStep) }
        }
        item {
            SectionLabel(
                text = stringResource(R.string.home_tonight_ritual),
                modifier = Modifier.padding(top = 8.dp, start = 4.dp),
            )
        }
        items(ui.plan.steps) { step ->
            RitualStepRow(
                step = step,
                state = ui.plan.stateOf(step, ui.now),
                timeText = MoonbellFormat.time(context, step.at.toLocalTime()),
            )
        }
        when {
            ui.acked -> item { GoodNightCard(ui) }
            ui.pastBedtime || ui.nearBedtime -> item { AckCard(ui, onAck) }
        }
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
        if (ui.settings.streak > 0) {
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
                        text = stringResource(R.string.home_streak, ui.settings.streak),
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroCard(ui: MainUiState) {
    val context = androidx.compose.ui.platform.LocalContext.current
    GlassPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(32.dp),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(156.dp)) {
                MoonOrbit(size = 156.dp)
                CrescentMoon(size = 86.dp)
            }
            Text(
                text = MoonbellFormat.time(context, ui.settings.bedtime),
                style = MaterialTheme.typography.displayLarge,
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
            Spacer(Modifier.height(12.dp))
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

@Composable
private fun CountdownChip(ui: MainUiState) {
    val context = androidx.compose.ui.platform.LocalContext.current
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
private fun NextUpCard(ui: MainUiState, step: PlannedStep) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val minutes = java.time.temporal.ChronoUnit.MINUTES.between(ui.now, step.at).coerceAtLeast(0)
    GlassPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconCircle(icon = step.spec.icon, size = 44.dp, tint = MoonCream)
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
                    style = MaterialTheme.typography.titleMedium,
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
    val context = androidx.compose.ui.platform.LocalContext.current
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
                    text = stringResource(R.string.home_goodnight_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
                Text(
                    text = stringResource(
                        R.string.home_goodnight_body,
                        MoonbellFormat.time(context, ui.wake.toLocalTime()),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
        }
    }
}
