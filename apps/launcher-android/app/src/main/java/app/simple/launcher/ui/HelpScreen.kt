package app.simple.launcher.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.simple.launcher.Contact
import app.simple.launcher.R
import kotlinx.coroutines.delay

/** Nothing was asked before the call: long enough to read the name and touch "Non, annuler". */
const val HELP_WAIT_MS = 4_000L

/**
 * "Qui appeler ?": at most three relatives, a face, a name and a telephone on one big button each ("Appeler Marie" for TalkBack). Touching it is the confirmation (the
 * tile only opened this screen), then "J'appelle Marie…" can still be cancelled. If nobody answers, the others are one touch away.
 */
@Composable
fun HelpScreen(people: List<Contact>, onCall: (Contact) -> Unit, onBack: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    // The tile was just touched here: the second tap of a trembling finger must not call the person who took its place.
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(SETTLE_MS)
        ready = true
    }
    SimpleTheme {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(stringResource(R.string.help_title), fontSize = SimpleType.Title, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().semantics { heading() })
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)) {
                people.forEach { c ->
                    Button(
                        onClick = { if (ready) { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onCall(c) } },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 112.dp),
                        shape = RoundedCornerShape(24.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
                    ) {
                        Avatar(c, Modifier.size(80.dp).border(2.dp, MaterialTheme.colorScheme.onPrimary, RoundedCornerShape(16.dp)), initialSize = 40.sp)
                        // Never cut inside a first name: this is where the person must be recognised at once.
                        FitText(
                            c.name, spoken = stringResource(R.string.help_call, c.name), fontSize = SimpleType.Button, fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Start, modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                        )
                        Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(36.dp))
                    }
                }
            }
            BackButton(onBack)
        }
    }
}
