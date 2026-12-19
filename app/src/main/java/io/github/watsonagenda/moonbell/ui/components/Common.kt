package io.github.watsonagenda.moonbell.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bathtub
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Coffee
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Hotel
import androidx.compose.material.icons.outlined.LaptopMac
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.WineBar
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.watsonagenda.moonbell.R
import io.github.watsonagenda.moonbell.domain.EvidenceStrength
import io.github.watsonagenda.moonbell.domain.PlannedStep
import io.github.watsonagenda.moonbell.domain.StepIcon
import io.github.watsonagenda.moonbell.domain.StepState
import io.github.watsonagenda.moonbell.ui.theme.AccentGradient
import io.github.watsonagenda.moonbell.ui.theme.GlassFill
import io.github.watsonagenda.moonbell.ui.theme.GlassFillStrong
import io.github.watsonagenda.moonbell.ui.theme.Success
import io.github.watsonagenda.moonbell.ui.theme.TextOnAccent
import io.github.watsonagenda.moonbell.ui.theme.TextPrimary
import io.github.watsonagenda.moonbell.ui.theme.TextSecondary
import io.github.watsonagenda.moonbell.ui.theme.TextTertiary
import io.github.watsonagenda.moonbell.ui.theme.Warning

fun StepIcon.imageVector(): ImageVector = when (this) {
    StepIcon.COFFEE -> Icons.Outlined.Coffee
    StepIcon.WINE -> Icons.Outlined.WineBar
    StepIcon.DINNER -> Icons.Outlined.Restaurant
    StepIcon.DUMBBELL -> Icons.Outlined.FitnessCenter
    StepIcon.LIGHT -> Icons.Outlined.Lightbulb
    StepIcon.LAPTOP -> Icons.Outlined.LaptopMac
    StepIcon.BATH -> Icons.Outlined.Bathtub
    StepIcon.PHONE -> Icons.Outlined.Smartphone
    StepIcon.BED -> Icons.Outlined.Hotel
    StepIcon.BRAIN -> Icons.Outlined.EditNote
    StepIcon.BOOK -> Icons.Outlined.MenuBook
    StepIcon.MOON -> Icons.Outlined.DarkMode
    StepIcon.SUN -> Icons.Outlined.LightMode
}

@Composable
fun IconCircle(
    icon: StepIcon,
    size: Dp = 40.dp,
    tint: Color = TextSecondary,
    background: Color = Color.White.copy(alpha = 0.06f),
) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon.imageVector(),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(size * 0.52f),
        )
    }
}

@Composable
fun EvidenceBadge(strength: EvidenceStrength) {
    val color = when (strength) {
        EvidenceStrength.STRONG -> Success
        EvidenceStrength.MODERATE -> TextSecondary
        EvidenceStrength.WEAK -> Warning
        EvidenceStrength.RITUAL -> TextTertiary
    }
    val label = when (strength) {
        EvidenceStrength.STRONG -> R.string.evidence_strong
        EvidenceStrength.MODERATE -> R.string.evidence_moderate
        EvidenceStrength.WEAK -> R.string.evidence_weak
        EvidenceStrength.RITUAL -> R.string.evidence_ritual
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(5.dp).clip(CircleShape).background(color))
        Text(
            text = stringResource(label),
            style = MaterialTheme.typography.labelMedium,
            color = color,
            letterSpacing = 0.4.sp,
            maxLines = 1,
        )
    }
}

@Composable
fun GradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, label = "button-scale")
    Row(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(50))
            .background(Brush.horizontalGradient(AccentGradient))
            .clickable(interactionSource = interaction, indication = null) { onClick() }
            .padding(horizontal = 26.dp, vertical = 15.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = TextOnAccent, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = TextOnAccent,
        )
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        modifier = modifier,
        style = MaterialTheme.typography.labelMedium,
        color = TextTertiary,
        letterSpacing = 1.4.sp,
    )
}

@Composable
fun RitualStepRow(
    step: PlannedStep,
    state: StepState,
    timeText: String,
    modifier: Modifier = Modifier,
    showBody: Boolean = false,
    caption: String? = null,
    cutoffInEffect: Boolean = false,
    isDone: Boolean = false,
    onDone: (() -> Unit)? = null,
) {
    // A passed cutoff is not "done" while its ban window is still open; once
    // lights-out passes the row becomes a finished step like any other.
    val dimmed = state == StepState.PAST && !cutoffInEffect
    GlassPanel(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (dimmed) 0.45f else 1f),
        shape = RoundedCornerShape(22.dp),
        fill = if (state == StepState.NEXT) GlassFillStrong else GlassFill,
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = timeText,
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
                modifier = Modifier.width(58.dp),
            )
            IconCircle(
                icon = step.spec.icon,
                size = 36.dp,
                tint = if (state == StepState.NEXT) io.github.watsonagenda.moonbell.ui.theme.MoonCream else TextSecondary,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(step.spec.titleRes),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isDone) TextSecondary else TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (cutoffInEffect) {
                    Text(
                        text = stringResource(R.string.step_cutoff_in_effect),
                        style = MaterialTheme.typography.labelSmall,
                        color = io.github.watsonagenda.moonbell.ui.theme.MoonCream,
                    )
                }
                if (caption != null) {
                    Text(
                        text = caption,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary,
                    )
                }
                if (showBody) {
                    Text(
                        text = stringResource(step.spec.bodyRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            when {
                onDone != null -> Row(
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .clip(CircleShape)
                        .clickable { onDone() }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        Icons.Outlined.Check,
                        contentDescription = stringResource(R.string.home_step_done),
                        tint = if (isDone) Success else TextSecondary,
                        modifier = Modifier.size(17.dp),
                    )
                    Text(
                        text = stringResource(
                            if (isDone) R.string.home_step_done_label else R.string.home_step_done,
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isDone) Success else TextSecondary,
                    )
                }
                cutoffInEffect -> Unit
                state == StepState.PAST -> Icon(
                    Icons.Outlined.Check,
                    contentDescription = stringResource(R.string.home_done),
                    tint = Success,
                    modifier = Modifier.size(17.dp),
                )
                state == StepState.NEXT -> Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(io.github.watsonagenda.moonbell.ui.theme.MoonCream),
                )
                else -> Unit
            }
        }
    }
}

@Composable
fun SettingRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    valueText: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    // A row backed by its own control (a switch) already exposes its semantics;
    // merging those rows would swallow the switch into one unclear tap target.
    val rowSemantics = if (onClick != null && trailing == null) {
        Modifier.semantics(mergeDescendants = true) { role = Role.Button }
    } else {
        Modifier
    }
    Row(
        modifier
            .then(rowSemantics)
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }
        if (valueText != null) {
            Text(valueText, style = MaterialTheme.typography.titleSmall, color = io.github.watsonagenda.moonbell.ui.theme.MoonCream)
            Spacer(Modifier.width(6.dp))
        }
        trailing?.invoke()
    }
}

@Composable
fun DividerLine() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Color.White.copy(alpha = 0.06f)),
    )
}

@Composable
fun StatusDot(granted: Boolean) {
    val color by animateColorAsState(
        if (granted) Success else Warning,
        label = "status-color",
    )
    Box(Modifier.size(7.dp).clip(CircleShape).background(color))
}
