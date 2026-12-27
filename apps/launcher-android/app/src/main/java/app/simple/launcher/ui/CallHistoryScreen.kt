package app.simple.launcher.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material.icons.filled.Call
import androidx.compose.material3.Button
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.simple.launcher.Contact
import app.simple.launcher.R
import app.simple.launcher.calls.PastCallItem

/**
 * "Derniers appels" (ADR 0013): the calls Simple knows of. A person the phone knows can be touched, and the usual question comes before
 * any call; an unknown number is only shown (callback scams). [onAll] opens the phone's own list, which also has the calls answered.
 */
@Composable
fun CallHistoryScreen(items: List<PastCallItem>?, nowMs: Long, onAll: () -> Unit, onBack: () -> Unit, onCall: (Contact) -> Unit) {
    var selected by remember { mutableStateOf<Contact?>(null) }
    var leaving by remember { mutableStateOf(false) }
    if (leaving) {
        BackHandler { leaving = false }
        LeavingScreen(onOpen = { leaving = false; onAll() }, onBack = { leaving = false })
        return
    }
    SimpleTheme {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.call_history), fontSize = SimpleType.Title, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().semantics { heading() })
            if (items.isNullOrEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    if (items != null) Text(stringResource(R.string.call_history_empty), fontSize = SimpleType.Button, textAlign = TextAlign.Center)
                }
            } else {
                val list = rememberLazyListState()
                Box(Modifier.weight(1f)) {
                    LazyColumn(Modifier.fillMaxSize(), state = list, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(items) { item -> PastCallRow(item, nowMs) { selected = it } }
                    }
                    ScrollArrows(list) { list.layoutInfo.viewportSize.height }
                }
            }
            SecondaryButton(onClick = { leaving = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp), contentPadding = PaddingValues(12.dp)) { IconLabel(Icons.AutoMirrored.Filled.OpenInNew, stringResource(R.string.call_history_all), SimpleType.Button) }
            BackButton(onBack)
        }
        selected?.let { c -> CallConfirmDialog(c, onYes = { selected = null; onCall(c) }, onNo = { selected = null }) }
    }
}

/** The phone's own list has neither our big "Retour" nor our question before a call: said before going there. */
@Composable
private fun LeavingScreen(onOpen: () -> Unit, onBack: () -> Unit) = SimpleTheme {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.call_history_leaving), fontSize = SimpleType.Button, textAlign = TextAlign.Center)
        }
        Button(onClick = onOpen, modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp)) { IconLabel(Icons.AutoMirrored.Filled.OpenInNew, stringResource(R.string.call_history_open), SimpleType.Button) }
        BackButton(onBack)
    }
}

/** Somebody to call: a thick outline and the round telephone sign. Anybody else: neither, so that nothing seems broken when it is touched. */
@Composable
private fun PastCallRow(item: PastCallItem, nowMs: Long, onTouch: (Contact) -> Unit) {
    val contact = item.contact
    val touch = if (contact != null) Modifier.clickable(role = Role.Button) { onTouch(contact) } else Modifier
    val colors = MaterialTheme.colorScheme
    Card(
        Modifier.fillMaxWidth().then(touch).semantics(mergeDescendants = true) {},
        colors = CardDefaults.cardColors(containerColor = colors.surface, contentColor = colors.onSurface),
        border = if (contact != null) BorderStroke(2.dp, colors.outline) else null,
    ) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            // In large letters the sign goes under the picture: beside the words it would take their room.
            val narrow = LocalDensity.current.fontScale >= 1.3f
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Avatar(item.displayContact, Modifier.size(64.dp), initialSize = SimpleType.Title)
                if (narrow && contact != null) RoundSign(Icons.Filled.Call)
            }
            Column(Modifier.weight(1f)) {
                Text(if (item.unknown) stringResource(R.string.missed_call_unknown) else contact?.name ?: item.call.from, fontSize = SimpleType.Button, fontWeight = FontWeight.Bold, maxLines = 3, overflow = TextOverflow.Ellipsis)
                if (item.unknown) Text(item.call.from, fontSize = SimpleType.Body)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (item.call.placed) Icons.AutoMirrored.Filled.CallMade else Icons.AutoMirrored.Filled.CallMissed, contentDescription = null, modifier = Modifier.size(iconSizeFor(SimpleType.Body)))
                    Text(stringResource(if (item.call.placed) R.string.call_history_placed else R.string.call_history_missed), fontSize = SimpleType.Body)
                }
                Text(missedCallTime(item.call.atMs, nowMs), fontSize = SimpleType.Body)
            }
            if (!narrow && contact != null) RoundSign(Icons.Filled.Call)
        }
    }
}
