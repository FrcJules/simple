package app.simple.launcher.ui

import android.app.TimePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.simple.launcher.R
import app.simple.launcher.reminders.Reminder
import app.simple.launcher.reminders.ReminderStore

/** For the family: the daily reminders, each with its time. [removeButton]: the settings' own two-touch button. */
@Composable
fun RemindersEditor(reminders: List<Reminder>, canNotify: Boolean, onAllowNotifications: () -> Unit, onAdd: (String, Int) -> Unit, removeButton: @Composable (Reminder) -> Unit) {
    val context = LocalContext.current
    var label by remember { mutableStateOf("") }
    var minute by remember { mutableStateOf<Int?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.reminders_help), fontSize = 18.sp)
        Text(stringResource(R.string.reminders_warning), fontSize = 18.sp, fontWeight = FontWeight.Bold)
        if (!canNotify) {
            Text(stringResource(R.string.reminders_silent), fontSize = 18.sp)
            Button(onAllowNotifications, Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(stringResource(R.string.reminders_allow), fontSize = 18.sp) }
        }
        if (reminders.isEmpty()) Text(stringResource(R.string.reminders_none), fontSize = 18.sp)
        reminders.forEach { r ->
            SettingsCard {
                Text("${r.time}  ${r.label}", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                removeButton(r)
            }
        }
        if (reminders.size >= ReminderStore.MAX) {
            Text(stringResource(R.string.reminders_full, ReminderStore.MAX), fontSize = 18.sp)
            return@Column
        }
        OutlinedTextField(
            value = label, onValueChange = { label = it.take(ReminderStore.MAX_LABEL) }, singleLine = true, textStyle = TextStyle(fontSize = 18.sp),
            label = { Text(stringResource(R.string.reminders_label), fontSize = 18.sp) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        )
        val chosen = minute
        SecondaryButton(
            onClick = { TimePickerDialog(context, { _, h, m -> minute = h * 60 + m }, (chosen ?: 480) / 60, (chosen ?: 480) % 60, true).show() },
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) { Text(if (chosen == null) stringResource(R.string.reminders_time) else stringResource(R.string.reminders_time_chosen, "%02d:%02d".format(java.util.Locale.ROOT, chosen / 60, chosen % 60)), fontSize = 18.sp) }
        if (label.isBlank() || chosen == null) Text(stringResource(R.string.reminders_missing), fontSize = 18.sp)
        Button(
            onClick = { if (chosen != null) { onAdd(label, chosen); label = ""; minute = null } },
            enabled = label.isNotBlank() && chosen != null, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) { Text(stringResource(R.string.reminders_add), fontSize = 18.sp) }
    }
}
