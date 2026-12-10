package io.github.watsonagenda.moonbell

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import io.github.watsonagenda.moonbell.data.AppLanguage
import io.github.watsonagenda.moonbell.data.Diagnostics
import io.github.watsonagenda.moonbell.domain.SleepPlanEngine
import io.github.watsonagenda.moonbell.domain.UsageLedger
import io.github.watsonagenda.moonbell.notify.MoonbellNotifications
import io.github.watsonagenda.moonbell.ui.components.AuroraBackground
import io.github.watsonagenda.moonbell.ui.components.GlassPanel
import io.github.watsonagenda.moonbell.ui.theme.MoonCream
import io.github.watsonagenda.moonbell.ui.theme.TextPrimary
import io.github.watsonagenda.moonbell.ui.theme.TextSecondary
import io.github.watsonagenda.moonbell.ui.theme.TextTertiary
import io.github.watsonagenda.moonbell.ui.theme.MoonbellTheme
import java.time.ZonedDateTime
import kotlin.random.Random
import kotlinx.coroutines.launch

/**
 * Optional hard friction (v0.3): if enabled, borrowing five more minutes
 * requires solving a small arithmetic question first. Cancelling means bed.
 */
class BorrowActivity : ComponentActivity() {

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(AppLanguage.wrap(base))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        val appLabel = intent.getStringExtra(EXTRA_APP_LABEL) ?: ""

        setContent {
            MoonbellTheme {
                val context = LocalContext.current
                val app = application as MoonbellApp
                val repository = app.container.settingsRepository
                var denied by remember { mutableStateOf(false) }
                BorrowScreen(
                    appLabel = appLabel,
                    denied = denied,
                    onCancel = { finish() },
                    onSolved = {
                        lifecycleScope.launch {
                            val settings = repository.settingsSnapshot()
                            val now = ZonedDateTime.now()
                            val nightOf = SleepPlanEngine.currentNight(now, settings.bedtime)
                            val weekStart = UsageLedger.weekStart(now.toLocalDate())
                            val result = repository.borrowMinutes(
                                minutes = UsageLedger.BORROW_STEP_MINUTES,
                                appLabel = appLabel,
                                nightOf = nightOf,
                                weekStart = weekStart,
                            )
                            if (result.granted) {
                                Diagnostics.log(
                                    context,
                                    "Borrow",
                                    "challenge solved, granted remainingTonight=${result.remainingTonight} app=$appLabel",
                                )
                                MoonbellNotifications.showBorrowGranted(
                                    context,
                                    (settings.nightlyBorrowMinutes - result.remainingTonight).coerceAtLeast(0),
                                    (settings.weeklyBorrowMinutes - result.remainingWeek).coerceAtLeast(0),
                                )
                                finish()
                            } else {
                                Diagnostics.log(context, "Borrow", "challenge solved but budget empty")
                                denied = true
                            }
                        }
                    },
                )
            }
        }
    }

    companion object {
        const val EXTRA_APP_LABEL = "app_label"
    }
}

private data class Challenge(val a: Int, val b: Int, val options: List<Int>) {
    val answer: Int get() = a + b
}

private fun newChallenge(): Challenge {
    val a = 12 + Random.nextInt(38)
    val b = 11 + Random.nextInt(29)
    val answer = a + b
    val options = linkedSetOf<Int>()
    options.add(answer)
    while (options.size < 4) {
        val delta = listOf(-9, -7, -5, -3, 3, 5, 7, 9).random()
        val candidate = answer + delta
        if (candidate > 0) options.add(candidate)
    }
    return Challenge(a, b, options.shuffled())
}

@Composable
private fun BorrowScreen(
    appLabel: String,
    denied: Boolean,
    onCancel: () -> Unit,
    onSolved: () -> Unit,
) {
    var challenge by remember { mutableStateOf(newChallenge()) }
    var wrong by remember { mutableStateOf(false) }

    AuroraBackground(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = stringResource(R.string.borrow_title),
                style = MaterialTheme.typography.headlineLarge,
                color = TextPrimary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.borrow_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center,
            )
            if (appLabel.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.borrow_current_app, appLabel),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextTertiary,
                )
            }
            Spacer(Modifier.height(28.dp))
            if (denied) {
                GlassPanel(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                    Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = stringResource(R.string.borrow_denied),
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.borrow_close),
                            style = MaterialTheme.typography.titleMedium,
                            color = MoonCream,
                            modifier = Modifier.clickable { onCancel() }.padding(8.dp),
                        )
                    }
                }
                return@Column
            }
            Text(
                text = stringResource(R.string.borrow_question, challenge.a, challenge.b),
                style = MaterialTheme.typography.displayMedium,
                color = MoonCream,
            )
            if (wrong) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.borrow_wrong),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                )
            }
            Spacer(Modifier.height(20.dp))
            val rows = challenge.options.chunked(2)
            rows.forEach { row ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    row.forEach { option ->
                        GlassPanel(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    if (option == challenge.answer) {
                                        onSolved()
                                    } else {
                                        wrong = true
                                        challenge = newChallenge()
                                    }
                                },
                            shape = RoundedCornerShape(20.dp),
                        ) {
                            Text(
                                text = option.toString(),
                                style = MaterialTheme.typography.headlineMedium,
                                color = TextPrimary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 18.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            Spacer(Modifier.height(20.dp))
            Text(
                text = stringResource(R.string.borrow_cancel),
                style = MaterialTheme.typography.labelLarge,
                color = TextTertiary,
                modifier = Modifier.clickable { onCancel() }.padding(10.dp),
            )
        }
    }
}
