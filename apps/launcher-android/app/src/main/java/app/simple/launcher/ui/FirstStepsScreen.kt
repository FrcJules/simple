package app.simple.launcher.ui

import app.simple.launcher.setup.SetupStep
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.simple.launcher.R

/**
 * Shown at the first start, for whoever installs the app (the family): what Android asks for, one "Continuer" that asks for each in turn,
 * and where the settings are afterwards. Nothing here is for Jean-Pierre, and nothing is mandatory.
 */
@Composable
fun FirstStepsScreen(states: Map<SetupStep, Boolean>, next: SetupStep?, restricted: Boolean, onAsk: (SetupStep) -> Unit, onContinue: () -> Unit, onAppSettings: () -> Unit, onFinish: () -> Unit) {
    SimpleTheme {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                SettingsTopBar(stringResource(R.string.steps_title), onBack = null)
                Text(stringResource(R.string.steps_intro), fontSize = 18.sp)
                SettingsCard { SetupChecklist(states, next, restricted, onAsk, onContinue = null, onAppSettings) }
                Text(stringResource(R.string.steps_settings_hint), fontSize = 16.sp)
            }
            // Always in view, however large the letters.
            if (states.values.all { it }) {
                Button(onClick = onFinish, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                    Text(stringResource(R.string.steps_finish), fontSize = 20.sp)
                }
            } else {
                ContinueButton(onContinue)
                // Something is still missing: leaving is possible, but it is not the main action.
                SecondaryButton(onClick = onFinish, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                    Text(stringResource(R.string.steps_later), fontSize = 20.sp)
                }
            }
        }
    }
}
