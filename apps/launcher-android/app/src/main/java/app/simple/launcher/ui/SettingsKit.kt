package app.simple.launcher.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.ui.text.style.TextAlign
import app.simple.launcher.setup.SetupStep
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.simple.launcher.R

// The family settings are read by the family, not by Jean-Pierre: ordinary sizes (still >= 48 dp targets), grouped in cards.
// Colors only come from the theme.

/** Title line of a settings screen, with a back arrow when it is not the first one. */
@Composable
fun SettingsTopBar(title: String, onBack: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (onBack != null) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.setup_back))
            }
        }
        Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
    }
}

@Composable
fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

/** One entry of the settings menu: icon, title, a short line saying what is inside or what is missing. */
@Composable
fun SettingsMenuItem(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Card(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(32.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, fontSize = 15.sp)
            }
            Icon(Icons.Filled.ChevronRight, contentDescription = null)
        }
    }
}

/** A step that is done or not: the state is written ("Fait" / "À faire") under its name, never carried by the icon alone. Touching one that is not done asks for it. */
@Composable
private fun StepRow(label: String, done: Boolean, onAsk: () -> Unit) {
    val touch = if (done) Modifier else Modifier.clickable(role = Role.Button, onClick = onAsk)
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).then(touch).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(if (done) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked, contentDescription = null, modifier = Modifier.size(28.dp))
        Column(Modifier.weight(1f)) {
            Text(label, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(stringResource(if (done) R.string.step_done else R.string.step_todo), fontSize = 16.sp)
        }
        if (!done) Icon(Icons.Filled.ChevronRight, contentDescription = null)
    }
}

/**
 * What Android must be asked once on a new phone, and one button that asks for the next missing thing (ADR 0013). Shared by the first-start
 * guide and the top of the settings. [next]: what that button asks for, explained above it. [onContinue]: null when the screen has that button elsewhere. [restricted]: Android greys some of it out for an app installed from a file.
 */
@Composable
fun SetupChecklist(states: Map<SetupStep, Boolean>, next: SetupStep?, restricted: Boolean, onAsk: (SetupStep) -> Unit, onContinue: (() -> Unit)?, onAppSettings: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        states.forEach { (step, done) -> StepRow(stringResource(step.label), done) { onAsk(step) } }
        if (next == null) return@Column
        Text(stringResource(next.help), fontSize = 16.sp, modifier = Modifier.padding(top = 8.dp))
        if (onContinue != null) ContinueButton(onContinue)
        val blocked = restricted && (states[SetupStep.SMS] == false || states[SetupStep.ACCESS] == false)
        Text(stringResource(if (blocked) R.string.setup_restricted_hint else R.string.step_refused_help), fontSize = 16.sp, modifier = Modifier.padding(top = 8.dp))
        SecondaryButton(onClick = onAppSettings, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(R.string.step_open_app_settings), fontSize = 16.sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable
internal fun ContinueButton(onClick: () -> Unit) =
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text(stringResource(R.string.step_continue), fontSize = 20.sp) }
