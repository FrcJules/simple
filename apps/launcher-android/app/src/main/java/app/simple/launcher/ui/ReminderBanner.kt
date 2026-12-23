package app.simple.launcher.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.simple.launcher.R
import app.simple.launcher.reminders.DueReminder
import kotlinx.coroutines.delay

/** The family's words, the time it was planned for, and "C'est fait" (which can be taken back for a few seconds). [compact]: the whole card answers. */
@Composable
internal fun ReminderBanner(due: DueReminder, compact: Boolean, onDone: () -> Unit, onUndo: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    // The next reminder takes the same place: a double tap must not answer it unread.
    var ready by remember(due) { mutableStateOf(false) }
    LaunchedEffect(due) {
        delay(SETTLE_MS)
        ready = true
    }
    val done = { if (ready) onDone() }
    val action = stringResource(R.string.reminder_done)
    val touch = if (compact && !due.noted) Modifier.clickable(role = Role.Button, onClickLabel = action, onClick = done).semantics(mergeDescendants = true) {} else Modifier
    Card(
        Modifier.fillMaxWidth().clip(CardDefaults.shape).then(touch),
        colors = CardDefaults.cardColors(containerColor = colors.primaryContainer, contentColor = colors.onPrimaryContainer),
        border = BorderStroke(2.dp, colors.onSurface),
    ) {
        Column(Modifier.padding(if (compact) 8.dp else 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (due.noted) {
                Noted { if (ready) onUndo() }
                return@Column
            }
            Row(Modifier.heightIn(min = 56.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Alarm, contentDescription = null, modifier = Modifier.size(48.dp))
                Column(Modifier.weight(1f)) {
                    Text(due.reminder.label, fontSize = if (compact) SimpleType.Body else SimpleType.Button, fontWeight = FontWeight.Bold, maxLines = if (compact) 2 else 3, overflow = TextOverflow.Ellipsis)
                    Text(stringResource(R.string.reminder_planned, due.reminder.time), fontSize = SimpleType.Body)
                }
                if (compact) Box(Modifier.size(48.dp).clip(CircleShape).background(colors.primary), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(32.dp))
                }
            }
            if (!compact) Button(done, Modifier.fillMaxWidth().heightIn(min = 64.dp)) { IconLabel(Icons.Filled.Check, action) }
        }
    }
}
