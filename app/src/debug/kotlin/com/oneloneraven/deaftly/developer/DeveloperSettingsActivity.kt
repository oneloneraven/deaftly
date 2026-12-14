package com.oneloneraven.deaftly.developer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.speech.SpeechTuning
import com.oneloneraven.deaftly.ui.theme.AppTheme
import com.oneloneraven.deaftly.ui.theme.Deaftly
import java.util.Locale

private const val PAUSE_MIN = 0.5f
private const val PAUSE_MAX = 4f
private const val PAUSE_STEPS = 13
private const val PRIMING_MAX = 1.5f
private const val PRIMING_STEPS = 5

// Debug build only: tunes speech settings on the phone for real-world testing.
class DeveloperSettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val settings = DeveloperSettings(this)
        setContent {
            AppTheme(highContrast = false) {
                var tuning by remember { mutableStateOf(settings.tuning()) }
                DeveloperSettingsContent(
                    tuning = tuning,
                    onChange = {
                        tuning = it
                        settings.save(it)
                    },
                    onReset = {
                        settings.reset()
                        tuning = settings.tuning()
                    },
                )
            }
        }
    }
}

@Composable
internal fun DeveloperSettingsContent(
    tuning: SpeechTuning,
    onChange: (SpeechTuning) -> Unit,
    onReset: () -> Unit,
) {
    Surface(modifier = Modifier.fillMaxSize(), color = Deaftly.colors.ground) {
        Column(
            modifier =
                Modifier
                    .safeDrawingPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(Deaftly.spacing.space20),
            verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space24),
        ) {
            Text(stringResource(R.string.developer_settings_intro), color = Deaftly.colors.ink)
            Setting(
                label = stringResource(R.string.developer_pause, seconds(tuning.pauseSeconds)),
                value = tuning.pauseSeconds,
                range = PAUSE_MIN..PAUSE_MAX,
                steps = PAUSE_STEPS,
            ) { onChange(tuning.copy(pauseSeconds = it)) }
            Setting(
                label = stringResource(R.string.developer_priming, seconds(tuning.primingSeconds)),
                value = tuning.primingSeconds,
                range = 0f..PRIMING_MAX,
                steps = PRIMING_STEPS,
            ) { onChange(tuning.copy(primingSeconds = it)) }
            OutlinedButton(onClick = onReset) { Text(stringResource(R.string.developer_reset)) }
        }
    }
}

@Composable
private fun Setting(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    onChange: (Float) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space8)) {
        Text(label, color = Deaftly.colors.ink)
        Slider(value = value, onValueChange = onChange, valueRange = range, steps = steps)
    }
}

private fun seconds(value: Float) = String.format(Locale.UK, "%.2f", value)
