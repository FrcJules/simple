package app.simple.launcher.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.simple.launcher.R
import app.simple.launcher.reminders.DueReminder
import kotlinx.coroutines.delay

/** The family's words, the time it was planned for, and "C'est fait" (which can be taken back for a few seconds). [compact]: without the time. */
@Composable
internal fun ReminderBanner(due: DueReminder, compact: Boolean, muted: Boolean, onDone: () -> Unit, onUndo: () -> Unit) {
    // The next reminder takes the same place: a double tap must not answer it unread.
    var ready by remember(due) { mutableStateOf(false) }
    LaunchedEffect(due) {
        delay(SETTLE_MS)
        ready = true
    }
    val done = { if (ready) onDone() }
    val action = stringResource(R.string.reminder_done)
    // Only the button answers, never the card: a finger put on the words to read them must not say that it is done.
    HomeBanner(compact, heldHeight(due.noted)) {
        if (due.noted) Noted { if (ready) onUndo() }
        else {
            Row(Modifier.heightIn(min = 56.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Alarm, contentDescription = null, modifier = Modifier.size(48.dp))
                Column(Modifier.weight(1f)) {
                    Text(due.reminder.label, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, fontSize = if (compact) SimpleType.Body else SimpleType.Button, fontWeight = FontWeight.Bold, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    // A muted phone makes no sound for it either, and its own banner waits behind this one.
                    if (muted) Text(stringResource(R.string.muted_title), fontSize = SimpleType.Body)
                    else if (!compact) Text(stringResource(R.string.reminder_planned, due.reminder.time), fontSize = SimpleType.Body)
                }
            }
            Button(done, Modifier.fillMaxWidth().heightIn(min = 64.dp)) { IconLabel(Icons.Filled.Check, action) }
        }
    }
}
