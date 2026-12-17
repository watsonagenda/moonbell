package io.github.watsonagenda.moonbell.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.watsonagenda.moonbell.R
import io.github.watsonagenda.moonbell.domain.PullBackGate
import io.github.watsonagenda.moonbell.ui.components.AuroraBackground
import io.github.watsonagenda.moonbell.ui.components.CrescentMoon
import io.github.watsonagenda.moonbell.ui.components.GradientButton
import io.github.watsonagenda.moonbell.ui.theme.MoonCream
import io.github.watsonagenda.moonbell.ui.theme.TextPrimary
import io.github.watsonagenda.moonbell.ui.theme.TextSecondary
import io.github.watsonagenda.moonbell.ui.theme.TextTertiary

/**
 * The evening pull-back page: a gentle but unmistakable interruption once a
 * watched app has taken 45+ minutes tonight. The first pull-back offers open
 * Moonbell, a 15-minute snooze, and a one-tap jump to the system display
 * settings for eye comfort; the v2.10 promise follow-up ([promise]) drops the
 * snooze and offers putting the phone down instead. Also used as a debug-only
 * preview route for CI screenshots.
 *
 * The content scrolls and keeps clear of the system bars so large font scales
 * and landscape do not clip the exits.
 */
@Composable
fun PullBackScreen(
    usageText: String,
    onOpenMoonbell: () -> Unit,
    onSnooze: () -> Unit,
    onDisplaySettings: () -> Unit,
    promise: Boolean = false,
    onPutDown: () -> Unit = {},
) {
    val titleRes = if (promise) R.string.pull_back_promise_title else R.string.pull_back_title
    val bodyRes = if (promise) R.string.pull_back_promise_body else R.string.pull_back_body
    AuroraBackground(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxSize().systemBarsPadding()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .padding(horizontal = 32.dp, vertical = 48.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                CrescentMoon(size = 96.dp)
                Spacer(Modifier.height(28.dp))
                Text(
                    text = stringResource(titleRes),
                    style = MaterialTheme.typography.headlineLarge,
                    color = TextPrimary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = if (promise) {
                        stringResource(
                            bodyRes,
                            PullBackGate.SNOOZE_MINUTES.toInt(),
                            usageText,
                        )
                    } else {
                        stringResource(bodyRes, usageText)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(32.dp))
                GradientButton(
                    text = stringResource(R.string.pull_back_open),
                    onClick = onOpenMoonbell,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (promise) {
                    TextButton(onClick = onPutDown) {
                        Text(
                            text = stringResource(R.string.pull_back_put_down),
                            color = MoonCream,
                        )
                    }
                } else {
                    TextButton(onClick = onSnooze) {
                        Text(
                            text = stringResource(
                                R.string.pull_back_snooze,
                                PullBackGate.SNOOZE_MINUTES.toInt(),
                            ),
                            color = MoonCream,
                        )
                    }
                }
                Spacer(Modifier.height(24.dp))
                Text(
                    text = stringResource(R.string.pull_back_eye),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                    textAlign = TextAlign.Center,
                )
                TextButton(onClick = onDisplaySettings) {
                    Text(
                        text = stringResource(R.string.pull_back_eye_action),
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                    )
                }
            }
        }
    }
}
