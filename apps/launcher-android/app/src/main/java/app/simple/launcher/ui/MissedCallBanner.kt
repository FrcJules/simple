package app.simple.launcher.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material3.Icon
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.unit.TextUnit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.delay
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
 * buttons in large, so that the tiles below keep a usable size. After "C'est vu", the same place offers to take it back ([onUndo]).
 */
@Composable
internal fun MissedCallBanner(item: MissedCallItem, nowMs: Long, compact: Boolean, onCallBack: () -> Unit, onSeen: () -> Unit, onUndo: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    var open by remember(item.call) { mutableStateOf(false) }
    // The next call takes the same place: a second tap meant for this one (a double tap, a trembling finger) must not reach it, nor the buttons of the opened card.
    var ready by remember(item.call, item.noted, open) { mutableStateOf(false) }
    LaunchedEffect(item.call, item.noted, open) {
        delay(SETTLE_MS)
        ready = true
    }
    fun once(action: () -> Unit): () -> Unit = { if (ready) action() }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { open = false } // never found open on the next return
    val touch = if (compact && !item.noted) Modifier.clickable(role = Role.Button, onClick = once { open = true }).semantics(mergeDescendants = true) {} else Modifier
    Card(
        Modifier.fillMaxWidth().clip(CardDefaults.shape).then(touch),
        colors = CardDefaults.cardColors(containerColor = colors.primaryContainer, contentColor = colors.onPrimaryContainer),
        border = BorderStroke(2.dp, colors.onSurface),
    ) {
        Column(Modifier.padding(if (compact) 8.dp else 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when {
                item.noted -> Noted(once(onUndo))
                compact -> CompactCall(item, nowMs)
                else -> {
                    Row(Modifier.semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        CallerPicture(item, Modifier.size(64.dp))
                        Column(Modifier.weight(1f)) {
                            Text(callerTitle(item), fontSize = SimpleType.Button, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            CallDetails(item, nowMs)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        val padding = PaddingValues(8.dp)
                        if (item.contact != null) {
                            Button(once(onCallBack), Modifier.weight(1f).heightIn(min = 64.dp), contentPadding = padding) { IconLabel(Icons.Filled.Call, stringResource(R.string.missed_call_back)) }
                        }
                        SecondaryButton(once(onSeen), Modifier.weight(1f).heightIn(min = 64.dp), contentPadding = padding) { IconLabel(Icons.Filled.Check, stringResource(R.string.missed_call_seen)) }
                    }
                }
            }
        }
    }
    if (open && compact && !item.noted) {
        Dialog(onDismissRequest = { open = false }) {
            // Inside the dialog: a dialog starts again from the system's font size, without the one the family chose.
            SimpleTheme(fill = false) { MissedCallCard(item, nowMs, once { open = false; onCallBack() }, once { open = false; onSeen() }, onBack = { open = false }) }
        }
    }
}

/** One line with the picture; the round sign at the end says that the card can be touched. */
@Composable
private fun CompactCall(item: MissedCallItem, nowMs: Long) {
    val colors = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        CallerPicture(item, Modifier.size(56.dp), initialSize = 24.sp)
        Column(Modifier.weight(1f)) {
            // The whole "Numéro inconnu" does not fit on one line here, and a cut word means nothing; the opened card has it with the number.
            Text(if (item.unknown) stringResource(R.string.missed_call_unknown_short) else callerTitle(item), fontSize = SimpleType.Body, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(stringResource(R.string.missed_call_short, missedCallTime(item.call.atMs, nowMs)), fontSize = SimpleType.Body, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Box(Modifier.size(48.dp).clip(CircleShape).background(colors.primary), contentAlignment = Alignment.Center) {
            Icon(if (item.contact != null) Icons.Filled.Call else Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(32.dp))
        }
    }
}

/** "C'est noté", with a way back for a few seconds. */
@Composable
internal fun Noted(onUndo: () -> Unit) {
    val text: @Composable (Modifier) -> Unit = { modifier ->
        Row(modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(32.dp))
            Text(stringResource(R.string.missed_call_noted), fontSize = SimpleType.Body, fontWeight = FontWeight.Bold)
        }
    }
    val undo: @Composable (Modifier) -> Unit = { modifier ->
        SecondaryButton(onUndo, modifier.heightIn(min = 64.dp), contentPadding = PaddingValues(8.dp)) { IconLabel(Icons.AutoMirrored.Filled.Undo, stringResource(R.string.missed_call_undo)) }
    }
    if (LocalDensity.current.fontScale >= 1.3f) {
        text(Modifier.fillMaxWidth())
        undo(Modifier.fillMaxWidth())
    } else Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        text(Modifier.weight(1f))
        undo(Modifier.weight(1f))
    }
}

/** The missed call in large, over the home screen. */
@Composable
internal fun MissedCallCard(item: MissedCallItem, nowMs: Long, onCallBack: () -> Unit, onSeen: () -> Unit, onBack: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(28.dp), color = colors.surface, border = BorderStroke(2.dp, colors.onSurface)) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CallerPicture(item, Modifier.fillMaxWidth(0.35f).aspectRatio(1f), initialSize = 48.sp)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(callerTitle(item), fontSize = SimpleType.Button, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                CallDetails(item, nowMs, TextAlign.Center)
            }
            if (item.contact != null) {
                Button(onCallBack, Modifier.fillMaxWidth().heightIn(min = 72.dp)) { IconLabel(Icons.Filled.Call, stringResource(R.string.missed_call_back), SimpleType.Button) }
            }
            SecondaryButton(onSeen, Modifier.fillMaxWidth().heightIn(min = 72.dp)) { IconLabel(Icons.Filled.Check, stringResource(R.string.missed_call_seen), SimpleType.Button) }
            SecondaryButton(onBack, Modifier.fillMaxWidth().heightIn(min = 72.dp)) { IconLabel(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), SimpleType.Button) }
        }
    }
}

/** Outlined: the card has the colour of a picture without a photo. */
@Composable
private fun CallerPicture(item: MissedCallItem, modifier: Modifier, initialSize: TextUnit = 32.sp) =
    Avatar(item.displayContact, modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, RoundedCornerShape(16.dp)), initialSize = initialSize)

@Composable
private fun callerTitle(item: MissedCallItem) = if (item.unknown) stringResource(R.string.missed_call_unknown) else item.contact?.name ?: item.call.from

/** Under the name: the number of someone unknown, when, and how many other calls wait. */
@Composable
private fun CallDetails(item: MissedCallItem, nowMs: Long, align: TextAlign? = null) {
    item.number?.let { Text(it, fontSize = SimpleType.Body, textAlign = align) }
    Text(stringResource(R.string.missed_call_short, missedCallTime(item.call.atMs, nowMs)), fontSize = SimpleType.Body, textAlign = align)
    if (item.others > 0) Text(pluralStringResource(R.plurals.missed_call_others, item.others, item.others), fontSize = SimpleType.Body, textAlign = align)
}

/** Longer than a double tap, shorter than reading a name. */
internal const val SETTLE_MS = 700L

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
