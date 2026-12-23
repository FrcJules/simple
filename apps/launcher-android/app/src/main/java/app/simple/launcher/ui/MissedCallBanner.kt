package app.simple.launcher.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.simple.launcher.R
import app.simple.launcher.calls.MissedCallItem
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * "Marie a appelé", on the home screen until it is dealt with. "Rappeler" only for somebody the phone knows: an unknown number is
 * shown but never offered (callback scams), and only goes away with "C'est vu". [compact]: one card to touch, which opens the same
 * two buttons in large, so that the tiles below keep a usable size.
 */
@Composable
internal fun MissedCallBanner(item: MissedCallItem, nowMs: Long, compact: Boolean, onCallBack: () -> Unit, onSeen: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    var open by remember(item.call) { mutableStateOf(false) }
    Card(
        Modifier.fillMaxWidth().then(if (compact) Modifier.clickable(role = Role.Button) { open = true }.semantics(mergeDescendants = true) {} else Modifier),
        colors = CardDefaults.cardColors(containerColor = colors.primaryContainer, contentColor = colors.onPrimaryContainer),
        border = BorderStroke(2.dp, colors.onSurface),
    ) {
        Column(Modifier.padding(if (compact) 8.dp else 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                // Outlined: the card has the colour of an avatar without a photo.
                Avatar(item.displayContact, Modifier.size(if (compact) 56.dp else 64.dp).border(2.dp, colors.onSurface, RoundedCornerShape(16.dp)), initialSize = if (compact) 24.sp else 32.sp)
                Column(Modifier.weight(1f)) {
                    val time = missedCallTime(item.call.atMs, nowMs)
                    if (compact) { // the name on its own line: a long one never hides what happened
                        Text(item.name, fontSize = SimpleType.Body, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(stringResource(R.string.missed_call_short, time), fontSize = SimpleType.Body, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    } else {
                        Text(stringResource(R.string.missed_call, item.name), fontSize = SimpleType.Button, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(time, fontSize = SimpleType.Body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            if (!compact) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val padding = PaddingValues(8.dp)
                if (item.contact != null) {
                    Button(onCallBack, Modifier.weight(1f).heightIn(min = 64.dp), contentPadding = padding) { IconLabel(Icons.Filled.Call, stringResource(R.string.missed_call_back)) }
                }
                SecondaryButton(onSeen, Modifier.weight(1f).heightIn(min = 64.dp), contentPadding = padding) { IconLabel(Icons.Filled.Check, stringResource(R.string.missed_call_seen)) }
            }
        }
    }
    if (open && compact) Dialog(onDismissRequest = { open = false }) { MissedCallCard(item, nowMs, { open = false; onCallBack() }, { open = false; onSeen() }) }
}

/** The missed call in large, over the home screen. */
@Composable
internal fun MissedCallCard(item: MissedCallItem, nowMs: Long, onCallBack: () -> Unit, onSeen: () -> Unit) {
    Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surface) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Avatar(item.displayContact, Modifier.fillMaxWidth(0.4f).aspectRatio(1f), initialSize = 48.sp)
            Text(stringResource(R.string.missed_call, item.name), fontSize = SimpleType.Button, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(missedCallTime(item.call.atMs, nowMs), fontSize = SimpleType.Body, textAlign = TextAlign.Center)
            if (item.contact != null) {
                Button(onCallBack, Modifier.fillMaxWidth().heightIn(min = 72.dp)) { IconLabel(Icons.Filled.Call, stringResource(R.string.missed_call_back), SimpleType.Button) }
            }
            SecondaryButton(onSeen, Modifier.fillMaxWidth().heightIn(min = 72.dp)) { IconLabel(Icons.Filled.Check, stringResource(R.string.missed_call_seen), SimpleType.Button) }
        }
    }
}

/** "à 11:20" today, "hier à 18:05", then the day's name (a call is forgotten before the same day comes round again). */
@Composable
private fun missedCallTime(atMs: Long, nowMs: Long): String {
    val zone = ZoneId.systemDefault()
    val at = Instant.ofEpochMilli(atMs).atZone(zone)
    val time = at.format(DateTimeFormatter.ofPattern("HH:mm"))
    return when (callDay(at.toLocalDate(), Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate())) {
        CallDay.TODAY -> stringResource(R.string.missed_call_today, time)
        CallDay.YESTERDAY -> stringResource(R.string.missed_call_yesterday, time)
        CallDay.EARLIER -> stringResource(R.string.missed_call_day, at.format(DateTimeFormatter.ofPattern("EEEE", LocalConfiguration.current.locales[0])), time)
    }
}

internal enum class CallDay { TODAY, YESTERDAY, EARLIER }

internal fun callDay(call: LocalDate, today: LocalDate) = when {
    !call.isBefore(today) -> CallDay.TODAY
    call == today.minusDays(1) -> CallDay.YESTERDAY
    else -> CallDay.EARLIER
}
