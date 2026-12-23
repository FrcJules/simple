package app.simple.launcher.ui

import androidx.compose.foundation.BorderStroke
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
 * shown but never offered (callback scams), and only goes away with "C'est vu".
 */
@Composable
internal fun MissedCallBanner(item: MissedCallItem, nowMs: Long, onCallBack: () -> Unit, onSeen: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Card(
        modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = colors.primaryContainer, contentColor = colors.onPrimaryContainer),
        border = BorderStroke(2.dp, colors.onSurface),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(item.displayContact, Modifier.size(64.dp), initialSize = 32.sp)
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.missed_call, item.name), fontSize = SimpleType.Button, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(missedCallTime(item.call.atMs, nowMs), fontSize = SimpleType.Body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val padding = PaddingValues(8.dp)
                if (item.contact != null) {
                    Button(onCallBack, Modifier.weight(1f).heightIn(min = 64.dp), contentPadding = padding) { IconLabel(Icons.Filled.Call, stringResource(R.string.missed_call_back)) }
                }
                SecondaryButton(onSeen, Modifier.weight(1f).heightIn(min = 64.dp), contentPadding = padding) { IconLabel(Icons.Filled.Check, stringResource(R.string.missed_call_seen)) }
            }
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
